package io.github.hanbernate.guild.server.config;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Creates the data directory before the DataSource is built.
 *
 * <p>H2 file mode does not create missing parent directories, and the SQL
 * initializer runs during context refresh. Creating the directories from an
 * {@link ApplicationContextInitializer} is early enough and does nothing when
 * the same path already exists.</p>
 */
public class DataDirectoryInitializer
        implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        String dataDir = applicationContext.getEnvironment()
                .getProperty("guild.data-dir", "./build/guild-data");
        try {
            Path root = Path.of(dataDir).toAbsolutePath().normalize();
            Files.createDirectories(root.resolve("db"));
            Files.createDirectories(root.resolve("blobs"));
            Files.createDirectories(root.resolve("tmp"));
        } catch (IOException | RuntimeException failure) {
            throw new GuildException(GuildErrorCode.SERVER,
                    "could not create guild data directory " + dataDir, failure);
        }
    }
}
