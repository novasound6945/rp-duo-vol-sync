package org.duo.volsync;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.media.AudioManager;
import android.net.Uri;
import android.content.pm.PackageManager;
import android.os.Binder;
import android.os.Bundle;
import android.os.Process;

import java.io.FileDescriptor;
import java.io.PrintWriter;

/**
 * Remote-control entry point. Only this app and callers signed with the same key may call it;
 * checked at run time in call() (no shared signature permission, see AndroidManifest.xml).
 *   call("get")                                -> {value:int (-1 = missing)}
 *   call("set", {value:int})                   -> {ok:boolean, value:int}
 *   call("state")                              -> {enabled, main, mainMax, secondary}
 *   call("set_enabled", {enabled:boolean})     -> {enabled:boolean}
 * Diagnostics: adb shell dumpsys activity provider org.duo.volsync/.VolProvider [on|off|toggle|sync]
 */
public class VolProvider extends ContentProvider {

    @Override public boolean onCreate() { return true; }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        Context c = getContext();
        int caller = Binder.getCallingUid();
        if (caller != Process.myUid()
                && c.getPackageManager().checkSignatures(Process.myUid(), caller) != PackageManager.SIGNATURE_MATCH) {
            throw new SecurityException("caller is not signed with the same key");
        }
        Bundle out = new Bundle();
        try {
            if ("get".equals(method)) {
                out.putInt("value", VolSync.readSecondary(c));
            } else if ("set".equals(method) && extras != null && extras.containsKey("value")) {
                int v = Math.max(0, Math.min(VolSync.SECONDARY_MAX, extras.getInt("value")));
                out.putBoolean("ok", VolSync.writeSecondary(c, v));
                out.putInt("value", v);
            } else if ("state".equals(method)) {
                putState(c, out);
            } else if ("set_enabled".equals(method) && extras != null && extras.containsKey("enabled")) {
                VolSync.setEnabled(c, extras.getBoolean("enabled"), "provider");
                out.putBoolean("enabled", VolSync.isEnabled(c));
            } else {
                out.putString("error", "unknown method " + method);
            }
        } catch (RuntimeException e) {
            out.putBoolean("ok", false);
            out.putString("error", e.toString());
        }
        return out;
    }

    static void putState(Context c, Bundle out) {
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        out.putBoolean("enabled", VolSync.isEnabled(c));
        out.putInt("main", am == null ? -1 : VolSync.mainVolume(am));
        out.putInt("mainMax", am == null ? -1 : am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        out.putInt("secondary", VolSync.readSecondary(c));
    }

    @Override
    public void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        Context c = getContext();
        if (args != null && args.length > 0) {
            String a = args[0];
            switch (a) {
                case "on": VolSync.setEnabled(c, true, "dump"); break;
                case "off": VolSync.setEnabled(c, false, "dump"); break;
                case "toggle": VolSync.setEnabled(c, !VolSync.isEnabled(c), "dump"); break;
                case "sync": VolSync.syncNow(c, "dump"); break;
                default: pw.println("unknown arg " + a + " (on|off|toggle|sync)");
            }
            pw.println("did " + a);
        }
        VolSync.dump(c, pw);
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
