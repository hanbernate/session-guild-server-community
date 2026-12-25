package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.validation.UniqueWorkspaceIds;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * A node reports its complete profile and workspace snapshot.
 *
 * <p>The signed identity is authoritative. {@code nodeId} is repeated in the
 * body so the Guild Server can reject a client that is reporting under a
 * different identity.</p>
 */
@Getter
@Setter
@UniqueWorkspaceIds
@Schema(description = "A node reports its complete profile and workspace snapshot")
public class NodeReportRequest {

    public static final int MAX_WORKSPACES = 500;
    public static final int MAX_NAME_LENGTH = 200;
    public static final int MAX_DESCRIPTION_LENGTH = 2048;

    @NotBlank
    @Pattern(regexp = ValidationUtils.NODE_ID_PATTERN, message = "nodeId has invalid syntax")
    @Schema(description = "Node id; must equal the signed X-Guild-Node identity",
            requiredMode = Schema.RequiredMode.REQUIRED, example = "winbox")
    private String nodeId;

    @NotBlank
    @Size(max = MAX_NAME_LENGTH)
    @Schema(description = "Display name", requiredMode = Schema.RequiredMode.REQUIRED,
            maxLength = MAX_NAME_LENGTH, example = "渲染机")
    private String name;

    @Size(max = MAX_DESCRIPTION_LENGTH)
    @Schema(description = "Display description; absent or null means empty",
            maxLength = MAX_DESCRIPTION_LENGTH, example = "视频渲染专用节点")
    private String description;

    @NotNull
    @Size(max = MAX_WORKSPACES)
    @Schema(description = "Complete workspace snapshot; [] clears all workspaces",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private List<@NotNull @Valid WorkspaceDescriptor> workspaces;
}
