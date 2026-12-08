package net.jacko.additionalarmaments.client;

import net.jacko.additionalarmaments.item.custom.PiercingAxeFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.IItemDecorator;

/**
 * Energy bar for the Piercing Pillaged Axe, drawn like the vanilla durability bar
 * (13px wide, black background, 1px fill) and positioned the same way as the crushing
 * axe's bar: just above the durability bar with a 1px gap, or in the normal bar spot
 * when the axe is undamaged and has no durability bar.
 */
public class PiercingAxeEnergyBar implements IItemDecorator {

    private static final int BAR_WIDTH = 13;
    private static final int Y_ABOVE_DURABILITY = 11;
    private static final int Y_NORMAL = 13;
    private static final int FILL_COLOR = 0xFFD9531E; // ARGB, burnt orange

    @Override
    public boolean render(GuiGraphics guiGraphics, Font font, ItemStack stack, int xOffset, int yOffset) {
        int energy = PiercingAxeFunction.getEnergy(stack);

        int x = xOffset + 2;
        int y = yOffset + (stack.isBarVisible() ? Y_ABOVE_DURABILITY : Y_NORMAL);

        // Background (always drawn, so the bar reads as "empty" at 0 energy)
        guiGraphics.fill(RenderType.guiOverlay(), x, y, x + BAR_WIDTH, y + 2, 0xFF000000);

        int fill = Math.round(BAR_WIDTH * energy / (float) PiercingAxeFunction.MAX_ENERGY);
        if (fill > 0) {
            guiGraphics.fill(RenderType.guiOverlay(), x, y, x + fill, y + 1, FILL_COLOR);
        }

        return false;
    }
}