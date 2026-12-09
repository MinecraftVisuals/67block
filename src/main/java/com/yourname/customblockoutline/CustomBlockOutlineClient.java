package com.yourname.customblockoutline;

import com.yourname.customblockoutline.render.BlockSelectorRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;

/**
 * Client entrypoint. Hooks the selector into the world renderer.
 */
public class CustomBlockOutlineClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // Draw the selector at the end of the main world pass, on top of terrain and entities.
        WorldRenderEvents.END_MAIN.register(CustomBlockOutlineClient::renderSelector);

        // While the module is on, replace the vanilla black outline.
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register(
                (context, outlineRenderState) -> !CustomBlockOutline.get().isEnabled());
    }

    private static void renderSelector(WorldRenderContext context) {
        MatrixStack matrices = context.matrices();
        VertexConsumerProvider consumers = context.consumers();
        if (matrices == null || !(consumers instanceof VertexConsumerProvider.Immediate immediate)) {
            return;
        }
        BlockSelectorRenderer.render(immediate, matrices, context.worldState());
    }
}
