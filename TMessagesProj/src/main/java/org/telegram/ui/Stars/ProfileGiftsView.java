package org.telegram.ui.Stars;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.AndroidUtilities.lerp;
import static org.telegram.ui.Stars.StarsController.findAttribute;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.RuntimeShader;
import android.os.Build;
import android.view.MotionEvent;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.VelocityTracker;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_stars;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.ButtonBounce;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.ProfileButtonsGlass;
import org.telegram.ui.Components.ProfileActionsView;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.ProfileActivity;
import org.telegram.utils.glass.GlassEngine;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public class ProfileGiftsView extends View implements NotificationCenter.NotificationCenterDelegate {
    private static final String PROFILE_GIFT_DROP_SHADER =
            "uniform float2 center;\n" +
            "uniform float uRadius;\n" +
            "uniform float2 stretch;\n" +
            "uniform float2 pull;\n" +
            "uniform float2 squash;\n" +
            "uniform float rotation;\n" +
            "uniform float4 tint;\n" +
            "uniform float time;\n" +
            "uniform float flow;\n" +
            "uniform float wobbleScale;\n" +
            "uniform float held;\n" +
            "uniform float beat;\n" +
            "uniform float bass;\n" +
            "uniform float glow;\n" +
            "uniform float fill;\n" +
            "uniform float opacity;\n" +
            "uniform float dim;\n" +
            "uniform float layer;\n" +
            "uniform float bodyExtent;\n" +
            "float giftHash(float2 p) { p = fract(p * float2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }\n" +
            "float giftNoise(float2 p) { float2 i = floor(p); float2 f = fract(p); float2 u = f * f * (3.0 - 2.0 * f); return mix(mix(giftHash(i), giftHash(i + float2(1.0, 0.0)), u.x), mix(giftHash(i + float2(0.0, 1.0)), giftHash(i + float2(1.0, 1.0)), u.x), u.y); }\n" +
            "float giftFbm(float2 p) { float sum = 0.0; float amp = 0.5; for (int i = 0; i < 3; i++) { sum += amp * giftNoise(p); p = float2(1.6 * p.x + 1.2 * p.y, -1.2 * p.x + 1.6 * p.y) + float2(1.7, 9.2); amp *= 0.5; } return sum; }\n" +
            "half4 main(float2 p) {\n" +
            "  float2 delta = (p - center) / uRadius;\n" +
            "  float cosine = cos(rotation);\n" +
            "  float sine = sin(rotation);\n" +
            "  float2 rotated = float2(cosine * delta.x + sine * delta.y, -sine * delta.x + cosine * delta.y);\n" +
            "  float2 q = rotated / stretch;\n" +
            "  float2 rotatedPull = float2(cosine * pull.x + sine * pull.y, -sine * pull.x + cosine * pull.y) / uRadius;\n" +
            "  float2 pullN = rotatedPull / stretch;\n" +
            "  float2 rotatedSquash = float2(cosine * squash.x + sine * squash.y, -sine * squash.x + cosine * squash.y);\n" +
            "  float2 squashN = rotatedSquash / stretch;\n" +
            "  float pullLength = length(pullN);\n" +
            "  float2 way = pullLength > 0.01 ? pullN / pullLength : float2(1.0, 0.0);\n" +
            "  float2 side = float2(-way.y, way.x);\n" +
            "  float pullStretch = min(pullLength, 0.8);\n" +
            "  float along = 1.0 + 0.7 * pullStretch;\n" +
            "  float across = 1.0 + 0.3 * pullStretch;\n" +
            "  float u = (dot(q, way) - 0.45 * pullLength) / along;\n" +
            "  u -= 0.12 * pullStretch * u * u;\n" +
            "  float v = dot(q, side) * across;\n" +
            "  q = u * way + v * side;\n" +
            "  float ju = (1.0 - 0.24 * pullStretch * u) / along;\n" +
            "  float jv = across;\n" +
            "  float dent = length(squashN);\n" +
            "  if (dent > 0.001) { float2 toward = squashN / dent; float bumpAlong = dot(q, toward); float bump = smoothstep(0.2, 1.0, bumpAlong); q += toward * dent * (1.6 * bump) - q * dent * 0.25; }\n" +
            "  float angle = atan(q.y, q.x);\n" +
            "  float wobble = wobbleScale * (0.050 * sin(2.0 * angle + flow * 0.9) + 0.032 * sin(3.0 * angle - flow * 1.3 + 1.0) + 0.008 * sin(4.0 * angle + flow * 1.7 + 2.0));\n" +
            "  float edgeRadius = 1.0 + wobble;\n" +
            "  float distance = length(q);\n" +
            "  float2 normal = distance > 1e-3 ? q / distance : float2(0.0, -1.0);\n" +
            "  float gradient = max(length(float2(dot(normal, way) * ju, dot(normal, side) * jv)), 0.3);\n" +
            "  float edge = (distance - edgeRadius) / gradient;\n" +
            "  float aa = max(fwidth(edge), 0.012);\n" +
            "  float mask = 1.0 - smoothstep(-aa, aa, edge);\n" +
            "  if (layer < 0.5) {\n" +
            "    float rho = distance / edgeRadius;\n" +
            "    float drift = flow * 0.35;\n" +
            "    float2 warp = float2(giftFbm(q * 1.7 + float2(0.0, drift)), giftFbm(q * 1.7 + float2(5.2, -drift)));\n" +
            "    float cloud = smoothstep(0.35, 0.80, giftFbm(q * 2.2 + warp * 1.5 - drift * 0.6));\n" +
            "    float3 smokeColor = mix(tint.rgb, mix(tint.rgb, float3(1.0), 0.18), warp.y);\n" +
            "    float rim = smoothstep(0.30, 1.0, rho);\n" +
            "    float amount = clamp(pow(rim, 1.6) * 0.75 + cloud * (0.30 + 0.45 * rho), 0.0, 1.0);\n" +
            "    float liquidAlpha = min(amount * 0.9 * fill, 0.95);\n" +
            "    float3 body = smokeColor * liquidAlpha * (1.0 - dim);\n" +
            "    float bodyAlpha = 1.0 - (1.0 - liquidAlpha) * (1.0 - dim);\n" +
            "    float haloWidth = clamp(uRadius * 0.12, 2.0, 4.5);\n" +
            "    float halo = exp(-max(edge, 0.0) * uRadius / (haloWidth * (1.0 + 1.2 * glow))) * (0.18 + 0.18 * glow) * (1.0 - mask);\n" +
            "    float screenDistance = max(abs(p.x - center.x), abs(p.y - center.y));\n" +
            "    float haloPadding = min(haloWidth * 5.0 * max(stretch.x, stretch.y), bodyExtent);\n" +
            "    float haloExtent = bodyExtent + haloPadding;\n" +
            "    halo *= 1.0 - smoothstep(haloWidth * 3.0, haloWidth * 5.0, max(edge, 0.0) * uRadius);\n" +
            "    halo *= 1.0 - smoothstep(haloExtent - haloPadding * 0.2, haloExtent, screenDistance);\n" +
            // The expanded body pass gives only the halo more room; the original drop and front keep their bounds.
            "    float bodyMask = screenDistance <= bodyExtent ? mask : 0.0;\n" +
            "    body += smokeColor * glow * (0.07 + 0.11 * (1.0 - rho * rho));\n" +
            "    float3 bodyColor = body * bodyMask + tint.rgb * halo;\n" +
            "    float alpha = (bodyAlpha * bodyMask + halo) * opacity;\n" +
            "    return half4(half3(bodyColor * opacity), half(alpha));\n" +
            "  }\n" +
            "  float rho = distance / edgeRadius;\n" +
            "  float currentRadius = uRadius * edgeRadius;\n" +
            "  float edgeDepth = max(-edge, 0.0) * uRadius;\n" +
            "  float2 direction = normalize(q + float2(0.0, -1e-4));\n" +
            "  float lit = clamp(dot(direction, normalize(float2(-0.55, -0.83))) * 0.5 + 0.5, 0.0, 1.0);\n" +
            "  lit *= lit;\n" +
            "  float width = mix(clamp(currentRadius * 0.06, 1.3, 2.2), 2.0, held);\n" +
            "  float rimMidpoint = width * 0.5;\n" +
            "  float rimProfile = smoothstep(0.0, rimMidpoint, edgeDepth) * (1.0 - smoothstep(rimMidpoint, rimMidpoint + width, edgeDepth));\n" +
            "  float rimLight = rimProfile * (0.06 + 0.2 * lit) * (1.0 - 0.35 * held);\n" +
            "  float groove = smoothstep(width * 0.5, width, edgeDepth) * (1.0 - smoothstep(width, width * 2.7, edgeDepth));\n" +
            "  float glint = smoothstep(width * 0.7, width * 1.3, edgeDepth) * (1.0 - smoothstep(width * 1.3, width * 3.0, edgeDepth)) * lit * lit * 0.1 * (1.0 - 0.6 * held);\n" +
            "  float2 specPoint = q * uRadius - float2(-0.42, -0.55) * currentRadius;\n" +
            "  float2 specCoord = float2((specPoint.x * 0.8 + specPoint.y * 0.6) / 1.5, -specPoint.x * 0.6 + specPoint.y * 0.8);\n" +
            "  float specRadius = clamp(currentRadius * 0.1, 1.8, mix(5.0, 3.5, held));\n" +
            "  float specular = exp(-dot(specCoord, specCoord) / (specRadius * specRadius)) * mix(0.22, 0.14, held);\n" +
            "  float2 bouncePoint = q * uRadius - float2(0.42, 0.52) * currentRadius;\n" +
            "  float bounceLight = exp(-dot(bouncePoint, bouncePoint) / pow(clamp(currentRadius * 0.22, 3.0, 10.0), 2.0)) * 0.05;\n" +
            "  float fresnel = exp(-edgeDepth / 5.0) * 0.06 * (1.0 - 0.5 * held);\n" +
            "  float shine = rimLight + glint + specular + bounceLight + fresnel;\n" +
            "  float shade = 0.1 * rho * rho * clamp(dot(direction, float2(0.45, 0.89)), 0.0, 1.0) + 0.05 * groove * (1.0 - 0.6 * lit);\n" +
            // The collectible sticker is a separate layer between the liquid body and this glass rim. Unlike the body,
            // the front pass must not lay a smoke veil across its centre.
            "  float3 color = clamp(float3(shine) * (1.0 - dim), 0.0, 1.0);\n" +
            "  color += tint.rgb * glow * (0.18 * exp(-rho * rho * 2.5) + 0.04);\n" +
            "  float alpha = mask * max(max(max(color.r, color.g), color.b), shade) * opacity;\n" +
            "  return half4(half3(color * mask * opacity), half(alpha));\n" +
            "}\n";

    private final Paint profileGiftDropPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Object profileGiftDropShader;
    private boolean profileGiftDropShaderFailed;
    private final Paint profileGiftSparklePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint profileGiftSparkleHaloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint profileGiftLightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final PorterDuffXfermode PROFILE_GIFT_LIGHT_XFERMODE = new PorterDuffXfermode(PorterDuff.Mode.ADD);
    private final android.graphics.Path profileGiftSparklePath = new android.graphics.Path();
    private final ArrayList<ProfileActionsView.ProfileV2GlassSpot> profileGiftGlassSpots = new ArrayList<>();

    public interface MusicGrooveListener {
        void onMusicGrooveChanged(float groove);
    }

    private final int currentAccount;
    private final long profileGiftOwnerId;
    private final long dialogId;
    private boolean profileGiftOwnerRetired;
    private boolean profileGiftObserversRegistered;
    private final View avatarContainer;
    private final ProfileActivity.AvatarImageView avatarImage;
    private ProfileActionsView actionsView;
    public interface ProfileV2PillHitTest {
        boolean hit(float screenX, float screenY);
    }
    private ProfileV2PillHitTest profileV2PillHitTest;
    private final Theme.ResourcesProvider resourcesProvider;

    private boolean active = true;
    private BlurredBackgroundDrawableViewFactory glassFactory;
    private GlassEngine glassFactoryEngine;
    private ValueAnimator musicClubAnimator;
    private float musicClub;
    private float musicNight;
    private boolean musicPlaying;
    private float musicBeat;
    private float musicBass;
    private float musicEnergy;
    private boolean profileGiftOrbitsEnabled = true;
    private MusicGrooveListener musicGrooveListener;
    private float reportedMusicGroove = -1f;

    public void setMusicGrooveListener(MusicGrooveListener listener) {
        if (!ensureProfileGiftOwnerCurrent()) return;
        musicGrooveListener = listener;
        reportedMusicGroove = -1f;
        notifyMusicGrooveChanged();
    }

    private float getVisibleMusicGroove() {
        if (isReducedMotionEnabled()) {
            return 0f;
        }
        float photo = Utilities.clamp01((Utilities.clamp01(expandProgress) - .05f) / .55f);
        photo = photo * photo * (3f - 2f * photo);
        final float goneScroll = dp(135f * .72f);
        float scrolled = Utilities.clamp01((profileScroll - goneScroll * .5f) / (goneScroll * .5f));
        scrolled = scrolled * scrolled * (3f - 2f * scrolled);
        return musicClub * (active ? 1f : 0f) * (1f - actionBarProgress) * (1f - photo) * (1f - scrolled);
    }

    private void notifyMusicGrooveChanged() {
        if (!ensureProfileGiftOwnerCurrent()) return;
        final float groove = getVisibleMusicGroove();
        if (musicGrooveListener != null && Math.abs(groove - reportedMusicGroove) >= .005f) {
            reportedMusicGroove = groove;
            musicGrooveListener.onMusicGrooveChanged(groove);
        }
    }

    public void refreshMusicGroove() {
        reportedMusicGroove = -1f;
        notifyMusicGrooveChanged();
    }

    public void setMusicNight(float night) {
        if (!ensureProfileGiftOwnerCurrent()) return;
        night = Utilities.clamp01(night);
        if (Math.abs(musicNight - night) < .005f) return;
        musicNight = night;
        invalidate();
    }

    public void setGlassFactory(BlurredBackgroundDrawableViewFactory factory) {
        final GlassEngine engine = factory == null ? null : factory.getGlassEngine();
        if (glassFactory != factory || glassFactoryEngine != engine) {
            for (Gift gift : gifts) {
                gift.releaseGlassDrawable();
            }
            glassFactory = factory;
            glassFactoryEngine = engine;
        }
        invalidate();
    }

    public void setActionsView(ProfileActionsView actionsView) {
        this.actionsView = actionsView;
    }
    public void setProfileV2PillHitTest(ProfileV2PillHitTest hitTest) {
        profileV2PillHitTest = hitTest;
    }
    public void setMusicPlaying(boolean playing) {
        if (!ensureProfileGiftOwnerCurrent()) return;
        final float target = playing ? 1f : 0f;
        if (musicPlaying == playing) {
            return;
        }
        musicPlaying = playing;
        if (!playing) {
            setMusicPulse(0f, 0f, 0f);
        }
        if (musicClubAnimator != null) {
            musicClubAnimator.cancel();
        }
        musicClubAnimator = ValueAnimator.ofFloat(musicClub, target);
        musicClubAnimator.setDuration(playing ? 900 : 600);
        musicClubAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        musicClubAnimator.addUpdateListener(animation -> {
            if (!ensureProfileGiftOwnerCurrent()) return;
            musicClub = (float) animation.getAnimatedValue();
            notifyMusicGrooveChanged();
            invalidate();
        });
        musicClubAnimator.start();
    }

    public void setMusicBeat(float beat) {
        setMusicPulse(musicBass, beat, musicEnergy);
    }

    public void setMusicPulse(float bass, float beat) {
        setMusicPulse(bass, beat, musicEnergy);
    }

    public void setMusicPulse(float bass, float beat, float energy) {
        if (!ensureProfileGiftOwnerCurrent()) return;
        bass = Utilities.clamp01(bass);
        beat = Utilities.clamp01(beat);
        energy = Utilities.clamp01(energy);
        if (Math.abs(musicBass - bass) < .01f && Math.abs(musicBeat - beat) < .01f && Math.abs(musicEnergy - energy) < .01f) {
            return;
        }
        musicBass = bass;
        musicBeat = beat;
        musicEnergy = energy;
        invalidate();
    }

    public void setActive(boolean f) {
        this.active = f;
        notifyMusicGrooveChanged();
        cancelProfileGiftGestureIfHidden();
        invalidate();
    }

    public ProfileGiftsView(Context context, int currentAccount, long dialogId, @NonNull View avatarContainer, ProfileActivity.AvatarImageView avatarImage, Theme.ResourcesProvider resourcesProvider) {
        super(context);

        this.currentAccount = currentAccount;
        this.profileGiftOwnerId = UserConfig.getInstance(currentAccount).getClientUserId();
        this.dialogId = dialogId;

        this.avatarContainer = avatarContainer;
        this.avatarImage = avatarImage;

        this.resourcesProvider = resourcesProvider;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    // Most profile views never draw an orbit. Do not compile a native shader
    // until a visible gift actually needs it on an attached hardware canvas.
    private Object getProfileGiftDropShader(Canvas canvas) {
        if (Build.VERSION.SDK_INT < 33 || !canvas.isHardwareAccelerated()
                || !isAttachedToWindow() || profileGiftDropShaderFailed) {
            return null;
        }
        if (profileGiftDropShader == null) {
            try {
                final RuntimeShader shader = new RuntimeShader(PROFILE_GIFT_DROP_SHADER);
                profileGiftDropPaint.setShader(shader);
                profileGiftDropShader = shader;
            } catch (RuntimeException failure) {
                profileGiftDropShaderFailed = true;
                releaseProfileGiftDropShader();
            }
        }
        return profileGiftDropShader;
    }

    private void releaseProfileGiftDropShader() {
        // Canvas/RenderNode may still own a recorded shader instance. Drop
        // only our references, letting Android retire native graphics safely.
        profileGiftDropPaint.setShader(null);
        profileGiftDropShader = null;
    }

    public float expandProgress, collapseProgress;
    public boolean isOpening;
    private float previousExpandProgress;
    private boolean expandIsRising;

    public void setExpandProgress(float progress) {
        if (this.expandProgress != progress) {
            if (progress != previousExpandProgress) {
                expandIsRising = progress > previousExpandProgress;
                previousExpandProgress = progress;
            }
            this.expandProgress = progress;
            notifyMusicGrooveChanged();
            cancelProfileGiftGestureIfHidden();
            invalidate();
        }
    }

    public void setCollapseProgress(float progress, boolean isOpening) {
        this.isOpening = isOpening;
        float newProgress = Utilities.clamp01((progress - 0.3f) / 0.7f);
        if (this.collapseProgress != newProgress) {
            this.collapseProgress = newProgress;
            notifyMusicGrooveChanged();
            cancelProfileGiftGestureIfHidden();
            invalidate();
        }
    }

    // The closing profile animation already stores normalized collapse progress.
    // Preserve the normal expand-direction bookkeeping when it drives the gifts
    // back from a partly expanded photo, including a reversed/canceled close.
    public void setProfileV2BackwardProgress(float expand, float normalizedCollapse) {
        final float nextExpand = Utilities.clamp01(expand);
        final float nextCollapse = Utilities.clamp01(normalizedCollapse);
        final boolean collapseChanged = this.collapseProgress != nextCollapse || !isOpening;
        this.collapseProgress = nextCollapse;
        isOpening = true;
        if (this.expandProgress != nextExpand) {
            setExpandProgress(nextExpand);
        } else if (collapseChanged) {
            notifyMusicGrooveChanged();
            cancelProfileGiftGestureIfHidden();
            invalidate();
        }
    }

    public void setProfileV2CollapseProgress(float progress, boolean opening) {
        final boolean openingChanged = isOpening != opening;
        final float oldCollapse = collapseProgress;
        setCollapseProgress(progress, opening);
        if (openingChanged && oldCollapse == collapseProgress) {
            // prepareGiftFrames uses the opening mode independently of the
            // normalized collapse value (including on a canceled transition).
            notifyMusicGrooveChanged();
            cancelProfileGiftGestureIfHidden();
            invalidate();
        }
    }

    private float actionBarProgress;
    private float profileScroll;
    private float headerAlpha = 1f;
    private float spinAreaBottom;
    private float spinOffset;
    private float spinVelocity;
    private long lastSpinFrameTime;
    private long lastOrbitFrameTime;
    private float orbitCrowdScale = 1f;
    private float giftAnimationTime;
    private boolean spinGesture, spinning;
    private VelocityTracker spinVelocityTracker;

    public void setProfileScroll(float scroll) {
        if (profileScroll == scroll) {
            return;
        }
        profileScroll = Math.max(0f, scroll);
        notifyMusicGrooveChanged();
        cancelProfileGiftGestureIfHidden();
        invalidate();
    }

    public void setProfileGiftOrbitsEnabled(boolean enabled) {
        if (profileGiftOrbitsEnabled == enabled) {
            return;
        }
        profileGiftOrbitsEnabled = enabled;
        cancelProfileGiftGestureIfHidden();
        invalidate();
    }

    private boolean isProfileV2StyleEnabled() {
        return org.telegram.messenger.yumigram.style.UiStyleManager.getCurrent()
                != org.telegram.messenger.yumigram.style.InterfaceStyle.STANDARD_TELEGRAM
                || YumiConfig.isProfileV2Enabled();
    }

    private boolean isProfileGiftOwnerCurrent() {
        return !profileGiftOwnerRetired && profileGiftOwnerId != 0
                && UserConfig.getInstance(currentAccount).getClientUserId() == profileGiftOwnerId;
    }

    private boolean ensureProfileGiftOwnerCurrent() {
        if (isProfileGiftOwnerCurrent()) return true;
        retireProfileGiftOwner();
        return false;
    }

    private void retireProfileGiftOwner() {
        if (profileGiftOwnerRetired) return;
        // A retained View belongs to the original logged-in owner, not a
        // replacement user of the same account slot. Never adopt a new owner.
        profileGiftOwnerRetired = true;
        releaseProfileGiftDropShader();
        active = false;
        musicGrooveListener = null;
        final ValueAnimator animator = musicClubAnimator;
        musicClubAnimator = null;
        if (animator != null) animator.cancel();
        musicPlaying = false;
        musicClub = musicNight = musicBeat = musicBass = musicEnergy = 0f;
        framesPrepared = false;
        unregisterProfileGiftObservers();
        clearGifts();
    }

    private boolean supportsProfileGiftOrbits() {
        if (!isProfileGiftOwnerCurrent() || !profileGiftOrbitsEnabled || !isProfileV2StyleEnabled()) {
            return false;
        }
        if (dialogId > 0) {
            return true;
        }
        if (dialogId < 0) {
            TLRPC.Chat chat = MessagesController.getInstance(currentAccount).getChat(-dialogId);
            return ChatObject.isChannelAndNotMegaGroup(chat);
        }
        return false;
    }

    private boolean isReducedMotionEnabled() {
        return org.telegram.messenger.yumigram.style.UiStyleManager.isReducedMotionEnabled()
                || Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled();
    }

    public void setSpinAreaBottom(float bottom) {
        if (spinAreaBottom != bottom) {
            spinAreaBottom = bottom;
            invalidate();
        }
    }

    public void setHeaderAlpha(float alpha) {
        headerAlpha = Utilities.clamp01(alpha);
        cancelProfileGiftGestureIfHidden();
        invalidate();
    }

    public void setActionBarActionMode(float progress) {
//        if (Theme.isCurrentThemeDark()) {
//            return;
//        }
        actionBarProgress = progress;
        notifyMusicGrooveChanged();
        cancelProfileGiftGestureIfHidden();
        invalidate();
    }


    private float left, right, cy;
    private float expandY, maxExpandY;
    private final AnimatedFloat rightAnimated = new AnimatedFloat(this, 0, 350, CubicBezierInterpolator.EASE_OUT_QUINT);
    private final int touchSlop;
    private float downX, downY, lastX, lastY;
    private long lastTouchTime;
    private int activePointerId = MotionEvent.INVALID_POINTER_ID;
    private boolean gestureOwned, gestureDragged;

    public void setBounds(float left, float right, float cy, boolean animated, int maxExpandY) {
        final float nextMaxExpandY = maxExpandY + cy;
        boolean changed = Math.abs(left - this.left) > 0.1f || Math.abs(right - this.right) > 0.1f || Math.abs(cy - this.cy) > 0.1f
                || profileV2SplitLayerParent != null && Math.abs(nextMaxExpandY - this.maxExpandY) > 0.1f;
        this.left = left;
        this.right = right;
        if (!animated) {
            this.rightAnimated.set(this.right, true);
        }
        this.cy = cy;
        this.maxExpandY = nextMaxExpandY;
        if (changed) {
            invalidate();
        }
    }

    public void setExpandCoords(float y) {
        this.expandY = y;
        invalidate();
    }

    private float progressToInsets = 1f;

    public void setProgressToStoriesInsets(float progressToInsets) {
        if (this.progressToInsets == progressToInsets) {
            return;
        }
        this.progressToInsets = progressToInsets;
        invalidate();
    }

    private void registerProfileGiftObservers() {
        if (profileGiftObserversRegistered) return;
        profileGiftObserversRegistered = true;
        NotificationCenter center = NotificationCenter.getInstance(currentAccount);
        center.addWeakObserver(this, NotificationCenter.starUserGiftsLoaded);
        center.addWeakObserver(this, NotificationCenter.appDidLogout);
    }

    private void unregisterProfileGiftObservers() {
        if (!profileGiftObserversRegistered) return;
        profileGiftObserversRegistered = false;
        NotificationCenter center = NotificationCenter.getInstance(currentAccount);
        center.removeObserver(this, NotificationCenter.starUserGiftsLoaded);
        center.removeObserver(this, NotificationCenter.appDidLogout);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();

        if (!ensureProfileGiftOwnerCurrent()) return;
        registerProfileGiftObservers();

        for (Gift gift : gifts) {
            if (gift.starGiftDrawable != null && !gift.starGiftDrawableAttached) {
                gift.starGiftDrawable.onAttachedToWindow();
                gift.starGiftDrawableAttached = true;
            }
        }

        update();
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelProfileGiftGesture();
        releaseProfileGiftDropShader();
        super.onDetachedFromWindow();

        unregisterProfileGiftObservers();
        if (!ensureProfileGiftOwnerCurrent()) return;

        for (Gift gift : gifts) {
            releaseProfileGiftDrawables(gift, false);
        }
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (account != currentAccount) return;
        if (id == NotificationCenter.appDidLogout) {
            ensureProfileGiftOwnerCurrent();
            return;
        }
        if (id == NotificationCenter.starUserGiftsLoaded && ensureProfileGiftOwnerCurrent()
                && args != null && args.length > 0 && args[0] instanceof Long
                && (long) args[0] == dialogId) {
            update();
        }
    }

    public final class Gift {

        public final long id;
        public TL_stars.TL_starGiftUnique uniqueGift;
        public TLRPC.Document document;
        public final long documentId;
        public final int color;
        public final String slug;
        private final float[] sparkleAngles = new float[16];
        private final float[] sparkleRadii = new float[16];
        private final float[] sparkleSizes = new float[16];
        private final float[] sparklePhases = new float[16];
        private final float[] sparkleRates = new float[16];
        private final float[] sparkleTilts = new float[16];
        private final float[] sparkleSpins = new float[16];
        private final boolean[] sparkleFront = new boolean[16];
        private final boolean[] sparkleKeep = new boolean[16];
        private final float[] sparkleX = new float[16];
        private final float[] sparkleY = new float[16];
        private final float[] sparkleVelocityX = new float[16];
        private final float[] sparkleVelocityY = new float[16];
        private final float[] sparkleWeight = new float[16];
        private final float[] sparkleSpreadX = new float[16];
        private final float[] sparkleSpreadY = new float[16];
        private float sparkleCenterX, sparkleCenterY, sparkleVelocityCenterX, sparkleVelocityCenterY;
        private float sparkleAccelerationX, sparkleAccelerationY, sparkleStir;
        private float sparkleStepTime = Float.NaN;

        public int position = -1;

        public Gift(TL_stars.TL_starGiftUnique gift) {
            id = gift.id;
            uniqueGift = gift;
            document = gift.getDocument();
            documentId = document == null ? 0 : document.id;
            final TL_stars.starGiftAttributeBackdrop backdrop = findAttribute(gift.attributes, TL_stars.starGiftAttributeBackdrop.class);
            color = backdrop.center_color | 0xFF000000;
            slug = gift.slug;
            initSparkles();
        }

        public Gift(TLRPC.TL_emojiStatusCollectible status) {
            id = status.collectible_id;
            uniqueGift = null;
            document = null;
            documentId = status.document_id;
            color = status.center_color | 0xFF000000;
            slug = status.slug;
            initSparkles();
        }

        private void initSparkles() {
            long[] random = {7L};
            for (int i = 0; i < sparkleAngles.length; i++) {
                sparkleAngles[i] = (float) (profileGiftSparkleRandom(random) * Math.PI * 2.0);
                sparkleRadii[i] = (float) (0.15 + 0.62 * Math.sqrt(profileGiftSparkleRandom(random)));
                sparkleX[i] = (float) Math.cos(sparkleAngles[i]) * sparkleRadii[i];
                sparkleY[i] = (float) Math.sin(sparkleAngles[i]) * sparkleRadii[i];
                final boolean big = profileGiftSparkleRandom(random) < 0.3;
                sparkleSizes[i] = (float) (big ? 0.085 + 0.03 * profileGiftSparkleRandom(random) : 0.055 + 0.025 * profileGiftSparkleRandom(random));
                sparkleWeight[i] = big ? 1.3f : .9f;
                sparklePhases[i] = (float) (profileGiftSparkleRandom(random) * Math.PI * 2.0);
                sparkleTilts[i] = (float) ((profileGiftSparkleRandom(random) - 0.5) * 0.9);
                sparkleSpins[i] = (float) ((profileGiftSparkleRandom(random) - 0.5) * 0.5);
                sparkleRates[i] = (float) (0.5 + 0.5 * profileGiftSparkleRandom(random));
                sparkleFront[i] = i % 3 != 0;
                sparkleKeep[i] = i % 2 == 0;
            }
        }

        private double profileGiftSparkleRandom(long[] state) {
            state[0] = state[0] * 6364136223846793005L + 1442695040888963407L;
            return (state[0] >>> 11) * (1.0 / 9007199254740992.0);
        }

        public boolean equals(Gift b) {
            return b != null && b.id == id && b.documentId == documentId && b.color == color && java.util.Objects.equals(b.slug, slug);
        }

        public RadialGradient gradient;
        private RadialGradient auraGradient;
        private final Paint auraPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        public final Matrix gradientMatrix = new Matrix();
        public Paint gradientPaint;
        public StarGiftSheet.StarGiftDrawableIcon starGiftDrawable;
        private boolean starGiftDrawableAttached;
        private float presence;
        private float presenceVelocity;

        public final RectF bounds = new RectF();
        public final ButtonBounce bounce = new ButtonBounce(ProfileGiftsView.this);
        private final Paint bubblePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private BlurredBackgroundDrawable glassDrawable;
        private GlassEngine glassDrawableEngine;

        private void ensureGlassDrawable(float gsz) {
            final BlurredBackgroundDrawableViewFactory factory = glassFactory;
            if (glassDrawable == null && factory != null) {
                final GlassEngine engine = factory.getGlassEngine();
                glassDrawable = factory.create(ProfileGiftsView.this, ProfileButtonsGlass.NO_COLORS).setRadius(gsz / 2f);
                glassDrawableEngine = engine;
            }
        }

        private void releaseGlassDrawable() {
            final BlurredBackgroundDrawable drawable = glassDrawable;
            final GlassEngine engine = glassDrawableEngine;
            glassDrawable = null;
            glassDrawableEngine = null;
            if (drawable != null && engine != null) {
                engine.unregisterDrawable(drawable);
            }
        }
        private float dragX, dragY, velocityX, velocityY, dragOffsetX, dragOffsetY;
        private float liquidLastX, liquidLastY, liquidVelocityX, liquidVelocityY, liquidPullX, liquidPullY, liquidPullVelocityX, liquidPullVelocityY;
        private long liquidMotionTime;
        private float frameHomeX, frameHomeY, frameOrbitX, frameOrbitY, frameOrbitRadius;
        private float offsetX, offsetY, offsetVelocityX, offsetVelocityY;
        private float tilt;
        private float dragScale = 1f, dragScaleVelocity, stretchX = 1f, stretchY = 1f;
        private float orbitAngle, orbitOffset, orbitSpeed, frameOrbitAngle, frameOrbitSpeed, photoVanish;
        private float orbitRadius, orbitTilt, orbitRoll, orbitCenterX, orbitCenterY;
        private boolean orbitAngleInitialized;
        private int frameFrontDrawOrder;
        private boolean dragging, returning, launched, scatterInitialized, leaving;
        private boolean photoVanishInitialized;
        private boolean profileStickerPlaying;
        private long profileStickerReleasedAt;
        private StarGiftSheet.StarGiftDrawableIcon reducedMotionStoppedDrawable;
        private float scatter, scatterVelocity;
        private float frameX, frameY, frameScale, frameRotation, frameAlpha, frameDepth, frameNight, frameTimeSeconds, frameFlowSeconds;
        private float frameSquashX, frameSquashY, squashX, squashY;
        private float frameSquashTargetX, frameSquashTargetY;
        private boolean frameFront, frameValid, frameDrawn, frameBodyVisible;

        /**
         * Reduced-motion Profile V2 must settle on the first frame, including
         * a frame with zero elapsed time. A direct drag still follows the
         * finger, but its release cannot leave a stretched or displaced gift
         * waiting for a decorative animation frame that is deliberately off.
         */
        private void settleReducedProfileV2Motion(boolean held) {
            if (!held) {
                offsetX = offsetY = 0f;
                stretchX = stretchY = dragScale = 1f;
                returning = launched = false;
            }
            offsetVelocityX = offsetVelocityY = 0f;
            orbitSpeed = dragScaleVelocity = tilt = 0f;
            squashX = squashY = frameSquashX = frameSquashY = 0f;
            liquidMotionTime = 0L;
            liquidVelocityX = liquidVelocityY = liquidPullX = liquidPullY = 0f;
            liquidPullVelocityX = liquidPullVelocityY = 0f;
            sparkleStepTime = Float.NaN;
            sparkleVelocityCenterX = sparkleVelocityCenterY = 0f;
            sparkleAccelerationX = sparkleAccelerationY = sparkleStir = 0f;
            java.util.Arrays.fill(sparkleVelocityX, 0f);
            java.util.Arrays.fill(sparkleVelocityY, 0f);
            if (starGiftDrawable != null && reducedMotionStoppedDrawable != starGiftDrawable) {
                starGiftDrawable.stopProfileGiftStickerAnimation();
                reducedMotionStoppedDrawable = starGiftDrawable;
            }
            profileStickerPlaying = false;
            profileStickerReleasedAt = 0;
        }

        public void copy(Gift b) {
            System.arraycopy(b.sparkleX, 0, sparkleX, 0, sparkleX.length);
            System.arraycopy(b.sparkleY, 0, sparkleY, 0, sparkleY.length);
            System.arraycopy(b.sparkleVelocityX, 0, sparkleVelocityX, 0, sparkleVelocityX.length);
            System.arraycopy(b.sparkleVelocityY, 0, sparkleVelocityY, 0, sparkleVelocityY.length);
            System.arraycopy(b.sparkleWeight, 0, sparkleWeight, 0, sparkleWeight.length);
            System.arraycopy(b.sparkleSpreadX, 0, sparkleSpreadX, 0, sparkleSpreadX.length);
            System.arraycopy(b.sparkleSpreadY, 0, sparkleSpreadY, 0, sparkleSpreadY.length);
            System.arraycopy(b.sparkleKeep, 0, sparkleKeep, 0, sparkleKeep.length);
            sparkleCenterX = b.sparkleCenterX;
            sparkleCenterY = b.sparkleCenterY;
            sparkleVelocityCenterX = b.sparkleVelocityCenterX;
            sparkleVelocityCenterY = b.sparkleVelocityCenterY;
            sparkleAccelerationX = b.sparkleAccelerationX;
            sparkleAccelerationY = b.sparkleAccelerationY;
            sparkleStir = b.sparkleStir;
            sparkleStepTime = b.sparkleStepTime;
            liquidLastX = b.liquidLastX;
            liquidLastY = b.liquidLastY;
            liquidVelocityX = b.liquidVelocityX;
            liquidVelocityY = b.liquidVelocityY;
            liquidPullX = b.liquidPullX;
            liquidPullY = b.liquidPullY;
            liquidPullVelocityX = b.liquidPullVelocityX;
            liquidPullVelocityY = b.liquidPullVelocityY;
            liquidMotionTime = b.liquidMotionTime;
            frameHomeX = b.frameHomeX;
            frameHomeY = b.frameHomeY;
            frameOrbitX = b.frameOrbitX;
            frameOrbitY = b.frameOrbitY;
            frameOrbitRadius = b.frameOrbitRadius;
            offsetX = b.offsetX;
            offsetY = b.offsetY;
            offsetVelocityX = b.offsetVelocityX;
            offsetVelocityY = b.offsetVelocityY;
            gradient = b.gradient;
            starGiftDrawable = b.starGiftDrawable;
            starGiftDrawableAttached = b.starGiftDrawableAttached;
            gradientPaint = b.gradientPaint;
            if (b != this) {
                releaseGlassDrawable();
                glassDrawable = b.glassDrawable;
                glassDrawableEngine = b.glassDrawableEngine;
                b.glassDrawable = null;
                b.glassDrawableEngine = null;
            }
            presence = b.presence;
            presenceVelocity = b.presenceVelocity;
            squashX = b.squashX;
            squashY = b.squashY;
            position = b.position;
            orbitAngle = b.orbitAngle;
            orbitAngleInitialized = b.orbitAngleInitialized;
            orbitOffset = b.orbitOffset;
            orbitSpeed = b.orbitSpeed;
            scatter = b.scatter;
            scatterVelocity = b.scatterVelocity;
            returning = b.returning;
            launched = b.launched;
            scatterInitialized = b.scatterInitialized;
            leaving = b.leaving;
            photoVanish = b.photoVanish;
            photoVanishInitialized = b.photoVanishInitialized;
            profileStickerPlaying = b.profileStickerPlaying;
            profileStickerReleasedAt = b.profileStickerReleasedAt;
        }

        public void draw(
                Canvas canvas,
                float cx, float cy,
                float ascale, float stretchX, float stretchY, float rotate,
                float alpha,
                float gradientAlpha, float night
        ) {
            if (alpha <= 0.0f) {
                bounds.setEmpty();
                return;
            }
            final float gsz = dp(54);
            bounds.set(cx - gsz / 2, cy - gsz / 2, cx + gsz / 2, cy + gsz / 2);
            final boolean staticProfileV2Motion = profileV2SplitLayerParent != null && isReducedMotionEnabled();
            final float renderBeat = staticProfileV2Motion ? 0f : musicBeat;
            final float renderBass = staticProfileV2Motion ? 0f : musicBass;
            final float renderClub = staticProfileV2Motion ? 0f : musicClub;
            float scale = ascale * (staticProfileV2Motion ? 1f : bounce.getScale(0.1f));
            scale *= 1f + renderClub * (.12f * renderBeat + .02f * renderBass);
            final float dropRadius = gsz * 0.5f * scale;
            final Object candidateShader = dropRadius > 0f ? getProfileGiftDropShader(canvas) : null;
            final RuntimeShader dropShader = Build.VERSION.SDK_INT >= 33 && candidateShader instanceof RuntimeShader
                    ? (RuntimeShader) candidateShader : null;
            final float sparkleGrow = Utilities.clamp01((dragScale - 1f) * 0.5f);
            final float wobbleScale = 1.05f * (1f - .45f * sparkleGrow) * (1f + .4f * renderClub * renderBass);
            final float dim = Math.min(.08f, Math.max(0f, -frameDepth / dp(100f) * .08f));
            stepProfileGiftLiquidPull(cx, cy, dropRadius, frameHomeX, frameHomeY, dragging || this == pressedGift);
            stepProfileGiftSparkles(cx, cy, dropRadius, frameTimeSeconds, sparkleGrow);
            final float pullLength = (float) Math.hypot(liquidPullX, liquidPullY);
            final float pullLimit = dropRadius * .55f;
            final float pullFactor = pullLength > .001f && pullLimit > 0f
                    ? pullLimit * (float) Math.tanh(pullLength / pullLimit) / pullLength
                    : 1f;
            final float renderedPullX = liquidPullX * pullFactor;
            final float renderedPullY = liquidPullY * pullFactor;
            if (dropShader != null && glassFactory != null) {
                ensureGlassDrawable(gsz);
                canvas.save();
                canvas.translate(cx, cy);
                canvas.rotate(rotate);
                canvas.scale(scale * stretchX, scale * stretchY);
                glassDrawable.setBounds((int) -gsz / 2, (int) -gsz / 2, (int) gsz / 2, (int) gsz / 2);
                glassDrawable.setAlpha((int) (255 * alpha));
                glassDrawable.draw(canvas);
                canvas.restore();
            }
            if (dropShader != null) {
                drawDropShader(canvas, dropShader, cx, cy, dropRadius, stretchX, stretchY, rotate, color, frameTimeSeconds, frameFlowSeconds, alpha, dim, wobbleScale, sparkleGrow, renderBeat, renderBass, renderClub, renderedPullX, renderedPullY, frameSquashX, frameSquashY, 0f);
            }
            canvas.save();
            canvas.translate(cx, cy);
            canvas.rotate(rotate);
            canvas.scale(scale * stretchX, scale * stretchY);
            if (night > 0.001f) {
                if (auraGradient == null) {
                    auraGradient = new RadialGradient(0, 0, gsz * .78f,
                            new int[]{Theme.multAlpha(color, .24f), Theme.multAlpha(color, 0f)},
                            new float[]{0f, 1f}, Shader.TileMode.CLAMP);
                    auraPaint.setShader(auraGradient);
                }
                auraPaint.setAlpha(Math.max(0, Math.min(255, Math.round(255f * night * alpha))));
                canvas.drawCircle(0, 0, gsz * .78f, auraPaint);
            }
            final float rotationRadians = (float) Math.toRadians(rotate);
            final float localPullX = ((float) Math.cos(rotationRadians) * renderedPullX + (float) Math.sin(rotationRadians) * renderedPullY) / Math.max(.01f, scale * stretchX);
            final float localPullY = (-(float) Math.sin(rotationRadians) * renderedPullX + (float) Math.cos(rotationRadians) * renderedPullY) / Math.max(.01f, scale * stretchY);
            final float localSquashX = ((float) Math.cos(rotationRadians) * frameSquashX + (float) Math.sin(rotationRadians) * frameSquashY) / Math.max(.5f, stretchX);
            final float localSquashY = (-(float) Math.sin(rotationRadians) * frameSquashX + (float) Math.cos(rotationRadians) * frameSquashY) / Math.max(.5f, stretchY);
            drawProfileGiftSparkles(canvas, false, alpha, gsz * 0.5f, frameTimeSeconds, frameFlowSeconds, sparkleGrow, renderBeat, wobbleScale, localPullX, localPullY, localSquashX, localSquashY);
            if (dropShader == null && glassFactory != null) {
                ensureGlassDrawable(gsz);
                glassDrawable.setBounds((int) -gsz / 2, (int) -gsz / 2, (int) gsz / 2, (int) gsz / 2);
                glassDrawable.setAlpha((int) (255 * alpha));
                glassDrawable.draw(canvas);
            }
            if (dropShader == null && gradientPaint != null) {
                gradientPaint.setAlpha((int) (0xFF * alpha * gradientAlpha));
                canvas.drawCircle(0, 0, gsz / 2f, gradientPaint);
            }
            if (dropShader == null) {
                bubblePaint.setStyle(Paint.Style.FILL);
                bubblePaint.setColor(Theme.multAlpha(color, .13f * alpha));
                canvas.drawCircle(0, 0, gsz / 2f, bubblePaint);
                bubblePaint.setStyle(Paint.Style.STROKE);
                bubblePaint.setStrokeWidth(dp(1.1f));
                bubblePaint.setColor(Theme.multAlpha(Color.WHITE, .24f * alpha));
                canvas.drawCircle(0, 0, gsz / 2f - dp(1.2f), bubblePaint);
                bubblePaint.setAlpha(255);
                bubblePaint.setStrokeWidth(dp(1.2f));
                bubblePaint.setColor(Theme.multAlpha(Color.WHITE, .48f * alpha));
                canvas.drawArc(-gsz * .42f, -gsz * .42f, gsz * .42f, gsz * .42f, 205, 94, false, bubblePaint);
                bubblePaint.setStyle(Paint.Style.FILL);
                bubblePaint.setColor(Theme.multAlpha(Color.WHITE, .3f * alpha));
                canvas.drawOval(-gsz * .31f, -gsz * .37f, -gsz * .01f, -gsz * .26f, bubblePaint);
                bubblePaint.setColor(Theme.multAlpha(0xFFB4F6FF, .12f * alpha));
                canvas.drawOval(gsz * .13f, gsz * .12f, gsz * .4f, gsz * .35f, bubblePaint);
            }
            if (starGiftDrawable != null) {
                final boolean stickerHeld = !staticProfileV2Motion && (dragging || this == pressedGift);
                if (stickerHeld) {
                    if (!profileStickerPlaying) {
                        starGiftDrawable.setProfileGiftStickerPlaying(true);
                        profileStickerPlaying = true;
                    }
                    profileStickerReleasedAt = 0;
                } else if (profileStickerPlaying) {
                    if (profileStickerReleasedAt == 0) {
                        profileStickerReleasedAt = SystemClock.uptimeMillis();
                    } else if (SystemClock.uptimeMillis() - profileStickerReleasedAt >= 4000) {
                        starGiftDrawable.setProfileGiftStickerPlaying(false);
                        profileStickerPlaying = false;
                        profileStickerReleasedAt = 0;
                    }
                }
                final float stickerRadius = gsz * .5f * .95f * (1f + .2f * sparkleGrow);
                final float stickerX = localPullX * .45f + gsz * .5f * .07f * (float) Math.sin(frameTimeSeconds * .43f);
                final float stickerY = localPullY * .45f + gsz * .5f * (.06f * (float) Math.sin(frameTimeSeconds * .61f + 1f) + .03f * (float) Math.sin(frameTimeSeconds * 1.1f));
                final float stickerAngle = 5f * (float) Math.sin(frameTimeSeconds * .5f);
                canvas.save();
                canvas.translate(stickerX, stickerY);
                canvas.rotate(stickerAngle);
                starGiftDrawable.drawProfileGiftSticker(canvas, 0f, 0f, stickerRadius * 2f, Math.round(alpha * 255f));
                canvas.restore();
            }
            canvas.restore();
            if (dropShader != null) {
                drawDropShader(canvas, dropShader, cx, cy, dropRadius, stretchX, stretchY, rotate, color, frameTimeSeconds, frameFlowSeconds, alpha, dim, wobbleScale, sparkleGrow, renderBeat, renderBass, renderClub, renderedPullX, renderedPullY, frameSquashX, frameSquashY, 1f);
            }
            canvas.save();
            canvas.translate(cx, cy);
            canvas.rotate(rotate);
            canvas.scale(scale * stretchX, scale * stretchY);
            drawProfileGiftSparkles(canvas, true, alpha, gsz * 0.5f, frameTimeSeconds, frameFlowSeconds, sparkleGrow, renderBeat, wobbleScale, localPullX, localPullY, localSquashX, localSquashY);
            canvas.restore();
            final float hitRadiusX = gsz * .5f * Math.abs(scale * stretchX);
            final float hitRadiusY = gsz * .5f * Math.abs(scale * stretchY);
            bounds.set(cx - hitRadiusX, cy - hitRadiusY, cx + hitRadiusX, cy + hitRadiusY);
        }

        private void drawProfileGiftSparkles(Canvas canvas, boolean front, float alpha, float radius, float time, float flow, float grow, float beat, float wobbleScale, float pullX, float pullY, float squashX, float squashY) {
            final float pullLength = (float) Math.hypot(pullX, pullY);
            final float pullStretch = Math.min(pullLength / Math.max(radius, 1f), .8f);
            final float wayX = pullLength > .01f ? pullX / pullLength : 1f;
            final float wayY = pullLength > .01f ? pullY / pullLength : 0f;
            final float sideX = -wayY;
            final float sideY = wayX;
            final float pullNX = radius > 0f ? pullX / radius : 0f;
            final float pullNY = radius > 0f ? pullY / radius : 0f;
            final float dent = (float) Math.hypot(squashX, squashY);
            final float towardX = dent > .001f ? squashX / dent : 0f;
            final float towardY = dent > .001f ? squashY / dent : 0f;
            final float along = 1f + .7f * pullStretch;
            final float across = 1f + .3f * pullStretch;
            for (int i = 0; i < sparkleAngles.length; i++) {
                if (sparkleFront[i] != front) continue;
                final float presence = sparkleKeep[i] ? 1f : 1f - grow;
                if (presence < .02f) continue;
                final float twinkle = Math.min((.5f + .5f * (float) Math.sin(time * sparkleRates[i] + sparklePhases[i])) * presence * (1f + .8f * beat), 1f);
                final float beatSpread = 1f + .1f * beat;
                final float qx = sparkleX[i] * beatSpread;
                final float qy = sparkleY[i] * beatSpread;
                float u = ((qx * wayX + qy * wayY) - .45f * pullLength / Math.max(radius, 1f)) / along;
                u -= .12f * pullStretch * u * u;
                final float v = (qx * sideX + qy * sideY) * across;
                float liquidX = u * wayX + v * sideX;
                float liquidY = u * wayY + v * sideY;
                if (dent > .001f) {
                    final float bump = Utilities.clamp01((liquidX * towardX + liquidY * towardY - .2f) / .8f);
                    final float smoothBump = bump * bump * (3f - 2f * bump);
                    liquidX += towardX * dent * 1.6f * smoothBump - liquidX * dent * .25f;
                    liquidY += towardY * dent * 1.6f * smoothBump - liquidY * dent * .25f;
                }
                float eX = qx - .45f * pullNX;
                float eY = qy - .45f * pullNY;
                final float sideOffset = (eX * sideX + eY * sideY) * .1f * pullStretch;
                eX += sideX * sideOffset;
                eY += sideY * sideOffset;
                final float angle = (float) Math.atan2(liquidY, liquidX);
                final float edgeRadius = 1f + wobbleScale * (.050f * (float) Math.sin(2f * angle + flow * .9f)
                        + .032f * (float) Math.sin(3f * angle - flow * 1.3f + 1f)
                        + .008f * (float) Math.sin(4f * angle + flow * 1.7f + 2f));
                final float rho = Math.min(1f, (float) Math.hypot(liquidX, liquidY) / edgeRadius);
                final float radialScale = .98f + .02f * rho * rho;
                eX = eX * radialScale + (float) Math.sin(liquidY * 2.8f + time * 1.1f) * .01f;
                eY = eY * radialScale + (float) Math.cos(liquidX * 2.5f + time * .9f) * .01f;
                final float x = eX * radius;
                final float y = eY * radius;
                final float size = sparkleSizes[i] * radius * (.8f + .2f * twinkle) * (sparkleKeep[i] ? 1f + 2f * grow : 1f) * (1f + .45f * beat);
                final int alphaByte = Math.max(0, Math.min(255, Math.round((.35f + .55f * twinkle) * presence * alpha * 255f)));
                profileGiftSparkleHaloPaint.setColor(Theme.multAlpha(color, .4f * twinkle * alpha));
                canvas.drawCircle(x, y, size * 1.3f, profileGiftSparkleHaloPaint);
                final float rotation = -(sparkleTilts[i] + sparkleSpins[i] * time);
                final int symbolSave = canvas.save();
                canvas.rotate((float) Math.toDegrees(rotation), x, y);
                final boolean drewSymbol = starGiftDrawable != null && starGiftDrawable.drawProfileGiftSymbol(canvas, x, y, size * 2f, alphaByte);
                canvas.restoreToCount(symbolSave);
                if (drewSymbol) {
                    continue;
                }
                profileGiftSparklePaint.setColor(Color.WHITE);
                profileGiftSparklePaint.setAlpha(alphaByte);
                profileGiftSparklePath.rewind();
                for (int point = 0; point < 8; point++) {
                    final float pointAngle = rotation - (float) Math.PI * .5f + point * (float) Math.PI / 4f;
                    final float pointRadius = size * (point % 2 == 0 ? 1f : .34f);
                    final float px = x + (float) Math.cos(pointAngle) * pointRadius;
                    final float py = y + (float) Math.sin(pointAngle) * pointRadius;
                    if (point == 0) profileGiftSparklePath.moveTo(px, py);
                    else profileGiftSparklePath.lineTo(px, py);
                }
                profileGiftSparklePath.close();
                canvas.drawPath(profileGiftSparklePath, profileGiftSparklePaint);
            }
        }

        private void stepProfileGiftLiquidPull(float cx, float cy, float radius, float homeX, float homeY, boolean held) {
            final long now = SystemClock.uptimeMillis();
            if (liquidMotionTime == 0L) {
                liquidMotionTime = now;
                liquidLastX = cx;
                liquidLastY = cy;
                return;
            }
            final float elapsed = Math.max(0f, (now - liquidMotionTime) / 1000f);
            final float dt = Math.min(1f / 30f, elapsed);
            liquidMotionTime = now;
            final float dx = cx - liquidLastX;
            final float dy = cy - liquidLastY;
            // Rebase on every geometry sample, including duplicate-timestamp
            // layouts and frames where the gift's radius is too small to draw.
            liquidLastX = cx;
            liquidLastY = cy;
            if (dt <= 0f || radius <= 1f) return;

            // Velocity belongs to the elapsed sample interval, not the capped
            // integrator step: a paused/hidden gap must not create a fling.
            final float rawX = dx / elapsed;
            final float rawY = dy / elapsed;
            final float velocityBlend = 1f - (float) Math.exp(-dt / .05f);
            liquidVelocityX += (rawX - liquidVelocityX) * velocityBlend;
            liquidVelocityY += (rawY - liquidVelocityY) * velocityBlend;

            float targetX = -liquidVelocityX * .03f;
            float targetY = -liquidVelocityY * .03f;
            if (held) {
                final float offsetX = cx - homeX;
                final float offsetY = cy - homeY;
                final float away = (float) Math.hypot(offsetX, offsetY);
                if (away > 1f) {
                    final float tension = Math.min(away / dp(220f), 1f) * radius * .4f;
                    targetX -= offsetX / away * tension;
                    targetY -= offsetY / away * tension;
                }
            }
            liquidPullVelocityX += (170f * (targetX - liquidPullX) - 9f * liquidPullVelocityX) * dt;
            liquidPullVelocityY += (170f * (targetY - liquidPullY) - 9f * liquidPullVelocityY) * dt;
            liquidPullX += liquidPullVelocityX * dt;
            liquidPullY += liquidPullVelocityY * dt;
        }

        // Port of ProfileGiftSparkles.step: the particles drift with a slow flow, lag the drop's acceleration,
        // swirl when it is shaken, repel one another, and stay inside the glass wall.
        private void stepProfileGiftSparkles(float cx, float cy, float radius, float time, float grow) {
            final float dt = Float.isNaN(sparkleStepTime) ? 0f : Math.max(0f, Math.min(time - sparkleStepTime, 1f / 30f));
            sparkleStepTime = time;
            if (dt <= 0f || radius <= 1f) {
                sparkleCenterX = cx;
                sparkleCenterY = cy;
                return;
            }
            final float rawX = (cx - sparkleCenterX) / dt;
            final float rawY = (cy - sparkleCenterY) / dt;
            final float previousX = sparkleVelocityCenterX;
            final float previousY = sparkleVelocityCenterY;
            final float kv = 1f - (float) Math.exp(-dt / .03f);
            sparkleVelocityCenterX += (rawX - sparkleVelocityCenterX) * kv;
            sparkleVelocityCenterY += (rawY - sparkleVelocityCenterY) * kv;
            final float ka = 1f - (float) Math.exp(-dt / .05f);
            sparkleAccelerationX += ((sparkleVelocityCenterX - previousX) / dt - sparkleAccelerationX) * ka;
            sparkleAccelerationY += ((sparkleVelocityCenterY - previousY) / dt - sparkleAccelerationY) * ka;
            sparkleCenterX = cx;
            sparkleCenterY = cy;

            final float accel = (float) Math.hypot(sparkleAccelerationX, sparkleAccelerationY);
            sparkleStir = Math.min(sparkleStir + accel / radius * dt * .08f, 1f);
            sparkleStir *= (float) Math.exp(-dt / 1.6f);
            final float pushX = -sparkleAccelerationX * .9f / radius;
            final float pushY = -sparkleAccelerationY * .9f / radius;
            final float swirl = .08f + .9f * sparkleStir;
            final float drag = 3f - 1.8f * sparkleStir;
            final float reach = .34f + .18f * grow;

            java.util.Arrays.fill(sparkleSpreadX, 0f);
            java.util.Arrays.fill(sparkleSpreadY, 0f);
            for (int i = 0; i < sparkleX.length; i++) {
                for (int j = i + 1; j < sparkleX.length; j++) {
                    if (grow >= .5f && (!sparkleKeep[i] || !sparkleKeep[j])) continue;
                    final float dx = sparkleX[i] - sparkleX[j];
                    final float dy = sparkleY[i] - sparkleY[j];
                    final float d = Math.max((float) Math.hypot(dx, dy), .001f);
                    if (d < reach) {
                        final float force = (reach - d) / reach * 2.4f;
                        sparkleSpreadX[i] += dx / d * force;
                        sparkleSpreadY[i] += dy / d * force;
                        sparkleSpreadX[j] -= dx / d * force;
                        sparkleSpreadY[j] -= dy / d * force;
                    }
                }
            }
            for (int i = 0; i < sparkleX.length; i++) {
                final float x = sparkleX[i], y = sparkleY[i];
                final float r = (float) Math.hypot(x, y);
                float flowX = -y * swirl;
                float flowY = x * swirl;
                if (sparkleStir > .02f) {
                    final float eddy = (float) (Math.sin(x * 5f + sparklePhases[i] * 3f) * Math.cos(y * 4f - sparklePhases[i]));
                    flowX += eddy * 1.2f * sparkleStir;
                    flowY += (float) Math.cos(x * 4f + sparklePhases[i]) * 1.2f * sparkleStir;
                }
                float ax = pushX * sparkleWeight[i] + (flowX - sparkleVelocityX[i]) * drag + sparkleSpreadX[i];
                float ay = pushY * sparkleWeight[i] + (flowY - sparkleVelocityY[i]) * drag
                        + .03f * sparkleWeight[i] * (1f - sparkleStir) + sparkleSpreadY[i];
                final float giftRadius = .36f + .06f * grow;
                if (r < giftRadius && r > .001f) {
                    ax += x / r * (giftRadius - r) * 6f;
                    ay += y / r * (giftRadius - r) * 6f;
                }
                if (r > .78f) {
                    final float over = r - .78f;
                    ax -= x / r * over * 90f;
                    ay -= y / r * over * 90f;
                }
                sparkleVelocityX[i] += ax * dt;
                sparkleVelocityY[i] += ay * dt;
                final float speed = (float) Math.hypot(sparkleVelocityX[i], sparkleVelocityY[i]);
                if (speed > 5f) {
                    sparkleVelocityX[i] *= 5f / speed;
                    sparkleVelocityY[i] *= 5f / speed;
                }
                sparkleX[i] += sparkleVelocityX[i] * dt;
                sparkleY[i] += sparkleVelocityY[i] * dt;
                final float out = (float) Math.hypot(sparkleX[i], sparkleY[i]);
                if (out > .88f) {
                    sparkleX[i] *= .88f / out;
                    sparkleY[i] *= .88f / out;
                }
            }
        }

        private void drawDropShader(Canvas canvas, RuntimeShader shader, float cx, float cy, float radius, float stretchX, float stretchY, float rotation, int color, float time, float flow, float alpha, float dim, float wobbleScale, float held, float beat, float bass, float musicOn, float pullX, float pullY, float squashX, float squashY, float layer) {
            if (radius <= 0f || alpha <= 0f) return;
            shader.setFloatUniform("center", cx, cy);
            shader.setFloatUniform("uRadius", radius);
            shader.setFloatUniform("stretch", Math.max(0.5f, stretchX), Math.max(0.5f, stretchY));
            shader.setFloatUniform("pull", pullX, pullY);
            shader.setFloatUniform("squash", squashX, squashY);
            shader.setFloatUniform("rotation", (float) Math.toRadians(rotation));
            shader.setFloatUniform("tint", Color.red(color) / 255f, Color.green(color) / 255f, Color.blue(color) / 255f, 1f);
            shader.setFloatUniform("time", time);
            shader.setFloatUniform("flow", flow);
            shader.setFloatUniform("wobbleScale", wobbleScale);
            shader.setFloatUniform("held", held);
            shader.setFloatUniform("beat", beat);
            shader.setFloatUniform("bass", bass);
            shader.setFloatUniform("glow", Math.min(0.25f * musicOn * bass + 0.55f * musicOn * beat, 1f));
            shader.setFloatUniform("fill", 1f + held);
            shader.setFloatUniform("opacity", alpha);
            shader.setFloatUniform("dim", dim);
            shader.setFloatUniform("layer", layer);
            final float pullPadding = radius > 0f ? Math.min((float) Math.hypot(pullX, pullY) / radius * .45f, .36f) : 0f;
            final float maxStretch = Math.max(0.5f, Math.max(stretchX, stretchY));
            final float bodyExtent = radius * maxStretch * (1.08f + pullPadding);
            shader.setFloatUniform("bodyExtent", bodyExtent);
            final float haloWidth = Math.max(2f, Math.min(radius * .12f, 4.5f));
            final float extent = layer < .5f ? bodyExtent + Math.min(haloWidth * 5f * maxStretch, bodyExtent) : bodyExtent;
            canvas.drawRect(cx - extent, cy - extent, cx + extent, cy + extent, profileGiftDropPaint);
        }
    }

    private StarsController.GiftsList list;

    public final ArrayList<Gift> oldGifts = new ArrayList<>();
    public final ArrayList<Gift> gifts = new ArrayList<>();
    public final HashSet<Long> giftIds = new HashSet<>();
    public int maxCount;

    public void update() {
        if (!ensureProfileGiftOwnerCurrent()) return;
        if (!supportsProfileGiftOrbits()) {
            clearGifts();
            return;
        }
        if (!MessagesController.getInstance(currentAccount).config.enableGiftsInProfile.get()) {
            clearGifts();
            return;
        }

        final int previousMaxCount = maxCount;
        maxCount = MessagesController.getInstance(currentAccount).config.stargiftsPinnedToTopLimit.get();
        oldGifts.clear();
        oldGifts.addAll(gifts);
        gifts.clear();
        giftIds.clear();

        final TLRPC.EmojiStatus emojiStatus;
        if (dialogId > 0) {
            final TLRPC.User user = MessagesController.getInstance(currentAccount).getUser(dialogId);
            emojiStatus = user == null ? null : user.emoji_status;
        } else {
            final TLRPC.Chat chat = MessagesController.getInstance(currentAccount).getChat(-dialogId);
            emojiStatus = chat == null ? null : chat.emoji_status;
        }
        if (emojiStatus instanceof TLRPC.TL_emojiStatusCollectible) {
            giftIds.add(((TLRPC.TL_emojiStatusCollectible) emojiStatus).collectible_id);
        }
        list = StarsController.getInstance(currentAccount).getProfileGiftsList(dialogId);
        if (list != null) {
            for (int i = 0; i < list.gifts.size(); i++) {
                if (gifts.size() >= maxCount) {
                    break;
                }
                final TL_stars.SavedStarGift savedGift = list.gifts.get(i);
                if (!savedGift.unsaved && savedGift.pinned_to_top && savedGift.gift instanceof TL_stars.TL_starGiftUnique) {
                    final Gift gift = new Gift((TL_stars.TL_starGiftUnique) savedGift.gift);
                    if (!giftIds.contains(gift.id)) {
                        gifts.add(gift);
                        giftIds.add(gift.id);
                    }
                }
            }
        }

        boolean changed = previousMaxCount != maxCount;
        if (gifts.size() != oldGifts.size()) {
            changed = true;
        } else for (int i = 0; i < gifts.size(); i++) {
            if (oldGifts.get(i).leaving || !gifts.get(i).equals(oldGifts.get(i))) {
                changed = true;
                break;
            }
        }

        final HashSet<Gift> reappearing = new HashSet<>();
        for (int i = 0; i < gifts.size(); i++) {
            final Gift g = gifts.get(i);
            Gift oldGift = null;
            for (int j = 0; j < oldGifts.size(); ++j) {
                if (oldGifts.get(j).id == g.id) {
                    oldGift = oldGifts.get(j);
                    break;
                }
            }

            if (oldGift != null && oldGift.leaving) {
                // A disappearing gift's previous slot may now belong to another gift.
                reappearing.add(oldGift.equals(g) ? oldGift : g);
            }
            if (oldGift != null && oldGift.equals(g)) {
                // Keep the live gesture, bounds, spring and drawable identity on refresh.
                // The actual TL payload can still have changed without changing its art.
                oldGift.uniqueGift = g.uniqueGift;
                oldGift.document = g.document;
                oldGift.leaving = false;
                gifts.set(i, oldGift);
            } else {
                if (oldGift != null) {
                    g.position = oldGift.position;
                    g.orbitAngle = oldGift.orbitAngle;
                    g.orbitAngleInitialized = oldGift.orbitAngleInitialized;
                    g.orbitOffset = oldGift.orbitOffset;
                    g.orbitSpeed = oldGift.orbitSpeed;
                    g.presence = oldGift.presence;
                    g.presenceVelocity = oldGift.presenceVelocity;
                    g.leaving = false;
                    releaseProfileGiftDrawables(oldGift, true);
                }
                g.gradient = new RadialGradient(0, 0, dp(22.5f), new int[]{g.color, Theme.multAlpha(g.color, 0.0f)}, new float[]{0, 1}, Shader.TileMode.CLAMP);
                g.gradientPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                g.gradientPaint.setShader(g.gradient);
                // Own the per-gift lifetime here; a parent View attachment listener
                // would otherwise revive a retired gift on a later reattachment.
                g.starGiftDrawable = new StarGiftSheet.StarGiftDrawableIcon(ProfileGiftsView.this, g.uniqueGift, 54, .25f, currentAccount, false).setRounding(dp(27));
                g.starGiftDrawableAttached = isAttachedToWindow();
                if (g.starGiftDrawableAttached) {
                    g.starGiftDrawable.onAttachedToWindow();
                }
                g.starGiftDrawable.setProfileGiftStickerPlaying(false);
            }
        }

        List<Integer> positions = new ArrayList<>();
        for (int i = 0; i < maxCount; i++) {
            positions.add(i);
        }

        // Reserve valid slots of surviving gifts before resurrected ones. The
        // active count is capped above, so every active gift has a free slot.
        for (Gift g : gifts) {
            if (!reappearing.contains(g) && !positions.remove((Object) g.position)) {
                g.position = -1;
            }
        }
        for (Gift g : gifts) {
            if (reappearing.contains(g) && !positions.remove((Object) g.position)) {
                g.position = -1;
            }
        }
        for (Gift g : gifts) {
            if (g.position == -1 && !positions.isEmpty()) {
                g.position = positions.remove(0);
                changed = true;
            }
        }

        // A press on a removed or materially replaced gift must never reach
        // the sheet through the retired object on ACTION_UP.
        if ((pressedGift != null && !isLiveOrbitGift(pressedGift))
                || (spinGesture && gifts.isEmpty())) {
            cancelProfileGiftGesture();
        }

        for (int i = 0; i < oldGifts.size(); i++) {
            final Gift g = oldGifts.get(i);
            Gift newGift = null;
            for (int j = 0; j < gifts.size(); ++j) {
                if (gifts.get(j).id == g.id) {
                    newGift = gifts.get(j);
                    break;
                }
            }
            if (newGift == null) {
                g.leaving = true;
                // The prepare loop cannot advance an exit while fully hidden.
                // Do not keep accumulating drawable/model owners for a fade that
                // cannot be drawn. Keep the normal exit for all renderable frames.
                if (isProfileGiftFrameUnavailable()) {
                    releaseProfileGiftDrawables(g, true);
                    changed = true;
                } else {
                    gifts.add(g);
                }
            }
        }
        // This is only the scratch snapshot for this reconciliation.
        oldGifts.clear();

        if (changed)
            invalidate();
    }

    private boolean isLiveOrbitGift(Gift gift) {
        if (gift == null || gift.leaving) return false;
        for (Gift current : gifts) {
            if (current == gift) return true;
        }
        return false;
    }

    private void releaseProfileGiftDrawables(Gift gift, boolean retiring) {
        gift.releaseGlassDrawable();
        if (gift.starGiftDrawable != null && gift.starGiftDrawableAttached) {
            gift.starGiftDrawable.onDetachedToWindow();
            gift.starGiftDrawableAttached = false;
        } else if (retiring && gift.starGiftDrawable != null) {
            // A never-attached model can already be preloading. Retire only
            // this receiver; a temporarily detached live gift keeps its art.
            gift.starGiftDrawable.disposeDetachedProfileGiftModel();
        }
    }

    private boolean isProfileGiftFrameUnavailable() {
        return !active || expandProgress >= 1.0f || collapseProgress <= 0f;
    }

    private void clearGifts() {
        cancelProfileGiftGesture();
        list = null;
        maxCount = 0;
        for (Gift gift : gifts) {
            releaseProfileGiftDrawables(gift, true);
        }
        gifts.clear();
        oldGifts.clear();
        giftIds.clear();
        invalidate();
    }

    private boolean framesPrepared;
    private View profileV2SplitLayerParent;

    /** Back layer is recorded in our containing header, front layer in this child. */
    public void setProfileV2SplitLayerParent(View parent) {
        profileV2SplitLayerParent = parent;
    }

    private boolean hasCurrentProfileV2SplitLayerParent() {
        final View parent = profileV2SplitLayerParent;
        return parent != null && getParent() == parent
                && isAttachedToWindow() && parent.isAttachedToWindow();
    }

    private void invalidateProfileV2SplitLayerParent() {
        if (hasCurrentProfileV2SplitLayerParent() && isHardwareAccelerated()) {
            profileV2SplitLayerParent.invalidate();
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        invalidateProfileV2SplitLayerParent();
    }

    @Override
    public void invalidate(Rect dirty) {
        super.invalidate(dirty);
        invalidateProfileV2SplitLayerParent();
    }

    @Override
    public void invalidate(int l, int t, int r, int b) {
        super.invalidate(l, t, r, b);
        invalidateProfileV2SplitLayerParent();
    }

    @Override
    public void setAlpha(float alpha) {
        final float oldAlpha = getAlpha();
        super.setAlpha(alpha);
        if (oldAlpha != getAlpha()) {
            // A hardware child may update its RenderNode alpha without recording
            // the plain Canvas drawing of the other half in the parent's list.
            invalidateProfileV2SplitLayerParent();
        }
    }

    private void beginProfileV2SplitLayerFrame(@NonNull Canvas canvas) {
        if (!hasCurrentProfileV2SplitLayerParent()) return;
        final boolean needsChildRecord = framesPrepared || !gifts.isEmpty();
        // The parent may be recording for an unrelated profile/header change,
        // while the front child's display list would otherwise be reused.
        framesPrepared = false;
        if (canvas.isHardwareAccelerated() && needsChildRecord) {
            // Mark only this child for a new display list. Do not invoke the
            // override above (explicit parent invalidation from parent drawing
            // would schedule another full recording).
            super.invalidate();
        }
    }

    /** Draws the far half of the orbits before the avatar and header controls. */
    public void drawBackLayer(@NonNull Canvas canvas) {
        beginProfileV2SplitLayerFrame(canvas);
        if (!ensureProfileGiftOwnerCurrent()) return;
        if (!framesPrepared) {
            prepareGiftFrames();
        }
        if (framesPrepared) {
            drawGiftLayer(canvas, false);
        }
    }

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        if (!ensureProfileGiftOwnerCurrent()) return;
        if (!framesPrepared) {
            prepareGiftFrames();
        }
        if (framesPrepared) {
            drawProfileGiftLightOverlay(canvas);
            drawGiftLayer(canvas, true);
            framesPrepared = false;
        }
    }

    private static float giftLightSmoothstep(float edge0, float edge1, float value) {
        if (edge0 == edge1) return value < edge0 ? 0f : 1f;
        float x = Utilities.clamp01((value - edge0) / (edge1 - edge0));
        return x * x * (3f - 2f * x);
    }

    private void drawProfileGiftLightOverlay(@NonNull Canvas canvas) {
        if (!active || !supportsProfileGiftOrbits() || gifts.isEmpty()
                || headerAlpha <= .01f || expandProgress >= .12f || collapseProgress <= 0f || actionBarProgress >= 1f) {
            return;
        }
        final float baseFade = headerAlpha * collapseProgress * (1f - actionBarProgress);
        final float pageSuction = Utilities.clamp01(profileScroll / dp(135f));
        final float suction = giftLightSmoothstep(0f, .7f, pageSuction);
        final float rimFade = (1f - giftLightSmoothstep(0f, .1f, expandProgress)) * (1f - suction) * baseFade;
        if (baseFade <= .01f) return;
        profileGiftLightPaint.setXfermode(PROFILE_GIFT_LIGHT_XFERMODE);

        final float avatarX = avatarContainer.getX() - getX();
        final float avatarY = avatarContainer.getY() - getY();
        final float avatarWidth = avatarContainer.getWidth() * avatarContainer.getScaleX();
        final float avatarHeight = avatarContainer.getHeight() * avatarContainer.getScaleY();
        final float avatarRadius = Math.min(avatarWidth, avatarHeight) * .5f;
        if (avatarRadius > 1f) {
            final float avatarCx = avatarX + avatarWidth * .5f;
            final float avatarCy = avatarY + avatarHeight * .5f;
            for (Gift gift : gifts) {
                if (!gift.frameValid || gift.frameAlpha <= .01f) continue;
                final float lightRadius = dp(27f) * Math.abs(gift.frameScale);
                final float strength = gift.frameAlpha * (gift.frameFront ? 1f : .55f) * rimFade;
                drawGiftLightOnCircle(canvas, avatarCx, avatarCy, avatarRadius, gift.frameX, gift.frameY, lightRadius, gift.color, strength, true);
            }
        }

        if (actionsView == null) {
            profileGiftLightPaint.setXfermode(null);
            return;
        }
        actionsView.collectProfileV2GlassSpots(profileGiftGlassSpots);
        final float actionX = actionsView.getX() - getX();
        final float actionY = actionsView.getY() - getY();
        final float actionScaleX = actionsView.getScaleX();
        final float actionScaleY = actionsView.getScaleY();
        final float lightGlow = profileV2SplitLayerParent != null && isReducedMotionEnabled()
                ? 0f : Utilities.clamp01(.25f * musicClub * musicBass + .55f * musicBeat);
        for (ProfileActionsView.ProfileV2GlassSpot spot : profileGiftGlassSpots) {
            final float cx = actionX + spot.rect.centerX() * actionScaleX;
            final float cy = actionY + spot.rect.centerY() * actionScaleY;
            final float radius = Math.min(spot.rect.width() * actionScaleX, spot.rect.height() * actionScaleY) * .5f;
            for (Gift gift : gifts) {
                if (!gift.frameValid || gift.frameAlpha <= .01f) continue;
                final float lightRadius = dp(27f) * Math.abs(gift.frameScale);
                final float strength = gift.frameAlpha * (gift.frameFront ? 1f : .55f) * (.5f + .6f * lightGlow) * baseFade * spot.alpha;
                drawGiftLightOnCircle(canvas, cx, cy, radius, gift.frameX, gift.frameY, lightRadius, gift.color, strength, false);
            }
        }
        profileGiftLightPaint.setXfermode(null);
    }

    private void drawGiftLightOnCircle(Canvas canvas, float cx, float cy, float shapeRadius, float lightX, float lightY, float lightRadius, int color, float strength, boolean avatar) {
        if (strength <= .005f || shapeRadius <= 1f || lightRadius <= .5f) return;
        final float dx = lightX - cx;
        final float dy = lightY - cy;
        final float distance = Math.max(1f, (float) Math.hypot(dx, dy));
        if (!avatar && distance - lightRadius >= dp(130f)) return;
        final float gap = avatar ? Math.max(distance - shapeRadius - lightRadius, 0f) : Math.max(distance - lightRadius, 0f);
        final float near = (float) Math.exp(-gap / dpf2(avatar ? 24f : 26f)) * Utilities.clamp01(strength);
        if (near <= .006f) return;
        final float lightAngle = (float) Math.atan2(dy, dx);
        final float halfAngle = (float) Math.asin(Math.min(1f, lightRadius / distance)) + .5f;
        profileGiftLightPaint.setStyle(Paint.Style.STROKE);
        profileGiftLightPaint.setStrokeCap(Paint.Cap.ROUND);
        drawGiftLightArc(canvas, cx, cy, Math.max(0f, shapeRadius - dp(6f)), lightAngle, halfAngle + (avatar ? .4f : .5f), color, near * .4f, dp(12f));
        drawGiftLightArc(canvas, cx, cy, shapeRadius - dp(.5f), lightAngle, halfAngle, color, near * 1.8f, dp(2f));
    }

    private void drawGiftLightArc(Canvas canvas, float cx, float cy, float radius, float centerAngle, float halfAngle, int color, float intensity, float strokeWidth) {
        if (radius <= 0f || intensity <= .002f) return;
        final float start = centerAngle - halfAngle;
        final int segments = Math.max(4, Math.min(32, (int) Math.ceil(2f * halfAngle * radius / dp(8f))));
        profileGiftLightPaint.setStrokeWidth(strokeWidth);
        final float edge = (float) Math.cos(halfAngle);
        final float red = Color.red(color), green = Color.green(color), blue = Color.blue(color);
        int previousDrawnSegment = -2;
        float previousDrawnX = 0f, previousDrawnY = 0f;
        for (int i = 0; i < segments; i++) {
            final float a0 = start + 2f * halfAngle * i / segments;
            final float a1 = start + 2f * halfAngle * (i + 1f) / segments;
            final float middle = (a0 + a1) * .5f;
            final float facing = (float) Math.cos(middle - centerAngle);
            final float edgeFade = giftLightSmoothstep(edge, 1f, facing);
            final int alpha = Math.round(255f * Utilities.clamp01(intensity * edgeFade));
            if (alpha <= 0) continue;
            profileGiftLightPaint.setColor(Color.argb(alpha, (int) red, (int) green, (int) blue));
            // Adjacent segment angles are bit-identical. Reuse only a
            // previously emitted endpoint, never a point across an alpha gap.
            final boolean contiguous = previousDrawnSegment == i - 1;
            final float x0 = contiguous ? previousDrawnX : cx + (float) Math.cos(a0) * radius;
            final float y0 = contiguous ? previousDrawnY : cy + (float) Math.sin(a0) * radius;
            final float x1 = cx + (float) Math.cos(a1) * radius;
            final float y1 = cy + (float) Math.sin(a1) * radius;
            canvas.drawLine(x0, y0, x1, y1, profileGiftLightPaint);
            previousDrawnSegment = i;
            previousDrawnX = x1;
            previousDrawnY = y1;
        }
    }

    private void prepareGiftFrames() {
        framesPrepared = false;
        for (Gift gift : gifts) {
            gift.frameValid = false;
            gift.frameDrawn = false;
            gift.bounds.setEmpty();
        }
        if (isProfileGiftFrameUnavailable() || !supportsProfileGiftOrbits() || gifts.isEmpty()) return;

        final float realX = avatarContainer.getX();
        final float realY = avatarContainer.getY();
        final float realW = (avatarContainer.getWidth()) * avatarContainer.getScaleX();
        final float realH = (avatarContainer.getHeight()) * avatarContainer.getScaleY();

        final float sz = dpf2(60);
        final float ax = Math.min(realX, (getWidth() - sz) / 2f);
        final float ay = Math.max(realY, (maxExpandY - sz) / 2f);
        final float aw = Math.max(realW, sz);
        final float ah = Math.max(realH, sz);


        final float acx = ax + aw / 2.0f;
        final float acy = ay + ah / 2.0f;

        final float realCX = realX + realW / 2.0f;
        final float realCY = realY + realH / 2.0f;

        float closedAlpha = Utilities.clamp01((expandY - (AndroidUtilities.statusBarHeight + ActionBar.getCurrentActionBarHeight())) / dp(50));
        // Match ProfileGiftOrbitsGates: the photo sends gifts scattering off
        // screen, then fades them only after they have travelled outwards.
        float photoScatter = Utilities.clamp01((Utilities.clamp01(expandProgress) - (expandIsRising ? .02f : .05f)) / (expandIsRising ? .23f : .55f));
        photoScatter = photoScatter * photoScatter * (3f - 2f * photoScatter);
        float openingFade = Utilities.clamp01((expandProgress - .02f) / .18f);
        openingFade = openingFade * openingFade * (3f - 2f * openingFade);
        // iOS collapse.suction ramps linearly from zero to 135pt, then its
        // orbit gate smooths the first 70% of that interval.
        final float pageSuction = Utilities.clamp01(profileScroll / dp(135f));
        float suction = Utilities.clamp01(pageSuction / .7f);
        suction = suction * suction * (3f - 2f * suction);
        suction = isOpening ? 1f - collapseProgress : suction;
        final boolean reduceMotion = isReducedMotionEnabled();
        final boolean staticProfileV2Motion = profileV2SplitLayerParent != null && reduceMotion;
        final float visibleGroove = reduceMotion ? 0f : getVisibleMusicGroove();
        notifyMusicGrooveChanged();

        boolean animateVisibleGifts = false;
        final long frameTime = SystemClock.uptimeMillis();
        final float spinDt = lastSpinFrameTime == 0L ? 0f : Math.min(.04f, Math.max(0f, (frameTime - lastSpinFrameTime) / 1000f));
        lastSpinFrameTime = frameTime;
        final float orbitDt = lastOrbitFrameTime == 0L ? 0f : Math.min(1f / 30f, Math.max(0f, (frameTime - lastOrbitFrameTime) / 1000f));
        lastOrbitFrameTime = frameTime;
        if (!reduceMotion) {
            giftAnimationTime += orbitDt;
        }
        int presentGiftCount = 0;
        for (Gift gift : gifts) {
            if (!gift.leaving) presentGiftCount++;
        }
        final float crowdTarget = presentGiftCount <= 3 ? 1f : Math.max(.5f, .92f - .06f * (presentGiftCount - 4));
        if (reduceMotion) {
            orbitCrowdScale = crowdTarget;
            spinVelocity = 0f;
        } else {
            orbitCrowdScale += (crowdTarget - orbitCrowdScale) * (1f - (float) Math.exp(-orbitDt / .4f));
        }
        final float spinOffsetBeforeStep = spinOffset;
        if (!spinning && !spinGesture && Math.abs(spinVelocity) > .01f) {
            spinOffset += spinVelocity * spinDt;
            spinVelocity *= (float) Math.exp(-spinDt / .55f);
            animateVisibleGifts = true;
        }
        if (Math.abs(spinVelocity) <= .01f && !spinning) {
            spinVelocity = 0f;
        }
        final float spinStep = spinOffset - spinOffsetBeforeStep;
        ArrayList<Gift> finishedLeavingGifts = null;
        for (int i = 0; i < gifts.size(); ++i) {
            final Gift gift = gifts.get(i);
            if (reduceMotion) {
                // This mode has no idle orbit redraw. A first frame can have dt == 0,
                // so never depend on a later frame to make a gift appear or leave.
                gift.presence = gift.leaving ? 0f : 1f;
                gift.presenceVelocity = 0f;
            } else if (orbitDt > 0f) {
                final float presenceDt = Math.min(1f / 30f, orbitDt);
                final float presenceTarget = gift.leaving ? 0f : 1f;
                final float presenceDamping = gift.leaving ? 14f : 9.5f;
                gift.presenceVelocity += (160f * (presenceTarget - gift.presence) - presenceDamping * gift.presenceVelocity) * presenceDt;
                gift.presence += gift.presenceVelocity * presenceDt;
                if (gift.leaving) {
                    gift.presence = Math.max(0f, gift.presence);
                }
            }
            if (gift.leaving && gift.presence < .02f) {
                if (finishedLeavingGifts == null) {
                    finishedLeavingGifts = new ArrayList<>();
                }
                finishedLeavingGifts.add(gift);
            }
            float scale = 1f;
            final int orbitPosition = gift.position >= 0 ? gift.position : i;
            final int orbitSlot = orbitPosition % 3;
            final int orbitRingIndex = orbitSlot == 0 ? 1 : orbitSlot == 1 ? 0 : 2;
            if (reduceMotion) {
                gift.scatter = photoScatter;
                gift.scatterVelocity = 0f;
                gift.scatterInitialized = true;
            } else if (!gift.scatterInitialized) {
                gift.scatter = photoScatter;
                gift.scatterVelocity = 0f;
                gift.scatterInitialized = true;
            } else if (orbitDt > 0f) {
                final boolean scatteringOut = photoScatter > .5f;
                final float duration = scatteringOut ? .3f + .03f * orbitRingIndex : .6f + .07f * orbitRingIndex;
                final float bounce = scatteringOut ? 0f : .3f;
                final double omega = 2.0 * Math.PI / duration;
                final double dampingRatio = 1.0 - bounce;
                final double offset = gift.scatter - photoScatter;
                if (dampingRatio < 1.0) {
                    final double dampedOmega = omega * Math.sqrt(1.0 - dampingRatio * dampingRatio);
                    final double decay = Math.exp(-dampingRatio * omega * orbitDt);
                    final double a = offset;
                    final double b = (gift.scatterVelocity + dampingRatio * omega * offset) / dampedOmega;
                    final double cosine = Math.cos(dampedOmega * orbitDt);
                    final double sine = Math.sin(dampedOmega * orbitDt);
                    gift.scatter = (float) (photoScatter + decay * (a * cosine + b * sine));
                    gift.scatterVelocity = (float) (decay * ((b * dampedOmega - dampingRatio * omega * a) * cosine - (a * dampedOmega + dampingRatio * omega * b) * sine));
                } else {
                    final double decay = Math.exp(-omega * orbitDt);
                    final double a = offset;
                    final double b = gift.scatterVelocity + omega * offset;
                    gift.scatter = (float) (photoScatter + (a + b * orbitDt) * decay);
                    gift.scatterVelocity = (float) ((b - omega * (a + b * orbitDt)) * decay);
                }
            }
            final float scatter = Utilities.clamp01(gift.scatter);
            float goneFade = Utilities.clamp01((scatter - .25f) / .45f);
            goneFade = goneFade * goneFade * (3f - 2f * goneFade);
            final float photoFadeTarget = expandIsRising ? Math.max(openingFade, goneFade) : goneFade;
            if (reduceMotion) {
                gift.photoVanish = photoFadeTarget;
                gift.photoVanishInitialized = true;
            } else if (!gift.photoVanishInitialized || photoFadeTarget > gift.photoVanish) {
                gift.photoVanish = photoFadeTarget;
                gift.photoVanishInitialized = true;
            } else if (orbitDt > 0f) {
                gift.photoVanish = Math.max(photoFadeTarget, gift.photoVanish - orbitDt * 6f);
            }
            final float photoFade = gift.photoVanish;
            float alpha = (1f - photoFade) * (1.0f - actionBarProgress) * closedAlpha;
            final float dragScaleTarget = (gift == pressedGift || gift.dragging) ? 3f : 1f;
            if (staticProfileV2Motion) {
                gift.settleReducedProfileV2Motion(gift == pressedGift || gift.dragging);
            } else {
                gift.reducedMotionStoppedDrawable = null;
            }
            if (reduceMotion) {
                gift.dragScale = dragScaleTarget;
                gift.dragScaleVelocity = 0f;
            } else if (orbitDt > 0f) {
                gift.dragScaleVelocity += (200f * (dragScaleTarget - gift.dragScale) - 15f * gift.dragScaleVelocity) * orbitDt;
                gift.dragScale += gift.dragScaleVelocity * orbitDt;
            }

            final float orbitRadius;
            final float orbitTilt;
            final float orbitRoll;
            final float giftRadius;
            switch (orbitSlot) {
                case 0:
                    orbitRadius = dp(138f);
                    orbitTilt = (float) Math.toRadians(26);
                    orbitRoll = (float) Math.toRadians(-10);
                    giftRadius = dp(26f);
                    break;
                case 1:
                    orbitRadius = dp(96f);
                    orbitTilt = (float) Math.toRadians(30);
                    orbitRoll = (float) Math.toRadians(14);
                    giftRadius = dp(30f);
                    break;
                default:
                    orbitRadius = dp(176f);
                    orbitTilt = (float) Math.toRadians(22);
                    orbitRoll = (float) Math.toRadians(6);
                    giftRadius = dp(22f);
                    break;
            }
            final float groove = visibleGroove;
            // iOS adds its music groove to the 0.35 rad/s cruise in proportion to live audio energy.
            final float baseOrbitSpeed = reduceMotion ? 0f : .35f + .1225f * groove * musicEnergy;
            final float baseAngle = .6f + orbitSlot * (float) (Math.PI * 2.0 / 3.0)
                    + (orbitPosition / 3) * (float) Math.PI;
            final boolean orbitHeld = gift == pressedGift || gift.dragging;
            if (!gift.orbitAngleInitialized) {
                gift.orbitAngle = baseAngle;
                gift.orbitAngleInitialized = true;
            } else if (!orbitHeld && orbitDt > 0f) {
                // Integrate the changing music speed; multiplying uptime by the current speed made the orbit jump
                // whenever the beat energy changed.
                gift.orbitAngle += baseOrbitSpeed * orbitDt;
            }
            if (orbitHeld) {
                // A grabbed drop stays on its own phase while the other rings
                // continue spinning. Its stored speed is relative to the cruise.
                // An actual drag release still sets its new tangent velocity.
                gift.orbitOffset -= spinStep;
                gift.orbitSpeed = -baseOrbitSpeed;
            } else {
                gift.orbitOffset += gift.orbitSpeed * orbitDt;
                gift.orbitSpeed *= (float) Math.exp(-orbitDt / .9f);
            }
            final float angle = gift.orbitAngle + spinOffset + gift.orbitOffset;
            gift.frameOrbitAngle = angle;
            gift.frameOrbitSpeed = baseOrbitSpeed;
            gift.orbitRadius = orbitRadius;
            gift.orbitTilt = orbitTilt;
            gift.orbitRoll = orbitRoll;
            gift.orbitCenterX = acx;
            gift.orbitCenterY = acy;
            final float orbitX = (float) Math.cos(angle) * orbitRadius;
            final float orbitY = (float) Math.sin(angle) * orbitRadius * (float) Math.sin(orbitTilt);
            float gx = acx + orbitX * (float) Math.cos(orbitRoll) - orbitY * (float) Math.sin(orbitRoll);
            float gy = acy + orbitX * (float) Math.sin(orbitRoll) + orbitY * (float) Math.cos(orbitRoll);
            gift.frameHomeX = gx;
            gift.frameHomeY = gy;
            if (gift.returning && !gift.dragging && orbitDt > 0f) {
                final float springDamping = reduceMotion ? 2.2f * (float) Math.sqrt(90f) : 9f;
                gift.offsetVelocityX += (-90f * gift.offsetX - springDamping * gift.offsetVelocityX) * orbitDt;
                gift.offsetVelocityY += (-90f * gift.offsetY - springDamping * gift.offsetVelocityY) * orbitDt;
                gift.offsetX += gift.offsetVelocityX * orbitDt;
                gift.offsetY += gift.offsetVelocityY * orbitDt;
                gift.stretchX = AndroidUtilities.lerp(gift.stretchX, 1f, Math.min(1f, orbitDt * 8f));
                gift.stretchY = AndroidUtilities.lerp(gift.stretchY, 1f, Math.min(1f, orbitDt * 8f));
                final boolean backOnRing = Math.hypot(gift.offsetX, gift.offsetY) < dp(3f)
                        && Math.hypot(gift.offsetVelocityX, gift.offsetVelocityY) < dp(30f);
                if (backOnRing) {
                    gift.launched = false;
                }
                if (backOnRing
                        && Math.abs(gift.dragScale - 1f) < .015f
                        && Math.abs(gift.dragScaleVelocity) < .1f) {
                    gift.offsetX = gift.offsetY = gift.offsetVelocityX = gift.offsetVelocityY = 0f;
                    gift.returning = false;
                    gift.dragScale = gift.stretchX = gift.stretchY = 1f;
                    gift.dragScaleVelocity = 0f;
                } else {
                    animateVisibleGifts = true;
                }
            }
            gx += gift.offsetX;
            gy += gift.offsetY;
            gift.frameOrbitX = gx;
            gift.frameOrbitY = gy;
            final float normalizedDepth = (float) Math.sin(angle) * (float) Math.cos(orbitTilt);
            final boolean heldGift = gift == pressedGift || gift.dragging;
            final float depth = heldGift ? dp(500f) : normalizedDepth * orbitRadius;
            final float lift = Utilities.clamp01((gift.dragScale - 1f) * .5f);
            float orbitScale = (giftRadius * 2f / dp(54f)) * (1f + .32f * normalizedDepth * (1f - lift)) * orbitCrowdScale;
            gift.frameOrbitRadius = giftRadius * orbitCrowdScale * (1f + 2f * lift)
                    * (1f + .32f * normalizedDepth * (1f - lift)) * Math.max(0f, gift.presence);
            final float scatterDx = gx - acx;
            final float scatterDy = gy - acy;
            final float scatterLength = Math.max(dp(1f), (float) Math.hypot(scatterDx, scatterDy));
            gx += scatterDx / scatterLength * dp(300f) * gift.scatter;
            gy += scatterDy / scatterLength * dp(300f) * gift.scatter;
            scale *= 1f - .2f * scatter;
            final float dx = gx - acx;
            final float dy = gy - acy;
            final float delay = .3f * Math.min((float) Math.hypot(dx, dy) / dp(250f), 1f);
            final float sucked = Utilities.clamp01((suction - delay) / (1f - delay));
            final float suctionEase = sucked * sucked;
            final float turn = 1.3f * suctionEase * (dx < 0f ? -1f : 1f);
            final float cosTurn = (float) Math.cos(turn);
            final float sinTurn = (float) Math.sin(turn);
            gx = realCX + (dx * cosTurn - dy * sinTurn) * (1f - suctionEase);
            gy = realCY + (dx * sinTurn + dy * cosTurn) * (1f - suctionEase);
            scale *= 1f - .7f * sucked;
            float giftSuctionFade = Utilities.clamp01((sucked - .8f) / .2f);
            giftSuctionFade = giftSuctionFade * giftSuctionFade * (3f - 2f * giftSuctionFade);
            alpha *= 1f - giftSuctionFade;
            animateVisibleGifts |= alpha > 0.01f && !reduceMotion;
            // After a photo closes, the first capped spring step can still have
            // zero alpha. Continue until the return has settled, rather than
            // waiting for an unrelated layout or drawable invalidation.
            animateVisibleGifts |= !reduceMotion && needsGiftPhotoReturnFrame(
                    photoScatter, gift.scatter, gift.scatterVelocity, photoFade, photoFadeTarget,
                    closedAlpha, suction, actionBarProgress);

            float musicTilt = 0f;
            if (gift.dragging) {
                gx = gift.dragX;
                gy = gift.dragY;
            } else if (supportsProfileGiftOrbits()) {
                final float phase = angle + i * .37f;
                final float beat = (float) Math.sin(phase * 2.15f);
                scale *= 1f + .045f * groove * beat;
                musicTilt = 7f * groove * (float) Math.sin(phase * 1.37f);
            }

            if (gift.dragging) {
                gift.tilt = Math.max(-14f, Math.min(14f, gift.velocityX / dp(24f)));
            } else {
                gift.tilt *= .86f;
            }
            gift.frameX = gx;
            gift.frameY = gy;
            gift.frameScale = scale * orbitScale * gift.dragScale * Math.max(0f, gift.presence);
            gift.frameRotation = staticProfileV2Motion ? 0f : gift.tilt + musicTilt;
            gift.frameAlpha = alpha;
            gift.frameDepth = depth;
            gift.frameNight = staticProfileV2Motion ? 0f : musicNight;
            gift.frameTimeSeconds = reduceMotion ? 0f : giftAnimationTime;
            gift.frameFlowSeconds = reduceMotion ? 0f : giftAnimationTime * .9f;
            gift.frameFront = depth >= 0f;
            gift.frameValid = alpha > 0f;
            gift.frameDrawn = false;
        }
        // The orbit's released drops push one another and the avatar, then carry their
        // collision dents into the liquid-drop shader (ProfileOrbit.strike / push).
        // Transient per-gift targets avoid two arrays on every animation frame.
        // Reset every target before accumulating any pair; gift identities may
        // have been retained, replaced or reordered by the last list refresh.
        for (int i = 0; i < gifts.size(); i++) {
            final Gift gift = gifts.get(i);
            gift.frameSquashTargetX = 0f;
            gift.frameSquashTargetY = 0f;
        }
        for (int i = 0; i < gifts.size(); i++) {
            final Gift a = gifts.get(i);
            if (!a.launched || a == pressedGift || a.dragging || !a.frameValid) continue;
            final float radiusA = a.frameOrbitRadius;
            for (int j = 0; j < gifts.size(); j++) {
                if (i == j) continue;
                final Gift b = gifts.get(j);
                if (b == pressedGift || b.dragging || !b.frameValid) continue;
                final float radiusB = b.frameOrbitRadius;
                final float gap = radiusA + radiusB + dp(4f);
                final float depth = 1f - Math.min(Math.abs(a.frameDepth - b.frameDepth) / (gap * 1.5f), 1f);
                if (depth <= 0f) continue;
                float dx = b.frameOrbitX - a.frameOrbitX;
                float dy = b.frameOrbitY - a.frameOrbitY;
                float distance = (float) Math.hypot(dx, dy);
                if (distance < .01f) {
                    dx = 1f;
                    dy = 0f;
                    distance = .01f;
                }
                final float overlap = gap - distance;
                if (overlap <= 0f) continue;
                final float nx = dx / distance;
                final float ny = dy / distance;
                final float closing = (b.offsetVelocityX - a.offsetVelocityX) * nx
                        + (b.offsetVelocityY - a.offsetVelocityY) * ny;
                final float force = (260f * overlap - 40f * Math.min(closing, 0f)) * depth;
                pushGift(a, -nx * force * .5f, -ny * force * .5f, orbitDt);
                pushGift(b, nx * force * .5f, ny * force * .5f, orbitDt);
                final float dent = Math.min(overlap / Math.max(Math.min(radiusA, radiusB), 1f), .3f);
                a.frameSquashTargetX += nx * dent;
                a.frameSquashTargetY += ny * dent;
                b.frameSquashTargetX -= nx * dent;
                b.frameSquashTargetY -= ny * dent;
            }
            final float avatarRadius = Math.max(dp(30f), Math.min(realW, realH) * .5f);
            if (Math.abs(a.frameDepth) < avatarRadius) {
                final float dx = a.frameOrbitX - acx;
                final float dy = a.frameOrbitY - acy;
                final float distance = Math.max((float) Math.hypot(dx, dy), .01f);
                final float overlap = avatarRadius + radiusA * .7f - distance;
                if (overlap > 0f) {
                    final float nx = dx / distance;
                    final float ny = dy / distance;
                    final float closing = a.offsetVelocityX * nx + a.offsetVelocityY * ny;
                    final float force = 260f * overlap - 40f * Math.min(closing, 0f);
                    pushGift(a, nx * force, ny * force, orbitDt);
                }
            }
        }
        final float squashBlend = 1f - (float) Math.exp(-orbitDt / .08f);
        for (int i = 0; i < gifts.size(); i++) {
            final Gift gift = gifts.get(i);
            gift.squashX += (gift.frameSquashTargetX - gift.squashX) * squashBlend;
            gift.squashY += (gift.frameSquashTargetY - gift.squashY) * squashBlend;
            gift.frameSquashX = gift.squashX;
            gift.frameSquashY = gift.squashY;
        }
        if (finishedLeavingGifts != null) {
            for (Gift gift : finishedLeavingGifts) {
                releaseProfileGiftDrawables(gift, true);
                gifts.remove(gift);
            }
        }
        framesPrepared = true;
        if (animateVisibleGifts && active && supportsProfileGiftOrbits() && isAttachedToWindow()) {
            postInvalidateDelayed(34);
        }
    }

    private static boolean needsGiftPhotoReturnFrame(float photoScatter, float scatter, float scatterVelocity,
                                                       float photoFade, float photoFadeTarget, float closedAlpha,
                                                       float suction, float actionBarProgress) {
        // The photo target below .7 can become visible again. Do not keep the
        // clock running while editing/action mode, fully sucked into the avatar,
        // or settled at a (possibly still invisible) target.
        return photoScatter < .7f && closedAlpha * (1f - actionBarProgress) > .01f
                && suction < 1f
                && (Math.abs(scatter - photoScatter) > .001f
                    || Math.abs(scatterVelocity) > .01f
                    || photoFade - photoFadeTarget > .001f);
    }

    private void pushGift(Gift gift, float forceX, float forceY, float dt) {
        if (dt <= 0f) return;
        final float angle = gift.frameOrbitAngle;
        final float cosAngle = (float) Math.cos(angle);
        final float sinAngle = (float) Math.sin(angle);
        final float cosRoll = (float) Math.cos(gift.orbitRoll);
        final float sinRoll = (float) Math.sin(gift.orbitRoll);
        final float sinTilt = (float) Math.sin(gift.orbitTilt);
        final float tangentX = -sinAngle * gift.orbitRadius * cosRoll - cosAngle * gift.orbitRadius * sinTilt * sinRoll;
        final float tangentY = -sinAngle * gift.orbitRadius * sinRoll + cosAngle * gift.orbitRadius * sinTilt * cosRoll;
        final float tangentLength = Math.max((float) Math.hypot(tangentX, tangentY), 1f);
        final float tx = tangentX / tangentLength;
        final float ty = tangentY / tangentLength;
        final float along = forceX * tx + forceY * ty;
        final float orbitSpeed = Math.max(-8f, Math.min(8f, gift.frameOrbitSpeed + gift.orbitSpeed + along / tangentLength * .5f * dt));
        gift.orbitSpeed = orbitSpeed - gift.frameOrbitSpeed;
        gift.offsetVelocityX += (forceX - tx * along * .5f) * dt;
        gift.offsetVelocityY += (forceY - ty * along * .5f) * dt;
        gift.returning = true;
    }

    private void drawGiftLayer(@NonNull Canvas canvas, boolean front) {
        final int saveCount = canvas.save();
        canvas.clipRect(0, 0, getWidth(), expandY);
        for (int i = 0; i < gifts.size(); i++) {
            Gift next = null;
            for (Gift gift : gifts) {
                if (!gift.frameValid || gift.frameFront != front || gift.frameDrawn) {
                    continue;
                }
                if (next == null || gift.frameDepth < next.frameDepth) {
                    next = gift;
                }
            }
            if (next == null) {
                break;
            }
            if (front) {
                // A pin-list refresh can reorder live Gift instances before the next repaint.
                next.frameFrontDrawOrder = i;
            }
            next.frameDrawn = true;
            next.draw(canvas, next.frameX, next.frameY, next.frameScale, next.stretchX, next.stretchY, next.frameRotation, next.frameAlpha, 1f, next.frameNight);
            // Back-orbit bounds are cleared below for tap exclusion; preserve only
            // whether the drawn body actually intersected this layer's clip.
            next.frameBodyVisible = isGiftBodyInClip(next.bounds);
            if (!front) {
                next.bounds.setEmpty();
            }
        }
        canvas.restoreToCount(saveCount);
    }

    private boolean isGiftBodyInClip(RectF bounds) {
        final float width = getWidth();
        final float height = Math.min(getHeight(), expandY);
        if (!(width > 0f && height > 0f) || bounds.isEmpty()) return false;
        final float centerX = bounds.centerX();
        final float centerY = bounds.centerY();
        final float radiusX = Math.max(1f, bounds.width() * .5f);
        final float radiusY = Math.max(1f, bounds.height() * .5f);
        final float outsideX = Math.max(0f, Math.max(-centerX, centerX - width)) / radiusX;
        final float outsideY = Math.max(0f, Math.max(-centerY, centerY - height)) / radiusY;
        return outsideX * outsideX + outsideY * outsideY < 1f;
    }

    private boolean hasRenderedLiveOrbitGift() {
        for (Gift gift : gifts) {
            if (!gift.leaving && gift.frameValid && gift.frameDrawn
                    && gift.frameAlpha > .01f && gift.frameBodyVisible) {
                return true;
            }
        }
        return false;
    }

    public Gift getGiftUnder(float x, float y) {
        if (!isProfileGiftOwnerCurrent()) return null;
        final float width = getWidth();
        final float height = Math.min(getHeight(), expandY);
        // Match drawGiftLayer's clip: an invisible drop must never own a touch.
        if (!(x >= 0f && x < width && y >= 0f && y < height)) {
            return null;
        }
        Gift hit = null;
        for (Gift gift : gifts) {
            if (gift.leaving || gift.presence <= .5f || !gift.frameFront
                    || !gift.frameValid || !gift.frameDrawn || gift.frameAlpha <= .01f
                    || gift.bounds.isEmpty()) {
                continue;
            }
            final float centerX = gift.bounds.centerX();
            final float centerY = gift.bounds.centerY();
            final float dx = x - centerX;
            final float dy = y - centerY;
            final float radiusX = Math.max(1f, gift.bounds.width() * .5f);
            final float radiusY = Math.max(1f, gift.bounds.height() * .5f);
            // The enlarged target applies only when the actual drop intersects the clip.
            final float outsideX = Math.max(0f, Math.max(-centerX, centerX - width)) / radiusX;
            final float outsideY = Math.max(0f, Math.max(-centerY, centerY - height)) / radiusY;
            if (outsideX * outsideX + outsideY * outsideY >= 1f) {
                continue;
            }
            // ProfileOrbit.hit() accepts touches within 1.1 times the visible drop radius.
            final float hitRadiusX = radiusX * 1.1f;
            final float hitRadiusY = radiusY * 1.1f;
            if (dx * dx / (hitRadiusX * hitRadiusX) + dy * dy / (hitRadiusY * hitRadiusY) <= 1f && (hit == null || gift.frameDepth > hit.frameDepth
                    || (gift.frameDepth == hit.frameDepth && gift.frameFrontDrawOrder > hit.frameFrontDrawOrder))) {
                hit = gift;
            }
        }
        return hit;
    }

    private Gift pressedGift;

    private boolean isProfileGiftGestureEligible() {
        return active && headerAlpha > .01f && supportsProfileGiftOrbits() && expandProgress < .02f
                && profileScroll < dp(18f) && collapseProgress > 0f && actionBarProgress < 1f;
    }

    private void cancelProfileGiftGestureIfHidden() {
        if (!isProfileGiftGestureEligible()) {
            cancelProfileGiftGesture();
        }
    }

    private boolean cancelProfileGiftGesture() {
        final boolean owned = pressedGift != null || gestureOwned || spinGesture || spinning;
        spinning = spinGesture = false;
        spinVelocity = 0f;
        recycleSpinVelocityTracker();
        if (pressedGift != null) {
            final Gift interruptedGift = pressedGift;
            interruptedGift.bounce.setPressed(false);
            if (interruptedGift.dragging) {
                cancelGiftDrag(interruptedGift);
            } else {
                continueGiftReturn(interruptedGift);
            }
            pressedGift = null;
        }
        gestureOwned = gestureDragged = false;
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        if (owned) {
            disallowParentIntercept(false);
            invalidate();
        }
        return owned;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isProfileGiftOwnerCurrent()) {
            final boolean owned = cancelProfileGiftGesture();
            retireProfileGiftOwner();
            return owned;
        }
        final int action = event.getActionMasked();
        // An already-owned sequence must release our tracker/parent lock even if its
        // visibility changed between DOWN and CANCEL (or before the next MOVE/UP).
        if (action == MotionEvent.ACTION_CANCEL || !isProfileGiftGestureEligible()) {
            return cancelProfileGiftGesture();
        }
        if (action == MotionEvent.ACTION_POINTER_UP && (gestureOwned || spinGesture)
                && event.getPointerId(event.getActionIndex()) != activePointerId) {
            return true;
        }
        if (action == MotionEvent.ACTION_DOWN) {
            if (pressedGift != null || gestureOwned || spinGesture || spinning) {
                cancelProfileGiftGesture();
            }
            pressedGift = getGiftUnder(event.getX(), event.getY());
            // The gift layer is drawn above the real music/balance Views.
            // Its blank orbit-spin surface must yield DOWN on an actual pill,
            // while a visibly hit gift still owns its own tap/drag.
            if (pressedGift == null && profileV2PillHitTest != null
                    && profileV2PillHitTest.hit(event.getRawX(), event.getRawY())) {
                cancelProfileGiftGesture();
                return false;
            }
            gestureOwned = pressedGift != null;
            gestureDragged = false;
            spinGesture = pressedGift == null && hasRenderedLiveOrbitGift() && event.getY() >= 0f && event.getY() <= spinAreaBottom;
            spinning = false;
            if (spinVelocityTracker != null) {
                spinVelocityTracker.recycle();
                spinVelocityTracker = null;
            }
            if (spinGesture) {
                spinVelocityTracker = VelocityTracker.obtain();
                spinVelocityTracker.addMovement(event);
            }
            activePointerId = event.getPointerId(0);
            downX = lastX = event.getX();
            downY = lastY = event.getY();
            lastTouchTime = event.getEventTime();
            if (pressedGift != null) {
                pressedGift.bounce.setPressed(true);
                pressedGift.dragOffsetX = pressedGift.bounds.centerX() - downX;
                pressedGift.dragOffsetY = pressedGift.bounds.centerY() - downY;
                pressedGift.velocityX = pressedGift.velocityY = 0;
                pressedGift.returning = false;
                disallowParentIntercept(true);
                return true;
            }
            return spinGesture;
        } else if (action == MotionEvent.ACTION_MOVE && spinGesture) {
            if (spinVelocityTracker != null) {
                spinVelocityTracker.addMovement(event);
            }
            final int pointerIndex = event.findPointerIndex(activePointerId);
            if (pointerIndex < 0) {
                cancelProfileGiftGesture();
                return true;
            }
            final float x = event.getX(pointerIndex);
            final float y = event.getY(pointerIndex);
            if (!spinning) {
                final float dx = x - downX;
                final float dy = y - downY;
                if (Math.hypot(dx, dy) > touchSlop) {
                    if (Math.abs(dx) > Math.abs(dy) * 1.1f) {
                        spinning = true;
                        disallowParentIntercept(true);
                        spinOffset -= dx / dp(138f);
                        final float dt = Math.max(.001f, (event.getEventTime() - lastTouchTime) / 1000f);
                        spinVelocity = Math.max(-8f, Math.min(8f, -dx / dp(138f) / dt));
                    } else {
                        // Let the profile list take a vertical swipe as soon as it wins the direction test.
                        spinGesture = false;
                        disallowParentIntercept(false);
                        recycleSpinVelocityTracker();
                        return false;
                    }
                }
            } else {
                final float dx = x - lastX;
                spinOffset -= dx / dp(138f);
                final float dt = Math.max(.001f, (event.getEventTime() - lastTouchTime) / 1000f);
                spinVelocity = Math.max(-8f, Math.min(8f, -dx / dp(138f) / dt));
            }
            lastX = x;
            lastY = y;
            lastTouchTime = event.getEventTime();
            if (spinning) invalidate();
            return true;
        } else if (action == MotionEvent.ACTION_MOVE && gestureOwned && pressedGift != null) {
            final int pointerIndex = event.findPointerIndex(activePointerId);
            if (pointerIndex < 0) {
                cancelProfileGiftGesture();
                return true;
            }
            final float x = event.getX(pointerIndex);
            final float y = event.getY(pointerIndex);
            if (!gestureDragged && Math.hypot(x - downX, y - downY) > touchSlop) {
                gestureDragged = true;
                pressedGift.dragging = true;
                pressedGift.bounce.setPressed(false);
                disallowParentIntercept(true);
            }
            if (gestureDragged) {
                final float dt = Math.max(.001f, (event.getEventTime() - lastTouchTime) / 1000f);
                final float dx = x - downX;
                final float dy = y - downY;
                // The iOS orbit springs a held gift to three times its resting size.
                pressedGift.stretchX = Math.min(1.52f, 1f + Math.abs(dx) / dp(270f));
                pressedGift.stretchY = Math.min(1.52f, 1f + Math.abs(dy) / dp(270f));
                final float edgeMargin = dp(27f) * .45f;
                pressedGift.dragX = softenDragAxis(x + pressedGift.dragOffsetX, edgeMargin, getWidth() - edgeMargin);
                pressedGift.dragY = softenDragAxis(y + pressedGift.dragOffsetY, edgeMargin, getHeight() - edgeMargin);
                // Release uses finger velocity, as ProfileOrbit.release does. Never mix a
                // softened position with the previous raw pointer: at the edge that invents speed.
                pressedGift.velocityX = (x - lastX) / dt;
                pressedGift.velocityY = (y - lastY) / dt;
                lastX = x;
                lastY = y;
                lastTouchTime = event.getEventTime();
                invalidate();
            }
            return true;
        } else if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) && spinGesture) {
            if (spinVelocityTracker != null) {
                spinVelocityTracker.addMovement(event);
                spinVelocityTracker.computeCurrentVelocity(1000);
                final int pointerIndex = event.findPointerIndex(activePointerId);
                final float fingerVelocityX = pointerIndex >= 0
                        ? spinVelocityTracker.getXVelocity(activePointerId)
                        : spinVelocityTracker.getXVelocity();
                spinVelocity = Math.max(-8f, Math.min(8f, -fingerVelocityX / dp(138f)));
                spinVelocityTracker.recycle();
                spinVelocityTracker = null;
            }
            spinning = spinGesture = false;
            activePointerId = MotionEvent.INVALID_POINTER_ID;
            disallowParentIntercept(false);
            invalidate();
            return true;
        } else if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) && gestureOwned && pressedGift != null) {
            if (action == MotionEvent.ACTION_UP && !gestureDragged) {
                continueGiftReturn(pressedGift);
                onGiftClick(pressedGift);
                pressedGift.bounce.setPressed(false);
            } else {
                final boolean wasDragging = pressedGift.dragging;
                if (wasDragging) {
                    alignGiftToFrontOrbit(pressedGift);
                    beginGiftReturn(pressedGift);
                }
                pressedGift.dragging = false;
                pressedGift.bounce.setPressed(false);
            }
            pressedGift = null;
            gestureOwned = gestureDragged = false;
            activePointerId = MotionEvent.INVALID_POINTER_ID;
            disallowParentIntercept(false);
            invalidate();
            return true;
        }
        return gestureOwned || spinGesture;
    }

    private void disallowParentIntercept(boolean disallow) {
        if (getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(disallow);
        }
    }

    private void recycleSpinVelocityTracker() {
        if (spinVelocityTracker != null) {
            spinVelocityTracker.recycle();
            spinVelocityTracker = null;
        }
    }

    private float softenDragAxis(float value, float minimum, float maximum) {
        if (value < minimum) {
            return minimum - dp(16f) * (float) Math.tanh((minimum - value) / dp(16f));
        }
        if (value > maximum) {
            return maximum + dp(16f) * (float) Math.tanh((value - maximum) / dp(16f));
        }
        return value;
    }

    private void alignGiftToFrontOrbit(Gift gift) {
        float nearestAngle = (float) (Math.PI * .5);
        float nearestDistance = Float.MAX_VALUE;
        for (int step = 0; step <= 72; step++) {
            final float angle = (float) (Math.PI * (.08 + .84 * step / 72.0));
            final float x = gift.orbitCenterX + (float) (Math.cos(angle) * gift.orbitRadius * Math.cos(gift.orbitRoll)
                    - Math.sin(angle) * gift.orbitRadius * Math.sin(gift.orbitTilt) * Math.sin(gift.orbitRoll));
            final float y = gift.orbitCenterY + (float) (Math.cos(angle) * gift.orbitRadius * Math.sin(gift.orbitRoll)
                    + Math.sin(angle) * gift.orbitRadius * Math.sin(gift.orbitTilt) * Math.cos(gift.orbitRoll));
            final float distance = (float) Math.hypot(x - gift.dragX, y - gift.dragY);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearestAngle = angle;
            }
        }
        float angleDelta = nearestAngle - gift.frameOrbitAngle;
        while (angleDelta > Math.PI) angleDelta -= (float) (Math.PI * 2.0);
        while (angleDelta < -Math.PI) angleDelta += (float) (Math.PI * 2.0);
        gift.orbitOffset += angleDelta;
        final float alignedAngle = gift.frameOrbitAngle + angleDelta;
        final float orbitX = (float) Math.cos(alignedAngle) * gift.orbitRadius;
        final float orbitY = (float) Math.sin(alignedAngle) * gift.orbitRadius * (float) Math.sin(gift.orbitTilt);
        final float alignedX = gift.orbitCenterX + orbitX * (float) Math.cos(gift.orbitRoll) - orbitY * (float) Math.sin(gift.orbitRoll);
        final float alignedY = gift.orbitCenterY + orbitX * (float) Math.sin(gift.orbitRoll) + orbitY * (float) Math.cos(gift.orbitRoll);
        gift.offsetX = gift.dragX - alignedX;
        gift.offsetY = gift.dragY - alignedY;

        final float ahead = nearestAngle + .001f;
        final float behind = nearestAngle - .001f;
        final float tangentX = (float) ((Math.cos(ahead) - Math.cos(behind)) * gift.orbitRadius * Math.cos(gift.orbitRoll)
                - (Math.sin(ahead) - Math.sin(behind)) * gift.orbitRadius * Math.sin(gift.orbitTilt) * Math.sin(gift.orbitRoll)) / .002f;
        final float tangentY = (float) ((Math.cos(ahead) - Math.cos(behind)) * gift.orbitRadius * Math.sin(gift.orbitRoll)
                + (Math.sin(ahead) - Math.sin(behind)) * gift.orbitRadius * Math.sin(gift.orbitTilt) * Math.cos(gift.orbitRoll)) / .002f;
        final float tangentLengthSquared = Math.max(1f, tangentX * tangentX + tangentY * tangentY);
        final float alongSpeed = (gift.velocityX * tangentX + gift.velocityY * tangentY) / tangentLengthSquared;
        gift.orbitSpeed = Math.max(-8f, Math.min(8f, alongSpeed)) - gift.frameOrbitSpeed;

        // Match ProfileOrbit.release: the velocity along the ring drives its angular speed;
        // only the perpendicular remainder springs the gift away from the ring.
        gift.offsetVelocityX = gift.velocityX - tangentX * alongSpeed;
        gift.offsetVelocityY = gift.velocityY - tangentY * alongSpeed;
        final float offsetSpeed = (float) Math.hypot(gift.offsetVelocityX, gift.offsetVelocityY);
        final float maxOffsetSpeed = dp(1500f);
        if (offsetSpeed > maxOffsetSpeed) {
            final float scale = maxOffsetSpeed / offsetSpeed;
            gift.offsetVelocityX *= scale;
            gift.offsetVelocityY *= scale;
        }
    }

    private void beginGiftReturn(Gift gift) {
        gift.velocityX = gift.velocityY = 0f;
        gift.returning = true;
        gift.launched = true;
    }

    private void cancelGiftDrag(Gift gift) {
        alignGiftToFrontOrbit(gift);
        gift.offsetVelocityX = gift.offsetVelocityY = 0f;
        gift.velocityX = gift.velocityY = 0f;
        gift.orbitSpeed = -gift.frameOrbitSpeed;
        gift.returning = true;
        gift.launched = false;
        gift.dragging = false;
    }

    private void continueGiftReturn(Gift gift) {
        if (Math.hypot(gift.offsetX, gift.offsetY) > .01f
                || Math.hypot(gift.offsetVelocityX, gift.offsetVelocityY) > .01f) {
            gift.returning = true;
        }
    }

    public void onGiftClick(Gift gift) {
        if (!ensureProfileGiftOwnerCurrent()) return;
        if (!active || !isAttachedToWindow() || !supportsProfileGiftOrbits()
                || !isLiveOrbitGift(gift) || gift.slug == null
                || list == null || list.currentAccount != currentAccount || list.dialogId != dialogId) {
            return;
        }
        new StarGiftSheet(getContext(), currentAccount, dialogId, resourcesProvider)
                .set(gift.slug, gift.uniqueGift, list)
                .show();
    }
}
