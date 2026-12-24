package io.github.hanbernate.guild.api.web.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response of a resume operation. Payload is {@link Data}.
 *
 * <p>The payload reports only what the caller cannot know: whether an archived
 * session was restored and whether the wake-up message was delivered. Commission and
 * session ids are request/path inputs and are not echoed.</p>
 */
@Schema(description = "agent session resumed")
public class ResumeCommissionResponse extends HttpResponse<ResumeCommissionResponse.Data> {

    public ResumeCommissionResponse() {
    }

    public ResumeCommissionResponse(Data data) {
        super(data);
    }

    @Schema(name = "ResumeCommissionData", description = "Resume result payload")
    public static class Data {

        @Schema(description = "Whether an archived session was unarchived")
        private boolean restored;

        @Schema(description = "Whether the wake-up message was delivered")
        private boolean delivered;

        public Data() {
        }

        public boolean isRestored() {
            return restored;
        }

        public void setRestored(boolean restored) {
            this.restored = restored;
        }

        public boolean isDelivered() {
            return delivered;
        }

        public void setDelivered(boolean delivered) {
            this.delivered = delivered;
        }
    }
}
