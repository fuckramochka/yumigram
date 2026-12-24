package org.telegram.ui.Cells;

import static org.junit.Assert.assertEquals;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

/** Synthetic pixels, no profile/account data or network. */
@RunWith(AndroidJUnit4.class)
public class ProfileV2DividerRenderTest {
    @Test
    public void highDensitySeparatorFillsBottomBandWithoutMutatingThemePaint() {
        Bitmap pixels = Bitmap.createBitmap(32, 12, Bitmap.Config.ARGB_8888);
        try {
            Paint ink = new Paint();
            ink.setColor(0x66FFFFFF);
            ink.setStrokeWidth(1f);
            ink.setStyle(Paint.Style.STROKE);
            Paint owned = new Paint();
            ProfileV2CardDivider.draw(new Canvas(pixels), owned, ink, 4, 28, 12, 4f);
            assertEquals(0x66FFFFFF, pixels.getPixel(16, 11));
            assertEquals(0x66FFFFFF, pixels.getPixel(16, 10));
            assertEquals(Color.TRANSPARENT, pixels.getPixel(16, 8));
            assertEquals(Color.TRANSPARENT, pixels.getPixel(3, 11));
            assertEquals(Color.TRANSPARENT, pixels.getPixel(28, 11));
            assertEquals(Paint.Style.STROKE, ink.getStyle());
            assertEquals(1f, ink.getStrokeWidth(), 0f);
            assertEquals(0x66FFFFFF, ink.getColor());
        } finally {
            pixels.recycle();
        }
    }
}
