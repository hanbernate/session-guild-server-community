package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Request of {@code POST /commissions/{commissionId}/resume}.
 *
 * <p>Carries no session id: the receiver resolves the agent session from
 * {@code commissionId} in its own ledger, so a caller cannot wake someone else's
 * session.</p>
 */
@Schema(description = "Wake or restore a agent session")
public class ResumeCommissionRequest {

    @Schema(description = "Commission id; the path parameter is authoritative")
    private String commissionId;

    public ResumeCommissionRequest() {
    }

    public String getCommissionId() {
        return commissionId;
    }

    public void setCommissionId(String commissionId) {
        this.commissionId = commissionId == null || commissionId.isBlank() ? null : GuildIds.requireCommissionId(commissionId);
    }
}
