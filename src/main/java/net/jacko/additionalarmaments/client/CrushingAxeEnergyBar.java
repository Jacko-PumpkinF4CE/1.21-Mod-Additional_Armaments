package net.jacko.additionalarmaments.client;

import net.jacko.additionalarmaments.item.custom.CrushingAxeFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.IItemDecorator;

/**
 * Energy bar for the Crushing Pillaged Axe, drawn in the same style as the vanilla
 * durability bar (13px wide, black background, 1px fill).
 *
 * The vanilla durability bar sits on pixel rows 13-14 of the 16px icon, so a second bar
 * can't fit below it. When the durability bar is showing, the energy bar goes just above
 * it (rows 10-11, leaving a 1px gap). When the axe is undamaged and has no durability bar,
 * the energy bar takes the normal bar position (rows 13-14) so it doesn't float.
 */
public class CrushingAxeEnergyBar implements IItemDecorator {

    private static final int BAR_WIDTH = 13;
    private static final int Y_ABOVE_DURABILITY = 11;
    private static final int Y_NORMAL = 13;
    private static final int FILL_COLOR = 0xFFA90030; // ARGB, gold

    @Override
    public boolean render(GuiGraphics guiGraphics, Font font, ItemStack stack, int xOffset, int yOffset) {
        int energy = CrushingAxeFunction.getEnergy(stack);

        int x = xOffset + 2;
        int y = yOffset + (stack.isBarVisible() ? Y_ABOVE_DURABILITY : Y_NORMAL);

        // Background (always drawn, so the bar reads as "empty" at 0 energy)
        guiGraphics.fill(RenderType.guiOverlay(), x, y, x + BAR_WIDTH, y + 2, 0xFF000000);

        int fill = Math.round(BAR_WIDTH * energy / (float) CrushingAxeFunction.MAX_ENERGY);
        if (fill > 0) {
            guiGraphics.fill(RenderType.guiOverlay(), x, y, x + fill, y + 1, FILL_COLOR);
        }

        return false;
    }
}
