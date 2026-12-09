package com.yourname.customblockoutline.gui;

import com.yourname.customblockoutline.CustomBlockOutline;
import com.yourname.customblockoutline.config.BooleanSetting;
import com.yourname.customblockoutline.config.ColorSetting;
import com.yourname.customblockoutline.config.ConfigManager;
import com.yourname.customblockoutline.config.ModeSetting;
import com.yourname.customblockoutline.config.NumberSetting;
import com.yourname.customblockoutline.config.Setting;
import com.yourname.customblockoutline.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * The settings screen (opened with the = key).
 *
 * It is built entirely from the module's settings, so it always shows the original names,
 * descriptions, ranges and visibility rules. The settings are split into the same three
 * groups as the original GUI (Sculpture, Colors, Motion), one tab each:
 * - Style / Animation: click to cycle through the modes
 * - Toggles: click to switch on or off
 * - Numbers: sliders that snap to the setting's step
 * - Colors: a hex field (for example FF3E9C) with a live preview swatch
 *
 * Hover over any setting to read its description.
 */
public class SettingsScreen extends Screen {

    private static final int PANEL_WIDTH = 280;
    private static final int PADDING = 10;
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_GAP = 4;
    private static final int HEADER_HEIGHT = 26;
    private static final int LABEL_WIDTH = 95;
    private static final int SWATCH_SIZE = 20;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int PANEL_FILL = 0xD0101018;
    private static final int PANEL_BORDER = 0xFF3A3A4A;

    private final CustomBlockOutline module = CustomBlockOutline.get();
    private final List<ColorRow> colorRows = new ArrayList<>();

    private CustomBlockOutline.Category tab = CustomBlockOutline.Category.SCULPTURE;
    /** Which settings were visible when the widgets were last built; used to detect changes. */
    private String visibleKey = "";

    private int panelLeft;
    private int panelTop;
    private int panelHeight;

    public SettingsScreen() {
        super(Text.literal("CustomBlockOutline"));
    }

    @Override
    protected void init() {
        rebuild();
    }

    /** The settings of the open tab that are currently allowed to show. */
    private List<Setting<?>> visibleSettings() {
        List<Setting<?>> result = new ArrayList<>();
        for (Setting<?> setting : module.getSettings()) {
            if (module.getCategory(setting) == tab && setting.isVisible()) {
                result.add(setting);
            }
        }
        return result;
    }

    private static String keyOf(List<Setting<?>> settings) {
        StringBuilder key = new StringBuilder();
        for (Setting<?> setting : settings) {
            key.append(setting.getName()).append('|');
        }
        return key.toString();
    }

    /** Throws away every widget and builds them again for the open tab. */
    private void rebuild() {
        clearChildren();
        colorRows.clear();

        List<Setting<?>> settings = visibleSettings();
        visibleKey = keyOf(settings);

        int x = (width - PANEL_WIDTH) / 2 + PADDING;
        int rowWidth = PANEL_WIDTH - PADDING * 2;
        int rowStep = ROW_HEIGHT + ROW_GAP;

        panelHeight = HEADER_HEIGHT + rowStep + settings.size() * rowStep + rowStep + PADDING;
        panelLeft = (width - PANEL_WIDTH) / 2;
        panelTop = Math.max(4, (height - panelHeight) / 2);

        int y = panelTop + HEADER_HEIGHT;

        // Tabs
        CustomBlockOutline.Category[] tabs = CustomBlockOutline.Category.values();
        int tabWidth = (rowWidth - ROW_GAP * (tabs.length - 1)) / tabs.length;
        for (int i = 0; i < tabs.length; i++) {
            CustomBlockOutline.Category category = tabs[i];
            ButtonWidget button = ButtonWidget.builder(Text.literal(category.getLabel()), b -> {
                tab = category;
                rebuild();
            }).dimensions(x + i * (tabWidth + ROW_GAP), y, tabWidth, ROW_HEIGHT).build();
            button.active = category != tab;
            addDrawableChild(button);
        }
        y += rowStep;

        // One row per visible setting
        for (Setting<?> setting : settings) {
            addSettingRow(setting, x, y, rowWidth);
            y += rowStep;
        }

        // Bottom buttons
        int bottomWidth = (rowWidth - ROW_GAP * 2) / 3;
        addDrawableChild(ButtonWidget.builder(
                Text.literal("Module: " + (module.isEnabled() ? "ON" : "OFF")), b -> {
                    module.setEnabled(!module.isEnabled());
                    rebuild();
                }).dimensions(x, y, bottomWidth, ROW_HEIGHT).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Reset All"), b -> {
            for (Setting<?> setting : module.getSettings()) {
                setting.reset();
            }
            rebuild();
        }).dimensions(x + bottomWidth + ROW_GAP, y, bottomWidth, ROW_HEIGHT).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
                .dimensions(x + (bottomWidth + ROW_GAP) * 2, y, bottomWidth, ROW_HEIGHT).build());
    }

    private void addSettingRow(Setting<?> setting, int x, int y, int rowWidth) {
        Tooltip tooltip = Tooltip.of(Text.literal(setting.getDescription()));

        if (setting instanceof ModeSetting mode) {
            ButtonWidget button = ButtonWidget.builder(
                    Text.literal(mode.getName() + ": " + mode.get()), b -> {
                        mode.cycle();
                        rebuild();
                    }).dimensions(x, y, rowWidth, ROW_HEIGHT).build();
            button.setTooltip(tooltip);
            addDrawableChild(button);

        } else if (setting instanceof BooleanSetting toggle) {
            ButtonWidget button = ButtonWidget.builder(
                    Text.literal(toggle.getName() + ": " + (toggle.get() ? "ON" : "OFF")), b -> {
                        toggle.toggle();
                        rebuild();
                    }).dimensions(x, y, rowWidth, ROW_HEIGHT).build();
            button.setTooltip(tooltip);
            addDrawableChild(button);

        } else if (setting instanceof NumberSetting number) {
            SettingSlider slider = new SettingSlider(x, y, rowWidth, ROW_HEIGHT, number);
            slider.setTooltip(tooltip);
            addDrawableChild(slider);

        } else if (setting instanceof ColorSetting color) {
            int fieldX = x + LABEL_WIDTH;
            int fieldWidth = rowWidth - LABEL_WIDTH - SWATCH_SIZE - ROW_GAP;
            TextFieldWidget field = new TextFieldWidget(textRenderer, fieldX, y, fieldWidth, ROW_HEIGHT,
                    Text.literal(color.getName()));
            field.setMaxLength(7);
            field.setTextPredicate(text -> text.matches("#?[0-9a-fA-F]{0,6}"));
            field.setText(ColorUtil.toHex(color.get()));
            // Only apply the color once six valid hex digits are typed.
            field.setChangedListener(text -> {
                int parsed = ColorUtil.parseHex(text, 0);
                if (parsed != 0) {
                    color.set(parsed);
                }
            });
            field.setTooltip(tooltip);
            addDrawableChild(field);
            colorRows.add(new ColorRow(color, x, y, rowWidth));
        }
    }

    @Override
    public void tick() {
        super.tick();
        // Some settings appear or disappear when others change (for example Rainbow hides the colors).
        if (!keyOf(visibleSettings()).equals(visibleKey)) {
            rebuild();
        }
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderBackground(context, mouseX, mouseY, delta);

        int right = panelLeft + PANEL_WIDTH;
        int bottom = panelTop + panelHeight;
        context.fill(panelLeft, panelTop, right, bottom, PANEL_FILL);
        // 1 pixel border
        context.fill(panelLeft, panelTop, right, panelTop + 1, PANEL_BORDER);
        context.fill(panelLeft, bottom - 1, right, bottom, PANEL_BORDER);
        context.fill(panelLeft, panelTop, panelLeft + 1, bottom, PANEL_BORDER);
        context.fill(right - 1, panelTop, right, bottom, PANEL_BORDER);

        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, panelTop + 9, WHITE);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);

        // Labels and preview swatches of the color rows (they do not overlap any widget).
        for (ColorRow row : colorRows) {
            context.drawTextWithShadow(textRenderer, Text.literal(row.setting.getName()),
                    row.x, row.y + 6, WHITE);
            int swatchLeft = row.x + row.width - SWATCH_SIZE;
            context.fill(swatchLeft - 1, row.y - 1, swatchLeft + SWATCH_SIZE + 1, row.y + ROW_HEIGHT + 1, WHITE);
            context.fill(swatchLeft, row.y, swatchLeft + SWATCH_SIZE, row.y + ROW_HEIGHT,
                    0xFF000000 | row.setting.get());
        }
    }

    /** Saves the settings whenever the screen closes (Done, Esc, or anything else). */
    @Override
    public void removed() {
        super.removed();
        ConfigManager.save();
    }

    /** Keep the game running behind the screen so the animation keeps moving. */
    @Override
    public boolean shouldPause() {
        return false;
    }

    private record ColorRow(ColorSetting setting, int x, int y, int width) {
    }

    /** A slider that edits a {@link NumberSetting}; the value snaps to the setting's step. */
    private static final class SettingSlider extends SliderWidget {

        private final NumberSetting setting;

        SettingSlider(int x, int y, int width, int height, NumberSetting setting) {
            super(x, y, width, height, Text.literal(""), setting.getNormalized());
            this.setting = setting;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Text.literal(setting.getName() + ": " + setting.format()));
        }

        @Override
        protected void applyValue() {
            setting.setNormalized(value);
            // Move the handle to the snapped position.
            value = setting.getNormalized();
        }
    }
}
