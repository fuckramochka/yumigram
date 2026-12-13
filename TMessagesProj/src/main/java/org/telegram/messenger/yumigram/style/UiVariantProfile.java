package org.telegram.messenger.yumigram.style;

import org.json.JSONException;
import org.json.JSONObject;

/** Persistable, theme-independent customization belonging to one interface variant. */
public final class UiVariantProfile {

    public static final int SCHEMA_VERSION = 3;
    private static final int OLDEST_SCHEMA_VERSION = 1;

    public enum Density { COMPACT, COMFORTABLE, SPACIOUS }
    public enum GlassEffects { AUTO, OFF }
    public enum AvatarShape { STYLE_DEFAULT, CIRCLE, SOFT_SQUARE }
    public enum MessageShape { STYLE_DEFAULT, COMPACT, ROUNDED }
    public enum ProfileHeaderStyle { STYLE_DEFAULT, COMPACT, IDENTITY, COVER }
    public enum TextScale {
        COMPACT(0.92f), DEFAULT(1f), LARGE(1.12f);
        public final float multiplier;
        TextScale(float multiplier) { this.multiplier = multiplier; }
    }

    public final InterfaceStyle variant;
    public final Density density;
    public final boolean reducedMotion;
    public final GlassEffects glassEffects;
    public final AvatarShape avatarShape;
    public final MessageShape messageShape;
    public final ProfileHeaderStyle profileHeaderStyle;
    public final TextScale textScale;

    public UiVariantProfile(InterfaceStyle variant, Density density, boolean reducedMotion,
                            GlassEffects glassEffects) {
        this(variant, density, reducedMotion, glassEffects, AvatarShape.STYLE_DEFAULT, MessageShape.STYLE_DEFAULT, ProfileHeaderStyle.STYLE_DEFAULT);
    }

    public UiVariantProfile(InterfaceStyle variant, Density density, boolean reducedMotion,
                            GlassEffects glassEffects, AvatarShape avatarShape) {
        this(variant, density, reducedMotion, glassEffects, avatarShape, MessageShape.STYLE_DEFAULT, ProfileHeaderStyle.STYLE_DEFAULT);
    }

    public UiVariantProfile(InterfaceStyle variant, Density density, boolean reducedMotion,
                            GlassEffects glassEffects, AvatarShape avatarShape, MessageShape messageShape) {
        this(variant, density, reducedMotion, glassEffects, avatarShape, messageShape, ProfileHeaderStyle.STYLE_DEFAULT);
    }

    public UiVariantProfile(InterfaceStyle variant, Density density, boolean reducedMotion,
                            GlassEffects glassEffects, AvatarShape avatarShape, MessageShape messageShape,
                            ProfileHeaderStyle profileHeaderStyle) {
        this(variant, density, reducedMotion, glassEffects, avatarShape, messageShape,
                profileHeaderStyle, TextScale.DEFAULT);
    }

    public UiVariantProfile(InterfaceStyle variant, Density density, boolean reducedMotion,
                            GlassEffects glassEffects, AvatarShape avatarShape, MessageShape messageShape,
                            ProfileHeaderStyle profileHeaderStyle, TextScale textScale) {
        this.variant = variant == null ? InterfaceStyle.YUMI : variant;
        this.density = density == null ? Density.COMFORTABLE : density;
        this.reducedMotion = reducedMotion;
        this.glassEffects = glassEffects == null ? defaultGlassEffects(this.variant) : glassEffects;
        this.avatarShape = avatarShape == null ? AvatarShape.STYLE_DEFAULT : avatarShape;
        this.messageShape = messageShape == null ? MessageShape.STYLE_DEFAULT : messageShape;
        this.profileHeaderStyle = profileHeaderStyle == null ? ProfileHeaderStyle.STYLE_DEFAULT : profileHeaderStyle;
        this.textScale = textScale == null ? TextScale.DEFAULT : textScale;
    }

    public static UiVariantProfile defaults(InterfaceStyle variant) {
        InterfaceStyle style = variant == null ? InterfaceStyle.YUMI : variant;
        return new UiVariantProfile(style, Density.COMFORTABLE, false, defaultGlassEffects(style));
    }

    public UiVariantProfile withDensity(Density value) {
        return new UiVariantProfile(variant, value, reducedMotion, glassEffects, avatarShape, messageShape, profileHeaderStyle, textScale);
    }

    public UiVariantProfile withReducedMotion(boolean value) {
        return new UiVariantProfile(variant, density, value, glassEffects, avatarShape, messageShape, profileHeaderStyle, textScale);
    }

    public UiVariantProfile withGlassEffects(GlassEffects value) {
        return new UiVariantProfile(variant, density, reducedMotion, value, avatarShape, messageShape, profileHeaderStyle, textScale);
    }

    public UiVariantProfile withAvatarShape(AvatarShape value) {
        return new UiVariantProfile(variant, density, reducedMotion, glassEffects, value, messageShape, profileHeaderStyle, textScale);
    }

    public UiVariantProfile withMessageShape(MessageShape value) {
        return new UiVariantProfile(variant, density, reducedMotion, glassEffects, avatarShape, value, profileHeaderStyle, textScale);
    }

    public UiVariantProfile withProfileHeaderStyle(ProfileHeaderStyle value) {
        return new UiVariantProfile(variant, density, reducedMotion, glassEffects, avatarShape, messageShape, value, textScale);
    }

    public UiVariantProfile withTextScale(TextScale value) {
        return new UiVariantProfile(variant, density, reducedMotion, glassEffects, avatarShape, messageShape, profileHeaderStyle, value);
    }

    public String toJson() {
        JSONObject json = new JSONObject();
        try {
            json.put("schema", SCHEMA_VERSION);
            json.put("variant", variant.key);
            json.put("density", density.name().toLowerCase(java.util.Locale.ROOT));
            json.put("reduced_motion", reducedMotion);
            json.put("glass_effects", glassEffects.name().toLowerCase(java.util.Locale.ROOT));
            json.put("avatar_shape", avatarShape.name().toLowerCase(java.util.Locale.ROOT));
            json.put("message_shape", messageShape.name().toLowerCase(java.util.Locale.ROOT));
            json.put("profile_header", profileHeaderStyle.name().toLowerCase(java.util.Locale.ROOT));
            json.put("text_scale", textScale.name().toLowerCase(java.util.Locale.ROOT));
            return json.toString();
        } catch (JSONException ignored) {
            return "{}";
        }
    }

    public static UiVariantProfile fromJson(InterfaceStyle expectedVariant, String value) {
        InterfaceStyle style = expectedVariant == null ? InterfaceStyle.YUMI : expectedVariant;
        UiVariantProfile defaults = defaults(style);
        if (value == null || value.isEmpty()) {
            return defaults;
        }
        try {
            JSONObject json = new JSONObject(value);
            int schema = json.optInt("schema", 0);
            if ((schema < OLDEST_SCHEMA_VERSION || schema > SCHEMA_VERSION)
                    || !style.key.equals(json.optString("variant", ""))) {
                return defaults;
            }
            return new UiVariantProfile(
                    style,
                    enumValue(Density.class, json.optString("density", ""), defaults.density),
                    json.optBoolean("reduced_motion", defaults.reducedMotion),
                    enumValue(GlassEffects.class, json.optString("glass_effects", ""), defaults.glassEffects),
                    enumValue(AvatarShape.class, json.optString("avatar_shape", ""), defaults.avatarShape),
                    enumValue(MessageShape.class, json.optString("message_shape", ""), defaults.messageShape),
                    enumValue(ProfileHeaderStyle.class, json.optString("profile_header", ""), defaults.profileHeaderStyle),
                    enumValue(TextScale.class, json.optString("text_scale", ""), defaults.textScale)
            );
        } catch (Exception ignored) {
            return defaults;
        }
    }

    public static boolean isCompatibleJson(InterfaceStyle expectedVariant, String value) {
        if (value == null || value.length() > 4096) {
            return false;
        }
        try {
            JSONObject json = new JSONObject(value);
            int schema = json.optInt("schema", 0);
            if (schema < OLDEST_SCHEMA_VERSION || schema > SCHEMA_VERSION
                    || expectedVariant != null && !expectedVariant.key.equals(json.optString("variant", ""))
                    || !validEnum(Density.class, json, "density")
                    || !(json.opt("reduced_motion") instanceof Boolean)) return false;
            boolean completeCurrentSchema = schema < SCHEMA_VERSION
                    || json.has("glass_effects") && json.has("avatar_shape") && json.has("message_shape")
                    && json.has("profile_header") && json.has("text_scale");
            return completeCurrentSchema
                    && optionalEnum(GlassEffects.class, json, "glass_effects")
                    && optionalEnum(AvatarShape.class, json, "avatar_shape")
                    && optionalEnum(MessageShape.class, json, "message_shape")
                    && optionalEnum(ProfileHeaderStyle.class, json, "profile_header")
                    && (schema < SCHEMA_VERSION && !json.has("text_scale")
                        || validEnum(TextScale.class, json, "text_scale"));
        } catch (Exception ignored) {
            return false;
        }
    }

    private static <T extends Enum<T>> boolean optionalEnum(Class<T> type, JSONObject json, String key) {
        return !json.has(key) || validEnum(type, json, key);
    }

    private static <T extends Enum<T>> boolean validEnum(Class<T> type, JSONObject json, String key) {
        if (!json.has(key)) return false;
        try {
            Enum.valueOf(type, json.getString(key).toUpperCase(java.util.Locale.ROOT));
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static GlassEffects defaultGlassEffects(InterfaceStyle style) {
        return style == InterfaceStyle.LIQUID_GLASS_IOS ? GlassEffects.AUTO : GlassEffects.OFF;
    }

    private static <T extends Enum<T>> T enumValue(Class<T> type, String value, T fallback) {
        try {
            return Enum.valueOf(type, value.toUpperCase(java.util.Locale.ROOT));
        } catch (Exception ignored) {
            return fallback;
        }
    }
}
