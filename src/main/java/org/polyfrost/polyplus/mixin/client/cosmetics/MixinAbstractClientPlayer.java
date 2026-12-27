package org.polyfrost.polyplus.mixin.client.cosmetics;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import org.polyfrost.polyplus.client.cosmetics.CosmeticEquipment;
import org.polyfrost.polyplus.client.cosmetics.PlayerSkinCache;
import org.polyfrost.polyplus.client.cosmetics.access.PlayerCapeAccess;
import org.polyfrost.polyplus.client.cosmetics.access.PlayerCosmeticsAccess;
import org.polyfrost.polyplus.client.cosmetics.access.PlayerEmotesAccess;
import org.polyfrost.polyplus.client.cosmetics.capes.CapeCache;
import org.polyfrost.polyplus.client.emotes.playback.EmoteController;
import org.polyfrost.polyplus.compat.LinkedModOutfits;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Objects;
import java.util.UUID;

//? if >= 1.21.10 {
import net.minecraft.world.entity.player.PlayerSkin;
//?}

//? if < 1.21.10 {
/*import net.minecraft.client.resources.PlayerSkin;
*///?}

@Mixin(value = AbstractClientPlayer.class, priority = 1500)
public abstract class MixinAbstractClientPlayer implements PlayerEmotesAccess, PlayerCosmeticsAccess, PlayerCapeAccess {
    @Shadow
    private @Nullable PlayerInfo playerInfo;

    @Unique
    private @Nullable EmoteController polyplus$emoteController;

    @Unique
    private @Nullable CosmeticEquipment polyplus$cosmeticEquipment;

    @Unique
    private final PlayerSkinCache polyplus$skinCache = new PlayerSkinCache();

    @Override
    public EmoteController polyplus$emoteController() {
        EmoteController controller = polyplus$emoteController;
        if (controller == null) {
            controller = new EmoteController();
            polyplus$emoteController = controller;
        }
        return controller;
    }

    @Override
    public CosmeticEquipment polyplus$cosmeticEquipment() {
        CosmeticEquipment equipment = polyplus$cosmeticEquipment;
        if (equipment == null) {
            equipment = new CosmeticEquipment();
            polyplus$cosmeticEquipment = equipment;
        }
        return equipment;
    }

    @Override
    public CapeCache polyplus$capeCache() {
        return polyplus$skinCache.getCapes();
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void polyplus$tickEmote(CallbackInfo ci) {
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        polyplus$emoteController().tick(self);
        LinkedModOutfits.tick(self, self.getUUID(), self.tickCount);
    }

    @ModifyReturnValue(method = "getSkin", at = @At("RETURN"))
    private PlayerSkin polyplus$replaceCapeTexture(PlayerSkin original) {
        // a server can leave you out of its player list, which would otherwise hide your own cape
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        if (this.playerInfo == null && !Objects.equals(self, Minecraft.getInstance().player)) {
            return original;
        }

        GameProfile profile = this.playerInfo != null ? this.playerInfo.getProfile() : self.getGameProfile();
        //~ if >= 1.21.10 'getId' -> 'id'
        UUID player = profile.id();
        return polyplus$skinCache.cape(player, profile, original);
    }
}
//?} else {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.polyfrost.polyplus.client.cosmetics.CapeResolver;
import org.polyfrost.polyplus.client.cosmetics.CosmeticEquipment;
import org.polyfrost.polyplus.client.cosmetics.LocalSkinOverride;
import org.polyfrost.polyplus.client.cosmetics.access.PlayerCapeAccess;
import org.polyfrost.polyplus.client.cosmetics.access.PlayerCosmeticsAccess;
import org.polyfrost.polyplus.client.cosmetics.access.PlayerEmotesAccess;
import org.polyfrost.polyplus.client.cosmetics.access.VanillaCapeLookup;
import org.polyfrost.polyplus.client.cosmetics.capes.CapeCache;
import org.polyfrost.polyplus.client.cosmetics.capes.CapeLook;
import org.polyfrost.polyplus.client.emotes.playback.EmoteController;
import org.polyfrost.polyplus.client.gui.preview.PreviewSkin;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.polyfrost.lint.annotations.AllowInjector;

@Mixin(value = AbstractClientPlayer.class, priority = 1500)
@AllowInjector.DuckInterface(reason = "VanillaCapeLookup is also built from lambdas, so it can't have a default body")
public abstract class MixinAbstractClientPlayer extends Player implements PlayerEmotesAccess, PlayerCosmeticsAccess, PlayerCapeAccess, VanillaCapeLookup {
    @Unique
    private @Nullable EmoteController polyplus$emoteController;

    @Unique
    private @Nullable CosmeticEquipment polyplus$cosmeticEquipment;

    @Unique
    private final CapeCache polyplus$capeCache = new CapeCache();

    // javac needs it because the mixin extends Player, and Mixin never calls it
    @SuppressWarnings("UnusedMethod")
    private MixinAbstractClientPlayer(Level world, GameProfile profile) {
        super(world, profile);
    }

    @Shadow
    protected abstract @Nullable PlayerInfo getInfo();

    @Override
    public EmoteController polyplus$emoteController() {
        EmoteController controller = polyplus$emoteController;
        if (controller == null) {
            controller = new EmoteController();
            polyplus$emoteController = controller;
        }
        return controller;
    }

    @Override
    public CosmeticEquipment polyplus$cosmeticEquipment() {
        CosmeticEquipment equipment = polyplus$cosmeticEquipment;
        if (equipment == null) {
            equipment = new CosmeticEquipment();
            polyplus$cosmeticEquipment = equipment;
        }
        return equipment;
    }

    @Override
    public CapeCache polyplus$capeCache() {
        return polyplus$capeCache;
    }

    @Override
    public @Nullable Object polyplus$vanillaCape() {
        PlayerInfo info = getInfo();
        return info == null ? null : info.getCapeTexture();
    }

    @WrapMethod(method = "getCapeTextureLocation")
    private @Nullable ResourceLocation polyplus$replaceCapeTexture(Operation<ResourceLocation> operation) {
        ResourceLocation original = operation.call();
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        String namespace = original == null ? null : original.getNamespace();
        CapeLook look = polyplus$capeCache.resolve(self.getUuid(), self.getGameProfile().getName(), namespace, this);
        return CapeResolver.legacyCape(look, original, this);
    }

    @ModifyReturnValue(method = "getSkinTextureLocation()Lnet/minecraft/resources/ResourceLocation;", at = @At("RETURN"))
    private ResourceLocation polyplus$replaceSkinTexture(ResourceLocation original) {
        PreviewSkin skin = polyplus$localSkin();
        return skin != null ? skin.getTexture() : original;
    }

    @ModifyReturnValue(method = "getModelType", at = @At("RETURN"))
    private String polyplus$replaceSkinModel(String original) {
        PreviewSkin skin = polyplus$localSkin();
        if (skin == null) return original;
        return skin.getSlim() ? "slim" : "default";
    }

    @Unique
    private @Nullable PreviewSkin polyplus$localSkin() {
        // MixinPlayerInfo handles players that are in the player list
        return getInfo() == null ? LocalSkinOverride.forPlayer(((AbstractClientPlayer) (Object) this).getUuid()) : null;
    }
}
*///?}
