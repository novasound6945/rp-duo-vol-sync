package org.duo.volsync;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.quicksettings.TileService;

import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * Sync engine: copies the main media volume (STREAM_MUSIC) to the
 * secondary-screen volume key (Settings.System "secondary_screen_volume_level", 0..15).
 * One direction only (main -> secondary). Values set on the secondary side by hand
 * are left alone until the next real main volume change.
 */
final class VolSync {
    static final String KEY = "secondary_screen_volume_level";
    static final int SECONDARY_MAX = 15;
    static final String PREFS = "volsync";
    static final String PREF_ENABLED = "enabled";
    static final String VENDOR_SETTINGS_PKG = "com.rp.settings";
    static final long DEBOUNCE_MS = 120;

    static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** Called on the main thread when the enabled state changes. */
    static final CopyOnWriteArraySet<Runnable> LISTENERS = new CopyOnWriteArraySet<>();

    // Diagnostics (in-memory, reset when the process dies).
    static int lastMain = -1, lastWritten = -1, writes, skips, triggers;
    static String lastResult = "-", lastWhy = "-";
    static long lastTriggerAt, lastSyncAt;

    private VolSync() { }

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean isEnabled(Context c) {
        return prefs(c).getBoolean(PREF_ENABLED, false);
    }

    static void setEnabled(Context c, boolean on, String why) {
        Context app = c.getApplicationContext();
        prefs(app).edit().putBoolean(PREF_ENABLED, on).commit();
        lastWhy = (on ? "on" : "off") + " (" + why + ")";
        if (on) syncNow(app, "turned on (" + why + ")");
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                TileService.requestListeningState(app, new ComponentName(app, SyncTileService.class));
            } catch (RuntimeException ignored) { }
        }
        MAIN.post(() -> { for (Runnable r : LISTENERS) r.run(); });
    }

    /** Main volume as 0..max (0 when muted). */
    static int mainVolume(AudioManager am) {
        int v = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        if (isMuted(am)) v = minVolume(am);
        return v;
    }

    static int minVolume(AudioManager am) {
        if (Build.VERSION.SDK_INT >= 28) {
            try { return am.getStreamMinVolume(AudioManager.STREAM_MUSIC); } catch (RuntimeException ignored) { }
        }
        return 0;
    }

    static boolean isMuted(AudioManager am) {
        if (Build.VERSION.SDK_INT >= 23) {
            try { return am.isStreamMute(AudioManager.STREAM_MUSIC); } catch (RuntimeException ignored) { }
        }
        return false;
    }

    static int readSecondary(Context c) {
        try {
            return Settings.System.getInt(c.getContentResolver(), KEY, -1);
        } catch (RuntimeException e) {
            return -1;
        }
    }

    static boolean writeSecondary(Context c, int v) {
        v = Math.max(0, Math.min(SECONDARY_MAX, v));
        return Settings.System.putInt(c.getContentResolver(), KEY, v);
    }

    /** True when this looks like a device that has the secondary-screen volume key. */
    static boolean looksSupported(Context c) {
        if (readSecondary(c) >= 0) return true;
        try {
            c.getPackageManager().getPackageInfo(VENDOR_SETTINGS_PKG, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** Copy main -> secondary once. Does nothing when disabled. */
    static synchronized void syncNow(Context c, String why) {
        lastSyncAt = System.currentTimeMillis();
        if (!isEnabled(c)) { lastResult = "disabled (" + why + ")"; return; }
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) { lastResult = "no AudioManager"; return; }
        int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int min = minVolume(am);
        int main = mainVolume(am);
        lastMain = main;
        int target = max == SECONDARY_MAX ? main
                : Math.round((main - min) * (float) SECONDARY_MAX / Math.max(1, max - min));
        target = Math.max(0, Math.min(SECONDARY_MAX, target));
        int cur = readSecondary(c);
        if (cur == target) {
            skips++;
            lastResult = "skip, already " + cur + " (" + why + ")";
            return;
        }
        try {
            boolean ok = writeSecondary(c, target);
            if (ok) { writes++; lastWritten = target; }
            lastResult = (ok ? "ok " : "putInt false ") + cur + " -> " + target + " (" + why + ")";
        } catch (RuntimeException e) {
            lastResult = "failed " + e + " (" + why + ")";
        }
    }

    // ---- trigger path (broadcast -> debounce -> sync)

    private static Context pendingCtx;
    private static final java.util.ArrayList<android.content.BroadcastReceiver.PendingResult> HELD = new java.util.ArrayList<>();
    private static final Runnable SYNC_RUN = () -> {
        Context c = pendingCtx;
        try {
            if (c != null) syncNow(c, "volume changed");
        } finally {
            synchronized (HELD) {
                for (android.content.BroadcastReceiver.PendingResult r : HELD) {
                    try { r.finish(); } catch (RuntimeException ignored) { }
                }
                HELD.clear();
            }
        }
    };

    /**
     * Schedule one sync DEBOUNCE_MS from now (bursts collapse into one).
     * held: broadcast kept alive until the sync has run (may be null).
     */
    static void trigger(Context c, String what, android.content.BroadcastReceiver.PendingResult held) {
        triggers++;
        lastTriggerAt = System.currentTimeMillis();
        lastWhy = what;
        pendingCtx = c.getApplicationContext();
        if (held != null) synchronized (HELD) { HELD.add(held); }
        MAIN.removeCallbacks(SYNC_RUN);
        MAIN.postDelayed(SYNC_RUN, DEBOUNCE_MS);
    }

    static String fmt(long t) {
        return t == 0 ? "-" : new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(new Date(t));
    }

    static void dump(Context c, PrintWriter pw) {
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        String mainNow = am == null ? "?" : (am.getStreamVolume(AudioManager.STREAM_MUSIC) + "/"
                + am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) + (isMuted(am) ? " muted" : ""));
        pw.println("volsync enabled=" + isEnabled(c) + " mainNow=" + mainNow + " secondaryNow=" + readSecondary(c));
        pw.println("  lastMain=" + lastMain + " lastWritten=" + lastWritten + " writes=" + writes + " skips=" + skips
                + " triggers=" + triggers);
        pw.println("  lastResult=" + lastResult);
        pw.println("  lastTrigger=" + fmt(lastTriggerAt) + " (" + lastWhy + ") lastSync=" + fmt(lastSyncAt));
        pw.println("  pid=" + android.os.Process.myPid());
    }
}
