package org.telegram.ui.Components.Paint;

import android.graphics.RectF;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DispatchQueue;
import org.telegram.messenger.FileLog;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

public class Slice {
    private final RectF bounds;
    private final int texture;
    private File file;

    public Slice(final ByteBuffer data, int tex, RectF rect, DispatchQueue queue) {
        bounds = rect;
        texture = tex;

        try {
            File outputDir = ApplicationLoader.applicationContext.getCacheDir();
            file = File.createTempFile("paint", ".bin", outputDir);
        } catch (Exception e) {
            FileLog.e(e);
        }

        if (file == null)
            return;

        storeData(data);
    }

    public void cleanResources() {
        if (file != null) {
            file.delete();
            file = null;
        }
    }

    private void storeData(ByteBuffer data) {
        try {
            final byte[] input = data.array();
            try (FileOutputStream fos = new FileOutputStream(file)) {
                final Deflater deflater = new Deflater(Deflater.BEST_SPEED, true);
                try {
                    deflater.setInput(input, data.arrayOffset(), data.remaining());
                    deflater.finish();

                    byte[] buf = new byte[1024];
                    while (!deflater.finished()) {
                        int byteCount = deflater.deflate(buf);
                        fos.write(buf, 0, byteCount);
                    }
                } finally {
                    deflater.end();
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    public ByteBuffer getData() {
        try (FileInputStream fin = new FileInputStream(file);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] input = new byte[1024];
            byte[] output = new byte[1024];
            Inflater inflater = new Inflater(true);
            try {
                while (!inflater.finished()) {
                    if (inflater.needsInput()) {
                        int numRead = fin.read(input);
                        if (numRead == -1) {
                            throw new EOFException("Incomplete paint slice");
                        }
                        if (numRead == 0) {
                            throw new IOException("No progress reading paint slice");
                        }
                        inflater.setInput(input, 0, numRead);
                    }

                    // Drain pending output even if the last input byte has already been consumed.
                    while (!inflater.finished()) {
                        long bytesRead = inflater.getBytesRead();
                        int numDecompressed = inflater.inflate(output, 0, output.length);
                        if (numDecompressed > 0) {
                            bos.write(output, 0, numDecompressed);
                        } else if (!inflater.finished()) {
                            if (inflater.needsDictionary()) {
                                throw new DataFormatException("Unexpected paint slice dictionary");
                            }
                            if (inflater.needsInput()) {
                                break;
                            }
                            if (inflater.getBytesRead() == bytesRead) {
                                throw new DataFormatException("No progress inflating paint slice");
                            }
                        }
                    }
                }
                return ByteBuffer.wrap(bos.toByteArray(), 0, bos.size());
            } finally {
                inflater.end();
            }
        } catch (Exception e) {
            FileLog.e(e);
        }

        return null;
    }

    public int getX() {
        return (int) bounds.left;
    }

    public int getY() {
        return (int) bounds.top;
    }

    public int getWidth() {
        return (int) bounds.width();
    }

    public int getHeight() {
        return (int) bounds.height();
    }

    public RectF getBounds() {
        return new RectF(bounds);
    }

    public int getTexture() {
        return texture;
    }
}
