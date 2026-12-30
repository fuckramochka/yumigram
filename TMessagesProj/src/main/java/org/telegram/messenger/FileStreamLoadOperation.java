/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.messenger;


import static androidx.media3.common.util.Assertions.checkNotNull;
import static androidx.media3.common.util.Util.castNonNull;

import android.net.Uri;

import androidx.annotation.Nullable;

import androidx.annotation.OptIn;
import androidx.media3.common.C;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.common.util.Util;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.TransferListener;

import org.telegram.tgnet.TLRPC;

import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.RandomAccessFile;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@OptIn(markerClass = UnstableApi.class)
public class FileStreamLoadOperation implements DataSource, FileLoadOperationStream {

    public static final ConcurrentHashMap<Long, FileStreamLoadOperation> allStreams = new ConcurrentHashMap<>();

    private FileLoadOperation loadOperation;

    private Uri uri;
    private long bytesRemaining;
    private long bytesTransferred;
    private long requestedLength;
    private volatile boolean opened;
    private long currentOffset;
    private final AtomicReference<CountDownLatch> countDownLatch = new AtomicReference<>();
    private final Object fileLock = new Object();
    private RandomAccessFile file;
    private TLRPC.Document document;
    private Object parentObject;
    private int currentAccount;
    File currentFile;

    private static final ConcurrentHashMap<Long, Integer> priorityMap = new ConcurrentHashMap<>();

    public FileStreamLoadOperation() {
        this.isNetwork = true;
        this.listeners = new ArrayList<>(/* initialCapacity= */ 1);
    }

    @Deprecated
    public FileStreamLoadOperation(@Nullable TransferListener listener) {
        this();
        if (listener != null) {
            addTransferListener(listener);
        }
    }

    public static int getStreamPrioriy(TLRPC.Document document) {
        if (document == null) {
            return FileLoader.PRIORITY_HIGH;
        }
        Integer integer = priorityMap.get(document.id);
        if (integer == null) {
            return FileLoader.PRIORITY_HIGH;
        }
        return integer;
    }

    @Override
    public long open(DataSpec dataSpec) throws IOException {
        uri = dataSpec.uri;
        isNetwork = true;
        transferInitializing(dataSpec);
        currentAccount = Utilities.parseInt(uri.getQueryParameter("account"));
        parentObject = FileLoader.getInstance(currentAccount).getParentObject(Utilities.parseInt(uri.getQueryParameter("rid")));
        document = new TLRPC.TL_document();
        document.access_hash = Utilities.parseLong(uri.getQueryParameter("hash"));
        document.id = Utilities.parseLong(uri.getQueryParameter("id"));
        document.size = Utilities.parseLong(uri.getQueryParameter("size"));
        document.dc_id = Utilities.parseInt(uri.getQueryParameter("dc"));
        document.mime_type = uri.getQueryParameter("mime");
        document.file_reference = Utilities.hexToBytes(uri.getQueryParameter("reference"));
        TLRPC.TL_documentAttributeFilename filename = new TLRPC.TL_documentAttributeFilename();
        filename.file_name = uri.getQueryParameter("name");
        document.attributes.add(filename);
        if (document.mime_type.startsWith("video")) {
            document.attributes.add(new TLRPC.TL_documentAttributeVideo());
        } else if (document.mime_type.startsWith("audio")) {
            document.attributes.add(new TLRPC.TL_documentAttributeAudio());
        }
        if (dataSpec.position < 0 || dataSpec.position > document.size) {
            throw new EOFException("Stream position out of range");
        }
        allStreams.put(document.id, this);
        currentOffset = dataSpec.position;
        requestedLength = dataSpec.length;
        loadOperation = FileLoader.getInstance(currentAccount).loadStreamFile(this, document, null, parentObject, currentOffset, false, getCurrentPriority());
        if (loadOperation == null) {
            allStreams.remove(document.id, this);
            throw new IOException("Unable to open media stream");
        }
        bytesTransferred = 0;
        bytesRemaining = document.size - dataSpec.position;
        if (requestedLength != C.LENGTH_UNSET) {
            bytesRemaining = Math.min(bytesRemaining, requestedLength - bytesTransferred);
        }
        opened = true;
        transferStarted(dataSpec);
        if (loadOperation != null) {
            currentFile = loadOperation.getCurrentFile();
            if (currentFile != null) {
                try {
                    file = new RandomAccessFile(currentFile, "r");
                    file.seek(currentOffset);
                    if (loadOperation.isFinished()) {
                        isNetwork = false;
                        bytesRemaining = Math.max(0, currentFile.length() - currentOffset);
                        if (requestedLength != C.LENGTH_UNSET) {
                            bytesRemaining = Math.min(bytesRemaining, requestedLength - bytesTransferred);
                        }
                    }
                } catch (IOException e) {
                    closeCurrentFile();
                }
            }
        }
        FileLog.e("FileStreamLoadOperation " + document.id + " open operation=" + loadOperation + " currentFile=" + currentFile + " file=" + file + " bytesRemaining=" + bytesRemaining + " me=" + this);
        FileLog.e("FileStreamLoadOperation " + document.id + " " + MessageObject.getVideoWidth(document) + "x" + MessageObject.getVideoWidth(document) + " mime_type="+document.mime_type+" codec="+MessageObject.getVideoCodec(document)+" size="+ document.size);
        return bytesRemaining;
    }

    private int getCurrentPriority() {
        Integer priority = priorityMap.getOrDefault(document.id, null);
        if (priority != null) {
            return priority;
        }
        return FileLoader.PRIORITY_HIGH;
    }

    @Override
    public int read(byte[] buffer, int offset, int readLength) throws IOException {
        if (readLength == 0) {
            return 0;
        }
        // A notification can arrive while the stage queue is answering the range query.
        // Publish a fresh wake-up *before* querying it, and only clear our own wake-up.
        long finalizedMissingSince = 0;
        while (opened && bytesRemaining > 0) {
            final CountDownLatch wake = new CountDownLatch(1);
            countDownLatch.set(wake);
            try {
                if (!opened) {
                    return C.RESULT_END_OF_INPUT;
                }
                FileLoadOperation operation = loadOperation;
                if (operation == null) {
                    throw new IOException("Media stream has no load operation");
                }
                int length = (int) Math.min(readLength, bytesRemaining);
                int availableLength = (int) operation.getDownloadedLengthFromOffsetForStream(currentOffset, length)[0];
                if (availableLength == 0) {
                    FileLoadOperation replacement = FileLoader.getInstance(currentAccount).loadStreamFile(this, document, null, parentObject, currentOffset, false, getCurrentPriority());
                    if (replacement == null) {
                        throw new IOException("Unable to resume media stream");
                    }
                    synchronized (fileLock) {
                        if (!opened) {
                            replacement.removeStreamListener(this);
                            return C.RESULT_END_OF_INPUT;
                        }
                        if (operation != replacement) {
                            operation.removeStreamListener(this);
                            closeCurrentFile();
                            currentFile = null;
                            loadOperation = operation = replacement;
                        }
                    }
                    // Do not sleep on an answer from a retired operation or before
                    // checking data that arrived while the stream request was queued.
                    availableLength = (int) operation.getDownloadedLengthFromOffsetForStream(currentOffset, length)[0];
                }
                synchronized (fileLock) {
                    if (!opened) {
                        return C.RESULT_END_OF_INPUT;
                    }
                    File currentFileFast = operation.getCurrentFileFast();
                    if (currentFileFast != null && (file == null || !Objects.equals(currentFile, currentFileFast))) {
                        // A completed file may be renamed while playback owns its old
                        // descriptor. Keep the old descriptor until the new one opens.
                        RandomAccessFile next = null;
                        try {
                            next = new RandomAccessFile(currentFileFast, "r");
                            next.seek(currentOffset);
                            closeCurrentFile();
                            file = next;
                            currentFile = currentFileFast;
                            next = null;
                            if (operation.isFinished()) {
                                isNetwork = false;
                                bytesRemaining = Math.max(0, file.length() - currentOffset);
                                if (requestedLength != C.LENGTH_UNSET) {
                                    bytesRemaining = Math.min(bytesRemaining, requestedLength - bytesTransferred);
                                }
                            }
                        } catch (IOException e) {
                            // The temp path can vanish before final-path publication.
                            // Retry a genuine missing path through the bounded wake below.
                            // Other I/O failures are actionable errors, not endless spins.
                            if (currentFileFast.exists()) {
                                throw e;
                            }
                        } finally {
                            if (next != null) {
                                next.close();
                            }
                        }
                    }
                    if (bytesRemaining <= 0) {
                        return C.RESULT_END_OF_INPUT;
                    }
                    if (availableLength > 0 && file != null) {
                        int bytesRead = file.read(buffer, offset, (int) Math.min(availableLength, bytesRemaining));
                        if (bytesRead > 0) {
                            currentOffset += bytesRead;
                            bytesRemaining -= bytesRead;
                            bytesTransferred += bytesRead;
                            bytesTransferred(bytesRead);
                            return bytesRead;
                        }
                        // A range promised by the operation must be readable. Do not
                        // silently report premature EOF for an incomplete download.
                        if (bytesRead == C.RESULT_END_OF_INPUT && operation.isFinished()) {
                            return C.RESULT_END_OF_INPUT;
                        }
                        throw new EOFException("Media stream range is not readable");
                    }
                }
                if (operation.isStreamFailed()) {
                    throw new IOException("Media stream download failed");
                }
                // Finalization can briefly remove the temp path before publishing
                // the new one. A genuinely missing completed file must eventually
                // surface an error to Media3 rather than remain in BUFFERING forever.
                if (operation.isFinished()) {
                    long now = System.nanoTime();
                    if (finalizedMissingSince == 0) {
                        finalizedMissingSince = now;
                    } else if (now - finalizedMissingSince >= TimeUnit.SECONDS.toNanos(5)) {
                        throw new IOException("Completed media stream file is unavailable");
                    }
                } else {
                    finalizedMissingSince = 0;
                }
                // Fallback recheck also covers completion/rename where no further
                // network chunk notification will be sent. Never busy-spin on null
                // files, and do not impose a deadline on an active slow download.
                wake.await(1, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                InterruptedIOException interrupted = new InterruptedIOException("Media stream read interrupted");
                interrupted.initCause(e);
                throw interrupted;
            } finally {
                countDownLatch.compareAndSet(wake, null);
            }
        }
        return C.RESULT_END_OF_INPUT;
    }

    @Override
    public Uri getUri() {
        return uri;
    }

    private void closeCurrentFile() {
        if (file != null) {
            try {
                file.close();
            } catch (IOException e) {
                FileLog.e(e);
            }
            file = null;
        }
    }

    @Override
    public void close() {
        final boolean wasOpened;
        synchronized (fileLock) {
            wasOpened = opened;
            opened = false;
            newDataAvailable();
            if (loadOperation != null) {
                loadOperation.removeStreamListener(this);
                loadOperation = null;
            }
            closeCurrentFile();
            currentFile = null;
            uri = null;
            if (document != null) {
                allStreams.remove(document.id, this);
            }
            if (wasOpened) {
                transferEnded();
            }
        }
    }

    @Override
    public void newDataAvailable() {
        CountDownLatch latch = countDownLatch.getAndSet(null);
        if (latch != null) {
            latch.countDown();
        }
    }

    public static void setPriorityForDocument(TLRPC.Document document, int priority) {
        if (document != null) {
            priorityMap.put(document.id, priority);
        }
    }

    @Nullable
    public static Uri prepareUri(int currentAccount, TLRPC.Document document, Object parent) {
        String attachFileName = FileLoader.getAttachFileName(document);
        File file = FileLoader.getInstance(currentAccount).getPathToAttach(document);

        if (file != null && file.exists()) {
            return Uri.fromFile(file);
        }
        try {
            String params =
                "?account=" + currentAccount +
                "&id=" + document.id +
                "&hash=" + document.access_hash +
                "&dc=" + document.dc_id +
                "&size=" + document.size +
                "&mime=" + URLEncoder.encode(document.mime_type, "UTF-8") +
                "&rid=" + FileLoader.getInstance(currentAccount).getFileReference(parent) +
                "&name=" + URLEncoder.encode(FileLoader.getDocumentFileName(document), "UTF-8") +
                "&reference=" + Utilities.bytesToHex(document.file_reference != null ? document.file_reference : new byte[0]);
            return Uri.parse("tg://" + attachFileName + params);
        } catch (UnsupportedEncodingException e) {
            FileLog.e(e);
        }
        return null;
    }




    protected boolean isNetwork;
    private final ArrayList<TransferListener> listeners;

    private int listenerCount;
    @Nullable private DataSpec dataSpec;

    @Override
    public final void addTransferListener(TransferListener transferListener) {
        checkNotNull(transferListener);
        if (!listeners.contains(transferListener)) {
            listeners.add(transferListener);
            listenerCount++;
        }
    }

    /**
     * Notifies listeners that data transfer for the specified {@link DataSpec} is being initialized.
     *
     * @param dataSpec {@link DataSpec} describing the data for initializing transfer.
     */
    protected final void transferInitializing(DataSpec dataSpec) {
        for (int i = 0; i < listenerCount; i++) {
            listeners.get(i).onTransferInitializing(/* source= */ this, dataSpec, isNetwork);
        }
    }

    /**
     * Notifies listeners that data transfer for the specified {@link DataSpec} started.
     *
     * @param dataSpec {@link DataSpec} describing the data being transferred.
     */
    protected final void transferStarted(DataSpec dataSpec) {
        this.dataSpec = dataSpec;
        for (int i = 0; i < listenerCount; i++) {
            listeners.get(i).onTransferStart(/* source= */ this, dataSpec, isNetwork);
        }
    }

    /**
     * Notifies listeners that bytes were transferred.
     *
     * @param bytesTransferred The number of bytes transferred since the previous call to this method
     *     (or if the first call, since the transfer was started).
     */
    protected final void bytesTransferred(int bytesTransferred) {
        DataSpec dataSpec = castNonNull(this.dataSpec);
        for (int i = 0; i < listenerCount; i++) {
            listeners
                    .get(i)
                    .onBytesTransferred(/* source= */ this, dataSpec, isNetwork, bytesTransferred);
        }
    }

    /** Notifies listeners that a transfer ended. */
    protected final void transferEnded() {
        DataSpec dataSpec = castNonNull(this.dataSpec);
        for (int i = 0; i < listenerCount; i++) {
            listeners.get(i).onTransferEnd(/* source= */ this, dataSpec, isNetwork);
        }
        this.dataSpec = null;
    }
}
