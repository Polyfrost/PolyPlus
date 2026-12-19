package org.polyfrost.polyplus.mixin.client.lobby;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

//? if >= 26.3 {
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
//?} elif >= 1.21.11 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
*///?} elif > 1.8.9 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
*///?} else {
/*import net.minecraft.client.render.ItemInHandRenderer;
*///?}

//? if >= 26.3 {
@Mixin(FirstPersonHandsAndItemsRenderer.class)
//?} else {
/*@Mixin(ItemInHandRenderer.class)
*///?}
public class MixinLobbyHand {
    @Unique
    private static boolean polyplus$hidden() {
        return LobbyScene.terrainActive() || LobbyScene.ownsFrame();
    }

    //? if >= 26.3 {
    @WrapMethod(method = "submitHandsWithItems")
    private void polyplus$inline$hideLobbyHand(float partialTicks, PoseStack poseStack, SubmitNodeCollector collector, PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, Operation<Void> original) {
        if (!polyplus$hidden()) original.call(partialTicks, poseStack, collector, player, state);
    }
    //?} elif >= 26.2 {
    /*@WrapMethod(method = "submitHandsWithItems")
    private void polyplus$inline$hideLobbyHand(float partialTicks, PoseStack poseStack, SubmitNodeCollector collector, LocalPlayer player, int light, Operation<Void> original) {
        if (!polyplus$hidden()) original.call(partialTicks, poseStack, collector, player, light);
    }
    *///?} elif >= 1.21.11 {
    /*@WrapMethod(method = "renderHandsWithItems")
    private void polyplus$inline$hideLobbyHand(float partialTicks, PoseStack poseStack, SubmitNodeCollector collector, LocalPlayer player, int light, Operation<Void> original) {
        if (!polyplus$hidden()) original.call(partialTicks, poseStack, collector, player, light);
    }
    *///?} elif > 1.8.9 {
    /*@WrapMethod(method = "renderHandsWithItems")
    private void polyplus$inline$hideLobbyHand(float partialTicks, PoseStack poseStack, MultiBufferSource.BufferSource buffers, LocalPlayer player, int light, Operation<Void> original) {
        if (!polyplus$hidden()) original.call(partialTicks, poseStack, buffers, player, light);
    }
    *///?} else {
    /*@WrapMethod(method = "renderInFirstPerson")
    private void polyplus$inline$hideLobbyHand(float partialTicks, Operation<Void> original) {
        if (!polyplus$hidden()) original.call(partialTicks);
    }
    *///?}
}
