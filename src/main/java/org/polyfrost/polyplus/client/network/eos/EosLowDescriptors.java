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
    private static final int MINIMUM = 32;

    private static final List<InputStream> HOLD = new ArrayList<>();

    private static long library;
    private static boolean tried;
    private static boolean exhausted;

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
        for (InputStream stream : HOLD) {
            try {
                stream.close();
            } catch (IOException ignored) {
            }
        }
        HOLD.clear();
    }

    public static synchronized void releaseReserve() {
        if (library != 0L) call(library, "polyplus_eos_fds_release");
    }

    public static synchronized void installIfNeeded() {
        if (tried) return;
        Long open = EosFailureDiagnosis.INSTANCE.openFileDescriptors();
        if (HOLD.isEmpty() && (open == null || !nearLimit(open))) return;
        tried = true;
        try {
            long loaded = load();
            if (call(loaded, "polyplus_eos_fds_install") != 0) throw new IllegalStateException("the EOS library's imports were not found");
            call(loaded, "polyplus_eos_fds_reserve", 0);
            release();
            library = loaded;
            int held = call(library, "polyplus_eos_fds_reserve", RESERVED);
            exhausted = held < MINIMUM;
            LOGGER.info("Holding {} of {} low file descriptors for EOS, {} files are open", held, RESERVED, open);
        } catch (Throwable error) {
            LOGGER.warn("Could not give EOS low file descriptors; multiplayer needs fewer than {} files open", EosFailureDiagnosis.FD_SETSIZE, error);
            release();
        }
    }

    public static boolean nearLimit(long open) {
        return open + RESERVED >= EosFailureDiagnosis.FD_SETSIZE;
    }

    public static synchronized boolean exhausted() {
        return exhausted;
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
