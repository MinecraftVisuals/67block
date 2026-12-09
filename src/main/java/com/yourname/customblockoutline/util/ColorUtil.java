package com.yourname.customblockoutline.util;

/**
 * ARGB color helpers used by the renderer and the GUI.
 *
 * Ported from the original module's color utility class. Every formula is unchanged;
 * only the names are readable now. Colors are packed ints: 0xAARRGGBB.
 */
public final class ColorUtil {

    private ColorUtil() {
    }

    // ---- Packing and unpacking ----

    public static int argb(int a, int r, int g, int b) {
        return (a & 0xFF) << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | b & 0xFF;
    }

    /** Fully opaque color from red, green and blue (0-255 each). */
    public static int rgb(int r, int g, int b) {
        return argb(255, r, g, b);
    }

    public static int alpha(int color) {
        return color >>> 24 & 0xFF;
    }

    public static int red(int color) {
        return color >> 16 & 0xFF;
    }

    public static int green(int color) {
        return color >> 8 & 0xFF;
    }

    public static int blue(int color) {
        return color & 0xFF;
    }

    // ---- Alpha ----

    /** Replaces the alpha channel with a 0-255 value. */
    public static int withAlpha(int color, int alpha) {
        return color & 0xFFFFFF | (alpha & 0xFF) << 24;
    }

    /** Replaces the alpha channel with a 0.0-1.0 value. */
    public static int withAlphaFloat(int color, float alpha) {
        return withAlpha(color, (int) (Math.clamp(alpha, 0.0f, 1.0f) * 255.0f + 0.5f));
    }

    // ---- Hue / saturation / value ----

    /** Converts hue (degrees), saturation and value (0..1) to an opaque color. */
    public static int hsvToRgb(float hue, float saturation, float value) {
        float r;
        float g;
        float b;
        hue = (hue % 360.0f + 360.0f) % 360.0f;
        float c = value * saturation;
        float x = c * (1.0f - Math.abs(hue / 60.0f % 2.0f - 1.0f));
        float m = value - c;
        if (hue < 60.0f) {
            r = c;
            g = x;
            b = 0.0f;
        } else if (hue < 120.0f) {
            r = x;
            g = c;
            b = 0.0f;
        } else if (hue < 180.0f) {
            r = 0.0f;
            g = c;
            b = x;
        } else if (hue < 240.0f) {
            r = 0.0f;
            g = x;
            b = c;
        } else if (hue < 300.0f) {
            r = x;
            g = 0.0f;
            b = c;
        } else {
            r = c;
            g = 0.0f;
            b = x;
        }
        return rgb(Math.round((r + m) * 255.0f), Math.round((g + m) * 255.0f), Math.round((b + m) * 255.0f));
    }

    /** Converts a color to {hue in degrees, saturation 0..1, value 0..1}. */
    public static float[] rgbToHsv(int color) {
        float r = red(color) / 255.0f;
        float g = green(color) / 255.0f;
        float b = blue(color) / 255.0f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float delta = max - min;
        float hue = delta == 0.0f ? 0.0f
                : (max == r ? 60.0f * ((g - b) / delta % 6.0f)
                : (max == g ? 60.0f * ((b - r) / delta + 2.0f)
                : 60.0f * ((r - g) / delta + 4.0f)));
        if (hue < 0.0f) {
            hue += 360.0f;
        }
        return new float[]{hue, max == 0.0f ? 0.0f : delta / max, max};
    }

    // ---- Mixing ----

    /** Blends two colors (all four channels). t = 0 gives {@code from}, t = 1 gives {@code to}. */
    public static int lerp(int from, int to, float t) {
        t = Math.clamp(t, 0.0f, 1.0f);
        return argb(
                (int) (alpha(from) + (alpha(to) - alpha(from)) * t),
                (int) (red(from) + (red(to) - red(from)) * t),
                (int) (green(from) + (green(to) - green(from)) * t),
                (int) (blue(from) + (blue(to) - blue(from)) * t));
    }

    /** Moves a color toward white by t (keeps its alpha). */
    public static int lighten(int color, float t) {
        return lerp(color, withAlpha(-1, alpha(color)), t);
    }

    /** Moves a color toward black by t (keeps its alpha). */
    public static int darken(int color, float t) {
        return lerp(color, withAlpha(0xFF000000, alpha(color)), t);
    }

    // ---- Hex text (used by the GUI color editor) ----

    /** Six hex digits without a leading '#', for example "FF3E9C". */
    public static String toHex(int color) {
        return String.format("%06X", color & 0xFFFFFF);
    }

    /** Parses "FF3E9C" or "#FF3E9C" into an opaque color. Returns {@code fallback} if invalid. */
    public static int parseHex(String text, int fallback) {
        String digits = text.startsWith("#") ? text.substring(1) : text;
        if (digits.length() != 6) {
            return fallback;
        }
        try {
            return 0xFF000000 | Integer.parseInt(digits, 16);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
