package com.jlr.archlauncher;

import android.accessibilityservice.AccessibilityService;
import android.content.ComponentName;
import android.content.Context;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.accessibility.AccessibilityEvent;

/**
 * Bildirim panelini açmak için. StatusBarManager.expandNotificationsPanel() Android 9'dan beri
 * gizli API listesinde, o yüzden güvenilir yol erişilebilirlik servisi.
 */
public class ShadeService extends AccessibilityService {

    private static ShadeService sInstance;

    @Override public void onServiceConnected() { sInstance = this; }
    @Override public void onDestroy() { if (sInstance == this) sInstance = null; super.onDestroy(); }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }

    public static boolean isRunning() { return sInstance != null; }

    /** Önce gizli API'yi dener (izin gerektirmez), olmazsa erişilebilirlik servisine düşer. */
    public static boolean openShade(Context ctx) {
        try {
            Object sb = ctx.getSystemService("statusbar");
            if (sb != null) {
                Class<?> c = Class.forName("android.app.StatusBarManager");
                c.getMethod("expandNotificationsPanel").invoke(sb);
                return true;
            }
        } catch (Throwable ignored) { }

        ShadeService s = sInstance;
        if (s != null) {
            return s.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);
        }
        return false;
    }

    public static boolean isEnabled(Context c) {
        String flat = Settings.Secure.getString(c.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (TextUtils.isEmpty(flat)) return false;
        ComponentName me = new ComponentName(c, ShadeService.class);
        for (String s : flat.split(":")) {
            ComponentName cn = ComponentName.unflattenFromString(s);
            if (cn != null && cn.equals(me)) return true;
        }
        return false;
    }
}
