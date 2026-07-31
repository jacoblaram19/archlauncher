package com.jlr.archlauncher;

import android.graphics.drawable.GradientDrawable;

/** Distro / terminal temalarından türetilmiş gradyanlar. */
public final class Backgrounds {
    private Backgrounds() {}

    public static class Theme {
        public final String name;
        public final int[] colors;
        public final int accent;
        Theme(String name, int accent, int... colors) {
            this.name = name; this.accent = accent; this.colors = colors;
        }
    }

    public static final Theme[] THEMES = new Theme[] {
            new Theme("arch",        0xFF1793D1, 0xFF04080F, 0xFF0B2233, 0xFF12557A),
            new Theme("gruvbox",     0xFFD65D0E, 0xFF1D2021, 0xFF32302F, 0xFF7C3F1D),
            new Theme("nord",        0xFF88C0D0, 0xFF2E3440, 0xFF3B4252, 0xFF4C566A),
            new Theme("dracula",     0xFFBD93F9, 0xFF191A21, 0xFF282A36, 0xFF44475A),
            new Theme("tokyo-night", 0xFF7AA2F7, 0xFF16161E, 0xFF1A1B26, 0xFF2F3549),
            new Theme("catppuccin",  0xFFF5C2E7, 0xFF181825, 0xFF1E1E2E, 0xFF45395B),
            new Theme("solarized",   0xFF268BD2, 0xFF001B21, 0xFF002B36, 0xFF07404F),
            new Theme("matrix",      0xFF00FF41, 0xFF000000, 0xFF041007, 0xFF0B2E14),
            new Theme("ubuntu",      0xFFE95420, 0xFF1B0011, 0xFF2C001E, 0xFF5E1436),
            new Theme("manjaro",     0xFF35BF5C, 0xFF07120B, 0xFF0F2417, 0xFF1B4A2C),
    };

    public static Theme themeAt(int index) {
        if (index < 0 || index >= THEMES.length) return THEMES[0];
        return THEMES[index];
    }

    public static GradientDrawable drawableFor(int index) {
        Theme t = themeAt(index);
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, t.colors.clone());
        g.setGradientType(GradientDrawable.LINEAR_GRADIENT);
        return g;
    }
}
