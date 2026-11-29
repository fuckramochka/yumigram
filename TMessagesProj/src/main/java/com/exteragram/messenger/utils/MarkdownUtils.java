package com.exteragram.messenger.utils;

import org.telegram.tgnet.tl.TL_iv;

import java.util.List;

/** Converts source text to Telegram's preformatted article blocks for the plugin viewer. */
public final class MarkdownUtils {
    private MarkdownUtils() {
    }

    public static void appendPreformattedBlocks(List<TL_iv.PageBlock> blocks, String text,
                                                 String language, int maxTextLength) {
        String source = text == null ? "" : text;
        int blockLength = Math.max(1, maxTextLength);
        if (source.isEmpty()) {
            blocks.add(block("", language));
            return;
        }
        int start = 0;
        while (start < source.length()) {
            int end = Math.min(source.length(), start + blockLength);
            if (end < source.length()) {
                int newline = source.lastIndexOf('\n', end - 1);
                if (newline > start) {
                    end = newline + 1;
                }
            }
            blocks.add(block(source.substring(start, end), language));
            start = end;
        }
    }

    private static TL_iv.pageBlockPreformatted block(String text, String language) {
        TL_iv.pageBlockPreformatted block = new TL_iv.pageBlockPreformatted();
        TL_iv.textPlain richText = new TL_iv.textPlain();
        richText.text = text;
        block.text = richText;
        block.language = language == null ? "" : language;
        return block;
    }
}
