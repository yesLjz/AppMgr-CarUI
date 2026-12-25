package ginlemon.smartdrawer;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.TextUtils;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public final class UiUtil {
    public static final int REQ_UNINSTALL = 3001;
    private static String pendingPkg;

    private UiUtil() {
    }

    public static int dp(Activity activity, float f) {
        return (int) ((f * activity.getResources().getDisplayMetrics().density) + 0.5f);
    }

    public static void renderDots(Activity activity, LinearLayout linearLayout, int i, int i2) {
        linearLayout.removeAllViews();
        if (i2 <= 1) {
            return;
        }
        for (int i3 = 0; i3 < i2; i3++) {
            View view = new View(activity);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.RECTANGLE);
            g.setCornerRadius(dp(activity, 4.0f));
            boolean active = i3 == i;
            g.setColor(active ? UiKit.ACCENT : 0x4D8A99B0);
            view.setBackground(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(active ? dp(activity, 22.0f) : dp(activity, 8.0f), dp(activity, 8.0f));
            lp.leftMargin = dp(activity, 4.0f);
            lp.rightMargin = dp(activity, 4.0f);
            view.setLayoutParams(lp);
            linearLayout.addView(view);
        }
    }

    public static boolean launch(Activity activity, AppItem appItem) {
        try {
            Intent intent = new Intent("android.intent.action.MAIN");
            intent.addCategory("android.intent.category.LAUNCHER");
            intent.setComponent(appItem.component);
            intent.addFlags(268451840);
            activity.startActivity(intent);
            return true;
        } catch (Exception unused) {
            Toast.makeText(activity, R.string.app_not_found, Toast.LENGTH_SHORT).show();
            return false;
        }
    }

    /**
     * 排序模式快捷操作面板：置顶 / 上移一位 / 下移一位。
     * 点击后直接移动列表项并保存顺序，不退出排序模式；也避免车机上小图标拖拽难以命中。
     */
    public static void showReorderActions(final Activity activity, final PagedGridView grid, final AppItem appItem) {
        if (activity == null || grid == null || appItem == null) {
            return;
        }
        final int index = grid.indexOf(appItem);
        final int total = grid.itemCount();
        if (index < 0) {
            return;
        }
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(activity, 8), dp(activity, 10), dp(activity, 8), dp(activity, 10));
        card.setBackground(UiKit.cardBg(activity));
        card.setElevation(dp(activity, 16));

        TextView title = new TextView(activity);
        title.setText(appItem.label);
        UiKit.text(title, 20.0f, UiKit.TEXT, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPadding(dp(activity, 18), dp(activity, 10), dp(activity, 18), dp(activity, 4));
        card.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView pos = new TextView(activity);
        pos.setText(activity.getString(R.string.reorder_position, Integer.valueOf(index + 1), Integer.valueOf(total)));
        UiKit.text(pos, 14.0f, UiKit.TEXT_3, false);
        pos.setPadding(dp(activity, 18), 0, dp(activity, 18), dp(activity, 12));
        card.addView(pos, new LinearLayout.LayoutParams(-1, -2));

        View divider = new View(activity);
        divider.setBackgroundColor(UiKit.DIVIDER);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(activity, 1)));
        dlp.leftMargin = dp(activity, 12);
        dlp.rightMargin = dp(activity, 12);
        dlp.bottomMargin = dp(activity, 6);
        card.addView(divider, dlp);

        if (index > 0) {
            addMoveAction(activity, dialog, card, R.drawable.ic_top, activity.getString(R.string.reorder_top), grid, index, 0);
            addMoveAction(activity, dialog, card, R.drawable.ic_up, activity.getString(R.string.reorder_up), grid, index, index - 1);
        }
        if (index < total - 1) {
            addMoveAction(activity, dialog, card, R.drawable.ic_down, activity.getString(R.string.reorder_down), grid, index, index + 1);
        }

        dialog.setContentView(card);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.width = Math.min(dp(activity, 520.0f), (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.86f));
            lp.dimAmount = 0.6f;
            window.setAttributes(lp);
        }
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();
    }

    private static void addMoveAction(final Activity activity, final Dialog dialog, LinearLayout card, int iconRes, String label, final PagedGridView grid, final int from, final int to) {
        addAction(activity, dialog, card, iconRes, label, false, new Runnable() { // from class: ginlemon.smartdrawer.UiUtil.moveAction
            @Override // java.lang.Runnable
            public void run() {
                if (grid.moveItem(from, to)) {
                    int res = to == 0 ? R.string.reorder_moved_top : (to < from ? R.string.reorder_moved_up : R.string.reorder_moved_down);
                    Toast.makeText(activity, res, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    /**
     * 长按应用弹出的操作面板：改为居中卡片列表，与设置/确认弹窗同一套圆角、配色与触控尺寸。
     * 功能、顺序与文案与原 PopupMenu 一致（隐藏/显示 -> 调整位置 -> 应用信息 -> 卸载）。
     */
    public static void showAppPopup(final Activity activity, final AppItem appItem, View view, final Runnable runnable, final Runnable runnable2) {
        if (appItem.isFolder && runnable2 == null) {
            return;
        }
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(activity, 8), dp(activity, 10), dp(activity, 8), dp(activity, 10));
        card.setBackground(UiKit.cardBg(activity));
        card.setElevation(dp(activity, 16));

        TextView title = new TextView(activity);
        title.setText(appItem.label);
        UiKit.text(title, 20.0f, UiKit.TEXT, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPadding(dp(activity, 18), dp(activity, 10), dp(activity, 18), dp(activity, 12));
        card.addView(title, new LinearLayout.LayoutParams(-1, -2));

        View divider = new View(activity);
        divider.setBackgroundColor(UiKit.DIVIDER);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(activity, 1)));
        dlp.leftMargin = dp(activity, 12);
        dlp.rightMargin = dp(activity, 12);
        dlp.bottomMargin = dp(activity, 6);
        card.addView(divider, dlp);

        if (!appItem.isFolder) {
            addAction(activity, dialog, card, appItem.isHidden ? R.drawable.ic_visibility : R.drawable.ic_visibility_off,
                    activity.getString(appItem.isHidden ? R.string.show_app : R.string.hide_app), false, new Runnable() { // from class: ginlemon.smartdrawer.UiUtil.1
                        @Override // java.lang.Runnable
                        public void run() {
                            if (appItem.isHidden) {
                                AppConfig.removeHidden(activity, appItem.packageName);
                                Toast.makeText(activity, R.string.show_app_done, Toast.LENGTH_SHORT).show();
                            } else {
                                AppConfig.addHidden(activity, appItem.packageName);
                                Toast.makeText(activity, R.string.hide_app_done, Toast.LENGTH_SHORT).show();
                            }
                            if (runnable != null) {
                                runnable.run();
                            }
                        }
                    });
            if (!appItem.isSystem && appItem.packageName != null) {
                AutoStartRepo.AppEntry auto = null;
                try {
                    auto = AutoStartRepo.inspect(activity, appItem.packageName);
                } catch (Throwable ignored) {
                }
                if (auto != null && auto.canToggle()) {
                    final AutoStartRepo.AppEntry autoEntry = auto;
                    final String label = appItem.label == null ? appItem.packageName : appItem.label.toString();
                    final boolean block = auto.state != AutoStartRepo.STATE_BLOCKED;
                    String actionLabel = activity.getString(block
                            ? R.string.autostart_action_menu_block : R.string.autostart_action_menu_allow);
                    addAction(activity, dialog, card, R.drawable.ic_autostart, actionLabel, false, new Runnable() { // from class: ginlemon.smartdrawer.UiUtil.autoStart
                        @Override // java.lang.Runnable
                        public void run() {
                            if (!AutoStartRepo.hasModifyPermission(activity)) {
                                Toast.makeText(activity, R.string.autostart_modify_no_permission, Toast.LENGTH_SHORT).show();
                                return;
                            }
                            int result = AutoStartRepo.setBlocked(activity, autoEntry.packageName, autoEntry.receivers, block);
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
                        }
                    });
                }
            }
        }
        if (runnable2 != null) {
            addAction(activity, dialog, card, R.drawable.ic_swap_vert, activity.getString(R.string.reorder), false, runnable2);
        }
        if (!appItem.isFolder) {
            addAction(activity, dialog, card, R.drawable.ic_info, activity.getString(R.string.app_info), false, new Runnable() { // from class: ginlemon.smartdrawer.UiUtil.2
                @Override // java.lang.Runnable
                public void run() {
                    openAppInfo(activity, appItem);
                }
            });
            if (!appItem.isSystem) {
                addAction(activity, dialog, card, R.drawable.ic_delete, activity.getString(R.string.uninstall), true, new Runnable() { // from class: ginlemon.smartdrawer.UiUtil.3
                    @Override // java.lang.Runnable
                    public void run() {
                        uninstall(activity, appItem);
                    }
                });
            }
        }
        dialog.setContentView(card);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.width = Math.min(dp(activity, 520.0f), (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.86f));
            lp.dimAmount = 0.6f;
            window.setAttributes(lp);
        }
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();
    }

    private static void addAction(final Activity activity, final Dialog dialog, LinearLayout card, int iconRes, String label, boolean danger, final Runnable action) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(16);
        row.setMinimumHeight(dp(activity, 64.0f));
        row.setPadding(dp(activity, 18), dp(activity, 8), dp(activity, 18), dp(activity, 8));
        row.setBackground(UiKit.rippleRound(activity, 0x00000000, 18.0f, 0, 0, UiKit.RIPPLE));
        row.setClickable(true);
        int tint = danger ? UiKit.DANGER : 0xFFD5DFEA;
        ImageView icon = new ImageView(activity);
        icon.setImageResource(iconRes);
        icon.setColorFilter(tint);
        row.addView(icon, new LinearLayout.LayoutParams(dp(activity, 26), dp(activity, 26)));
        TextView tv = new TextView(activity);
        tv.setText(label);
        UiKit.text(tv, 18.0f, danger ? UiKit.DANGER : UiKit.TEXT, false);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        tlp.leftMargin = dp(activity, 16);
        row.addView(tv, tlp);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.leftMargin = dp(activity, 4);
        rlp.rightMargin = dp(activity, 4);
        rlp.topMargin = dp(activity, 2);
        card.addView(row, rlp);
        row.setOnClickListener(new View.OnClickListener() { // from class: ginlemon.smartdrawer.UiUtil.4
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                dialog.dismiss();
                action.run();
            }
        });
    }

    public static void uninstall(Activity activity, AppItem appItem) {
        if (appItem == null || appItem.isSystem || appItem.packageName == null) {
            return;
        }
        String string = appItem.label.toString();
        String pkg = appItem.packageName;
        pendingPkg = pkg;
        Uri uri = Uri.parse("package:" + pkg);
        try {
            try {
                Intent intent = new Intent("android.intent.action.DELETE");
                intent.setData(uri);
                intent.putExtra("android.intent.extra.RETURN_RESULT", true);
                activity.startActivityForResult(intent, REQ_UNINSTALL);
                toast(activity, "正在卸载「" + string + "」…");
            } catch (Throwable unused) {
                Intent intent2 = new Intent("android.intent.action.UNINSTALL_PACKAGE");
                intent2.setData(uri);
                intent2.putExtra("android.intent.extra.RETURN_RESULT", true);
                activity.startActivityForResult(intent2, REQ_UNINSTALL);
                toast(activity, "正在卸载「" + string + "」…");
            }
        } catch (Throwable unused2) {
            Toast.makeText(activity, "本机不支持直接卸载，正在打开「" + string + "」的应用详情，请在其中点击卸载", Toast.LENGTH_LONG).show();
            openAppInfo(activity, appItem);
        }
    }

    public static void onUninstallResult(Activity activity, int i) {
        if (pendingPkg == null) {
            return;
        }
        if (i == -1) {
            Toast.makeText(activity, "卸载成功", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(activity, "已取消卸载", Toast.LENGTH_SHORT).show();
        }
        pendingPkg = null;
    }

    private static void toast(Activity activity, String str) {
        Toast.makeText(activity, str, Toast.LENGTH_LONG).show();
    }

    public static void openAppInfo(Activity activity, AppItem appItem) {
        if (appItem.packageName == null) {
            return;
        }
        try {
            Intent intent = new Intent("android.settings.APPLICATION_DETAILS_SETTINGS");
            intent.setData(Uri.parse("package:" + appItem.packageName));
            intent.addFlags(268435456);
            activity.startActivity(intent);
        } catch (Exception unused) {
            Toast.makeText(activity, R.string.open_details_failed, Toast.LENGTH_LONG).show();
        }
    }
}
