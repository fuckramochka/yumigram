package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.ui.Components.ProfileMetaballView.profileBlurQueue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RecordingCanvas;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;

import androidx.annotation.RequiresApi;
import androidx.viewpager.widget.ViewPager;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ProfileActivity;

public class ProfileGalleryBlurView extends View {

    private volatile boolean usingRenderNode = Build.VERSION.SDK_INT >= 31;
    private final Object lock = new Object();

    // The software capture and native blur share precisely one ownership
    // lock. Published bitmaps are immutable: a hardware display list can
    // retain a shader after Java Canvas.drawRect returns, so drop its Java
    // references rather than manually recycling/mutating a displayed bitmap.
    private final SoftwareFrame[] nextFrame = new SoftwareFrame[3];
    private final SoftwareFrame[] currentFrame = new SoftwareFrame[3];
    private long frameGeneration;
    private BlurBatch activeBlur;

    private static final class SoftwareFrame {
        final Bitmap bitmap;
        final Canvas canvas;
        boolean busy, ready, retired, published;

        SoftwareFrame(int width, int height) {
            bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            canvas = new Canvas(bitmap);
        }

        boolean matches(int width, int height) {
            return !retired && !published && bitmap.getWidth() == width && bitmap.getHeight() == height;
        }

        boolean acquire(boolean requireReady) {
            if (retired || published || busy || (requireReady && !ready)) return false;
            busy = true;
            return true;
        }

        void retire() {
            retired = true;
            ready = false;
            recycleIfUnused();
        }

        void release() {
            busy = false;
            recycleIfUnused();
        }

        private void recycleIfUnused() {
            if (retired && !busy && !published && !bitmap.isRecycled()) bitmap.recycle();
        }
    }

    private final class BlurBatch implements Runnable {
        final long generation;
        BlurBatch(long generation) { this.generation = generation; }
        @Override public void run() { doBlur(this); }
    }

    private final Paint[] paints = new Paint[]{
            new Paint(),
            new Paint(),
    };

    private ProfileGalleryView view;
    public int actionSize;
    public int size;

    private final Runnable invalidateTask = this::updateContent;

    private int currentPosition = -1;
    private int offset;

    private int frameWidth, frameHeight;
    private boolean loopInvalidate = false;

    private boolean sizeChanged = false;
    private boolean needNewFrame = false;

    private RenderNode blurNode;

    private final SizeNotifierFrameLayout.IViewWithInvalidateCallback[] listeners =
            new SizeNotifierFrameLayout.IViewWithInvalidateCallback[3];

    private final AnimatedFloat alpha = new AnimatedFloat(this, 0, 350, CubicBezierInterpolator.DEFAULT);

    private final ViewPager.OnPageChangeListener listener = new ViewPager.OnPageChangeListener() {
        @Override
        public void onPageScrolled(int position, float positionOffset, int positionOffsetPixels) {
            if (!usingRenderNode) {
                if (position != currentPosition) {
                    synchronized (lock) {
                        ++frameGeneration;
                        if (Math.abs(position - currentPosition) != 1) clearSoftwareFrames();
                    }
                }
                if (Math.abs(position - currentPosition) == 1) {
                    if (position > currentPosition) {
                        swap(0, 1, 1);
                    } else if (position < currentPosition) {
                        swap(1, 0, 0);
                        swap(2, 0, -1);
                    }
                }
            }
            int oldPosition = currentPosition;
            int oldOffset = offset;

            currentPosition = position;
            offset = positionOffsetPixels;

            if (oldPosition != currentPosition || oldOffset != offset) {
                updateContent();
            }
        }

        @Override
        public void onPageSelected(int position) {
        }

        @Override
        public void onPageScrollStateChanged(int state) {

        }
    };

    public ProfileGalleryBlurView(Context context) {
        super(context);
        alpha.set(1f, true);

        usingRenderNode &= SharedConfig.useNewBlur;
        if (usingRenderNode) {
            setLayerType(View.LAYER_TYPE_HARDWARE, null);
            return;
        }

        setLayerType(View.LAYER_TYPE_SOFTWARE, paints[0]);
        setLayerType(View.LAYER_TYPE_SOFTWARE, paints[1]);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), size + actionSize);
    }

    public void restartAlpha() {
        if (usingRenderNode) {
            alpha.set(0f, true);
            invalidate();
        }
    }

    public boolean isUsingRenderNode() {
        return usingRenderNode;
    }

    private void swap(int from, int to, int clear) {
        synchronized (lock) {
            SoftwareFrame temp = nextFrame[from];
            nextFrame[from] = nextFrame[to];
            nextFrame[to] = temp;

            temp = currentFrame[from];
            currentFrame[from] = currentFrame[to];
            currentFrame[to] = temp;

            if (from == 2) {
                if (currentFrame[to] != null) applyShader(currentFrame[to].bitmap, to);
                else paints[to].setShader(null);
            } else {
                Paint tempPaint = paints[from];
                paints[from] = paints[to];
                paints[to] = tempPaint;
            }

            if (clear != -1) {
                paints[clear].setShader(null);
                currentFrame[clear] = null;
                retireInput(clear);
            }
        }
    }

    // All helpers modifying frame slots/ownership are called under lock.
    private void retireInput(int index) {
        SoftwareFrame frame = nextFrame[index];
        nextFrame[index] = null;
        if (frame != null) frame.retire();
    }

    private void clearSoftwareFrames() {
        paints[0].setShader(null);
        paints[1].setShader(null);
        for (int i = 0; i < nextFrame.length; i++) {
            retireInput(i);
            currentFrame[i] = null;
        }
    }

    private void updateContent() {
        needNewFrame = true;
        postInvalidateOnAnimation();
    }

    public void notifyUpdateSize() {
        sizeChanged = true;
        postInvalidateOnAnimation();
    }

    public void setSize(int size) {
        if (this.actionSize != size) {
            invalidate();
        }
        this.actionSize = size;
        this.size = (int) (dp(64) * 1.5f);
    }

    public void setView(ProfileGalleryView view) {
        destroy();
        this.view = view;
        currentPosition = view.getCurrentItem();
        offset = 0;
        view.addOnPageChangeListener(listener);
    }

    public void destroy() {
        if (view != null) {
            view.removeOnPageChangeListener(listener);
            view = null;
        }
        final BlurBatch oldBatch;
        synchronized (lock) {
            ++frameGeneration;
            oldBatch = activeBlur;
            activeBlur = null;
            clearSoftwareFrames();
        }
        if (oldBatch != null) profileBlurQueue.cancelRunnable(oldBatch);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && blurNode != null) {
            blurNode.discardDisplayList();
            blurNode = null;
        }
        for (int i = 0; i < listeners.length; i++) {
            if (listeners[i] != null) {
                listeners[i].listenInvalidate(null);
                listeners[i] = null;
            }
        }
        frameWidth = frameHeight = 0;
        loopInvalidate = sizeChanged = needNewFrame = false;
    }

    private boolean batchCurrent(BlurBatch batch) {
        return activeBlur == batch && frameGeneration == batch.generation && !usingRenderNode;
    }

    private void scheduleBlur() {
        final BlurBatch batch;
        synchronized (lock) {
            if (activeBlur != null || !canCaptureSoftware(view) || usingRenderNode) return;
            boolean ready = false;
            for (SoftwareFrame frame : nextFrame) {
                if (frame != null && frame.ready && !frame.busy && !frame.retired) {
                    ready = true;
                    break;
                }
            }
            if (!ready) return;
            batch = new BlurBatch(frameGeneration);
            activeBlur = batch;
        }
        boolean posted = false;
        try {
            posted = profileBlurQueue.postRunnable(batch);
        } catch (RuntimeException error) {
            FileLog.e(error);
        } finally {
            if (!posted) {
                synchronized (lock) {
                    if (activeBlur == batch) activeBlur = null;
                }
            }
        }
    }

    private SoftwareFrame acquireBlurFrame(BlurBatch batch, int index) {
        synchronized (lock) {
            if (!batchCurrent(batch)) return null;
            SoftwareFrame frame = nextFrame[index];
            return frame != null && frame.acquire(true) ? frame : null;
        }
    }

    private void discardAcquiredFrame(SoftwareFrame frame) {
        // A page swap may have moved the exact old input; don't use a
        // default index or let already-blurred/stale input survive.
        for (int i = 0; i < nextFrame.length; i++) {
            if (nextFrame[i] == frame) nextFrame[i] = null;
        }
        frame.retire();
    }

    private boolean finishBlurFrame(BlurBatch batch, int index, SoftwareFrame frame, boolean success) {
        synchronized (lock) {
            boolean published = success && batchCurrent(batch) && nextFrame[index] == frame && !frame.retired;
            try {
                if (!published) {
                    discardAcquiredFrame(frame);
                    return false;
                }
                // Prepare before changing any published slot. A failed shader
                // construction must leave the preceding visible frame intact.
                Shader prepared = index < paints.length ? createFrameShader(frame.bitmap) : null;
                // Transfer the private native blur result to immutable display
                // ownership. Never draw into or recycle this bitmap again.
                nextFrame[index] = null;
                frame.published = true;
                currentFrame[index] = frame;
                if (index < paints.length) paints[index].setShader(prepared);
                return true;
            } catch (RuntimeException | Error failure) {
                if (!frame.published) {
                    discardAcquiredFrame(frame);
                } else {
                    // If installing a prepared shader itself fails, the
                    // renderer may already own it. Drop, never recycle it.
                    currentFrame[index] = null;
                    if (index < paints.length) paints[index].setShader(null);
                }
                throw failure;
            } finally {
                frame.release();
            }
        }
    }

    private void doBlur(BlurBatch batch) {
        boolean invalidateNeeded = false;
        boolean failed = false;
        try {
            for (int i = 0; i < nextFrame.length; i++) {
                SoftwareFrame frame = acquireBlurFrame(batch, i);
                if (frame == null) continue;
                boolean success = false;
                try {
                    Bitmap bitmap = frame.bitmap;
                    // The frame is exclusively acquired; cancellation only
                    // retires it, and cannot recycle during this native read.
                    Utilities.stackBlurBitmap(bitmap, Math.max(10, bitmap.getWidth() / 180));
                    success = true;
                } finally {
                    invalidateNeeded |= finishBlurFrame(batch, i, frame, success);
                }
            }
        } catch (RuntimeException error) {
            failed = true;
            FileLog.e(error);
        } finally {
            final boolean published = invalidateNeeded;
            final boolean stoppedOnError = failed;
            AndroidUtilities.runOnUIThread(() -> finishBlurBatch(batch, published, stoppedOnError));
        }
    }

    private void finishBlurBatch(BlurBatch batch, boolean published, boolean failed) {
        synchronized (lock) {
            if (activeBlur != batch) return;
            activeBlur = null;
        }
        if (!canCaptureSoftware(view) || usingRenderNode) return;
        if (published) postInvalidateOnAnimation();
        if (failed) return; // retry only on a later actual draw/invalidation
        if (loopInvalidate || needNewFrame || sizeChanged) captureNextFrame();
        scheduleBlur(); // A capture may have become ready during the worker pass.
    }

    private static boolean canCaptureSoftware(ProfileGalleryView gallery) {
        return gallery != null && gallery.isAttachedToWindow() && gallery.getWindowVisibility() == View.VISIBLE
                && gallery.getVisibility() != View.GONE && !gallery.isZooming();
    }

    private boolean captureNextFrame() {
        final ProfileGalleryView gallery = view;
        if (!canCaptureSoftware(gallery)) return false;

        int w = (int) (gallery.getMeasuredWidth() / 6.0f);
        int h = (int) (size / 6.0f);
        if (w <= 0 || h <= 0) return false;

        int checkCount = sizeChanged && !needNewFrame ? 1 : nextFrame.length;
        needNewFrame = sizeChanged = false;
        synchronized (lock) {
            if (frameWidth != w || frameHeight != h) {
                ++frameGeneration;
                clearSoftwareFrames();
                frameWidth = w;
                frameHeight = h;
                checkCount = nextFrame.length;
            }
        }
        for (int i = 0; i < checkCount; i++) {
            if (listeners[i] != null) listeners[i].listenInvalidate(null);
            synchronized (lock) {
                SoftwareFrame frame = nextFrame[i];
                if (frame == null || !frame.matches(w, h)) {
                    retireInput(i);
                    frame = nextFrame[i] = new SoftwareFrame(w, h);
                }
                if (frame.busy) {
                    if (checkCount == 1) sizeChanged = true;
                    else needNewFrame = true;
                }
            }
        }

        final View v1 = gallery.getItemViewAt(currentPosition);
        drawView(gallery, v1, 0);
        if (view != gallery) return false;
        if (checkCount == 1) {
            if (listeners[0] != null) listeners[0].listenInvalidate(invalidateTask);
            return !sizeChanged;
        }

        final View v2 = gallery.getItemViewAt(currentPosition + 1);
        drawView(gallery, v2, 1);
        if (view != gallery) return false;
        if (offset == 0) drawView(gallery, gallery.getItemViewAt(currentPosition - 1), 2);
        if (view != gallery) return false;

        for (int i = 0; i < listeners.length; i++) {
            if (listeners[i] != null) listeners[i].listenInvalidate(invalidateTask);
        }

        loopInvalidate = (v1 != null && listeners[0] == null) ||
                (offset != 0 && v2 != null && listeners[1] == null);
        return true;
    }

    private void drawView(ProfileGalleryView gallery, View drawingView, int index) {
        final SoftwareFrame frame;
        final long generation;
        synchronized (lock) {
            if (view != gallery) return;
            SoftwareFrame candidate = nextFrame[index];
            frame = drawingView != null && candidate != null && candidate.acquire(false) ? candidate : null;
            if (drawingView != null && frame == null) needNewFrame = true;
            generation = frameGeneration;
        }
        if (frame != null) {
            boolean success = false;
            Canvas canvas = frame.canvas;
            int save = -1;
            try {
                save = canvas.save();
                frame.bitmap.eraseColor(Color.TRANSPARENT);
                canvas.scale(1.0f / 6.0f, 1.0f / 6.0f);
                canvas.translate(0, size - drawingView.getMeasuredHeight());
                drawingView.draw(canvas);
                success = true;
            } finally {
                boolean restored = false;
                try {
                    if (save >= 0) {
                        canvas.restoreToCount(save);
                        restored = true;
                    }
                } finally {
                    synchronized (lock) {
                        frame.ready = success && restored && generation == frameGeneration
                                && nextFrame[index] == frame && !frame.retired;
                        frame.release();
                    }
                }
            }
        }
        if (view != gallery) return;
        if (index == 0 || (offset != 0 && index == 1)) {
            listeners[index] = drawingView instanceof SizeNotifierFrameLayout.IViewWithInvalidateCallback
                    ? (SizeNotifierFrameLayout.IViewWithInvalidateCallback) drawingView : null;
        }
    }

    private void applyShader(Bitmap bitmap, int i) {
        if (i >= paints.length) return;
        paints[i].setShader(createFrameShader(bitmap));
    }

    private Shader createFrameShader(Bitmap bitmap) {
        if (bitmap == null || bitmap.isRecycled()) return null;
        LinearGradient alphaGradient = new LinearGradient(
                0, 0, 0, size / 6f,
                new int[]{Color.TRANSPARENT, Color.WHITE},
                new float[]{0f, AndroidUtilities.dpf2(56) / size},
                Shader.TileMode.CLAMP
        );
        BitmapShader bitmapShader = new BitmapShader(
                bitmap,
                Shader.TileMode.MIRROR,
                Shader.TileMode.MIRROR
        );
        return new ComposeShader(bitmapShader, alphaGradient, PorterDuff.Mode.DST_IN);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final ProfileGalleryView gallery = view;
        if (gallery != null) draw(canvas, null, gallery.getMeasuredWidth(), gallery.getMeasuredHeight(), false, 0f, 1f);
    }

    public void draw(Canvas canvas, ProfileActivity.AvatarImageView avatarImageView, float width, float height, boolean translate, float fraction, float alpha) {
        if (view == null || !view.isAttachedToWindow() || view.getVisibility() == GONE) {
            return;
        }

        if (usingRenderNode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (canvas.isHardwareAccelerated()) {
                if (avatarImageView == null && getVisibility() == View.VISIBLE && getAlpha() > 0f) {
                    drawRenderNode(canvas, width);
                } else if (avatarImageView != null) {
                    drawOpeningRenderNode(avatarImageView, canvas, width, height, fraction, alpha);
                }
                return;
            } else if (avatarImageView == null && !AndroidUtilities.makingGlobalBlurBitmap) {
                usingRenderNode = false;
                setLayerType(View.LAYER_TYPE_SOFTWARE, paints[0]);
                setLayerType(View.LAYER_TYPE_SOFTWARE, paints[1]);
            } else {
                return;
            }
        }
        final boolean shouldCapture;
        synchronized (lock) {
            shouldCapture = needNewFrame || sizeChanged || loopInvalidate
                    || (paints[0].getShader() == null && paints[1].getShader() == null && activeBlur == null);
        }
        if (shouldCapture && captureNextFrame()) scheduleBlur();

        synchronized (lock) {
            if (frameWidth <= 0 || (paints[0].getShader() == null && paints[1].getShader() == null)) return;
            float scale = width / frameWidth;
            if (translate) {
                canvas.translate(0f, -scale * frameHeight);
            }
            canvas.scale(scale, scale);
            float hAction = actionSize / scale;

            if (paints[0].getShader() != null) {
                canvas.save();
                canvas.translate(-offset / scale, 0f);

                canvas.save();
                canvas.scale(1f, 2f, 0, frameHeight);
                canvas.drawRect(0, frameHeight, frameWidth, frameHeight + hAction, paints[0]);
                canvas.restore();

                paints[0].setAlpha((int) (0xFF * alpha));
                canvas.drawRect(0, frameHeight * fraction, frameWidth, frameHeight, paints[0]);
                paints[0].setAlpha(0xFF);
                canvas.restore();
            }

            if (offset != 0 && paints[1].getShader() != null) {
                canvas.save();
                canvas.translate((-offset + width) / scale, 0f);

                canvas.save();
                canvas.scale(1f, 2f, 0, frameHeight);
                canvas.drawRect(0, frameHeight, frameWidth, frameHeight + hAction, paints[1]);
                canvas.restore();

                paints[1].setAlpha((int) (0xFF * alpha));
                canvas.drawRect(0, frameHeight * fraction, frameWidth, frameHeight, paints[1]);
                paints[1].setAlpha(0xFF);
                canvas.restore();
            }
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.S)
    private void initRenderNode() {
        if (blurNode == null) {
            float scale = getRenderNodeScale();
            blurNode = new RenderNode("profileBlurNode");
            LinearGradient renderNodeAlphaGradient = new LinearGradient(
                    0, 0, 0, size / scale,
                    new int[]{Color.TRANSPARENT, Color.WHITE},
                    new float[]{0f, AndroidUtilities.dpf2(56) / size},
                    Shader.TileMode.CLAMP
            );

            float r = getBlurRadius();
            blurNode.setRenderEffect(RenderEffect.createBlendModeEffect(
                    RenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP),
                    RenderEffect.createShaderEffect(renderNodeAlphaGradient),
                    BlendMode.DST_IN
            ));
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.S)
    public void drawRenderNode(Canvas canvas, float width) {
        initRenderNode();

        if (listeners[0] != null) listeners[0].listenInvalidate(null);
        if (listeners[1] != null) listeners[1].listenInvalidate(null);

        float scale = getRenderNodeScale();
        blurNode.setPosition(0, 0, (int) Math.ceil(width / scale), (int) Math.ceil((size + actionSize) / scale));
        RecordingCanvas recordingCanvas = blurNode.beginRecording();
        recordingCanvas.scale(1f / scale, 1f / scale);

        recordingCanvas.save();
        recordingCanvas.translate(-offset, 0);
        drawViewWithRenderNode(recordingCanvas, 0);
        recordingCanvas.restore();

        if (offset != 0) {
            recordingCanvas.save();
            recordingCanvas.translate(-offset + width, 0f);
            drawViewWithRenderNode(recordingCanvas, 1);
            recordingCanvas.restore();
        }

        blurNode.endRecording();
        blurNode.setAlpha(alpha.set(1f));

        canvas.save();
        canvas.scale(scale, scale);
        canvas.drawRenderNode(blurNode);
        canvas.restore();
    }

    private void drawViewWithRenderNode(Canvas recordingCanvas, int index) {
        View drawingView = view.getItemViewAt(currentPosition + index);

        if (drawingView != null) {
            int h = drawingView.getMeasuredHeight();
            recordingCanvas.save();
            recordingCanvas.translate(0, size - h);
            drawingView.draw(recordingCanvas);
            recordingCanvas.restore();

            recordingCanvas.save();
            recordingCanvas.scale(1f, -1f);
            recordingCanvas.translate(0f, -h - size);
            recordingCanvas.scale(1f, 2f, 0, h);
            drawingView.draw(recordingCanvas);
            recordingCanvas.restore();
        }

        if (drawingView instanceof SizeNotifierFrameLayout.IViewWithInvalidateCallback) {
            listeners[index] = (SizeNotifierFrameLayout.IViewWithInvalidateCallback) drawingView;
            listeners[index].listenInvalidate(invalidateTask);
        } else {
            listeners[index] = null;
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.S)
    public void drawOpeningRenderNode(ProfileActivity.AvatarImageView avatarImageView, Canvas canvas, float width, float height, float fraction, float alpha) {
        fraction = 1f - fraction;
        float openingScale = width / view.getMeasuredWidth();
        float croppedSize = size * fraction;
        float scaledSize = size * fraction * openingScale;
        float scale = getRenderNodeScale() * openingScale;
        initRenderNode();

        blurNode.setPosition(0, 0, (int) Math.ceil(width / scale), (int) Math.ceil((croppedSize + actionSize) / scale));
        final RecordingCanvas recordingCanvas = blurNode.beginRecording();
        recordingCanvas.scale(1f / scale, 1f / scale);

        final ImageReceiver imageReceiver = avatarImageView.animatedEmojiDrawable != null
                ? avatarImageView.animatedEmojiDrawable.getImageReceiver()
                : avatarImageView.imageReceiver;

        drawOpeningImageRenderNode(imageReceiver, recordingCanvas, scaledSize, height);
        if (avatarImageView.drawForeground && avatarImageView.foregroundAlpha > 0f) {
            drawOpeningImageRenderNode(avatarImageView.foregroundImageReceiver, recordingCanvas, scaledSize, height);
        }

        blurNode.endRecording();
        blurNode.setAlpha(alpha);

        canvas.translate(0f, -scaledSize);
        canvas.scale(scale, scale);
        canvas.drawRenderNode(blurNode);
    }

    private void drawOpeningImageRenderNode(
            ImageReceiver imageReceiver,
            Canvas recordingCanvas,
            float scaledSize,
            float height
    ) {
        if (imageReceiver == null) {
            return;
        }
        int oldR = imageReceiver.getRoundRadius()[0];
        imageReceiver.setRoundRadius(0);

        recordingCanvas.save();
        recordingCanvas.translate(0, scaledSize - height);
        imageReceiver.draw(recordingCanvas);
        recordingCanvas.restore();

        recordingCanvas.save();
        recordingCanvas.scale(1f, -1f);
        recordingCanvas.translate(0f, -height - scaledSize);
        recordingCanvas.scale(1f, 2f, 0, height);
        imageReceiver.draw(recordingCanvas);
        recordingCanvas.restore();

        imageReceiver.setRoundRadius(oldR);
    }

    @Override
    public void setAlpha(float alpha) {
        super.setAlpha(alpha);
        if (alpha != 0f && usingRenderNode) {
            invalidate();
        }
    }

    private float getRenderNodeScale() {
        return dp(1);
    }

    private float getBlurRadius() {
        switch (SharedConfig.getDevicePerformanceClass()) {
            case SharedConfig.PERFORMANCE_CLASS_HIGH:
                return 20;
            case SharedConfig.PERFORMANCE_CLASS_AVERAGE:
                return 12;
            default:
            case SharedConfig.PERFORMANCE_CLASS_LOW:
                return 8;
        }
    }
}