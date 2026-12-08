package org.polyfrost.polyplus.mixin.compat.capes;

//? if >= 26.1 {
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.polyfrost.polyplus.mixin.client.cosmetics.LivingEntityRendererInvoker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;

@Pseudo
@Mixin(targets = "me.cael.capes.render.PlaceholderEntityRenderer", remap = false)
public abstract class MixinCapesPlaceholderEntityRenderer {
    @Inject(
            method = "<init>(Lnet/minecraft/client/renderer/entity/EntityRendererProvider$Context;Z)V",
            at = @At("TAIL"),
            remap = false,
            require = 0,
            expect = 0
    )
    private void polyplus$restoreCapeLayer(EntityRendererProvider.Context context, boolean slim, CallbackInfo ci) {
        if (!FabricLoader.getInstance().isModLoaded("waveycapes")) return;
        List<RenderLayer<?, ?>> layers = ((LivingEntityRendererInvoker) this).polyplus$layers();
        for (RenderLayer<?, ?> layer : layers) {
            if (layer instanceof CapeLayer) return;
        }
        @SuppressWarnings("unchecked")
        RenderLayerParent<AvatarRenderState, PlayerModel> parent = (RenderLayerParent<AvatarRenderState, PlayerModel>) (Object) this;
        layers.add(0, new CapeLayer(parent, context.getModelSet(), context.getEquipmentAssets()));
    }
}
//?}
