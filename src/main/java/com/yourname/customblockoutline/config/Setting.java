package com.yourname.customblockoutline.config;

import com.google.gson.JsonElement;

import java.util.function.BooleanSupplier;

/**
 * Base class for every option shown in the GUI.
 *
 * Ported from the original module's setting base class. Behaviour is unchanged:
 * - holds a name, a description, the current value and the default value
 * - can be reset to its default
 * - can be hidden through a visibility rule (for example "Sparkles" is only
 *   shown while "Orbit Rings" is on and the style is not "Focus")
 * - can be written to and read from JSON for saving the config
 *
 * The original stored the value as a plain Object and cast it at every use.
 * This version is generic instead, which keeps the same behaviour and avoids the casts.
 */
public abstract class Setting<T> {

    private final String name;
    private final String description;
    private final T defaultValue;
    protected T value;

    /** Returns true when the setting should be visible in the GUI. Always visible by default. */
    private BooleanSupplier visibility = () -> true;

    protected Setting(String name, String description, T defaultValue) {
        this.name = name;
        this.description = description;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public T get() {
        return value;
    }

    public void set(T newValue) {
        this.value = newValue;
    }

    public T getDefault() {
        return defaultValue;
    }

    /** Puts the setting back to its default value. */
    public void reset() {
        this.value = defaultValue;
    }

    /** Sets the rule that decides whether this setting is visible. */
    public void setVisibility(BooleanSupplier visibility) {
        this.visibility = visibility;
    }

    public boolean isVisible() {
        return visibility.getAsBoolean();
    }

    /** Converts the current value to JSON for saving. */
    public abstract JsonElement toJson();

    /** Reads a saved value back. Invalid or missing data must leave the current value unchanged. */
    public abstract void fromJson(JsonElement json);
}
