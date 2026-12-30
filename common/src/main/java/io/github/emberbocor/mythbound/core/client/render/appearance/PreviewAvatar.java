package io.github.emberbocor.mythbound.core.client.render.appearance;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.client.appearance.AppearanceState.Visible;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AbstractSkullBlock;

/** One deferred GUI submission. Start from standing defaults and copy only appearance and equipment. */
final class PreviewAvatar extends AvatarRenderState {
    final @Nullable Visible visible;
    final @Nullable WingMotion.Pose motion;

    PreviewAvatar(LocalPlayer player, boolean equipment, float yaw, float ticks,
                  @Nullable Visible visible, @Nullable WingMotion.Pose motion) {
        this.visible = visible;
        this.motion = motion;
        entityType = EntityType.PLAYER;
        id = player.getId();
        skin = player.getSkin();
        boundingBoxWidth = 0.6F;
        boundingBoxHeight = 1.8F;
        eyeHeight = 1.62F;
        // The GUI faces the avatar. Positive camera yaw turns its front towards screen right.
        bodyRot = 180 - yaw;
        ageInTicks = ticks;
        mainArm = player.getMainArm();
        showHat = player.isModelPartShown(PlayerModelPart.HAT);
        showJacket = player.isModelPartShown(PlayerModelPart.JACKET);
        showLeftPants = player.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG);
        showRightPants = player.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG);
        showLeftSleeve = player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
        showRightSleeve = player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
        if (equipment) copyEquipment(player);
        showCape = equipment && player.isModelPartShown(PlayerModelPart.CAPE) && OriginAppearanceLayer.allowCape(this);
    }

    private static ItemStack armor(LocalPlayer player, EquipmentSlot slot) {
        ItemStack stack = player.getItemBySlot(slot);
        return HumanoidArmorLayer.shouldRender(stack, slot) ? stack.copy() : ItemStack.EMPTY;
    }

    private void copyEquipment(LocalPlayer player) {
        headEquipment = armor(player, EquipmentSlot.HEAD);
        chestEquipment = armor(player, EquipmentSlot.CHEST);
        legsEquipment = armor(player, EquipmentSlot.LEGS);
        feetEquipment = armor(player, EquipmentSlot.FEET);
        elytraRotX = (float) (Math.PI / 12);
        elytraRotZ = -elytraRotX;
        var items = Minecraft.getInstance().getItemModelResolver();
        // Resolve copied stacks without a living use context (bow, blocking, spyglass, etc.).
        if (headEquipment.isEmpty()) {
            ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD).copy();
            if (head.getItem() instanceof BlockItem block && block.getBlock() instanceof AbstractSkullBlock skull) {
                wornHeadType = skull.getType();
                wornHeadProfile = head.get(DataComponents.PROFILE);
            } else {
                items.updateForTopItem(headItem, head, ItemDisplayContext.HEAD, player.level(), null, id);
            }
        }
        rightHandItemStack = player.getItemHeldByArm(HumanoidArm.RIGHT).copy();
        leftHandItemStack = player.getItemHeldByArm(HumanoidArm.LEFT).copy();
        items.updateForTopItem(rightHandItemState, rightHandItemStack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                player.level(), null, id);
        items.updateForTopItem(leftHandItemState, leftHandItemStack, ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                player.level(), null, id);
        if (!rightHandItemStack.isEmpty()) rightArmPose = ArmPose.ITEM;
        if (!leftHandItemStack.isEmpty()) leftArmPose = ArmPose.ITEM;
    }
}
