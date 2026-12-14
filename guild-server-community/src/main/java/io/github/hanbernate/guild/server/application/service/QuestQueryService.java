package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.server.application.orchestrator.QuestAclView;
import io.github.hanbernate.guild.server.application.orchestrator.QuestArtifactView;
import io.github.hanbernate.guild.server.application.orchestrator.QuestFileView;
import io.github.hanbernate.guild.server.application.orchestrator.QuestQuery;
import io.github.hanbernate.guild.server.application.orchestrator.QuestQueryResult;
import io.github.hanbernate.guild.server.application.orchestrator.QuestView;
import io.github.hanbernate.guild.server.domain.model.QuestAcl;
import io.github.hanbernate.guild.server.domain.model.QuestProjection;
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
public class QuestQueryService {

    private final Clock clock;

    public QuestQueryService(Clock clock) {
        this.clock = clock;
    }

    public QuestQueryResult assemble(QuestQuery query, List<QuestProjection> projections) {
        if (query.questIds().isEmpty()) {
            return new QuestQueryResult(List.of());
        }
        Map<String, QuestProjection> byId = new HashMap<>();
        for (QuestProjection projection : projections) {
            byId.put(projection.questId(), projection);
        }
        List<QuestView> views = new ArrayList<>(query.questIds().size());
        for (String questId : query.questIds()) {
            QuestProjection projection = byId.get(questId);
            views.add(projection == null
                    ? QuestView.missing(questId, "not-found",
                            "quest " + questId + " is not readable by this caller")
                    : toView(projection));
        }
        return new QuestQueryResult(views);
    }

    private QuestView toView(QuestProjection row) {
        QuestView view = new QuestView();
        view.setQuestId(row.questId());
        view.setStatus(row.status());
        view.setRound(row.roundNo());
        view.setSummary(row.summary());
        view.setOutcome(row.outcome());
        view.setArtifacts(row.artifacts().stream().map(QuestArtifactView::from).toList());
        view.setFiles(row.files().stream().map(QuestFileView::from).toList());
        view.setTitle(row.title());
        view.setGroupId(row.groupId());
        if (row.accessMode() != null) {
            QuestAcl acl = QuestAcl.fromSymbolic(row.accessMode());
            view.setAccess(new QuestAclView(acl.owner(), acl.group(), acl.other()));
        }
        view.setCheckedAt(clock.millis());
        view.setMissing(false);
        return view;
    }
}
