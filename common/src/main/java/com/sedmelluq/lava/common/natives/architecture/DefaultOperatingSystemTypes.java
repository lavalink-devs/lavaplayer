package com.sedmelluq.lava.common.natives.architecture;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Paths;

public enum DefaultOperatingSystemTypes implements OperatingSystemType {
    LINUX("linux", "lib", ".so"),
    LINUX_MUSL("linux-musl", "lib", ".so"),
    // Android (e.g. a JDK running in Termux)
    LINUX_BIONIC("linux-bionic", "lib", ".so"),
    WINDOWS("win", "", ".dll"),
    DARWIN("darwin", "lib", ".dylib"),
    SOLARIS("solaris", "lib", ".so");

    private static final Logger log = LoggerFactory.getLogger(DefaultOperatingSystemTypes.class);
    private static volatile OperatingSystemType cachedLinux;

    private final String identifier;
    private final String libraryFilePrefix;
    private final String libraryFileSuffix;

    DefaultOperatingSystemTypes(String identifier, String libraryFilePrefix, String libraryFileSuffix) {
        this.identifier = identifier;
        this.libraryFilePrefix = libraryFilePrefix;
        this.libraryFileSuffix = libraryFileSuffix;
    }

    @Override
    public String identifier() {
        return identifier;
    }

    @Override
    public String libraryFilePrefix() {
        return libraryFilePrefix;
    }

    @Override
    public String libraryFileSuffix() {
        return libraryFileSuffix;
    }

    public static OperatingSystemType detect() {
        String osFullName = System.getProperty("os.name");

        if (osFullName.startsWith("Windows")) {
            return WINDOWS;
        } else if (osFullName.startsWith("Mac OS X")) {
            return DARWIN;
        } else if (osFullName.startsWith("Solaris")) {
            return SOLARIS;
        } else if (osFullName.toLowerCase().startsWith("linux")) {
            return detectLinuxLibc();
        } else {
            throw new IllegalArgumentException("Unknown operating system: " + osFullName);
        }
    }

    private static OperatingSystemType detectLinuxLibc() {
        OperatingSystemType type = cachedLinux;
        if (type == null) {
            synchronized (DefaultOperatingSystemTypes.class) {
                type = cachedLinux;
                if (type == null) {
                    type = readLinuxLibc();
                    log.debug("linux libc type: {}", type.identifier());
                    cachedLinux = type;
                }
            }
        }
        return type;
    }

    private static OperatingSystemType readLinuxLibc() {
        // Android's own runtime (ART), no need to look at the mapped libc
        if (System.getProperty("java.vm.vendor", "").contains("Android")) {
            return LINUX_BIONIC;
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(Files.newInputStream(Paths.get("/proc/self/maps"))))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.contains("-musl-")) {
                    return LINUX_MUSL;
                }
                // Android 10+: /apex/com.android.runtime/lib64/bionic/libc.so, older: /system/lib64/libc.so
                if (line.endsWith("/bionic/libc.so") || line.endsWith("/system/lib64/libc.so") || line.endsWith("/system/lib/libc.so")) {
                    return LINUX_BIONIC;
                }
            }
        } catch (IOException fail) {
            log.error("Failed to detect libc type, assuming glibc", fail);
        }
        return LINUX;
    }
}
