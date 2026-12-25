package io.github.hanbernate.guild.api.web.response;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * Response of {@code POST /commissions}. Payload is {@code data.commissions}, a list of
 * {@link Commission} — the same object single reads return, never nested envelopes.
 */
@Schema(description = "Commissions matching the query")
@Getter
@Setter
public class CommissionsQueryResponse extends HttpResponse<CommissionsQueryResponse.Data> {

    public CommissionsQueryResponse() {
    }

    public CommissionsQueryResponse(Data data) {
        super(data);
    }

    @Schema(name = "CommissionsQueryData", description = "Commission query payload")
    @Getter
    @Setter
    public static class Data {

        @BomMapping("commissions")
        @Schema(description = "Commissions owned by the caller")
        private List<Commission> commissions = new ArrayList<>();

        public Data() {
        }

        public Data(List<Commission> commissions) {
            this.commissions = commissions == null ? new ArrayList<>() : new ArrayList<>(commissions);
        }
    }
}
