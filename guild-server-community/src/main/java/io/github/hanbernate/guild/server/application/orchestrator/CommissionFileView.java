package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.jsonbom.api.BomMapping;

/** One attachment descriptor in a jsonbom query result. */
public class CommissionFileView {

    @BomMapping("digest")
    private String digest;

    @BomMapping("name")
    private String name;

    @BomMapping("bytes")
    private Long bytes;

    public CommissionFileView() {
    }

    public static CommissionFileView from(FileRef ref) {
        CommissionFileView view = new CommissionFileView();
        view.setDigest(ref.digest());
        view.setName(ref.name());
        view.setBytes(ref.bytes());
        return view;
    }

    public String getDigest() {
        return digest;
    }

    public void setDigest(String digest) {
        this.digest = digest;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Long getBytes() {
        return bytes;
    }

    public void setBytes(Long bytes) {
        this.bytes = bytes;
    }
}
