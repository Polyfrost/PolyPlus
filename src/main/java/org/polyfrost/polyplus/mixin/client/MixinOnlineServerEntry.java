package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.network.chat.Component;
import org.polyfrost.polyplus.client.featured.FeaturedServerEntryAccess;
import org.polyfrost.polyplus.client.featured.FeaturedServerListAccess;
import org.polyfrost.polyplus.client.featured.FeaturedServerRowRegistry;
import org.polyfrost.polyplus.client.featured.FeaturedServerVanillaRenderer;
import org.polyfrost.polyplus.client.featured.FeaturedServers;
import org.polyfrost.polyplus.client.featured.ServerFolders;
import net.minecraft.client.gui.components.AbstractSelectionList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?}

//? if >= 1.21.10 {
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//?}

//? if < 26.1 {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}

//? if >= 26.4
import org.polyfrost.polyplus.client.network.ProtocolSpoof;

@Mixin(ServerSelectionList.OnlineServerEntry.class)
public abstract class MixinOnlineServerEntry implements FeaturedServerEntryAccess {
    //? if >= 26.1 {
    @Unique
    private static final String RENDER = "extractContent";
    //?} elif >= 1.21.10 {
    /*@Unique private static final String RENDER = "renderContent";
    *///?}

    @Shadow
    @Final
    private JoinMultiplayerScreen screen;
    @Shadow
    @Final
    private ServerData serverData;
    @Unique
    private FeaturedServerRowRegistry.Row polyplus$row;

    //? if >= 26.4 {
    // the ping result callback, which marks the server as incompatible when its protocol differs
    @ModifyExpressionValue(method = "lambda$pingIfNeeded$2", at = @At(value = "INVOKE", target = "Lnet/minecraft/WorldVersion;protocolVersion()I"))
    private int polyplus$spoofedProtocolIsCompatible(int protocol) {
        return ProtocolSpoof.protocolFor(this.serverData, protocol);
    }
    //?}

    @Override
    public FeaturedServerRowRegistry.Row polyplus$featuredRow() {
        return polyplus$row;
    }

    @Override
    public void polyplus$setFeaturedRow(FeaturedServerRowRegistry.Row row) {
        polyplus$row = row;
    }

    //? if < 1.21.10 {
    /*@WrapMethod(method = "render")
    private void polyplus$inline$beforeRender(
        GuiGraphics graphics, int index, int top, int left, int width, int height,
        int mouseX, int mouseY, boolean hovered, float tickDelta, Operation<Void> original
    ) {
        var row = FeaturedServerRowRegistry.get(this);
        if (row != null) {
            FeaturedServerVanillaRenderer.before(graphics, row, left, top, width, height, mouseX, mouseY);
            if (row.header()) return;
        }
        original.call(graphics, index, top, left, width, height, mouseX, mouseY, hovered, tickDelta);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void polyplus$afterRender(
        GuiGraphics graphics, int index, int top, int left, int width, int height,
        int mouseX, int mouseY, boolean hovered, float tickDelta, CallbackInfo ci
    ) {
        var row = FeaturedServerRowRegistry.get(this);
        if (row != null) FeaturedServerVanillaRenderer.after(graphics, row, mouseX, mouseY);
    }

    @ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private boolean polyplus$hideVanillaControls(boolean hovered) {
        var row = FeaturedServerRowRegistry.get(this);
        return (row == null || !row.header()) && hovered;
    }

    @ModifyExpressionValue(
        method = "render",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ServerList;size()I")
    )
    private int polyplus$includePromotedControls(int savedServerCount) {
        return polyplus$controlServerCount(savedServerCount);
    }

    @ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int polyplus$folderRenderIndex(int index) {
        return polyplus$mapIndex(index);
    }
    *///?} elif < 26.1 {
    /*@WrapMethod(method = "renderContent")
    private void polyplus$inline$beforeRender(
        GuiGraphics graphics, int mouseX, int mouseY, boolean hovered, float tickDelta, Operation<Void> original
    ) {
        var self = (ServerSelectionList.OnlineServerEntry) (Object) this;
        var row = FeaturedServerRowRegistry.get(this);
        if (row != null) {
            FeaturedServerVanillaRenderer.before(graphics, row, self.getX(), self.getY(), self.getWidth(), self.getHeight(), mouseX, mouseY);
            if (row.header()) return;
        }
        original.call(graphics, mouseX, mouseY, hovered, tickDelta);
    }

    @Inject(method = "renderContent", at = @At("RETURN"))
    private void polyplus$afterRender(
        GuiGraphics graphics, int mouseX, int mouseY, boolean hovered, float tickDelta, CallbackInfo ci
    ) {
        var row = FeaturedServerRowRegistry.get(this);
        if (row != null) FeaturedServerVanillaRenderer.after(graphics, row, mouseX, mouseY);
    }

    @ModifyVariable(method = "renderContent", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private boolean polyplus$hideVanillaControls(boolean hovered) {
        var row = FeaturedServerRowRegistry.get(this);
        return (row == null || !row.header()) && hovered;
    }

    @ModifyExpressionValue(
        method = "renderContent",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ServerList;size()I")
    )
    private int polyplus$includePromotedControls(int savedServerCount) {
        return polyplus$controlServerCount(savedServerCount);
    }
    *///?} else {
    @WrapMethod(method = "extractContent")
    private void polyplus$inline$beforeRender(
            //? if >= 26.4 {
            GuiGraphicsExtractor graphics, boolean hovered, Operation<Void> original
    ) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
            //?} else {
            /*GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float tickDelta, Operation<Void> original
            ) {
            *///?}
        var self = (ServerSelectionList.OnlineServerEntry) (Object) this;
        var row = FeaturedServerRowRegistry.get(this);
        if (row != null) {
            FeaturedServerVanillaRenderer.before(graphics, row, self.getX(), self.getY(), self.getWidth(), self.getHeight(), mouseX, mouseY);
            if (row.header()) return;
        }
        //? if >= 26.4 {
        original.call(graphics, hovered);
        //?} else
        /*original.call(graphics, mouseX, mouseY, hovered, tickDelta);*/
    }

    @Inject(method = "extractContent", at = @At("RETURN"))
    private void polyplus$afterRender(
            //? if >= 26.4 {
            GuiGraphicsExtractor graphics, boolean hovered, CallbackInfo ci
    ) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
            //?} else {
            /*GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float tickDelta, CallbackInfo ci
            ) {
            *///?}
        var row = FeaturedServerRowRegistry.get(this);
        if (row != null) FeaturedServerVanillaRenderer.after(graphics, row, mouseX, mouseY);
    }

    @ModifyVariable(method = "extractContent", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private boolean polyplus$hideVanillaControls(boolean hovered) {
        var row = FeaturedServerRowRegistry.get(this);
        return (row == null || !row.header()) && hovered;
    }

    @ModifyExpressionValue(
            method = "extractContent",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ServerList;size()I")
    )
    private int polyplus$includePromotedControls(int savedServerCount) {
        return polyplus$controlServerCount(savedServerCount);
    }
    //?}

    //? if < 1.21.10 {
    /*@WrapMethod(method = "mouseClicked")
    private boolean polyplus$mouseClicked(double mouseX, double mouseY, int button, Operation<Boolean> original) {
        var row = FeaturedServerRowRegistry.get(this);
        if (row == null) return original.call(mouseX, mouseY, button);
        if (button != InputConstants.MOUSE_BUTTON_LEFT) return false;
        if (polyplus$handleSpecialClick(row, mouseX, mouseY)) return true;
        row.list().setSelected((ServerSelectionList.OnlineServerEntry) (Object) this);
        if (row.registerClick(System.currentTimeMillis())) row.screen().joinSelectedServer();
        return true;
    }

    @WrapMethod(method = "keyPressed")
    private boolean polyplus$keyPressed(int keyCode, int scanCode, int modifiers, Operation<Boolean> original) {
        var row = FeaturedServerRowRegistry.get(this);
        if (row == null) return original.call(keyCode, scanCode, modifiers);
        if (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER || (row.header() && keyCode == InputConstants.KEY_SPACE)) {
            if (row.header()) polyplus$toggleHeader(row);
            else row.screen().joinSelectedServer();
            return true;
        }
        return false;
    }

    @WrapOperation(
        method = "keyPressed",
        at = @At(value = "INVOKE", target = "Ljava/util/List;indexOf(Ljava/lang/Object;)I")
    )
    private int polyplus$folderKeyIndex(List<?> children, Object entry, Operation<Integer> original) {
        return polyplus$mapIndex(original.call(children, entry));
    }

    @WrapOperation(
        method = "mouseClicked",
        at = @At(value = "INVOKE", target = "Ljava/util/List;indexOf(Ljava/lang/Object;)I", ordinal = 1)
    )
    private int polyplus$folderClickIndex(List<?> children, Object entry, Operation<Integer> original) {
        return polyplus$mapIndex(original.call(children, entry));
    }

    @WrapOperation(
        method = {"render", "keyPressed", "mouseClicked"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ServerList;size()I")
    )
    private int polyplus$folderSize(ServerList servers, Operation<Integer> original) {
        return polyplus$mapSize(original.call(servers));
    }

    @WrapOperation(
        method = "swap",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ServerList;swap(II)V")
    )
    private void polyplus$swapInFolder(ServerList servers, int from, int to, Operation<Void> original) {
        var group = polyplus$folderGroup();
        if (ServerFolders.sort() == ServerFolders.Sort.CUSTOM
            && from >= 0 && from < group.size() && to >= 0 && to < group.size()) {
            original.call(servers, group.get(from), group.get(to));
        } else {
            original.call(servers, from, to);
        }
    }

    @WrapOperation(
        method = "swap",
        at = @At(value = "INVOKE", target = "Ljava/util/List;get(I)Ljava/lang/Object;")
    )
    // server data is matched by identity
    @SuppressWarnings("ReferenceEquality")
    private Object polyplus$selectMovedRow(List<?> children, int index, Operation<Object> original) {
        for (var child : children) {
            if (child instanceof ServerSelectionList.OnlineServerEntry entry
                && entry.getServerData() == serverData
                && FeaturedServerRowRegistry.get(entry) == null) {
                return child;
            }
        }
        return original.call(children, index);
    }
    *///?} else {
    @WrapMethod(method = "mouseClicked")
    private boolean polyplus$mouseClicked(MouseButtonEvent event, boolean doubleClick, Operation<Boolean> original) {
        var row = FeaturedServerRowRegistry.get(this);
        if (row == null) return original.call(event, doubleClick);
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        if (polyplus$handleSpecialClick(row, event.x(), event.y())) {
            return true;
        }
        row.list().setSelected((ServerSelectionList.OnlineServerEntry) (Object) this);
        if (doubleClick) row.screen().join(row.data());
        return true;
    }

    @WrapMethod(method = "keyPressed")
    private boolean polyplus$keyPressed(KeyEvent event, Operation<Boolean> original) {
        var row = FeaturedServerRowRegistry.get(this);
        if (row == null) return original.call(event);
        if (event.isSelection()) {
            if (row.header()) polyplus$toggleHeader(row);
            else row.screen().join(row.data());
            return true;
        } else {
            return false;
        }
    }

    @WrapOperation(
            method = {RENDER, "keyPressed", "mouseClicked"},
            at = @At(value = "INVOKE", target = "Ljava/util/List;indexOf(Ljava/lang/Object;)I")
    )
    private int polyplus$folderIndex(List<?> children, Object entry, Operation<Integer> original) {
        return polyplus$mapIndex(original.call(children, entry));
    }

    @WrapOperation(
            method = {RENDER, "keyPressed", "mouseClicked"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ServerList;size()I")
    )
    private int polyplus$folderSize(ServerList servers, Operation<Integer> original) {
        return polyplus$mapSize(original.call(servers));
    }

    @WrapMethod(method = "swap")
    private void polyplus$swapInFolder(int from, int to, Operation<Void> original) {
        if (FeaturedServerRowRegistry.get(this) != null || ServerFolders.sort() != ServerFolders.Sort.CUSTOM) { original.call(from, to); return; }
        var group = polyplus$folderGroup();
        if (from < 0 || from >= group.size() || to < 0 || to >= group.size()) { original.call(from, to); return; }
        var servers = screen.getServers();
        var neighbor = servers.get(group.get(to));
        servers.swap(group.get(from), group.get(to));
        ((FeaturedServerListAccess) screen.serverSelectionList).polyplus$moveSavedRow((ServerSelectionList.OnlineServerEntry) (Object) this, neighbor);
    }
    //?}

    // server entries are matched by identity
    @SuppressWarnings("ReferenceEquality")
    @Unique
    private int polyplus$mapIndex(int index) {
        if (FeaturedServerRowRegistry.get(this) != null || index < 0) return index;
        if (ServerFolders.sort() != ServerFolders.Sort.CUSTOM) return 0;
        var servers = screen.getServers();
        var group = polyplus$folderGroup();
        for (int position = 0; position < group.size(); position++) {
            if (servers.get(group.get(position)) == serverData) return position;
        }
        return index;
    }

    @Unique
    private int polyplus$mapSize(int size) {
        if (FeaturedServerRowRegistry.get(this) != null) return size;
        if (ServerFolders.sort() != ServerFolders.Sort.CUSTOM) return 1;
        return polyplus$folderGroup().size();
    }

    @Unique
    private List<Integer> polyplus$folderGroup() {
        var servers = screen.getServers();
        var folder = ServerFolders.folderOf(serverData.ip);
        var group = new ArrayList<Integer>();
        for (int index = 0; index < servers.size(); index++) {
            if (Objects.equals(ServerFolders.folderOf(servers.get(index).ip), folder)) group.add(index);
        }
        return group;
    }

    @WrapMethod(method = "updateServerList")
    private void polyplus$neverPersistRemoteServer(Operation<Void> original) {
        if (FeaturedServerRowRegistry.get(this) != null) return;
        original.call();
    }

    @WrapMethod(method = "getNarration")
    private Component polyplus$headerNarration(Operation<Component> original) {
        var row = FeaturedServerRowRegistry.get(this);
        if (row != null && row.header()) {
            return row.folder() == null
                    ? Component.translatable("polyplus.featured.sponsored")
                    : Component.literal(row.folder());
        }
        return original.call();
    }

    @Unique
    private static void polyplus$toggleHeader(FeaturedServerRowRegistry.Row row) {
        if (row.folder() != null) ServerFolders.toggle(row.folder());
        else ServerFolders.toggleSponsored();
        ((FeaturedServerListAccess) row.list()).polyplus$rebuildFeaturedServers();
    }

    @Unique
    private boolean polyplus$handleSpecialClick(FeaturedServerRowRegistry.Row row, double mouseX, double mouseY) {
        if (row.header()) {
            int move = row.folder() != null ? FeaturedServerVanillaRenderer.folderArrowHit(row, mouseX) : 0;
            if (move == 0) {
                polyplus$toggleHeader(row);
                return true;
            }
            ServerFolders.moveFolder(row.folder(), move, FeaturedServerRowRegistry.folders(row.list()));
            ((FeaturedServerListAccess) row.list()).polyplus$rebuildFeaturedServers();
            return true;
        }
        if (row.dismissHit(mouseX, mouseY)) {
            var key = row.server().getDismissalKey();
            if (row.promoted()) FeaturedServers.dismissMultiplayer(key);
            else FeaturedServers.restoreMultiplayer(key);
            ((FeaturedServerListAccess) row.list()).polyplus$rebuildFeaturedServers();
            return true;
        }
        int iconX = row.x();
        int iconY = row.y();
        //? if >= 1.21.10 {
        iconX += 2;
        iconY += 2;
        //?}
        int relativeX = (int) Math.floor(mouseX) - iconX;
        int relativeY = (int) Math.floor(mouseY) - iconY;
        if (relativeX < 0 || relativeX >= 32 || relativeY < 0 || relativeY >= 32) return false;

        var access = (FeaturedServerListAccess) row.list();
        if (relativeX >= 16) {
            access.polyplus$saveFeaturedServer(row, 0);
            //? if < 1.21.10 {
            /*row.screen().joinSelectedServer();
            *///?} else {
            row.screen().join(row.data());
            //?}
            return true;
        }

        int index = row.list().children.indexOf(row.entry());
        int savedServerCount = polyplus$controlServerCount(row.screen().getServers().size());
        if (relativeY < 16 && index > 0) {
            access.polyplus$saveFeaturedServer(row, -1);
            return true;
        }
        if (relativeY >= 16 && index < savedServerCount - 1) {
            access.polyplus$saveFeaturedServer(row, 1);
            return true;
        }
        return false;
    }

    @Unique
    private int polyplus$controlServerCount(int savedServerCount) {
        var row = FeaturedServerRowRegistry.get(this);
        return row != null && row.promoted()
                ? savedServerCount + FeaturedServerRowRegistry.promotedCount(row.list())
                : savedServerCount;
    }
}
//?} else {
/*import net.minecraft.client.gui.widget.ServerListEntryWidget;
import org.polyfrost.polyplus.client.featured.FeaturedServerListAccess;
import org.polyfrost.polyplus.client.featured.FeaturedServerRowRegistry;
import org.polyfrost.polyplus.client.featured.FeaturedServerVanillaRenderer;
import org.polyfrost.polyplus.client.featured.FeaturedServers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(ServerListEntryWidget.class)
public abstract class MixinOnlineServerEntry {
    @Inject(method = "render", at = @At("HEAD"))
    private void polyplus$beforeRender(
        int index, int x, int y, int width, int height, int mouseX, int mouseY, boolean hovered, CallbackInfo ci
    ) {
        var row = FeaturedServerRowRegistry.get(this);
        if (row != null) FeaturedServerVanillaRenderer.before(row, x, y, width, height);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void polyplus$afterRender(
        int index, int x, int y, int width, int height, int mouseX, int mouseY, boolean hovered, CallbackInfo ci
    ) {
        var row = FeaturedServerRowRegistry.get(this);
        if (row != null) FeaturedServerVanillaRenderer.after(row, mouseX, mouseY);
    }

    @WrapMethod(method = "mouseClicked")
    private boolean polyplus$mouseClicked(int index, int mouseX, int mouseY, int button, int entryMouseX, int entryMouseY, Operation<Boolean> original) {
        var row = FeaturedServerRowRegistry.get(this);
        if (row == null) return original.call(index, mouseX, mouseY, button, entryMouseX, entryMouseY);
        var access = (FeaturedServerListAccess) row.list();
        if (row.dismissHit(mouseX, mouseY)) {
            var key = row.server().getDismissalKey();
            if (row.promoted()) FeaturedServers.dismissMultiplayer(key, false);
            else FeaturedServers.restoreMultiplayer(key);
            access.polyplus$rebuildFeaturedServers();
            return true;
        }
        if (entryMouseX > 16 && entryMouseX < 32) {
            access.polyplus$saveFeaturedServer(row);
            row.screen().connect();
            return true;
        }
        return original.call(index, mouseX, mouseY, button, entryMouseX, entryMouseY);
    }
}
*///?}
