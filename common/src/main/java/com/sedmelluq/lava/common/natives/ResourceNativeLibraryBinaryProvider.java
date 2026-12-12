package com.sedmelluq.lava.common.natives;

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

        return getLibraryStream(systemType.formatSystemName(), systemType, libraryName);
    }

    private InputStream getLibraryStream(String systemName, SystemType systemType, String libraryName) {
        String resourcePath = nativesRoot + systemName + "/" + systemType.formatLibraryName(libraryName);

        log.debug("Native library {}: trying to find from resources at {} with {} as classloader reference", libraryName,
            resourcePath, classLoaderSample.getName());

        return classLoaderSample.getResourceAsStream(resourcePath);
    }
}
