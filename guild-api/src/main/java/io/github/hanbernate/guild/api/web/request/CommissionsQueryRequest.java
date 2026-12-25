package io.github.hanbernate.guild.api.web.request;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.jsonbom.api.Bom;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.ArrayList;
import java.util.List;

/**
 * Query for {@code POST /commissions}.
 *
 * <p>Commissions are addressed by id only: the request is the id list plus the
 * jsonbom tree that selects which response fields are populated. An empty list
 * matches nothing.</p>
 */
@Schema(description = "On-demand commission query")
@Getter
@Setter
public class CommissionsQueryRequest {

    @Size(max = GuildProtocol.MAX_BATCH_STATUS)
    @Schema(description = "Commission ids to read; at most 200 entries, an empty list matches nothing")
    private List<@Pattern(regexp = ValidationUtils.COMMISSION_ID_PATTERN,
            message = "commission id has invalid syntax") String> commissionIds = new ArrayList<>();

    @Schema(description = "jsonbom field selection tree; keys are response field names",
            example = """
                    {
                      "commissions": {
                        "commissionId": "",
                        "status": "",
                        "outcome": "",
                        "summary": "",
                        "round": "",
                        "title": "",
                        "group": "",
                        "access": "",
                        "artifacts": {
                          "file": "",
                          "description": ""
                        },
                        "checkedAt": "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                        "code": "",
                        "error": ""
                      }
                    }
                    """)
    private Bom bom;

    public CommissionsQueryRequest() {
    }
}
