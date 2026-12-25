package ginlemon.smartdrawer;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Scroller;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public class PagedGridView extends ViewGroup {
    private static final long AUTO_PAGE_INTERVAL = 450;
    public static final int DEFAULT_LEVEL = 3;
    private static final int FLING_MIN_VELOCITY_DP = 800;
    public static final int MAX_LEVEL = 10;
    public static final int MIN_LEVEL = 1;
    private Callbacks callbacks;
    private int currentPage;
    private float downX;
    private float downY;
    private float dragDownCanvasX;
    private float dragDownY;
    private int dragFrom;
    private float dragOffsetX;
    private float dragOffsetY;
    private int dragTo;
    private View dragView;
    private boolean dragging;
    private final int flingVel;
    private int iconLevel;
    private int iconSize;
    private int itemHeight;
    private int itemWidth;
    private final List<AppItem> items;
    private long lastAutoPageAt;
    private float lastFingerX;
    private float lastFingerY;
    private float lastX;
    private OnOrderChangedListener orderListener;
    private int pageCount;
    private boolean rebuildScheduled;
    private boolean reorderMode;
    private final Scroller scroller;
    private int titleSize;
    private final int touchSlop;
    private VelocityTracker tracker;
    public static final String[] LEVEL_NAMES = {"极小", "偏小", "标准", "适中", "偏大", "大", "特大", "超大", "极大", "巨"};
    private static final int[][] LEVEL_DIMENS = {new int[]{78, 98, 46, 13}, new int[]{94, 118, 56, 14}, new int[]{118, 148, 72, 15}, new int[]{134, 168, 82, 16}, new int[]{150, 188, 92, 17}, new int[]{166, 208, 102, 18}, new int[]{182, 228, 112, 19}, new int[]{198, 248, 122, 20}, new int[]{214, 268, 132, 21}, new int[]{230, 288, 142, 22}};

    public interface Callbacks {
        void onItemClicked(AppItem appItem);

        void onItemLongClicked(AppItem appItem, View view);

        void onPageChanged(int i, int i2);
    }

    public interface OnOrderChangedListener {
        void onOrderChanged(List<AppItem> list);
    }

    public PagedGridView(Context context) {
        this(context, 3);
    }

    public PagedGridView(Context context, int i) {
        super(context);
        this.items = new ArrayList();
        this.iconLevel = 3;
        this.rebuildScheduled = false;
        this.reorderMode = false;
        this.dragFrom = -1;
        this.dragTo = -1;
        this.dragging = false;
        this.lastAutoPageAt = 0L;
        this.scroller = new Scroller(context);
        float f = context.getResources().getDisplayMetrics().density;
        applyLevel(i);
        this.flingVel = (int) (f * 800.0f);
        this.touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setPadding(0, dp(80.0f), 0, dp(46.0f));
    }

    private void applyLevel(int i) {
        if (i < 1) {
            i = 1;
        }
        if (i > 10) {
            i = 10;
        }
        this.iconLevel = i;
        int[] iArr = LEVEL_DIMENS[i - 1];
        this.itemWidth = dp(iArr[0]);
        this.itemHeight = dp(iArr[1]);
        this.iconSize = dp(iArr[2]);
        this.titleSize = iArr[3];
    }

    public void setIconLevel(int i) {
        applyLevel(i);
        requestRebuild();
    }

    public int getIconLevel() {
        return this.iconLevel;
    }

    public void setCallbacks(Callbacks callbacks) {
        this.callbacks = callbacks;
    }

    public void setItems(List<AppItem> list) {
        setItems(list, false);
    }

    /** resetPage 为 true 时回到第一页（搜索过滤后使用）。 */
    public void setItems(List<AppItem> list, boolean resetPage) {
        this.items.clear();
        this.items.addAll(list);
        if (resetPage) {
            this.currentPage = 0;
            this.scroller.abortAnimation();
            if (getScrollX() != 0) {
                scrollTo(0, 0);
            }
        }
        resetDragState();
        requestRebuild();
    }

    /** 重排模式快捷操作：在列表中查找应用所在位置，找不到返回 -1。 */
    public int indexOf(AppItem appItem) {
        if (appItem == null) {
            return -1;
        }
        for (int i = 0; i < this.items.size(); i++) {
            if (this.items.get(i) == appItem) {
                return i;
            }
        }
        return -1;
    }

    public int itemCount() {
        return this.items.size();
    }

    /**
     * 重排模式快捷操作：把第 from 个应用移动到 to（to=0 即置顶）。
     * 自动跳到目标所在页并通知顺序变化（由调用方持久化）。
     */
    public boolean moveItem(int from, int to) {
        int n = this.items.size();
        if (from < 0 || from >= n || to < 0 || to >= n || from == to) {
            return false;
        }
        AppItem moved = this.items.remove(from);
        this.items.add(to, moved);
        int per = Math.max(1, perPage());
        int targetPage = to / per;
        if (this.pageCount > 0) {
            targetPage = Math.min(targetPage, this.pageCount - 1);
        }
        this.currentPage = Math.max(0, targetPage);
        this.scroller.abortAnimation();
        OnOrderChangedListener listener = this.orderListener;
        if (listener != null) {
            listener.onOrderChanged(new ArrayList(this.items));
        }
        rebuild();
        return true;
    }

    public void setOnOrderChangedListener(OnOrderChangedListener onOrderChangedListener) {
        this.orderListener = onOrderChangedListener;
    }

    public boolean isReorderMode() {
        return this.reorderMode;
    }

    public void setReorderMode(boolean z) {
        if (this.reorderMode == z) {
            return;
        }
        this.reorderMode = z;
        resetDragState();
        rebuild();
    }

    public void requestRebuild() {
        if (getWidth() > 0 && getHeight() > 0) {
            rebuild();
        } else {
            postDelayed(new Runnable() { // from class: ginlemon.smartdrawer.PagedGridView.1
                private int tries = 0;

                @Override // java.lang.Runnable
                public void run() {
                    if (PagedGridView.this.getWidth() > 0 && PagedGridView.this.getHeight() > 0) {
                        PagedGridView.this.rebuild();
                        return;
                    }
                    int i = this.tries;
                    this.tries = i + 1;
                    if (i < 60) {
                        PagedGridView.this.postDelayed(this, 16L);
                    }
                }
            }, 16L);
        }
    }

    private int dp(float f) {
        return (int) ((f * getContext().getResources().getDisplayMetrics().density) + 0.5f);
    }

    private int innerHeight() {
        return (getHeight() - getPaddingTop()) - getPaddingBottom();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void rebuild() {
        removeAllViews();
        this.scroller.abortAnimation();
        int width = getWidth();
        int iInnerHeight = innerHeight();
        if (width <= 0 || iInnerHeight <= 0 || this.items.isEmpty()) {
            this.pageCount = 0;
            this.currentPage = 0;
            notifyPage();
            requestLayout();
            return;
        }
        int iMax = Math.max(1, width / this.itemWidth) * Math.max(1, iInnerHeight / this.itemHeight);
        int size = ((this.items.size() + iMax) - 1) / iMax;
        this.pageCount = size;
        if (this.currentPage >= size) {
            this.currentPage = size - 1;
        }
        if (this.currentPage < 0) {
            this.currentPage = 0;
        }
        for (int i = 0; i < this.items.size(); i++) {
            addView(buildCell(this.items.get(i), i), new ViewGroup.LayoutParams(this.itemWidth, this.itemHeight));
        }
        scrollTo(this.currentPage * width, 0);
        notifyPage();
        requestLayout();
        invalidate();
    }

    private View buildCell(final AppItem appItem, int i) {
        View viewBuildCellContent = buildCellContent(appItem);
        if (!this.reorderMode) {
            viewBuildCellContent.setOnClickListener(new View.OnClickListener() { // from class: ginlemon.smartdrawer.PagedGridView.2
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    if (PagedGridView.this.callbacks != null) {
                        PagedGridView.this.callbacks.onItemClicked(appItem);
                    }
                }
            });
            viewBuildCellContent.setOnLongClickListener(new View.OnLongClickListener() { // from class: ginlemon.smartdrawer.PagedGridView.3
                @Override // android.view.View.OnLongClickListener
                public boolean onLongClick(View view) {
                    if (PagedGridView.this.callbacks == null) {
                        return true;
                    }
                    PagedGridView.this.callbacks.onItemLongClicked(appItem, view);
                    return true;
                }
            });
            return viewBuildCellContent;
        }
        Context context = getContext();
        FrameLayout frameLayout = new FrameLayout(context);
        frameLayout.addView(viewBuildCellContent, new FrameLayout.LayoutParams(-1, -1));
        TextView textView = new TextView(context);
        textView.setText(String.valueOf(i + 1));
        UiKit.text(textView, Math.max(12, this.titleSize - 3), UiKit.ON_ACCENT, true);
        textView.setGravity(17);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setShape(GradientDrawable.OVAL);
        gradientDrawable.setColor(UiKit.ACCENT);
        textView.setBackground(gradientDrawable);
        textView.setElevation(dp(4.0f));
        int iDp = dp(24.0f);
        FrameLayout.LayoutParams badgeLp = new FrameLayout.LayoutParams(iDp, iDp, 8388659);
        badgeLp.leftMargin = dp(4.0f);
        badgeLp.topMargin = dp(4.0f);
        frameLayout.addView(textView, badgeLp);
        frameLayout.setClickable(false);
        frameLayout.setLongClickable(false);
        return frameLayout;
    }

    private View buildCellContent(AppItem appItem) {
        Context context = getContext();
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(1);
        linearLayout.setGravity(17);
        linearLayout.setBackgroundResource(R.drawable.item_bg);
        ImageView imageView = new ImageView(context);
        Drawable drawableLoadIcon = appItem.icon;
        if (drawableLoadIcon == null) {
            drawableLoadIcon = context.getApplicationInfo().loadIcon(context.getPackageManager());
        }
        imageView.setImageDrawable(drawableLoadIcon);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        imageView.setAdjustViewBounds(true);
        int i = this.iconSize;
        linearLayout.addView(imageView, new LinearLayout.LayoutParams(i, i));
        TextView textView = new TextView(context);
        textView.setText(appItem.label);
        UiKit.text(textView, this.titleSize, UiKit.TEXT, false);
        textView.setMaxLines(1);
        textView.setEllipsize(TextUtils.TruncateAt.END);
        textView.setGravity(17);
        textView.setShadowLayer(4.0f, 0.0f, 1.0f, 0x99000000);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.topMargin = dp(9.0f);
        linearLayout.addView(textView, layoutParams);
        return linearLayout;
    }

    private void notifyPage() {
        Callbacks callbacks = this.callbacks;
        if (callbacks != null) {
            callbacks.onPageChanged(this.currentPage, this.pageCount);
        }
    }

    @Override // android.view.View
    protected void onMeasure(int i, int i2) {
        setMeasuredDimension(View.MeasureSpec.getSize(i), View.MeasureSpec.getSize(i2));
        int iMakeMeasureSpec = View.MeasureSpec.makeMeasureSpec(this.itemWidth, 1073741824);
        int iMakeMeasureSpec2 = View.MeasureSpec.makeMeasureSpec(this.itemHeight, 1073741824);
        for (int i3 = 0; i3 < getChildCount(); i3++) {
            getChildAt(i3).measure(iMakeMeasureSpec, iMakeMeasureSpec2);
        }
    }

    @Override // android.view.ViewGroup, android.view.View
    protected void onLayout(boolean z, int i, int i2, int i3, int i4) {
        int width = getWidth();
        int iInnerHeight = innerHeight();
        int paddingTop = getPaddingTop();
        if (width <= 0 || iInnerHeight <= 0) {
            return;
        }
        int iMax = Math.max(1, width / this.itemWidth);
        int iMax2 = Math.max(1, iInnerHeight / this.itemHeight);
        int i5 = iMax * iMax2;
        int iMax3 = paddingTop;
        for (int i7 = 0; i7 < getChildCount(); i7++) {
            View childAt = getChildAt(i7);
            int i8 = i7 % i5;
            int iMax4 = (i7 / i5) * width;
            int i9 = this.itemWidth;
            int i10 = iMax4 + ((i8 % iMax) * i9);
            int i11 = this.itemHeight;
            int i12 = ((i8 / iMax) * i11) + iMax3;
            childAt.layout(i10, i12, i9 + i10, i11 + i12);
        }
    }

    @Override // android.view.View
    protected void onSizeChanged(int i, int i2, int i3, int i4) {
        super.onSizeChanged(i, i2, i3, i4);
        scheduleRebuild();
    }

    private void scheduleRebuild() {
        if (this.rebuildScheduled) {
            return;
        }
        this.rebuildScheduled = true;
        post(new Runnable() { // from class: ginlemon.smartdrawer.PagedGridView.4
            @Override // java.lang.Runnable
            public void run() {
                PagedGridView.this.rebuildScheduled = false;
                PagedGridView.this.rebuild();
            }
        });
    }

    private int maxScroll() {
        return Math.max(0, (this.pageCount - 1) * Math.max(1, getWidth()));
    }

    private int clampX(int i) {
        return Math.min(maxScroll(), Math.max(0, i));
    }

    private void beginDrag(MotionEvent motionEvent) {
        VelocityTracker velocityTracker = this.tracker;
        if (velocityTracker == null) {
            this.tracker = VelocityTracker.obtain();
        } else {
            velocityTracker.clear();
        }
        this.tracker.addMovement(motionEvent);
        this.lastX = motionEvent.getX();
        if (this.scroller.isFinished()) {
            return;
        }
        this.scroller.abortAnimation();
    }

    @Override // android.view.ViewGroup
    public boolean onInterceptTouchEvent(MotionEvent motionEvent) {
        if (this.reorderMode) {
            return true;
        }
        int actionMasked = motionEvent.getActionMasked();
        if (actionMasked == 0) {
            this.downX = motionEvent.getX();
            this.downY = motionEvent.getY();
            this.lastX = this.downX;
            return false;
        }
        if (actionMasked != 2) {
            return false;
        }
        float x = motionEvent.getX() - this.downX;
        float y = motionEvent.getY() - this.downY;
        if (this.pageCount <= 1 || Math.abs(x) <= this.touchSlop || Math.abs(x) <= Math.abs(y)) {
            return false;
        }
        beginDrag(motionEvent);
        return true;
    }

    @Override // android.view.View
    public boolean onTouchEvent(MotionEvent motionEvent) {
        int iRound;
        if (this.reorderMode) {
            return handleReorderTouch(motionEvent);
        }
        int actionMasked = motionEvent.getActionMasked();
        if (actionMasked == 0) {
            beginDrag(motionEvent);
            return true;
        }
        if (actionMasked != 1) {
            if (actionMasked == 2) {
                VelocityTracker velocityTracker = this.tracker;
                if (velocityTracker == null) {
                    beginDrag(motionEvent);
                } else {
                    velocityTracker.addMovement(motionEvent);
                }
                float x = this.lastX - motionEvent.getX();
                this.lastX = motionEvent.getX();
                scrollTo(clampX((int) (getScrollX() + x)), 0);
                return true;
            }
            if (actionMasked != 3) {
                return super.onTouchEvent(motionEvent);
            }
        }
        VelocityTracker velocityTracker2 = this.tracker;
        if (velocityTracker2 != null) {
            velocityTracker2.addMovement(motionEvent);
            this.tracker.computeCurrentVelocity(1000, 10000.0f);
            float xVelocity = this.tracker.getXVelocity();
            this.tracker.recycle();
            this.tracker = null;
            int iMax = Math.max(1, getWidth());
            int i = this.flingVel;
            if (xVelocity < (-i)) {
                iRound = this.currentPage + 1;
            } else if (xVelocity > i) {
                iRound = this.currentPage - 1;
            } else {
                iRound = Math.round(getScrollX() / iMax);
            }
            snapTo(iRound);
        }
        return true;
    }

    private boolean handleReorderTouch(MotionEvent motionEvent) {
        int actionMasked = motionEvent.getActionMasked();
        if (actionMasked == 0) {
            float x = motionEvent.getX() + getScrollX();
            float y = motionEvent.getY();
            this.lastFingerX = motionEvent.getX();
            this.lastFingerY = y;
            this.lastX = motionEvent.getX();
            this.dragging = false;
            int iHitIndex = hitIndex(x, y);
            this.dragFrom = iHitIndex;
            this.dragTo = iHitIndex;
            if (iHitIndex >= 0 && iHitIndex < getChildCount()) {
                this.dragView = getChildAt(this.dragFrom);
                int[] iArrComputeSlot = computeSlot(this.dragFrom);
                this.dragOffsetX = x - iArrComputeSlot[0];
                this.dragOffsetY = y - iArrComputeSlot[1];
            } else {
                this.dragView = null;
                this.dragFrom = -1;
            }
            this.dragDownCanvasX = x;
            this.dragDownY = y;
            return true;
        }
        if (actionMasked != 1) {
            if (actionMasked == 2) {
                float x2 = motionEvent.getX() + getScrollX();
                float y2 = motionEvent.getY();
                this.lastFingerX = motionEvent.getX();
                this.lastFingerY = y2;
                if (this.dragView == null) {
                    float x3 = this.lastX - motionEvent.getX();
                    this.lastX = motionEvent.getX();
                    if (this.pageCount > 1 && Math.abs(x3) < getWidth()) {
                        scrollTo(clampX((int) (getScrollX() + x3)), 0);
                    }
                    return true;
                }
                if (!this.dragging) {
                    if (Math.abs(x2 - this.dragDownCanvasX) < this.touchSlop && Math.abs(y2 - this.dragDownY) < this.touchSlop) {
                        return true;
                    }
                    this.dragging = true;
                    this.dragView.setTranslationZ(dp(24.0f));
                    this.dragView.setScaleX(1.06f);
                    this.dragView.setScaleY(1.06f);
                    this.dragView.setAlpha(0.92f);
                }
                syncDragViewToFinger();
                int iHitIndex2 = hitIndex(x2, y2);
                if (iHitIndex2 >= 0 && iHitIndex2 != this.dragTo) {
                    this.dragTo = iHitIndex2;
                    applySlotShifts();
                }
                maybeAutoPage();
                return true;
            }
            if (actionMasked != 3) {
                return true;
            }
        }
        finishReorderDrag(motionEvent.getActionMasked() == 1);
        return true;
    }

    private void syncDragViewToFinger() {
        int i;
        if (this.dragView == null || (i = this.dragFrom) < 0) {
            return;
        }
        int[] iArrComputeSlot = computeSlot(i);
        this.dragView.setTranslationX(((this.lastFingerX + getScrollX()) - this.dragOffsetX) - iArrComputeSlot[0]);
        this.dragView.setTranslationY((this.lastFingerY - this.dragOffsetY) - iArrComputeSlot[1]);
    }

    private void applySlotShifts() {
        int i;
        int iPerPage = perPage();
        if (iPerPage <= 0) {
            return;
        }
        int i2 = this.dragFrom;
        if (i2 < 0 || (i = this.dragTo) < 0 || i2 == i || i2 / iPerPage != i / iPerPage) {
            clearSlotShifts();
            return;
        }
        int i3 = i2 / iPerPage;
        int i4 = i2 % iPerPage;
        int i5 = i % iPerPage;
        for (int i6 = 0; i6 < getChildCount(); i6++) {
            View childAt = getChildAt(i6);
            if (childAt != this.dragView && i6 / iPerPage == i3) {
                int i7 = i6 % iPerPage;
                int i8 = (i4 >= i5 || i7 <= i4 || i7 > i5) ? (i4 <= i5 || i7 < i5 || i7 >= i4) ? i7 : i7 + 1 : i7 - 1;
                if (i8 == i7) {
                    childAt.setTranslationX(0.0f);
                    childAt.setTranslationY(0.0f);
                } else {
                    int[] iArrComputeSlot = computeSlot(i6);
                    int[] iArrComputeSlot2 = computeSlot((i3 * iPerPage) + i8);
                    childAt.setTranslationX(iArrComputeSlot2[0] - iArrComputeSlot[0]);
                    childAt.setTranslationY(iArrComputeSlot2[1] - iArrComputeSlot[1]);
                }
            }
        }
    }

    private void clearSlotShifts() {
        for (int i = 0; i < getChildCount(); i++) {
            View childAt = getChildAt(i);
            if (childAt != this.dragView) {
                childAt.setTranslationX(0.0f);
                childAt.setTranslationY(0.0f);
            }
        }
    }

    private void maybeAutoPage() {
        int i;
        int width = getWidth();
        if (width > 0) {
            int i2 = 1;
            if (this.pageCount <= 1) {
                return;
            }
            long jCurrentTimeMillis = System.currentTimeMillis();
            if (jCurrentTimeMillis - this.lastAutoPageAt < AUTO_PAGE_INTERVAL) {
                return;
            }
            int iMax = Math.max(dp(30.0f), (int) (width * 0.08f));
            float f = this.lastFingerX;
            if (f < iMax) {
                i2 = -1;
            } else if (f <= width - iMax) {
                i2 = 0;
            }
            if (i2 != 0 && (i = this.currentPage + i2) >= 0 && i < this.pageCount) {
                this.lastAutoPageAt = jCurrentTimeMillis;
                snapTo(i);
            }
        }
    }

    private void finishReorderDrag(boolean z) {
        int i = this.dragFrom;
        int i2 = this.dragTo;
        boolean z2 = z && this.dragging && i >= 0 && i2 >= 0 && i2 != i && i2 < this.items.size();
        // 重排模式下轻点（未发生拖动）图标：弹出置顶/上移/下移快捷操作
        boolean tapped = z && !this.dragging && i >= 0 && i < this.items.size();
        View view = this.dragView;
        if (view != null) {
            view.setTranslationX(0.0f);
            this.dragView.setTranslationY(0.0f);
            this.dragView.setScaleX(1.0f);
            this.dragView.setScaleY(1.0f);
            this.dragView.setAlpha(1.0f);
            this.dragView.setTranslationZ(0.0f);
        }
        clearSlotShifts();
        this.dragView = null;
        this.dragging = false;
        this.dragFrom = -1;
        this.dragTo = -1;
        if (z2) {
            this.items.add(Math.max(0, Math.min(i2, this.items.size())), this.items.remove(i));
            OnOrderChangedListener onOrderChangedListener = this.orderListener;
            if (onOrderChangedListener != null) {
                onOrderChangedListener.onOrderChanged(new ArrayList(this.items));
            }
        }
        rebuild();
        if (tapped && this.callbacks != null && i < this.items.size()) {
            this.callbacks.onItemClicked(this.items.get(i));
        }
    }

    private void resetDragState() {
        this.dragView = null;
        this.dragging = false;
        this.dragFrom = -1;
        this.dragTo = -1;
    }

    private int perPage() {
        int width = getWidth();
        int iInnerHeight = innerHeight();
        if (width <= 0 || iInnerHeight <= 0) {
            return 0;
        }
        return Math.max(1, width / this.itemWidth) * Math.max(1, iInnerHeight / this.itemHeight);
    }

    private int[] computeSlot(int i) {
        int width = getWidth();
        int iInnerHeight = innerHeight();
        int iMax = Math.max(1, width / this.itemWidth);
        int iMax2 = Math.max(1, iInnerHeight / this.itemHeight);
        int iMax3 = Math.max(1, iMax * iMax2);
        int paddingTop = getPaddingTop();
        int i3 = i % iMax3;
        return new int[]{((i / iMax3) * width) + ((i3 % iMax) * this.itemWidth), paddingTop + ((i3 / iMax) * this.itemHeight)};
    }

    private int hitIndex(float f, float f2) {
        int i;
        int width = getWidth();
        int iInnerHeight = innerHeight();
        if (width > 0 && iInnerHeight > 0) {
            int iMax = Math.max(1, width / this.itemWidth);
            int iMax2 = Math.max(1, iInnerHeight / this.itemHeight);
            int i2 = iMax * iMax2;
            int paddingTop = getPaddingTop();
            int i4 = (int) (f / width);
            if (i4 >= 0 && i4 < Math.max(1, this.pageCount)) {
                float fMax = f - (i4 * width);
                float f3 = f2 - paddingTop;
                if (fMax >= 0.0f && f3 >= 0.0f) {
                    int i5 = (int) (fMax / this.itemWidth);
                    int i6 = (int) (f3 / this.itemHeight);
                    if (i5 < iMax && i6 < iMax2 && (i = (i4 * i2) + (i6 * iMax) + i5) < this.items.size()) {
                        return i;
                    }
                }
            }
        }
        return -1;
    }

    public void snapTo(int i) {
        int iMin = Math.min(Math.max(0, i), Math.max(0, this.pageCount - 1));
        this.currentPage = iMin;
        this.scroller.startScroll(getScrollX(), 0, (iMin * Math.max(1, getWidth())) - getScrollX(), 0);
        postInvalidateOnAnimation();
        notifyPage();
    }

    @Override // android.view.View
    public void computeScroll() {
        if (this.scroller.computeScrollOffset()) {
            scrollTo(this.scroller.getCurrX(), 0);
            if (this.dragging && this.dragView != null) {
                syncDragViewToFinger();
            }
            postInvalidateOnAnimation();
        }
    }
}
