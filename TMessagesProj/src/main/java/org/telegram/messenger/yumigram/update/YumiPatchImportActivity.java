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
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.util.YumiLocale;

import java.io.File;
import java.io.InputStream;
import java.util.Locale;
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
    private boolean awaitingPicker;
    private static final String PICK_PENDING = "yumi.patch.pick_pending";

    public static void openPicker(Activity activity) {
        if (activity != null && !activity.isFinishing()) {
            activity.startActivity(new Intent(activity, YumiPatchImportActivity.class));
        }
    }

    /** A normal downloaded Telegram document can enter the same verified importer
     * directly. No MIME guessed by Android and no file sent outside this app. */
    public static boolean openDownloadedPatch(Activity activity, File file, String name) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()
                || file == null || !file.isFile() || name == null
                || !name.toLowerCase(Locale.ROOT).endsWith(".yumpatch")) return false;
        try {
            Uri source = FileProvider.getUriForFile(activity, activity.getPackageName() + ".provider", file);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setClass(activity, YumiPatchImportActivity.class);
            intent.setDataAndType(source, MIME);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(intent);
        } catch (RuntimeException ignored) {
            Toast.makeText(activity, R.string.YumiPatchCannotOpen, Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    private String text(int id) {
        String value = YumiLocale.getString(id);
        return value == null || value.isEmpty() ? getString(id) : value;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        // Android may reclaim the process while DocumentsUI is open.
        // Restore only the outstanding user picker, never a started import.
        if (state != null) {
            awaitingPicker = state.getBoolean(PICK_PENDING, false);
            if (!awaitingPicker) finish();
            return;
        }
        Intent incoming = getIntent();
        if (incoming != null && Intent.ACTION_VIEW.equals(incoming.getAction())) {
            showConfirmation(incoming.getData());
        } else if (incoming != null && Intent.ACTION_SEND.equals(incoming.getAction())) {
            Uri source = null;
            try {
                Object stream = incoming.getParcelableExtra(Intent.EXTRA_STREAM);
                if (stream instanceof Uri) source = (Uri) stream;
                if (source == null && incoming.getClipData() != null && incoming.getClipData().getItemCount() == 1)
                    source = incoming.getClipData().getItemAt(0).getUri();
            } catch (RuntimeException ignored) {}
            showConfirmation(source);
        } else {
            launchPicker();
        }
    }

    private void launchPicker() {
        awaitingPicker = true;
        try {
            startActivityForResult(pickerIntent(Intent.ACTION_OPEN_DOCUMENT), PICK);
        } catch (RuntimeException unavailable) {
            try {
                startActivityForResult(pickerIntent(Intent.ACTION_GET_CONTENT), PICK);
            } catch (RuntimeException alsoUnavailable) {
                awaitingPicker = false;
                failure(R.string.YumiPatchPickerUnavailable);
            }
        }
    }

    private static Intent pickerIntent(String action) {
        // Unknown extensions must remain selectable regardless of provider MIME.
        return new Intent(action).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean(PICK_PENDING, awaitingPicker);
        super.onSaveInstanceState(state);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK || !awaitingPicker) return;
        awaitingPicker = false;
        if (result != RESULT_OK || data == null) { finish(); return; }
        Uri source = data.getData();
        if (source == null && data.getClipData() != null && data.getClipData().getItemCount() == 1)
            source = data.getClipData().getItemAt(0).getUri();
        showConfirmation(source);
    }

    private void showConfirmation(Uri source) {
        if (source == null || !"content".equals(source.getScheme())) { failure(R.string.YumiPatchCannotOpen); return; }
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
            int failureCode = R.string.YumiPatchFailed;
            try (AssetFileDescriptor descriptor = app.getContentResolver().openAssetFileDescriptor(source, "r", signal)) {
                if (descriptor == null) throw new IOException("Missing patch");
                try (InputStream input = descriptor.createInputStream()) {
                    activeStream = input;
                    if (cancelled.get()) throw new IOException("Cancelled");
                    result = YumiPatchImporter.prepare(app, input, cancelled::get);
                } finally {
                    activeStream = null;
                }
            } catch (Exception error) {
                if (error instanceof YumiDeltaPatch.BaseMismatchException) failureCode = R.string.YumiPatchWrongBase;
                else if (error instanceof YumiDeltaPatch.UnsupportedFormatException) failureCode = R.string.YumiPatchWrongFormat;
                else if (error instanceof SecurityException || error instanceof java.io.FileNotFoundException)
                    failureCode = R.string.YumiPatchCannotOpen;
                // Never expose provider-controlled names, URIs, or error text.
                if (result != null) result.apk.delete();
                result = null;
            } finally {
                importWorker = null;
                WORKING.set(false);
            }
            YumiPatchImporter.Ready completed = result;
            final int errorMessage = failureCode;
            runOnUiThread(() -> {
                if (cancelled.get() || isFinishing() || isDestroyed()) {
                    if (completed != null) completed.apk.delete();
                    return;
                }
                if (completed == null) { failure(errorMessage); return; }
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
        failure(R.string.YumiPatchFailed);
    }

    private void failure(int message) {
        if (isFinishing() || isDestroyed()) return;
        show(new AlertDialog.Builder(this).setTitle(text(R.string.YumiPatchTitle))
                .setMessage(text(message))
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
