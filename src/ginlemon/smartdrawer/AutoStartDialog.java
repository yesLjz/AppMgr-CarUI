package ginlemon.smartdrawer;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

/**
 * 自启动管理：列出带开机启动广播接收器的应用，按系统真实组件状态展示允许/禁止/部分禁止。
 * 用户应用可切换；系统应用与受保护应用只读；状态读取不依赖本应用自己的配置记录。
 */
public final class AutoStartDialog {
    private static Controller current;

    private AutoStartDialog() {
    }

    /** 返回键优先关闭本弹窗；未显示返回 false。 */
    public static boolean dismissTop() {
        Controller controller = current;
        if (controller == null) {
            return false;
        }
        controller.close();
        return true;
    }

    public static void show(Activity activity, Runnable onDismiss) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        ViewGroup root = (ViewGroup) activity.getWindow().getDecorView().findViewById(android.R.id.content);
        if (root == null) {
            return;
        }
        if (current != null) {
            current.close();
        }
        Controller controller = new Controller(activity, root, onDismiss);
        current = controller;
        controller.build();
    }

    private static final class Controller {
        private final Activity activity;
        private final ViewGroup root;
        private final Runnable onDismiss;
        private FrameLayout scrim;
        private ScrollView scroll;
        private LinearLayout listContainer;
        private TextView title;
        private TextView summary;
        private TextView hint;
        private TextView permissionWarn;
        private TextView closeBtn;
        private int innerW;
        private int padT;
        private int padB;
        private boolean closed;
        private boolean loading;
        private boolean busy;
        private boolean canModify;

        Controller(Activity activity, ViewGroup root, Runnable onDismiss) {
            this.activity = activity;
            this.root = root;
            this.onDismiss = onDismiss;
        }

        void build() {
            int padH = UiKit.dp(activity, 24.0f);
            padT = UiKit.dp(activity, 16.0f);
            padB = UiKit.dp(activity, 14.0f);
            int cardW = UiKit.dialogWidthPx(activity, 640.0f);
            innerW = cardW - padH * 2;

            scrim = new FrameLayout(activity);
            scrim.setBackgroundColor(UiKit.SCRIM);
            scrim.setClickable(true);
            scrim.setAlpha(0.0f);
            root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

            LinearLayout card = new LinearLayout(activity);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(padH, padT, padH, padB);
            card.setBackground(UiKit.cardBg(activity));
            card.setElevation(UiKit.dp(activity, 16.0f));
            scrim.addView(card, new FrameLayout.LayoutParams(cardW, -2, 17));

            title = new TextView(activity);
            title.setText(R.string.autostart_manage_title);
            UiKit.text(title, 19.0f, UiKit.TEXT, true);
            title.setGravity(Gravity.CENTER);
            card.addView(title, new LinearLayout.LayoutParams(-1, -2));

            summary = new TextView(activity);
            UiKit.text(summary, 14.0f, UiKit.TEXT_2, false);
            summary.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams summaryLp = new LinearLayout.LayoutParams(-1, -2);
            summaryLp.topMargin = UiKit.dp(activity, 6.0f);
            card.addView(summary, summaryLp);

            hint = new TextView(activity);
            hint.setText(R.string.autostart_hint);
            UiKit.text(hint, 13.0f, UiKit.TEXT_3, false);
            hint.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(-1, -2);
            hintLp.topMargin = UiKit.dp(activity, 4.0f);
            card.addView(hint, hintLp);

            permissionWarn = new TextView(activity);
            permissionWarn.setText(R.string.autostart_no_permission);
            UiKit.text(permissionWarn, 13.0f, UiKit.DANGER, false);
            permissionWarn.setGravity(Gravity.CENTER);
            permissionWarn.setVisibility(View.GONE);
            LinearLayout.LayoutParams warnLp = new LinearLayout.LayoutParams(-1, -2);
            warnLp.topMargin = UiKit.dp(activity, 6.0f);
            card.addView(permissionWarn, warnLp);

            scroll = new ScrollView(activity);
            scroll.setFillViewport(false);
            scroll.setVerticalScrollBarEnabled(false);
            scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
            listContainer = new LinearLayout(activity);
            listContainer.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(listContainer, new FrameLayout.LayoutParams(-1, -2));
            LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(-1, -2);
            scrollLp.topMargin = UiKit.dp(activity, 6.0f);
            card.addView(scroll, scrollLp);

            closeBtn = makePrimaryButton();
            closeBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    close();
                }
            });
            LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(-1, -2);
            closeLp.topMargin = UiKit.dp(activity, 12.0f);
            card.addView(closeBtn, closeLp);

            showLoading();
            scrim.animate().alpha(1.0f).setDuration(180L).start();
            refresh();
        }

        private void showLoading() {
            listContainer.removeAllViews();
            TextView tv = new TextView(activity);
            tv.setText(R.string.autostart_loading);
            UiKit.text(tv, 16.0f, UiKit.TEXT_3, false);
            tv.setGravity(Gravity.CENTER);
            int v = UiKit.dp(activity, 30.0f);
            tv.setPadding(0, v, 0, v);
            listContainer.addView(tv, new LinearLayout.LayoutParams(-1, -2));
            summary.setText(R.string.autostart_loading);
            applyListHeight();
        }

        void refresh() {
            if (loading) {
                return;
            }
            loading = true;
            final Context appCtx = activity.getApplicationContext();
            AppsRepo.LOADER.execute(new Runnable() {
                @Override
                public void run() {
                    final AutoStartRepo.Snapshot snapshot = AutoStartRepo.load(appCtx);
                    activity.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            loading = false;
                            if (closed || activity.isFinishing()) {
                                return;
                            }
                            render(snapshot);
                        }
                    });
                }
            });
        }

        private void render(AutoStartRepo.Snapshot snapshot) {
            canModify = snapshot.canModify;
            permissionWarn.setVisibility(canModify ? View.GONE : View.VISIBLE);
            List<AutoStartRepo.AppEntry> users = new ArrayList<>();
            List<AutoStartRepo.AppEntry> systems = new ArrayList<>();
            for (AutoStartRepo.AppEntry app : snapshot.apps) {
                if (app.isSystem) {
                    systems.add(app);
                } else {
                    users.add(app);
                }
            }
            summary.setText(activity.getString(R.string.autostart_summary,
                    Integer.valueOf(snapshot.apps.size()), Integer.valueOf(users.size()),
                    Integer.valueOf(systems.size())));
            listContainer.removeAllViews();
            if (snapshot.apps.isEmpty()) {
                TextView empty = new TextView(activity);
                empty.setText(R.string.autostart_empty);
                UiKit.text(empty, 16.0f, UiKit.TEXT_3, false);
                empty.setGravity(Gravity.CENTER);
                int v = UiKit.dp(activity, 32.0f);
                empty.setPadding(0, v, 0, v);
                listContainer.addView(empty, new LinearLayout.LayoutParams(-1, -2));
            } else {
                Drawable fallback = null;
                try {
                    fallback = activity.getPackageManager().getDefaultActivityIcon();
                } catch (Throwable ignored) {
                }
                if (!users.isEmpty()) {
                    listContainer.addView(sectionHeader(activity.getString(R.string.autostart_section_user,
                            Integer.valueOf(users.size()))), new LinearLayout.LayoutParams(-1, -2));
                    for (AutoStartRepo.AppEntry app : users) {
                        listContainer.addView(buildRow(app, fallback), new LinearLayout.LayoutParams(-1, -2));
                    }
                }
                if (!systems.isEmpty()) {
                    listContainer.addView(sectionHeader(activity.getString(R.string.autostart_section_system,
                            Integer.valueOf(systems.size()))), new LinearLayout.LayoutParams(-1, -2));
                    for (AutoStartRepo.AppEntry app : systems) {
                        listContainer.addView(buildRow(app, fallback), new LinearLayout.LayoutParams(-1, -2));
                    }
                }
            }
            applyListHeight();
        }

        private View sectionHeader(String text) {
            TextView tv = new TextView(activity);
            tv.setText(text);
            UiKit.text(tv, 13.0f, UiKit.TEXT_3, true);
            int h = UiKit.dp(activity, 14.0f);
            int v = UiKit.dp(activity, 8.0f);
            tv.setPadding(h, v, h, v);
            return tv;
        }

        private View buildRow(final AutoStartRepo.AppEntry app, Drawable fallback) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(UiKit.dp(activity, 66.0f));
            row.setPadding(UiKit.dp(activity, 8.0f), UiKit.dp(activity, 6.0f), UiKit.dp(activity, 8.0f), UiKit.dp(activity, 6.0f));

            ImageView icon = new ImageView(activity);
            icon.setImageDrawable(app.icon != null ? app.icon : fallback);
            row.addView(icon, new LinearLayout.LayoutParams(UiKit.dp(activity, 44.0f), UiKit.dp(activity, 44.0f)));

            LinearLayout textCol = new LinearLayout(activity);
            textCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, -2, 1.0f);
            colLp.leftMargin = UiKit.dp(activity, 14.0f);
            row.addView(textCol, colLp);

            LinearLayout nameRow = new LinearLayout(activity);
            nameRow.setOrientation(LinearLayout.HORIZONTAL);
            nameRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView name = new TextView(activity);
            name.setText(app.label);
            UiKit.text(name, 17.0f, UiKit.TEXT, true);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setMaxWidth(UiKit.dp(activity, 210.0f));
            nameRow.addView(name, new LinearLayout.LayoutParams(-2, -2));
            addChip(nameRow, activity.getString(stateLabel(app.state)), stateBg(app.state), stateFg(app.state));
            if (app.isSystem) {
                addChip(nameRow, activity.getString(R.string.autostart_system_tag), 0x14FFFFFF, UiKit.TEXT_3);
            } else if (app.isProtected) {
                addChip(nameRow, activity.getString(R.string.autostart_protected_tag), 0x14FFFFFF, UiKit.TEXT_3);
            }
            textCol.addView(nameRow, new LinearLayout.LayoutParams(-1, -2));

            TextView sub = new TextView(activity);
            if (app.state == AutoStartRepo.STATE_PARTIAL) {
                sub.setText(activity.getString(R.string.autostart_sub_partial, app.packageName,
                        Integer.valueOf(app.disabled), Integer.valueOf(app.total)));
            } else {
                sub.setText(activity.getString(R.string.autostart_sub, app.packageName, Integer.valueOf(app.total)));
            }
            UiKit.text(sub, 12.0f, UiKit.TEXT_3, false);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1, -2);
            subLp.topMargin = UiKit.dp(activity, 3.0f);
            textCol.addView(sub, subLp);

            LinearLayout.LayoutParams actionLp = new LinearLayout.LayoutParams(UiKit.dp(activity, 68.0f), UiKit.dp(activity, 40.0f));
            actionLp.leftMargin = UiKit.dp(activity, 10.0f);
            if (app.canToggle()) {
                final boolean blocked = app.state == AutoStartRepo.STATE_BLOCKED;
                TextView btn = makeSmallButton(activity.getString(blocked ? R.string.autostart_action_allow : R.string.autostart_action_block), !blocked);
                btn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        toggle(app);
                    }
                });
                row.addView(btn, actionLp);
            } else {
                TextView ro = new TextView(activity);
                int label = app.isSystem ? R.string.autostart_readonly
                        : (app.isProtected ? R.string.autostart_protected_tag : R.string.autostart_state_app_disabled);
                ro.setText(label);
                UiKit.text(ro, 14.0f, UiKit.TEXT_3, false);
                ro.setGravity(Gravity.CENTER);
                row.addView(ro, actionLp);
            }
            return row;
        }

        private void toggle(final AutoStartRepo.AppEntry app) {
            android.util.Log.i("AutoStartMgr", "toggle click busy=" + busy + " app=" + (app == null ? "null" : (app.packageName + " canToggle=" + app.canToggle() + " state=" + app.state)) + " canModify=" + canModify + " receivers=" + (app == null ? 0 : app.receivers.size()));
            if (busy || app == null || !app.canToggle()) {
                return;
            }
            if (!canModify) {
                android.util.Log.i("AutoStartMgr", "no modify permission -> toast");
                Toast.makeText(activity, R.string.autostart_modify_no_permission, Toast.LENGTH_SHORT).show();
                return;
            }
            final boolean block = app.state != AutoStartRepo.STATE_BLOCKED;
            final String label = app.label;
            final Context appCtx = activity.getApplicationContext();
            busy = true;
            AppsRepo.LOADER.execute(new Runnable() {
                @Override
                public void run() {
                    final int result = AutoStartRepo.setBlocked(appCtx, app.packageName, app.receivers, block);
                    android.util.Log.i("AutoStartMgr", "setBlocked " + app.packageName + " block=" + block + " result=" + result);
                    activity.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            busy = false;
                            if (closed || activity.isFinishing()) {
                                return;
                            }
                            int msg;
                            if (result == AutoStartRepo.RESULT_SECURITY) {
                                msg = R.string.autostart_modify_no_permission;
                            } else if (result == AutoStartRepo.RESULT_OK) {
                                msg = block ? R.string.autostart_blocked_done : R.string.autostart_allowed_done;
                            } else if (result == AutoStartRepo.RESULT_PARTIAL) {
                                msg = R.string.autostart_modify_partial;
                            } else {
                                msg = R.string.autostart_modify_failed;
                            }
                            Toast.makeText(activity, activity.getString(msg, label), Toast.LENGTH_SHORT).show();
                            refresh();
                        }
                    });
                }
            });
        }

        private void applyListHeight() {
            if (innerW <= 0) {
                return;
            }
            int rootH = root.getHeight() > 0 ? root.getHeight() : activity.getResources().getDisplayMetrics().heightPixels;
            int fixed = padT + padB + measureHeight(title, innerW) + UiKit.dp(activity, 6.0f) + measureHeight(summary, innerW)
                    + UiKit.dp(activity, 4.0f) + measureHeight(hint, innerW) + UiKit.dp(activity, 6.0f)
                    + measureHeight(closeBtn, innerW) + UiKit.dp(activity, 12.0f);
            if (permissionWarn.getVisibility() == View.VISIBLE) {
                fixed += measureHeight(permissionWarn, innerW) + UiKit.dp(activity, 6.0f);
            }
            int maxListH = Math.max(UiKit.dp(activity, 120.0f), Math.round(rootH * 0.90f) - fixed);
            int listH = measureHeight(listContainer, innerW);
            LinearLayout.LayoutParams slp = (LinearLayout.LayoutParams) scroll.getLayoutParams();
            if (listH > maxListH) {
                slp.height = maxListH;
                scroll.setVerticalScrollBarEnabled(true);
                scroll.setScrollbarFadingEnabled(false);
            } else {
                slp.height = -2;
                scroll.setVerticalScrollBarEnabled(false);
            }
            scroll.setLayoutParams(slp);
        }

        private TextView makeSmallButton(String text, boolean danger) {
            TextView button = new TextView(activity);
            button.setText(text);
            UiKit.text(button, 14.0f, danger ? UiKit.DANGER : UiKit.ACCENT, true);
            button.setGravity(Gravity.CENTER);
            button.setPadding(UiKit.dp(activity, 10.0f), 0, UiKit.dp(activity, 10.0f), 0);
            button.setMinHeight(UiKit.dp(activity, 40.0f));
            button.setBackground(UiKit.rippleRound(activity, danger ? 0x26F2B8B5 : UiKit.SURFACE_2, 20.0f,
                    danger ? 0x66F2B8B5 : UiKit.ACCENT, 1.0f, UiKit.RIPPLE));
            button.setClickable(true);
            return button;
        }

        private TextView makePrimaryButton() {
            TextView button = new TextView(activity);
            button.setText(R.string.close);
            UiKit.text(button, 17.0f, UiKit.ON_ACCENT, true);
            button.setGravity(Gravity.CENTER);
            int hPad = UiKit.dp(activity, 18.0f);
            int vPad = UiKit.dp(activity, 12.0f);
            button.setPadding(hPad, vPad, hPad, vPad);
            button.setMinHeight(UiKit.dp(activity, 48.0f));
            button.setClickable(true);
            button.setBackground(new android.graphics.drawable.RippleDrawable(
                    ColorStateList.valueOf(0x40FFFFFF), UiKit.primaryBg(activity),
                    UiKit.round(activity, 0xFFFFFFFF, 28.0f, 0, 0)));
            return button;
        }

        void close() {
            if (closed) {
                return;
            }
            closed = true;
            if (current == this) {
                current = null;
            }
            try {
                root.removeView(scrim);
            } catch (Throwable ignored) {
            }
            if (onDismiss != null) {
                onDismiss.run();
            }
        }
    }

    private static void addChip(LinearLayout row, String text, int bg, int fg) {
        Activity activity = (Activity) row.getContext();
        TextView chip = new TextView(activity);
        chip.setText(text);
        UiKit.text(chip, 11.0f, fg, true);
        chip.setPadding(UiKit.dp(activity, 8.0f), UiKit.dp(activity, 2.0f), UiKit.dp(activity, 8.0f), UiKit.dp(activity, 2.0f));
        chip.setBackground(UiKit.round(activity, bg, 10.0f, 0, 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = UiKit.dp(activity, 6.0f);
        row.addView(chip, lp);
    }

    private static int stateLabel(int state) {
        switch (state) {
            case AutoStartRepo.STATE_ALLOWED:
                return R.string.autostart_state_allowed;
            case AutoStartRepo.STATE_BLOCKED:
                return R.string.autostart_state_blocked;
            case AutoStartRepo.STATE_PARTIAL:
                return R.string.autostart_state_partial;
            default:
                return R.string.autostart_state_app_disabled;
        }
    }

    private static int stateBg(int state) {
        switch (state) {
            case AutoStartRepo.STATE_ALLOWED:
                return 0x1F8AB4F8;
            case AutoStartRepo.STATE_BLOCKED:
                return 0x24F2B8B5;
            case AutoStartRepo.STATE_PARTIAL:
                return 0x24FFD180;
            default:
                return 0x14FFFFFF;
        }
    }

    private static int stateFg(int state) {
        switch (state) {
            case AutoStartRepo.STATE_ALLOWED:
                return UiKit.ACCENT;
            case AutoStartRepo.STATE_BLOCKED:
                return UiKit.DANGER;
            case AutoStartRepo.STATE_PARTIAL:
                return 0xFFFFD180;
            default:
                return UiKit.TEXT_3;
        }
    }

    private static int measureHeight(View view, int width) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        return view.getMeasuredHeight();
    }
}
