package ginlemon.smartdrawer;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class FolderActivity extends Activity implements PagedGridView.Callbacks {
    private LinearLayout dots;
    private PagedGridView grid;
    private LinearLayout reorderBar;

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        UiKit.styleWindow(this);
        int iconLevel = AppConfig.getIconLevel(this);
        FrameLayout frameLayout = new FrameLayout(this);
        frameLayout.setBackground(UiKit.screenBg(this));
        PagedGridView pagedGridView = new PagedGridView(this, iconLevel);
        this.grid = pagedGridView;
        pagedGridView.setCallbacks(this);
        frameLayout.addView(this.grid, new FrameLayout.LayoutParams(-1, -1));

        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.ic_back);
        back.setBackground(UiKit.circleButton(this));
        back.setColorFilter(0xFFEAF0F7);
        int pad = UiUtil.dp(this, 16.0f);
        back.setPadding(pad, pad, pad, pad);
        back.setContentDescription(getString(R.string.system_apps));
        back.setOnClickListener(new View.OnClickListener() { // from class: ginlemon.smartdrawer.FolderActivity.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                FolderActivity.this.finish();
            }
        });
        FrameLayout.LayoutParams backLp = new FrameLayout.LayoutParams(UiUtil.dp(this, 56.0f), UiUtil.dp(this, 56.0f), 8388659);
        backLp.topMargin = UiUtil.dp(this, 12.0f);
        backLp.leftMargin = UiUtil.dp(this, 16.0f);
        frameLayout.addView(back, backLp);

        TextView title = new TextView(this);
        title.setText(R.string.system_apps);
        UiKit.text(title, 22.0f, UiKit.TEXT, true);
        FrameLayout.LayoutParams titleLp = new FrameLayout.LayoutParams(-2, -2, 49);
        titleLp.topMargin = UiUtil.dp(this, 27.0f);
        frameLayout.addView(title, titleLp);

        LinearLayout linearLayout = new LinearLayout(this);
        this.dots = linearLayout;
        linearLayout.setOrientation(LinearLayout.HORIZONTAL);
        this.dots.setGravity(17);
        FrameLayout.LayoutParams dotsLp = new FrameLayout.LayoutParams(-2, -2, 81);
        dotsLp.bottomMargin = UiUtil.dp(this, 14.0f);
        frameLayout.addView(this.dots, dotsLp);

        this.reorderBar = buildReorderBar();
        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(-1, -2, 81);
        barLp.leftMargin = UiUtil.dp(this, 20.0f);
        barLp.rightMargin = UiUtil.dp(this, 20.0f);
        barLp.bottomMargin = UiUtil.dp(this, 26.0f);
        frameLayout.addView(this.reorderBar, barLp);

        this.grid.setOnOrderChangedListener(new PagedGridView.OnOrderChangedListener() { // from class: ginlemon.smartdrawer.FolderActivity.2
            @Override // ginlemon.smartdrawer.PagedGridView.OnOrderChangedListener
            public void onOrderChanged(List<AppItem> list) {
                FolderActivity.this.saveOrder(list);
            }
        });
        setContentView(frameLayout);
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        reload();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void reload() {
        boolean showHidden = AppConfig.getShowHidden(this);
        List<AppItem> listLoad = AppsRepo.load(this, true, false, AppConfig.getHiddenSet(this));
        ArrayList arrayList = new ArrayList();
        for (AppItem appItem : listLoad) {
            if (showHidden || !appItem.isHidden) {
                arrayList.add(appItem);
            }
        }
        AppsRepo.applyOrder(arrayList, AppConfig.getOrder(this, true));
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
        done.setOnClickListener(new View.OnClickListener() { // from class: ginlemon.smartdrawer.FolderActivity.3
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                FolderActivity.this.exitReorderMode();
            }
        });
        return bar;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void enterReorderMode() {
        this.grid.setReorderMode(true);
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
        AppConfig.setOrder(this, true, arrayList);
    }

    @Override // android.app.Activity
    public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        if (event != null && event.getAction() == android.view.KeyEvent.ACTION_DOWN && this.grid != null) {
            int key = event.getKeyCode();
            int delta = 0;
            if (key == android.view.KeyEvent.KEYCODE_PAGE_UP || key == android.view.KeyEvent.KEYCODE_DPAD_LEFT) {
                delta = -1;
            } else if (key == android.view.KeyEvent.KEYCODE_PAGE_DOWN || key == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) {
                delta = 1;
            }
            if (delta != 0 && this.grid.pageBy(delta)) {
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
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

    @Override // ginlemon.smartdrawer.PagedGridView.Callbacks
    public void onItemClicked(AppItem appItem) {
        if (appItem.isFolder) {
            return;
        }
        UiUtil.launch(this, appItem);
    }

    @Override // ginlemon.smartdrawer.PagedGridView.Callbacks
    public void onItemLongClicked(AppItem appItem, View view) {
        UiUtil.showAppPopup(this, appItem, view, new Runnable() { // from class: ginlemon.smartdrawer.FolderActivity.4
            @Override // java.lang.Runnable
            public void run() {
                FolderActivity.this.reload();
            }
        }, new Runnable() { // from class: ginlemon.smartdrawer.FolderActivity.5
            @Override // java.lang.Runnable
            public void run() {
                FolderActivity.this.enterReorderMode();
            }
        });
    }

    @Override // android.app.Activity
    protected void onActivityResult(int i, int i2, Intent intent) {
        super.onActivityResult(i, i2, intent);
        if (i == 3001) {
            UiUtil.onUninstallResult(this, i2);
        }
    }

    @Override // ginlemon.smartdrawer.PagedGridView.Callbacks
    public void onPageChanged(int i, int i2) {
        UiUtil.renderDots(this, this.dots, i, i2);
    }
}
