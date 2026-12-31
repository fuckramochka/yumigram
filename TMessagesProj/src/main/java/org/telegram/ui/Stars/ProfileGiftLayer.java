package org.telegram.ui.Stars;

import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;

import org.telegram.ui.Components.ProfileActionsView;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;

/**
 * Common profile header contract. A profile creates exactly one renderer:
 * Yumi's established physics for the layouts that opt in, Telegram's native
 * renderer elsewhere. Custom-only hooks intentionally affect only Yumi.
 */
public abstract class ProfileGiftLayer extends View {
    public float expandProgress, collapseProgress;
    public boolean isOpening;

    protected ProfileGiftLayer(Context context) { super(context); }

    public abstract void setActive(boolean active);
    public abstract void setExpandProgress(float progress);
    public abstract void setCollapseProgress(float progress, boolean opening);
    public abstract void setActionBarActionMode(float progress);
    public abstract void setBounds(float left, float right, float cy, boolean animated, int maxExpandY);
    public abstract void setExpandCoords(float y);
    public abstract void setProgressToStoriesInsets(float progress);
    public abstract void update();

    public void setMusicGrooveListener(ProfileGiftsView.MusicGrooveListener listener) {}
    public void refreshMusicGroove() {}
    public void setMusicNight(float night) {}
    public void setGlassFactory(BlurredBackgroundDrawableViewFactory factory) {}
    public void setActionsView(ProfileActionsView actions) {}
    public void setProfileV2PillHitTest(ProfileGiftsView.ProfileV2PillHitTest hitTest) {}
    public void setMusicPlaying(boolean playing) {}
    public void setMusicPulse(float bass, float beat, float energy) {}
    public void setProfileV2BackwardProgress(float expand, float collapse) {
        setExpandProgress(expand);
        setCollapseProgress(collapse, true);
    }
    public void setProfileV2CollapseProgress(float progress, boolean opening) {
        setCollapseProgress(progress, opening);
    }
    public void setProfileScroll(float scroll) {}
    public void setProfileGiftOrbitsEnabled(boolean enabled) {}
    public void setSpinAreaBottom(float bottom) {}
    public void setHeaderAlpha(float alpha) {}
    public void setProfileV2SplitLayerParent(View parent) {}
    public void drawBackLayer(Canvas canvas) {}
    public boolean isInSpinArea(float x, float y) { return false; }
    public boolean isSpinning() { return false; }
    public boolean onSpinTouchEvent(MotionEvent event, float x, float y) { return false; }
}
