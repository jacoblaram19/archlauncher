package com.jlr.archlauncher;

import android.content.ComponentName;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;

import java.util.List;

/** Aktif medya oturumunu takip eder. BadgeService izniyle çalışır. */
public class MediaManager {

    public interface Listener {
        void onMediaChanged(String title, String artist, boolean playing, boolean hasSession);
    }

    private final Context ctx;
    private final Listener listener;
    private MediaSessionManager msm;
    private MediaController current;

    private final MediaController.Callback ccb = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState state) { push(); }
        @Override public void onMetadataChanged(MediaMetadata metadata) { push(); }
        @Override public void onSessionDestroyed() { attach(null); }
    };

    private final MediaSessionManager.OnActiveSessionsChangedListener scb = this::pickSession;

    public MediaManager(Context c, Listener l) { this.ctx = c; this.listener = l; }

    public void start() {
        if (!BadgeService.isEnabled(ctx)) { listener.onMediaChanged(null, null, false, false); return; }
        try {
            msm = (MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            ComponentName cn = new ComponentName(ctx, BadgeService.class);
            msm.addOnActiveSessionsChangedListener(scb, cn);
            pickSession(msm.getActiveSessions(cn));
        } catch (Exception e) {
            listener.onMediaChanged(null, null, false, false);
        }
    }

    public void stop() {
        if (msm != null) {
            try { msm.removeOnActiveSessionsChangedListener(scb); } catch (Exception ignored) { }
        }
        attach(null);
    }

    public void refresh() {
        if (msm == null) { start(); return; }
        try {
            pickSession(msm.getActiveSessions(new ComponentName(ctx, BadgeService.class)));
        } catch (Exception ignored) { }
    }

    private void pickSession(List<MediaController> list) {
        if (list == null || list.isEmpty()) { attach(null); return; }
        MediaController best = null;
        for (MediaController mc : list) {
            PlaybackState ps = mc.getPlaybackState();
            if (ps != null && ps.getState() == PlaybackState.STATE_PLAYING) { best = mc; break; }
            if (best == null) best = mc;
        }
        attach(best);
    }

    private void attach(MediaController mc) {
        if (current != null) {
            try { current.unregisterCallback(ccb); } catch (Exception ignored) { }
        }
        current = mc;
        if (current != null) current.registerCallback(ccb);
        push();
    }

    private void push() {
        if (current == null) { listener.onMediaChanged(null, null, false, false); return; }
        MediaMetadata md = current.getMetadata();
        String title = null, artist = null;
        if (md != null) {
            title = md.getString(MediaMetadata.METADATA_KEY_TITLE);
            artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST);
            if (artist == null) artist = md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
        }
        PlaybackState ps = current.getPlaybackState();
        boolean playing = ps != null && ps.getState() == PlaybackState.STATE_PLAYING;
        if (title == null || title.trim().isEmpty()) title = "—";
        listener.onMediaChanged(title, artist, playing, true);
    }

    public void playPause() {
        if (current == null) return;
        PlaybackState ps = current.getPlaybackState();
        boolean playing = ps != null && ps.getState() == PlaybackState.STATE_PLAYING;
        if (playing) current.getTransportControls().pause();
        else current.getTransportControls().play();
    }

    public void next() { if (current != null) current.getTransportControls().skipToNext(); }
    public void prev() { if (current != null) current.getTransportControls().skipToPrevious(); }
}
