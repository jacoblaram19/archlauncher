package com.jlr.archlauncher;

import android.content.Context;
import android.graphics.Typeface;

/**
 * Gömülü JetBrains Mono. Cihazın kendi font overlay'i "monospace" ailesini ezebildiği için
 * (Infinix'te olduğu gibi) typeface'i doğrudan kaynaktan alıyoruz.
 */
public final class Fonts {
    private Fonts() {}

    private static Typeface regular, bold;

    public static Typeface regular(Context c) {
        if (regular == null) {
            try { regular = c.getResources().getFont(R.font.jbmono_regular); }
            catch (Exception e) { regular = Typeface.MONOSPACE; }
        }
        return regular;
    }

    public static Typeface bold(Context c) {
        if (bold == null) {
            try { bold = c.getResources().getFont(R.font.jbmono_bold); }
            catch (Exception e) { bold = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); }
        }
        return bold;
    }
}
