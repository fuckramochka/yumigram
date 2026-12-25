package org.telegram.messenger;

import java.util.ArrayList;

/** Display aggregate gallery albums first, preserving the load order within each group. */
public final class GalleryAlbumOrder {
    private GalleryAlbumOrder() {}

    public static ArrayList<MediaController.AlbumEntry> forDropdown(ArrayList<MediaController.AlbumEntry> albums) {
        // MediaController publishes each newly created, non-null album object once.
        // The old comparator looked up each object's original index for every same-group pair.
        ArrayList<MediaController.AlbumEntry> ordered = new ArrayList<>(albums.size());
        for (MediaController.AlbumEntry album : albums) {
            if (album.bucketId == 0) {
                ordered.add(album);
            }
        }
        for (MediaController.AlbumEntry album : albums) {
            if (album.bucketId != 0) {
                ordered.add(album);
            }
        }
        return ordered;
    }
}
