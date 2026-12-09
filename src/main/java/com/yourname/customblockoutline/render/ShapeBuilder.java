package com.yourname.customblockoutline.render;

import com.yourname.customblockoutline.util.ColorUtil;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

/**
 * Generates the actual 3D geometry (as quads) for the selector: tubes, crystals and
 * ring bands. All coordinates are relative to the targeted block's corner.
 *
 * Ported from the original module's mesh builder. The math is unchanged.
 *
 * One instance draws one pass. In the normal pass it builds solid, shaded material.
 * In the glow pass ({@code glowPass == true}) it instead builds soft, fading halos
 * and skips every piece that is not meant to glow.
 */
final class ShapeBuilder {

    static final Vec3d X_AXIS = new Vec3d(1.0, 0.0, 0.0);
    static final Vec3d Y_AXIS = new Vec3d(0.0, 1.0, 0.0);
    static final Vec3d Z_AXIS = new Vec3d(0.0, 0.0, 1.0);

    /** Brightness of each of the 8 sides of a tube, so round things look lit from one direction. */
    private static final double[] SHADE = {0.72, 0.96, 1.0, 0.84, 0.57, 0.43, 0.5, 0.63};

    private final VertexConsumer consumer;
    private final MatrixStack.Entry entry;
    private final boolean glowPass;
    /** Overall opacity of this pass (already includes Opacity, fade and Glow). */
    private final float alphaScale;
    /** The camera position relative to the block corner; glow ribbons turn to face it. */
    private final Vec3d cameraLocal;

    ShapeBuilder(VertexConsumer consumer, MatrixStack.Entry entry, boolean glowPass,
                 float alphaScale, Vec3d cameraLocal) {
        this.consumer = consumer;
        this.entry = entry;
        this.glowPass = glowPass;
        this.alphaScale = alphaScale;
        this.cameraLocal = cameraLocal;
    }

    /** A point on an ellipse: center + a * cos(t) * radiusA + b * sin(t) * radiusB. */
    static Vec3d ellipsePoint(Vec3d center, Vec3d a, Vec3d b, double radiusA, double radiusB, double angle) {
        return center.add(a.multiply(Math.cos(angle) * radiusA)).add(b.multiply(Math.sin(angle) * radiusB));
    }

    // ---- Vertices and quads ----

    private void vertex(Vec3d p, int color, float alpha) {
        consumer.vertex(entry, (float) p.x, (float) p.y, (float) p.z)
                .color(ColorUtil.withAlphaFloat(color, alpha * alphaScale));
    }

    private void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color, float alpha) {
        vertex(a, color, alpha);
        vertex(b, color, alpha);
        vertex(c, color, alpha);
        vertex(d, color, alpha);
    }

    /** A quad whose a/d edge has alpha {@code alphaNear} and whose b/c edge has {@code alphaFar}. */
    private void fadeQuad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color, float alphaNear, float alphaFar) {
        vertex(a, color, alphaNear);
        vertex(b, color, alphaFar);
        vertex(c, color, alphaFar);
        vertex(d, color, alphaNear);
    }

    // ---- Pieces ----

    /**
     * A thin round bar from {@code start} to {@code end}.
     *
     * @param glows true for light inlays that also appear in the glow pass;
     *              false for solid material, which is shaded and skipped in the glow pass
     */
    void tube(Vec3d start, Vec3d end, double radius, int color, boolean glows) {
        if (glowPass && !glows) {
            return;
        }
        Vec3d direction = end.subtract(start);
        if (direction.lengthSquared() < 1.0E-10 || radius < 1.0E-4) {
            return;
        }
        direction = direction.normalize();
        Vec3d side = direction.crossProduct(Math.abs(direction.y) > 0.9 ? X_AXIS : Y_AXIS).normalize();
        Vec3d up = direction.crossProduct(side).normalize();
        if (glowPass) {
            // A flat ribbon on both sides of the bar, turned to face the camera, fading outward.
            Vec3d offset = direction.crossProduct(cameraLocal.subtract(start.lerp(end, 0.5)));
            offset = (offset.lengthSquared() < 1.0E-9 ? side : offset.normalize()).multiply(radius * 4.0 + 0.005);
            fadeQuad(start, start.add(offset), end.add(offset), end, color, 0.22f, 0.0f);
            fadeQuad(end, end.subtract(offset), start.subtract(offset), start, color, 0.22f, 0.0f);
        } else {
            prism(start, end, side, up, radius, color, 1.0f, !glows);
        }
    }

    /** An 8-sided bar with flat end caps. */
    private void prism(Vec3d start, Vec3d end, Vec3d side, Vec3d up, double radius, int color,
                       float alpha, boolean shaded) {
        for (int i = 0; i < 8; i++) {
            Vec3d from = side.multiply(Math.cos(i * (Math.PI * 2) / 8.0) * radius)
                    .add(up.multiply(Math.sin(i * (Math.PI * 2) / 8.0) * radius));
            Vec3d to = side.multiply(Math.cos((i + 1) * (Math.PI * 2) / 8.0) * radius)
                    .add(up.multiply(Math.sin((i + 1) * (Math.PI * 2) / 8.0) * radius));
            int shade = shaded ? ColorUtil.darken(color, (float) (1.0 - SHADE[i])) : color;
            quad(start.add(from), start.add(to), end.add(to), end.add(from), shade, alpha);
            if (glowPass) {
                continue;
            }
            quad(start, start, start.add(to), start.add(from), shade, alpha);
            quad(end, end, end.add(from), end.add(to), shade, alpha);
        }
    }

    /**
     * A small four-sided crystal (two pyramids) around {@code center}. In the glow pass it is
     * a round halo instead.
     *
     * @param axis       direction of the crystal's tip
     * @param a          first direction across the crystal
     * @param b          second direction across the crystal
     * @param radius     half-width
     * @param halfHeight distance from the center to each tip
     * @param phase      rotation around the axis, in radians
     */
    void crystal(Vec3d center, Vec3d axis, Vec3d a, Vec3d b, double radius, double halfHeight,
                 double phase, int color) {
        if (glowPass) {
            for (int i = 0; i < 16; i++) {
                Vec3d from = ellipsePoint(center, a, b, radius * 3.0, radius * 3.0, i * (Math.PI * 2) / 16.0);
                Vec3d to = ellipsePoint(center, a, b, radius * 3.0, radius * 3.0, (i + 1) * (Math.PI * 2) / 16.0);
                fadeQuad(center, from, to, center, color, 0.26f, 0.0f);
            }
            return;
        }
        Vec3d top = center.add(axis.multiply(halfHeight));
        Vec3d bottom = center.subtract(axis.multiply(halfHeight));
        for (int i = 0; i < 4; i++) {
            Vec3d from = ellipsePoint(center, a, b, radius, radius, phase + i * (Math.PI * 2) / 4.0);
            Vec3d to = ellipsePoint(center, a, b, radius, radius, phase + (i + 1) * (Math.PI * 2) / 4.0);
            quad(top, top, from, to, ColorUtil.lighten(ColorUtil.darken(color, i * 0.12f), 0.12f), 1.0f);
            quad(bottom, bottom, to, from, ColorUtil.darken(color, 0.2f + i * 0.1f), 1.0f);
        }
    }

    /**
     * A round bar bent along an elliptical arc, used for the orbit rings and the face reticle.
     *
     * @param a, b        directions spanning the plane of the ellipse
     * @param radiusA     ellipse radius along {@code a}
     * @param radiusB     ellipse radius along {@code b}
     * @param tubeA       bar thickness in the radial direction
     * @param tubeB       bar thickness out of the ring plane
     * @param startAngle  where the arc starts, in radians
     * @param sweep       how far the arc goes, in radians (a full circle is 2 * PI)
     */
    void arcBand(Vec3d center, Vec3d a, Vec3d b, double radiusA, double radiusB, double tubeA,
                 double tubeB, double startAngle, double sweep, int color) {
        Vec3d normal = a.crossProduct(b).normalize();
        int segments = Math.max(3, (int) Math.ceil(Math.abs(sweep) / (Math.PI * 2) * 96.0));
        for (int i = 0; i < segments; i++) {
            double angle0 = startAngle + sweep * i / segments;
            double angle1 = startAngle + sweep * (i + 1) / segments;
            Vec3d p0 = ellipsePoint(center, a, b, radiusA, radiusB, angle0);
            Vec3d p1 = ellipsePoint(center, a, b, radiusA, radiusB, angle1);
            Vec3d radial0 = a.multiply(Math.cos(angle0)).add(b.multiply(Math.sin(angle0)));
            Vec3d radial1 = a.multiply(Math.cos(angle1)).add(b.multiply(Math.sin(angle1)));
            if (glowPass) {
                // A flat ribbon on both sides of the band, fading outward.
                double width = tubeA * 5.0 + 0.008;
                fadeQuad(p0, p0.add(radial0.multiply(width)), p1.add(radial1.multiply(width)), p1,
                        color, 0.2f, 0.0f);
                fadeQuad(p1, p1.subtract(radial1.multiply(width)), p0.subtract(radial0.multiply(width)), p0,
                        color, 0.2f, 0.0f);
                continue;
            }
            for (int j = 0; j < 8; j++) {
                double t0 = j * (Math.PI * 2) / 8.0;
                double t1 = (j + 1) * (Math.PI * 2) / 8.0;
                Vec3d c00 = p0.add(radial0.multiply(Math.cos(t0) * tubeA)).add(normal.multiply(Math.sin(t0) * tubeB));
                Vec3d c01 = p0.add(radial0.multiply(Math.cos(t1) * tubeA)).add(normal.multiply(Math.sin(t1) * tubeB));
                Vec3d c10 = p1.add(radial1.multiply(Math.cos(t0) * tubeA)).add(normal.multiply(Math.sin(t0) * tubeB));
                Vec3d c11 = p1.add(radial1.multiply(Math.cos(t1) * tubeA)).add(normal.multiply(Math.sin(t1) * tubeB));
                int shade = ColorUtil.darken(color, (float) (1.0 - SHADE[j]));
                quad(c00, c01, c11, c10, shade, 1.0f);
                if (i == 0) {
                    quad(p0, p0, c01, c00, shade, 1.0f);
                }
                if (i == segments - 1) {
                    quad(p1, p1, c10, c11, shade, 1.0f);
                }
            }
        }
    }
}
