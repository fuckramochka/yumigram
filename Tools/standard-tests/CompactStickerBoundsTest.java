import org.telegram.messenger.yumigram.style.StickerDisplayBounds;

public final class CompactStickerBoundsTest {
    public static void main(String[] args) {
        check(150, 200, true, true);  // Phone.
        check(270, 360, true, true);  // Tablet.
        check(1, 1, true, true);
        check(0, 0, true, true);
        check(200, 200, false, true); // Default density / Standard.
        check(200, 200, true, false); // Emoji, dice, previews never shrink.
        check(200, 200, false, false);
        System.out.println("Compact stickers: seven positive/negative bounds cases passed");
    }

    private static void check(int expected, int side, boolean compact, boolean sticker) {
        if (StickerDisplayBounds.maxSide(side, compact, sticker) != expected) {
            throw new AssertionError("Unexpected compact sticker bounds: " + side);
        }
    }
}
