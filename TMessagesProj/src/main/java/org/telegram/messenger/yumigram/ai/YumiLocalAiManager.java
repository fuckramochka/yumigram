package org.telegram.messenger.yumigram.ai;

import android.os.Handler;
import android.os.Looper;
import android.os.Build;
import android.os.Process;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DispatchQueue2;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.yumigram.util.YumiLocale;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Local on-device AI Manager for Yumigram (Юмиграм).
 * Downloads and manages lightweight GGUF models directly from Hugging Face.
 */
public class YumiLocalAiManager {

    private static final String TAG = "YumiLocalAiManager";
    private static final long MAX_MODEL_BYTES = 8L * 1024L * 1024L * 1024L;
    private static final long DISK_SPACE_RESERVE_BYTES = 128L * 1024L * 1024L;
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());
    private static final DispatchQueue2 modelDownloadQueue = new DispatchQueue2("yumiModelDownload");
    // Model files are shared by all accounts. Admission must happen before queueing,
    // not inside its serial worker, and deletion must own the same reservation.
    private static final AtomicReference<ModelOperation> activeOperation = new AtomicReference<>();
    private static final CopyOnWriteArrayList<Runnable> operationObservers = new CopyOnWriteArrayList<>();
    private static final AtomicBoolean operationNoticePending = new AtomicBoolean();

    public static final class OperationSnapshot {
        public final String modelId;
        public final boolean deleting;
        public final int percent;
        public final long downloadedBytes, totalBytes;

        private OperationSnapshot(String modelId, boolean deleting, int percent, long downloadedBytes, long totalBytes) {
            this.modelId = modelId;
            this.deleting = deleting;
            this.percent = percent;
            this.downloadedBytes = downloadedBytes;
            this.totalBytes = totalBytes;
        }
    }

    private static final class ModelOperation {
        volatile OperationSnapshot snapshot;
        final AtomicBoolean terminalScheduled = new AtomicBoolean();

        ModelOperation(String modelId, boolean deleting) {
            // Preparing/removing is a real state, not a fabricated 0%.
            snapshot = new OperationSnapshot(modelId, deleting, -1, 0, -1);
        }
    }

    public static OperationSnapshot getOperationSnapshot() {
        ModelOperation operation = activeOperation.get();
        return operation == null ? null : operation.snapshot;
    }

    public static void addOperationObserver(Runnable observer) {
        if (observer != null) operationObservers.addIfAbsent(observer);
    }

    public static void removeOperationObserver(Runnable observer) {
        operationObservers.remove(observer);
    }

    private static void notifyOperationChanged() {
        if (!operationNoticePending.compareAndSet(false, true)) return;
        try {
            if (!mainHandler.post(() -> {
                operationNoticePending.set(false);
                for (Runnable observer : operationObservers) {
                    try { observer.run(); }
                    catch (RuntimeException error) { FileLog.e(TAG, error); }
                }
            })) operationNoticePending.set(false);
        } catch (RuntimeException error) {
            operationNoticePending.set(false);
            FileLog.e(TAG, error);
        }
    }

    private static ModelOperation beginOperation(String modelId, boolean deleting) {
        ModelOperation operation = new ModelOperation(modelId, deleting);
        if (!activeOperation.compareAndSet(null, operation)) return null;
        notifyOperationChanged();
        return operation;
    }

    private static boolean finishOperation(ModelOperation operation) {
        if (!activeOperation.compareAndSet(operation, null)) return false;
        notifyOperationChanged();
        return true;
    }

    private static void completeOperation(ModelOperation operation, Runnable completion) {
        if (activeOperation.get() != operation || !operation.terminalScheduled.compareAndSet(false, true)) return;
        // Keep the reservation until the origin's main-thread completion has
        // processed its explicit intent; a new delete cannot race auto-selection.
        try {
            if (!mainHandler.post(() -> {
                if (activeOperation.get() != operation) return;
                try {
                    if (completion != null) completion.run();
                } finally {
                    finishOperation(operation);
                }
            })) finishOperation(operation);
        } catch (RuntimeException error) {
            FileLog.e(TAG, error);
            finishOperation(operation);
        }
    }

    private static void updateOperationProgress(ModelOperation operation, int percent, long bytes, long total) {
        if (activeOperation.get() != operation || operation.terminalScheduled.get()) return;
        operation.snapshot = new OperationSnapshot(operation.snapshot.modelId, false, percent, bytes, total);
        notifyOperationChanged();
    }

    public static class LocalModelInfo {
        public final String id;
        public final String name;
        public final String size;
        public final String hfUrl;
        public final String fileName;
        public final long expectedBytes;
        // SHA-256 of the GGUF bytes (the Hugging Face LFS oid, not the xet hash).
        public final String sha256;

        public LocalModelInfo(String id, String name, String size, String hfUrl, String fileName, long expectedBytes, String sha256) {
            this.id = id;
            this.name = name;
            this.size = size;
            this.hfUrl = hfUrl;
            this.fileName = fileName;
            this.expectedBytes = expectedBytes;
            this.sha256 = sha256;
        }
    }

    public static final List<LocalModelInfo> AVAILABLE_LOCAL_MODELS = new ArrayList<LocalModelInfo>() {{
        add(new LocalModelInfo(
                "qwen2.5-0.5b",
                "Qwen 2.5 0.5B Instruct (Ultra-light)",
                "470 MiB",
                "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/9217f5db79a29953eb74d5343926648285ec7e67/qwen2.5-0.5b-instruct-q4_k_m.gguf",
                "qwen2.5-0.5b-instruct-q4_k_m.gguf",
                491400032L,
                "74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db"
        ));
        add(new LocalModelInfo(
                "qwen2.5-1.5b",
                "Qwen 2.5 1.5B Instruct (Balanced)",
                "1.1 GiB",
                "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/91cad51170dc346986eccefdc2dd33a9da36ead9/qwen2.5-1.5b-instruct-q4_k_m.gguf",
                "qwen2.5-1.5b-instruct-q4_k_m.gguf",
                1117320736L,
                "6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e"
        ));
        add(new LocalModelInfo(
                "llama3.2-1b",
                "Llama 3.2 1B Instruct (Meta)",
                "770 MiB",
                "https://huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF/resolve/067b946cf014b7c697f3654f621d577a3e3afd1c/Llama-3.2-1B-Instruct-Q4_K_M.gguf",
                "Llama-3.2-1B-Instruct-Q4_K_M.gguf",
                807694464L,
                "6f85a640a97cf2bf5b8e764087b1e83da0fdb51d7c9fab7d0fece9385611df83"
        ));
        add(new LocalModelInfo(
                "gemma2-2b",
                "Gemma 2 2B Instruct (Google)",
                "1.6 GiB",
                "https://huggingface.co/bartowski/gemma-2-2b-it-GGUF/resolve/855f67caed130e1befc571b52bd181be2e858883/gemma-2-2b-it-Q4_K_M.gguf",
                "gemma-2-2b-it-Q4_K_M.gguf",
                1708582752L,
                "e0aee85060f168f0f2d8473d7ea41ce2f3230c1bc1374847505ea599288a7787"
        ));
    }};

    public interface DownloadProgressCallback {
        void onProgress(int percent, long downloadedBytes, long totalBytes);
        void onSuccess(File modelFile);
        void onError(String error);
    }

    public interface DeleteModelCallback {
        void onSuccess();
        void onError(String error);
    }

    public static File getModelsDir() {
        File dir = new File(ApplicationLoader.getFilesDirFixed(), "yumi_models");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    /** The bundled llama.cpp AAR currently ships native code for arm64-v8a only. */
    public static boolean isLocalInferenceSupported() {
        if (Build.VERSION.SDK_INT < 24 || !Process.is64Bit()) return false;
        for (String abi : Build.SUPPORTED_64_BIT_ABIS) {
            if ("arm64-v8a".equals(abi)) return true;
        }
        return false;
    }

    public static LocalModelInfo getModelInfo(String modelId) {
        for (LocalModelInfo m : AVAILABLE_LOCAL_MODELS) {
            if (m.id.equalsIgnoreCase(modelId)) {
                return m;
            }
        }
        return AVAILABLE_LOCAL_MODELS.get(0);
    }

    public static boolean isModelDownloaded(String modelId) {
        LocalModelInfo info = getModelInfo(modelId);
        File file = new File(getModelsDir(), info.fileName);
        if (!file.isFile() || file.length() != info.expectedBytes) return false;
        try (FileInputStream input = new FileInputStream(file)) {
            if (input.read() != 'G' || input.read() != 'G' || input.read() != 'U' || input.read() != 'F') return false;
            File checksumFile = new File(file.getAbsolutePath() + ".sha256");
            if (!checksumFile.isFile()) return false;
            byte[] checksum = new byte[64];
            try (FileInputStream checksumInput = new FileInputStream(checksumFile)) {
                int offset = 0;
                while (offset < checksum.length) {
                    int count = checksumInput.read(checksum, offset, checksum.length - offset);
                    if (count < 0) break;
                    offset += count;
                }
                return offset == checksum.length && info.sha256.equals(new String(checksum, java.nio.charset.StandardCharsets.US_ASCII));
            }
        } catch (Exception e) {
            FileLog.e(TAG, e);
            return false;
        }
    }

    public static File getModelFile(String modelId) {
        LocalModelInfo info = getModelInfo(modelId);
        return new File(getModelsDir(), info.fileName);
    }

    public static void deleteModel(String modelId, DeleteModelCallback callback) {
        LocalModelInfo info = getModelInfo(modelId);
        ModelOperation operation = beginOperation(info.id, true);
        if (operation == null) {
            if (callback != null) mainHandler.post(() -> callback.onError(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalDownloadInProgress)));
            return;
        }
        try {
            File modelFile = getModelFile(info.id);
            YumiLocalInference.deleteModel(modelFile.getAbsolutePath(), (deleted, error) -> {
                completeOperation(operation, () -> {
                    if (callback == null) return;
                    if (!Boolean.TRUE.equals(deleted)) callback.onError(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiDeleteLocalModelFailed));
                    else callback.onSuccess();
                });
            });
        } catch (Throwable e) {
            FileLog.e(TAG, e);
            completeOperation(operation, () -> {
                if (callback != null) callback.onError(YumiLocale.formatString(
                        "YumiAiUnloadLocalModelFailed", org.telegram.messenger.R.string.YumiAiUnloadLocalModelFailed,
                        e.getLocalizedMessage() == null ? "" : e.getLocalizedMessage()));
            });
        }
    }

    /**
     * Downloads a selected quantized model directly from Hugging Face.
     */
    public static void downloadModel(String modelId, DownloadProgressCallback callback) {
        if (!isLocalInferenceSupported()) {
            if (callback != null) mainHandler.post(() -> callback.onError(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalUnsupportedInfo)));
            return;
        }
        LocalModelInfo info = getModelInfo(modelId);
        ModelOperation operation = beginOperation(info.id, false);
        if (operation == null) {
            if (callback != null) mainHandler.post(() -> callback.onError(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalDownloadInProgress)));
            return;
        }

        final boolean queued;
        try {
            queued = modelDownloadQueue.postRunnable(() -> runModelDownload(info, operation, callback));
        } catch (RuntimeException error) {
            FileLog.e(TAG, error);
            completeOperation(operation, () -> {
                if (callback != null) callback.onError(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalDownloadFailed));
            });
            return;
        }
        if (!queued) completeOperation(operation, () -> {
            if (callback != null) callback.onError(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalDownloadFailed));
        });
    }

    private static void runModelDownload(LocalModelInfo info, ModelOperation operation, DownloadProgressCallback callback) {
        if (activeOperation.get() != operation || operation.terminalScheduled.get()) return;
        HttpURLConnection conn = null;
        File destination = null, tempFile = null, checksumTemp = null;
        boolean downloadedCompletely = false;
        String failure = null;
        try {
            destination = new File(getModelsDir(), info.fileName);
            if (isModelDownloaded(info.id)) {
                // Another earlier operation may already have installed the
                // validated artifact. Never re-open the network for a cache hit.
                downloadedCompletely = true;
                return;
            }
            tempFile = new File(getModelsDir(), info.fileName + ".download");
            checksumTemp = new File(getModelsDir(), info.fileName + ".sha256.download");
            URL url = new URL(info.hfUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(60000);
            conn.setRequestProperty("User-Agent", "Yumigram-Android/1.0");
            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new IllegalStateException(YumiLocale.formatString("YumiAiLocalDownloadHttpError",
                        org.telegram.messenger.R.string.YumiAiLocalDownloadHttpError, code));
            }

            long totalSize = conn.getContentLengthLong();
            if (totalSize != info.expectedBytes) {
                throw new IllegalStateException(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalModelSizeMismatch));
            }
            if (totalSize > MAX_MODEL_BYTES) {
                throw new IllegalStateException(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalModelTooLarge));
            }
            long neededSpace = totalSize > 0 ? totalSize : DISK_SPACE_RESERVE_BYTES;
            if (getModelsDir().getUsableSpace() < neededSpace + DISK_SPACE_RESERVE_BYTES) {
                throw new IllegalStateException(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalInsufficientSpace));
            }

            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream in = conn.getInputStream();
                 FileOutputStream out = new FileOutputStream(tempFile)) {

                byte[] buffer = new byte[65536];
                long downloaded = 0;
                int bytesRead;
                int lastPercent = -1;

                while ((bytesRead = in.read(buffer)) != -1) {
                    out.write(buffer, 0, bytesRead);
                    digest.update(buffer, 0, bytesRead);
                    downloaded += bytesRead;
                    if (downloaded > MAX_MODEL_BYTES || (totalSize > 0 && downloaded > totalSize)) {
                        throw new IllegalStateException(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalModelSizeMismatch));
                    }
                    if (totalSize > 0) {
                        int percent = (int) ((downloaded * 100) / totalSize);
                        if (percent != lastPercent) {
                            lastPercent = percent;
                            long d = downloaded;
                            updateOperationProgress(operation, percent, d, totalSize);
                            mainHandler.post(() -> {
                                if (callback != null) callback.onProgress(percent, d, totalSize);
                            });
                        }
                    }
                }
                out.getFD().sync();
                if (downloaded <= 1024L * 1024L || (totalSize > 0 && downloaded != totalSize)) {
                    throw new IllegalStateException(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalDownloadIncomplete));
                }
            }

            String actualSha256 = toHex(digest.digest());
            if (!info.sha256.equals(actualSha256)) {
                throw new IllegalStateException(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalChecksumMismatch));
            }

            try (FileOutputStream checksumOutput = new FileOutputStream(checksumTemp)) {
                checksumOutput.write(info.sha256.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                checksumOutput.getFD().sync();
            }
            if (destination.exists() && !destination.delete()) {
                throw new IllegalStateException(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalDownloadFileError));
            }
            if (!tempFile.renameTo(destination)) {
                throw new IllegalStateException(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalDownloadFileError));
            }
            File checksumDestination = new File(destination.getAbsolutePath() + ".sha256");
            if (checksumDestination.exists() && !checksumDestination.delete()) {
                destination.delete();
                throw new IllegalStateException(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalDownloadFileError));
            }
            if (!checksumTemp.renameTo(checksumDestination)) {
                destination.delete();
                throw new IllegalStateException(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalDownloadFileError));
            }
            downloadedCompletely = true;
        } catch (Exception e) {
            FileLog.e(TAG, e);
            String detail = e.getLocalizedMessage();
            failure = e instanceof IllegalStateException && detail != null
                    ? YumiLocale.formatString("YumiAiDownloadError", org.telegram.messenger.R.string.YumiAiDownloadError, detail)
                    : YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalDownloadFailed);
        } finally {
            try {
                // Cleanup targets are unchanged. One failed cleanup must not
                // suppress the others or kill the serial model queue.
                try {
                    if (conn != null) conn.disconnect();
                } catch (RuntimeException error) {
                    FileLog.e(TAG, error);
                }
                try {
                    if (checksumTemp != null && checksumTemp.exists()) checksumTemp.delete();
                } catch (RuntimeException error) {
                    FileLog.e(TAG, error);
                }
                try {
                    if (!downloadedCompletely && tempFile != null && tempFile.exists() && !tempFile.delete()) {
                        FileLog.e(TAG + ": failed to remove incomplete model download " + tempFile.getName());
                    }
                } catch (RuntimeException error) {
                    FileLog.e(TAG, error);
                }
            } finally {
                // Allow terminal delivery only after durable installation or
                // cleanup; reservation stays held through the origin callback.
                final File result = destination;
                final boolean success = downloadedCompletely;
                final String error = failure;
                completeOperation(operation, () -> {
                    if (callback == null) return;
                    if (success) callback.onSuccess(result);
                    else callback.onError(error != null ? error : YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalDownloadFailed));
                });
            }
        }
    }

    /**
     * Runs prompt inference locally on device.
     */
    public static Runnable inferLocal(String modelId, String prompt, YumiAiManager.AiCallback callback) {
        return inferLocal(modelId, prompt, "You are Yumi Copilot, an assistant inside the Yumigram Telegram client. Follow the user request and return a concise, useful answer.", callback);
    }

    public static Runnable inferLocal(String modelId, String prompt, String systemPrompt, YumiAiManager.AiCallback callback) {
        if (!isLocalInferenceSupported()) {
            if (callback != null) mainHandler.post(() -> callback.onError(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalUnsupportedInfo)));
            return null;
        }
        if (!isModelDownloaded(modelId)) {
            if (callback != null) mainHandler.post(() -> callback.onError(YumiLocale.getString(org.telegram.messenger.R.string.YumiAiLocalModelNotDownloaded)));
            return null;
        }
        File modelFile = getModelFile(modelId);
        FileLog.d(TAG + ": Running on-device inference with " + modelFile.getName());
        try {
            return YumiLocalInference.infer(modelFile.getAbsolutePath(), prompt, systemPrompt, (result, error) -> {
                if (error != null) {
                    org.telegram.messenger.yumigram.YumiDiagnostics.record(
                            org.telegram.messenger.yumigram.YumiDiagnostics.Event.AI_REQUEST_FAILED);
                }
                if (callback == null) return;
                if (error != null) callback.onError(YumiLocale.formatString("YumiAiLocalInferenceError",
                        org.telegram.messenger.R.string.YumiAiLocalInferenceError, error));
                else callback.onSuccess(result == null ? "" : result.trim());
            });
        } catch (Throwable e) {
            FileLog.e(TAG, e);
            org.telegram.messenger.yumigram.YumiDiagnostics.record(
                    org.telegram.messenger.yumigram.YumiDiagnostics.Event.AI_REQUEST_FAILED);
            if (callback != null) mainHandler.post(() -> callback.onError(YumiLocale.formatString(
                    "YumiAiLocalInferenceStartError", org.telegram.messenger.R.string.YumiAiLocalInferenceStartError,
                    e.getLocalizedMessage() == null ? "" : e.getLocalizedMessage())));
            return null;
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder result = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) result.append(String.format(Locale.US, "%02x", value & 0xff));
        return result.toString();
    }
}
