package com.sedmelluq.lava.common.natives;

import com.sedmelluq.lava.common.natives.architecture.DefaultArchitectureTypes;
import com.sedmelluq.lava.common.natives.architecture.DefaultOperatingSystemTypes;
import com.sedmelluq.lava.common.natives.architecture.SystemType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;

public class ResourceNativeLibraryBinaryProvider implements NativeLibraryBinaryProvider {
    private static final Logger log = LoggerFactory.getLogger(ResourceNativeLibraryBinaryProvider.class);

    private final Class<?> classLoaderSample;
    private final String nativesRoot;

    public ResourceNativeLibraryBinaryProvider(Class<?> classLoaderSample, String nativesRoot) {
        this.classLoaderSample = classLoaderSample != null ? classLoaderSample : ResourceNativeLibraryBinaryProvider.class;
        this.nativesRoot = nativesRoot;
    }

    @Override
    public InputStream getLibraryStream(SystemType systemType, String libraryName) {
        // macOS natives can be built per architecture (darwin-aarch64), prefer those over the universal binary (darwin)
        if (systemType.osType == DefaultOperatingSystemTypes.DARWIN) {
            InputStream stream = getLibraryStream("darwin-" + systemType.architectureType.identifier(), systemType, libraryName);
            if (stream != null) {
                return stream;
            }
        }

        InputStream stream = getLibraryStream(systemType.formatSystemName(), systemType, libraryName);

        // armhf & aarch32 JVMs run armv7 hard-float binaries, which libraries without builds for these folders ship as linux-arm
        if (stream == null && systemType.osType == DefaultOperatingSystemTypes.LINUX
            && (systemType.architectureType == DefaultArchitectureTypes.ARM_HF
            || systemType.architectureType == DefaultArchitectureTypes.ARMv8_32)) {
            stream = getLibraryStream("linux-" + DefaultArchitectureTypes.ARM.identifier(), systemType, libraryName);
        }

        return stream;
    }

    private InputStream getLibraryStream(String systemName, SystemType systemType, String libraryName) {
        String resourcePath = nativesRoot + systemName + "/" + systemType.formatLibraryName(libraryName);

        log.debug("Native library {}: trying to find from resources at {} with {} as classloader reference", libraryName,
            resourcePath, classLoaderSample.getName());

        return classLoaderSample.getResourceAsStream(resourcePath);
    }
}
