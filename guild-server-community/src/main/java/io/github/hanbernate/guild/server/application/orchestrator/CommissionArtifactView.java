package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.jsonbom.api.BomMapping;

/** One artifact in a jsonbom query result. */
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

    public Integer getFile() {
        return file;
    }

    public void setFile(Integer file) {
        this.file = file;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
