package io.github.hanbernate.guild.server.config;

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
public class GuildProperties {

    private String dataDir = "./build/guild-data";
    private Node node = new Node();
    private Control control = new Control();
    private List<NodeConfig> nodes = new ArrayList<>();

    public String getDataDir() {
        return dataDir;
    }

    public void setDataDir(String dataDir) {
        this.dataDir = dataDir;
    }

    public Node getNode() {
        return node;
    }

    public void setNode(Node node) {
        this.node = node;
    }

    public Control getControl() {
        return control;
    }

    public void setControl(Control control) {
        this.control = control;
    }

    public List<NodeConfig> getNodes() {
        return nodes;
    }

    public void setNodes(List<NodeConfig> nodes) {
        this.nodes = nodes == null ? new ArrayList<>() : nodes;
    }

    public static class Node {
        private String id = "guild-hub";
        private String name = "社区公会";
        private String description = "Community Guild Server";

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }
    }

    public static class Control {
        private String path = "/guild-remote/v1";
        private DataSize maxBodyBytes = DataSize.ofMegabytes(2);
        private Duration timestampSkew = Duration.ofMinutes(5);

        public String getPath() {
            return path;
        }

        public void setPath(String path) {
            this.path = path;
        }

        public DataSize getMaxBodyBytes() {
            return maxBodyBytes;
        }

        public void setMaxBodyBytes(DataSize maxBodyBytes) {
            this.maxBodyBytes = maxBodyBytes;
        }

        public Duration getTimestampSkew() {
            return timestampSkew;
        }

        public void setTimestampSkew(Duration timestampSkew) {
            this.timestampSkew = timestampSkew;
        }
    }

    public static class NodeConfig {
        private String id;
        private String name;
        private String description;
        private String publicKey;
        private boolean origin = true;
        private boolean worker = true;
        private boolean enabled = true;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String getPublicKey() {
            return publicKey;
        }

        public void setPublicKey(String publicKey) {
            this.publicKey = publicKey;
        }

        public boolean isOrigin() {
            return origin;
        }

        public void setOrigin(boolean origin) {
            this.origin = origin;
        }

        public boolean isWorker() {
            return worker;
        }

        public void setWorker(boolean worker) {
            this.worker = worker;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
    }
}
