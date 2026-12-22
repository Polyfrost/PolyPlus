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
import java.util.List;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class EosLowDescriptors {
    private static final Logger LOGGER = LogManager.getLogger();

    private static final String LIBRARY = "libpolyplus-eos-fds.dylib";
    private static final int RESERVED = 192;

    private static final List<InputStream> HOLD = new ArrayList<>();

    private static long library;
    private static boolean tried;

    private EosLowDescriptors() {
    }

    public static synchronized void hold() {
        try {
            while (HOLD.size() < RESERVED) HOLD.add(new FileInputStream("/dev/null"));
        } catch (IOException error) {
            LOGGER.warn("Could only hold {} file descriptors for EOS", HOLD.size(), error);
        }
    }

    public static synchronized void release() {
        while (!HOLD.isEmpty()) releaseOne();
    }

    private static void releaseOne() {
        try {
            HOLD.remove(HOLD.size() - 1).close();
        } catch (IOException ignored) {
        }
    }

    public static synchronized void releaseReserve() {
        if (library != 0L) call(library, "polyplus_eos_fds_release");
    }

    public static synchronized void install() {
        if (tried || HOLD.isEmpty()) return;
        tried = true;
        try {
            long loaded = load();
            if (call(loaded, "polyplus_eos_fds_install") != 0) throw new IllegalStateException("the EOS library's imports were not found");
            call(loaded, "polyplus_eos_fds_reserve", 0);
            library = loaded;
            int held = 0;
            // one at a time, so a thread opening files meanwhile can't take the whole reserve
            while (!HOLD.isEmpty()) {
                releaseOne();
                held = call(library, "polyplus_eos_fds_reserve", held + 1);
            }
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

    private static int call(long library, String name, int... arguments) {
        long function = NativeBridge.nFindSymbol(library, name);
        if (function == 0L) throw new IllegalStateException(LIBRARY + " has no " + name);
        byte[] types = new byte[arguments.length];
        long[] values = new long[arguments.length];
        for (int i = 0; i < arguments.length; i++) {
            types[i] = NativeTypeCode.INT;
            values[i] = arguments[i];
        }
        return (int) NativeBridge.nCall(function, types, NativeTypeCode.INT, values);
    }
}
