package io.github.hanbernate.guild.api.web.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

/**
 * Response of {@code POST /node}.
 */
@Getter
@Setter
@Schema(description = "Node profile snapshot accepted")
public class NodeReportResponse extends HttpResponse<NodeReportResponse.Data> {

    public NodeReportResponse() {
    }

    public NodeReportResponse(Data data) {
        super(data);
    }

    @Getter
    @Setter
    @Schema(name = "NodeReportData", description = "Accepted node profile snapshot")
    public static class Data {

        @Schema(description = "Node id that was updated", example = "winbox")
        private String nodeId;

        @Schema(description = "Number of workspaces now exposed by the node", example = "1")
        private int workspaceCount;

        @Schema(description = "Server time of the profile update, UTC ISO-8601",
                example = "2026-12-24T03:58:00Z")
        private String updatedAt;

        public Data() {
        }

        public Data(String nodeId, int workspaceCount, String updatedAt) {
            this.nodeId = nodeId;
            this.workspaceCount = workspaceCount;
            this.updatedAt = updatedAt;
        }
    }
}
