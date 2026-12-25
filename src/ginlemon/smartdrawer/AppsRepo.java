package ginlemon.smartdrawer;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.util.Log;
import android.util.LruCache;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/* JADX INFO: loaded from: classes.dex */
public final class AppsRepo {
    public static final String FOLDER_KEY = "@system_folder";
    private static final String TAG = "AppMgr";
    /** 图标缓存：按包名缓存 Drawable，避免每次回到前台/翻页重复解码。 */
    private static final int ICON_CACHE_SIZE = 96;
    private static final LruCache<String, Drawable> ICON_CACHE = new LruCache<>(ICON_CACHE_SIZE);
    /** 后台加载线程（应用列表 + 图标解码不占主线程）。 */
    public static final ExecutorService LOADER = Executors.newSingleThreadExecutor();

    public static final class Loaded {
        public final List<AppItem> user;
        public final List<AppItem> system;

        Loaded(List<AppItem> user, List<AppItem> system) {
            this.user = user;
            this.system = system;
        }
    }

    private AppsRepo() {
    }

    public static void clearIconCache() {
        ICON_CACHE.evictAll();
    }

    public static void clearIconCache(String pkg) {
        if (pkg != null && !pkg.isEmpty()) {
            ICON_CACHE.remove(pkg);
        }
    }

    private static Drawable iconFor(PackageManager pm, Resources res, ApplicationInfo info, ActivityInfo ai, String pkg) {
        Drawable cached = ICON_CACHE.get(pkg);
        if (cached != null) {
            Drawable.ConstantState cs = cached.getConstantState();
            if (cs != null) {
                try {
                    return cs.newDrawable(res);
                } catch (Throwable ignored) {
                    // 回退为共享实例
                }
            }
            return cached;
        }
        Drawable d = ai != null ? ai.loadIcon(pm) : info.loadIcon(pm);
        if (d == null) {
            d = pm.getDefaultActivityIcon();
        }
        if (d != null) {
            ICON_CACHE.put(pkg, d);
        }
        return d;
    }

    /** 供运行中应用列表复用同一套图标缓存。 */
    public static Drawable loadAppIcon(Context context, PackageManager pm, ApplicationInfo info, String pkg) {
        return iconFor(pm, context.getResources(), info, null, pkg);
    }

    /** 只加载系统或只加载用户应用（文件夹页使用）。 */
    public static List<AppItem> load(Context context, boolean system, boolean showSelf, Set<String> hidden) {
        Loaded loaded = loadAll(context, showSelf, hidden);
        return system ? loaded.system : loaded.user;
    }

    /**
     * 一次扫描同时得到用户应用与系统应用，避免 load 被调用两次导致全量重复扫描。
     * 可在后台线程调用（只用 PackageManager / Application context）。
     */
    public static Loaded loadAll(Context context, boolean showSelf, Set<String> hidden) {
        PackageManager pm = context.getPackageManager();
        String selfPkg = context.getPackageName();

        HashMap<String, ActivityInfo> launcherByPkg = new HashMap<>();
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = pm.queryIntentActivities(intent, 0);
        if (resolved != null) {
            for (ResolveInfo ri : resolved) {
                ActivityInfo ai = ri == null ? null : ri.activityInfo;
                if (ai != null && ai.packageName != null && !launcherByPkg.containsKey(ai.packageName)) {
                    launcherByPkg.put(ai.packageName, ai);
                }
            }
        }

        ArrayList<AppItem> user = new ArrayList<>();
        ArrayList<AppItem> system = new ArrayList<>();
        List<ApplicationInfo> installed = pm.getInstalledApplications(0);
        if (installed != null) {
            for (ApplicationInfo info : installed) {
                if (info == null || info.packageName == null) {
                    continue;
                }
                String pkg = info.packageName;
                if (pkg.equals(selfPkg) && !showSelf) {
                    continue;
                }
                boolean isSystem = isSystemApp(info);
                ActivityInfo ai = launcherByPkg.get(pkg);
                ComponentName component;
                if (ai != null) {
                    component = new ComponentName(pkg, ai.name);
                } else {
                    Intent launch = pm.getLaunchIntentForPackage(pkg);
                    if (launch == null || launch.getComponent() == null) {
                        continue;
                    }
                    component = launch.getComponent();
                }
                CharSequence label = ai != null ? ai.loadLabel(pm) : info.loadLabel(pm);
                if (label == null) {
                    label = pkg;
                }
                Drawable icon = iconFor(pm, context.getResources(), info, ai, pkg);
                AppItem item = AppItem.app(label, icon, component, pkg, isSystem,
                        hidden != null && hidden.contains(pkg));
                if (isSystem) {
                    system.add(item);
                } else {
                    user.add(item);
                }
            }
        }

        final Collator collator = Collator.getInstance(Locale.CHINA);
        Comparator<AppItem> byLabel = new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                return collator.compare(a.label.toString(), b.label.toString());
            }
        };
        Collections.sort(user, byLabel);
        Collections.sort(system, byLabel);
        Log.d(TAG, "loadAll user=" + user.size() + " system=" + system.size() + " (self=" + showSelf + ")");
        return new Loaded(user, system);
    }

    public static String keyOf(AppItem appItem) {
        if (appItem == null) {
            return "";
        }
        if (appItem.isFolder) {
            return FOLDER_KEY;
        }
        return appItem.packageName == null ? "" : appItem.packageName;
    }

    public static void applyOrder(List<AppItem> list, List<String> list2) {
        if (list == null || list.isEmpty() || list2 == null || list2.isEmpty()) {
            return;
        }
        final HashMap map = new HashMap();
        for (int i = 0; i < list2.size(); i++) {
            String str = list2.get(i);
            if (str != null && !str.isEmpty() && !map.containsKey(str)) {
                map.put(str, Integer.valueOf(i));
            }
        }
        if (map.isEmpty()) {
            return;
        }
        Collections.sort(list, new Comparator<AppItem>() { // from class: ginlemon.smartdrawer.AppsRepo.2
            @Override // java.util.Comparator
            public int compare(AppItem appItem, AppItem appItem2) {
                Integer num = (Integer) map.get(AppsRepo.keyOf(appItem));
                Integer num2 = (Integer) map.get(AppsRepo.keyOf(appItem2));
                int iIntValue = num == null ? Integer.MAX_VALUE : num.intValue();
                int iIntValue2 = num2 != null ? num2.intValue() : Integer.MAX_VALUE;
                if (iIntValue == iIntValue2) {
                    return 0;
                }
                return iIntValue < iIntValue2 ? -1 : 1;
            }
        });
    }

    private static boolean isSystemApp(ApplicationInfo applicationInfo) {
        if (applicationInfo == null) {
            return false;
        }
        if ((applicationInfo.flags & 1) != 0 || (applicationInfo.flags & 128) != 0) {
            return true;
        }
        String str = applicationInfo.sourceDir;
        if (str != null) {
            return str.startsWith("/system/") || str.startsWith("/system_ext/") || str.startsWith("/vendor/") || str.startsWith("/product/") || str.startsWith("/odm/") || str.startsWith("/oem/") || str.startsWith("/apex/") || str.startsWith("/factory/");
        }
        return false;
    }
}
