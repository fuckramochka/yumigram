package org.telegram.ui.Components;

import android.app.Activity;
import android.graphics.BitmapFactory;
import android.media.AudioAttributes;
import android.media.MediaPlayer;

import org.telegram.messenger.FileLog;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.yumigram.tiktok.TikTokMedia;
import org.telegram.messenger.yumigram.tiktok.TikTokMediaCache;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.PhotoViewer;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Bridges downloaded TikTok videos & photo carousels directly into Telegram's native PhotoViewer
 * as local synthetic MessageObjects (with full native playback, carousel swipe, zoom, save & optional carousel audio).
 */
public final class TikTokViewerBridge {
    private static MediaPlayer carouselAudioPlayer;

    private TikTokViewerBridge() {}

    public static boolean open(ChatActivity fragment, int account, TikTokMediaCache.DownloadedMedia downloaded,
                               long dialogId, long mergeDialogId, long topicId) {
        if (fragment == null || downloaded == null || downloaded.meta == null) return false;
        Activity activity = fragment.getParentActivity();
        if (activity == null || activity.isFinishing()) return false;

        ArrayList<MessageObject> messages = buildSyntheticMessages(account, downloaded, dialogId);
        if (messages.isEmpty()) return false;

        stopCarouselAudio();
        final boolean playCarouselAudio = downloaded.meta.type == TikTokMedia.Type.PHOTO_CAROUSEL
                && downloaded.musicFile != null && downloaded.musicFile.isFile()
                && YumiConfig.isTikTokCarouselAudioEnabled();

        PhotoViewer viewer = PhotoViewer.getInstance();
        viewer.setParentActivity(fragment);
        final boolean isGroup = messages.size() > 1;
        boolean opened = viewer.openPhoto(messages, 0, 0, 0, 0,
                new PhotoViewer.EmptyPhotoViewerProvider() {
                    @Override public boolean forceAllInGroup() {
                        return isGroup;
                    }
                    @Override public void willHidePhotoViewer() {
                        stopCarouselAudio();
                    }
                });

        if (opened) {
            String handle = downloaded.meta.authorHandle != null && !downloaded.meta.authorHandle.isEmpty()
                    ? "@" + downloaded.meta.authorHandle
                    : (downloaded.meta.authorName != null ? downloaded.meta.authorName : "");
            String header = !handle.isEmpty() ? handle + " · TikTok" : "TikTok";
            viewer.setTitle(header);
            if (playCarouselAudio) {
                startCarouselAudio(downloaded.musicFile);
            }
        }
        return opened;
    }

    private static ArrayList<MessageObject> buildSyntheticMessages(int account,
                                                                   TikTokMediaCache.DownloadedMedia downloaded,
                                                                   long dialogId) {
        ArrayList<MessageObject> result = new ArrayList<>();
        long peerDid = dialogId != 0 ? dialogId : UserConfig.getInstance(account).getClientUserId();
        TLGen_Peer peer = MessagesController.getInstance(account).getPeer(peerDid);
        String caption = downloaded.meta.formattedCaption();
        int now = (int) (System.currentTimeMillis() / 1000L);

        if (downloaded.meta.type == TikTokMedia.Type.VIDEO && downloaded.videoFile != null && downloaded.videoFile.isFile()) {
            TLRPC.TL_message msg = new TLRPC.TL_message();
            msg.id = SharedConfig.getLastLocalId();
            msg.dialog_id = peerDid;
            msg.date = now;
            msg.peer_id = peer;
            msg.from_id = peer;
            msg.message = caption;
            msg.attachPath = downloaded.videoFile.getAbsolutePath();

            TLRPC.TL_messageMediaDocument media = new TLRPC.TL_messageMediaDocument();
            TLRPC.TL_document doc = new TLRPC.TL_document();
            doc.id = Math.abs(downloaded.videoFile.getAbsolutePath().hashCode()) + 1L;
            doc.mime_type = "video/mp4";
            doc.size = downloaded.videoFile.length();
            doc.date = now;

            TLRPC.TL_documentAttributeVideo videoAttr = new TLRPC.TL_documentAttributeVideo();
            videoAttr.w = downloaded.width > 0 ? downloaded.width : 720;
            videoAttr.h = downloaded.height > 0 ? downloaded.height : 1280;
            videoAttr.duration = downloaded.durationSec > 0 ? downloaded.durationSec : 15;
            videoAttr.supports_streaming = true;
            doc.attributes.add(videoAttr);

            TLRPC.TL_documentAttributeFilename nameAttr = new TLRPC.TL_documentAttributeFilename();
            nameAttr.file_name = "tiktok_" + (downloaded.meta.id.isEmpty() ? "video" : downloaded.meta.id) + ".mp4";
            doc.attributes.add(nameAttr);

            media.document = doc;
            msg.media = media;

            MessageObject obj = new MessageObject(account, msg, false, false);
            obj.attachPathExists = true;
            obj.mediaExists = true;
            result.add(obj);
        } else if (downloaded.photoFiles != null && !downloaded.photoFiles.isEmpty()) {
            List<File> files = downloaded.photoFiles;
            long groupedId = files.size() > 1 ? System.currentTimeMillis() : 0L;
            for (int i = 0; i < files.size(); i++) {
                File img = files.get(i);
                if (img == null || !img.isFile()) continue;
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(img.getAbsolutePath(), bounds);
                int w = bounds.outWidth > 0 ? bounds.outWidth : 1080;
                int h = bounds.outHeight > 0 ? bounds.outHeight : 1440;

                TLRPC.TL_message msg = new TLRPC.TL_message();
                msg.id = SharedConfig.getLastLocalId();
                msg.dialog_id = peerDid;
                msg.date = now;
                msg.peer_id = peer;
                msg.from_id = peer;
                msg.grouped_id = groupedId;
                msg.message = (i == 0) ? caption : "";
                msg.attachPath = img.getAbsolutePath();

                TLRPC.TL_messageMediaPhoto media = new TLRPC.TL_messageMediaPhoto();
                TLRPC.TL_photo photo = new TLRPC.TL_photo();
                photo.id = Math.abs(img.getAbsolutePath().hashCode()) + i + 1L;
                photo.date = now;

                TLRPC.TL_photoSize size = new TLRPC.TL_photoSize();
                size.type = "y";
                size.w = w;
                size.h = h;
                size.size = (int) Math.min(Integer.MAX_VALUE, img.length());
                photo.sizes.add(size);

                media.photo = photo;
                msg.media = media;

                MessageObject obj = new MessageObject(account, msg, false, false);
                obj.attachPathExists = true;
                obj.mediaExists = true;
                result.add(obj);
            }
        }
        return result;
    }

    private static synchronized void startCarouselAudio(File mp3File) {
        stopCarouselAudio();
        try {
            // Pause any currently playing Telegram audio so streams don't overlap
            MediaController mc = MediaController.getInstance();
            MessageObject playing = mc.getPlayingMessageObject();
            if (playing != null && !mc.isMessagePaused()) {
                mc.pauseMessage(playing);
            }
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build());
            mp.setDataSource(mp3File.getAbsolutePath());
            mp.setLooping(true);
            mp.setOnPreparedListener(MediaPlayer::start);
            mp.setOnErrorListener((player, what, extra) -> {
                stopCarouselAudio();
                return true;
            });
            mp.prepareAsync();
            carouselAudioPlayer = mp;
        } catch (Exception e) {
            FileLog.e("TikTok carousel audio playback failed", e);
            stopCarouselAudio();
        }
    }

    public static synchronized void stopCarouselAudio() {
        if (carouselAudioPlayer != null) {
            try {
                if (carouselAudioPlayer.isPlaying()) carouselAudioPlayer.stop();
                carouselAudioPlayer.release();
            } catch (Exception ignored) {}
            carouselAudioPlayer = null;
        }
    }
}
