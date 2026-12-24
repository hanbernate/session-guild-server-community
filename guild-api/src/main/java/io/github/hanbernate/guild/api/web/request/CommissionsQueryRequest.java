package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.jsonbom.api.Bom;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * Query for {@code POST /commissions}.
 *
 * <p>Commissions are addressed by id only: the request is the id list plus the
 * jsonbom tree that selects which response fields are populated. An empty list
 * matches nothing.</p>
 */
@Schema(description = "On-demand commission query")
public class CommissionsQueryRequest {

    @Schema(description = "Commission ids to read; at most 200 entries, an empty list matches nothing")
    private List<String> commissionIds = new ArrayList<>();

    @Schema(description = "jsonbom field selection tree; keys are response field names",
            example = """
                    {
                      "commissions": {
                        "commissionId": "",
                        "status": "",
                        "outcome": "",
                        "summary": "",
                        "round": "",
                        "title": "",
                        "group": "",
                        "access": "",
                        "artifacts": {
                          "file": "",
                          "description": ""
                        },
                        "checkedAt": "",
                        "code": "",
                        "error": ""
                      }
                    }
                    """)
    private Bom bom;

    public CommissionsQueryRequest() {
    }

    public List<String> getCommissionIds() {
        return commissionIds;
    }

    public void setCommissionIds(List<String> commissionIds) {
        List<String> copy = commissionIds == null ? List.of() : new ArrayList<>(commissionIds);
        if (copy.size() > GuildProtocol.MAX_BATCH_STATUS) {
            throw new IllegalArgumentException(
                    "at most " + GuildProtocol.MAX_BATCH_STATUS + " commission ids per query");
        }
        copy.forEach(GuildIds::requireCommissionId);
        this.commissionIds = new ArrayList<>(copy);
    }

    public Bom getBom() {
        return bom;
    }

    public void setBom(Bom bom) {
        this.bom = bom;
    }
}
