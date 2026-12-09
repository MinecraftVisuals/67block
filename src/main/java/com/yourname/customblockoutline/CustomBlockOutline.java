package com.yourname.customblockoutline;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.yourname.customblockoutline.config.BooleanSetting;
import com.yourname.customblockoutline.config.ColorSetting;
import com.yourname.customblockoutline.config.ModeSetting;
import com.yourname.customblockoutline.config.NumberSetting;
import com.yourname.customblockoutline.config.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The 3D block selector: holds every option the GUI shows and the renderer reads.
 * Names, descriptions, ranges, defaults and visibility rules match the original module.
 */
public class CustomBlockOutline {

    public static final String NAME = "CustomBlockOutline";
    public static final String DESCRIPTION =
            "3D block selector with sculpted corners, orbital rings and animated light";

    private static final CustomBlockOutline INSTANCE = new CustomBlockOutline();

    public static CustomBlockOutline get() {
        return INSTANCE;
    }

    /** The three groups the GUI sorts settings into. */
    public enum Category {
        MOTION("Motion"),
        COLORS("Colors"),
        SCULPTURE("Sculpture");

        private final String label;

        Category(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    // Must stay above the settings: register() adds to it while the fields below are created.
    private final List<Setting<?>> settings = new ArrayList<>();

    /** The original module starts enabled. */
    private boolean enabled = true;

    // ---- Sculpture ----
    public final ModeSetting style = register(new ModeSetting(
            "Style", "Sculpted corners, orbital gyroscope or compact targeting brackets",
            "Prism", "Prism", "Orbit", "Focus"));

    // ---- Colors ----
    // 0xFFFF3E9C is the original default -49508 (pink); 0xFF73E8FF is -9180929 (light cyan).
    public final ColorSetting color = register(new ColorSetting(
            "Color", "Primary material color", 0xFFFF3E9C));
    public final ColorSetting accent = register(new ColorSetting(
            "Accent Color", "Second color for crystal tips, rings and light inlays", 0xFF73E8FF));
    public final BooleanSetting rainbow = register(new BooleanSetting(
            "Rainbow", "Flow a rainbow through the 3D elements", false));
    public final NumberSetting glow = register(new NumberSetting(
            "Glow", "Soft light around rings and crystal tips", 55.0, 0.0, 100.0, 5.0, "%"));

    // ---- Sculpture ----
    public final NumberSetting thickness = register(new NumberSetting(
            "Thickness", "Thickness of the sculpted 3D material", 2.5, 1.0, 6.0, 0.5));
    public final NumberSetting detailScale = register(new NumberSetting(
            "Detail Scale", "Size of the details; anchors stay aligned to the selected block",
            100.0, 60.0, 150.0, 5.0, "%"));
    public final NumberSetting spacing = register(new NumberSetting(
            "Spacing", "Distance between the block surface and floating details",
            4.0, 1.0, 12.0, 1.0, " cm"));

    // ---- Colors ----
    public final NumberSetting opacity = register(new NumberSetting(
            "Opacity", "Visibility of the selector", 95.0, 20.0, 100.0, 5.0, "%"));

    // ---- Motion ----
    public final ModeSetting animation = register(new ModeSetting(
            "Animation", "Orbit, breathe, flow between colors, or freeze the sculpture",
            "Orbit", "Orbit", "Pulse", "Gradient Flow", "Static"));
    public final NumberSetting animationSpeed = register(new NumberSetting(
            "Animation Speed", "Speed of movement and color flow; zero freezes everything",
            1.0, 0.0, 3.0, 0.1, "x"));
    public final BooleanSetting transitions = register(new BooleanSetting(
            "Transitions", "Corner pieces assemble and dissolve when changing targets", true));

    // ---- Sculpture toggles ----
    public final BooleanSetting faceMarker = register(new BooleanSetting(
            "Face Marker", "A layered reticle on the actual block face under your crosshair", true));
    public final BooleanSetting orbitRings = register(new BooleanSetting(
            "Orbit Rings", "Segmented 3D bands around the selected shape", true));
    public final BooleanSetting sparkles = register(new BooleanSetting(
            "Sparkles", "Small faceted satellites travelling along the bands", true));

    private CustomBlockOutline() {
        // Colors are hidden while Rainbow drives them.
        color.setVisibility(() -> !rainbow.get());
        accent.setVisibility(() -> !rainbow.get());

        // Nothing moves in Static, so speed and transitions make no sense there.
        animationSpeed.setVisibility(() -> !animation.is("Static"));
        transitions.setVisibility(() -> !animation.is("Static") && animationSpeed.get() > 0.0);

        // Focus is the compact bracket style: it has no rings or sparkles.
        orbitRings.setVisibility(() -> !style.is("Focus"));
        sparkles.setVisibility(() -> !style.is("Focus") && orbitRings.get());
    }

    private <T extends Setting<?>> T register(T setting) {
        settings.add(setting);
        return setting;
    }

    /** All settings in the original order. */
    public List<Setting<?>> getSettings() {
        return Collections.unmodifiableList(settings);
    }

    /** Which GUI group a setting belongs to. */
    public Category getCategory(Setting<?> setting) {
        if (setting == animation || setting == animationSpeed || setting == transitions) {
            return Category.MOTION;
        }
        if (setting == color || setting == accent || setting == rainbow
                || setting == glow || setting == opacity) {
            return Category.COLORS;
        }
        return Category.SCULPTURE;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /** Saves the enabled flag and every setting, keyed by setting name. */
    public JsonObject toJson() {
        JsonObject root = new JsonObject();
        root.addProperty("enabled", enabled);
        JsonObject values = new JsonObject();
        for (Setting<?> setting : settings) {
            values.add(setting.getName(), setting.toJson());
        }
        root.add("settings", values);
        return root;
    }

    /** Loads saved data. Missing or invalid entries keep their current value. */
    public void fromJson(JsonObject root) {
        if (root == null) {
            return;
        }
        if (root.has("enabled") && root.get("enabled").isJsonPrimitive()
                && root.getAsJsonPrimitive("enabled").isBoolean()) {
            enabled = root.get("enabled").getAsBoolean();
        }
        if (root.has("settings") && root.get("settings").isJsonObject()) {
            JsonObject values = root.getAsJsonObject("settings");
            for (Setting<?> setting : settings) {
                JsonElement saved = values.get(setting.getName());
                if (saved != null) {
                    setting.fromJson(saved);
                }
            }
        }
    }
}
