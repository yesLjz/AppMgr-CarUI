package ginlemon.smartdrawer;

import android.app.Activity;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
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
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Locale;
import java.util.Set;

/**
 * 隐藏应用管理：列出当前所有被隐藏的应用，可逐个恢复或全部恢复。
 * 恢复操作立即生效并回调调用方刷新网格；返回键优先关闭本弹窗。
 */
public final class HiddenAppsDialog {
    private static Controller current;

    private HiddenAppsDialog() {
    }

    /** 供 Activity.onBackPressed 调用：若本弹窗正在显示则关闭并返回 true。 */
    public static boolean dismissTop() {
        Controller controller = current;
        if (controller == null) {
            return false;
        }
        controller.close();
        return true;
    }

    public static void show(Activity activity, Runnable onChanged, Runnable onDismiss) {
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
        Controller controller = new Controller(activity, root, onChanged, onDismiss);
        current = controller;
        controller.build();
    }

    private static final class Entry {
        String pkg;
        String label;
        Drawable icon;
    }

    private static final class Controller {
        private final Activity activity;
        private final ViewGroup root;
        private final Runnable onChanged;
        private final Runnable onDismiss;
        private FrameLayout scrim;
        private ScrollView scroll;
        private LinearLayout listContainer;
        private LinearLayout allRow;
        private TextView summary;
        private int innerW;
        private int maxListH;
        private boolean closed;

        Controller(Activity activity, ViewGroup root, Runnable onChanged, Runnable onDismiss) {
            this.activity = activity;
            this.root = root;
            this.onChanged = onChanged;
            this.onDismiss = onDismiss;
        }

        void build() {
            int padH = UiKit.dp(activity, 24.0f);
            int padT = UiKit.dp(activity, 18.0f);
            int padB = UiKit.dp(activity, 14.0f);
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

            TextView title = new TextView(activity);
            title.setText(R.string.hidden_manage_title);
            UiKit.text(title, 19.0f, UiKit.TEXT, true);
            title.setGravity(17);
            LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(-1, -2);
            card.addView(title, titleLp);

            summary = new TextView(activity);
            UiKit.text(summary, 14.0f, UiKit.TEXT_2, false);
            summary.setGravity(17);
            LinearLayout.LayoutParams summaryLp = new LinearLayout.LayoutParams(-1, -2);
            summaryLp.topMargin = UiKit.dp(activity, 6.0f);
            card.addView(summary, summaryLp);

            TextView hint = new TextView(activity);
            hint.setText(R.string.hidden_manage_hint);
            UiKit.text(hint, 13.0f, UiKit.TEXT_3, false);
            hint.setGravity(17);
            LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(-1, -2);
            hintLp.topMargin = UiKit.dp(activity, 2.0f);
            card.addView(hint, hintLp);

            allRow = new LinearLayout(activity);
            allRow.setOrientation(LinearLayout.HORIZONTAL);
            allRow.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            final TextView restoreAll = makeSmallButton(activity, activity.getString(R.string.hidden_restore_all));
            restoreAll.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    restoreAll();
                }
            });
            allRow.addView(restoreAll, new LinearLayout.LayoutParams(-2, -2));
            LinearLayout.LayoutParams allLp = new LinearLayout.LayoutParams(-1, -2);
            allLp.topMargin = UiKit.dp(activity, 10.0f);
            card.addView(allRow, allLp);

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

            TextView close = makePrimaryButton(activity, activity.getString(R.string.close));
            close.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    close();
                }
            });
            LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(-1, -2);
            closeLp.topMargin = UiKit.dp(activity, 12.0f);
            card.addView(close, closeLp);

            // 计算列表最大高度（按“全部恢复”可见时保守估算固定高度）
            int fixed = padT + padB
                    + measureHeight(title, innerW)
                    + measureHeight(summary, innerW) + summaryLp.topMargin
                    + measureHeight(hint, innerW) + hintLp.topMargin
                    + measureHeight(allRow, innerW) + allLp.topMargin
                    + measureHeight(close, innerW) + closeLp.topMargin
                    + scrollLp.topMargin;
            int rootH = root.getHeight() > 0 ? root.getHeight() : activity.getResources().getDisplayMetrics().heightPixels;
            maxListH = Math.max(UiKit.dp(activity, 120.0f), Math.round(rootH * 0.84f) - fixed);

            refresh();

            scrim.animate().alpha(1.0f).setDuration(180L).start();
        }

        void refresh() {
            listContainer.removeAllViews();
            ArrayList<Entry> entries = loadEntries();
            int count = entries.size();
            summary.setText(count > 0
                    ? activity.getString(R.string.hidden_manage_count, Integer.valueOf(count))
                    : activity.getString(R.string.hidden_manage_zero));
            allRow.setVisibility(count > 0 ? View.VISIBLE : View.GONE);

            if (count == 0) {
                TextView empty = new TextView(activity);
                empty.setText(R.string.hidden_empty);
                UiKit.text(empty, 16.0f, UiKit.TEXT_3, false);
                empty.setGravity(17);
                int v = UiKit.dp(activity, 34.0f);
                empty.setPadding(0, v, 0, v);
                listContainer.addView(empty, new LinearLayout.LayoutParams(-1, -2));
            } else {
                Drawable fallback = null;
                try {
                    fallback = activity.getPackageManager().getDefaultActivityIcon();
                } catch (Throwable ignored) {
                }
                for (int i = 0; i < entries.size(); i++) {
                    final Entry entry = entries.get(i);
                    listContainer.addView(buildRow(entry, fallback), new LinearLayout.LayoutParams(-1, -2));
                }
            }
            applyListHeight();
        }

        private ArrayList<Entry> loadEntries() {
            ArrayList<Entry> list = new ArrayList<>();
            Set<String> hidden = AppConfig.getHiddenSet(activity);
            PackageManager pm = activity.getPackageManager();
            for (String pkg : hidden) {
                if (pkg == null || pkg.isEmpty()) {
                    continue;
                }
                Entry entry = new Entry();
                entry.pkg = pkg;
                try {
                    ApplicationInfo info = pm.getApplicationInfo(pkg, 0);
                    CharSequence cs = info.loadLabel(pm);
                    entry.label = cs == null ? pkg : cs.toString();
                    entry.icon = info.loadIcon(pm);
                } catch (Throwable ignored) {
                    entry.label = activity.getString(R.string.hidden_uninstalled, pkg);
                }
                list.add(entry);
            }
            final Collator collator = Collator.getInstance(Locale.CHINA);
            Collections.sort(list, new Comparator<Entry>() {
                @Override
                public int compare(Entry a, Entry b) {
                    return collator.compare(a.label, b.label);
                }
            });
            return list;
        }

        private View buildRow(final Entry entry, Drawable fallback) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(UiKit.dp(activity, 62.0f));
            row.setPadding(UiKit.dp(activity, 8.0f), UiKit.dp(activity, 6.0f), UiKit.dp(activity, 8.0f), UiKit.dp(activity, 6.0f));

            ImageView icon = new ImageView(activity);
            icon.setImageDrawable(entry.icon != null ? entry.icon : fallback);
            row.addView(icon, new LinearLayout.LayoutParams(UiKit.dp(activity, 44.0f), UiKit.dp(activity, 44.0f)));

            LinearLayout textCol = new LinearLayout(activity);
            textCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, -2, 1.0f);
            colLp.leftMargin = UiKit.dp(activity, 14.0f);
            row.addView(textCol, colLp);

            TextView name = new TextView(activity);
            name.setText(entry.label);
            UiKit.text(name, 17.0f, UiKit.TEXT, false);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            textCol.addView(name, new LinearLayout.LayoutParams(-1, -2));

            TextView pkgView = new TextView(activity);
            pkgView.setText(entry.pkg);
            UiKit.text(pkgView, 12.0f, UiKit.TEXT_3, false);
            pkgView.setSingleLine(true);
            pkgView.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams pkgLp = new LinearLayout.LayoutParams(-1, -2);
            pkgLp.topMargin = UiKit.dp(activity, 2.0f);
            textCol.addView(pkgView, pkgLp);

            TextView restore = makeSmallButton(activity, activity.getString(R.string.hidden_restore));
            restore.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    restoreOne(entry.pkg, entry.label);
                }
            });
            LinearLayout.LayoutParams restoreLp = new LinearLayout.LayoutParams(-2, -2);
            restoreLp.leftMargin = UiKit.dp(activity, 10.0f);
            row.addView(restore, restoreLp);
            return row;
        }

        private void restoreOne(String pkg, String label) {
            AppConfig.removeHidden(activity, pkg);
            if (onChanged != null) {
                onChanged.run();
            }
            Toast.makeText(activity, activity.getString(R.string.hidden_restored, label), Toast.LENGTH_SHORT).show();
            refresh();
        }

        void restoreAll() {
            AppConfig.clearHidden(activity);
            if (onChanged != null) {
                onChanged.run();
            }
            Toast.makeText(activity, R.string.hidden_restored_all, Toast.LENGTH_SHORT).show();
            refresh();
        }

        private void applyListHeight() {
            if (maxListH <= 0 || innerW <= 0) {
                return;
            }
            LinearLayout.LayoutParams slp = (LinearLayout.LayoutParams) scroll.getLayoutParams();
            int listH = measureHeight(listContainer, innerW);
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

    private static int measureHeight(View view, int width) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        return view.getMeasuredHeight();
    }

    private static TextView makeSmallButton(Activity activity, String text) {
        TextView button = new TextView(activity);
        button.setText(text);
        UiKit.text(button, 14.0f, UiKit.ACCENT, true);
        button.setGravity(17);
        int hPad = UiKit.dp(activity, 16.0f);
        int vPad = UiKit.dp(activity, 9.0f);
        button.setPadding(hPad, vPad, hPad, vPad);
        button.setMinHeight(UiKit.dp(activity, 42.0f));
        button.setBackground(UiKit.rippleRound(activity, UiKit.SURFACE_2, 21.0f, UiKit.ACCENT, 1.0f, UiKit.RIPPLE));
        button.setClickable(true);
        return button;
    }

    private static TextView makePrimaryButton(Activity activity, String text) {
        TextView button = new TextView(activity);
        button.setText(text);
        UiKit.text(button, 17.0f, UiKit.ON_ACCENT, true);
        button.setGravity(17);
        int hPad = UiKit.dp(activity, 18.0f);
        int vPad = UiKit.dp(activity, 12.0f);
        button.setPadding(hPad, vPad, hPad, vPad);
        button.setMinHeight(UiKit.dp(activity, 48.0f));
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x40FFFFFF),
                UiKit.primaryBg(activity),
                UiKit.round(activity, 0xFFFFFFFF, 28.0f, 0, 0)));
        button.setClickable(true);
        return button;
    }
}
