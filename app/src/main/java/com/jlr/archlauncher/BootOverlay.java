package com.jlr.archlauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

/**
 * Soğuk açılışta bir kerelik systemd tarzı boot log'u. Yaklaşık 900 ms sürer,
 * dokununca hemen kapanır.
 */
public class BootOverlay extends View {

    private static final String OK = "[  OK  ] ";
    private static final String[] LINES = {
            OK + "Reached target Local File Systems.",
            OK + "Started Udev Kernel Device Manager.",
            OK + "Mounted /home/jlr.",
            OK + "Started Notification Listener.",
            OK + "Started Media Session Bridge.",
            OK + "Reached target Graphical Interface.",
            OK + "Started arch-launcher.service.",
            "",
            "Arch Linux 6.14.0-arch1 (tty1)",
            "",
            "archphone login: jlr",
            "Password: ",
            "Last login: now on tty1",
    };

    public interface OnDone { void done(); }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint green = new Paint(Paint.ANTI_ALIAS_FLAG);
    private long start;
    private int shown = 0;
    private OnDone onDone;
    private final float lineH, pad;
    private float topInset = 0f;

    public void setTopInset(float px) { topInset = px; invalidate(); }

    private final Runnable step = new Runnable() {
        @Override public void run() {
            shown++;
            invalidate();
            if (shown < LINES.length) postDelayed(this, 55);
            else postDelayed(BootOverlay.this::finish, 300);
        }
    };

    public BootOverlay(Context c) { this(c, null); }
    public BootOverlay(Context c, AttributeSet a) {
        super(c, a);
        setBackgroundColor(0xFF04070C);
        float d = getResources().getDisplayMetrics().density;
        p.setTypeface(Fonts.regular(c));
        p.setColor(0xFFC9D4DF);
        p.setTextSize(11.5f * d);
        green.setTypeface(Fonts.bold(c));
        green.setColor(0xFF56D364);
        green.setTextSize(11.5f * d);
        lineH = 15.5f * d;
        pad = 14f * d;
        setClickable(true);
    }

    public void run(OnDone cb) {
        this.onDone = cb;
        start = SystemClock.uptimeMillis();
        shown = 0;
        setAlpha(1f);
        setVisibility(VISIBLE);
        postDelayed(step, 40);
    }

    private void finish() {
        removeCallbacks(step);
        animate().alpha(0f).setDuration(180).withEndAction(() -> {
            setVisibility(GONE);
            if (onDone != null) { onDone.done(); onDone = null; }
        }).start();
    }

    @Override public boolean performClick() { finish(); return super.performClick(); }

    @Override protected void onDraw(Canvas c) {
        float y = topInset + pad + lineH;
        int n = Math.min(shown, LINES.length);
        for (int i = 0; i < n; i++) {
            String s = LINES[i];
            if (s.startsWith(OK)) {
                c.drawText(OK, pad, y, green);
                c.drawText(s.substring(OK.length()), pad + green.measureText(OK), y, p);
            } else {
                c.drawText(s, pad, y, p);
            }
            y += lineH;
        }
        if (n >= LINES.length && ((SystemClock.uptimeMillis() - start) / 400) % 2 == 0) {
            c.drawRect(pad, y - lineH * 0.72f, pad + p.measureText("W"), y, p);
        }
    }
}
