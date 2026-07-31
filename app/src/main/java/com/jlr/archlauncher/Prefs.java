package com.jlr.archlauncher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Tüm ayarlar ve favori/dock yerleşimi. */
public class Prefs {

    public static final int FAV_SLOTS = 12;   // 4 satır x 3 sütun
    public static final int DOCK_SLOTS = 4;

    private static final String FILE = "arch_launcher";
    private static final String K_FAV = "fav";
    private static final String K_DOCK = "dock";
    private static final String K_BG = "bg_index";          // -1 => özel resim
    private static final String K_IMG = "bg_image_uri";
    private static final String K_BLUR = "bg_blur";         // 0..50
    private static final String K_DIM = "bg_dim";           // 0..100
    private static final String K_LABELS = "show_labels";
    private static final String K_HAPTIC = "haptics";
    private static final String K_SECONDS = "seconds";
    private static final String K_BOOTED = "boot_shown";
    private static final String K_SEEDED = "seeded";

    private final SharedPreferences sp;

    public Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    // ---- favoriler / dock -------------------------------------------------

    private List<String> readSlots(String key, int count) {
        String raw = sp.getString(key, "");
        List<String> out = new ArrayList<>(count);
        if (!raw.isEmpty()) out.addAll(Arrays.asList(raw.split("\\|", -1)));
        while (out.size() < count) out.add("");
        while (out.size() > count) out.remove(out.size() - 1);
        return out;
    }

    private void writeSlots(String key, List<String> slots) {
        sp.edit().putString(key, String.join("|", slots)).apply();
    }

    public List<String> favorites() { return readSlots(K_FAV, FAV_SLOTS); }
    public void setFavorites(List<String> s) { writeSlots(K_FAV, s); }

    public List<String> dock() { return readSlots(K_DOCK, DOCK_SLOTS); }
    public void setDock(List<String> s) { writeSlots(K_DOCK, s); }

    /** Boş bir favori slotuna yerleştirir; yer yoksa false döner. */
    public boolean addFavorite(String key) {
        List<String> f = favorites();
        if (f.contains(key)) return true;
        for (int i = 0; i < f.size(); i++) {
            if (f.get(i).isEmpty()) { f.set(i, key); setFavorites(f); return true; }
        }
        return false;
    }

    public void removeFavorite(String key) {
        List<String> f = favorites();
        for (int i = 0; i < f.size(); i++) if (key.equals(f.get(i))) f.set(i, "");
        setFavorites(f);
    }

    public boolean isSeeded() { return sp.getBoolean(K_SEEDED, false); }
    public void markSeeded() { sp.edit().putBoolean(K_SEEDED, true).apply(); }

    // ---- arka plan --------------------------------------------------------

    public int bgIndex() { return sp.getInt(K_BG, 0); }
    public void setBgIndex(int i) { sp.edit().putInt(K_BG, i).apply(); }

    public String bgImageUri() { return sp.getString(K_IMG, null); }
    public void setBgImageUri(String uri) { sp.edit().putString(K_IMG, uri).apply(); }

    public int blur() { return sp.getInt(K_BLUR, 28); }
    public void setBlur(int v) { sp.edit().putInt(K_BLUR, v).apply(); }

    public int dim() { return sp.getInt(K_DIM, 45); }
    public void setDim(int v) { sp.edit().putInt(K_DIM, v).apply(); }

    // ---- görünüm ----------------------------------------------------------

    public boolean showLabels() { return sp.getBoolean(K_LABELS, true); }
    public void setShowLabels(boolean b) { sp.edit().putBoolean(K_LABELS, b).apply(); }

    public boolean haptics() { return sp.getBoolean(K_HAPTIC, true); }
    public void setHaptics(boolean b) { sp.edit().putBoolean(K_HAPTIC, b).apply(); }

    public boolean seconds() { return sp.getBoolean(K_SECONDS, true); }
    public void setSeconds(boolean b) { sp.edit().putBoolean(K_SECONDS, b).apply(); }

    /**
     * Boot log'u cihaz açılışı başına bir kez gösterir. bootMillis ölçümü birkaç saniye
     * oynayabildiği için tolerans bırakıyoruz.
     */
    public boolean bootShownFor(long bootMillis) {
        long prev = sp.getLong(K_BOOTED, Long.MIN_VALUE);
        return Math.abs(prev - bootMillis) < 60_000L;
    }
    public void markBootShown(long bootMillis) { sp.edit().putLong(K_BOOTED, bootMillis).apply(); }
}
