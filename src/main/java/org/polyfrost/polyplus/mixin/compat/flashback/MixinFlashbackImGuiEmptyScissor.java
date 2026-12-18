package org.polyfrost.polyplus.mixin.compat.flashback;

//? if >= 26.2 && < 26.4 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
//? if >= 26.3 {
import com.mojang.renderpearl.api.commands.RenderPass;
//?} else {
/*import com.mojang.blaze3d.systems.RenderPass;
*///?}
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@IfModLoaded(value = "flashback", maxVersion = "0.43.6")
@Mixin(targets = "com.moulberry.flashback.editor.ui.CustomImGuiImplB3D", remap = false)
public class MixinFlashbackImGuiEmptyScissor {
    @WrapOperation(
        method = "renderDrawData",
        //? if >= 26.3 {
        at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;enableScissor(IIII)V"),
        //?} else
        /*at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;enableScissor(IIII)V"),*/
        remap = false, require = 0, expect = 0
    )
    private void polyplus$skipEmptyScissor(RenderPass pass, int x, int y, int width, int height, Operation<Void> original, @Share("emptyClip") LocalBooleanRef emptyClip) {
        if (width <= 0 || height <= 0) {
            emptyClip.set(true);
            return;
        }
        original.call(pass, x, y, width, height);
    }

    @WrapOperation(
        method = "renderDrawData",
        //? if >= 26.3 {
        at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;drawIndexed(IIIII)V"),
        //?} else
        /*at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;drawIndexed(IIIII)V"),*/
        remap = false, require = 0, expect = 0
    )
    private void polyplus$skipEmptyClipDraw(RenderPass pass, int indexCount, int instanceCount, int firstIndex, int baseVertex, int firstInstance, Operation<Void> original, @Share("emptyClip") LocalBooleanRef emptyClip) {
        if (emptyClip.get()) {
            emptyClip.set(false);
            return;
        }
        original.call(pass, indexCount, instanceCount, firstIndex, baseVertex, firstInstance);
    }
}
//?}
