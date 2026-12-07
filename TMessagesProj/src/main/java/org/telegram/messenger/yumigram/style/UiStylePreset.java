package org.telegram.messenger.yumigram.style;

import org.json.JSONObject;

/** A named, local snapshot of one interface profile. It contains no account or theme data. */
public final class UiStylePreset {

    public final String id;
    public final String name;
    public final InterfaceStyle variant;
    public final UiVariantProfile profile;

    public UiStylePreset(String id, String name, InterfaceStyle variant, UiVariantProfile profile) {
        this.id = id;
        this.name = name;
        this.variant = variant;
        this.profile = profile;
    }

    public static UiStylePreset fromJson(JSONObject json) {
        if (json == null || json.optInt("schema", 0) != 1) return null;
        InterfaceStyle style = InterfaceStyle.fromKey(json.optString("variant", null), null);
        String id = json.optString("id", "");
        String name = json.optString("name", "").trim();
        String profileJson = json.optString("profile", "");
        if (style == null || id.isEmpty() || name.isEmpty()
                || !UiVariantProfile.isCompatibleJson(style, profileJson)) return null;
        return new UiStylePreset(id, name, style, UiVariantProfile.fromJson(style, profileJson));
    }

    public JSONObject toJson() {
        JSONObject json = new JSONObject();
        try {
            json.put("schema", 1);
            json.put("id", id);
            json.put("name", name);
            json.put("variant", variant.key);
            json.put("profile", profile.toJson());
        } catch (Exception ignored) {
        }
        return json;
    }
}
