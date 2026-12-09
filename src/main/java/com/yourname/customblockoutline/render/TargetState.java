package com.yourname.customblockoutline.render;

import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

import java.util.List;

/**
 * Everything the renderer needs to know about one targeted block:
 * its position, its outline shape, the face under the crosshair and the part of the
 * shape (for blocks made of several boxes, like stairs) that the details should hug.
 *
 * Ported from the original module's target-state class. Behaviour is unchanged.
 * It takes the block position and shape directly instead of the vanilla outline
 * state object, so the only code that touches that object is the transition tracker.
 */
public final class TargetState {

    /** The targeted block. */
    public final BlockPos pos;

    private VoxelShape shape;
    private List<Box> boxes;
    /** Bounding box around the whole outline shape, relative to the block. */
    private Box bounds;
    /** The single box of the shape closest to where the crosshair hits. */
    private Box focusBox;
    private Direction face = Direction.UP;
    /** 0 = just appeared (or fully dissolved), 1 = fully assembled. */
    private double progress;

    TargetState(BlockPos pos, VoxelShape shape) {
        this.pos = pos.toImmutable();
        update(shape, null);
    }

    /** Bounding box of the whole outline shape. */
    public Box getBounds() {
        return bounds;
    }

    /** The box of the shape that is closest to the crosshair hit. */
    public Box getFocusBox() {
        return focusBox;
    }

    /** The block face the crosshair is on. */
    public Direction getFace() {
        return face;
    }

    /** Raw 0..1 progress of the assemble / dissolve transition. */
    public double getProgress() {
        return progress;
    }

    /** Progress with an ease-out curve, so pieces fly in fast and settle slowly. */
    public double getEasedProgress() {
        return 1.0 - Math.pow(1.0 - progress, 3.0);
    }

    void setProgress(double progress) {
        this.progress = progress;
    }

    /**
     * Refreshes the shape (if the block changed its outline) and, when the crosshair
     * hit is on this block, the face and the closest box.
     */
    void update(VoxelShape newShape, BlockHitResult hit) {
        if (this.shape != newShape) {
            this.shape = newShape;
            this.boxes = newShape.getBoundingBoxes();
            this.bounds = newShape.getBoundingBox();
            this.focusBox = this.bounds;
        }
        if (hit == null || !hit.getBlockPos().equals(pos)) {
            return;
        }
        this.face = hit.getSide();
        Vec3d local = hit.getPos().subtract(pos.getX(), pos.getY(), pos.getZ());
        double best = Double.POSITIVE_INFINITY;
        for (Box box : boxes) {
            double x = Math.clamp(local.x, box.minX, box.maxX);
            double y = Math.clamp(local.y, box.minY, box.maxY);
            double z = Math.clamp(local.z, box.minZ, box.maxZ);
            // Measure to the side of the box that faces the same way as the hit face.
            switch (face) {
                case DOWN -> y = box.minY;
                case UP -> y = box.maxY;
                case NORTH -> z = box.minZ;
                case SOUTH -> z = box.maxZ;
                case WEST -> x = box.minX;
                case EAST -> x = box.maxX;
            }
            double distance = local.squaredDistanceTo(x, y, z);
            if (distance < best) {
                best = distance;
                this.focusBox = box;
            }
        }
    }
}
