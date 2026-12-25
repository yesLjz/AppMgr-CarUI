package ginlemon.smartdrawer;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 应用开机自启动状态读写（基于 receiver 组件启用状态，状态由系统 PackageManager 持久化，重启仍生效）。
 * 只统计 BOOT_COMPLETED / LOCKED_BOOT_COMPLETED / QUICKBOOT_POWERON 广播接收器；
 * 系统应用默认只读，桌面/输入法/常驻系统应用等受保护应用不可操作。
 */
public final class AutoStartRepo {
    public static final int STATE_ALLOWED = 1;
    public static final int STATE_BLOCKED = 2;
    public static final int STATE_PARTIAL = 3;
    public static final int STATE_APP_DISABLED = 4;

    public static final int RESULT_OK = 0;
    public static final int RESULT_PARTIAL = 1;
    public static final int RESULT_SECURITY = 2;
    public static final int RESULT_FAILED = 3;

    private static final int FIRST_APP_UID = 10000;
    private static final String[] BOOT_ACTIONS = {
            "android.intent.action.BOOT_COMPLETED",
            "android.intent.action.LOCKED_BOOT_COMPLETED",
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON"
    };

    public static final class AppEntry {
        public String packageName;
        public String label;
        public Drawable icon;
        public boolean isSystem;
        /** 桌面、输入法、常驻应用、共享 UID 等系统保护规则。 */
        public boolean isProtected;
        public int state = STATE_ALLOWED;
        public int total;
        public int disabled;
        public final List<String> receivers = new ArrayList<>();

        public boolean canToggle() {
            return !this.isSystem && !this.isProtected && this.state != STATE_APP_DISABLED;
        }
    }

    public static final class Snapshot {
        public final List<AppEntry> apps = new ArrayList<>();
        public boolean canModify;
        public int userCount;
        public int systemCount;
    }

    private AutoStartRepo() {
    }

    public static boolean hasModifyPermission(Context context) {
        if (context == null) {
            return false;
        }
        try {
            return context.checkSelfPermission(Manifest.permission.CHANGE_COMPONENT_ENABLED_STATE)
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 全量扫描带开机广播接收器的应用；可在后台线程调用。 */
    public static Snapshot load(Context context) {
        Snapshot snapshot = new Snapshot();
        if (context == null) {
            return snapshot;
        }
        Context appCtx = context.getApplicationContext();
        PackageManager pm = appCtx.getPackageManager();
        snapshot.canModify = hasModifyPermission(appCtx);

        HashMap<String, HashMap<String, Boolean>> manifestCache = new HashMap<>();
        HashMap<String, LinkedHashMap<String, Boolean>> receiversByPkg = collectBootReceivers(pm, manifestCache);
        Set<String> homePkgs = homePackages(pm);
        Set<String> imePkgs = imePackages(appCtx);
        String selfPkg = appCtx.getPackageName();

        List<ApplicationInfo> installed = null;
        try {
            installed = pm.getInstalledApplications(0);
        } catch (Throwable ignored) {
        }
        if (installed != null) {
            for (ApplicationInfo ai : installed) {
                if (ai == null || ai.packageName == null) {
                    continue;
                }
                if (selfPkg.equals(ai.packageName)) {
                    continue;
                }
                LinkedHashMap<String, Boolean> receivers = receiversByPkg.get(ai.packageName);
                if (receivers == null || receivers.isEmpty()) {
                    continue;
                }
                AppEntry entry = buildEntry(appCtx, pm, ai, homePkgs, imePkgs, receivers);
                if (entry == null) {
                    continue;
                }
                if (entry.isSystem) {
                    snapshot.systemCount++;
                } else {
                    snapshot.userCount++;
                }
                snapshot.apps.add(entry);
            }
        }

        final Collator collator = Collator.getInstance(Locale.CHINA);
        Collections.sort(snapshot.apps, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                if (a.isSystem != b.isSystem) {
                    return a.isSystem ? 1 : -1;
                }
                return collator.compare(a.label, b.label);
            }
        });
        return snapshot;
    }

    /** 查询单个应用的开机自启动状态；无开机接收器返回 null。 */
    public static AppEntry inspect(Context context, String pkg) {
        if (context == null || pkg == null || pkg.isEmpty()) {
            return null;
        }
        Context appCtx = context.getApplicationContext();
        PackageManager pm = appCtx.getPackageManager();
        ApplicationInfo ai;
        try {
            ai = pm.getApplicationInfo(pkg, 0);
        } catch (Throwable ignored) {
            return null;
        }
        LinkedHashMap<String, Boolean> receivers = bootReceiversForPackage(pm, pkg, new HashMap<String, HashMap<String, Boolean>>());
        if (receivers.isEmpty()) {
            return null;
        }
        return buildEntry(appCtx, pm, ai, homePackages(pm), imePackages(appCtx), receivers);
    }

    /**
     * 禁止/允许自启动：blocked=true 把开机接收器设为 DISABLED；false 设回 DEFAULT（恢复清单默认，解除覆盖）。
     * 使用 DONT_KILL_APP，避免正在使用的应用被系统立即杀掉。
     */
    public static int setBlocked(Context context, String pkg, List<String> receivers, boolean blocked) {
        if (context == null || pkg == null || pkg.isEmpty() || receivers == null || receivers.isEmpty()) {
            return RESULT_FAILED;
        }
        PackageManager pm = context.getApplicationContext().getPackageManager();
        int newState = blocked ? PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
        int ok = 0;
        int security = 0;
        int failed = 0;
        for (String receiver : receivers) {
            if (receiver == null || receiver.isEmpty()) {
                failed++;
                continue;
            }
            try {
                pm.setComponentEnabledSetting(new ComponentName(pkg, receiver), newState,
                        PackageManager.DONT_KILL_APP);
                ok++;
            } catch (SecurityException e) {
                security++;
            } catch (Throwable e) {
                failed++;
            }
        }
        if (ok == receivers.size()) {
            return RESULT_OK;
        }
        if (ok > 0) {
            return RESULT_PARTIAL;
        }
        return security > 0 ? RESULT_SECURITY : RESULT_FAILED;
    }

    private static AppEntry buildEntry(Context appCtx, PackageManager pm, ApplicationInfo ai,
            Set<String> homePkgs, Set<String> imePkgs, LinkedHashMap<String, Boolean> receivers) {
        if (ai == null || ai.packageName == null || receivers == null || receivers.isEmpty()) {
            return null;
        }
        AppEntry entry = new AppEntry();
        entry.packageName = ai.packageName;
        entry.isSystem = isSystemApp(ai);
        entry.isProtected = homePkgs.contains(ai.packageName)
                || imePkgs.contains(ai.packageName)
                || (ai.flags & ApplicationInfo.FLAG_PERSISTENT) != 0
                || ai.uid < FIRST_APP_UID;
        CharSequence label = null;
        try {
            label = ai.loadLabel(pm);
        } catch (Throwable ignored) {
        }
        entry.label = label == null ? ai.packageName : label.toString();
        try {
            entry.icon = AppsRepo.loadAppIcon(appCtx, pm, ai, ai.packageName);
        } catch (Throwable ignored) {
        }
        for (Map.Entry<String, Boolean> e : receivers.entrySet()) {
            entry.receivers.add(e.getKey());
            entry.total++;
            if (!Boolean.TRUE.equals(e.getValue())) {
                entry.disabled++;
            }
        }
        if (!isPackageActive(pm, ai)) {
            entry.state = STATE_APP_DISABLED;
        } else if (entry.disabled == 0) {
            entry.state = STATE_ALLOWED;
        } else if (entry.disabled >= entry.total) {
            entry.state = STATE_BLOCKED;
        } else {
            entry.state = STATE_PARTIAL;
        }
        return entry;
    }

    private static boolean isPackageActive(PackageManager pm, ApplicationInfo ai) {
        if (ai == null || !ai.enabled) {
            return false;
        }
        if ((ai.flags & ApplicationInfo.FLAG_SUSPENDED) != 0) {
            return false;
        }
        try {
            int state = pm.getApplicationEnabledSetting(ai.packageName);
            if (state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    || state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                    || state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED) {
                return false;
            }
        } catch (Throwable ignored) {
        }
        return true;
    }

    /** 全量收集各包的开机广播接收器：key=组件类名，value=当前实际是否启用（含系统组件覆盖状态）。 */
    private static HashMap<String, LinkedHashMap<String, Boolean>> collectBootReceivers(PackageManager pm,
            HashMap<String, HashMap<String, Boolean>> manifestCache) {
        HashMap<String, LinkedHashMap<String, Boolean>> result = new HashMap<>();
        for (String action : BOOT_ACTIONS) {
            List<ResolveInfo> list = null;
            try {
                list = pm.queryBroadcastReceivers(new Intent(action), PackageManager.MATCH_DISABLED_COMPONENTS);
            } catch (Throwable ignored) {
            }
            mergeReceivers(pm, result, list, null, manifestCache);
        }
        return result;
    }

    /** 仅查单个包的开机广播接收器（长按快捷菜单用）。 */
    private static LinkedHashMap<String, Boolean> bootReceiversForPackage(PackageManager pm, String pkg,
            HashMap<String, HashMap<String, Boolean>> manifestCache) {
        LinkedHashMap<String, Boolean> out = new LinkedHashMap<>();
        for (String action : BOOT_ACTIONS) {
            List<ResolveInfo> list = null;
            try {
                Intent intent = new Intent(action);
                intent.setPackage(pkg);
                list = pm.queryBroadcastReceivers(intent, PackageManager.MATCH_DISABLED_COMPONENTS);
            } catch (Throwable ignored) {
            }
            if (list == null) {
                continue;
            }
            for (ResolveInfo ri : list) {
                ActivityInfo ai = ri == null ? null : ri.activityInfo;
                if (ai == null || ai.packageName == null || ai.name == null || !pkg.equals(ai.packageName)) {
                    continue;
                }
                int state = effectiveState(pm, ai, manifestCache);
                if (state < 0) {
                    continue;
                }
                boolean enabled = state == 1;
                Boolean old = out.get(ai.name);
                out.put(ai.name, old == null ? Boolean.valueOf(enabled) : Boolean.valueOf(old.booleanValue() || enabled));
            }
        }
        return out;
    }

    private static void mergeReceivers(PackageManager pm, HashMap<String, LinkedHashMap<String, Boolean>> result,
            List<ResolveInfo> list, String onlyPkg,
            HashMap<String, HashMap<String, Boolean>> manifestCache) {
        if (list == null) {
            return;
        }
        for (ResolveInfo ri : list) {
            ActivityInfo ai = ri == null ? null : ri.activityInfo;
            if (ai == null || ai.packageName == null || ai.name == null) {
                continue;
            }
            if (onlyPkg != null && !onlyPkg.equals(ai.packageName)) {
                continue;
            }
            LinkedHashMap<String, Boolean> byReceiver = result.get(ai.packageName);
            if (byReceiver == null) {
                byReceiver = new LinkedHashMap<>();
                result.put(ai.packageName, byReceiver);
            }
            int state = effectiveState(pm, ai, manifestCache);
            if (state < 0) {
                continue;
            }
            boolean enabled = state == 1;
            Boolean old = byReceiver.get(ai.name);
            byReceiver.put(ai.name, old == null ? Boolean.valueOf(enabled)
                    : Boolean.valueOf(old.booleanValue() || enabled));
        }
    }

    /**
     * 计算组件的实际启用状态：优先读取系统持久化的组件覆盖状态（setComponentEnabledSetting 的结果，
     * 重启后仍保留）；未覆盖（DEFAULT）时以应用清单中 receiver 的 android:enabled 为准。
     * 返回值：1=启用；0=已禁用（计入总数）；-1=清单默认关闭且从未启用，不可能开机启动，不纳入统计。
     */
    private static int effectiveState(PackageManager pm, ActivityInfo ai,
            HashMap<String, HashMap<String, Boolean>> manifestCache) {
        if (ai == null || ai.packageName == null || ai.name == null) {
            return -1;
        }
        try {
            int setting = pm.getComponentEnabledSetting(new ComponentName(ai.packageName, ai.name));
            if (setting == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return 1;
            }
            if (setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    || setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                    || setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED) {
                return 0;
            }
        } catch (Throwable ignored) {
        }
        HashMap<String, Boolean> manifest = manifestCache == null ? null : manifestCache.get(ai.packageName);
        if (manifest == null) {
            manifest = new HashMap<>();
            try {
                PackageInfo pi = pm.getPackageInfo(ai.packageName,
                        PackageManager.GET_RECEIVERS | PackageManager.GET_DISABLED_COMPONENTS);
                if (pi != null && pi.receivers != null) {
                    for (ActivityInfo receiver : pi.receivers) {
                        if (receiver != null && receiver.name != null) {
                            manifest.put(receiver.name, Boolean.valueOf(receiver.enabled));
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
            if (manifestCache != null) {
                manifestCache.put(ai.packageName, manifest);
            }
        }
        Boolean def = manifest.get(ai.name);
        boolean manifestEnabled = def == null ? ai.enabled : def.booleanValue();
        return manifestEnabled ? 1 : -1;
    }

    private static Set<String> homePackages(PackageManager pm) {
        Set<String> pkgs = new HashSet<>();
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            List<ResolveInfo> homes = pm.queryIntentActivities(home, PackageManager.MATCH_DISABLED_COMPONENTS);
            if (homes != null) {
                for (ResolveInfo ri : homes) {
                    if (ri != null && ri.activityInfo != null && ri.activityInfo.packageName != null) {
                        pkgs.add(ri.activityInfo.packageName);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return pkgs;
    }

    private static Set<String> imePackages(Context appCtx) {
        Set<String> pkgs = new HashSet<>();
        try {
            InputMethodManager imm = (InputMethodManager) appCtx.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                List<InputMethodInfo> list = imm.getEnabledInputMethodList();
                if (list != null) {
                    for (InputMethodInfo info : list) {
                        if (info != null && info.getPackageName() != null) {
                            pkgs.add(info.getPackageName());
                        }
                    }
                }
            }
            String current = Settings.Secure.getString(appCtx.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            if (!TextUtils.isEmpty(current) && current.contains("/")) {
                pkgs.add(current.substring(0, current.indexOf('/')));
            }
        } catch (Throwable ignored) {
        }
        return pkgs;
    }

    private static boolean isSystemApp(ApplicationInfo info) {
        if (info == null) {
            return false;
        }
        if ((info.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                || (info.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) {
            return true;
        }
        String dir = info.sourceDir;
        return dir != null && (dir.startsWith("/system/") || dir.startsWith("/system_ext/") || dir.startsWith("/vendor/")
                || dir.startsWith("/product/") || dir.startsWith("/odm/") || dir.startsWith("/oem/")
                || dir.startsWith("/apex/") || dir.startsWith("/factory/"));
    }
}
