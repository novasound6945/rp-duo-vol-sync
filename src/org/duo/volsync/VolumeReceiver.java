package org.duo.volsync;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;

/**
 * Manifest receiver for volume broadcasts. Apps targeting API 25 or lower still
 * receive these implicit broadcasts while the process is not running.
 */
public class VolumeReceiver extends BroadcastReceiver {
    static final String VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION";
    static final String MUTE_CHANGED = "android.media.STREAM_MUTE_CHANGED_ACTION";
    static final String EXTRA_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE";
    static final String EXTRA_VALUE = "android.media.EXTRA_VOLUME_STREAM_VALUE";
    static final String EXTRA_PREV = "android.media.EXTRA_PREV_VOLUME_STREAM_VALUE";

    /** Only real main (music) volume changes count; same-value re-sets are ignored. */
    static String relevant(Intent i) {
        if (i == null) return null;
        String a = i.getAction();
        if (VOLUME_CHANGED.equals(a)) {
            if (i.getIntExtra(EXTRA_TYPE, -1) != AudioManager.STREAM_MUSIC) return null;
            int now = i.getIntExtra(EXTRA_VALUE, -1);
            int prev = i.getIntExtra(EXTRA_PREV, -2);
            return now == prev ? null : "volume " + prev + "->" + now;
        }
        if (MUTE_CHANGED.equals(a)) {
            if (i.getIntExtra(EXTRA_TYPE, -1) != AudioManager.STREAM_MUSIC) return null;
            return "mute changed";
        }
        return null;
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String what = relevant(i);
        if (what == null || !VolSync.isEnabled(c)) return;
        VolSync.trigger(c, what, goAsync());
    }
}
