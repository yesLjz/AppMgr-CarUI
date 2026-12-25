package ginlemon.smartdrawer;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * 设置弹窗：标题 + 可滚动内容区 + 固定底部操作栏。
 * 当内容超出可用高度时仅中间区域滚动，取消/确定始终可见。
 * 图标大小滑杆拖动时实时回调预览；取消/返回键会回调 onCancel 以便调用方撤回预览。
 */
public final class SettingsDialog {
    private static final ColorStateList CHECK_TINT = new ColorStateList(
            new int[][]{new int[]{16842912}, new int[]{}},
            new int[]{UiKit.ACCENT, UiKit.UNCHECKED});
    /** 设置弹窗遮罩稍浅，拖动图标滑杆时可透出后方网格实时预览。 */
    private static final int SCRIM_SOFT = 0x73000000;

    public interface Callback {
        void onResult(boolean showSystem, boolean showSelf, boolean showHidden, boolean finishOnLaunch, boolean killSystemApps, int iconLevel);

        /** 拖动滑杆时实时预览图标大小（尚未保存）。 */
        void onPreviewIconLevel(int iconLevel);

        /** 取消（按钮或返回键）：调用方需撤回预览。 */
        void onCancel();

        /** 隐藏应用被恢复后回调（调用方刷新网格）。 */
        void onHiddenAppsChanged();
    }

    /** 弹窗外壳句柄：用于返回键拦截与关闭。 */
    public static final class Handle {
        private final ViewGroup root;
        private final FrameLayout scrim;
        private final Callback callback;
        private boolean showing = true;

        Handle(ViewGroup root, FrameLayout scrim, Callback callback) {
            this.root = root;
            this.scrim = scrim;
            this.callback = callback;
        }

        public boolean isShowing() {
            return this.showing;
        }

        void finish(boolean confirmed) {
            if (!this.showing) {
                return;
            }
            this.showing = false;
            try {
                this.root.removeView(this.scrim);
            } catch (Throwable ignored) {
            }
            if (!confirmed && this.callback != null) {
                this.callback.onCancel();
            }
        }

        public void cancel() {
            finish(false);
        }
    }

    private SettingsDialog() {
    }

    public static Handle show(final Activity activity, boolean showSystem, boolean showSelf, boolean showHidden, boolean finishOnLaunch, boolean killSystemApps, int iconLevel, final Callback callback) {
        final ViewGroup root = (ViewGroup) activity.getWindow().getDecorView().findViewById(android.R.id.content);
        if (root == null) {
            return null;
        }
        DisplayMetrics dm = activity.getResources().getDisplayMetrics();

        final FrameLayout scrim = new FrameLayout(activity);
        scrim.setBackgroundColor(SCRIM_SOFT);
        scrim.setClickable(true);
        scrim.setAlpha(0.0f);
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        final Handle handle = new Handle(root, scrim, callback);

        final LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        int padH = UiKit.dp(activity, 24.0f);
        int padT = UiKit.dp(activity, 10.0f);
        int padB = UiKit.dp(activity, 10.0f);
        card.setPadding(padH, padT, padH, padB);
        card.setBackground(UiKit.cardBg(activity));
        card.setElevation(UiUtil.dp(activity, 16.0f));
        int cardW = UiKit.dialogWidthPx(activity, 640.0f);
        scrim.addView(card, new FrameLayout.LayoutParams(cardW, -2, 17));

        // 标题
        TextView title = new TextView(activity);
        title.setText(activity.getString(R.string.settings));
        UiKit.text(title, 19.0f, UiKit.TEXT, true);
        title.setGravity(17);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(-1, -2);
        titleLp.bottomMargin = UiKit.dp(activity, 4.0f);
        card.addView(title, titleLp);

        final boolean[] flags = {showSystem, showSelf, showHidden, finishOnLaunch, killSystemApps};
        int startLevel = iconLevel >= 1 && iconLevel <= PagedGridView.MAX_LEVEL ? iconLevel : PagedGridView.DEFAULT_LEVEL;
        final int[] level = {startLevel};

        final ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        final LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        card.addView(scroll, new LinearLayout.LayoutParams(-1, -2));

        addCheckRow(content, activity, activity.getString(R.string.show_system_apps), flags, 0);
        addCheckRow(content, activity, activity.getString(R.string.show_self_apps), flags, 1);
        addCheckRow(content, activity, activity.getString(R.string.show_hidden_apps), flags, 2);
        addCheckRow(content, activity, activity.getString(R.string.finish_on_launch), flags, 3);
        addCheckRow(content, activity, activity.getString(R.string.kill_system_apps), flags, 4);

        // 隐藏应用管理入口
        final TextView hiddenSummary = new TextView(activity);
        addManageRow(content, activity, hiddenSummary, new Runnable() { // from class: ginlemon.smartdrawer.SettingsDialog.ManageHidden
            @Override // java.lang.Runnable
            public void run() {
                HiddenAppsDialog.show(activity, new Runnable() { // from class: ginlemon.smartdrawer.SettingsDialog.HiddenChanged
                    @Override // java.lang.Runnable
                    public void run() {
                        if (callback != null) {
                            callback.onHiddenAppsChanged();
                        }
                    }
                }, new Runnable() { // from class: ginlemon.smartdrawer.SettingsDialog.HiddenDismissed
                    @Override // java.lang.Runnable
                    public void run() {
                        refreshHiddenSummary(activity, hiddenSummary);
                    }
                });
            }
        });
        refreshHiddenSummary(activity, hiddenSummary);

        // 自启动管理入口
        addNavRow(content, activity, R.drawable.ic_autostart, activity.getString(R.string.autostart_manage),
                activity.getString(R.string.autostart_manage_summary), new Runnable() { // from class: ginlemon.smartdrawer.SettingsDialog.ManageAutoStart
                    @Override // java.lang.Runnable
                    public void run() {
                        AutoStartDialog.show(activity, null);
                    }
                });

        // 图标大小（实时预览 + 恢复默认）
        LinearLayout sizeBlock = new LinearLayout(activity);
        sizeBlock.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(-1, -2);
        sbLp.topMargin = UiKit.dp(activity, 8.0f);
        content.addView(sizeBlock, sbLp);
        final TextView sizeLabel = new TextView(activity);
        UiKit.text(sizeLabel, 14.0f, UiKit.TEXT_3, false);
        updateSizeLabel(activity, sizeLabel, level[0]);

        LinearLayout sizeHeader = new LinearLayout(activity);
        sizeHeader.setOrientation(LinearLayout.HORIZONTAL);
        sizeHeader.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        labelLp.leftMargin = UiKit.dp(activity, 8.0f);
        sizeHeader.addView(sizeLabel, labelLp);

        TextView reset = new TextView(activity);
        reset.setText(R.string.icon_size_reset);
        UiKit.text(reset, 14.0f, UiKit.ACCENT, true);
        reset.setGravity(Gravity.CENTER);
        int rPadH = UiKit.dp(activity, 14.0f);
        int rPadV = UiKit.dp(activity, 8.0f);
        reset.setPadding(rPadH, rPadV, rPadH, rPadV);
        reset.setMinHeight(UiKit.dp(activity, 36.0f));
        reset.setBackground(UiKit.rippleRound(activity, UiKit.SURFACE_2, 18.0f, UiKit.OUTLINE, 1.0f, UiKit.RIPPLE));
        reset.setClickable(true);
        sizeHeader.addView(reset, new LinearLayout.LayoutParams(-2, -2));
        sizeBlock.addView(sizeHeader, new LinearLayout.LayoutParams(-1, -2));

        final SeekBar seekBar = new SeekBar(activity);
        seekBar.setMax(PagedGridView.MAX_LEVEL - 1);
        seekBar.setProgress(level[0] - 1);
        ColorStateList accent = ColorStateList.valueOf(UiKit.ACCENT);
        seekBar.setThumbTintList(accent);
        seekBar.setProgressTintList(accent);
        seekBar.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF33445A));
        LinearLayout.LayoutParams seekLp = new LinearLayout.LayoutParams(-1, UiKit.dp(activity, 34.0f));
        sizeBlock.addView(seekBar, seekLp);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onStartTrackingTouch(SeekBar seekBar2) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar2) {
            }

            @Override
            public void onProgressChanged(SeekBar seekBar2, int progress, boolean fromUser) {
                int next = progress + 1;
                if (level[0] == next) {
                    return;
                }
                level[0] = next;
                SettingsDialog.updateSizeLabel(activity, sizeLabel, next);
                if (callback != null) {
                    callback.onPreviewIconLevel(next);
                }
            }
        });
        reset.setOnClickListener(new View.OnClickListener() { // from class: ginlemon.smartdrawer.SettingsDialog.ResetSize
            @Override
            public void onClick(View view) {
                seekBar.setProgress(PagedGridView.DEFAULT_LEVEL - 1);
            }
        });

        // 底部操作栏（固定可见）
        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(17);
        LinearLayout.LayoutParams actionsLp = new LinearLayout.LayoutParams(-1, -2);
        actionsLp.topMargin = UiKit.dp(activity, 6.0f);
        card.addView(actions, actionsLp);
        TextView cancel = makeAction(activity, activity.getString(R.string.cancel), false);
        LinearLayout.LayoutParams lp3 = new LinearLayout.LayoutParams(0, -2, 1.0f);
        lp3.rightMargin = UiKit.dp(activity, 7.0f);
        actions.addView(cancel, lp3);
        TextView confirm = makeAction(activity, activity.getString(R.string.confirm), true);
        LinearLayout.LayoutParams lp4 = new LinearLayout.LayoutParams(0, -2, 1.0f);
        lp4.leftMargin = UiKit.dp(activity, 7.0f);
        actions.addView(confirm, lp4);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                handle.finish(false);
            }
        });
        confirm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                handle.finish(true);
                if (callback != null) {
                    callback.onResult(flags[0], flags[1], flags[2], flags[3], flags[4], level[0]);
                }
            }
        });

        // 自适应：内容放得下则卡片包紧内容；放不下只滚动内容区
        int innerW = cardW - padH * 2;
        int titleH = measureHeight(title, innerW) + titleLp.bottomMargin;
        int actionsH = measureHeight(actions, innerW) + actionsLp.topMargin;
        int contentH = measureHeight(content, innerW);
        int rootH = root.getHeight() > 0 ? root.getHeight() : dm.heightPixels;
        int avail = Math.round(rootH * 0.94f);
        int maxContent = avail - padT - padB - titleH - actionsH;
        if (contentH > maxContent) {
            LinearLayout.LayoutParams slp = (LinearLayout.LayoutParams) scroll.getLayoutParams();
            slp.height = Math.max(UiKit.dp(activity, 88.0f), maxContent);
            scroll.setLayoutParams(slp);
            scroll.setVerticalScrollBarEnabled(true);
            scroll.setScrollbarFadingEnabled(false);
        }

        scrim.animate().alpha(1.0f).setDuration(180L).start();
        return handle;
    }

    private static void refreshHiddenSummary(Activity activity, TextView summary) {
        int count = AppConfig.getHiddenSet(activity).size();
        if (count > 0) {
            summary.setText(activity.getString(R.string.hidden_manage_summary, Integer.valueOf(count)));
        } else {
            summary.setText(R.string.hidden_manage_none);
        }
    }

    private static void addNavRow(LinearLayout parent, Activity activity, int iconRes, String labelText, String summaryText, final Runnable onClick) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(UiKit.dp(activity, 52.0f));
        row.setPadding(UiKit.dp(activity, 10.0f), UiKit.dp(activity, 6.0f), UiKit.dp(activity, 10.0f), UiKit.dp(activity, 6.0f));
        row.setBackground(UiKit.rippleRound(activity, 0x00000000, 14.0f, 0, 0, UiKit.RIPPLE));
        row.setClickable(true);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
        rowLp.topMargin = UiKit.dp(activity, 6.0f);
        parent.addView(row, rowLp);

        ImageView icon = new ImageView(activity);
        icon.setImageResource(iconRes);
        icon.setColorFilter(UiKit.TEXT_2);
        row.addView(icon, new LinearLayout.LayoutParams(UiKit.dp(activity, 24.0f), UiKit.dp(activity, 24.0f)));

        TextView label = new TextView(activity);
        label.setText(labelText);
        UiKit.text(label, 16.0f, UiKit.TEXT, false);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        labelLp.leftMargin = UiKit.dp(activity, 10.0f);
        row.addView(label, labelLp);

        TextView summary = new TextView(activity);
        summary.setText(summaryText);
        UiKit.text(summary, 14.0f, UiKit.TEXT_3, false);
        row.addView(summary, new LinearLayout.LayoutParams(-2, -2));

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                onClick.run();
            }
        });
    }

    private static void addManageRow(LinearLayout parent, Activity activity, TextView summary, final Runnable onClick) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(UiKit.dp(activity, 52.0f));
        row.setPadding(UiKit.dp(activity, 10.0f), UiKit.dp(activity, 6.0f), UiKit.dp(activity, 10.0f), UiKit.dp(activity, 6.0f));
        row.setBackground(UiKit.rippleRound(activity, 0x00000000, 14.0f, 0, 0, UiKit.RIPPLE));
        row.setClickable(true);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
        rowLp.topMargin = UiKit.dp(activity, 6.0f);
        parent.addView(row, rowLp);

        ImageView icon = new ImageView(activity);
        icon.setImageResource(R.drawable.ic_visibility_off);
        icon.setColorFilter(UiKit.TEXT_2);
        row.addView(icon, new LinearLayout.LayoutParams(UiKit.dp(activity, 24.0f), UiKit.dp(activity, 24.0f)));

        TextView label = new TextView(activity);
        label.setText(R.string.hidden_manage);
        UiKit.text(label, 16.0f, UiKit.TEXT, false);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        labelLp.leftMargin = UiKit.dp(activity, 10.0f);
        row.addView(label, labelLp);

        UiKit.text(summary, 14.0f, UiKit.TEXT_3, false);
        row.addView(summary, new LinearLayout.LayoutParams(-2, -2));

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                onClick.run();
            }
        });
    }

    private static int measureHeight(View view, int width) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        return view.getMeasuredHeight();
    }

    private static void addCheckRow(LinearLayout parent, Activity activity, String str, final boolean[] flags, final int index) {
        final LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(UiKit.dp(activity, 46.0f));
        row.setPadding(UiKit.dp(activity, 10.0f), UiKit.dp(activity, 4.0f), UiKit.dp(activity, 10.0f), UiKit.dp(activity, 4.0f));
        row.setBackground(UiKit.rippleRound(activity, 0x00000000, 14.0f, 0, 0, UiKit.RIPPLE));
        row.setClickable(true);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
        rowLp.topMargin = 0;
        parent.addView(row, rowLp);

        final CheckBox checkBox = new CheckBox(activity);
        checkBox.setChecked(flags[index]);
        checkBox.setButtonTintList(CHECK_TINT);
        checkBox.setClickable(false);
        checkBox.setFocusable(false);
        checkBox.setPadding(0, 0, 0, 0);
        row.addView(checkBox, new LinearLayout.LayoutParams(UiKit.dp(activity, 32.0f), UiKit.dp(activity, 32.0f)));

        TextView label = new TextView(activity);
        label.setText(str);
        UiKit.text(label, 16.0f, UiKit.TEXT, false);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        labelLp.leftMargin = UiKit.dp(activity, 8.0f);
        row.addView(label, labelLp);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                boolean next = !flags[index];
                flags[index] = next;
                checkBox.setChecked(next);
            }
        });
    }

    /** 弹窗内的操作按钮：48dp 触控高度，主按钮系统蓝 / 次按钮描边。 */
    private static TextView makeAction(Activity activity, String str, boolean primary) {
        TextView textView = new TextView(activity);
        textView.setText(str);
        UiKit.text(textView, 17.0f, primary ? UiKit.ON_ACCENT : UiKit.TEXT, true);
        textView.setGravity(17);
        int hPad = UiKit.dp(activity, 18.0f);
        int vPad = UiKit.dp(activity, 12.0f);
        textView.setPadding(hPad, vPad, hPad, vPad);
        textView.setMinHeight(UiKit.dp(activity, 48.0f));
        GradientDrawable content = primary ? UiKit.primaryBg(activity) : UiKit.secondaryBg(activity);
        Drawable mask = UiKit.round(activity, 0xFFFFFFFF, 28.0f, 0, 0);
        RippleDrawable ripple = new RippleDrawable(
                ColorStateList.valueOf(primary ? 0x40FFFFFF : UiKit.RIPPLE), content, mask);
        textView.setBackground(ripple);
        textView.setClickable(true);
        textView.setFocusable(true);
        return textView;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void updateSizeLabel(Activity activity, TextView textView, int i) {
        textView.setText(activity.getString(R.string.icon_size_label, new Object[]{PagedGridView.LEVEL_NAMES[i - 1], Integer.valueOf(i), Integer.valueOf(PagedGridView.MAX_LEVEL)}));
    }
}
