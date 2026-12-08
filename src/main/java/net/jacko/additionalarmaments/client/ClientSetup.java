package net.jacko.additionalarmaments.client;

import net.jacko.additionalarmaments.AdditionalArmaments;
import net.jacko.additionalarmaments.client.renderer.CrushingAxeRenderer;
import net.jacko.additionalarmaments.entity.ModEntities;
import net.jacko.additionalarmaments.item.ModItems;
import net.jacko.additionalarmaments.item.custom.PiercingAxeFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = AdditionalArmaments.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemProperties.register(
                    ModItems.PIERCING_PILLAGED_AXE.get(),
                    ResourceLocation.fromNamespaceAndPath(AdditionalArmaments.MOD_ID, "piercing_mode"),
                    (stack, level, entity, seed) -> PiercingAxeFunction.getMode(stack) == 1 ? 1.0f : 0.0f
            );
        });
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.CRUSHING_AXE_ENTITY.get(), CrushingAxeRenderer::new);
    }
}