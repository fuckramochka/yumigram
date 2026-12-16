package org.telegram.messenger.yumigram.tiktok;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Resolved TikTok post metadata representing either a video or a multi-photo carousel. */
public final class TikTokMedia {
    public enum Type {
        VIDEO,
        PHOTO_CAROUSEL
    }

    public final Type type;
    public final String id;
    public final String originalUrl;
    public final String authorHandle;
    public final String authorName;
    public final String title;
    public final String videoUrl;
    public final String hdVideoUrl;
    public final String coverUrl;
    public final int durationSec;
    public final int width;
    public final int height;
    public final List<String> imageUrls;
    public final String musicUrl;

    public TikTokMedia(
            Type type,
            String id,
            String originalUrl,
            String authorHandle,
            String authorName,
            String title,
            String videoUrl,
            String hdVideoUrl,
            String coverUrl,
            int durationSec,
            int width,
            int height,
            List<String> imageUrls,
            String musicUrl) {
        this.type = type;
        this.id = id == null ? "" : id;
        this.originalUrl = originalUrl == null ? "" : originalUrl;
        this.authorHandle = authorHandle == null ? "" : authorHandle;
        this.authorName = authorName == null ? "" : authorName;
        this.title = title == null ? "" : title;
        this.videoUrl = videoUrl == null ? "" : videoUrl;
        this.hdVideoUrl = hdVideoUrl == null ? "" : hdVideoUrl;
        this.coverUrl = coverUrl == null ? "" : coverUrl;
        this.durationSec = Math.max(0, durationSec);
        this.width = Math.max(0, width);
        this.height = Math.max(0, height);
        this.imageUrls = imageUrls == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(imageUrls));
        this.musicUrl = musicUrl == null ? "" : musicUrl;
    }

    public String bestVideoUrl() {
        return !hdVideoUrl.isEmpty() ? hdVideoUrl : videoUrl;
    }

    public String formattedCaption() {
        StringBuilder sb = new StringBuilder();
        if (!authorHandle.isEmpty()) {
            sb.append(authorHandle.startsWith("@") ? authorHandle : ("@" + authorHandle));
        } else if (!authorName.isEmpty()) {
            sb.append(authorName);
        }
        if (!title.isEmpty()) {
            if (sb.length() > 0) sb.append(" — ");
            sb.append(title);
        }
        String res = sb.toString().trim();
        return res.length() > 900 ? res.substring(0, 897) + "…" : res;
    }
}
