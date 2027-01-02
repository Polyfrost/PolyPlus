package org.polyfrost.polyplus.client.network.eos;

import gg.sona.eos.internal.foreign.jni.NativeBridge;
import gg.sona.eos.internal.foreign.jni.NativeTypeCode;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

// Java because the EOS SDK's NativeBridge is Kotlin internal, so Kotlin code can't call it
@SuppressWarnings("PreferKotlin")
public final class EosLowDescriptors {
    private static final Logger LOGGER = LogManager.getLogger();

    private static final String LIBRARY = "libpolyplus-eos-fds.dylib";
    private static final int RESERVED = 192;

    private static final List<InputStream> HOLD = new ArrayList<>();
    private static final List<InputStream> ADOPTED = new ArrayList<>();

    private static long device;
    private static long inode;
    private static long library;
    private static boolean tried;

    private EosLowDescriptors() {
    }

    public static synchronized void hold() {
        if (tried || !HOLD.isEmpty()) return;
        try {
            Path file = Files.createTempFile("polyplus-eos-hold", null);
            try {
                device = ((Number) Files.getAttribute(file, "unix:dev")).longValue();
                inode = ((Number) Files.getAttribute(file, "unix:ino")).longValue();
                while (HOLD.size() < RESERVED) HOLD.add(new FileInputStream(file.toFile()));
            } finally {
                Files.deleteIfExists(file);
            }
        } catch (IOException error) {
            LOGGER.warn("Could only hold {} file descriptors for EOS", HOLD.size(), error);
        }
    }

    public static synchronized void release() {
        for (InputStream stream : HOLD) {
            try {
                stream.close();
            } catch (IOException error) {
                LOGGER.debug("Could not close a held file descriptor", error);
            }
        }
        HOLD.clear();
    }

    public static synchronized void releaseReserve() {
        if (library != 0L) call(library, "polyplus_eos_fds_release");
    }

    public static synchronized void install() {
        if (tried || HOLD.isEmpty()) return;
        tried = true;
        try {
            long loaded = load();
            int held = call(loaded, "polyplus_eos_fds_adopt", device, inode);
            if (held == 0) throw new IllegalStateException("none of the held descriptors are below " + EosFailureDiagnosis.FD_SETSIZE);
            if (call(loaded, "polyplus_eos_fds_install") != 0) throw new IllegalStateException("the EOS library's imports were not found");
            library = loaded;
            ADOPTED.addAll(HOLD);
            HOLD.clear();
            LOGGER.info("Holding {} of {} low file descriptors for EOS", held, RESERVED);
        } catch (Throwable error) {
            LOGGER.warn("Could not give EOS low file descriptors; multiplayer needs fewer than {} files open", EosFailureDiagnosis.FD_SETSIZE, error);
            release();
        }
    }

    public static synchronized int held() {
        return library == 0L ? 0 : call(library, "polyplus_eos_fds_held");
    }

    private static long load() throws IOException {
        Path file = Files.createTempFile("polyplus-eos-fds", ".dylib");
        try (InputStream stream = EosLowDescriptors.class.getResourceAsStream("/natives/" + LIBRARY)) {
            if (stream == null) throw new IOException(LIBRARY + " isn't bundled");
            Files.copy(stream, file, StandardCopyOption.REPLACE_EXISTING);
            long handle = NativeBridge.nOpenLibrary(file.toString());
            if (handle == 0L) throw new IOException("could not load " + LIBRARY);
            return handle;
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static int call(long library, String name, long... arguments) {
        long function = NativeBridge.nFindSymbol(library, name);
        if (function == 0L) throw new IllegalStateException(LIBRARY + " has no " + name);
        byte[] types = new byte[arguments.length];
        Arrays.fill(types, NativeTypeCode.LONG);
        return (int) NativeBridge.nCall(function, types, NativeTypeCode.INT, arguments);
    }
}
