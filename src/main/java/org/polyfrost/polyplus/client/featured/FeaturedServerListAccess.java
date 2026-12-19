package org.polyfrost.polyplus.client.featured;

//? if > 1.8.9 {
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;

public interface FeaturedServerListAccess {
    default void polyplus$rebuildFeaturedServers() {
        throw new AssertionError("implemented by a mixin");
    }
    default void polyplus$saveFeaturedServer(FeaturedServerRowRegistry.Row row, int moveDirection) {
        throw new AssertionError("implemented by a mixin");
    }
    default void polyplus$moveSavedRow(ServerSelectionList.OnlineServerEntry moved, ServerData neighbor) {
        throw new AssertionError("implemented by a mixin");
    }
}
//?} else {
/*import java.util.List;

public interface FeaturedServerListAccess {
    default void polyplus$rebuildFeaturedServers() {
        throw new AssertionError("implemented by a mixin");
    }
    default void polyplus$saveFeaturedServer(FeaturedServerRowRegistry.Row row) {
        throw new AssertionError("implemented by a mixin");
    }
    default List<String> polyplus$folders() {
        throw new AssertionError("implemented by a mixin");
    }
}
*///?}
