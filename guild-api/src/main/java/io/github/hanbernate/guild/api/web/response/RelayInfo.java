package io.github.hanbernate.guild.api.web.response;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Guild Server extension describing a relayed commission; the existing plugin ignores it.
 */
@Schema(description = "Guild Server relay metadata")
@Getter
@Setter
public class RelayInfo {

    @Schema(description = "Original origin node id")
    @BomMapping("originNodeId")
    private String originNodeId;

    @Schema(description = "Worker node id")
    @BomMapping("targetNodeId")
    private String targetNodeId;

    public RelayInfo() {
    }
}
