package com.jlr.archlauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

/** Arch Linux logosu — path ile çizilmiş, çözünürlükten bağımsız. */
public class ArchLogoView extends View {

    private final Path path = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int color = 0xFF1793D1;

    public ArchLogoView(Context c) { this(c, null); }
    public ArchLogoView(Context c, AttributeSet a) {
        super(c, a);
        paint.setStyle(Paint.Style.FILL);
    }

    public void setLogoColor(int c) { color = c; invalidate(); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        buildPath(w, h);
    }

    /**
     * Normalize edilmiş koordinatlardan logo: dış üçgen + içi boş "∧" gövdesi,
     * alt köşelerde logonun karakteristik köşeli ısırıkları.
     */
    private void buildPath(int w, int h) {
        float[][] pts = {
                {0.500f, 0.000f},   // tepe
                {0.640f, 0.330f},   // sağ üst kenar
                {0.575f, 0.284f},   // küçük içe basamak
                {0.610f, 0.395f},
                {0.905f, 0.845f},   // sağ alt, ısırıktan önce
                {0.842f, 0.900f},   // köşeli ısırık
                {1.000f, 1.000f},   // sağ alt köşe
                {0.762f, 1.000f},
                {0.500f, 0.352f},   // iç tepe (boşluğun ucu)
                {0.238f, 1.000f},
                {0.000f, 1.000f},   // sol alt köşe
                {0.158f, 0.900f},
                {0.095f, 0.845f},
                {0.390f, 0.395f},
                {0.425f, 0.284f},
                {0.360f, 0.330f},
        };
        path.reset();
        for (int i = 0; i < pts.length; i++) {
            float x = pts[i][0] * w, y = pts[i][1] * h;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
    }

    @Override protected void onDraw(Canvas canvas) {
        paint.setColor(color);
        canvas.drawPath(path, paint);
    }
}
