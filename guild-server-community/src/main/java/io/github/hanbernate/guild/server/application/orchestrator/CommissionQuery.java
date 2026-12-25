package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.jsonbom.api.Bom;

import java.util.List;

/**
 * Query for commissions by id; ordering is preserved by the result.
 *
 * <p>{@code bom} is the normalised interface BOM. The orchestrator transforms
 * it to the upstream BOM before the repository sees it.</p>
 */
public record CommissionQuery(List<String> commissionIds, Bom bom) {

    public CommissionQuery {
        List<String> ids = commissionIds == null ? List.of() : List.copyOf(commissionIds);
        ids.forEach(ValidationUtils::requireCommissionId);
        commissionIds = ids;
        bom = CommissionBomDefaults.withControlFields(bom);
    }

    public CommissionQuery(List<String> commissionIds) {
        this(commissionIds, null);
    }
}
