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
    private MediaPlayer victory;
    private boolean effectsEnabled;
    private boolean musicActive;
    private boolean victoryPlaying;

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
        samples.put("lose", pool.load(app, R.raw.formigueiro_lose_soft, 1));
        music = MediaPlayer.create(app, R.raw.formigueiro_music_wood);
        if (music != null) {
            music.setLooping(true);
            music.setVolume(MUSIC_VOLUME, MUSIC_VOLUME);
        }
        victory = MediaPlayer.create(app, R.raw.formigueiro_win_party);
        if (victory != null) {
            victory.setVolume(VICTORY_VOLUME, VICTORY_VOLUME);
            victory.setOnCompletionListener(player -> {
                victoryPlaying = false;
                if (musicActive && isMusicEnabled() && music != null && !music.isPlaying()) music.start();
            });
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
        musicActive = true;
        if (music != null && !victoryPlaying && isMusicEnabled() && !music.isPlaying()) music.start();
    }

    void stopMusic() {
        musicActive = false;
        stopVictory();
        if (music != null && music.isPlaying()) music.pause();
    }

    void play(String name) {
        if ("win".equals(name)) {
            playVictory();
            return;
        }
        if (!effectsEnabled) return;
        Integer id = samples.get(name);
        if (id != null) pool.play(id, EFFECTS_VOLUME, EFFECTS_VOLUME, 1, 0, 1f);
    }

    private void playVictory() {
        if (!musicActive || !isMusicEnabled() || victory == null) return;
        if (victoryPlaying) stopVictory();
        if (music != null && music.isPlaying()) music.pause();
        victory.seekTo(0);
        victoryPlaying = true;
        victory.start();
    }

    private void stopVictory() {
        if (victory != null && victoryPlaying) {
            victory.pause();
            victory.seekTo(0);
        }
        victoryPlaying = false;
    }

    void release() {
        stopMusic();
        if (music != null) { music.release(); music = null; }
        if (victory != null) { victory.release(); victory = null; }
        pool.release();
    }
}
