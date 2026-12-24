package ginlemon.smartdrawer;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.Log;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/* JADX INFO: loaded from: classes.dex */
public final class AppsRepo {
    public static final String FOLDER_KEY = "@system_folder";
    private static final String TAG = "AppMgr";

    private AppsRepo() {
    }

    public static List<AppItem> load(Context context, boolean z, boolean z2, Set<String> set) {
        ComponentName component;
        String str;
        PackageManager packageManager = context.getPackageManager();
        ArrayList arrayList = new ArrayList();
        HashSet hashSet = new HashSet();
        Intent intent = new Intent("android.intent.action.MAIN", (Uri) null);
        intent.addCategory("android.intent.category.LAUNCHER");
        int i = 0;
        List<ResolveInfo> listQueryIntentActivities = packageManager.queryIntentActivities(intent, 0);
        Iterator<ResolveInfo> it = listQueryIntentActivities.iterator();
        int i2 = 0;
        int i3 = 0;
        while (it.hasNext()) {
            ActivityInfo activityInfo = it.next().activityInfo;
            if (activityInfo != null && (str = activityInfo.packageName) != null && hashSet.add(str)) {
                boolean zIsSystemApp = isSystemApp(activityInfo.applicationInfo);
                if (zIsSystemApp) {
                    i3++;
                } else {
                    i2++;
                }
                if (zIsSystemApp == z && (z || z2 || !str.equals(context.getPackageName()))) {
                    CharSequence charSequenceLoadLabel = activityInfo.loadLabel(packageManager);
                    if (charSequenceLoadLabel == null) {
                        charSequenceLoadLabel = str;
                    }
                    Drawable drawableLoadIcon = activityInfo.loadIcon(packageManager);
                    if (drawableLoadIcon == null) {
                        drawableLoadIcon = packageManager.getDefaultActivityIcon();
                    }
                    arrayList.add(AppItem.app(charSequenceLoadLabel, drawableLoadIcon, new ComponentName(activityInfo.packageName, activityInfo.name), str, zIsSystemApp, set.contains(str)));
                }
            }
            i = 0;
        }
        List<ApplicationInfo> installedApplications = packageManager.getInstalledApplications(i);
        for (ApplicationInfo applicationInfo : installedApplications) {
            String str2 = applicationInfo.packageName;
            if (str2 != null && hashSet.add(str2)) {
                boolean zIsSystemApp2 = isSystemApp(applicationInfo);
                if (zIsSystemApp2) {
                    i3++;
                } else {
                    i2++;
                }
                if (zIsSystemApp2 == z && (z || z2 || !str2.equals(context.getPackageName()))) {
                    Intent launchIntentForPackage = packageManager.getLaunchIntentForPackage(str2);
                    if (launchIntentForPackage != null && (component = launchIntentForPackage.getComponent()) != null) {
                        CharSequence charSequenceLoadLabel2 = applicationInfo.loadLabel(packageManager);
                        if (charSequenceLoadLabel2 == null) {
                            charSequenceLoadLabel2 = str2;
                        }
                        Drawable drawableLoadIcon2 = applicationInfo.loadIcon(packageManager);
                        if (drawableLoadIcon2 == null) {
                            drawableLoadIcon2 = packageManager.getDefaultActivityIcon();
                        }
                        arrayList.add(AppItem.app(charSequenceLoadLabel2, drawableLoadIcon2, component, str2, zIsSystemApp2, set.contains(str2)));
                    }
                }
            }
        }
        final Collator collator = Collator.getInstance(Locale.CHINA);
        Collections.sort(arrayList, new Comparator<AppItem>() { // from class: ginlemon.smartdrawer.AppsRepo.1
            @Override // java.util.Comparator
            public int compare(AppItem appItem, AppItem appItem2) {
                return collator.compare(appItem.label.toString(), appItem2.label.toString());
            }
        });
        Log.d(TAG, "load(system=" + z + ") installed=" + installedApplications.size() + " resolvedLAUNCHER=" + listQueryIntentActivities.size() + " user=" + i2 + " sys=" + i3 + " -> returned=" + arrayList.size());
        return arrayList;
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
