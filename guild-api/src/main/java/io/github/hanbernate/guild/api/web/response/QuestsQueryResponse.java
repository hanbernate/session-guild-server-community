package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.jsonbom.api.BomMapping;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

/**
 * Response of {@code POST /quests}. Payload is {@code data.quests}, a list of
 * {@link Quest} — the same object single reads return, never nested envelopes.
 */
@Schema(description = "Quests matching the query")
public class QuestsQueryResponse extends HttpResponse<QuestsQueryResponse.Data> {

    public QuestsQueryResponse() {
    }

    public QuestsQueryResponse(Data data) {
        super(data);
    }

    @Schema(description = "Quest query payload")
    public static class Data {

        @BomMapping("quests")
        @Schema(description = "Quests owned by the caller")
        private List<Quest> quests = new ArrayList<>();

        public Data() {
        }

        public Data(List<Quest> quests) {
            this.quests = quests == null ? new ArrayList<>() : new ArrayList<>(quests);
        }

        public List<Quest> getQuests() {
            return quests;
        }

        public void setQuests(List<Quest> quests) {
            this.quests = quests == null ? new ArrayList<>() : new ArrayList<>(quests);
        }
    }
}
