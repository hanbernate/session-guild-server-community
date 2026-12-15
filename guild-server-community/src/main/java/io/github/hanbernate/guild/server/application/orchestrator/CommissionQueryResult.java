package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.jsonbom.api.BomMapping;

import java.util.ArrayList;
import java.util.List;

/**
 * Result of a commission query.
 *
 * <p>This is an application read model, not a web DTO. It is a JavaBean (no-arg
 * constructor + getters/setters) because jsonbom instantiates the target type
 * and writes only the selected fields; the orchestrator applies the
 * {@code Bom} before returning.</p>
 */
public class CommissionQueryResult {

    @BomMapping("commissions")
    private List<CommissionView> commissions = new ArrayList<>();

    public CommissionQueryResult() {
    }

    public CommissionQueryResult(List<CommissionView> commissions) {
        setCommissions(commissions);
    }

    public List<CommissionView> getCommissions() {
        return commissions;
    }

    public void setCommissions(List<CommissionView> commissions) {
        this.commissions = commissions == null ? new ArrayList<>() : new ArrayList<>(commissions);
    }
}
