package ginlemon.smartdrawer;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;

/**
 * 车机风格统一设计令牌与控件工具。
 * 色板取自车机系统界面：近黑蓝底 + 石灰色表面 + 系统蓝 #8AB4F8 主色。
 */
public final class UiKit {
    public static final int BG = 0xFF0D141C;
    public static final int BG_TOP = 0xFF111C29;
    public static final int BG_BOTTOM = 0xFF0A1017;
    public static final int SURFACE = 0xFF18222E;
    public static final int SURFACE_2 = 0xFF212D3B;
    public static final int OUTLINE = 0xFF2F3E4F;
    public static final int OUTLINE_STRONG = 0xFF41546A;
    public static final int ACCENT = 0xFF8AB4F8;
    public static final int ON_ACCENT = 0xFF08192B;
    public static final int TEXT = 0xFFF2F6FA;
    public static final int TEXT_2 = 0xFFB9C4D2;
    public static final int TEXT_3 = 0xFF8A98AA;
    public static final int DANGER = 0xFFF2B8B5;
    public static final int SCRIM = 0x99000000;
    public static final int RIPPLE = 0x40FFFFFF;
    public static final int DIVIDER = 0x1FFFFFFF;
    public static final int UNCHECKED = 0xFF7C8B9D;

    private UiKit() {
    }

    public static int dp(Context context, float v) {
        return (int) ((v * context.getResources().getDisplayMetrics().density) + 0.5f);
    }

    public static Typeface medium() {
        return Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    public static Typeface regular() {
        return Typeface.create("sans-serif", Typeface.NORMAL);
    }

    /** 圆角矩形背景（可选描边）。 */
    public static GradientDrawable round(Context context, int fill, float radiusDp, int strokeColor, float strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        g.setCornerRadius(dp(context, radiusDp));
        if (strokeColor != 0) {
            g.setStroke(Math.max(1, dp(context, strokeDp)), strokeColor);
        }
        return g;
    }

    /** 带水波纹反馈的圆角背景。 */
    public static RippleDrawable rippleRound(Context context, int fill, float radiusDp, int strokeColor, float strokeDp, int rippleColor) {
        GradientDrawable content = round(context, fill, radiusDp, strokeColor, strokeDp);
        GradientDrawable mask = round(context, Color.WHITE, radiusDp, 0, 0);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    /** 主按钮背景：系统蓝填充 + 深色文字。 */
    public static GradientDrawable primaryBg(Context context) {
        return round(context, ACCENT, 28.0f, 0, 0);
    }

    /** 次按钮背景：石灰色表面上描边。 */
    public static GradientDrawable secondaryBg(Context context) {
        return round(context, SURFACE_2, 28.0f, OUTLINE_STRONG, 1.0f);
    }

    /** 小按钮/胶囊：浅一层表面 + 细描边。 */
    public static GradientDrawable tonalBg(Context context) {
        return round(context, SURFACE_2, 16.0f, OUTLINE, 1.0f);
    }

    /** 弹窗卡片背景。 */
    public static GradientDrawable cardBg(Context context) {
        return round(context, SURFACE, 28.0f, OUTLINE, 1.0f);
    }

    /** 底部排序提示条等浮层卡片：表面色 + 描边 + 水波纹。 */
    public static RippleDrawable rippleRoundForCard(Context context) {
        GradientDrawable content = round(context, SURFACE, 28.0f, OUTLINE, 1.0f);
        GradientDrawable mask = round(context, Color.WHITE, 28.0f, 0, 0);
        return new RippleDrawable(ColorStateList.valueOf(0x1FFFFFFF), content, mask);
    }

    /** 顶部圆形图标按钮背景。 */
    public static RippleDrawable circleButton(Context context) {
        GradientDrawable content = new GradientDrawable();
        content.setShape(GradientDrawable.OVAL);
        content.setColor(SURFACE_2);
        content.setStroke(Math.max(1, dp(context, 1.0f)), OUTLINE);
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(Color.WHITE);
        return new RippleDrawable(ColorStateList.valueOf(RIPPLE), content, mask);
    }

    /** 统一应用 TextView 的字体、字色与行距。 */
    public static TextView text(TextView tv, float sp, int color, boolean medium) {
        tv.setTextSize(sp);
        tv.setTextColor(color);
        tv.setTypeface(medium ? medium() : regular());
        tv.setIncludeFontPadding(false);
        return tv;
    }

    /** 统一窗口系统栏颜色，让状态栏/导航栏与界面底色融为一体。 */
    public static void styleWindow(Activity activity) {
        Window window = activity.getWindow();
        window.setStatusBarColor(BG);
        window.setNavigationBarColor(BG);
        if (Build.VERSION.SDK_INT >= 28) {
            window.setNavigationBarDividerColor(BG);
            window.getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
    }

    /** 适配宽屏的弹窗宽度：不超过设计上限，也不超出屏宽的 88%。 */
    public static int dialogWidthPx(Activity activity, float maxDp) {
        int widthPixels = activity.getResources().getDisplayMetrics().widthPixels;
        return Math.min(dp(activity, maxDp), (int) (widthPixels * 0.88f));
    }

    /** 屏幕底色：自上而下由深蓝灰过渡到近黑，与车机暗色主题一致。 */
    public static GradientDrawable screenBg(Context context) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{BG_TOP, BG_BOTTOM});
        g.setShape(GradientDrawable.RECTANGLE);
        return g;
    }

    public static ColorDrawable transparent() {
        return new ColorDrawable(Color.TRANSPARENT);
    }
}
