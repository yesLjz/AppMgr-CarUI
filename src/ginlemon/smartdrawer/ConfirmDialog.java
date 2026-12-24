package ginlemon.smartdrawer;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class ConfirmDialog {
    private ConfirmDialog() {
    }

    public static void show(Activity activity, String str, String str2, final Runnable runnable) {
        final ViewGroup viewGroup = (ViewGroup) activity.getWindow().getDecorView().findViewById(android.R.id.content);
        if (viewGroup == null) {
            return;
        }
        final FrameLayout scrim = new FrameLayout(activity);
        scrim.setBackgroundColor(UiKit.SCRIM);
        scrim.setClickable(true);
        scrim.setAlpha(0.0f);
        viewGroup.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiUtil.dp(activity, 28.0f), UiUtil.dp(activity, 26.0f), UiUtil.dp(activity, 28.0f), UiUtil.dp(activity, 24.0f));
        card.setBackground(UiKit.cardBg(activity));
        card.setElevation(UiUtil.dp(activity, 16.0f));
        int width = UiKit.dialogWidthPx(activity, 520.0f);
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(width, -2, 17);
        scrim.addView(card, cardLp);

        TextView title = new TextView(activity);
        title.setText(str);
        UiKit.text(title, 22.0f, UiKit.TEXT, true);
        title.setGravity(17);
        card.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView msg = new TextView(activity);
        msg.setText(str2);
        UiKit.text(msg, 16.0f, UiKit.TEXT_2, false);
        msg.setGravity(17);
        msg.setLineSpacing(UiUtil.dp(activity, 4.0f), 1.0f);
        LinearLayout.LayoutParams msgLp = new LinearLayout.LayoutParams(-1, -2);
        msgLp.topMargin = UiUtil.dp(activity, 14.0f);
        card.addView(msg, msgLp);

        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(17);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
        rowLp.topMargin = UiUtil.dp(activity, 26.0f);
        card.addView(btnRow, rowLp);

        TextView cancel = secondaryButton(activity, activity.getString(R.string.cancel));
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, -2, 1.0f);
        lp1.rightMargin = UiUtil.dp(activity, 8.0f);
        btnRow.addView(cancel, lp1);

        TextView confirm = primaryButton(activity, activity.getString(R.string.confirm));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, -2, 1.0f);
        lp2.leftMargin = UiUtil.dp(activity, 8.0f);
        btnRow.addView(confirm, lp2);

        final Runnable dismiss = new Runnable() { // from class: ginlemon.smartdrawer.ConfirmDialog.1
            @Override // java.lang.Runnable
            public void run() {
                viewGroup.removeView(scrim);
            }
        };
        cancel.setOnClickListener(new View.OnClickListener() { // from class: ginlemon.smartdrawer.ConfirmDialog.2
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                dismiss.run();
            }
        });
        confirm.setOnClickListener(new View.OnClickListener() { // from class: ginlemon.smartdrawer.ConfirmDialog.3
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                dismiss.run();
                if (runnable != null) {
                    runnable.run();
                }
            }
        });
        scrim.animate().alpha(1.0f).setDuration(180L).start();
    }

    private static LinearLayout.LayoutParams lpWrap() {
        return new LinearLayout.LayoutParams(-1, -2);
    }

    /** 主按钮：车机系统蓝填充、深色文字、全圆角药丸形、56dp 触控高度。 */
    static TextView primaryButton(Activity activity, String str) {
        return makeButton(activity, str, true);
    }

    /** 次按钮：石灰色表面 + 描边、浅色文字。 */
    static TextView secondaryButton(Activity activity, String str) {
        return makeButton(activity, str, false);
    }

    private static TextView makeButton(Activity activity, String str, boolean primary) {
        TextView textView = new TextView(activity);
        textView.setText(str);
        UiKit.text(textView, 18.0f, primary ? UiKit.ON_ACCENT : UiKit.TEXT, true);
        textView.setGravity(17);
        int hPad = UiUtil.dp(activity, 20.0f);
        int vPad = UiUtil.dp(activity, 15.0f);
        textView.setPadding(hPad, vPad, hPad, vPad);
        textView.setMinHeight(UiUtil.dp(activity, 56.0f));
        GradientDrawable content = primary ? UiKit.primaryBg(activity) : UiKit.secondaryBg(activity);
        Drawable mask = UiKit.round(activity, 0xFFFFFFFF, 28.0f, 0, 0);
        RippleDrawable ripple = new RippleDrawable(ColorStateList.valueOf(primary ? 0x40FFFFFF : UiKit.RIPPLE), content, mask);
        textView.setBackground(ripple);
        textView.setClickable(true);
        textView.setFocusable(true);
        return textView;
    }
}
