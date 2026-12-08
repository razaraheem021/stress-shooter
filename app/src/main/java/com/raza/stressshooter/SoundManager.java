package com.raza.stressshooter;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;

import java.util.Random;

/**
 * Low-latency playback of the shot and shell-casing sounds.
 * SoundPool keeps both clips decoded in memory so rapid taps never lag.
 */
public final class SoundManager {

    private static final int MAX_STREAMS = 10;

    private final SoundPool pool;
    private final int shotId;
    private final int casingId;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    private boolean enabled = true;

    public SoundManager(Context context) {
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        pool = new SoundPool.Builder()
                .setMaxStreams(MAX_STREAMS)
                .setAudioAttributes(attributes)
                .build();
        shotId = pool.load(context, R.raw.shot, 1);
        casingId = pool.load(context, R.raw.casing, 1);
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public void playShot() {
        if (!enabled) {
            return;
        }
        // Slight pitch variation so repeated shots don't sound robotic.
        float pitch = 0.94f + random.nextFloat() * 0.12f;
        pool.play(shotId, 1f, 1f, 1, 0, pitch);

        long casingDelay = 260 + random.nextInt(140);
        float casingPitch = 0.9f + random.nextFloat() * 0.2f;
        handler.postDelayed(() -> {
            if (enabled) {
                pool.play(casingId, 0.35f, 0.35f, 0, 0, casingPitch);
            }
        }, casingDelay);
    }

    public void release() {
        handler.removeCallbacksAndMessages(null);
        pool.release();
    }
}
