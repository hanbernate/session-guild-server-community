package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.jsonbom.api.BomMapping;

/** One artifact in a jsonbom query result. */
public class CommissionArtifactView {

    @BomMapping("path")
    private String path;

    @BomMapping("description")
    private String description;

    @BomMapping("exists")
    private Boolean exists;

    @BomMapping("bytes")
    private Long bytes;

    @BomMapping("isDirectory")
    private Boolean isDirectory;

    public CommissionArtifactView() {
    }

    public static CommissionArtifactView from(ArtifactRef ref) {
        CommissionArtifactView view = new CommissionArtifactView();
        view.setPath(ref.path());
        view.setDescription(ref.description());
        view.setExists(ref.exists());
        view.setBytes(ref.bytes());
        view.setIsDirectory(ref.directory());
        return view;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Boolean getExists() {
        return exists;
    }

    public void setExists(Boolean exists) {
        this.exists = exists;
    }

    public Long getBytes() {
        return bytes;
    }

    public void setBytes(Long bytes) {
        this.bytes = bytes;
    }

    public Boolean getIsDirectory() {
        return isDirectory;
    }

    public void setIsDirectory(Boolean isDirectory) {
        this.isDirectory = isDirectory;
    }
}
