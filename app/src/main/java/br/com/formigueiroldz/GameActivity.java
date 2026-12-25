package br.com.formigueiroldz;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.widget.Toast;

public final class GameActivity extends Activity {
    private GameEngine engine;
    private GameView gameView;
    private SoundManager soundManager;
    private UpdateManager updateManager;
    private AppUpdateManager appUpdates;
    private AlertDialog downloadDialog;
    private boolean resumed, waitingInstallPermission;
    private Runnable pendingUi;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(0);
        engine = new GameEngine(this);
        soundManager = new SoundManager(this);
        gameView = new GameView(this, engine, soundManager);
        setContentView(gameView);
        updateManager = new UpdateManager(this, new UpdateManager.Listener() {
            @Override public void updateFound(int version, String url, boolean wifi) {
                whenResumed(() -> {
                    String message = wifi
                        ? "Há figuras novas para baixar. Deseja atualizar agora?"
                        : "Há figuras novas. O Wi-Fi não está disponível. Deseja baixar pela conexão atual?";
                    new AlertDialog.Builder(GameActivity.this)
                        .setTitle("Novas figuras")
                        .setMessage(message)
                        .setNegativeButton("Agora não", null)
                        .setPositiveButton(wifi ? "Baixar" : "Baixar mesmo assim", (dialog, which) -> updateManager.download(version, url))
                        .show();
                });
            }

            @Override public void updateInstalled(int version) {
                engine.reloadDownloadedFigures();
                Toast.makeText(GameActivity.this, "Figuras novas disponíveis na próxima fase.", Toast.LENGTH_LONG).show();
            }

            @Override public void updateFailed() {
                Toast.makeText(GameActivity.this, "Não foi possível baixar as figuras. Você pode jogar offline.", Toast.LENGTH_LONG).show();
            }
        });
        appUpdates = new AppUpdateManager(this, new AppUpdateManager.Listener() {
            @Override public void appUpdateAvailable(AppUpdateManager.Release release) {
                whenResumed(() -> new AlertDialog.Builder(GameActivity.this)
                    .setTitle("Nova versão " + release.version)
                    .setMessage("Há uma atualização do Formigueiro LDZ. Deseja baixar e instalar?")
                    .setNegativeButton("Agora não", (dialog, which) -> updateManager.checkForUpdates())
                    .setOnCancelListener(dialog -> updateManager.checkForUpdates())
                    .setPositiveButton("Baixar", (dialog, which) -> {
                        downloadDialog = new AlertDialog.Builder(GameActivity.this)
                            .setTitle("Baixando atualização")
                            .setMessage("Aguarde a verificação do arquivo.")
                            .setCancelable(false).show();
                        appUpdates.download(release);
                    }).show());
            }
            @Override public void appCheckFinished() { updateManager.checkForUpdates(); }
            @Override public void appDownloadReady() {
                whenResumed(() -> {
                    dismissDownload();
                    if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                        new AlertDialog.Builder(GameActivity.this)
                            .setTitle("Permitir instalação")
                            .setMessage("O Android precisa permitir que o Formigueiro instale esta atualização.")
                            .setNegativeButton("Agora não", (dialog, which) -> updateManager.checkForUpdates())
                            .setOnCancelListener(dialog -> updateManager.checkForUpdates())
                            .setPositiveButton("Abrir configurações", (dialog, which) -> {
                                try {
                                    waitingInstallPermission = true;
                                    startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:" + getPackageName())));
                                } catch (Exception error) {
                                    waitingInstallPermission = false;
                                    showInstallError();
                                }
                            }).show();
                    } else launchInstaller();
                });
            }
            @Override public void appDownloadFailed() {
                whenResumed(() -> {
                    dismissDownload();
                    Toast.makeText(GameActivity.this, "Não foi possível baixar ou validar a atualização.", Toast.LENGTH_LONG).show();
                    updateManager.checkForUpdates();
                });
            }
        });
        waitingInstallPermission = state != null && state.getBoolean("waiting_install_permission");
        if (!waitingInstallPermission) appUpdates.checkOnLaunch();
    }

    private void whenResumed(Runnable action) {
        if (isFinishing() || isDestroyed()) return;
        if (resumed) action.run(); else pendingUi = action;
    }

    private void dismissDownload() {
        if (downloadDialog != null) { downloadDialog.dismiss(); downloadDialog = null; }
    }

    private void launchInstaller() {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(UpdateFileProvider.uri(this), "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (Exception error) { showInstallError(); }
    }

    private void showInstallError() {
        Toast.makeText(this, "Não foi possível iniciar a instalação.", Toast.LENGTH_LONG).show();
        updateManager.checkForUpdates();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("waiting_install_permission", waitingInstallPermission);
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (gameView != null) gameView.startLoop();
        if (soundManager != null) soundManager.startMusic();
        if (waitingInstallPermission) {
            waitingInstallPermission = false;
            if (Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls()) launchInstaller();
            else showInstallError();
        }
        if (pendingUi != null) {
            Runnable action = pendingUi;
            pendingUi = null;
            action.run();
        }
    }

    @Override protected void onPause() {
        resumed = false;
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
        if (appUpdates != null) appUpdates.close();
        dismissDownload();
        super.onDestroy();
    }
}
