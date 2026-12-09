package com.yourname.customblockoutline.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.yourname.customblockoutline.CustomBlockOutline;
import com.yourname.customblockoutline.util.ColorUtil;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

/**
 * Draws the 3D block selector. Call {@link #render} once per frame from
 * {@code WorldRenderEvents.END_MAIN}.
 *
 * Ported from the original module's render class. All formulas, constants and the order
 * of drawing are unchanged; only the names were translated to Yarn.
 *
 * Every frame it draws two passes: the solid material, then (if Glow is above 0) a
 * soft additive glow pass. Each pass draws the dissolving target first, then the current one.
 */
public final class BlockSelectorRenderer {

    private static final double TAU = Math.PI * 2;

    private static final TransitionTracker TRACKER = new TransitionTracker();

    private static RenderLayer materialLayer;
    private static RenderLayer lightLayer;

    private BlockSelectorRenderer() {
    }

    /** Forgets the current target (used when the module is turned off). */
    public static void reset() {
        TRACKER.reset();
    }

    // ---- Render layers ----

    private static void ensureLayers() {
        if (materialLayer != null) {
            return;
        }
        materialLayer = createLayer("block_selector_material", false);
        lightLayer = createLayer("block_selector_light", true);
    }

    /** The light layer adds its color to the screen; the material layer is normal transparency. */
    private static RenderLayer createLayer(String name, boolean additive) {
        RenderPipeline pipeline = RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                .withLocation("customblockoutline/pipeline/" + name)
                .withBlend(additive ? BlendFunction.LIGHTNING : BlendFunction.TRANSLUCENT)
                .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                .withDepthWrite(false)
                .withCull(false)
                .build();
        RenderSetup.Builder setup = RenderSetup.builder(RenderPipelines.register(pipeline));
        if (!additive) {
            setup.translucent();
        }
        return RenderLayer.of("customblockoutline:" + name, setup.build());
    }

    // ---- Per-frame entry point ----

    public static void render(VertexConsumerProvider.Immediate consumers, MatrixStack matrices,
                              WorldRenderState worldState) {
        CustomBlockOutline module = CustomBlockOutline.get();
        MinecraftClient client = MinecraftClient.getInstance();

        if (!module.isEnabled() || client.world == null || client.player == null
                || client.options.hudHidden) {
            TRACKER.reset();
            return;
        }

        BlockHitResult hit = client.crosshairTarget instanceof BlockHitResult blockHit
                && blockHit.getType() == HitResult.Type.BLOCK ? blockHit : null;

        // The selector follows the block under the crosshair, and disappears while a screen is open.
        BlockPos pos = null;
        VoxelShape shape = null;
        if (hit != null && client.currentScreen == null) {
            pos = hit.getBlockPos();
            shape = client.world.getBlockState(pos).getOutlineShape(
                    client.world, pos, ShapeContext.of(client.player));
        }

        TRACKER.update(pos, shape, hit, client.world, System.nanoTime(), module);
        if (TRACKER.getCurrent() == null && TRACKER.getFading() == null) {
            return;
        }

        ensureLayers();
        Vec3d camera = worldState.cameraRenderState.pos;
        drawPass(consumers, matrices, camera, module, materialLayer, false);
        if (module.glow.get() > 0.0) {
            drawPass(consumers, matrices, camera, module, lightLayer, true);
        }
    }

    private static void drawPass(VertexConsumerProvider.Immediate consumers, MatrixStack matrices,
                                 Vec3d camera, CustomBlockOutline module, RenderLayer layer,
                                 boolean glowPass) {
        VertexConsumer buffer = consumers.getBuffer(layer);
        drawTarget(buffer, matrices, camera, module, TRACKER.getFading(), glowPass);
        drawTarget(buffer, matrices, camera, module, TRACKER.getCurrent(), glowPass);
        consumers.draw(layer);
    }

    private static void drawTarget(VertexConsumer buffer, MatrixStack matrices, Vec3d camera,
                                   CustomBlockOutline module, TargetState target, boolean glowPass) {
        if (target == null || target.getProgress() <= 0.001) {
            return;
        }

        double time = TRACKER.getTime();
        double eased = target.getEasedProgress();
        double pulse = module.animation.is("Pulse") ? Math.sin(time * 2.7) : 0.0;
        double detail = module.detailScale.get() / 100.0;
        // Spacing from the block, plus a little extra while the pieces are still flying in.
        double spacing = module.spacing.get() / 100.0 + (1.0 - eased) * 0.14 + pulse * 0.009;
        float alpha = (float) (eased * module.opacity.get() / 100.0 * (0.96 + pulse * 0.04));
        if (glowPass) {
            alpha *= module.glow.asFloat() / 100.0f;
        }

        matrices.push();
        try {
            BlockPos pos = target.pos;
            matrices.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
            ShapeBuilder shapes = new ShapeBuilder(buffer, matrices.peek(), glowPass, alpha,
                    camera.subtract(pos.getX(), pos.getY(), pos.getZ()));

            Box bounds = target.getBounds();
            double thickness = module.thickness.get() * 0.0075 * detail;
            int primary = colorAt(module, time, 0.0);
            int secondary = colorAt(module, time, 1.0);

            drawCorners(shapes, bounds, spacing, thickness, detail, eased, time,
                    module.style.get(), primary, secondary);
            if (module.orbitRings.get() && !module.style.is("Focus")) {
                drawRings(shapes, bounds, spacing, thickness, detail, time, module, primary, secondary);
            }
            if (module.faceMarker.get()) {
                drawFaceMarker(shapes, target, spacing, thickness, detail, eased, time, module,
                        primary, secondary);
            }
        } finally {
            matrices.pop();
        }
    }

    /** The two colors the 3D parts blend between. t is 0 for the primary end and 1 for the accent end. */
    private static int colorAt(CustomBlockOutline module, double time, double t) {
        if (module.rainbow.get()) {
            return ColorUtil.hsvToRgb((float) ((time * 30.0 + t * 120.0) % 360.0), 0.62f, 1.0f);
        }
        float mix = (float) t;
        if (module.animation.is("Gradient Flow")) {
            mix = (float) (0.5 + 0.5 * Math.sin(time * 1.4 + t * Math.PI));
        }
        return ColorUtil.lerp(module.color.get() | 0xFF000000, module.accent.get() | 0xFF000000, mix);
    }

    // ---- Corners (Prism, Orbit and Focus) ----

    private static void drawCorners(ShapeBuilder shapes, Box box, double spacing, double thickness,
                                    double detail, double eased, double time, String style,
                                    int primary, int secondary) {
        double maxArm = style.equals("Focus") ? 0.17 : 0.24;
        double growth = 0.55 + eased * 0.45;
        double armX = Math.min(box.getLengthX() * 0.32, maxArm * detail) * growth;
        double armY = Math.min(box.getLengthY() * 0.32, maxArm * detail) * growth;
        double armZ = Math.min(box.getLengthZ() * 0.32, maxArm * detail) * growth;
        double radius = Math.min(thickness, (Math.min(box.getLengthX(),
                Math.min(box.getLengthY(), box.getLengthZ())) + spacing * 2.0) * 0.17);

        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                for (int k = 0; k < 2; k++) {
                    int signX = i == 0 ? 1 : -1;
                    int signY = j == 0 ? 1 : -1;
                    int signZ = k == 0 ? 1 : -1;
                    Vec3d corner = new Vec3d(
                            i == 0 ? box.minX - spacing : box.maxX + spacing,
                            j == 0 ? box.minY - spacing : box.maxY + spacing,
                            k == 0 ? box.minZ - spacing : box.maxZ + spacing);
                    int color = ColorUtil.lerp(primary, secondary, (i + j + k) / 4.0f);

                    if (style.equals("Orbit")) {
                        // Orbit has no brackets: just a spinning crystal on every corner.
                        shapes.crystal(corner, ShapeBuilder.Y_AXIS, ShapeBuilder.X_AXIS, ShapeBuilder.Z_AXIS,
                                radius * 2.5, radius * 4.8, time * 0.65 + i + k, color);
                        continue;
                    }

                    Vec3d[] armEnds = {
                            corner.add(signX * armX, 0.0, 0.0),
                            corner.add(0.0, signY * armY, 0.0),
                            corner.add(0.0, 0.0, signZ * armZ)
                    };
                    for (Vec3d end : armEnds) {
                        shapes.tube(corner, end, radius, color, false);
                        Vec3d inward = new Vec3d(-signX, -signY, -signZ).normalize().multiply(radius * 0.9);
                        shapes.tube(corner.lerp(end, 0.18).add(inward), corner.lerp(end, 0.86).add(inward),
                                radius * 0.22, secondary, true);
                        shapes.tube(corner.lerp(end, 0.88), end, radius * 1.12,
                                ColorUtil.lighten(secondary, 0.3f), true);
                    }
                    if (style.equals("Focus")) {
                        continue;
                    }
                    shapes.crystal(corner, ShapeBuilder.Y_AXIS, ShapeBuilder.X_AXIS, ShapeBuilder.Z_AXIS,
                            radius * 1.9, radius * 3.4, Math.PI / 4.0, secondary);
                }
            }
        }
    }

    // ---- Orbit rings and sparkles ----

    private static void drawRings(ShapeBuilder shapes, Box box, double spacing, double thickness,
                                  double detail, double time, CustomBlockOutline module,
                                  int primary, int secondary) {
        boolean orbit = module.style.is("Orbit");
        double radiusA = (box.getLengthX() * 0.5 + spacing) * Math.sqrt(2.0);
        double radiusB = (box.getLengthZ() * 0.5 + spacing) * Math.sqrt(2.0);
        Vec3d boxCenter = box.getCenter();
        double spin = module.animation.is("Pulse") ? 0.0 : time * 0.55;
        int ringCount = orbit ? 2 : 1;

        for (int i = 0; i < ringCount; i++) {
            double direction = i == 0 ? 1.0 : -1.0;
            Vec3d center = boxCenter.add(0.0, (i == 0 ? 0.21 : -0.21) * box.getLengthY(), 0.0);
            Vec3d a = new Vec3d(1.0, orbit ? 0.2 * direction : 0.07, 0.0).normalize();
            Vec3d b = a.crossProduct(ShapeBuilder.Y_AXIS).normalize();
            double phase = spin * direction + i * 1.7;
            int color = i == 0 ? primary : secondary;

            // Four segments per ring, each with a thin bright strip on top.
            for (int segment = 0; segment < 4; segment++) {
                double start = phase + segment * TAU / 4.0;
                shapes.arcBand(center, a, b, radiusA, radiusB, thickness * 0.7, thickness * 0.48,
                        start, 1.1938052083641213, color);
                shapes.arcBand(center, a, b, radiusA, radiusB, thickness * 0.23, thickness * 0.68,
                        start, 0.2827433388230814, ColorUtil.lighten(secondary, 0.25f));
            }

            if (!module.sparkles.get()) {
                continue;
            }
            int sparkleCount = orbit ? 3 : 2;
            for (int s = 0; s < sparkleCount; s++) {
                double angle = phase + s * TAU / sparkleCount;
                Vec3d point = ShapeBuilder.ellipsePoint(center, a, b, radiusA, radiusB, angle);
                shapes.crystal(point, ShapeBuilder.Y_AXIS, ShapeBuilder.X_AXIS, ShapeBuilder.Z_AXIS,
                        0.023 * detail, 0.056 * detail, -time + s, secondary);
            }
        }
    }

    // ---- Face marker ----

    private static void drawFaceMarker(ShapeBuilder shapes, TargetState target, double spacing,
                                       double thickness, double detail, double eased, double time,
                                       CustomBlockOutline module, int primary, int secondary) {
        Box box = target.getFocusBox();
        Direction face = target.getFace();
        Vec3d normal = new Vec3d(face.getOffsetX(), face.getOffsetY(), face.getOffsetZ());
        Vec3d a = face.getAxis() == Direction.Axis.Y
                ? ShapeBuilder.X_AXIS
                : normal.crossProduct(ShapeBuilder.Y_AXIS).normalize();
        Vec3d b = normal.crossProduct(a).normalize();

        double depth = extent(box, normal) * 0.5;
        double sizeA = extent(box, a);
        double sizeB = extent(box, b);
        Vec3d center = box.getCenter().add(normal.multiply(depth + 0.012 + spacing * 0.18));

        double radius = Math.min(Math.min(sizeA, sizeB) * 0.32, 0.235 * detail) * (1.12 - 0.12 * eased);
        double bar = Math.min(thickness * 0.52, radius * 0.13);
        double spin = module.animation.is("Pulse") ? 0.0 : time * 0.72;

        // Three arcs on the face, each with a thinner counter-rotating arc just above it.
        for (int i = 0; i < 3; i++) {
            shapes.arcBand(center, a, b, radius, radius, bar, bar * 0.72,
                    spin + i * TAU / 3.0, 1.5079644737231006, primary);
            shapes.arcBand(center.add(normal.multiply(0.012)), a, b, radius * 0.74, radius * 0.74,
                    bar * 0.55, bar * 0.45, -spin * 1.3 + i * TAU / 3.0, 1.0681415022205298, secondary);
        }

        // Twelve small ticks around the outside.
        for (int i = 0; i < 12; i++) {
            double angle = i * TAU / 12.0;
            Vec3d outward = a.multiply(Math.cos(angle)).add(b.multiply(Math.sin(angle)));
            double outer = radius * (i % 3 == 0 ? 1.24 : 1.14);
            shapes.tube(center.add(outward.multiply(radius * 1.05)), center.add(outward.multiply(outer)),
                    bar * 0.27, i % 3 == 0 ? secondary : ColorUtil.darken(primary, 0.2f), true);
        }

        // Crystal in the middle, pointing out of the face.
        double crystal = radius * 0.14;
        shapes.crystal(center.add(normal.multiply(0.014)), normal, a, b, crystal, crystal * 0.65,
                Math.PI / 4.0, ColorUtil.lighten(secondary, 0.25f));
    }

    /** How long the box is along a direction. */
    private static double extent(Box box, Vec3d direction) {
        return Math.abs(direction.x) * box.getLengthX()
                + Math.abs(direction.y) * box.getLengthY()
                + Math.abs(direction.z) * box.getLengthZ();
    }
}
