package com.sedmelluq.discord.lavaplayer.natives;

import com.sedmelluq.lava.common.natives.NativeLibraryLoader;
import com.sedmelluq.lava.common.natives.architecture.DefaultOperatingSystemTypes;

/**
 * Methods for loading the connector library.
 */
public class ConnectorNativeLibLoader {
    private static final NativeLibraryLoader[] loaders = new NativeLibraryLoader[]{
        // Older natives link mpg123 dynamically on Windows and ship its dll, newer ones link it statically
        NativeLibraryLoader.createFiltered(ConnectorNativeLibLoader.class, "libmpg123-0",
            it -> it.osType == DefaultOperatingSystemTypes.WINDOWS && ConnectorNativeLibLoader.class.getResource(
                "/natives/" + it.formatSystemName() + "/" + it.formatLibraryName("libmpg123-0")) != null),
        NativeLibraryLoader.create(ConnectorNativeLibLoader.class, "connector")
    };

    /**
     * Loads the connector library with its dependencies for the current system
     */
    public static void loadConnectorLibrary() {
        for (NativeLibraryLoader loader : loaders) {
            loader.load();
        }
    }
}
