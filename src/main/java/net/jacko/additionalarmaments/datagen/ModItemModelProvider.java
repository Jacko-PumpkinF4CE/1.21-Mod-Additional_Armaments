package net.jacko.additionalarmaments.datagen;

import net.jacko.additionalarmaments.AdditionalArmaments;
import net.jacko.additionalarmaments.item.ModItems;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraftforge.client.model.generators.ItemModelBuilder;
import net.minecraftforge.client.model.generators.ItemModelProvider;
import net.minecraftforge.client.model.generators.ModelFile;
import net.minecraftforge.client.model.generators.loaders.SeparateTransformsModelBuilder;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.registries.RegistryObject;

import java.util.LinkedHashMap;

public class ModItemModelProvider extends ItemModelProvider {

    private static LinkedHashMap<ResourceKey<TrimMaterial>, Float> trimMaterials = new LinkedHashMap<>();
    static {
        trimMaterials.put(TrimMaterials.QUARTZ, 0.1F);
        trimMaterials.put(TrimMaterials.IRON, 0.2F);
        trimMaterials.put(TrimMaterials.NETHERITE, 0.3F);
        trimMaterials.put(TrimMaterials.REDSTONE, 0.4F);
        trimMaterials.put(TrimMaterials.COPPER, 0.5F);
        trimMaterials.put(TrimMaterials.GOLD, 0.6F);
        trimMaterials.put(TrimMaterials.EMERALD, 0.7F);
        trimMaterials.put(TrimMaterials.DIAMOND, 0.8F);
        trimMaterials.put(TrimMaterials.LAPIS, 0.9F);
        trimMaterials.put(TrimMaterials.AMETHYST, 1.0F);
    }

    public ModItemModelProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, AdditionalArmaments.MOD_ID, existingFileHelper);
    }

    @Override
    protected void registerModels() {
        basicItem(ModItems.OMINOUS_UPGRADE_TEMPLATE.get());
        trimmedArmorItem(ModItems.HEAVY_BOOTS);

        handheldItem(ModItems.PILLAGED_AXE);
        handheldItem(ModItems.BROKEN_PILLAGED_AXE);

        bigHandheldItem(ModItems.CRUSHING_PILLAGED_AXE);
        bigPiercingAxeItem();   // was: piercingAxeItem();
    }

    private void bigPiercingAxeItem() {
        String itemName = ModItems.PIERCING_PILLAGED_AXE.getId().getPath();
        String altName = itemName + "_alt";

        // Alt (piercing mode) switcher: big_piercing_pillaged_axe_alt.json held, *_alt PNG as the icon
        ModelFile altModel = bigSwitcher(altName, BIG_PREFIX + altName, altName);

        // Normal (hacking mode) switcher, with the same piercing_mode override as before,
        // now pointing at the alt switcher: big_piercing_pillaged_axe.json held
        bigSwitcher(itemName, BIG_PREFIX + itemName, itemName)
                .override()
                .predicate(ResourceLocation.fromNamespaceAndPath(
                        AdditionalArmaments.MOD_ID, "piercing_mode"), 1.0f)
                .model(altModel)
                .end();
    }

    private ItemModelBuilder handheldItem(RegistryObject<Item> item) {
        return withExistingParent(item.getId().getPath(),
                ResourceLocation.parse("item/handheld")).texture("layer0",
                ResourceLocation.fromNamespaceAndPath(AdditionalArmaments.MOD_ID,"item/" + item.getId().getPath()));
    }

    private static final String BIG_PREFIX = "big_";

    /** Builds a switcher model: big held model in hand, flat icon in GUI / on the ground / in frames. */
    private ItemModelBuilder bigSwitcher(String modelName, String heldModelName, String iconTexture) {
        // Hand-written Blockbench model: assets/<modid>/models/item/<heldModelName>.json (not generated)
        ModelFile heldModel = new ModelFile.UncheckedModelFile(
                ResourceLocation.fromNamespaceAndPath(AdditionalArmaments.MOD_ID, "item/" + heldModelName));

        // Flat 16x16 icon, generated inline inside the switcher file
        ItemModelBuilder icon = nested()
                .parent(new ModelFile.UncheckedModelFile(mcLoc("item/generated")))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(AdditionalArmaments.MOD_ID, "item/" + iconTexture));

        return getBuilder(modelName)
                .guiLight(BlockModel.GuiLight.FRONT)
                .customLoader(SeparateTransformsModelBuilder::begin)
                .base(nested().parent(heldModel))
                .perspective(ItemDisplayContext.GUI, icon)
                .perspective(ItemDisplayContext.GROUND, icon)
                .perspective(ItemDisplayContext.FIXED, icon)
                .end();
    }

    private ItemModelBuilder bigHandheldItem(RegistryObject<Item> item) {
        String name = item.getId().getPath();
        return bigSwitcher(name, BIG_PREFIX + name, name);
    }

    private void trimmedArmorItem(RegistryObject<Item> itemRegistryObject) {
        final String MOD_ID = AdditionalArmaments.MOD_ID; // Change this to your mod id

        if(itemRegistryObject.get() instanceof ArmorItem armorItem) {
            trimMaterials.forEach((trimMaterial, value) -> {
                float trimValue = value;

                String armorType = switch (armorItem.getEquipmentSlot()) {
                    case HEAD -> "helmet";
                    case CHEST -> "chestplate";
                    case LEGS -> "leggings";
                    case FEET -> "boots";
                    default -> "";
                };

                String armorItemPath = armorItem.toString();
                String trimPath = "trims/items/" + armorType + "_trim_" + trimMaterial.location().getPath();
                String currentTrimName = armorItemPath + "_" + trimMaterial.location().getPath() + "_trim";
                ResourceLocation armorItemResLoc = ResourceLocation.parse(armorItemPath);
                ResourceLocation trimResLoc = ResourceLocation.parse(trimPath); // minecraft namespace
                ResourceLocation trimNameResLoc = ResourceLocation.parse(currentTrimName);

                // This is used for making the ExistingFileHelper acknowledge that this texture exist, so this will
                // avoid an IllegalArgumentException
                existingFileHelper.trackGenerated(trimResLoc, PackType.CLIENT_RESOURCES, ".png", "textures");

                // Trimmed armorItem files
                getBuilder(currentTrimName)
                        .parent(new ModelFile.UncheckedModelFile("item/generated"))
                        .texture("layer0", armorItemResLoc.getNamespace() + ":item/" + armorItemResLoc.getPath())
                        .texture("layer1", trimResLoc);

                // Non-trimmed armorItem file (normal variant)
                this.withExistingParent(itemRegistryObject.getId().getPath(),
                                mcLoc("item/generated"))
                        .override()
                        .model(new ModelFile.UncheckedModelFile(trimNameResLoc.getNamespace()  + ":item/" + trimNameResLoc.getPath()))
                        .predicate(mcLoc("trim_type"), trimValue).end()
                        .texture("layer0",
                                ResourceLocation.fromNamespaceAndPath(MOD_ID,
                                        "item/" + itemRegistryObject.getId().getPath()));
            });
        }
    }
}
