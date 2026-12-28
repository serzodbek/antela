package uz.antela.app;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.os.PowerManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** Ovozli xabarni telefon quloqqa tutilganda quloq dinamigida eshittirish. Hammasi asosiy oqimda chaqiriladi. */
final class Ear implements SensorEventListener {
    interface Tell { void now(int state); }

    private final Context c;
    private final Tell tell;
    private final AudioManager am;
    private final SensorManager sm;
    private PowerManager.WakeLock dark;
    private MediaPlayer mp;
    private boolean on, near;

    Ear(Context c, Tell t) {
        this.c = c;
        tell = t;
        am = c.getSystemService(AudioManager.class);
        sm = c.getSystemService(SensorManager.class);
        PowerManager pm = c.getSystemService(PowerManager.class);
        if (pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) dark = pm.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "antela:quloq");
    }

    /** Quloqchin ulangan bo‘lsa, ovoz o‘sha yerda qoladi. */
    private boolean headset() {
        for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            int t = d.getType();
            if (t == AudioDeviceInfo.TYPE_WIRED_HEADSET || t == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                    || t == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || t == AudioDeviceInfo.TYPE_USB_HEADSET || t == 26) return true;
        }
        return false;
    }

    void watch(boolean w) {
        if (w == on) return;
        Sensor s = sm.getDefaultSensor(Sensor.TYPE_PROXIMITY);
        if (w && (s == null || headset())) return;
        on = w;
        if (w) sm.registerListener(this, s, SensorManager.SENSOR_DELAY_NORMAL);
        else { sm.unregisterListener(this); near = false; stop(); }
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        boolean n = e.values[0] < Math.min(5f, e.sensor.getMaximumRange());
        if (n == near || !on) return;
        near = n;
        tell.now(n ? 1 : 0);
    }

    @Override
    public void onAccuracyChanged(Sensor s, int a) { }

    void play(byte[] d, int ms, float rate) {
        stop();
        try {
            File f = new File(c.getCacheDir(), "quloq.bin");
            try (FileOutputStream o = new FileOutputStream(f)) { o.write(d); }
            am.setMode(AudioManager.MODE_IN_COMMUNICATION);
            am.setSpeakerphoneOn(false);
            final MediaPlayer m = new MediaPlayer();
            mp = m;
            m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            m.setDataSource(f.getPath());
            m.setOnCompletionListener(x -> { stop(); tell.now(2); });
            m.setOnErrorListener((x, a, b) -> { stop(); tell.now(0); return true; });
            m.prepare();
            m.seekTo(Math.max(0, ms - 700));
            if (rate != 1f) m.setPlaybackParams(new PlaybackParams().setSpeed(rate));
            m.start();
            if (dark != null && !dark.isHeld()) dark.acquire(600000);
        } catch (IOException | RuntimeException e) { stop(); tell.now(0); }
    }

    int at() {
        try { return mp == null ? -1 : mp.getCurrentPosition(); } catch (RuntimeException e) { return -1; }
    }

    int stop() {
        int t = at();
        if (mp != null) { try { mp.release(); } catch (RuntimeException e) { /* allaqachon yopilgan */ } mp = null; am.setMode(AudioManager.MODE_NORMAL); }
        if (dark != null && dark.isHeld()) dark.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY);
        return t;
    }
}
