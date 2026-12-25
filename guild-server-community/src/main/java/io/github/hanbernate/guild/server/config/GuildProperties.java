package io.github.hanbernate.guild.server.config;

import lombok.Getter;
import lombok.Setter;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Bound {@code guild.*} settings.
 *
 * <p>Only the Guild Server identity, transport limits and the static node list are here.
 * Node/group/public-key configuration will move to a hot-reloaded directory
 * file; commission data never lives in configuration.</p>
 */
@ConfigurationProperties(prefix = "guild")
@Getter
@Setter
public class GuildProperties {

    private String dataDir = "./build/guild-data";
    private Node node = new Node();
    private Control control = new Control();
    private Web web = new Web();
    private List<NodeConfig> nodes = new ArrayList<>();

    @Getter
    @Setter
    public static class Node {
        private String id = "guild-hub";
        private String name = "社区公会";
        private String description = "Community Guild Server";
    }

    @Getter
    @Setter
    public static class Control {
        private String path = "/guild-remote/v1";
        private DataSize maxBodyBytes = DataSize.ofMegabytes(2);
        private Duration timestampSkew = Duration.ofMinutes(5);
    }

    @Getter
    @Setter
    public static class NodeConfig {
        private String id;
        private String name;
        private String description;
        private String publicKey;
        private boolean origin = true;
        private boolean worker = true;
        private boolean enabled = true;
        private List<String> groups = new ArrayList<>();
    }

    /**
     * Admin-only web console settings. The configured token is compared with the
     * login password; an empty token keeps the console disabled.
     */
    @Getter
    @Setter
    public static class Web {
        private String adminToken = "";
        private Duration sessionTtl = Duration.ofHours(12);
    }
}
