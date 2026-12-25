package ginlemon.smartdrawer;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class MainActivity extends Activity implements PagedGridView.Callbacks {
    private static final int REQ_UNINSTALL = 3001;
    private LinearLayout dots;
    private PagedGridView grid;
    private int iconLevel;
    private LinearLayout reorderBar;
    private FrameLayout rootView;
    private ImageView settingsBtn;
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
        this.iconLevel = AppConfig.getIconLevel(this);

        FrameLayout frameLayout = new FrameLayout(this);
        frameLayout.setBackground(UiKit.screenBg(this));
        this.rootView = frameLayout;

        PagedGridView pagedGridView = new PagedGridView(this, this.iconLevel);
        this.grid = pagedGridView;
        pagedGridView.setCallbacks(this);
        this.grid.setPadding(0, UiUtil.dp(this, 8.0f), 0, UiUtil.dp(this, 64.0f));
        frameLayout.addView(this.grid, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout linearLayout = new LinearLayout(this);
        this.dots = linearLayout;
        linearLayout.setOrientation(LinearLayout.HORIZONTAL);
        this.dots.setGravity(17);
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(-2, -2, 81);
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

        this.reorderBar = buildReorderBar();
        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(-1, -2, 81);
        barLp.leftMargin = UiUtil.dp(this, 20.0f);
        barLp.rightMargin = UiUtil.dp(this, 20.0f);
        barLp.bottomMargin = UiUtil.dp(this, 26.0f);
        frameLayout.addView(this.reorderBar, barLp);

        this.grid.setOnOrderChangedListener(new PagedGridView.OnOrderChangedListener() { // from class: ginlemon.smartdrawer.MainActivity.2
            @Override // ginlemon.smartdrawer.PagedGridView.OnOrderChangedListener
            public void onOrderChanged(List<AppItem> list) {
                MainActivity.this.saveOrder(list);
            }
        });
        setContentView(frameLayout);
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        reload();
        this.grid.requestRebuild();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void reload() {
        List<AppItem> listLoad = AppsRepo.load(this, false, this.showSelf, AppConfig.getHiddenSet(this));
        List<AppItem> listLoad2 = AppsRepo.load(this, true, this.showSelf, AppConfig.getHiddenSet(this));
        ArrayList arrayList = new ArrayList();
        for (AppItem appItem : listLoad) {
            if (this.showHidden || !appItem.isHidden) {
                arrayList.add(appItem);
            }
        }
        if (this.showSystem && !listLoad2.isEmpty()) {
            ArrayList arrayList2 = new ArrayList();
            for (int i = 0; i < listLoad2.size() && arrayList2.size() < 4; i++) {
                AppItem appItem2 = listLoad2.get(i);
                if (this.showHidden || !appItem2.isHidden) {
                    arrayList2.add(appItem2.icon);
                }
            }
            arrayList.add(AppItem.folder(getString(R.string.system_apps), IconUtil.folderIcon(this, arrayList2)));
        }
        AppsRepo.applyOrder(arrayList, AppConfig.getOrder(this, false));
        this.grid.setItems(arrayList);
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
        this.grid.setReorderMode(true);
        if (this.settingsBtn != null) {
            this.settingsBtn.setVisibility(View.GONE);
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
        Iterator<AppItem> it = list.iterator();
        while (it.hasNext()) {
            arrayList.add(AppsRepo.keyOf(it.next()));
        }
        AppConfig.setOrder(this, false, arrayList);
    }

    @Override // android.app.Activity
    public void onBackPressed() {
        PagedGridView pagedGridView = this.grid;
        if (pagedGridView != null && pagedGridView.isReorderMode()) {
            exitReorderMode();
        } else {
            super.onBackPressed();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showSettingsDialog() {
        SettingsDialog.show(this, this.showSystem, this.showSelf, this.showHidden, this.iconLevel, new SettingsDialog.Callback() { // from class: ginlemon.smartdrawer.MainActivity.4
            @Override // ginlemon.smartdrawer.SettingsDialog.Callback
            public void onResult(boolean z, boolean z2, boolean z3, int i) {
                MainActivity.this.showSystem = z;
                MainActivity.this.showSelf = z2;
                MainActivity.this.showHidden = z3;
                MainActivity.this.iconLevel = i;
                MainActivity mainActivity = MainActivity.this;
                AppConfig.setShowSystem(mainActivity, mainActivity.showSystem);
                MainActivity mainActivity2 = MainActivity.this;
                AppConfig.setShowSelf(mainActivity2, mainActivity2.showSelf);
                MainActivity mainActivity3 = MainActivity.this;
                AppConfig.setShowHidden(mainActivity3, mainActivity3.showHidden);
                MainActivity mainActivity4 = MainActivity.this;
                AppConfig.setIconLevel(mainActivity4, mainActivity4.iconLevel);
                MainActivity.this.grid.setIconLevel(MainActivity.this.iconLevel);
                MainActivity.this.reload();
            }

        });
    }

    @Override // ginlemon.smartdrawer.PagedGridView.Callbacks
    public void onItemClicked(AppItem appItem) {
        if (appItem.isFolder) {
            startActivity(new Intent(this, (Class<?>) FolderActivity.class));
        } else if (appItem.packageName == null || !appItem.packageName.equals(getPackageName())) {
            UiUtil.launch(this, appItem);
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
            reload();
        }
    }

    @Override // ginlemon.smartdrawer.PagedGridView.Callbacks
    public void onPageChanged(int i, int i2) {
        UiUtil.renderDots(this, this.dots, i, i2);
    }
}
