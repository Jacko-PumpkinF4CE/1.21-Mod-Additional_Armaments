package net.jacko.additionalarmaments.item;

import net.jacko.additionalarmaments.AdditionalArmaments;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, AdditionalArmaments.MOD_ID);


    public static final RegistryObject<Item> OMINOUS_UPGRADE_TEMPLATE = ITEMS.register("trial_upgrade_template",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> HEAVY_BOOTS = ITEMS.register("heavy_boots",
            () -> new ArmorItem(ModArmorMaterials.HEAVY_BOOTS_MATERIAL, ArmorItem.Type.BOOTS,
                    new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(18))));

    public static final RegistryObject<Item> PILLAGED_AXE = ITEMS.register("pillaged_axe",
            () -> new AxeItem(ModToolTiers.PILLAGED_BASE, new Item.Properties()
                    .attributes(AxeItem.createAttributes(ModToolTiers.PILLAGED_BASE, 5, -3.0f))));
    public static final RegistryObject<Item> BROKEN_PILLAGED_AXE = ITEMS.register("broken_pillaged_axe",
            () -> new AxeItem(ModToolTiers.PILLAGED_BASE, new Item.Properties()
                    .attributes(AxeItem.createAttributes(ModToolTiers.PILLAGED_BASE, 3, -3.0f))));
    public static final RegistryObject<Item> PIERCING_PILLAGED_AXE = ITEMS.register("piercing_pillaged_axe",
            () -> new AxeItem(ModToolTiers.PILLAGED_BASE, new Item.Properties()
                    .attributes(AxeItem.createAttributes(ModToolTiers.PILLAGED_BASE, 3, -2.9f))));
    public static final RegistryObject<Item> CRUSHING_PILLAGED_AXE = ITEMS.register("crushing_pillaged_axe",
            () -> new AxeItem(ModToolTiers.PILLAGED_BASE, new Item.Properties()
                    .attributes(AxeItem.createAttributes(ModToolTiers.PILLAGED_BASE, 6, -3.2f))));

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
