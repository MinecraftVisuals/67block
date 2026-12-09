package com.yourname.customblockoutline.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.function.DoubleFunction;

/**
 * Slider option (Glow, Thickness, Detail Scale, Spacing, Opacity, Animation Speed).
 * Values snap to the step size and stay inside min..max, exactly like the original.
 */
public class NumberSetting extends Setting<Double> {

    private final double min;
    private final double max;
    private final double step;
    private final String suffix;
    private DoubleFunction<String> formatter;

    public NumberSetting(String name, String description, double defaultValue,
                         double min, double max, double step) {
        this(name, description, defaultValue, min, max, step, "");
    }

    public NumberSetting(String name, String description, double defaultValue,
                         double min, double max, double step, String suffix) {
        super(name, description, defaultValue);
        this.min = min;
        this.max = max;
        this.step = step;
        this.suffix = suffix;
    }

    public double getMin() {
        return min;
    }

    public double getMax() {
        return max;
    }

    public double getStep() {
        return step;
    }

    public String getSuffix() {
        return suffix;
    }

    public float asFloat() {
        return get().floatValue();
    }

    public int asInt() {
        return (int) Math.round(get());
    }

    /** Current position as 0..1 across the range (used by the GUI slider). */
    public double getNormalized() {
        return (get() - min) / (max - min);
    }

    /** Sets the value from a 0..1 slider position. */
    public void setNormalized(double t) {
        set(min + (max - min) * Math.clamp(t, 0.0, 1.0));
    }

    /** Snaps to the step, trims floating point noise and clamps to the range. */
    @Override
    public void set(Double newValue) {
        double snapped = Math.round(newValue / step) * step;
        snapped = Math.round(snapped * 1_000_000.0) / 1_000_000.0;
        super.set(Math.clamp(snapped, min, max));
    }

    /** Optional custom text for the GUI. Returns this so it can be chained. */
    public NumberSetting withFormatter(DoubleFunction<String> formatter) {
        this.formatter = formatter;
        return this;
    }

    /** Text shown next to the slider, for example "55%" or "4 cm". */
    public String format() {
        if (formatter != null) {
            return formatter.apply(get());
        }
        double d = get();
        String text;
        if (step >= 1.0 && d == Math.floor(d)) {
            text = Long.toString((long) d);
        } else {
            text = String.valueOf(Math.round(d * 100.0) / 100.0);
            if (text.endsWith(".0")) {
                text = text.substring(0, text.length() - 2);
            }
        }
        return text + suffix;
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(value);
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber()) {
            set(json.getAsDouble());
        }
    }
}
