package com.yourname.customblockoutline.render;

import com.yourname.customblockoutline.CustomBlockOutline;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;

/**
 * Follows the targeted block from frame to frame and drives the animation clock.
 *
 * It keeps two targets: the {@link #getCurrent() current} one (assembling) and the
 * {@link #getFading() fading} one (the block you just looked away from, dissolving).
 * Both are drawn, which is what makes the corner pieces assemble and dissolve when
 * you change targets.
 *
 * Ported from the original module's transition tracker. Timings are unchanged:
 * 0.2 s to assemble, 0.16 s to dissolve.
 */
public final class TransitionTracker {

    private static final double ASSEMBLE_SECONDS = 0.2;
    private static final double DISSOLVE_SECONDS = 0.16;
    /** Time step used on the very first frame, when there is no previous frame to compare. */
    private static final double FIRST_FRAME_STEP = 1.0 / 60.0;
    /** Longest time step accepted, so a lag spike does not skip whole animations. */
    private static final double MAX_STEP = 0.1;

    private TargetState current;
    private TargetState fading;
    private Object worldKey;
    private long lastNanos;
    /** Animation clock in seconds, already multiplied by Animation Speed. */
    private double time;

    /** The block being targeted now, or null. */
    public TargetState getCurrent() {
        return current;
    }

    /** The block that was targeted a moment ago and is dissolving, or null. */
    public TargetState getFading() {
        return fading;
    }

    /** Animation clock in seconds. Stops while Animation is Static or speed is 0. */
    public double getTime() {
        return time;
    }

    /** Forgets everything (target, fade and clock). */
    public void reset() {
        this.fading = null;
        this.current = null;
        this.worldKey = null;
        this.lastNanos = 0L;
        this.time = 0.0;
    }

    /**
     * Call once per rendered frame.
     *
     * @param pos      position of the block in the outline, or null when nothing is targeted
     * @param shape    outline shape of that block (an empty shape counts as no target)
     * @param hit      the crosshair hit, or null (for example while a screen is open)
     * @param worldKey any object that changes when the world changes; the tracker resets then
     * @param nanoTime current {@link System#nanoTime()}
     * @param module   the settings
     */
    public void update(BlockPos pos, VoxelShape shape, BlockHitResult hit, Object worldKey,
                       long nanoTime, CustomBlockOutline module) {
        if (this.worldKey != worldKey) {
            reset();
            this.worldKey = worldKey;
        }

        double step = this.lastNanos == 0L
                ? FIRST_FRAME_STEP
                : Math.clamp((nanoTime - this.lastNanos) / 1.0E9, 0.0, MAX_STEP);
        this.lastNanos = nanoTime;

        boolean animating = !module.animation.is("Static") && module.animationSpeed.get() > 0.0;
        boolean transitions = animating && module.transitions.get();
        if (animating) {
            this.time += step * module.animationSpeed.get();
        }

        if (pos != null && shape != null && !shape.isEmpty()) {
            if (this.current == null || !this.current.pos.equals(pos)) {
                // Looking at a new block. If it is the one still fading out, bring it back.
                TargetState revived = this.fading != null && this.fading.pos.equals(pos) ? this.fading : null;
                this.fading = this.current;
                this.current = revived == null ? new TargetState(pos, shape) : revived;
            }
            this.current.update(shape, hit);
            this.current.setProgress(transitions
                    ? Math.min(1.0, this.current.getProgress() + step / ASSEMBLE_SECONDS)
                    : 1.0);
        } else if (this.current != null) {
            this.fading = this.current;
            this.current = null;
        }

        if (this.fading != null) {
            this.fading.setProgress(transitions
                    ? Math.max(0.0, this.fading.getProgress() - step / DISSOLVE_SECONDS)
                    : 0.0);
            if (this.fading.getProgress() <= 0.0) {
                this.fading = null;
            }
        }
    }
}
