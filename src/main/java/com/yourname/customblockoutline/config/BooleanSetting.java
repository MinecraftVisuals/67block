package com.yourname.customblockoutline.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** On/off option (Rainbow, Transitions, Face Marker, Orbit Rings, Sparkles). */
public class BooleanSetting extends Setting<Boolean> {

    public BooleanSetting(String name, String description, boolean defaultValue) {
        super(name, description, defaultValue);
    }

    public void toggle() {
        set(!get());
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(value);
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isBoolean()) {
            value = json.getAsBoolean();
        }
    }
}
