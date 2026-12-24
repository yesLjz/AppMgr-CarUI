package ginlemon.smartdrawer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class IconUtil {
    private IconUtil() {
    }

    public static Drawable folderIcon(Context context, List<Drawable> list) {
        float f = context.getResources().getDisplayMetrics().density;
        int i = (int) (96.0f * f);
        int i2 = (int) (f * 10.0f);
        Bitmap bitmapCreateBitmap = Bitmap.createBitmap(i, i, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmapCreateBitmap);
        Paint paint = new Paint(1);
        paint.setColor(0xFF212D3B);
        float f2 = i;
        RectF rectF = new RectF(0.0f, 0.0f, f2, f2);
        float f3 = f2 * 0.22f;
        canvas.drawRoundRect(rectF, f3, f3, paint);
        int i3 = (i - (i2 * 3)) / 2;
        for (int i4 = 0; i4 < 4 && i4 < list.size(); i4++) {
            Drawable drawable = list.get(i4);
            int i5 = i3 + i2;
            int i6 = ((i4 % 2) * i5) + i2;
            int i7 = ((i4 / 2) * i5) + i2;
            drawable.setBounds(i6, i7, i6 + i3, i7 + i3);
            drawable.draw(canvas);
        }
        return new BitmapDrawable(context.getResources(), bitmapCreateBitmap);
    }
}
