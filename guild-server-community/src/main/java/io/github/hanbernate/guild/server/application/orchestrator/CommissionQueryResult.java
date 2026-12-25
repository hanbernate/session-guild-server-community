package io.github.hanbernate.guild.server.application.orchestrator;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.jsonbom.api.BomMapping;

import java.util.ArrayList;
import java.util.List;

/**
 * Result of a commission query.
 *
 * <p>This is an application read model, not a web DTO. Its {@code @BomMapping}
 * schema is the target of the interface-BOM → upstream-BOM transformation; the
 * HTTP adapter maps it onto the wire response with the interface BOM.</p>
 */
@Getter
@Setter
public class CommissionQueryResult {

    @BomMapping("commissions")
    private List<CommissionView> commissions = new ArrayList<>();

    public CommissionQueryResult() {
    }

    public CommissionQueryResult(List<CommissionView> commissions) {
        setCommissions(commissions);
    }
}
