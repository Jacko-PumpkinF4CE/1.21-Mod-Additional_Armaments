package net.jacko.additionalarmaments.entity;

import net.jacko.additionalarmaments.AdditionalArmaments;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, AdditionalArmaments.MOD_ID);

    public static final RegistryObject<EntityType<CrushingAxeEntity>> CRUSHING_AXE_ENTITY =
            ENTITY_TYPES.register("crushing_axe_entity",
                    () -> EntityType.Builder.<CrushingAxeEntity>of(CrushingAxeEntity::new, MobCategory.MISC)
                            .sized(0.5f, 0.5f)
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .build("crushing_axe_entity"));

    public static void register(IEventBus eventBus) {
        ENTITY_TYPES.register(eventBus);
    }
}