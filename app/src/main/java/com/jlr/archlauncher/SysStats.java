package com.jlr.archlauncher;

import android.app.ActivityManager;
import android.content.Context;

import java.io.BufferedReader;
import java.io.FileReader;

/**
 * Üst paneldeki fastfetch satırının verisi.
 *
 * Android 16'da /proc/stat, /proc/loadavg ve /proc/uptime SELinux tarafından
 * untrusted_app'e kapatıldı; bu yüzden gerçek CPU kullanım yüzdesi alınamıyor.
 * Onun yerine okunabilir olan iki şeyi gösteriyoruz: anlık çekirdek frekansı ve
 * sıcaklık. RAM için ActivityManager kullanılıyor (izin istemiyor).
 */
final class SysStats {

    private SysStats() { }

    static final class Snapshot {
        long memUsedKb;
        long memTotalKb;
        int  cpuMhz;        // 0 => okunamadı
        int  tempC;         // Integer.MIN_VALUE => okunamadı
        int  cores;
    }

    static Snapshot read(Context ctx) {
        Snapshot s = new Snapshot();

        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        if (am != null) {
            am.getMemoryInfo(mi);
            s.memTotalKb = mi.totalMem / 1024;
            s.memUsedKb = (mi.totalMem - mi.availMem) / 1024;
        }

        s.cores = Runtime.getRuntime().availableProcessors();
        s.cpuMhz = peakCpuMhz(s.cores);
        s.tempC = cpuTempC();
        return s;
    }

    /** Çekirdekler arasındaki en yüksek anlık frekans — yük arttıkça yükselir. */
    private static int peakCpuMhz(int cores) {
        int best = 0;
        for (int i = 0; i < cores; i++) {
            long khz = readLong("/sys/devices/system/cpu/cpu" + i
                    + "/cpufreq/scaling_cur_freq");
            if (khz > 0) best = Math.max(best, (int) (khz / 1000));
        }
        return best;
    }

    private static int cpuTempC() {
        // Cihazlar termal bölgeleri farklı sıralıyor; ilk makul değeri al.
        for (int z = 0; z < 12; z++) {
            long raw = readLong("/sys/class/thermal/thermal_zone" + z + "/temp");
            if (raw <= 0) continue;
            int c = raw > 1000 ? (int) (raw / 1000) : (int) raw;
            if (c >= 10 && c <= 120) return c;
        }
        return Integer.MIN_VALUE;
    }

    private static long readLong(String path) {
        try (BufferedReader r = new BufferedReader(new FileReader(path), 64)) {
            String line = r.readLine();
            return line == null ? -1 : Long.parseLong(line.trim());
        } catch (Exception e) {
            return -1;
        }
    }

    /** Anlık boş RAM (kB) — [ram] tuşunda önce/sonra farkı için. */
    static long availKb(Context ctx) {
        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return 0L;
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return mi.availMem / 1024;
    }

    static String formatGb(long kb) {
        double gb = kb / 1024.0 / 1024.0;
        return String.format(java.util.Locale.US, "%.1fG", gb);
    }

    /** Küçük farklar için MB, büyükler için GB. */
    static String formatFreed(long kb) {
        if (kb < 1024L * 1024L) {
            return String.format(java.util.Locale.US, "%dM", Math.round(kb / 1024.0));
        }
        return formatGb(kb);
    }
}
