package br.com.formigueiroldz;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.KeyEvent;
import android.widget.Toast;

public final class GameActivity extends Activity {
    private GameEngine engine;
    private GameView gameView;
    private SoundManager soundManager;
    private UpdateManager updateManager;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(0);
        engine = new GameEngine(this);
        soundManager = new SoundManager(this);
        gameView = new GameView(this, engine, soundManager);
        setContentView(gameView);
        updateManager = new UpdateManager(this, new UpdateManager.Listener() {
            @Override public void updateFound(int version, String url, boolean wifi) {
                String message = wifi
                    ? "Há figuras novas para baixar. Deseja atualizar agora?"
                    : "Há figuras novas. O Wi-Fi não está disponível. Deseja baixar pela conexão atual?";
                new AlertDialog.Builder(GameActivity.this)
                    .setTitle("Novas figuras")
                    .setMessage(message)
                    .setNegativeButton("Agora não", null)
                    .setPositiveButton(wifi ? "Baixar" : "Baixar mesmo assim", (dialog, which) -> updateManager.download(version, url))
                    .show();
            }

            @Override public void updateInstalled(int version) {
                engine.reloadDownloadedFigures();
                Toast.makeText(GameActivity.this, "Figuras novas disponíveis na próxima fase.", Toast.LENGTH_LONG).show();
            }

            @Override public void updateFailed() {
                Toast.makeText(GameActivity.this, "Não foi possível baixar as figuras. Você pode jogar offline.", Toast.LENGTH_LONG).show();
            }
        });
        updateManager.checkForUpdates();
    }

    @Override protected void onResume() {
        super.onResume();
        if (gameView != null) gameView.startLoop();
        if (soundManager != null) soundManager.startMusic();
    }

    @Override protected void onPause() {
        if (gameView != null) gameView.stopLoop();
        if (soundManager != null) soundManager.stopMusic();
        if (engine != null) engine.saveCurrentRun();
        super.onPause();
    }

    @Override public void onBackPressed() {
        if (gameView != null && gameView.handleBack()) return;
        super.onBackPressed();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && gameView != null && gameView.handleKey(event.getKeyCode())) return true;
        return super.dispatchKeyEvent(event);
    }

    @Override protected void onDestroy() {
        if (soundManager != null) soundManager.release();
        if (updateManager != null) updateManager.close();
        super.onDestroy();
    }
}
