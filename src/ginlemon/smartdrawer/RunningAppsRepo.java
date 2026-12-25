package ginlemon.smartdrawer;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Debug;
import android.os.Process;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 读取运行中应用进程与内存占用（需要平台签名授予 REAL_GET_TASKS）。
 * 使用 ActivityManager.getRunningAppProcesses + getProcessMemoryInfo(PSS，单位 KB)。
 * 只保留独立应用 uid（>= 10000），屏蔽 system_server / 底层 native 进程；桌面、输入法、常驻应用等标记受保护。
 */
public final class RunningAppsRepo {
    /** uid 小于该值的属于核心系统共享进程（system/radio/bluetooth 等），不作为可结束应用展示。 */
    private static final int FIRST_APP_UID = 10000;
    /** 后台加载进程与 PSS 内存。 */
    public static final ExecutorService LOADER = Executors.newSingleThreadExecutor();

    public static final class ProcInfo {
        public String processName;
        public int pid;
        public int pssKb;
        public int importance;
    }

    public static final class RunningApp {
        public String packageName;
        public String label;
        public Drawable icon;
        public int uid;
        public boolean isSystem;
        public boolean isProtected;
        public boolean isSelf;
        public int pssKb;
        /** 包内最优（数值最小）的进程优先级，用于状态标签与前台提醒。 */
        public int importance = 400;
        public final List<ProcInfo> procs = new ArrayList<>();

        public int processCount() {
            return procs.size();
        }
    }

    public static final class Snapshot {
        public long totalMem;
        public long availMem;
        public int processCount;
        /** 是否拿到全量进程；普通签名下 Android 8 只返回本应用进程。 */
        public boolean fullAccess;
        public final List<RunningApp> apps = new ArrayList<>();
    }

    private RunningAppsRepo() {
    }

    public static Snapshot load(Context context) {
        Context appCtx = context.getApplicationContext();
        Snapshot snapshot = new Snapshot();
        PackageManager pm = appCtx.getPackageManager();
        ActivityManager am = (ActivityManager) appCtx.getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null) {
            try {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                snapshot.totalMem = mi.totalMem;
                snapshot.availMem = mi.availMem;
            } catch (Throwable ignored) {
            }
        }
        List<ActivityManager.RunningAppProcessInfo> running = null;
        if (am != null) {
            try {
                running = am.getRunningAppProcesses();
            } catch (Throwable ignored) {
            }
        }
        if (running == null) {
            running = new ArrayList<>();
        }

        Set<String> homePkgs = new HashSet<>();
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            List<ResolveInfo> homes = pm.queryIntentActivities(home, 0);
            if (homes != null) {
                for (ResolveInfo ri : homes) {
                    if (ri != null && ri.activityInfo != null && ri.activityInfo.packageName != null) {
                        homePkgs.add(ri.activityInfo.packageName);
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        Set<String> imePkgs = new HashSet<>();
        try {
            InputMethodManager imm = (InputMethodManager) appCtx.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                List<InputMethodInfo> list = imm.getEnabledInputMethodList();
                if (list != null) {
                    for (InputMethodInfo info : list) {
                        if (info != null && info.getPackageName() != null) {
                            imePkgs.add(info.getPackageName());
                        }
                    }
                }
            }
            String current = Settings.Secure.getString(appCtx.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            if (!TextUtils.isEmpty(current) && current.contains("/")) {
                imePkgs.add(current.substring(0, current.indexOf('/')));
            }
        } catch (Throwable ignored) {
        }

        // 1. 只保留独立应用 uid 的进程，并按包聚合
        LinkedHashMap<String, List<ActivityManager.RunningAppProcessInfo>> byPkg = new LinkedHashMap<>();
        int myUid = Process.myUid();
        for (ActivityManager.RunningAppProcessInfo rap : running) {
            if (rap == null) {
                continue;
            }
            if (rap.uid != myUid) {
                snapshot.fullAccess = true;
            }
            if (rap.uid < FIRST_APP_UID) {
                continue;
            }
            String pkg = resolvePackage(pm, rap);
            if (pkg == null || "android".equals(pkg)) {
                continue;
            }
            List<ActivityManager.RunningAppProcessInfo> list = byPkg.get(pkg);
            if (list == null) {
                list = new ArrayList<>();
                byPkg.put(pkg, list);
            }
            list.add(rap);
        }

        // 2. 收集所有 pid 一次性查询 PSS（KB）
        HashMap<Integer, Integer> pssByPid = new HashMap<>();
        if (!byPkg.isEmpty() && am != null) {
            try {
                List<Integer> pidList = new ArrayList<>();
                for (List<ActivityManager.RunningAppProcessInfo> list : byPkg.values()) {
                    for (ActivityManager.RunningAppProcessInfo rap : list) {
                        pidList.add(rap.pid);
                    }
                }
                int[] pids = new int[pidList.size()];
                for (int i = 0; i < pids.length; i++) {
                    pids[i] = pidList.get(i);
                }
                Debug.MemoryInfo[] infos = am.getProcessMemoryInfo(pids);
                if (infos != null) {
                    for (int i = 0; i < Math.min(pids.length, infos.length); i++) {
                        if (infos[i] != null) {
                            pssByPid.put(pids[i], infos[i].getTotalPss());
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        // 3. 组装应用条目
        String selfPkg = appCtx.getPackageName();
        int totalProcesses = 0;
        for (String pkg : byPkg.keySet()) {
            ApplicationInfo ai;
            try {
                ai = pm.getApplicationInfo(pkg, 0);
            } catch (Throwable e) {
                continue;
            }
            if (ai == null) {
                continue;
            }
            RunningApp app = new RunningApp();
            app.packageName = pkg;
            app.uid = ai.uid;
            CharSequence label = null;
            try {
                label = ai.loadLabel(pm);
            } catch (Throwable ignored) {
            }
            app.label = label == null ? pkg : label.toString();
            try {
                app.icon = AppsRepo.loadAppIcon(appCtx, pm, ai, pkg);
            } catch (Throwable ignored) {
            }
            app.isSystem = isSystemApp(ai);
            app.isSelf = pkg.equals(selfPkg);
            boolean persistent = (ai.flags & ApplicationInfo.FLAG_PERSISTENT) != 0;
            if (app.isSelf) {
                app.isProtected = true;
            } else if (homePkgs.contains(pkg)) {
                app.isProtected = true;
            } else if (imePkgs.contains(pkg)) {
                app.isProtected = true;
            } else if (persistent) {
                app.isProtected = true;
            } else if (ai.uid < FIRST_APP_UID) {
                app.isProtected = true;
            } else {
                app.isProtected = false;
            }
            int totalPss = 0;
            int bestImportance = 1000;
            for (ActivityManager.RunningAppProcessInfo rap : byPkg.get(pkg)) {
                ProcInfo proc = new ProcInfo();
                proc.processName = rap.processName == null ? pkg : rap.processName;
                proc.pid = rap.pid;
                Integer pss = pssByPid.get(rap.pid);
                proc.pssKb = pss == null ? 0 : pss;
                proc.importance = rap.importance;
                app.procs.add(proc);
                totalPss += proc.pssKb;
                if (rap.importance < bestImportance) {
                    bestImportance = rap.importance;
                }
                totalProcesses++;
            }
            Collections.sort(app.procs, new Comparator<ProcInfo>() {
                @Override
                public int compare(ProcInfo a, ProcInfo b) {
                    return Integer.compare(b.pssKb, a.pssKb);
                }
            });
            app.pssKb = totalPss;
            app.importance = bestImportance;
            snapshot.apps.add(app);
        }

        Collections.sort(snapshot.apps, new Comparator<RunningApp>() {
            @Override
            public int compare(RunningApp a, RunningApp b) {
                int c = Integer.compare(b.pssKb, a.pssKb);
                if (c != 0) {
                    return c;
                }
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        snapshot.processCount = totalProcesses;
        return snapshot;
    }

    private static String resolvePackage(PackageManager pm, ActivityManager.RunningAppProcessInfo rap) {
        String proc = rap.processName == null ? "" : rap.processName;
        String base = proc;
        int colon = proc.indexOf(':');
        if (colon > 0) {
            base = proc.substring(0, colon);
        }
        if (rap.pkgList != null) {
            for (String candidate : rap.pkgList) {
                if (candidate != null && candidate.equals(base)) {
                    return candidate;
                }
            }
            for (String candidate : rap.pkgList) {
                if (candidate != null && !candidate.isEmpty()) {
                    return candidate;
                }
            }
        }
        try {
            if (pm.getApplicationInfo(base, 0) != null) {
                return base;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static boolean isSystemApp(ApplicationInfo info) {
        if (info == null) {
            return false;
        }
        if ((info.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || (info.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) {
            return true;
        }
        String dir = info.sourceDir;
        if (dir != null) {
            return dir.startsWith("/system/") || dir.startsWith("/system_ext/") || dir.startsWith("/vendor/")
                    || dir.startsWith("/product/") || dir.startsWith("/odm/") || dir.startsWith("/oem/")
                    || dir.startsWith("/apex/") || dir.startsWith("/factory/");
        }
        return false;
    }

    /**
     * 真正结束应用（等同系统“强行停止”）。
     * 优先反射 ActivityManager.forceStopPackage / forceStopPackageAsUser（Android 8 无 hidden API 限制），
     * 失败则执行 am force-stop（同 uid 调用仍走已授予的 FORCE_STOP_PACKAGES 权限），最后降级 killBackgroundProcesses。
     */
    public static boolean forceStop(Context context, String pkg) {
        if (context == null || pkg == null || pkg.isEmpty()) {
            return false;
        }
        if (pkg.equals(context.getPackageName())) {
            return false;
        }
        Context appCtx = context.getApplicationContext();
        try {
            ActivityManager am = (ActivityManager) appCtx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                Method m = ActivityManager.class.getDeclaredMethod("forceStopPackage", String.class);
                m.setAccessible(true);
                m.invoke(am, pkg);
                return true;
            }
        } catch (Throwable ignored) {
        }
        try {
            ActivityManager am = (ActivityManager) appCtx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                Method m = ActivityManager.class.getDeclaredMethod("forceStopPackageAsUser", String.class, int.class);
                m.setAccessible(true);
                m.invoke(am, pkg, Process.myUid() / 100000);
                return true;
            }
        } catch (Throwable ignored) {
        }
        try {
            java.lang.Process amProc = Runtime.getRuntime().exec(new String[]{"/system/bin/am", "force-stop", pkg});
            try {
                if (amProc.getInputStream() != null) {
                    amProc.getInputStream().close();
                }
            } catch (Throwable ignored) {
            }
            try {
                if (amProc.getErrorStream() != null) {
                    amProc.getErrorStream().close();
                }
            } catch (Throwable ignored) {
            }
            int code = amProc.waitFor();
            if (code == 0) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        try {
            ActivityManager am = (ActivityManager) appCtx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                am.killBackgroundProcesses(pkg);
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static String formatBytes(long bytes) {
        if (bytes <= 0) {
            return "0 MB";
        }
        if (bytes >= 1073741824L) {
            return String.format(java.util.Locale.US, "%.1f GB", bytes / 1073741824.0);
        }
        long mb = Math.round(bytes / 1048576.0);
        if (mb <= 0) {
            mb = 1;
        }
        return mb + " MB";
    }

    public static String formatPss(int pssKb) {
        return formatBytes(pssKb <= 0 ? 0 : pssKb * 1024L);
    }
}
