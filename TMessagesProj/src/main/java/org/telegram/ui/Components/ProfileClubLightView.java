package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Utilities;

/**
 * 1-to-1 Android port of iOS ProfileClubLight.metal / ProfileClubLightView.
 * Renders bass-breathing backdrop dimming, per-gift-drop light pools (2.6x reach),
 * and the avatar beat flash above the colorful header backdrop.
 */
public class ProfileClubLightView extends View {
    public static final int MAX_DROPS = 16;

    private static final String CLUB_LIGHT_AGSL =
            "uniform float4 avatar;\n" +
            "uniform float4 music;\n" +
            "uniform float4 fallback;\n" +
            "uniform int count;\n" +
            "uniform float drops[112];\n" +
            "half4 main(float2 screen) {\n" +
            "  float club = clamp(avatar.w, 0.0, 1.0);\n" +
            "  if (club <= 0.001) {\n" +
            "    return half4(0.0);\n" +
            "  }\n" +
            "  float beat = music.x;\n" +
            "  float bass = music.y;\n" +
            "  float dim = club * (0.5 - 0.14 * bass);\n" +
            "  float3 light = float3(0.0);\n" +
            "  float3 mixed = float3(0.0);\n" +
            "  float total = 0.0;\n" +
            "  for (int i = 0; i < 16; i++) {\n" +
            "    if (i >= count) break;\n" +
            "    int base = i * 7;\n" +
            "    float2 p = float2(drops[base], drops[base + 1]);\n" +
            "    float rr = drops[base + 2];\n" +
            "    if (rr < 0.5) continue;\n" +
            "    float3 tint = float3(drops[base + 3], drops[base + 4], drops[base + 5]);\n" +
            "    float lit = drops[base + 6];\n" +
            "    mixed += tint * rr;\n" +
            "    total += rr;\n" +
            "    float reach = rr * 2.6;\n" +
            "    float2 d = screen - p;\n" +
            "    float far = dot(d, d);\n" +
            "    if (far <= 9.0 * reach * reach) {\n" +
            "      light += tint * exp(-far / (reach * reach)) * (0.1 + 0.32 * lit);\n" +
            "    }\n" +
            "  }\n" +
            "  float3 flashColor = total > 0.0 ? mixed / total : fallback.rgb;\n" +
            "  float r = length(screen - avatar.xy) / max(avatar.z, 1.0);\n" +
            "  if (beat > 0.001 && r < 8.0) {\n" +
            "    light += flashColor * exp(-r * r * 0.2) * 0.22 * beat;\n" +
            "  }\n" +
            "  return half4(half3(light * club), half(dim));\n" +
            "}\n";

    private RuntimeShader shader;
    private final Paint shaderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fallbackDimPaint = new Paint();
    private final Paint fallbackAddPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix fallbackMatrix = new Matrix();

    private float avatarX, avatarY, avatarRadius;
    private float club;
    private float beat, bass;
    private float fallbackR = 1f, fallbackG = 1f, fallbackB = 1f;
    private int dropCount = 0;
    private final float[] drops = new float[MAX_DROPS * 7];
    private float clipBottom = -1f;

    public ProfileClubLightView(Context context) {
        super(context);
        fallbackAddPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                shader = new RuntimeShader(CLUB_LIGHT_AGSL);
                shaderPaint.setShader(shader);
            } catch (Throwable ignore) {
                shader = null;
            }
        }
        setWillNotDraw(false);
    }

    public void setClubState(float club, float beat, float bass, float avatarCx, float avatarCy, float avatarRadius, int fallbackColor, float clipBottom) {
        this.club = Utilities.clamp01(club);
        this.beat = Math.max(0f, beat);
        this.bass = Math.max(0f, bass);
        this.avatarX = avatarCx;
        this.avatarY = avatarCy;
        this.avatarRadius = Math.max(1f, avatarRadius);
        this.fallbackR = Color.red(fallbackColor) / 255f * 0.7f + 0.3f;
        this.fallbackG = Color.green(fallbackColor) / 255f * 0.7f + 0.3f;
        this.fallbackB = Color.blue(fallbackColor) / 255f * 0.7f + 0.3f;
        this.clipBottom = clipBottom;
        setVisibility(this.club > 0.001f ? VISIBLE : GONE);
        if (this.club > 0.001f) {
            invalidate();
        }
    }

    public void clearDrops() {
        dropCount = 0;
    }

    public void addDrop(float x, float y, float radiusTimesAlpha, int color, float lit) {
        if (dropCount >= MAX_DROPS || radiusTimesAlpha < 0.5f) {
            return;
        }
        int base = dropCount * 7;
        drops[base] = x;
        drops[base + 1] = y;
        drops[base + 2] = radiusTimesAlpha;
        drops[base + 3] = Color.red(color) / 255f;
        drops[base + 4] = Color.green(color) / 255f;
        drops[base + 5] = Color.blue(color) / 255f;
        drops[base + 6] = lit;
        dropCount++;
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (club <= 0.001f) {
            return;
        }
        final int width = getWidth();
        final int height = getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        final float drawBottom = clipBottom >= 0f ? Math.min(height, clipBottom) : height;
        if (drawBottom <= 0f) {
            return;
        }

        if (shader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shader.setFloatUniform("avatar", avatarX, avatarY, avatarRadius, club);
            shader.setFloatUniform("music", beat, bass, AndroidUtilities.density, 0f);
            shader.setFloatUniform("fallback", fallbackR, fallbackG, fallbackB, 1f);
            shader.setIntUniform("count", dropCount);
            shader.setFloatUniform("drops", drops);
            canvas.drawRect(0, 0, width, drawBottom, shaderPaint);
            return;
        }

        final float dim = club * (0.5f - 0.14f * bass);
        fallbackDimPaint.setColor(Color.argb(Math.max(0, Math.min(255, Math.round(dim * 255f))), 0, 0, 0));
        canvas.drawRect(0, 0, width, drawBottom, fallbackDimPaint);

        float mixedR = 0f, mixedG = 0f, mixedB = 0f, total = 0f;
        for (int i = 0; i < dropCount; i++) {
            int base = i * 7;
            float px = drops[base];
            float py = drops[base + 1];
            float rr = drops[base + 2];
            float r = drops[base + 3];
            float g = drops[base + 4];
            float b = drops[base + 5];
            float lit = drops[base + 6];
            mixedR += r * rr;
            mixedG += g * rr;
            mixedB += b * rr;
            total += rr;

            float reach = rr * 2.6f;
            float drawR = reach * 2.5f;
            float intensity = (0.1f + 0.32f * lit) * club;
            int centerColor = Color.argb(Math.min(255, Math.round(intensity * 255f)), Math.round(r * 255f), Math.round(g * 255f), Math.round(b * 255f));
            int midColor = Color.argb(Math.min(255, Math.round(intensity * 0.37f * 255f)), Math.round(r * 255f), Math.round(g * 255f), Math.round(b * 255f));
            RadialGradient grad = new RadialGradient(px, py, drawR, new int[]{centerColor, midColor, Color.TRANSPARENT}, new float[]{0f, 0.4f, 1f}, Shader.TileMode.CLAMP);
            fallbackAddPaint.setShader(grad);
            canvas.drawCircle(px, py, drawR, fallbackAddPaint);
        }

        if (beat > 0.001f) {
            float fr = total > 0f ? mixedR / total : fallbackR;
            float fg = total > 0f ? mixedG / total : fallbackG;
            float fb = total > 0f ? mixedB / total : fallbackB;
            float flashR = avatarRadius * 4.5f;
            float intensity = 0.22f * beat * club;
            int centerColor = Color.argb(Math.min(255, Math.round(intensity * 255f)), Math.round(fr * 255f), Math.round(fg * 255f), Math.round(fb * 255f));
            RadialGradient grad = new RadialGradient(avatarX, avatarY, flashR, new int[]{centerColor, Color.TRANSPARENT}, new float[]{0f, 1f}, Shader.TileMode.CLAMP);
            fallbackAddPaint.setShader(grad);
            canvas.drawCircle(avatarX, avatarY, flashR, fallbackAddPaint);
        }
        fallbackAddPaint.setShader(null);
    }
}
