package com.jlr.archlauncher;

import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/** Kısa ve tok animasyonlar — hiçbiri 200 ms'yi geçmiyor. */
public final class Anim {
    private Anim() {}

    private static final DecelerateInterpolator DECEL = new DecelerateInterpolator(2.0f);
    private static final OvershootInterpolator OVER = new OvershootInterpolator(2.2f);

    /** Simgeye basınca hafif çök-ve-geri-fırla. */
    public static void tap(View v) {
        v.animate().cancel();
        v.setScaleX(1f); v.setScaleY(1f);
        v.animate().scaleX(0.88f).scaleY(0.88f).setDuration(55)
                .setInterpolator(DECEL)
                .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f)
                        .setDuration(130).setInterpolator(OVER).start())
                .start();
    }

    /** Izgara içeriği değişince kademeli, çok hızlı giriş. */
    public static void stagger(ViewGroup parent) {
        int n = parent.getChildCount();
        for (int i = 0; i < n; i++) {
            View c = parent.getChildAt(i);
            c.animate().cancel();
            c.setAlpha(0f);
            c.setTranslationY(dp(c, 10));
            c.setScaleX(0.94f);
            c.setScaleY(0.94f);
            c.animate()
                    .alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                    .setStartDelay(Math.min(i, 11) * 11L)
                    .setDuration(140)
                    .setInterpolator(DECEL)
                    .start();
        }
    }

    public static void fadeIn(View v, long ms) {
        if (v.getVisibility() == View.VISIBLE && v.getAlpha() == 1f) return;
        v.animate().cancel();
        v.setVisibility(View.VISIBLE);
        v.animate().alpha(1f).setDuration(ms).setInterpolator(DECEL).start();
    }

    public static void fadeOut(final View v, long ms) {
        if (v.getVisibility() != View.VISIBLE) return;
        v.animate().cancel();
        v.animate().alpha(0f).setDuration(ms).setInterpolator(DECEL)
                .withEndAction(() -> v.setVisibility(View.GONE)).start();
    }

    private static float dp(View v, float d) {
        return d * v.getResources().getDisplayMetrics().density;
    }
}
