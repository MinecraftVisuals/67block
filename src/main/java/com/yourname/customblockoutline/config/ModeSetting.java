package com.yourname.customblockoutline.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.List;

/** Pick-one option (Style, Animation). */
public class ModeSetting extends Setting<String> {

    private final List<String> modes;

    public ModeSetting(String name, String description, String defaultValue, String... modes) {
        super(name, description, defaultValue);
        this.modes = List.of(modes);
        if (!this.modes.contains(defaultValue)) {
            throw new IllegalArgumentException("Default '" + defaultValue + "' is not one of the modes of " + name);
        }
    }

    public List<String> getModes() {
        return modes;
    }

    /** True when the current mode equals the given one. */
    public boolean is(String mode) {
        return get().equals(mode);
    }

    /** Moves to the next mode and wraps around at the end. */
    public void cycle() {
        int next = (modes.indexOf(get()) + 1) % modes.size();
        set(modes.get(next));
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(value);
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json != null && json.isJsonPrimitive() && modes.contains(json.getAsString())) {
            value = json.getAsString();
        }
    }
}
