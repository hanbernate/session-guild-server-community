package io.github.hanbernate.guild.server.application.orchestrator;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.jsonbom.api.BomMapping;

/** One attachment descriptor in a query read model. */
@Getter
@Setter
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
}
