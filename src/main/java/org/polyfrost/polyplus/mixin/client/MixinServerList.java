package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.polyfrost.polyplus.client.featured.ServerListWriter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla writes servers.dat on the render thread for every add, delete and reorder, which freezes the
 * game on slow disks. The tag is still built on the caller's thread; only the file work is queued,
 * and a load that comes before the write is done gets the queued tag.
 */
@Mixin(ServerList.class)
public abstract class MixinServerList {
    @Unique private CompoundTag polyplus$pendingTag;

    @WrapOperation(
        method = "load",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NbtIo;read(Ljava/nio/file/Path;)Lnet/minecraft/nbt/CompoundTag;")
    )
    private CompoundTag polyplus$readPendingWrite(Path path, Operation<CompoundTag> original) {
        CompoundTag pending = ServerListWriter.pending();
        return pending != null ? pending.copy() : original.call(path);
    }

    @WrapOperation(
        method = "save",
        at = @At(value = "INVOKE", target = "Ljava/nio/file/Files;createTempFile(Ljava/nio/file/Path;Ljava/lang/String;Ljava/lang/String;[Ljava/nio/file/attribute/FileAttribute;)Ljava/nio/file/Path;")
    )
    private Path polyplus$deferTempFile(Path dir, String prefix, String suffix, FileAttribute<?>[] attributes, Operation<Path> original) {
        return dir;
    }

    @WrapOperation(
        method = "save",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NbtIo;write(Lnet/minecraft/nbt/CompoundTag;Ljava/nio/file/Path;)V")
    )
    private void polyplus$deferWrite(CompoundTag tag, Path path, Operation<Void> original) {
        polyplus$pendingTag = tag;
    }

    @WrapOperation(
        method = "save",
        //? if >= 1.21.9 {
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Util;safeReplaceFile(Ljava/nio/file/Path;Ljava/nio/file/Path;Ljava/nio/file/Path;)V")
        //?} else {
        /*at = @At(value = "INVOKE", target = "Lnet/minecraft/Util;safeReplaceFile(Ljava/nio/file/Path;Ljava/nio/file/Path;Ljava/nio/file/Path;)V")
        *///?}
    )
    private void polyplus$replaceInBackground(Path current, Path dir, Path backup, Operation<Void> original) {
        CompoundTag tag = polyplus$pendingTag;
        polyplus$pendingTag = null;
        if (tag == null) return;
        ServerListWriter.submit(tag, () -> {
            Path temp = Files.createTempFile(dir, "servers", ".dat");
            NbtIo.write(tag, temp);
            original.call(current, temp, backup);
        });
    }
}
//?} else {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.io.File;
import net.minecraft.client.options.ServerList;
import net.minecraft.nbt.NbtCompound;
import org.polyfrost.polyplus.client.featured.ServerListWriter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerList.class)
public abstract class MixinServerList {
    @WrapOperation(
        method = "load",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NbtIo;read(Ljava/io/File;)Lnet/minecraft/nbt/NbtCompound;")
    )
    private NbtCompound polyplus$readPendingWrite(File file, Operation<NbtCompound> original) {
        NbtCompound pending = ServerListWriter.pending();
        return pending != null ? (NbtCompound) pending.copy() : original.call(file);
    }

    @WrapOperation(
        method = "save",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NbtIo;writeSafely(Lnet/minecraft/nbt/NbtCompound;Ljava/io/File;)V")
    )
    private void polyplus$writeInBackground(NbtCompound tag, File file, Operation<Void> original) {
        ServerListWriter.submit(tag, () -> original.call(tag, file));
    }
}
*///?}
