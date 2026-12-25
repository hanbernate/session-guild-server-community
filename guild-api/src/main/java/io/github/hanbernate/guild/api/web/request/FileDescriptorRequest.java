package io.github.hanbernate.guild.api.web.request;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** File metadata supplied on publish, append or report requests. */
@Schema(description = "Content-addressed file descriptor")
@Getter
@Setter
public class FileDescriptorRequest {

    @NotBlank
    @Pattern(regexp = ValidationUtils.DIGEST_PATTERN, message = "digest must be sha256:<64 lowercase hex>")
    @Schema(description = "sha256:<64 lowercase hex>",
            example = "sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef")
    private String digest;

    @NotBlank
    @Size(max = 255)
    @Schema(description = "Original file name", example = "frame.exr")
    private String name;

    @PositiveOrZero
    @Schema(description = "Exact byte length", example = "1048576")
    private long bytes;

    public FileDescriptorRequest() {
    }
}
