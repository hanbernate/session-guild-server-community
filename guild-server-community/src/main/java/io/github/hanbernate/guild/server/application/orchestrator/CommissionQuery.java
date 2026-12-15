package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.jsonbom.api.Bom;

import java.util.List;

/** Query for commissions by id; ordering is preserved by the result. */
public record CommissionQuery(List<String> commissionIds, Bom bom) {

    public CommissionQuery {
        List<String> ids = commissionIds == null ? List.of() : List.copyOf(commissionIds);
        ids.forEach(GuildIds::requireCommissionId);
        commissionIds = ids;
        bom = CommissionBomDefaults.withControlFields(bom);
    }

    public CommissionQuery(List<String> commissionIds) {
        this(commissionIds, null);
    }
}
