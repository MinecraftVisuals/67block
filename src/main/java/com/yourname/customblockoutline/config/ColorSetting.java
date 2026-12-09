package com.yourname.customblockoutline.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

/**
 * Color option (Color, Accent Color), stored as an ARGB int.
 * The original could follow 67Client's theme color until edited. Your mod has no
 * client theme, so this version is just a plain editable color.
 */
public class ColorSetting extends Setting<Integer> {

    public ColorSetting(String name, String description, int defaultArgb) {
        super(name, description, defaultArgb);
    }

    public int getRed()   { return get() >> 16 & 0xFF; }
    public int getGreen() { return get() >> 8 & 0xFF; }
    public int getBlue()  { return get() & 0xFF; }
    public int getAlpha() { return get() >>> 24 & 0xFF; }

    public void setRed(int r)   { set(get() & 0xFF00FFFF | (r & 0xFF) << 16); }
    public void setGreen(int g) { set(get() & 0xFFFF00FF | (g & 0xFF) << 8); }
    public void setBlue(int b)  { set(get() & 0xFFFFFF00 | b & 0xFF); }

    /** Hex text for the GUI, for example "#FF3E9C". */
    public String toHex() {
        return String.format("#%06X", get() & 0xFFFFFF);
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(value);
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json == null) {
            return;
        }
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber()) {
            value = json.getAsInt();
        } else if (json.isJsonObject()) {
            // The original sometimes saved {"color": n, "followTheme": b}; accept that too.
            JsonObject obj = json.getAsJsonObject();
            if (obj.has("color") && obj.get("color").isJsonPrimitive()
                    && obj.getAsJsonPrimitive("color").isNumber()) {
                value = obj.get("color").getAsInt();
            }
        }
    }
}
