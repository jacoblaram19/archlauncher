package com.jlr.archlauncher;

import android.content.ComponentName;
import android.content.Context;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.HashMap;
import java.util.Map;

/**
 * Paket başına aktif bildirim sayısını tutar. Aynı izin (BIND_NOTIFICATION_LISTENER_SERVICE)
 * MediaSessionManager.getActiveSessions için de gerekli, o yüzden tek servis iki işi görüyor.
 */
public class BadgeService extends NotificationListenerService {

    public interface Listener { void onBadgesChanged(); }

    private static final Map<String, Integer> COUNTS = new HashMap<>();
    private static Listener sListener;
    private static boolean sConnected = false;

    public static void setListener(Listener l) { sListener = l; }
    public static boolean isConnected() { return sConnected; }

    public static int countFor(String pkg) {
        Integer v = COUNTS.get(pkg);
        return v == null ? 0 : v;
    }

    public static boolean isEnabled(Context c) {
        String flat = Settings.Secure.getString(c.getContentResolver(),
                "enabled_notification_listeners");
        if (flat == null) return false;
        ComponentName me = new ComponentName(c, BadgeService.class);
        for (String s : flat.split(":")) {
            ComponentName cn = ComponentName.unflattenFromString(s);
            if (cn != null && cn.equals(me)) return true;
        }
        return false;
    }

    @Override public void onListenerConnected() {
        sConnected = true;
        rebuild();
    }

    @Override public void onListenerDisconnected() {
        sConnected = false;
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn) { rebuild(); }
    @Override public void onNotificationRemoved(StatusBarNotification sbn) { rebuild(); }

    private void rebuild() {
        StatusBarNotification[] active;
        try {
            active = getActiveNotifications();
        } catch (Exception e) {
            return;
        }
        Map<String, Integer> fresh = new HashMap<>();
        if (active != null) {
            for (StatusBarNotification sbn : active) {
                if (sbn == null || sbn.getNotification() == null) continue;
                // Kalıcı/grup-özet bildirimleri sayma; rozet şişiyor.
                if (!sbn.isClearable()) continue;
                if ((sbn.getNotification().flags
                        & android.app.Notification.FLAG_GROUP_SUMMARY) != 0) continue;
                String p = sbn.getPackageName();
                fresh.put(p, (fresh.containsKey(p) ? fresh.get(p) : 0) + 1);
            }
        }
        synchronized (COUNTS) {
            COUNTS.clear();
            COUNTS.putAll(fresh);
        }
        final Listener l = sListener;
        if (l != null) l.onBadgesChanged();
    }
}
