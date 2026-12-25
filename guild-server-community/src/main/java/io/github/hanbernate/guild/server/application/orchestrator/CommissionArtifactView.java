package io.github.hanbernate.guild.server.application.orchestrator;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.jsonbom.api.BomMapping;

/** One artifact in a query read model. */
@Getter
@Setter
public class CommissionArtifactView {

    @BomMapping("file")
    private Integer file;

    @BomMapping("description")
    private String description;

    public CommissionArtifactView() {
    }

    public static CommissionArtifactView from(ArtifactRef ref) {
        CommissionArtifactView view = new CommissionArtifactView();
        view.setFile(ref.file());
        view.setDescription(ref.description());
        return view;
    }
}
