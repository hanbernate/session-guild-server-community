package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

/** Latest observed runtime state of the agent session. */
@Schema(description = "Observed runtime state")
public class CommissionRuntime {

    @Schema(description = "Whether the agent session is archived", example = "false")
    @BomMapping("archived")
    private Boolean archived;

    @Schema(description = "Whether the agent turn is running", example = "false")
    @BomMapping("running")
    private Boolean running;

    @Schema(description = "Whether the agent session is active", example = "true")
    @BomMapping("active")
    private Boolean active;

    @Schema(description = "Observation timestamp, Unix epoch milliseconds", example = "1798000000000")
    @BomMapping("checkedAt")
    private Long checkedAt;

    public CommissionRuntime() {
    }

    public Boolean getArchived() {
        return archived;
    }

    public void setArchived(Boolean archived) {
        this.archived = archived;
    }

    public Boolean getRunning() {
        return running;
    }

    public void setRunning(Boolean running) {
        this.running = running;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public Long getCheckedAt() {
        return checkedAt;
    }

    public void setCheckedAt(Long checkedAt) {
        if (checkedAt != null && checkedAt < 0) {
            throw new IllegalArgumentException("checkedAt must not be negative");
        }
        this.checkedAt = checkedAt;
    }
}
