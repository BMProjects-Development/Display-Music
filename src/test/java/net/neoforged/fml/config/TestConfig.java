package net.neoforged.fml.config;

import com.electronwill.nightconfig.core.CommentedConfig;

public final class TestConfig {
    public static IConfigSpec.ILoadedConfig inMemory(CommentedConfig config) {
        return new LoadedConfig(config, null, null);
    }
}
