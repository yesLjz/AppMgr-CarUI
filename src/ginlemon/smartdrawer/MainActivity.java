package ginlemon.smartdrawer;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity implements PagedGridView.Callbacks {
    private static final int REQ_UNINSTALL = 3001;
    private static final long RELOAD_DEBOUNCE_MS = 180L;
    private static final long RELOAD_SKIP_MS = 400L;

    private final List<AppItem> allItems = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable reloadTask = new Runnable() { // from class: ginlemon.smartdrawer.MainActivity.reloadTask
        @Override // java.lang.Runnable
        public void run() {
            MainActivity.this.reload();
        }
    };

    private TextView emptyView;
    private PagedGridView grid;
    private int iconLevel;
    private int loadSeq;
    private long lastLoadAt;
    private BroadcastReceiver pkgReceiver;
    private boolean pkgReceiverRegistered;
    private LinearLayout reorderBar;
    private FrameLayout rootView;
    private LinearLayout searchBar;
    private ImageView searchBtn;
    private EditText searchEdit;
    private boolean searchOpen;
    private String searchQuery = "";
    private SettingsDialog.Handle settingsHandle;
    private int settingsOriginalLevel;
    private boolean finishOnLaunch;
    private boolean killSystemApps;
    private ImageView settingsBtn;
    private ImageView runningBtn;
    private LinearLayout dots;
    private boolean showHidden;
    private boolean showSelf;
    private boolean showSystem;

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        UiKit.styleWindow(this);
        this.showSystem = AppConfig.getShowSystem(this);
        this.showSelf = AppConfig.getShowSelf(this);
        this.showHidden = AppConfig.getShowHidden(this);
        this.finishOnLaunch = AppConfig.getFinishOnLaunch(this);
        this.killSystemApps = AppConfig.getKillSystemApps(this);
        this.iconLevel = AppConfig.getIconLevel(this);

        FrameLayout frameLayout = new FrameLayout(this);
        frameLayout.setBackground(UiKit.screenBg(this));
        this.rootView = frameLayout;

        PagedGridView pagedGridView = new PagedGridView(this, this.iconLevel);
        this.grid = pagedGridView;
        pagedGridView.setCallbacks(this);
        this.grid.setPadding(0, UiUtil.dp(this, 8.0f), 0, UiUtil.dp(this, 64.0f));
        frameLayout.addView(this.grid, new FrameLayout.LayoutParams(-1, -1));

        // 搜索无结果提示（居中）
        TextView empty = new TextView(this);
        empty.setText(R.string.search_empty);
        UiKit.text(empty, 20.0f, UiKit.TEXT_2, false);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);
        this.emptyView = empty;
        frameLayout.addView(empty, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        // 顶部搜索条（默认隐藏，点左下角搜索按钮展开）
        this.searchBar = buildSearchBar();
        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(-1, UiUtil.dp(this, 52.0f), Gravity.TOP);
        barLp.topMargin = UiUtil.dp(this, 10.0f);
        barLp.leftMargin = UiUtil.dp(this, 20.0f);
        barLp.rightMargin = UiUtil.dp(this, 20.0f);
        frameLayout.addView(this.searchBar, barLp);

        LinearLayout linearLayout = new LinearLayout(this);
        this.dots = linearLayout;
        linearLayout.setOrientation(LinearLayout.HORIZONTAL);
        this.dots.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        layoutParams.bottomMargin = UiUtil.dp(this, 14.0f);
        frameLayout.addView(this.dots, layoutParams);

        ImageView settings = new ImageView(this);
        settings.setImageResource(R.drawable.ic_settings);
        settings.setBackground(UiKit.circleButton(this));
        settings.setColorFilter(0xFFEAF0F7);
        int pad = UiUtil.dp(this, 16.0f);
        settings.setPadding(pad, pad, pad, pad);
        settings.setContentDescription(getString(R.string.settings));
        settings.setOnClickListener(new View.OnClickListener() { // from class: ginlemon.smartdrawer.MainActivity.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.showSettingsDialog();
            }
        });
        this.settingsBtn = settings;
        FrameLayout.LayoutParams settingsLp = new FrameLayout.LayoutParams(UiUtil.dp(this, 56.0f), UiUtil.dp(this, 56.0f), Gravity.BOTTOM | Gravity.RIGHT);
        settingsLp.bottomMargin = UiUtil.dp(this, 10.0f);
        settingsLp.rightMargin = UiUtil.dp(this, 16.0f);
        frameLayout.addView(settings, settingsLp);

        // 右下角「运行中」按钮（设置按钮左侧），查看运行应用与内存并结束进程
        ImageView running = new ImageView(this);
        running.setImageResource(R.drawable.ic_memory);
        running.setBackground(UiKit.circleButton(this));
        running.setColorFilter(0xFFEAF0F7);
        running.setPadding(pad, pad, pad, pad);
        running.setContentDescription(getString(R.string.running_entry));
        running.setOnClickListener(new View.OnClickListener() { // from class: ginlemon.smartdrawer.MainActivity.runningBtnListener
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.startActivity(new Intent(MainActivity.this, (Class<?>) RunningAppsActivity.class));
            }
        });
        this.runningBtn = running;
        FrameLayout.LayoutParams runningLp = new FrameLayout.LayoutParams(UiUtil.dp(this, 56.0f), UiUtil.dp(this, 56.0f), Gravity.BOTTOM | Gravity.RIGHT);
        runningLp.bottomMargin = UiUtil.dp(this, 10.0f);
        runningLp.rightMargin = UiUtil.dp(this, 84.0f);
        frameLayout.addView(running, runningLp);

        // 左下角搜索按钮
        ImageView search = new ImageView(this);
        search.setImageResource(R.drawable.ic_search);
        search.setBackground(UiKit.circleButton(this));
        search.setColorFilter(0xFFEAF0F7);
        search.setPadding(pad, pad, pad, pad);
        search.setContentDescription(getString(R.string.search));
        search.setOnClickListener(new View.OnClickListener() { // from class: ginlemon.smartdrawer.MainActivity.searchBtnListener
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                if (MainActivity.this.searchOpen) {
                    MainActivity.this.closeSearch();
                } else {
                    MainActivity.this.openSearch();
                }
            }
        });
        this.searchBtn = search;
        FrameLayout.LayoutParams searchLp = new FrameLayout.LayoutParams(UiUtil.dp(this, 56.0f), UiUtil.dp(this, 56.0f), Gravity.BOTTOM | Gravity.LEFT);
        searchLp.bottomMargin = UiUtil.dp(this, 10.0f);
        searchLp.leftMargin = UiUtil.dp(this, 16.0f);
        frameLayout.addView(search, searchLp);

        this.reorderBar = buildReorderBar();
        FrameLayout.LayoutParams reorderLp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        reorderLp.leftMargin = UiUtil.dp(this, 20.0f);
        reorderLp.rightMargin = UiUtil.dp(this, 20.0f);
        reorderLp.bottomMargin = UiUtil.dp(this, 26.0f);
        frameLayout.addView(this.reorderBar, reorderLp);

        this.grid.setOnOrderChangedListener(new PagedGridView.OnOrderChangedListener() { // from class: ginlemon.smartdrawer.MainActivity.2
            @Override // ginlemon.smartdrawer.PagedGridView.OnOrderChangedListener
            public void onOrderChanged(List<AppItem> list) {
                MainActivity.this.saveOrder(list);
            }
        });

        this.pkgReceiver = new BroadcastReceiver() { // from class: ginlemon.smartdrawer.MainActivity.pkgReceiver
            @Override // android.content.BroadcastReceiver
            public void onReceive(Context context, Intent intent) {
                if (intent == null) {
                    return;
                }
                Uri data = intent.getData();
                String pkg = data == null ? null : data.getSchemeSpecificPart();
                AppsRepo.clearIconCache(pkg);
                MainActivity.this.scheduleReload();
            }
        };
        setContentView(frameLayout);
    }

    private LinearLayout buildSearchBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(UiKit.rippleRound(this, UiKit.SURFACE, 26.0f, UiKit.OUTLINE_STRONG, 1.0f, 0x1FFFFFFF));
        int padL = UiUtil.dp(this, 18.0f);
        int padR = UiUtil.dp(this, 6.0f);
        bar.setPadding(padL, 0, padR, 0);
        bar.setVisibility(View.GONE);

        EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        edit.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        edit.setBackground(null);
        edit.setHint(R.string.search_hint);
        edit.setHintTextColor(UiKit.TEXT_3);
        UiKit.text(edit, 18.0f, UiKit.TEXT, false);
        edit.setPadding(0, 0, 0, 0);
        edit.setSelectAllOnFocus(false);
        edit.addTextChangedListener(new TextWatcher() { // from class: ginlemon.smartdrawer.MainActivity.searchWatcher
            @Override // android.text.TextWatcher
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override // android.text.TextWatcher
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override // android.text.TextWatcher
            public void afterTextChanged(Editable s) {
                MainActivity.this.searchQuery = s == null ? "" : s.toString();
                MainActivity.this.applyFilter(true);
            }
        });
        this.searchEdit = edit;
        bar.addView(edit, new LinearLayout.LayoutParams(0, -1, 1.0f));

        ImageView close = new ImageView(this);
        close.setImageResource(R.drawable.ic_close);
        close.setColorFilter(0xFFEAF0F7);
        close.setBackground(UiKit.circleButton(this));
        int cp = UiUtil.dp(this, 10.0f);
        close.setPadding(cp, cp, cp, cp);
        close.setContentDescription(getString(R.string.search_close));
        close.setOnClickListener(new View.OnClickListener() { // from class: ginlemon.smartdrawer.MainActivity.searchCloseListener
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                if (MainActivity.this.searchEdit.getText().length() > 0) {
                    MainActivity.this.searchEdit.setText("");
                } else {
                    MainActivity.this.closeSearch();
                }
            }
        });
        bar.addView(close, new LinearLayout.LayoutParams(UiUtil.dp(this, 38.0f), UiUtil.dp(this, 38.0f)));

        bar.setOnClickListener(new View.OnClickListener() { // from class: ginlemon.smartdrawer.MainActivity.searchBarListener
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.searchEdit.requestFocus();
                MainActivity.this.showKeyboard();
            }
        });
        return bar;
    }

    private void showKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null && this.searchEdit != null) {
                imm.showSoftInput(this.searchEdit, InputMethodManager.SHOW_IMPLICIT);
            }
        } catch (Throwable ignored) {
        }
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null && this.searchEdit != null) {
                imm.hideSoftInputFromWindow(this.searchEdit.getWindowToken(), 0);
            }
        } catch (Throwable ignored) {
        }
    }

    private void openSearch() {
        if (this.searchOpen || this.grid.isReorderMode()) {
            return;
        }
        this.searchOpen = true;
        this.searchBar.setVisibility(View.VISIBLE);
        this.grid.setPadding(0, UiUtil.dp(this, 70.0f), 0, UiUtil.dp(this, 64.0f));
        this.grid.requestRebuild();
        this.searchEdit.requestFocus();
        showKeyboard();
    }

    private void closeSearch() {
        if (!this.searchOpen) {
            return;
        }
        this.searchOpen = false;
        hideKeyboard();
        this.searchEdit.clearFocus();
        if (this.searchEdit.getText().length() > 0) {
            this.searchEdit.setText("");
        }
        this.searchQuery = "";
        this.searchBar.setVisibility(View.GONE);
        this.grid.setPadding(0, UiUtil.dp(this, 8.0f), 0, UiUtil.dp(this, 64.0f));
        this.grid.requestRebuild();
        applyFilter(true);
    }

    private void applyFilter(boolean resetPage) {
        if (this.grid == null) {
            return;
        }
        String q = this.searchQuery == null ? "" : this.searchQuery.trim().toLowerCase(Locale.ROOT);
        boolean hasQuery = !q.isEmpty();
        ArrayList<AppItem> filtered = new ArrayList<>();
        if (!hasQuery) {
            filtered.addAll(this.allItems);
        } else {
            for (AppItem item : this.allItems) {
                if (item.isFolder) {
                    continue;
                }
                String label = item.label == null ? "" : item.label.toString().toLowerCase(Locale.ROOT);
                String pkg = item.packageName == null ? "" : item.packageName.toLowerCase(Locale.ROOT);
                if (label.contains(q) || pkg.contains(q)) {
                    filtered.add(item);
                }
            }
        }
        this.grid.setItems(filtered, resetPage || hasQuery);
        if (this.emptyView != null) {
            if (filtered.isEmpty()) {
                this.emptyView.setText(hasQuery ? R.string.search_empty : R.string.empty_apps);
                this.emptyView.setVisibility(View.VISIBLE);
            } else {
                this.emptyView.setVisibility(View.GONE);
            }
        }
    }

    @Override // android.app.Activity
    protected void onStart() {
        super.onStart();
        registerPackageReceiver();
    }

    @Override // android.app.Activity
    protected void onStop() {
        unregisterPackageReceiver();
        super.onStop();
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        reload();
        this.grid.requestRebuild();
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        this.handler.removeCallbacks(this.reloadTask);
        super.onDestroy();
    }

    private void registerPackageReceiver() {
        if (this.pkgReceiverRegistered || this.pkgReceiver == null) {
            return;
        }
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(this.pkgReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(this.pkgReceiver, filter);
            }
            this.pkgReceiverRegistered = true;
        } catch (Throwable ignored) {
        }
    }

    private void unregisterPackageReceiver() {
        if (!this.pkgReceiverRegistered || this.pkgReceiver == null) {
            return;
        }
        try {
            unregisterReceiver(this.pkgReceiver);
        } catch (Throwable ignored) {
        }
        this.pkgReceiverRegistered = false;
    }

    private void scheduleReload() {
        if (System.currentTimeMillis() - this.lastLoadAt < RELOAD_SKIP_MS) {
            return;
        }
        this.handler.removeCallbacks(this.reloadTask);
        this.handler.postDelayed(this.reloadTask, RELOAD_DEBOUNCE_MS);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void reload() {
        this.handler.removeCallbacks(this.reloadTask);
        this.lastLoadAt = System.currentTimeMillis();
        final int seq = ++this.loadSeq;
        final Context appCtx = getApplicationContext();
        final boolean showSelfFlag = this.showSelf;
        final boolean showSystemFlag = this.showSystem;
        final boolean showHiddenFlag = this.showHidden;
        AppsRepo.LOADER.execute(new Runnable() { // from class: ginlemon.smartdrawer.MainActivity.loadTask
            @Override // java.lang.Runnable
            public void run() {
                final List<AppItem> combined = buildItems(appCtx, showSelfFlag, showSystemFlag, showHiddenFlag);
                runOnUiThread(new Runnable() { // from class: ginlemon.smartdrawer.MainActivity.loadUi
                    @Override // java.lang.Runnable
                    public void run() {
                        if (isFinishing() || isDestroyed() || seq != loadSeq) {
                            return;
                        }
                        allItems.clear();
                        allItems.addAll(combined);
                        applyFilter(false);
                    }
                });
            }
        });
    }

    private static List<AppItem> buildItems(Context ctx, boolean showSelfFlag, boolean showSystemFlag, boolean showHiddenFlag) {
        Set<String> hidden = AppConfig.getHiddenSet(ctx);
        AppsRepo.Loaded loaded = AppsRepo.loadAll(ctx, showSelfFlag, hidden);
        ArrayList<AppItem> out = new ArrayList<>();
        for (AppItem item : loaded.user) {
            if (showHiddenFlag || !item.isHidden) {
                out.add(item);
            }
        }
        if (showSystemFlag && !loaded.system.isEmpty()) {
            ArrayList<Drawable> previews = new ArrayList<>();
            for (AppItem item : loaded.system) {
                if (previews.size() >= 4) {
                    break;
                }
                if (showHiddenFlag || !item.isHidden) {
                    previews.add(item.icon);
                }
            }
            out.add(AppItem.folder(ctx.getString(R.string.system_apps), IconUtil.folderIcon(ctx, previews)));
        }
        AppsRepo.applyOrder(out, AppConfig.getOrder(ctx, false));
        return out;
    }

    private LinearLayout buildReorderBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(16);
        int padL = UiUtil.dp(this, 22.0f);
        int padV = UiUtil.dp(this, 10.0f);
        bar.setPadding(padL, padV, padV, padV);
        bar.setBackground(UiKit.rippleRoundForCard(this));
        bar.setElevation(UiUtil.dp(this, 10.0f));
        bar.setVisibility(View.GONE);

        TextView hint = new TextView(this);
        hint.setText(R.string.reorder_hint);
        UiKit.text(hint, 16.0f, UiKit.TEXT_2, false);
        hint.setMaxLines(2);
        hint.setLineSpacing(UiUtil.dp(this, 3.0f), 1.0f);
        bar.addView(hint, new LinearLayout.LayoutParams(0, -2, 1.0f));

        TextView done = ConfirmDialog.primaryButton(this, getString(R.string.reorder_done));
        done.setTextSize(17.0f);
        int dpadH = UiUtil.dp(this, 22.0f);
        int dpadV = UiUtil.dp(this, 12.0f);
        done.setPadding(dpadH, dpadV, dpadH, dpadV);
        LinearLayout.LayoutParams doneLp = new LinearLayout.LayoutParams(-2, -2);
        doneLp.leftMargin = UiUtil.dp(this, 14.0f);
        bar.addView(done, doneLp);
        done.setOnClickListener(new View.OnClickListener() { // from class: ginlemon.smartdrawer.MainActivity.3
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.exitReorderMode();
            }
        });
        return bar;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void enterReorderMode() {
        if (this.searchOpen) {
            closeSearch();
        }
        this.grid.setReorderMode(true);
        if (this.settingsBtn != null) {
            this.settingsBtn.setVisibility(View.GONE);
        }
        if (this.searchBtn != null) {
            this.searchBtn.setVisibility(View.GONE);
        }
        if (this.runningBtn != null) {
            this.runningBtn.setVisibility(View.GONE);
        }
        LinearLayout linearLayout = this.reorderBar;
        if (linearLayout != null) {
            linearLayout.setVisibility(View.VISIBLE);
            linearLayout.setAlpha(0.0f);
            linearLayout.animate().alpha(1.0f).setDuration(160L).start();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void exitReorderMode() {
        this.grid.setReorderMode(false);
        if (this.settingsBtn != null) {
            this.settingsBtn.setVisibility(View.VISIBLE);
        }
        if (this.searchBtn != null) {
            this.searchBtn.setVisibility(View.VISIBLE);
        }
        if (this.runningBtn != null) {
            this.runningBtn.setVisibility(View.VISIBLE);
        }
        LinearLayout linearLayout = this.reorderBar;
        if (linearLayout != null) {
            linearLayout.setVisibility(View.GONE);
        }
        reload();
        Toast.makeText(this, R.string.reorder_saved, Toast.LENGTH_SHORT).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void saveOrder(List<AppItem> list) {
        ArrayList arrayList = new ArrayList();
        for (AppItem appItem : list) {
            arrayList.add(AppsRepo.keyOf(appItem));
        }
        AppConfig.setOrder(this, false, arrayList);
    }

    @Override // android.app.Activity
    public void onBackPressed() {
        if (AutoStartDialog.dismissTop()) {
            return;
        }
        if (HiddenAppsDialog.dismissTop()) {
            return;
        }
        if (this.settingsHandle != null && this.settingsHandle.isShowing()) {
            this.settingsHandle.cancel();
            return;
        }
        if (this.searchOpen) {
            closeSearch();
            return;
        }
        PagedGridView pagedGridView = this.grid;
        if (pagedGridView != null && pagedGridView.isReorderMode()) {
            exitReorderMode();
        } else {
            super.onBackPressed();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showSettingsDialog() {
        if (this.searchOpen) {
            closeSearch();
        }
        this.settingsOriginalLevel = this.iconLevel;
        this.settingsHandle = SettingsDialog.show(this, this.showSystem, this.showSelf, this.showHidden, this.finishOnLaunch, this.killSystemApps, this.iconLevel, new SettingsDialog.Callback() { // from class: ginlemon.smartdrawer.MainActivity.4
            @Override // ginlemon.smartdrawer.SettingsDialog.Callback
            public void onResult(boolean showSystem, boolean showSelf, boolean showHidden, boolean finishOnLaunch, boolean killSystemApps, int iconLevel) {
                MainActivity.this.settingsHandle = null;
                MainActivity.this.showSystem = showSystem;
                MainActivity.this.showSelf = showSelf;
                MainActivity.this.showHidden = showHidden;
                MainActivity.this.finishOnLaunch = finishOnLaunch;
                MainActivity.this.killSystemApps = killSystemApps;
                MainActivity.this.iconLevel = iconLevel;
                AppConfig.setShowSystem(MainActivity.this, showSystem);
                AppConfig.setShowSelf(MainActivity.this, showSelf);
                AppConfig.setShowHidden(MainActivity.this, showHidden);
                AppConfig.setFinishOnLaunch(MainActivity.this, finishOnLaunch);
                AppConfig.setKillSystemApps(MainActivity.this, killSystemApps);
                AppConfig.setIconLevel(MainActivity.this, iconLevel);
                MainActivity.this.grid.setIconLevel(iconLevel);
                MainActivity.this.reload();
            }

            @Override // ginlemon.smartdrawer.SettingsDialog.Callback
            public void onPreviewIconLevel(int level) {
                MainActivity.this.grid.setIconLevel(level);
            }

            @Override // ginlemon.smartdrawer.SettingsDialog.Callback
            public void onCancel() {
                MainActivity.this.settingsHandle = null;
                MainActivity.this.iconLevel = MainActivity.this.settingsOriginalLevel;
                MainActivity.this.grid.setIconLevel(MainActivity.this.settingsOriginalLevel);
            }

            @Override // ginlemon.smartdrawer.SettingsDialog.Callback
            public void onHiddenAppsChanged() {
                MainActivity.this.reload();
            }
        });
    }

    @Override // ginlemon.smartdrawer.PagedGridView.Callbacks
    public void onItemClicked(AppItem appItem) {
        if (this.grid != null && this.grid.isReorderMode()) {
            UiUtil.showReorderActions(this, this.grid, appItem);
            return;
        }
        if (appItem.isFolder) {
            startActivity(new Intent(this, (Class<?>) FolderActivity.class));
        } else if (appItem.packageName == null || !appItem.packageName.equals(getPackageName())) {
            if (UiUtil.launch(this, appItem) && this.finishOnLaunch) {
                finish();
            }
        }
    }

    @Override // ginlemon.smartdrawer.PagedGridView.Callbacks
    public void onItemLongClicked(AppItem appItem, View view) {
        UiUtil.showAppPopup(this, appItem, view, new Runnable() { // from class: ginlemon.smartdrawer.MainActivity.7
            @Override // java.lang.Runnable
            public void run() {
                MainActivity.this.reload();
            }
        }, new Runnable() { // from class: ginlemon.smartdrawer.MainActivity.8
            @Override // java.lang.Runnable
            public void run() {
                MainActivity.this.enterReorderMode();
            }
        });
    }

    @Override // android.app.Activity
    protected void onActivityResult(int i, int i2, Intent intent) {
        super.onActivityResult(i, i2, intent);
        if (i == REQ_UNINSTALL) {
            UiUtil.onUninstallResult(this, i2);
        }
    }

    @Override // ginlemon.smartdrawer.PagedGridView.Callbacks
    public void onPageChanged(int i, int i2) {
        UiUtil.renderDots(this, this.dots, i, i2);
    }
}
