package io.github.hanbernate.guild.api.web.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Optional node counts on the authenticated health response.
 */
@Schema(description = "Registered node counts")
public class NodeCounts {

    @Schema(description = "Total registered nodes", example = "3")
    private int total;

    @Schema(description = "Nodes with a live link", example = "2")
    private int online;

    @Schema(description = "Nodes currently offline", example = "1")
    private int offline;

    public NodeCounts() {
    }

    public int getTotal() {
        return total;
    }

    public void setTotal(int total) {
        if (total < 0) {
            throw new IllegalArgumentException("total must not be negative");
        }
        this.total = total;
    }

    public int getOnline() {
        return online;
    }

    public void setOnline(int online) {
        if (online < 0) {
            throw new IllegalArgumentException("online must not be negative");
        }
        this.online = online;
    }

    public int getOffline() {
        return offline;
    }

    public void setOffline(int offline) {
        if (offline < 0) {
            throw new IllegalArgumentException("offline must not be negative");
        }
        this.offline = offline;
    }
}
