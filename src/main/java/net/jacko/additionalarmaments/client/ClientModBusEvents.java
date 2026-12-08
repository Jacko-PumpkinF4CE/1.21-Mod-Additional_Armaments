package net.jacko.additionalarmaments.client;

import net.jacko.additionalarmaments.AdditionalArmaments;
import net.jacko.additionalarmaments.item.ModItems;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterItemDecorationsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client events that fire on the MOD bus. RegisterItemDecorationsEvent is a mod-bus event,
 * so it can't live in ClientEvents (which is subscribed to the FORGE bus).
 */
@Mod.EventBusSubscriber(modid = AdditionalArmaments.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientModBusEvents {

    @SubscribeEvent
    public static void onRegisterItemDecorations(RegisterItemDecorationsEvent event) {
        event.register(ModItems.CRUSHING_PILLAGED_AXE.get(), new CrushingAxeEnergyBar());
        event.register(ModItems.PIERCING_PILLAGED_AXE.get(), new PiercingAxeEnergyBar());
    }
}