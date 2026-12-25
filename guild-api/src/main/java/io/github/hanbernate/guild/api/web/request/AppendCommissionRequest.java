package io.github.hanbernate.guild.api.web.request;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.util.ArrayList;
import java.util.List;

/**
 * Request of {@code POST /commissions/{commissionId}/append}.
 *
 * <p>The request carries no session id: the receiver looks the agent
 * session up from {@code commissionId} in its own ledger. A caller that guessed a
 * session cannot steer someone else's commission.</p>
 */
@Schema(description = "Append a follow-up or open the next round")
@Getter
@Setter
public class AppendCommissionRequest {

    @Pattern(regexp = "^\\s*$|" + ValidationUtils.COMMISSION_ID_PATTERN,
            message = "commissionId has invalid syntax")
    @Schema(description = "Commission id; the path parameter is authoritative")
    private String commissionId;

    @NotBlank
    @Schema(description = "Follow-up message")
    private String message;

    @Min(1)
    @Schema(description = "Round being opened or steered", example = "2")
    private Integer round;

    @Valid
    @Schema(description = "Files already uploaded to the target")
    private List<FileDescriptorRequest> files = new ArrayList<>();

    public AppendCommissionRequest() {
    }
}
