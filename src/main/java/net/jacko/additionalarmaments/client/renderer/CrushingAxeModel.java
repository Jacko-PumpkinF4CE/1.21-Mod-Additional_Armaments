package net.jacko.additionalarmaments.client.renderer;

import net.jacko.additionalarmaments.AdditionalArmaments;
import net.jacko.additionalarmaments.entity.CrushingAxeEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class CrushingAxeModel extends GeoModel<CrushingAxeEntity> {

    @Override
    public ResourceLocation getModelResource(CrushingAxeEntity entity) {
        return ResourceLocation.fromNamespaceAndPath(AdditionalArmaments.MOD_ID,
                "geo/entity/crushing_axe_entity_model.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(CrushingAxeEntity entity) {
        return ResourceLocation.fromNamespaceAndPath(AdditionalArmaments.MOD_ID,
                "textures/entity/crushing_pillaged_axe.png");
    }

    @Override
    public ResourceLocation getAnimationResource(CrushingAxeEntity entity) {
        return ResourceLocation.fromNamespaceAndPath(AdditionalArmaments.MOD_ID,
                "animations/entity/crushing_axe_entity_model.animation.json");
    }
}
