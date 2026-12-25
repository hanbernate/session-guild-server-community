package io.github.hanbernate.guild.api.web.request;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.ArrayList;
import java.util.List;

/**
 * Request of {@code POST /commissions}.
 */
@Schema(description = "Publish one commission to a workspace on a worker node")
@Getter
@Setter
public class PublishCommissionRequest {

    @NotBlank
    @Pattern(regexp = ValidationUtils.NODE_ID_PATTERN, message = "nodeId has invalid syntax")
    @Schema(description = "Target worker node id",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "winbox")
    private String nodeId;

    @NotBlank
    @Pattern(regexp = ValidationUtils.WORKSPACE_ID_PATTERN, message = "workspaceId has invalid syntax")
    @Schema(description = "Workspace id inside the target node",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "6b0e6f0e-3a62-4a54-b8aa-1c0d4c0f0a11")
    private String workspaceId;

    @Schema(description = "Display title", example = "Re-render the third shot")
    private String title;

    @NotBlank
    @Size(max = 1048576)
    @Schema(description = "Requirement text", maxLength = 1048576,
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String commission;

    @PositiveOrZero
    @Schema(description = "Delegation value (委托价值); optional non-negative integer, defaults to 0",
            defaultValue = "0", minimum = "0", example = "1000")
    private Long commissionValue = 0L;

    @Pattern(regexp = "^\\s*$|" + ValidationUtils.GROUP_ID_PATTERN, message = "group has invalid syntax")
    @Schema(description = "Receiving group id; omit to use the owner's primary group")
    private String group;

    @Pattern(regexp = ValidationUtils.ACCESS_MODE_PATTERN,
            message = "access must be three octal digits")
    @Schema(description = "Commission ACL as three octal digits (owner, receiving group, other; "
            + "4=read, 2=append/steer/cancel, 1=claim/complete); default 750",
            defaultValue = "750", example = "750")
    private String access = "750";

    @Schema(description = "Sandbox preset hint; the target node decides the execution grant")
    private String sandboxPermission;

    @Valid
    @Schema(description = "Original delegator information")
    private ClientRequest client;

    @Valid
    @NotNull
    @Schema(description = "Why and how the target was selected; required for remote publish",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private RoutingInfoRequest routing;

    @Valid
    @Schema(description = "Files already uploaded to the target peer")
    private List<FileDescriptorRequest> files = new ArrayList<>();

    public PublishCommissionRequest() {
    }
}
