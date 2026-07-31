package com.jlr.archlauncher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.util.AttributeSet;
import android.view.View;

/**
 * Pil seviyesini pacman'in ilerleme çubuğu olarak gösterir.
 * Şarjdayken ILoveCandy modu: pacman ağzını açıp kapatarak pelletleri yer.
 */
public class PacmanBar extends View {

    private static final int CELLS = 20;
    private static final int YELLOW = 0xFFF5C242;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int level = 50;
    private boolean charging = false;
    private int chomp = 0;
    private float cellW, ascentOffset;

    private final Runnable chomper = new Runnable() {
        @Override public void run() {
            chomp = (chomp + 1) % 4;
            invalidate();
            if (charging) postDelayed(this, 220);
        }
    };

    private final BroadcastReceiver battery = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            int lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            if (lvl >= 0 && scale > 0) level = Math.round(lvl * 100f / scale);
            boolean wasCharging = charging;
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL;
            if (charging && !wasCharging) post(chomper);
            invalidate();
        }
    };

    public PacmanBar(Context c) { this(c, null); }
    public PacmanBar(Context c, AttributeSet a) {
        super(c, a);
        p.setTypeface(Fonts.bold(c));
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getContext().registerReceiver(battery, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(chomper);
        try { getContext().unregisterReceiver(battery); } catch (Exception ignored) { }
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        // Metin boyunu, CELLS+6 karakter tam sığacak şekilde seç.
        float size = h * 0.86f;
        p.setTextSize(size);
        while (p.measureText("W") * (CELLS + 7) > w && size > 4f) {
            size -= 0.5f;
            p.setTextSize(size);
        }
        cellW = p.measureText("W");
        Paint.FontMetrics fm = p.getFontMetrics();
        ascentOffset = h / 2f - (fm.ascent + fm.descent) / 2f;
    }

    @Override protected void onDraw(Canvas canvas) {
        if (cellW <= 0) return;
        int eaten = Math.round(level / 100f * CELLS);
        float x = 0;

        x = ch(canvas, "[", 0xFF4A5563, x);
        for (int i = 0; i < CELLS; i++) {
            if (i < eaten - 1) {
                x = ch(canvas, "-", charging ? 0x66F5C242 : 0xFF1793D1, x);
            } else if (i == eaten - 1) {
                x = ch(canvas, pacman(), YELLOW, x);
            } else {
                // yenmeyi bekleyen pelletler
                x = ch(canvas, (i % 2 == 0) ? "o" : " ", 0xFF5A6675, x);
            }
        }
        x = ch(canvas, "]", 0xFF4A5563, x);
        x += cellW * 0.4f;
        String pct = level + "%";
        for (int i = 0; i < pct.length(); i++) {
            x = ch(canvas, pct.substring(i, i + 1), charging ? YELLOW : 0xFFE6EDF3, x);
        }
    }

    /** Şarjdayken ağız açılıp kapanıyor. */
    private String pacman() {
        if (!charging) return "C";
        switch (chomp) {
            case 0: return "C";
            case 1: return "c";
            case 2: return "o";
            default: return "c";
        }
    }

    private float ch(Canvas c, String s, int color, float x) {
        p.setColor(color);
        c.drawText(s, x, ascentOffset, p);
        return x + cellW;
    }
}
