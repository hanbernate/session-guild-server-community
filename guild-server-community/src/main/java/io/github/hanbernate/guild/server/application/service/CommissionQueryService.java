package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.server.application.orchestrator.CommissionAclView;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionArtifactView;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionFileView;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionQuery;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionQueryResult;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionView;
import io.github.hanbernate.guild.server.domain.model.CommissionAcl;
import io.github.hanbernate.guild.server.domain.model.CommissionProjection;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure query logic: query + projection rows in, complete read model out.
 *
 * <p>No IO, no Mono, no jsonbom. It produces the complete read model, including
 * missing items; the orchestrator applies the BOM as a mapping step.</p>
 */
@Service
public class CommissionQueryService {

    private final Clock clock;

    public CommissionQueryService(Clock clock) {
        this.clock = clock;
    }

    public CommissionQueryResult assemble(CommissionQuery query, List<CommissionProjection> projections) {
        if (query.commissionIds().isEmpty()) {
            return new CommissionQueryResult(List.of());
        }
        Map<String, CommissionProjection> byId = new HashMap<>();
        for (CommissionProjection projection : projections) {
            byId.put(projection.commissionId(), projection);
        }
        List<CommissionView> views = new ArrayList<>(query.commissionIds().size());
        for (String commissionId : query.commissionIds()) {
            CommissionProjection projection = byId.get(commissionId);
            views.add(projection == null
                    ? CommissionView.missing(commissionId, "not-found",
                            "commission " + commissionId + " is not readable by this caller")
                    : toView(projection));
        }
        return new CommissionQueryResult(views);
    }

    private CommissionView toView(CommissionProjection row) {
        CommissionView view = new CommissionView();
        view.setCommissionId(row.commissionId());
        view.setStatus(row.status());
        view.setRound(row.roundNo());
        view.setSummary(row.summary());
        view.setOutcome(row.outcome());
        view.setArtifacts(row.artifacts().stream().map(CommissionArtifactView::from).toList());
        view.setFiles(row.files().stream().map(CommissionFileView::from).toList());
        view.setTitle(row.title());
        view.setGroupId(row.groupId());
        if (row.accessMode() != null) {
            CommissionAcl acl = CommissionAcl.fromSymbolic(row.accessMode());
            view.setAccess(new CommissionAclView(acl.owner(), acl.group(), acl.other()));
        }
        view.setCheckedAt(clock.millis());
        view.setMissing(false);
        return view;
    }
}
