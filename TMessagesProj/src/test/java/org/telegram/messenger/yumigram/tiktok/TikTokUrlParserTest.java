package org.telegram.messenger.yumigram.tiktok;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class TikTokUrlParserTest {

    @Test public void validatesAllowlistedHostsOnly() {
        assertTrue(TikTokUrlParser.isAllowedHost("tiktok.com"));
        assertTrue(TikTokUrlParser.isAllowedHost("www.tiktok.com"));
        assertTrue(TikTokUrlParser.isAllowedHost("m.tiktok.com"));
        assertTrue(TikTokUrlParser.isAllowedHost("vm.tiktok.com"));
        assertTrue(TikTokUrlParser.isAllowedHost("vt.tiktok.com"));
        assertTrue(TikTokUrlParser.isAllowedHost("WWW.TIKTOK.COM"));

        assertFalse(TikTokUrlParser.isAllowedHost("evil-tiktok.com"));
        assertFalse(TikTokUrlParser.isAllowedHost("tiktok.com.evil.org"));
        assertFalse(TikTokUrlParser.isAllowedHost("not-tiktok.net"));
        assertFalse(TikTokUrlParser.isAllowedHost(""));
        assertFalse(TikTokUrlParser.isAllowedHost(null));
    }

    @Test public void recognizesVideoPhotoAndShortMediaUrls() {
        assertTrue(TikTokUrlParser.isMediaUrl("https://www.tiktok.com/@creator/video/7345678901234567890"));
        assertTrue(TikTokUrlParser.isMediaUrl("https://www.tiktok.com/@creator/photo/7345678901234567890?is_from_webapp=1"));
        assertTrue(TikTokUrlParser.isMediaUrl("https://vm.tiktok.com/ZM6AbCdEf/"));
        assertTrue(TikTokUrlParser.isMediaUrl("https://vt.tiktok.com/ZSN123456/"));
        assertTrue(TikTokUrlParser.isMediaUrl("https://www.tiktok.com/t/ZTR9abcDE/"));
        assertTrue(TikTokUrlParser.isMediaUrl("https://m.tiktok.com/v/7345678901234567890.html"));

        // Non-media TikTok URLs must NOT be intercepted
        assertFalse(TikTokUrlParser.isMediaUrl("https://www.tiktok.com/@creator"));
        assertFalse(TikTokUrlParser.isMediaUrl("https://www.tiktok.com/explore"));
        assertFalse(TikTokUrlParser.isMediaUrl("https://www.tiktok.com/discover/cats"));
        assertFalse(TikTokUrlParser.isMediaUrl("https://www.tiktok.com/"));
        assertFalse(TikTokUrlParser.isMediaUrl("https://youtube.com/watch?v=abc"));
        assertFalse(TikTokUrlParser.isMediaUrl("javascript:alert(1)"));
    }

    @Test public void extractsLinkAndPreservesRemainingCaption() {
        TikTokUrlParser.Extraction ex = TikTokUrlParser.extractFromText(
                "Подивись це відео https://vm.tiktok.com/ZM6AbCdEf/ хаха");
        assertNotNull(ex);
        assertEquals("https://vm.tiktok.com/ZM6AbCdEf/", ex.url);
        assertEquals("Подивись це відео хаха", ex.remainingText);

        TikTokUrlParser.Extraction bare = TikTokUrlParser.extractFromText(
                "https://www.tiktok.com/@u/photo/1234567890123456789.");
        assertNotNull(bare);
        assertEquals("https://www.tiktok.com/@u/photo/1234567890123456789", bare.url);
        assertEquals("", bare.remainingText);

        assertNull(TikTokUrlParser.extractFromText("Check https://www.tiktok.com/@onlyprofile"));
        assertNull(TikTokUrlParser.extractFromText("plain message without links"));
    }

    @Test public void normalizesCacheKeyStrippingTrackingParams() {
        String a = TikTokUrlParser.cacheKey("https://www.tiktok.com/@user/video/1234567890?sender_device=pc&is_from_webapp=1");
        String b = TikTokUrlParser.cacheKey("https://tiktok.com/@user/video/1234567890/");
        assertEquals(a, b);
    }

    @Test public void chunksPhotoCarouselsByTelegramAlbumLimit() {
        assertTrue(TikTokUrlParser.chunkForTelegramAlbums(Collections.emptyList(), 10).isEmpty());

        List<Integer> one = Collections.singletonList(1);
        List<List<Integer>> c1 = TikTokUrlParser.chunkForTelegramAlbums(one, 10);
        assertEquals(1, c1.size());
        assertEquals(one, c1.get(0));

        List<Integer> exact10 = Arrays.asList(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
        List<List<Integer>> c10 = TikTokUrlParser.chunkForTelegramAlbums(exact10, 10);
        assertEquals(1, c10.size());
        assertEquals(10, c10.get(0).size());

        List<Integer> twentyFive = new ArrayList<>();
        for (int i = 0; i < 25; i++) twentyFive.add(i);
        List<List<Integer>> c25 = TikTokUrlParser.chunkForTelegramAlbums(twentyFive, 10);
        assertEquals(3, c25.size());
        assertEquals(10, c25.get(0).size());
        assertEquals(10, c25.get(1).size());
        assertEquals(5, c25.get(2).size());
    }
}
