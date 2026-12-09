package com.yourname.customblockoutline;

import com.yourname.customblockoutline.gui.SettingsScreen;
import com.yourname.customblockoutline.render.BlockSelectorRenderer;
import net.fabricmc.api.ClientModInitializer;
import com.yourname.customblockoutline.config.ConfigManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/**
 * Client entrypoint. Hooks the selector into the world renderer and registers the = key
 * that opens the settings screen.
 */
public class CustomBlockOutlineClient implements ClientModInitializer {

    private static KeyBinding openGuiKey;

    @Override
    public void onInitializeClient() {
        // Load the saved settings, and save them again when the game closes.
        ConfigManager.load();
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> ConfigManager.save());

        // Draw the selector at the end of the main world pass, on top of terrain and entities.
        WorldRenderEvents.END_MAIN.register(CustomBlockOutlineClient::renderSelector);

        // While the module is on, replace the vanilla black outline.
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register(
                (context, outlineRenderState) -> !CustomBlockOutline.get().isEnabled());

        // The = key opens the settings screen. It can be changed in Options > Controls.
        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.customblockoutline.open_gui",
                InputUtil.GLFW_KEY_EQUAL,
                KeyBinding.Category.create(Identifier.of("customblockoutline", "main"))));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openGuiKey.wasPressed()) {
                if (client.currentScreen == null && client.player != null) {
                    client.setScreen(new SettingsScreen());
                }
            }
        });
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
