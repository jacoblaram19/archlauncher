package com.jlr.archlauncher;

import android.content.ComponentName;
import android.graphics.drawable.Drawable;

/** Başlatılabilir tek bir uygulama. */
public class AppEntry {
    public final String pkg;
    public final String activity;
    public final String label;
    /** Alfabe çubuğunda hangi kovaya düştüğü: A-Z ya da '#'. */
    public final char bucket;
    /** Aramada kullanılan, aksanları sadeleştirilmiş küçük harfli ad. */
    public final String searchKey;

    public Drawable icon;

    public AppEntry(String pkg, String activity, String label) {
        this.pkg = pkg;
        this.activity = activity;
        this.label = label;
        this.searchKey = Text.foldToAscii(label).toLowerCase(java.util.Locale.ROOT);
        this.bucket = searchKey.isEmpty() ? '#' : bucketOf(searchKey.charAt(0));
    }

    private static char bucketOf(char c) {
        char up = Character.toUpperCase(c);
        return (up >= 'A' && up <= 'Z') ? up : '#';
    }

    public String key() {
        return pkg + "/" + activity;
    }

    public ComponentName component() {
        return new ComponentName(pkg, activity);
    }
}
