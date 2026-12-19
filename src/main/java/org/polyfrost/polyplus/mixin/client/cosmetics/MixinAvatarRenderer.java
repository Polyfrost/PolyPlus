package org.polyfrost.polyplus.mixin.client.cosmetics;

//? if > 1.8.9 {
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.polyfrost.polyplus.client.lobby.LobbyAntics;
import org.polyfrost.polyplus.client.lobby.LobbyHerobrine;
import org.polyfrost.polyplus.client.lobby.LobbyHerobrineLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import org.polyfrost.polyplus.client.cosmetics.render.CosmeticRenderLayer;
import org.polyfrost.polyplus.client.emotes.props.EmotePropLayer;
import org.polyfrost.polyplus.compat.EntityModelFeaturesCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.model.geom.ModelPart;
import org.polyfrost.polyplus.client.cosmetics.render.FirstPersonHands;

//? if >= 1.21.11 {
import net.minecraft.client.model.player.PlayerModel;
//?}

//? if >= 1.21.10 {
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.polyfrost.polyplus.client.cosmetics.render.PreviewCapeLayer;
//?}

//? if >= 1.21.4 {
import org.polyfrost.polyplus.client.cosmetics.access.AvatarEmoteRenderAccess;
import org.polyfrost.polyplus.client.cosmetics.access.PlayerEmotesAccess;
import org.polyfrost.polyplus.client.cosmetics.signals.PlayerSignals;
import org.polyfrost.polyplus.client.cosmetics.signals.PlayerSignalsRenderAccess;
import org.polyfrost.polyplus.client.emotes.playback.EmoteController;
import org.polyfrost.polyplus.client.gui.pausescreen.PauseAvatar;
import org.polyfrost.polyplus.client.lobby.LobbyAvatar;
import org.polyfrost.polyplus.compat.NotEnoughAnimationsCompat;
//?}

//? if >= 1.21.10 {
import org.polyfrost.polyplus.client.gui.preview.PlayerPreviewRenderer;
//?}

//? if < 1.21.11 {
/*import net.minecraft.client.model.PlayerModel;
*///?}

//? if < 1.21.10 {
/*import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
*///?}

//? if = 1.21.1 {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import org.polyfrost.polyplus.client.emotes.duo.MarkerGhost;
import org.polyfrost.polyplus.client.gui.pausescreen.PauseAvatar;
*///?}

//? if >= 1.21.10 {
@Mixin(AvatarRenderer.class)
//?} else {
/*@Mixin(PlayerRenderer.class)
*///?}
public class MixinAvatarRenderer {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void polyplus$addEffectLayer(EntityRendererProvider.Context context, boolean slimSteve, CallbackInfo ci) {
        EntityModelFeaturesCompat.register();
        //? if >= 1.21.10 {
        AvatarRenderer<?> invoker = (AvatarRenderer<?>) (Object) this;
        //?} else
        /*PlayerRenderer invoker = (PlayerRenderer) (Object) this;*/

        //? if >= 1.21.10 {
        // this is the AvatarRenderer, whose layer parent has exactly these types
        @SuppressWarnings("unchecked")
        RenderLayerParent<AvatarRenderState, PlayerModel> parent =
                (RenderLayerParent<AvatarRenderState, PlayerModel>) this;
        //?} else {
        /*// this is the PlayerRenderer, whose layer parent has exactly these types
        @SuppressWarnings("unchecked")
        RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent =
            (RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>) this;
        *///?}

        invoker.addLayer(new EmotePropLayer(parent));
        //? if >= 1.21.10 {
        invoker.addLayer(new CosmeticRenderLayer(parent, context.getEquipmentAssets()));
        //?} else
        /*invoker.addLayer(new CosmeticRenderLayer(parent));*/
        invoker.addLayer(new LobbyHerobrineLayer(parent));

        //? if >= 1.21.10 {
        if (FabricLoader.getInstance().isModLoaded("waveycapes")) {
            invoker.layers.add(
                    new PreviewCapeLayer(parent, context.getModelSet(), context.getEquipmentAssets()));
        }
        //?}
    }
//?}

    //? if >= 1.21.4 {
    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("RETURN")
    )
    private void polyplus$bindEmoteState(Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
        PauseAvatar.apply(entity, state);
        if (entity instanceof LobbyAvatar || PlayerPreviewRenderer.isPreviewEntity(entity)) {
            NotEnoughAnimationsCompat.detach(state);
        }
        EmoteController controller = entity instanceof PlayerEmotesAccess playerAccess
                ? playerAccess.polyplus$emoteController()
                : null;

        if (controller != null) {
            state.polyplus$bindEmoteController(controller);
        }
    }

    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("RETURN")
    )
    private void polyplus$extractSignals(Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
        PlayerSignals.extract(entity, state, partialTicks);
    }
    //?}

    //? if >= 1.21.10 {
    @Inject(
            method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V",
            at = @At("HEAD")
    )
    private void polyplus$leanHerobrine(AvatarRenderState state, PoseStack poseStack, float bodyRot, float scale, CallbackInfo ci) {
        LobbyHerobrine.lean(state.id, poseStack);
        LobbyAntics.spin(state.id, poseStack);
    }
    //?} elif > 1.8.9 {
    /*@Inject(
        method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",
        at = @At("HEAD")
    )
    private void polyplus$leanHerobrine(AbstractClientPlayer player, PoseStack poseStack, float bob, float bodyRot, float partialTick, float scale, CallbackInfo ci) {
        LobbyHerobrine.lean(player.getId(), poseStack);
        LobbyAntics.spin(player.getId(), poseStack);
    }

    @WrapMethod(method = "renderNameTag(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V")
    private void polyplus$hidePauseAvatarName(AbstractClientPlayer player, Component name, PoseStack poseStack, MultiBufferSource buffers, int light, float partialTick, Operation<Void> original) {
        if (PauseAvatar.hidesName(player) || MarkerGhost.isGhost(player)) return;
        original.call(player, name, poseStack, buffers, light, partialTick);
    }
    *///?}

    //? if >= 1.21.10 {
    //~ if >= 26.4 'renderHand' -> 'submitHand'
    @Inject(method = "submitHand", at = @At("RETURN"))
    private void polyplus$drawHandCosmetics(
            CallbackInfo ci,
            @Local(argsOnly = true) PoseStack poseStack,
            @Local(argsOnly = true) SubmitNodeCollector collector,
            @Local(argsOnly = true) int light,
            @Local(argsOnly = true) ModelPart arm
    ) {
        PlayerModel model = ((AvatarRenderer<?>) (Object) this).getModel();
        FirstPersonHands.submit(poseStack, collector, light, arm, arm == model.rightArm);
    }
    //?} elif > 1.8.9 {
    /*@Inject(method = "renderHand", at = @At("RETURN"))
    private void polyplus$drawHandCosmetics(
        CallbackInfo ci,
        @Local(argsOnly = true) PoseStack poseStack,
        @Local(argsOnly = true) MultiBufferSource buffers,
        @Local(argsOnly = true) int light,
        @Local(argsOnly = true, ordinal = 0) ModelPart arm
    ) {
        PlayerModel<AbstractClientPlayer> model = ((PlayerRenderer) (Object) this).getModel();
        FirstPersonHands.render(poseStack, buffers, light, arm, arm == model.rightArm);
    }
    *///?}
//? if > 1.8.9
}

//? if = 1.8.9 {
/*import net.minecraft.client.entity.living.player.ClientPlayerEntity;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.PlayerRenderer;
import org.polyfrost.polyplus.client.lobby.LobbyAntics;
import org.polyfrost.polyplus.client.lobby.LobbyHerobrine;
import org.polyfrost.polyplus.client.cosmetics.render.CosmeticRenderLayer;
import org.polyfrost.polyplus.client.cosmetics.render.FirstPersonHands;
import org.polyfrost.polyplus.client.emotes.playback.EmotePoser;
import org.polyfrost.polyplus.client.emotes.props.EmotePropLayer;
import org.polyfrost.polyplus.client.lobby.LobbyHerobrineLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public class MixinAvatarRenderer {
    @Inject(method = "<init>(Lnet/minecraft/client/render/entity/EntityRenderDispatcher;Z)V", at = @At("RETURN"))
    private void polyplus$addCosmeticLayer(EntityRenderDispatcher dispatcher, boolean thinArms, CallbackInfo ci) {
        PlayerRenderer self = (PlayerRenderer) (Object) this;
        self.addLayer(new EmotePropLayer(self));
        self.addLayer(new CosmeticRenderLayer(self));
        self.addLayer(new LobbyHerobrineLayer(self));
    }

    @Inject(method = {"renderRightArm", "renderLeftArm"}, at = @At("HEAD"))
    private void polyplus$enterFirstPersonHand(CallbackInfo ci) {
        EmotePoser.firstPersonHand = true;
    }

    @Inject(method = {"renderRightArm", "renderLeftArm"}, at = @At("RETURN"))
    private void polyplus$exitFirstPersonHand(CallbackInfo ci) {
        EmotePoser.firstPersonHand = false;
    }

    @Inject(method = "renderRightArm", at = @At("RETURN"))
    private void polyplus$drawRightHandCosmetics(ClientPlayerEntity player, CallbackInfo ci) {
        FirstPersonHands.render(player, ((PlayerRenderer) (Object) this).getModel().rightArm, true);
    }

    @Inject(method = "renderLeftArm", at = @At("RETURN"))
    private void polyplus$drawLeftHandCosmetics(ClientPlayerEntity player, CallbackInfo ci) {
        FirstPersonHands.render(player, ((PlayerRenderer) (Object) this).getModel().leftArm, false);
    }

    @Inject(method = "applyRotation(Lnet/minecraft/client/entity/living/player/ClientPlayerEntity;FFF)V", at = @At("HEAD"))
    private void polyplus$leanHerobrine(ClientPlayerEntity player, float bob, float bodyYaw, float tickDelta, CallbackInfo ci) {
        LobbyHerobrine.lean(player.getId());
        LobbyAntics.spin(player.getId());
    }
}
*///?}
