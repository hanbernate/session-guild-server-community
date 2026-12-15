package io.github.hanbernate.guild.server;

import io.github.hanbernate.guild.server.config.DataDirectoryInitializer;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Community Guild Server.
 *
 * <p>The HTTP adapter lives in this module; {@code guild-api} contains only the
 * plugin-facing interface, DTOs and orchestration contracts. The data directory
 * is created by an initializer because H2 does not create the parent directory
 * of a file database itself.</p>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class GuildServerApplication {

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(GuildServerApplication.class);
        application.addInitializers(new DataDirectoryInitializer());
        application.run(args);
    }
}
