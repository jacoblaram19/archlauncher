package com.jlr.archlauncher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * Sağdaki harf şeridi. Parmak basılı tutulup sürüklendikçe harfler macOS dock'u gibi
 * büyür (hedef büyür => isabet kolaylaşır), her harf geçişinde kısa bir titreşim olur.
 */
public class AlphabetBar extends View {

    /** İlk eleman "favorilere dön" yıldızı. */
    public static final char HOME = '★';
    private static final String ITEMS = HOME + "#ABCDEFGHIJKLMNOPQRSTUVWXYZ";

    public interface Listener {
        void onScrubStart();
        /** Parmak yeni bir harfe geldi. */
        void onLetter(char c);
        void onScrubEnd(char c);
    }

    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rail = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tmp = new RectF();

    private Listener listener;
    private AppRepository repo;
    private Prefs prefs;
    private Vibrator vibrator;

    private float baseSize;
    private float slotH;
    private float touchY = -1f;
    private float magnify = 0f;          // 0..1, dokunma ile animasyonlu
    private int activeIndex = -1;        // parmağın üstünde olduğu
    private int selectedIndex = 0;       // bırakıldıktan sonra seçili kalan
    private ValueAnimator magAnim;

    // Büyütme profili
    private static final float SIGMA = 1.55f;
    private static final float MAX_BOOST = 1.25f;   // merkezde 2.25x
    private static final float POP_OUT_DP = 14f;

    public AlphabetBar(Context c) { this(c, null); }
    public AlphabetBar(Context c, AttributeSet a) {
        super(c, a);
        setClickable(true);
        text.setTypeface(Fonts.bold(c));
        text.setTextAlign(Paint.Align.CENTER);
        pill.setColor(0x33FFFFFF);
        rail.setColor(0x14FFFFFF);
        vibrator = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
    }

    public void bind(AppRepository r, Prefs p, Listener l) {
        this.repo = r; this.prefs = p; this.listener = l;
    }

    public void setSelectedLetter(char c) {
        int idx = ITEMS.indexOf(c);
        if (idx != selectedIndex) { selectedIndex = idx; invalidate(); }
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        slotH = (float) h / ITEMS.length();
        baseSize = Math.min(slotH * 0.72f, dp(15f));
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    private float centerOf(int i) { return slotH * (i + 0.5f); }

    /** i. harfin, parmağın konumuna göre büyüme miktarı (0..MAX_BOOST). */
    private float boostOf(int i) {
        if (magnify <= 0f || touchY < 0f) return 0f;
        float d = (touchY - centerOf(i)) / slotH;
        return MAX_BOOST * magnify * (float) Math.exp(-(d * d) / (2f * SIGMA * SIGMA));
    }

    @Override protected void onDraw(Canvas canvas) {
        float cx = getWidth() * 0.62f;
        float popMax = dp(POP_OUT_DP);

        // ince dikey ray
        float railX = getWidth() * 0.96f;
        canvas.drawRect(railX, slotH * 0.4f, railX + dp(1f), getHeight() - slotH * 0.4f, rail);

        for (int i = 0; i < ITEMS.length(); i++) {
            char c = ITEMS.charAt(i);
            float boost = boostOf(i);
            float size = baseSize * (1f + boost);
            float cy = centerOf(i);
            float x = cx - popMax * (boost / MAX_BOOST);

            boolean isHome = (c == HOME);
            boolean has = isHome || (repo != null && (c == '#' ? repo.hasLetter('#') : repo.hasLetter(c)));
            boolean active = (i == activeIndex && magnify > 0.05f);
            boolean selected = (i == selectedIndex);

            int color;
            if (active)        color = 0xFFFFFFFF;
            else if (selected) color = 0xFF1793D1;
            else if (has)      color = 0xFFE6EDF3;
            else               color = 0xFF4A5563;

            int alpha = active ? 255 : (has ? (int) (170 + 85 * (boost / MAX_BOOST)) : 90);

            if (active) {
                float r = size * 0.92f;
                tmp.set(x - r, cy - r, x + r, cy + r);
                pill.setColor(0x331793D1);
                canvas.drawRoundRect(tmp, r, r, pill);
            }

            text.setColor(color);
            text.setAlpha(alpha);
            text.setTextSize(size);
            // dikey ortalama
            Paint.FontMetrics fm = text.getFontMetrics();
            float baseline = cy - (fm.ascent + fm.descent) / 2f;
            canvas.drawText(String.valueOf(c), x, baseline, text);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                animateMagnify(1f, 90);
                if (listener != null) listener.onScrubStart();
                updateTouch(e.getY(), true);
                return true;

            case MotionEvent.ACTION_MOVE:
                updateTouch(e.getY(), false);
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                getParent().requestDisallowInterceptTouchEvent(false);
                char c = (activeIndex >= 0) ? ITEMS.charAt(activeIndex) : HOME;
                animateMagnify(0f, 160);
                if (listener != null) listener.onScrubEnd(c);
                activeIndex = -1;
                invalidate();
                return true;
        }
        return super.onTouchEvent(e);
    }

    private void updateTouch(float y, boolean force) {
        touchY = y;
        int idx = (int) (y / slotH);
        if (idx < 0) idx = 0;
        if (idx >= ITEMS.length()) idx = ITEMS.length() - 1;
        if (idx != activeIndex || force) {
            activeIndex = idx;
            selectedIndex = idx;
            tick();
            if (listener != null) listener.onLetter(ITEMS.charAt(idx));
        }
        invalidate();
    }

    /** Harf geçişindeki kısa, keskin titreşim. */
    private void tick() {
        if (prefs != null && !prefs.haptics()) return;
        if (vibrator == null || !vibrator.hasVibrator()) return;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK));
            } else {
                vibrator.vibrate(VibrationEffect.createOneShot(8, 60));
            }
        } catch (Exception ignored) { }
    }

    private void animateMagnify(float to, long ms) {
        if (magAnim != null) magAnim.cancel();
        magAnim = ValueAnimator.ofFloat(magnify, to);
        magAnim.setDuration(ms);
        magAnim.setInterpolator(new DecelerateInterpolator(1.6f));
        magAnim.addUpdateListener(a -> {
            magnify = (float) a.getAnimatedValue();
            invalidate();
        });
        magAnim.start();
    }
}
