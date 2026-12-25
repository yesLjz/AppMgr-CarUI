package ginlemon.smartdrawer;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 运行中应用：整机内存概览 + 运行应用列表（PSS 内存、状态、进程明细）+ 单个结束 / 一键清理。
 * 仅平台签名版可获得 REAL_GET_TASKS 全量进程；否则页面显示权限提示。
 */
public class RunningAppsActivity extends Activity {
    private static final long REFRESH_MS = 3000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<RunningAppsRepo.RunningApp> apps = new ArrayList<>();
    private final Set<String> expanded = new HashSet<>();

    private ListView listView;
    private AppAdapter adapter;
    private ProgressBar memBar;
    private TextView memValue;
    private TextView countsView;
    private TextView freeView;
    private TextView cleanBtn;
    private TextView emptyView;
    private TextView warnView;

    private boolean loading;
    private boolean pendingRefresh;
    private boolean paused;
    private boolean cleaning;
    private boolean killSystemApps;
    private int loadSeq;

    private final Runnable refreshTask = new Runnable() {
        @Override
        public void run() {
            refreshNow();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        UiKit.styleWindow(this);
        killSystemApps = AppConfig.getKillSystemApps(this);

        FrameLayout root = new FrameLayout(this);
        root.setBackground(UiKit.screenBg(this));

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        root.addView(column, new FrameLayout.LayoutParams(-1, -1));

        // 顶栏：返回 + 标题 + 刷新
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(16), dp(10), dp(16), dp(4));

        ImageView back = circleIcon(R.drawable.ic_back, dp(48), dp(12));
        back.setContentDescription(getString(R.string.running_back));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        topBar.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));

        TextView title = new TextView(this);
        title.setText(R.string.running_title);
        UiKit.text(title, 22.0f, UiKit.TEXT, true);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        titleLp.leftMargin = dp(12);
        topBar.addView(title, titleLp);

        ImageView refresh = circleIcon(R.drawable.ic_refresh, dp(48), dp(12));
        refresh.setContentDescription(getString(R.string.running_refresh));
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refreshNow();
            }
        });
        topBar.addView(refresh, new LinearLayout.LayoutParams(dp(48), dp(48)));
        column.addView(topBar, new LinearLayout.LayoutParams(-1, -2));

        // 内存概览卡片
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(14), dp(18), dp(14));
        card.setBackground(UiKit.cardBg(this));
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
        cardLp.leftMargin = dp(20);
        cardLp.rightMargin = dp(20);
        cardLp.topMargin = dp(8);
        column.addView(card, cardLp);

        LinearLayout memHeader = new LinearLayout(this);
        memHeader.setOrientation(LinearLayout.HORIZONTAL);
        memHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView memLabel = new TextView(this);
        memLabel.setText(R.string.running_mem_label);
        UiKit.text(memLabel, 14.0f, UiKit.TEXT_3, false);
        memHeader.addView(memLabel, new LinearLayout.LayoutParams(0, -2, 1.0f));
        memValue = new TextView(this);
        UiKit.text(memValue, 15.0f, UiKit.TEXT_2, false);
        memValue.setGravity(Gravity.END);
        memHeader.addView(memValue, new LinearLayout.LayoutParams(-2, -2));
        card.addView(memHeader, new LinearLayout.LayoutParams(-1, -2));

        memBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        memBar.setMax(1000);
        memBar.setProgressDrawable(getDrawable(R.drawable.running_mem_progress));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(-1, dp(10));
        barLp.topMargin = dp(10);
        card.addView(memBar, barLp);

        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams bottomLp = new LinearLayout.LayoutParams(-1, -2);
        bottomLp.topMargin = dp(12);
        card.addView(bottomRow, bottomLp);

        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.VERTICAL);
        countsView = new TextView(this);
        UiKit.text(countsView, 16.0f, UiKit.TEXT, true);
        stats.addView(countsView, new LinearLayout.LayoutParams(-2, -2));
        freeView = new TextView(this);
        UiKit.text(freeView, 13.0f, UiKit.TEXT_3, false);
        LinearLayout.LayoutParams freeLp = new LinearLayout.LayoutParams(-2, -2);
        freeLp.topMargin = dp(4);
        stats.addView(freeView, freeLp);
        bottomRow.addView(stats, new LinearLayout.LayoutParams(0, -2, 1.0f));

        cleanBtn = new TextView(this);
        UiKit.text(cleanBtn, 16.0f, UiKit.ON_ACCENT, true);
        cleanBtn.setGravity(Gravity.CENTER);
        cleanBtn.setPadding(dp(20), dp(11), dp(20), dp(11));
        cleanBtn.setMinHeight(dp(44));
        cleanBtn.setBackground(UiKit.rippleRound(this, UiKit.ACCENT, 24.0f, 0, 0, 0x40FFFFFF));
        cleanBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onCleanClicked();
            }
        });
        bottomRow.addView(cleanBtn, new LinearLayout.LayoutParams(-2, -2));

        warnView = new TextView(this);
        warnView.setText(R.string.running_no_access);
        UiKit.text(warnView, 13.0f, UiKit.DANGER, false);
        warnView.setVisibility(View.GONE);
        LinearLayout.LayoutParams warnLp = new LinearLayout.LayoutParams(-1, -2);
        warnLp.topMargin = dp(10);
        card.addView(warnView, warnLp);

        // 列表
        FrameLayout listWrap = new FrameLayout(this);
        LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(-1, 0, 1.0f);
        wrapLp.topMargin = dp(8);
        column.addView(listWrap, wrapLp);

        listView = new ListView(this);
        listView.setDivider(null);
        listView.setDividerHeight(dp(10));
        listView.setSelector(new android.graphics.drawable.ColorDrawable(0));
        listView.setClipToPadding(false);
        listView.setPadding(dp(20), dp(2), dp(20), dp(26));
        listView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        listView.setVerticalScrollBarEnabled(false);
        adapter = new AppAdapter();
        listView.setAdapter(adapter);
        listView.setVisibility(View.INVISIBLE);
        listWrap.addView(listView, new FrameLayout.LayoutParams(-1, -1));

        emptyView = new TextView(this);
        emptyView.setText(R.string.running_loading);
        UiKit.text(emptyView, 17.0f, UiKit.TEXT_3, false);
        emptyView.setGravity(Gravity.CENTER);
        listWrap.addView(emptyView, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        setContentView(root);
    }

    private ImageView circleIcon(int res, int sizePx, int padPx) {
        ImageView imageView = new ImageView(this);
        imageView.setImageResource(res);
        imageView.setBackground(UiKit.circleButton(this));
        imageView.setColorFilter(0xFFEAF0F7);
        imageView.setPadding(padPx, padPx, padPx, padPx);
        imageView.setLayoutParams(new LinearLayout.LayoutParams(sizePx, sizePx));
        return imageView;
    }

    private int dp(float v) {
        return UiUtil.dp(this, v);
    }

    @Override
    protected void onResume() {
        super.onResume();
        paused = false;
        killSystemApps = AppConfig.getKillSystemApps(this);
        refreshNow();
    }

    @Override
    protected void onPause() {
        paused = true;
        handler.removeCallbacks(refreshTask);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(refreshTask);
        super.onDestroy();
    }

    private void scheduleNext() {
        handler.removeCallbacks(refreshTask);
        if (!paused) {
            handler.postDelayed(refreshTask, REFRESH_MS);
        }
    }

    private void refreshNow() {
        if (paused) {
            return;
        }
        if (loading) {
            pendingRefresh = true;
            return;
        }
        loading = true;
        pendingRefresh = false;
        final int seq = ++loadSeq;
        final Context appCtx = getApplicationContext();
        RunningAppsRepo.LOADER.execute(new Runnable() {
            @Override
            public void run() {
                final RunningAppsRepo.Snapshot result;
                try {
                    result = RunningAppsRepo.load(appCtx);
                } catch (Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (seq == loadSeq) {
                                loading = false;
                                if (!paused) {
                                    scheduleNext();
                                }
                            }
                        }
                    });
                    return;
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (seq != loadSeq) {
                            return;
                        }
                        loading = false;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        applySnapshot(result);
                        if (pendingRefresh && !paused) {
                            pendingRefresh = false;
                            refreshNow();
                        } else {
                            scheduleNext();
                        }
                    }
                });
            }
        });
    }

    private boolean canClean(RunningAppsRepo.RunningApp app) {
        if (app == null || app.isProtected) {
            return false;
        }
        return killSystemApps || !app.isSystem;
    }

    private void applySnapshot(RunningAppsRepo.Snapshot s) {
        apps.clear();
        apps.addAll(s.apps);
        Set<String> pkgs = new HashSet<>();
        for (RunningAppsRepo.RunningApp app : apps) {
            pkgs.add(app.packageName);
        }
        expanded.retainAll(pkgs);

        long total = s.totalMem;
        lastTotalMem = total;
        long used = Math.max(0L, total - s.availMem);
        memValue.setText(getString(R.string.running_mem_used, RunningAppsRepo.formatBytes(used), RunningAppsRepo.formatBytes(total)));
        int progress = total > 0 ? (int) Math.min(1000L, Math.round(used * 1000.0 / total)) : 0;
        memBar.setProgress(progress);
        countsView.setText(getString(R.string.running_counts, Integer.valueOf(apps.size()), Integer.valueOf(s.processCount)));

        int cleanCount = 0;
        long cleanBytes = 0L;
        for (RunningAppsRepo.RunningApp app : apps) {
            if (canClean(app)) {
                cleanCount++;
                cleanBytes += Math.max(0, app.pssKb) * 1024L;
            }
        }
        freeView.setText(getString(R.string.running_free_summary, RunningAppsRepo.formatBytes(s.availMem), RunningAppsRepo.formatBytes(cleanBytes)));
        if (cleanCount > 0 && !cleaning) {
            cleanBtn.setText(getString(R.string.running_clean_btn, Integer.valueOf(cleanCount)));
            cleanBtn.setAlpha(1.0f);
            cleanBtn.setEnabled(true);
        } else {
            cleanBtn.setText(cleaning ? R.string.running_clean_running : R.string.running_clean_btn_empty);
            cleanBtn.setAlpha(cleaning ? 0.7f : 0.45f);
            cleanBtn.setEnabled(!cleaning && cleanCount > 0);
        }
        warnView.setVisibility(s.fullAccess ? View.GONE : View.VISIBLE);

        if (apps.isEmpty()) {
            listView.setVisibility(View.INVISIBLE);
            emptyView.setText(s.fullAccess ? R.string.running_empty : R.string.running_no_access);
            emptyView.setVisibility(View.VISIBLE);
        } else {
            emptyView.setVisibility(View.GONE);
            listView.setVisibility(View.VISIBLE);
        }
        adapter.notifyDataSetChanged();
    }

    private void confirmKill(final RunningAppsRepo.RunningApp app) {
        if (cleaning || app == null || app.isProtected) {
            return;
        }
        String msg = getString(R.string.running_kill_msg, app.label, RunningAppsRepo.formatPss(app.pssKb));
        if (app.importance <= 200) {
            msg += "\n" + getString(R.string.running_kill_visible_warn);
        }
        if (app.isSystem) {
            msg += "\n" + getString(R.string.running_kill_system_warn);
        }
        final String label = app.label;
        final String size = RunningAppsRepo.formatPss(app.pssKb);
        final String pkg = app.packageName;
        ConfirmDialog.show(this, getString(R.string.running_kill_title), msg, new Runnable() {
            @Override
            public void run() {
                doKill(pkg, label, size);
            }
        });
    }

    private void doKill(final String pkg, final String label, final String size) {
        final Context appCtx = getApplicationContext();
        RunningAppsRepo.LOADER.execute(new Runnable() {
            @Override
            public void run() {
                final boolean ok = RunningAppsRepo.forceStop(appCtx, pkg);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (ok) {
                            Toast.makeText(RunningAppsActivity.this, getString(R.string.running_kill_done, label, size), Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(RunningAppsActivity.this, getString(R.string.running_kill_failed, label), Toast.LENGTH_SHORT).show();
                        }
                        pendingRefresh = true;
                        handler.removeCallbacks(refreshTask);
                        handler.postDelayed(refreshTask, 350L);
                    }
                });
            }
        });
    }

    private void onCleanClicked() {
        if (cleaning || loading) {
            return;
        }
        final List<RunningAppsRepo.RunningApp> targets = new ArrayList<>();
        long bytes = 0L;
        for (RunningAppsRepo.RunningApp app : apps) {
            if (canClean(app)) {
                targets.add(app);
                bytes += Math.max(0, app.pssKb) * 1024L;
            }
        }
        if (targets.isEmpty()) {
            Toast.makeText(this, R.string.running_clean_none, Toast.LENGTH_SHORT).show();
            return;
        }
        String msg = getString(R.string.running_clean_msg, Integer.valueOf(targets.size()), RunningAppsRepo.formatBytes(bytes));
        if (killSystemApps) {
            msg += "\n" + getString(R.string.running_clean_system_note);
        }
        final long estimateBytes = bytes;
        ConfirmDialog.show(this, getString(R.string.running_clean_title), msg, new Runnable() {
            @Override
            public void run() {
                doClean(targets, estimateBytes);
            }
        });
    }

    private void doClean(final List<RunningAppsRepo.RunningApp> targets, final long estimateBytes) {
        cleaning = true;
        cleanBtn.setEnabled(false);
        cleanBtn.setAlpha(0.7f);
        cleanBtn.setText(R.string.running_clean_running);
        final Context appCtx = getApplicationContext();
        RunningAppsRepo.LOADER.execute(new Runnable() {
            @Override
            public void run() {
                int ok = 0;
                for (RunningAppsRepo.RunningApp app : targets) {
                    if (RunningAppsRepo.forceStop(appCtx, app.packageName)) {
                        ok++;
                    }
                }
                final int okCount = ok;
                final int failCount = targets.size() - ok;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        cleaning = false;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        String toast;
                        if (failCount > 0) {
                            toast = getString(R.string.running_clean_partial, Integer.valueOf(okCount), Integer.valueOf(failCount));
                        } else {
                            toast = getString(R.string.running_clean_done, Integer.valueOf(okCount), RunningAppsRepo.formatBytes(estimateBytes));
                        }
                        Toast.makeText(RunningAppsActivity.this, toast, Toast.LENGTH_SHORT).show();
                        pendingRefresh = true;
                        handler.removeCallbacks(refreshTask);
                        handler.postDelayed(refreshTask, 450L);
                    }
                });
            }
        });
    }

    private String percentText(RunningAppsRepo.RunningApp app) {
        if (lastTotalMem <= 0 || app.pssKb <= 0) {
            return "";
        }
        double pct = app.pssKb * 1024.0 / lastTotalMem * 100.0;
        if (pct < 0.1) {
            return "<0.1%";
        }
        return String.format(Locale.US, "%.1f%%", pct);
    }

    private long lastTotalMem;

    private String statusLabel(int importance) {
        if (importance <= 100) {
            return getString(R.string.running_status_foreground);
        }
        if (importance <= 125) {
            return getString(R.string.running_status_fg_service);
        }
        if (importance <= 200) {
            return getString(R.string.running_status_visible);
        }
        if (importance <= 300) {
            return getString(R.string.running_status_service);
        }
        if (importance <= 350) {
            return getString(R.string.running_status_background);
        }
        return getString(R.string.running_status_cached);
    }

    private int statusBgColor(int importance) {
        if (importance <= 125) {
            return importance <= 100 ? 0x268AB4F8 : 0x26FDD663;
        }
        if (importance <= 300) {
            return importance <= 200 ? 0x268AB4F8 : 0x26FDD663;
        }
        if (importance <= 350) {
            return 0x1FFFFFFF;
        }
        return 0x14FFFFFF;
    }

    private int statusTextColor(int importance) {
        if (importance <= 100 || (importance > 125 && importance <= 200)) {
            return UiKit.ACCENT;
        }
        if (importance <= 300) {
            return 0xFFFDD663;
        }
        if (importance <= 350) {
            return UiKit.TEXT_2;
        }
        return UiKit.TEXT_3;
    }

    private void addChip(LinearLayout row, String text, int bg, int fg, boolean marginStart) {
        TextView chip = new TextView(this);
        chip.setText(text);
        UiKit.text(chip, 12.0f, fg, false);
        chip.setPadding(dp(8), dp(3), dp(8), dp(3));
        chip.setBackground(UiKit.round(this, bg, 8.0f, 0, 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        if (marginStart) {
            lp.leftMargin = dp(8);
        }
        row.addView(chip, lp);
    }

    private final class AppAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return apps.size();
        }

        @Override
        public Object getItem(int position) {
            return apps.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            final RunningAppsRepo.RunningApp app = apps.get(position);
            LinearLayout card = new LinearLayout(RunningAppsActivity.this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(16), dp(12), dp(16), dp(12));
            card.setBackground(UiKit.rippleRound(RunningAppsActivity.this, UiKit.SURFACE, 20.0f, UiKit.OUTLINE, 1.0f, 0x1FFFFFFF));

            LinearLayout top = new LinearLayout(RunningAppsActivity.this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            ImageView icon = new ImageView(RunningAppsActivity.this);
            if (app.icon != null) {
                icon.setImageDrawable(app.icon);
            } else {
                icon.setImageResource(R.drawable.ic_launcher);
            }
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(46), dp(46));
            iconLp.rightMargin = dp(14);
            top.addView(icon, iconLp);

            LinearLayout mid = new LinearLayout(RunningAppsActivity.this);
            mid.setOrientation(LinearLayout.VERTICAL);
            top.addView(mid, new LinearLayout.LayoutParams(0, -2, 1.0f));

            LinearLayout nameRow = new LinearLayout(RunningAppsActivity.this);
            nameRow.setOrientation(LinearLayout.HORIZONTAL);
            nameRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView name = new TextView(RunningAppsActivity.this);
            name.setText(app.label);
            UiKit.text(name, 18.0f, UiKit.TEXT, true);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setMaxWidth(dp(420));
            nameRow.addView(name, new LinearLayout.LayoutParams(-2, -2));
            addChip(nameRow, statusLabel(app.importance), statusBgColor(app.importance), statusTextColor(app.importance), true);
            if (app.isSystem) {
                addChip(nameRow, getString(R.string.running_system_tag), 0x1FFFFFFF, UiKit.TEXT_3, true);
            }
            mid.addView(nameRow, new LinearLayout.LayoutParams(-1, -2));

            boolean multi = app.processCount() > 1;
            boolean expandedNow = multi && expanded.contains(app.packageName);
            TextView sub = new TextView(RunningAppsActivity.this);
            if (multi) {
                sub.setText(getString(R.string.running_sub_multi, app.packageName, Integer.valueOf(app.processCount()),
                        getString(expandedNow ? R.string.running_collapse : R.string.running_expand)));
                UiKit.text(sub, 13.0f, UiKit.TEXT_3, false);
                sub.setSingleLine(true);
                sub.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1, -2);
                subLp.topMargin = dp(4);
                mid.addView(sub, subLp);
            } else if (!app.label.equals(app.packageName)) {
                // 图标名与包名一致时不再重复显示一行包名
                sub.setText(app.packageName);
                UiKit.text(sub, 13.0f, UiKit.TEXT_3, false);
                sub.setSingleLine(true);
                sub.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1, -2);
                subLp.topMargin = dp(4);
                mid.addView(sub, subLp);
            }

            LinearLayout right = new LinearLayout(RunningAppsActivity.this);
            right.setOrientation(LinearLayout.HORIZONTAL);
            right.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(-2, -2);
            rightLp.leftMargin = dp(14);
            top.addView(right, rightLp);

            LinearLayout amount = new LinearLayout(RunningAppsActivity.this);
            amount.setOrientation(LinearLayout.VERTICAL);
            amount.setGravity(Gravity.END);
            TextView mem = new TextView(RunningAppsActivity.this);
            mem.setText(RunningAppsRepo.formatPss(app.pssKb));
            UiKit.text(mem, 18.0f, UiKit.TEXT, true);
            mem.setGravity(Gravity.END);
            amount.addView(mem, new LinearLayout.LayoutParams(-2, -2));
            TextView pct = new TextView(RunningAppsActivity.this);
            pct.setText(percentText(app));
            UiKit.text(pct, 12.0f, UiKit.TEXT_3, false);
            pct.setGravity(Gravity.END);
            amount.addView(pct, new LinearLayout.LayoutParams(-2, -2));
            right.addView(amount, new LinearLayout.LayoutParams(-2, -2));

            LinearLayout.LayoutParams actionLp = new LinearLayout.LayoutParams(dp(84), dp(40));
            actionLp.leftMargin = dp(16);
            if (app.isProtected) {
                TextView prot = new TextView(RunningAppsActivity.this);
                prot.setText(R.string.running_protected);
                UiKit.text(prot, 14.0f, UiKit.TEXT_3, false);
                prot.setGravity(Gravity.CENTER);
                right.addView(prot, actionLp);
            } else {
                TextView kill = new TextView(RunningAppsActivity.this);
                kill.setText(R.string.running_kill);
                UiKit.text(kill, 15.0f, UiKit.DANGER, true);
                kill.setGravity(Gravity.CENTER);
                kill.setBackground(UiKit.rippleRound(RunningAppsActivity.this, 0x26F2B8B5, 20.0f, 0x66F2B8B5, 1.0f, 0x40F2B8B5));
                kill.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        confirmKill(app);
                    }
                });
                right.addView(kill, actionLp);
            }
            card.addView(top, new LinearLayout.LayoutParams(-1, -2));

            if (expandedNow) {
                View divider = new View(RunningAppsActivity.this);
                divider.setBackgroundColor(UiKit.DIVIDER);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(1)));
                dlp.topMargin = dp(12);
                card.addView(divider, dlp);
                for (RunningAppsRepo.ProcInfo proc : app.procs) {
                    LinearLayout line = new LinearLayout(RunningAppsActivity.this);
                    line.setOrientation(LinearLayout.HORIZONTAL);
                    line.setGravity(Gravity.CENTER_VERTICAL);
                    LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(-1, -2);
                    lineLp.topMargin = dp(8);

                    TextView pname = new TextView(RunningAppsActivity.this);
                    pname.setText(proc.processName);
                    UiKit.text(pname, 13.0f, UiKit.TEXT_2, false);
                    pname.setSingleLine(true);
                    pname.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                    line.addView(pname, new LinearLayout.LayoutParams(0, -2, 1.0f));

                    TextView pid = new TextView(RunningAppsActivity.this);
                    pid.setText(getString(R.string.running_pid, Integer.valueOf(proc.pid)));
                    UiKit.text(pid, 12.0f, UiKit.TEXT_3, false);
                    LinearLayout.LayoutParams pidLp = new LinearLayout.LayoutParams(-2, -2);
                    pidLp.leftMargin = dp(12);
                    pidLp.rightMargin = dp(16);
                    line.addView(pid, pidLp);

                    TextView pmem = new TextView(RunningAppsActivity.this);
                    pmem.setText(RunningAppsRepo.formatPss(proc.pssKb));
                    UiKit.text(pmem, 13.0f, UiKit.TEXT, false);
                    line.addView(pmem, new LinearLayout.LayoutParams(-2, -2));
                    card.addView(line, lineLp);
                }
            }

            if (multi) {
                card.setClickable(true);
                card.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (!expanded.remove(app.packageName)) {
                            expanded.add(app.packageName);
                        }
                        notifyDataSetChanged();
                    }
                });
            }
            return card;
        }
    }
}
