package io.github.hanbernate.guild.api.web.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response of {@code GET /commissions/{commissionId}}. Payload is the shared
 * {@link Commission} shape, the same object the batch query returns per row.
 */
@Schema(description = "One commission, wrapped in the shared envelope")
public class CommissionResponse extends HttpResponse<Commission> {

    public CommissionResponse() {
    }

    public CommissionResponse(Commission data) {
        super(data);
    }
}
