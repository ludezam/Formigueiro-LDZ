package br.com.formigueiroldz;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.SoundPool;
import java.util.HashMap;
import java.util.Map;

final class SoundManager {
    private static final float MUSIC_VOLUME = .50f;
    private static final float VICTORY_VOLUME = .62f;
    private static final float EFFECTS_VOLUME = .62f;
    private final SharedPreferences prefs;
    private final SoundPool pool;
    private final Map<String, Integer> samples = new HashMap<>();
    private MediaPlayer music;
    private boolean effectsEnabled;

    SoundManager(Context context) {
        Context app = context.getApplicationContext();
        prefs = app.getSharedPreferences("formigueiro_audio", Context.MODE_PRIVATE);
        effectsEnabled = prefs.getBoolean("effects", true);
        AudioAttributes attrs = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build();
        pool = new SoundPool.Builder().setAudioAttributes(attrs).setMaxStreams(6).build();
        samples.put("step", pool.load(app, R.raw.formigueiro_ant_steps, 1));
        samples.put("block", pool.load(app, R.raw.formigueiro_block_pick, 1));
        samples.put("group", pool.load(app, R.raw.formigueiro_group_done, 1));
        samples.put("win", pool.load(app, R.raw.formigueiro_win_party, 1));
        samples.put("lose", pool.load(app, R.raw.formigueiro_lose_soft, 1));
        music = MediaPlayer.create(app, R.raw.formigueiro_music_wood);
        if (music != null) {
            music.setLooping(true);
            music.setVolume(MUSIC_VOLUME, MUSIC_VOLUME);
        }
    }

    boolean isMusicEnabled() { return prefs.getBoolean("music", true); }
    boolean isEffectsEnabled() { return effectsEnabled; }

    void toggleMusic() {
        boolean enabled = !isMusicEnabled();
        prefs.edit().putBoolean("music", enabled).apply();
        if (enabled) startMusic(); else stopMusic();
    }

    void toggleEffects() {
        effectsEnabled = !effectsEnabled;
        prefs.edit().putBoolean("effects", effectsEnabled).apply();
    }

    void startMusic() {
        if (music != null && isMusicEnabled() && !music.isPlaying()) music.start();
    }

    void stopMusic() {
        if (music != null && music.isPlaying()) music.pause();
    }

    void play(String name) {
        if (!effectsEnabled) return;
        Integer id = samples.get(name);
        float volume = "win".equals(name) ? VICTORY_VOLUME : EFFECTS_VOLUME;
        if (id != null) pool.play(id, volume, volume, 1, 0, 1f);
    }

    void release() {
        stopMusic();
        if (music != null) { music.release(); music = null; }
        pool.release();
    }
}
