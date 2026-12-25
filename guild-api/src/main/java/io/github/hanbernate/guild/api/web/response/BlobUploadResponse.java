package io.github.hanbernate.guild.api.web.response;

import lombok.Getter;
import lombok.Setter;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response of {@code POST /blobs}. Payload is {@link Data}.
 *
 * <p>The Guild Server stages uploaded bytes until the commission reader pulls them through
 * {@code GET /commissions/{commissionId}/blobs/{digest}} or the retention expires.</p>
 */
@Schema(description = "Uploaded file accepted for relay")
@Getter
@Setter
public class BlobUploadResponse extends HttpResponse<BlobUploadResponse.Data> {

    public BlobUploadResponse() {
    }

    public BlobUploadResponse(Data data) {
        super(data);
    }

    @Schema(name = "BlobUploadData", description = "Blob upload payload")
    @Getter
    @Setter
    public static class Data {

        @Schema(description = "Computed digest",
                example = "sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef")
        private String digest;

        @Schema(description = "Stored byte length")
        private long bytes;

        public Data() {
        }
    }
}
