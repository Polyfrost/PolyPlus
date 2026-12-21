package org.polyfrost.polyplus.client.network.eos;

import gg.sona.eos.internal.foreign.jni.NativeBridge;
import gg.sona.eos.internal.foreign.jni.NativeTypeCode;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class EosLowDescriptors {
    private static final Logger LOGGER = LogManager.getLogger();

    private static final String LIBRARY = "libpolyplus-eos-fds.dylib";
    private static final int RESERVED = 192;

    private static long library;

    private EosLowDescriptors() {
    }

    public static synchronized void reserve() {
        if (library != 0L) return;
        try {
            library = load();
            int held = call("polyplus_eos_fds_reserve", RESERVED);
            if (held < RESERVED) {
                LOGGER.warn("Only {} of {} low file descriptors were free for EOS, {} files are already open", held, RESERVED, EosFailureDiagnosis.INSTANCE.openFileDescriptors());
            }
        } catch (Throwable error) {
            LOGGER.warn("Could not reserve low file descriptors for EOS", error);
        }
    }

    public static synchronized void install() {
        if (library == 0L) return;
        try {
            if (call("polyplus_eos_fds_install") != 0) throw new IllegalStateException("the EOS library's imports were not found");
            LOGGER.info("Holding {} low file descriptors for EOS, {} files are open", held(), EosFailureDiagnosis.INSTANCE.openFileDescriptors());
        } catch (Throwable error) {
            LOGGER.warn("Could not give EOS low file descriptors; multiplayer needs fewer than {} files open", EosFailureDiagnosis.FD_SETSIZE, error);
        }
    }

    public static synchronized int held() {
        return library == 0L ? 0 : call("polyplus_eos_fds_held");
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

    private static int call(String name, int... arguments) {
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
