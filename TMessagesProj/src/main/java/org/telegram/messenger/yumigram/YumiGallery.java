package org.telegram.messenger.yumigram;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.database.Cursor;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.DispatchQueue2;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;

import java.io.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BooleanSupplier;

/** Settings and duplicate checks belong to the account owner, never the reusable account slot. */
public final class YumiGallery {
    private static final class Writer { static final DispatchQueue2 queue = new DispatchQueue2("yumiGallery"); }
    private static final Set<String> legacyExportsInProgress = Collections.synchronizedSet(new HashSet<>());
    private final int account;
    private final long owner;
    private final SharedPreferences prefs;

    public YumiGallery(int account) {
        this.account = account;
        boolean validAccount = account >= 0 && account < UserConfig.MAX_ACCOUNT_COUNT;
        owner = validAccount ? UserConfig.getInstance(account).getClientUserId() : 0;
        Context context = ApplicationLoader.applicationContext;
        prefs = context == null || owner == 0 ? null
                : context.getSharedPreferences("yumi_media_" + owner, Context.MODE_PRIVATE);
    }

    private boolean isCurrentOwner() {
        return prefs != null && owner != 0 && account >= 0 && account < UserConfig.MAX_ACCOUNT_COUNT
                && account == UserConfig.selectedAccount
                && owner == UserConfig.getInstance(account).getClientUserId();
    }

    public Set<String> chats() {
        return isCurrentOwner() ? Collections.unmodifiableSet(new HashSet<>(prefs.getStringSet("chats", Collections.emptySet())))
                : Collections.emptySet();
    }
    public boolean hasAutoSaveChats() { return !chats().isEmpty(); }
    public void resetAutoSaveChats() {
        if (!isCurrentOwner() || !hasAutoSaveChats()) return;
        int before = chats().size();
        prefs.edit().remove("chats").apply();
        recordAutoSaveRuleChange(before, 0);
    }
    public void select(long dialog, boolean enabled) {
        if (!isCurrentOwner() || dialog == 0 || DialogObject.isEncryptedDialog(dialog)) return;
        Set<String> chats = new HashSet<>(chats());
        int before = chats.size();
        boolean changed = enabled ? chats.add(Long.toString(dialog)) : chats.remove(Long.toString(dialog));
        if (!changed) return;
        prefs.edit().putStringSet("chats", chats).apply();
        recordAutoSaveRuleChange(before, chats.size());
    }

    private static void recordAutoSaveRuleChange(int before, int after) {
        org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                R.string.YumiSectionSecretMedia,
                org.telegram.messenger.yumigram.util.YumiLocale.formatString("YumiAutoSaveChatsCount",
                        R.string.YumiAutoSaveChatsCount, before),
                org.telegram.messenger.yumigram.util.YumiLocale.formatString("YumiAutoSaveChatsCount",
                        R.string.YumiAutoSaveChatsCount, after));
    }
    public boolean type(boolean video) {
        // Fail closed when a screen survives an account switch. Callers use
        // this to decide whether an export is permitted, so a stale owner must
        // never look as though media types are enabled.
        return isCurrentOwner() && prefs.getBoolean(video ? "videos" : "photos", true);
    }
    public void toggle(boolean video) {
        if (!isCurrentOwner()) return;
        boolean before = type(video);
        prefs.edit().putBoolean(video ? "videos" : "photos", !before).apply();
        org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordChange(
                video ? "gallery_videos" : "gallery_photos", before, !before);
    }

    public static final class StorageStats {
        public final int count;
        public final long bytes;
        StorageStats(int count, long bytes) { this.count = count; this.bytes = bytes; }
    }

    public static final class SavedMedia {
        public final String key;
        public final Uri uri;
        public final String name;
        public final long bytes, dateAdded;
        public final boolean video;
        private SavedMedia(String key, Uri uri, String name, long bytes, long dateAdded, boolean video) {
            this.key = key; this.uri = uri; this.name = name; this.bytes = bytes;
            this.dateAdded = dateAdded; this.video = video;
        }
    }

    public interface StatsCallback { void done(StorageStats stats); }
    public interface SavedMediaCallback { void done(ArrayList<SavedMedia> media); }

    /** Lists only media still owned by this account's export records and Yumigram album. */
    public void loadSavedMedia(SavedMediaCallback callback) {
        if (!isCurrentOwner()) {
            if (callback != null) AndroidUtilities.runOnUIThread(() -> callback.done(new ArrayList<>()));
            return;
        }
        final int requestedAccount = account;
        final long requestedOwner = owner;
        Writer.queue.postRunnable(() -> {
            ArrayList<SavedMedia> result = new ArrayList<>();
            HashSet<String> stale = new HashSet<>();
            ContentResolver resolver = ApplicationLoader.applicationContext.getContentResolver();
            for (java.util.Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
                if (!entry.getKey().startsWith("saved_")) continue;
                long[] parts = savedKeyParts(entry.getKey());
                if (parts == null || !(entry.getValue() instanceof String)) { stale.add(entry.getKey()); continue; }
                Uri uri;
                try { uri = Uri.parse((String) entry.getValue()); }
                catch (RuntimeException ignored) { stale.add(entry.getKey()); continue; }
                boolean video;
                String name;
                long bytes, dateAdded;
                if ("file".equals(uri.getScheme())) {
                    File file = uri.getPath() == null ? null : new File(uri.getPath());
                    if (file == null || !file.isFile() || file.length() <= 0) { stale.add(entry.getKey()); continue; }
                    video = isLegacyAlbumFile(file, true);
                    if (!video && !isLegacyAlbumFile(file, false)) { stale.add(entry.getKey()); continue; }
                    name = file.getName();
                    bytes = file.length();
                    dateAdded = file.lastModified() / 1000L;
                } else {
                    video = MediaStore.Video.Media.EXTERNAL_CONTENT_URI.getAuthority().equals(uri.getAuthority())
                            && uri.getPath() != null && uri.getPath().startsWith(
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI.getPath() + "/");
                    String uniqueKey = owner + "|" + parts[0] + "|" + parts[1];
                    if (!isOwnedExport(resolver, uri, video, uniqueKey, -1)) { stale.add(entry.getKey()); continue; }
                    try (Cursor cursor = resolver.query(uri, new String[]{MediaStore.MediaColumns.DISPLAY_NAME,
                            MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_ADDED}, null, null, null)) {
                        if (cursor == null || !cursor.moveToFirst()) { stale.add(entry.getKey()); continue; }
                        name = cursor.getString(0);
                        bytes = Math.max(0, cursor.getLong(1));
                        dateAdded = cursor.getLong(2);
                    } catch (Exception ignored) { stale.add(entry.getKey()); continue; }
                }
                String friendlyName = prefs.getString(savedNameKey(entry.getKey()), null);
                if (friendlyName == null || friendlyName.isEmpty()) friendlyName = name == null ? uri.getLastPathSegment() : name;
                result.add(new SavedMedia(entry.getKey(), uri, friendlyName, bytes, dateAdded, video));
            }
            if (!stale.isEmpty()) {
                SharedPreferences.Editor editor = prefs.edit();
                for (String key : stale) editor.remove(key).remove(savedNameKey(key));
                editor.apply();
            }
            result.sort((left, right) -> Long.compare(right.dateAdded, left.dateAdded));
            if (callback != null) AndroidUtilities.runOnUIThread(() -> {
                if (requestedOwner == owner && requestedAccount == account && isCurrentOwner()) callback.done(result);
            });
        });
    }

    /** Deletes one tracked export, refusing to touch unrelated files or MediaStore rows. */
    public void deleteSavedMedia(SavedMedia media, java.util.function.Consumer<Boolean> callback) {
        if (!isCurrentOwner() || media == null || media.uri == null) {
            if (callback != null) AndroidUtilities.runOnUIThread(() -> callback.accept(false));
            return;
        }
        final int requestedAccount = account;
        final long requestedOwner = owner;
        Writer.queue.postRunnable(() -> {
            boolean deleted = false;
            try {
                long[] parts = savedKeyParts(media.key);
                String stored = prefs.getString(media.key, null);
                if (parts != null && media.uri.toString().equals(stored) && isCurrentOwner()) {
                    if ("file".equals(media.uri.getScheme())) {
                        File file = media.uri.getPath() == null ? null : new File(media.uri.getPath());
                        if (file != null && (isLegacyAlbumFile(file, false) || isLegacyAlbumFile(file, true)))
                            deleted = !file.exists() || file.delete();
                    } else {
                        String uniqueKey = owner + "|" + parts[0] + "|" + parts[1];
                        if (isOwnedExport(ApplicationLoader.applicationContext.getContentResolver(), media.uri,
                                media.video, uniqueKey, -1)) {
                            int count = ApplicationLoader.applicationContext.getContentResolver().delete(media.uri, null, null);
                            deleted = count > 0;
                        }
                    }
                    if (deleted) prefs.edit().remove(media.key).remove(savedNameKey(media.key)).apply();
                }
            } catch (RuntimeException ignored) {}
            final boolean result = deleted;
            if (callback != null) AndroidUtilities.runOnUIThread(() -> {
                if (requestedOwner == owner && requestedAccount == account && isCurrentOwner()) callback.accept(result);
            });
        });
    }

    /** Reads only media URIs recorded by this account's own export flow. */
    public void loadStorageStats(StatsCallback callback) {
        if (!isCurrentOwner()) {
            if (callback != null) AndroidUtilities.runOnUIThread(() -> callback.done(new StorageStats(0, 0)));
            return;
        }
        final int requestedAccount = account;
        final long requestedOwner = owner;
        Writer.queue.postRunnable(() -> {
            int count = 0;
            long bytes = 0;
            HashSet<String> stale = new HashSet<>();
            ContentResolver resolver = ApplicationLoader.applicationContext.getContentResolver();
            for (java.util.Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
                if (!entry.getKey().startsWith("saved_")) continue;
                Object value = entry.getValue();
                if (!(value instanceof String)) { stale.add(entry.getKey()); continue; }
                String stored = (String) value;
                if (!stored.startsWith("content://") && !stored.startsWith("file://")) { stale.add(entry.getKey()); continue; }
                Uri uri;
                try { uri = Uri.parse(stored); } catch (RuntimeException ignored) { stale.add(entry.getKey()); continue; }
                long[] keyParts = savedKeyParts(entry.getKey());
                if (keyParts == null) { stale.add(entry.getKey()); continue; }
                if ("file".equals(uri.getScheme())) {
                    File legacy = uri.getPath() == null ? null : new File(uri.getPath());
                    boolean inAlbum = legacy != null && legacy.isFile() && legacy.length() > 0
                            && (isLegacyAlbumFile(legacy, false) || isLegacyAlbumFile(legacy, true));
                    if (inAlbum) {
                        count++;
                        bytes += legacy.length();
                    } else {
                        stale.add(entry.getKey());
                    }
                    continue;
                }
                String uniqueKey = owner + "|" + keyParts[0] + "|" + keyParts[1];
                boolean video = MediaStore.Video.Media.EXTERNAL_CONTENT_URI.getAuthority().equals(uri.getAuthority())
                        && uri.getPath() != null && uri.getPath().startsWith(MediaStore.Video.Media.EXTERNAL_CONTENT_URI.getPath() + "/");
                if (!isOwnedExport(resolver, uri, video, uniqueKey, -1)) { stale.add(entry.getKey()); continue; }
                try (Cursor cursor = resolver.query(uri, new String[]{MediaStore.MediaColumns.SIZE}, null, null, null)) {
                    if (cursor != null && cursor.moveToFirst()) {
                        count++;
                        int column = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE);
                        if (column >= 0) bytes += Math.max(0, cursor.getLong(column));
                    } else stale.add(entry.getKey());
                } catch (Exception ignored) { stale.add(entry.getKey()); }
            }
            if (!stale.isEmpty()) {
                SharedPreferences.Editor editor = prefs.edit();
                for (String key : stale) editor.remove(key).remove(savedNameKey(key));
                editor.apply();
            }
            StorageStats stats = new StorageStats(count, bytes);
            if (callback != null) AndroidUtilities.runOnUIThread(() -> {
                if (requestedOwner != 0 && requestedOwner == owner && requestedAccount == account && isCurrentOwner()) {
                    callback.done(stats);
                }
            });
        });
    }

    public boolean allowed(MessageObject item) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT
                || item == null || item.messageOwner == null || item.currentAccount != account || owner == 0
                || !isCurrentOwner()
                || DialogObject.isEncryptedDialog(item.getDialogId()) || item.messageOwner.noforwards
                || MessagesController.getInstance(account).isPeerNoForwards(item.getDialogId())
                || item.hasRevealedExtendedMedia() || item.isLivePhoto()
                || !(item.isVideo() || MessageObject.isPhoto(item.messageOwner))) return false;
        // For a restricted message the only eligible source is the sender's own original.
        return item.canForwardMessage() || item.isOutOwner() && item.messageOwner.attachPath != null
                && new File(item.messageOwner.attachPath).isFile();
    }

    public interface Result { void done(Uri uri, int error); }

    public void export(MessageObject item, File source, boolean video, boolean automatic, Result callback) {
        if (!exportAllowed(item, video, automatic)) {
            org.telegram.messenger.yumigram.YumiDiagnostics.record(
                    org.telegram.messenger.yumigram.YumiDiagnostics.Event.MEDIA_EXPORT_DENIED);
            if (callback != null) {
                int reason = denialReason(item, video, automatic);
                AndroidUtilities.runOnUIThread(() -> callback.done(null, reason));
            }
            return;
        }
        final long dialog = item.getDialogId();
        final String key = savedKey(item);
        Writer.queue.postRunnable(() -> {
            Uri saved = null;
            int error = R.string.YumiSecretMediaUnavailable;
            try {
                if (!exportAllowed(item, video, automatic)) {
                    error = R.string.YumiExportDenied;
                    throw new IOException("Media export was disabled before writing");
                }
                ContentResolver resolver = ApplicationLoader.applicationContext.getContentResolver();
                String existing = prefs.getString(key, null);
                if (existing != null) {
                    Uri candidate;
                    try { candidate = Uri.parse(existing); }
                    catch (RuntimeException invalid) { candidate = null; }
                    if (candidate != null && isOwnedExport(resolver, candidate, video,
                            owner + "|" + dialog + "|" + item.getId(), -1)) {
                        saved = candidate;
                    } else {
                        prefs.edit().remove(key).remove(savedNameKey(key)).apply();
                    }
                }
                if (saved == null) {
                    // Telegram downloads attachments into app-private cache/files. That is the
                    // expected source for a new export; an already saved, verified item can be
                    // returned even after Telegram has evicted its cache copy.
                    if (source == null || !source.isFile() || source.length() == 0) throw new IOException();
                    error = R.string.YumiExportFailed;
                    saved = publish(resolver, source, video, item.getMimeType(), item.getFileName(),
                            owner + "|" + dialog + "|" + item.getId(),
                            () -> exportAllowed(item, video, automatic));
                }
                if (saved != null) {
                    prefs.edit().putString(key, saved.toString())
                            .putString(savedNameKey(key), safeDisplayName(item.getFileName())).apply();
                    org.telegram.messenger.yumigram.YumiDiagnostics.record(
                            org.telegram.messenger.yumigram.YumiDiagnostics.Event.MEDIA_EXPORT_SUCCEEDED);
                }
                if (automatic && saved != null) return;
            } catch (IOException | RuntimeException ignored) {
                if (!exportAllowed(item, video, automatic)) error = denialReason(item, video, automatic);
            }
            if (saved == null) {
                org.telegram.messenger.yumigram.YumiDiagnostics.record(exportAllowed(item, video, automatic)
                        ? org.telegram.messenger.yumigram.YumiDiagnostics.Event.MEDIA_EXPORT_FAILED
                        : org.telegram.messenger.yumigram.YumiDiagnostics.Event.MEDIA_EXPORT_DENIED);
            }
            Uri result = saved;
            int status = saved != null ? 0 : error;
            if (callback != null) AndroidUtilities.runOnUIThread(() -> {
                if (isCurrentOwner()) callback.done(result, status);
            });
        });
    }

    /** Returns a prior pre-Android-10 export only when its file is still inside Yumigram's album. */
    public Uri legacyExport(MessageObject item, boolean video) {
        if (item == null || item.currentAccount != account || !isCurrentOwner()) return null;
        String key = savedKey(item);
        String stored = prefs.getString(key, null);
        if (stored == null) return null;
        Uri uri;
        try { uri = Uri.parse(stored); }
        catch (RuntimeException invalid) {
            prefs.edit().remove(key).remove(savedNameKey(key)).apply();
            return null;
        }
        if (!"file".equals(uri.getScheme())) return null;
        File file = uri.getPath() == null ? null : new File(uri.getPath());
        if (file == null || !file.isFile() || file.length() <= 0 || !isLegacyAlbumFile(file, video)) {
            prefs.edit().remove(key).remove(savedNameKey(key)).apply();
            return null;
        }
        return uri;
    }

    public void rememberLegacyExport(MessageObject item, boolean video, Uri uri) {
        if (Build.VERSION.SDK_INT >= 29 || item == null || uri == null || item.currentAccount != account
                || !isCurrentOwner() || !"file".equals(uri.getScheme())) return;
        File file;
        try { file = new File(uri.getPath()); }
        catch (RuntimeException invalid) { return; }
        if (file.isFile() && file.length() > 0 && isLegacyAlbumFile(file, video)) {
            String key = savedKey(item);
            prefs.edit().putString(key, uri.toString())
                    .putString(savedNameKey(key), safeDisplayName(item.getFileName())).apply();
        }
    }

    public boolean beginLegacyExport(MessageObject item) {
        if (Build.VERSION.SDK_INT >= 29 || item == null || item.currentAccount != account || !isCurrentOwner()) return false;
        return legacyExportsInProgress.add(owner + "|" + item.getDialogId() + "|" + item.getId());
    }

    public void finishLegacyExport(MessageObject item) {
        if (item == null || owner == 0) return;
        legacyExportsInProgress.remove(owner + "|" + item.getDialogId() + "|" + item.getId());
    }

    private static String savedKey(MessageObject item) {
        return "saved_" + item.getDialogId() + "_" + item.getId();
    }

    private static String savedNameKey(String key) {
        return key != null && key.startsWith("saved_") ? "name_" + key.substring(6) : "";
    }

    private static String safeDisplayName(String name) {
        if (name == null) return "";
        StringBuilder clean = new StringBuilder();
        int points = 0;
        for (int i = 0; i < name.length() && points < 80;) {
            int codePoint = name.codePointAt(i);
            i += Character.charCount(codePoint);
            if (Character.isISOControl(codePoint) || codePoint == '/' || codePoint == '\\') continue;
            clean.appendCodePoint(codePoint);
            points++;
        }
        return clean.toString().trim();
    }

    private static boolean isLegacyAlbumFile(File file, boolean video) {
        try {
            File root = new File(Environment.getExternalStoragePublicDirectory(
                    video ? Environment.DIRECTORY_MOVIES : Environment.DIRECTORY_PICTURES), "Yumigram");
            String rootPath = root.getCanonicalPath() + File.separator;
            return file.getCanonicalPath().startsWith(rootPath);
        } catch (IOException | RuntimeException ignored) {
            return false;
        }
    }

    private boolean exportAllowed(MessageObject item, boolean video, boolean automatic) {
        return denialReason(item, video, automatic) == 0;
    }

    /** Explains why the current item cannot be exported; zero means it is currently eligible. */
    public int denialReason(MessageObject item, boolean video, boolean automatic) {
        if (!isCurrentOwner() || item == null || item.currentAccount != account) return R.string.YumiExportDenied;
        if (!YumiConfig.isSaveSecretMediaEnabled()) return R.string.YumiExportSettingDisabled;
        if (!type(video)) return R.string.YumiExportTypeDisabled;
        if (item.messageOwner == null || item.isVideo() != video || item.isLivePhoto()
                || !(item.isVideo() || MessageObject.isPhoto(item.messageOwner))) return R.string.YumiExportUnsupported;
        if (DialogObject.isEncryptedDialog(item.getDialogId())) return R.string.YumiExportEncryptedChat;
        if (item.hasRevealedExtendedMedia()) return R.string.YumiExportAlreadyViewed;
        if (item.messageOwner.noforwards || MessagesController.getInstance(account).isPeerNoForwards(item.getDialogId()))
            return R.string.YumiExportChatRestricted;
        if (!allowed(item)) return R.string.YumiExportDenied;
        if (automatic && !chats().contains(Long.toString(item.getDialogId()))) return R.string.YumiExportDenied;
        return 0;
    }

    @android.annotation.TargetApi(29)
    private static Uri publish(ContentResolver resolver, File source, boolean video, String sourceMime,
                               String sourceName, String uniqueKey, BooleanSupplier stillAllowed) throws IOException {
        if (Build.VERSION.SDK_INT < 29) throw new IOException();
        if (!stillAllowed.getAsBoolean()) throw new IOException("Media export permission changed");
        String expectedPrefix = video ? "video/" : "image/";
        String mime = sourceMime == null ? "" : sourceMime.trim().toLowerCase(java.util.Locale.ROOT);
        if (!mime.startsWith(expectedPrefix)) {
            String extension = sourceName == null ? "" : android.webkit.MimeTypeMap.getFileExtensionFromUrl(sourceName);
            String fromName = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.toLowerCase(java.util.Locale.ROOT));
            mime = fromName != null && fromName.startsWith(expectedPrefix) ? fromName : video ? "video/mp4" : "image/jpeg";
        }
        android.webkit.MimeTypeMap mimeTypes = android.webkit.MimeTypeMap.getSingleton();
        String extension = sourceName == null ? "" : android.webkit.MimeTypeMap.getFileExtensionFromUrl(sourceName);
        String nameMime = extension.isEmpty() ? null : mimeTypes.getMimeTypeFromExtension(extension.toLowerCase(java.util.Locale.ROOT));
        if (nameMime == null || !nameMime.equalsIgnoreCase(mime)) extension = mimeTypes.getExtensionFromMimeType(mime);
        if (extension == null || !extension.matches("[A-Za-z0-9]{1,10}")) {
            extension = video ? "mp4" : "jpg";
            mime = video ? "video/mp4" : "image/jpeg";
        }
        Uri collection = video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        String relativePath = (video ? Environment.DIRECTORY_MOVIES : Environment.DIRECTORY_PICTURES) + "/Yumigram";
        String displayName = "Yumi_" + stableName(uniqueKey) + "." + extension.toLowerCase(java.util.Locale.ROOT);
        if (!stillAllowed.getAsBoolean()) throw new IOException("Media export permission changed");
        String sourceDigest = digestFile(source);
        Uri existing = findExisting(resolver, collection, displayName, relativePath, source.length(), sourceDigest);
        if (existing != null) return existing;
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, displayName);
        values.put(MediaStore.MediaColumns.MIME_TYPE, mime);
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath);
        values.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri uri = resolver.insert(collection,values);
        if (uri == null) throw new IOException();
        boolean complete = false;
        try {
            long length = source.length(), copied = 0;
            java.security.MessageDigest copiedDigest = newSha256();
            try (InputStream in = new FileInputStream(source); OutputStream out = resolver.openOutputStream(uri)) {
                if (out == null) throw new IOException();
                byte[] buffer = new byte[65536];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    if (!stillAllowed.getAsBoolean()) throw new IOException("Media export permission changed");
                    out.write(buffer,0,n);
                    copiedDigest.update(buffer, 0, n);
                    copied += n;
                }
            }
            if (copied != length || length == 0 || !sourceDigest.equals(hex(copiedDigest.digest()))) throw new EOFException();
            if (!stillAllowed.getAsBoolean()) throw new IOException("Media export permission changed");
            values.clear();
            values.put(MediaStore.MediaColumns.IS_PENDING,0);
            if (resolver.update(uri,values,null,null) != 1) throw new IOException();
            if (!stillAllowed.getAsBoolean()) throw new IOException("Media export permission changed");
            complete = true;
            return uri;
        } finally {
            if (!complete) resolver.delete(uri,null,null);
        }
    }

    private static Uri findExisting(ContentResolver resolver, Uri collection, String displayName,
                                    String relativePath, long expectedSize, String expectedDigest) {
        ArrayList<Uri> candidates = new ArrayList<>();
        try (Cursor cursor = resolver.query(collection,
                new String[]{MediaStore.MediaColumns._ID, MediaStore.MediaColumns.SIZE,
                        MediaStore.MediaColumns.IS_PENDING},
                MediaStore.MediaColumns.DISPLAY_NAME + "=? AND " + MediaStore.MediaColumns.RELATIVE_PATH + "=?",
                new String[]{displayName, relativePath}, null)) {
            if (cursor == null) return null;
            while (cursor.moveToNext()) {
                Uri candidate = android.content.ContentUris.withAppendedId(collection, cursor.getLong(0));
                if (cursor.getLong(1) == expectedSize && cursor.getInt(2) == 0) candidates.add(candidate);
                // A same-name item with a different size may have been created
                // or edited by the user. Never delete unrelated MediaStore rows
                // while trying to deduplicate Yumigram exports.
            }
        } catch (Exception ignored) {
            return null;
        }
        for (Uri candidate : candidates) {
            try (InputStream input = resolver.openInputStream(candidate)) {
                if (input != null && expectedDigest.equals(digest(input))) return candidate;
            } catch (Exception ignored) {}
        }
        return null;
    }

    private static java.security.MessageDigest newSha256() throws IOException {
        try { return java.security.MessageDigest.getInstance("SHA-256"); }
        catch (java.security.NoSuchAlgorithmException error) { throw new IOException("SHA-256 unavailable", error); }
    }

    private static String digestFile(File file) throws IOException {
        try (InputStream input = new FileInputStream(file)) { return digest(input); }
    }

    private static String digest(InputStream input) throws IOException {
        java.security.MessageDigest digest = newSha256();
        byte[] buffer = new byte[65536];
        int count;
        while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
        return hex(digest.digest());
    }

    private static String hex(byte[] bytes) {
        StringBuilder result = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) result.append(String.format(java.util.Locale.ROOT, "%02x", value & 0xff));
        return result.toString();
    }

    private static boolean isOwnedExport(ContentResolver resolver, Uri uri, boolean video,
                                         String uniqueKey, long expectedSize) {
        Uri collection = video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        String expectedPath = (video ? Environment.DIRECTORY_MOVIES : Environment.DIRECTORY_PICTURES) + "/Yumigram";
        final String expectedPrefix;
        try { expectedPrefix = "Yumi_" + stableName(uniqueKey) + "."; }
        catch (IOException error) { return false; }
        String uriPath = uri.getPath();
        String collectionPath = collection.getPath();
        if (!collection.getAuthority().equals(uri.getAuthority()) || uriPath == null
                || !(uriPath.equals(collectionPath) || uriPath.startsWith(collectionPath + "/"))) return false;
        try (Cursor cursor = resolver.query(uri, new String[]{MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.IS_PENDING},
                null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) return false;
            String name = cursor.getString(0);
            String path = cursor.getString(1);
            return name != null && name.startsWith(expectedPrefix) && path != null && path.equals(expectedPath)
                    && (expectedSize < 0 || cursor.getLong(2) == expectedSize) && cursor.getInt(3) == 0;
        } catch (RuntimeException error) {
            return false;
        }
    }

    private static long[] savedKeyParts(String key) {
        if (key == null || !key.startsWith("saved_")) return null;
        int split = key.lastIndexOf('_');
        if (split <= 6 || split == key.length() - 1) return null;
        try {
            long dialog = Long.parseLong(key.substring(6, split));
            long message = Long.parseLong(key.substring(split + 1));
            return dialog == 0 || message <= 0 ? null : new long[]{dialog, message};
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static String stableName(String value) throws IOException {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(24);
            for (int i = 0; i < 12; i++) hex.append(String.format(java.util.Locale.ROOT, "%02x", digest[i] & 0xff));
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException error) {
            throw new IOException("SHA-256 unavailable", error);
        }
    }
}
