package net.jacko.additionalarmaments.client.renderer;

import net.jacko.additionalarmaments.entity.CrushingAxeEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class CrushingAxeRenderer extends GeoEntityRenderer<CrushingAxeEntity> {

    public CrushingAxeRenderer(EntityRendererProvider.Context context) {
        super(context, new CrushingAxeModel());
    }
}