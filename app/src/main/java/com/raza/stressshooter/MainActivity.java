package com.raza.stressshooter;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;
import android.view.WindowManager;

public class MainActivity extends Activity {

    private static final String PREFS = "stress_shooter";
    private static final String KEY_SHOTS = "total_shots";
    private static final String KEY_SOUND = "sound_on";
    private static final String KEY_VIBRATE = "vibrate_on";

    private GunView gunView;
    private SoundManager soundManager;
    private Vibrator vibrator;
    private SharedPreferences prefs;
    private boolean vibrateOn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);

        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        soundManager = new SoundManager(this);
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);

        boolean soundOn = prefs.getBoolean(KEY_SOUND, true);
        vibrateOn = prefs.getBoolean(KEY_VIBRATE, true);
        soundManager.setEnabled(soundOn);

        gunView = new GunView(this);
        gunView.setShots(prefs.getInt(KEY_SHOTS, 0));
        gunView.setToggles(soundOn, vibrateOn);
        gunView.setListener(new GunView.Listener() {
            @Override
            public void onShot() {
                soundManager.playShot();
                vibrate();
            }

            @Override
            public void onSoundToggled(boolean on) {
                soundManager.setEnabled(on);
                prefs.edit().putBoolean(KEY_SOUND, on).apply();
            }

            @Override
            public void onVibrateToggled(boolean on) {
                vibrateOn = on;
                prefs.edit().putBoolean(KEY_VIBRATE, on).apply();
            }
        });
        setContentView(gunView);
    }

    private void vibrate() {
        if (!vibrateOn || vibrator == null || !vibrator.hasVibrator()) {
            return;
        }
        vibrator.vibrate(VibrationEffect.createOneShot(35, 200));
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemBars();
        }
    }

    @SuppressWarnings("deprecation")
    private void hideSystemBars() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN);
    }

    @Override
    protected void onPause() {
        super.onPause();
        gunView.stopAutoFire();
        prefs.edit().putInt(KEY_SHOTS, gunView.getShots()).apply();
    }

    @Override
    protected void onDestroy() {
        soundManager.release();
        super.onDestroy();
    }
}
