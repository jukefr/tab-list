package fr.juke.util;

import net.neoforged.fml.loading.FMLPaths;

import java.nio.file.Path;

/**
 * Loader-specific paths live here so the config code stays shared between the Fabric and
 * NeoForge builds.
 */
public final class Paths {
    private Paths() {
    }

    public static Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }
}
