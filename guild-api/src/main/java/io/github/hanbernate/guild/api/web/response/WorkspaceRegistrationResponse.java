package io.github.hanbernate.guild.api.web.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response of {@code POST /workspaces}.
 */
@Schema(description = "Workspace snapshot accepted")
public class WorkspaceRegistrationResponse extends HttpResponse<WorkspaceRegistrationResponse.Data> {

    public WorkspaceRegistrationResponse() {
    }

    public WorkspaceRegistrationResponse(Data data) {
        super(data);
    }

    @Schema(name = "WorkspaceRegistrationData", description = "Registration result")
    public static class Data {

        @Schema(description = "Number of workspaces now exposed by the caller", example = "2")
        private int count;

        public Data() {
        }

        public Data(int count) {
            this.count = count;
        }

        public int getCount() {
            return count;
        }

        public void setCount(int count) {
            if (count < 0) {
                throw new IllegalArgumentException("count must not be negative: " + count);
            }
            this.count = count;
        }
    }
}
