package org.telegram.messenger.yumigram.update;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.widget.ProgressBar;

import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.util.YumiLocale;

import java.io.InputStream;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

/** Foreground-only user-selected patch import. Never installs without the Android installer. */
public final class YumiPatchImportActivity extends Activity {
    public static final String MIME = "application/vnd.yumigram.patch";
    private static final int PICK = 7601;
    private static final AtomicBoolean WORKING = new AtomicBoolean();
    private final AtomicBoolean cancelled = new AtomicBoolean();
    private final CancellationSignal signal = new CancellationSignal();
    private volatile InputStream activeStream;
    private volatile Thread importWorker;
    private AlertDialog dialog;
    private YumiPatchImporter.Ready ready;
    private boolean handedOff;

    public static void openPicker(Activity activity) {
        if (activity != null && !activity.isFinishing()) {
            activity.startActivity(new Intent(activity, YumiPatchImportActivity.class));
        }
    }

    private String text(int id) {
        String value = YumiLocale.getString(id);
        return value == null || value.isEmpty() ? getString(id) : value;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        // Never restart an import automatically after Android destroys/recreates this UI.
        if (state != null) { finish(); return; }
        Intent incoming = getIntent();
        if (incoming != null && Intent.ACTION_VIEW.equals(incoming.getAction())) {
            showConfirmation(incoming.getData());
        } else {
            Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            picker.setType("*/*");
            picker.addCategory(Intent.CATEGORY_OPENABLE);
            try { startActivityForResult(picker, PICK); }
            catch (Exception e) { failure(); }
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK) return;
        if (result != RESULT_OK || data == null) { finish(); return; }
        showConfirmation(data.getData());
    }

    private void showConfirmation(Uri source) {
        if (source == null || !"content".equals(source.getScheme())) { failure(); return; }
        show(new AlertDialog.Builder(this).setTitle(text(R.string.YumiPatchTitle))
                .setMessage(text(R.string.YumiPatchConfirm))
                .setPositiveButton(text(R.string.YumiPatchVerify), (d, w) -> importPatch(source))
                .setNegativeButton(android.R.string.cancel, (d, w) -> finish())
                .setOnCancelListener(d -> finish()));
    }

    private void importPatch(Uri source) {
        if (isFinishing() || isDestroyed()) return;
        if (!WORKING.compareAndSet(false, true)) { failure(); return; }
        ProgressBar progress = new ProgressBar(this);
        progress.setIndeterminate(true);
        show(new AlertDialog.Builder(this).setTitle(text(R.string.YumiPatchTitle))
                .setMessage(text(R.string.YumiPatchProcessing)).setView(progress)
                .setNegativeButton(android.R.string.cancel, (d, w) -> finish())
                .setOnCancelListener(d -> finish()));
        Context app = getApplicationContext();
        Thread worker = new Thread(() -> {
            YumiPatchImporter.Ready result = null;
            try (AssetFileDescriptor descriptor = app.getContentResolver().openAssetFileDescriptor(source, "r", signal)) {
                if (descriptor == null) throw new IOException("Missing patch");
                try (InputStream input = descriptor.createInputStream()) {
                    activeStream = input;
                    if (cancelled.get()) throw new IOException("Cancelled");
                    result = YumiPatchImporter.prepare(app, input, cancelled::get);
                } finally {
                    activeStream = null;
                }
            } catch (Exception ignored) {
                // Never expose provider-controlled names, URIs, or error text.
                if (result != null) result.apk.delete();
                result = null;
            } finally {
                importWorker = null;
                WORKING.set(false);
            }
            YumiPatchImporter.Ready completed = result;
            runOnUiThread(() -> {
                if (cancelled.get() || isFinishing() || isDestroyed()) {
                    if (completed != null) completed.apk.delete();
                    return;
                }
                if (completed == null) { failure(); return; }
                ready = completed;
                showReady(false);
            });
        }, "YumiPatchImport");
        importWorker = worker;
        worker.start();
    }

    private void showReady(boolean permission) {
        show(new AlertDialog.Builder(this).setTitle(text(R.string.YumiPatchReady))
                .setMessage(text(permission ? R.string.YumiPatchPermission : R.string.YumiPatchReadyInfo))
                .setPositiveButton(text(R.string.YumiUpdateInstallNow), (d, w) -> install())
                .setNegativeButton(android.R.string.cancel, (d, w) -> finish())
                .setOnCancelListener(d -> finish()));
    }

    private void install() {
        if (ready == null || cancelled.get() || isFinishing() || isDestroyed()) return;
        YumiPatchImporter.Ready candidate = ready;
        ProgressBar progress = new ProgressBar(this);
        progress.setIndeterminate(true);
        show(new AlertDialog.Builder(this).setTitle(text(R.string.YumiPatchTitle))
                .setMessage(text(R.string.YumiUpdateVerify)).setView(progress)
                .setNegativeButton(android.R.string.cancel, (d, w) -> finish())
                .setOnCancelListener(d -> finish()));
        // Digest validation may read a large APK. Keep it off the UI thread, and
        // never hand off a changed candidate or a destroyed/cancelled Activity.
        new Thread(() -> {
            boolean verified;
            try {
                verified = !cancelled.get() && candidate.stillCurrent(getApplicationContext())
                        && YumiUpdateApkChecks.matchesSha256(candidate.apk, candidate.targetSize, candidate.targetSha256);
            } catch (Exception e) { verified = false; }
            boolean result = verified;
            runOnUiThread(() -> {
                if (cancelled.get() || isFinishing() || isDestroyed() || ready != candidate) return;
                if (!result) { failure(); return; }
                handoff(candidate);
            });
        }, "YumiPatchVerify").start();
    }

    private void handoff(YumiPatchImporter.Ready candidate) {
        if (ready != candidate || cancelled.get() || isFinishing() || isDestroyed()) return;
        YumiUpdateManager.InstallResult result = YumiUpdateManager.installVerifiedLocalPatch(this, candidate,
                () -> !cancelled.get() && !isFinishing() && !isDestroyed());
        if (result == YumiUpdateManager.InstallResult.INSTALLER_OPENED) {
            // Keep the immutable cache output available for the system installer.
            handedOff = true;
            finish();
        } else if (result == YumiUpdateManager.InstallResult.PERMISSION_SETTINGS_OPENED) {
            // Never automatically retry or claim installation; user taps Install after returning.
            showReady(true);
        } else {
            failure();
        }
    }

    private void failure() {
        if (isFinishing() || isDestroyed()) return;
        show(new AlertDialog.Builder(this).setTitle(text(R.string.YumiPatchTitle))
                .setMessage(text(R.string.YumiPatchFailed))
                .setPositiveButton(android.R.string.ok, (d, w) -> finish())
                .setOnCancelListener(d -> finish()));
    }

    private void show(AlertDialog.Builder builder) {
        if (dialog != null) dialog.dismiss();
        dialog = builder.create();
        dialog.show();
    }

    @Override protected void onDestroy() {
        cancelled.set(true);
        // CancellationSignal can call a remote provider; never block the UI while releasing it.
        Thread worker = importWorker;
        if (worker != null) {
            worker.interrupt();
            new Thread(signal::cancel, "YumiPatchCancel").start();
            // A provider may block a read even after cancellation. Close an
            // acquired stream independently; neither operation blocks the UI.
            InputStream stream = activeStream;
            if (stream != null) new Thread(() -> {
                try { stream.close(); } catch (IOException ignored) {}
            }, "YumiPatchClose").start();
        }
        if (dialog != null) { dialog.dismiss(); dialog = null; }
        if (!handedOff && ready != null) ready.apk.delete();
        ready = null;
        super.onDestroy();
    }
}
