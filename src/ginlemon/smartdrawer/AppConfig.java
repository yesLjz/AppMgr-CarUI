package ginlemon.smartdrawer;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Environment;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/* JADX INFO: loaded from: classes.dex */
public final class AppConfig {
    private static final String KEY_FINISH_ON_LAUNCH = "finish_on_launch";
    private static final String KEY_KILL_SYSTEM = "kill_system";
    private static final String KEY_HIDDEN_SET = "hidden_set";
    private static final String KEY_ICON_LEVEL = "icon_level";
    private static final String KEY_ORDER_SYS = "order_sys";
    private static final String KEY_ORDER_USER = "order_user";
    private static final String KEY_SHOW_HIDDEN = "show_hidden";
    private static final String KEY_SHOW_SELF = "show_self";
    private static final String KEY_SHOW_SYS = "show_system";
    private static final String ORDER_SEP = "\n";
    private static final String PREF = "appmgr";

    private AppConfig() {
    }

    private static SharedPreferences sp(Context context) {
        return context.getSharedPreferences(PREF, 0);
    }

    public static boolean getShowSystem(Context context) {
        return sp(context).getBoolean(KEY_SHOW_SYS, false);
    }

    public static void setShowSystem(Context context, boolean z) {
        sp(context).edit().putBoolean(KEY_SHOW_SYS, z).apply();
    }

    public static boolean getShowSelf(Context context) {
        return sp(context).getBoolean(KEY_SHOW_SELF, false);
    }

    public static void setShowSelf(Context context, boolean z) {
        sp(context).edit().putBoolean(KEY_SHOW_SELF, z).apply();
    }

    public static int getIconLevel(Context context) {
        return sp(context).getInt(KEY_ICON_LEVEL, 3);
    }

    public static void setIconLevel(Context context, int i) {
        sp(context).edit().putInt(KEY_ICON_LEVEL, Math.min(10, Math.max(1, i))).apply();
    }

    public static boolean getShowHidden(Context context) {
        return sp(context).getBoolean(KEY_SHOW_HIDDEN, false);
    }

    public static void setShowHidden(Context context, boolean z) {
        sp(context).edit().putBoolean(KEY_SHOW_HIDDEN, z).apply();
    }

    /** 打开应用后是否自动退出本界面（抽屉）。 */
    public static boolean getFinishOnLaunch(Context context) {
        return sp(context).getBoolean(KEY_FINISH_ON_LAUNCH, false);
    }

    public static void setFinishOnLaunch(Context context, boolean z) {
        sp(context).edit().putBoolean(KEY_FINISH_ON_LAUNCH, z).apply();
    }

    /** 一键清理时是否包含系统应用（默认关闭，避免误杀系统组件）。 */
    public static boolean getKillSystemApps(Context context) {
        return sp(context).getBoolean(KEY_KILL_SYSTEM, false);
    }

    public static void setKillSystemApps(Context context, boolean z) {
        sp(context).edit().putBoolean(KEY_KILL_SYSTEM, z).apply();
    }

    public static Set<String> getHiddenSet(Context context) {
        HashSet hashSet = new HashSet();
        String string = sp(context).getString(KEY_HIDDEN_SET, "");
        if (string != null && !string.isEmpty()) {
            for (String str : string.split(",")) {
                String strTrim = str.trim();
                if (!strTrim.isEmpty()) {
                    hashSet.add(strTrim);
                }
            }
        }
        return hashSet;
    }

    public static boolean isHidden(Context context, String str) {
        if (str == null) {
            return false;
        }
        return getHiddenSet(context).contains(str);
    }

    public static void addHidden(Context context, String str) {
        if (str == null) {
            return;
        }
        Set<String> hiddenSet = getHiddenSet(context);
        if (hiddenSet.add(str)) {
            saveHiddenSet(context, hiddenSet);
        }
    }

    public static void removeHidden(Context context, String str) {
        if (str == null) {
            return;
        }
        Set<String> hiddenSet = getHiddenSet(context);
        if (hiddenSet.remove(str)) {
            saveHiddenSet(context, hiddenSet);
        }
    }

    /** 清空全部隐藏记录（恢复所有已隐藏应用）。 */
    public static void clearHidden(Context context) {
        sp(context).edit().remove(KEY_HIDDEN_SET).apply();
    }

    private static void saveHiddenSet(Context context, Set<String> set) {
        StringBuilder sb = new StringBuilder();
        for (String str : set) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(str);
        }
        sp(context).edit().putString(KEY_HIDDEN_SET, sb.toString()).apply();
    }

    public static List<String> getOrder(Context context, boolean z) {
        ArrayList arrayList = new ArrayList();
        String string = sp(context).getString(z ? KEY_ORDER_SYS : KEY_ORDER_USER, "");
        if (string != null && !string.isEmpty()) {
            for (String str : string.split(ORDER_SEP)) {
                String strTrim = str.trim();
                if (!strTrim.isEmpty() && !arrayList.contains(strTrim)) {
                    arrayList.add(strTrim);
                }
            }
        }
        return arrayList;
    }

    public static void setOrder(Context context, boolean z, List<String> list) {
        StringBuilder sb = new StringBuilder();
        if (list != null) {
            for (String str : list) {
                if (str != null && !str.isEmpty()) {
                    if (sb.length() > 0) {
                        sb.append(ORDER_SEP);
                    }
                    sb.append(str);
                }
            }
        }
        sp(context).edit().putString(z ? KEY_ORDER_SYS : KEY_ORDER_USER, sb.toString()).apply();
    }
}
