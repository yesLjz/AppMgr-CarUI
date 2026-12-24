package ginlemon.smartdrawer;

import android.content.ComponentName;
import android.graphics.drawable.Drawable;

/* JADX INFO: loaded from: classes.dex */
public class AppItem {
    public final ComponentName component;
    public final Drawable icon;
    public final boolean isFolder;
    public final boolean isHidden;
    public final boolean isSystem;
    public final CharSequence label;
    public final String packageName;

    private AppItem(CharSequence charSequence, Drawable drawable, ComponentName componentName, String str, boolean z, boolean z2, boolean z3) {
        this.label = charSequence;
        this.icon = drawable;
        this.component = componentName;
        this.packageName = str;
        this.isFolder = z;
        this.isSystem = z2;
        this.isHidden = z3;
    }

    public static AppItem app(CharSequence charSequence, Drawable drawable, ComponentName componentName, String str, boolean z, boolean z2) {
        return new AppItem(charSequence, drawable, componentName, str, false, z, z2);
    }

    public static AppItem folder(CharSequence charSequence, Drawable drawable) {
        return new AppItem(charSequence, drawable, null, null, true, false, false);
    }
}
