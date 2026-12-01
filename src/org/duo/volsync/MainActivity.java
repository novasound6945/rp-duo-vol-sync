package org.duo.volsync;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.media.AudioManager;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** Settings screen: one switch and live status. */
public class MainActivity extends Activity {
    Switch sw;
    TextView mainLine, secLine, warn;
    AudioManager am;
    boolean updating;

    final BroadcastReceiver volRcv = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { refreshStatus(); }
    };
    final ContentObserver secObs = new ContentObserver(VolSync.MAIN) {
        @Override public void onChange(boolean self) { refreshStatus(); }
    };
    final Runnable stateListener = this::refreshSwitch;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        am = (AudioManager) getSystemService(AUDIO_SERVICE);
        int pad = dp(20);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(pad, pad, pad, pad);

        TextView desc = new TextView(this);
        desc.setText(R.string.description);
        desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        desc.setLineSpacing(0, 1.15f);
        col.addView(desc, wrap());

        sw = new Switch(this);
        sw.setText(R.string.switch_label);
        sw.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        sw.setMinHeight(dp(64));
        sw.setGravity(Gravity.CENTER_VERTICAL);
        sw.setOnCheckedChangeListener((CompoundButton v, boolean on) -> {
            if (updating) return;
            VolSync.setEnabled(this, on, "screen");
        });
        LinearLayout.LayoutParams swlp = wrap();
        swlp.topMargin = dp(16);
        col.addView(sw, swlp);

        mainLine = status();
        secLine = status();
        LinearLayout.LayoutParams slp = wrap();
        slp.topMargin = dp(16);
        col.addView(mainLine, slp);
        col.addView(secLine, wrap());

        warn = new TextView(this);
        warn.setText(R.string.unsupported);
        warn.setTextColor(0xFFFFB74D);
        warn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        LinearLayout.LayoutParams wlp = wrap();
        wlp.topMargin = dp(16);
        col.addView(warn, wlp);

        ScrollView sv = new ScrollView(this);
        sv.addView(col);
        setContentView(sv);
    }

    @Override
    protected void onStart() {
        super.onStart();
        IntentFilter f = new IntentFilter(VolumeReceiver.VOLUME_CHANGED);
        f.addAction(VolumeReceiver.MUTE_CHANGED);
        registerReceiver(volRcv, f);
        getContentResolver().registerContentObserver(Settings.System.getUriFor(VolSync.KEY), false, secObs);
        VolSync.LISTENERS.add(stateListener);
        warn.setVisibility(VolSync.looksSupported(this) ? android.view.View.GONE : android.view.View.VISIBLE);
        refreshSwitch();
        refreshStatus();
    }

    @Override
    protected void onStop() {
        VolSync.LISTENERS.remove(stateListener);
        try { unregisterReceiver(volRcv); } catch (RuntimeException ignored) { }
        getContentResolver().unregisterContentObserver(secObs);
        super.onStop();
    }

    void refreshSwitch() {
        updating = true;
        sw.setChecked(VolSync.isEnabled(this));
        updating = false;
    }

    void refreshStatus() {
        int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int main = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        String m = getString(R.string.main_volume, main, max);
        if (VolSync.isMuted(am)) m += " " + getString(R.string.muted);
        mainLine.setText(m);
        int sec = VolSync.readSecondary(this);
        secLine.setText(getString(R.string.secondary_volume, sec < 0 ? "-" : String.valueOf(sec), VolSync.SECONDARY_MAX));
    }

    TextView status() {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        return t;
    }

    LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
