package com.jlr.archlauncher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Kurulu uygulamaları tutar, harf kovalarına ayırır ve simgeleri arka planda yükler. */
public class AppRepository {

    public interface Callback { void onAppsLoaded(); }

    private static AppRepository sInstance;

    private final Context ctx;
    private final ExecutorService io = Executors.newFixedThreadPool(3);
    private final Handler main = new Handler(Looper.getMainLooper());

    /** Alfabe şeridindeki sıra (★ hariç). */
    public static final String BUCKETS = "#ABCDEFGHIJKLMNOPQRSTUVWXYZ";

    private final List<AppEntry> all = new ArrayList<>();
    private final Map<Character, List<AppEntry>> buckets = new HashMap<>();
    /** Harf ayraçları + uygulamalar tek listede (Character | AppEntry). */
    private final List<Object> letterRows = new ArrayList<>();
    /** Her harfin ayracının {@link #letterRows} içindeki konumu. */
    private final Map<Character, Integer> rowStart = new HashMap<>();
    private final Map<String, AppEntry> byKey = new HashMap<>();
    private volatile boolean loaded = false;

    private AppRepository(Context c) { this.ctx = c.getApplicationContext(); }

    public static synchronized AppRepository get(Context c) {
        if (sInstance == null) sInstance = new AppRepository(c);
        return sInstance;
    }

    public boolean isLoaded() { return loaded; }
    public List<AppEntry> all() { return all; }
    public List<Object> letterRows() { return letterRows; }

    /** Harf ayracının konumu. Harf boşsa bir sonraki dolu harfin ayracına denk gelir. */
    public int rowStart(char c) {
        Integer i = rowStart.get(c);
        return i == null ? 0 : i;
    }

    public List<AppEntry> forLetter(char letter) {
        List<AppEntry> l = buckets.get(letter);
        return l == null ? Collections.emptyList() : l;
    }

    public boolean hasLetter(char letter) {
        List<AppEntry> l = buckets.get(letter);
        return l != null && !l.isEmpty();
    }

    public AppEntry byKey(String key) { return key == null ? null : byKey.get(key); }

    /** Paket adına göre ilk eşleşen uygulama — varsayılan favorileri kurarken kullanılıyor. */
    public AppEntry byPackage(String pkg) {
        for (AppEntry e : all) if (e.pkg.equals(pkg)) return e;
        return null;
    }

    public void load(final Callback cb) {
        io.execute(() -> {
            final List<AppEntry> list = queryApps();
            main.post(() -> {
                all.clear();
                all.addAll(list);
                byKey.clear();
                buckets.clear();
                for (AppEntry e : all) {
                    byKey.put(e.key(), e);
                    List<AppEntry> b = buckets.get(e.bucket);
                    if (b == null) { b = new ArrayList<>(); buckets.put(e.bucket, b); }
                    b.add(e);
                }
                letterRows.clear();
                rowStart.clear();
                for (int i = 0; i < BUCKETS.length(); i++) {
                    char c = BUCKETS.charAt(i);
                    List<AppEntry> b = buckets.get(c);
                    if (b == null || b.isEmpty()) continue;   // boş harfe ayraç koyma
                    rowStart.put(c, letterRows.size());
                    letterRows.add(c);
                    letterRows.addAll(b);
                }
                // Boş harfler bir sonraki dolu harfin ayracına düşsün.
                int next = letterRows.size();
                for (int i = BUCKETS.length() - 1; i >= 0; i--) {
                    char c = BUCKETS.charAt(i);
                    Integer at = rowStart.get(c);
                    if (at == null) rowStart.put(c, next); else next = at;
                }
                loaded = true;
                if (cb != null) cb.onAppsLoaded();
            });
        });
    }

    private List<AppEntry> queryApps() {
        PackageManager pm = ctx.getPackageManager();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> infos = pm.queryIntentActivities(i, 0);
        List<AppEntry> out = new ArrayList<>(infos.size());
        String self = ctx.getPackageName();
        for (ResolveInfo ri : infos) {
            if (ri.activityInfo == null) continue;
            if (self.equals(ri.activityInfo.packageName)) continue; // kendimizi listeleme
            CharSequence lbl = ri.loadLabel(pm);
            String label = lbl == null ? ri.activityInfo.packageName : lbl.toString().trim();
            out.add(new AppEntry(ri.activityInfo.packageName, ri.activityInfo.name, label));
        }
        Collections.sort(out, (a, b) -> {
            int c = a.searchKey.compareTo(b.searchKey);
            return c != 0 ? c : a.pkg.compareTo(b.pkg);
        });
        return out;
    }

    /** Simgeyi arka planda yükleyip ana thread'de teslim eder. */
    public void loadIcon(final AppEntry e, final IconSink sink) {
        if (e.icon != null) { sink.onIcon(e, e.icon); return; }
        io.execute(() -> {
            Drawable d;
            try {
                d = ctx.getPackageManager().getActivityIcon(e.component());
            } catch (Exception ex) {
                d = ctx.getPackageManager().getDefaultActivityIcon();
            }
            final Drawable fd = d;
            main.post(() -> { e.icon = fd; sink.onIcon(e, fd); });
        });
    }

    public interface IconSink { void onIcon(AppEntry e, Drawable d); }
}
