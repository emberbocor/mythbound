package io.github.emberbocor.mythbound.core.client.render;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;

/** A model of an entity, slowly rotating or turned by the player, inside a GUI rectangle (based on the inventory screen preview). */
public final class EntityPreview {
    private EntityPreview() {
    }

    public static void rotating(GuiGraphicsExtractor graphics, LivingEntity entity, int x0, int y0, int x1, int y1, int size) {
        turned(graphics, entity, x0, y0, x1, y1, size, (System.currentTimeMillis() % 9000L) / 9000.0F * 360.0F);
    }

    /** The model turned by {@code angle} degrees (0 faces the viewer). */
    public static void turned(GuiGraphicsExtractor graphics, LivingEntity entity, int x0, int y0, int x1, int y1, int size, float angle) {
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        EntityRenderer<? super LivingEntity, ?> renderer = dispatcher.getRenderer(entity);
        EntityRenderState state = renderer.createRenderState(entity, 1.0F);
        state.shadowPieces.clear();
        state.outlineColor = 0;
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = 180.0F + angle;
            living.yRot = 0.0F;
            living.xRot = 0.0F;
            living.boundingBoxWidth = living.boundingBoxWidth / living.scale;
            living.boundingBoxHeight = living.boundingBoxHeight / living.scale;
            living.scale = 1.0F;
        }
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
        Vector3f translation = new Vector3f(0.0F, state.boundingBoxHeight / 2.0F + 0.0625F, 0.0F);
        graphics.entity(state, size, translation, rotation, null, x0, y0, x1, y1);
    }
}
