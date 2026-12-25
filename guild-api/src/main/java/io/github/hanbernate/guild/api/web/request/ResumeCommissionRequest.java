package io.github.hanbernate.guild.api.web.request;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;

/**
 * Request of {@code POST /commissions/{commissionId}/resume}.
 *
 * <p>Carries no session id: the receiver resolves the agent session from
 * {@code commissionId} in its own ledger, so a caller cannot wake someone else's
 * session.</p>
 */
@Schema(description = "Wake or restore a agent session")
@Getter
@Setter
public class ResumeCommissionRequest {

    @Pattern(regexp = "^\\s*$|" + ValidationUtils.COMMISSION_ID_PATTERN,
            message = "commissionId has invalid syntax")
    @Schema(description = "Commission id; the path parameter is authoritative")
    private String commissionId;

    public ResumeCommissionRequest() {
    }
}
