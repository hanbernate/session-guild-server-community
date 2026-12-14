package io.github.hanbernate.guild.api.web;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.api.orchestrator.GuildOrchestrator;
import io.github.hanbernate.guild.api.web.request.AppendQuestRequest;
import io.github.hanbernate.guild.api.web.request.AvailableNodesRequest;
import io.github.hanbernate.guild.api.web.request.PublishQuestRequest;
import io.github.hanbernate.guild.api.web.request.QuestsQueryRequest;
import io.github.hanbernate.guild.api.web.request.ReportQuestRequest;
import io.github.hanbernate.guild.api.web.request.ResumeQuestRequest;
import io.github.hanbernate.guild.api.web.response.AvailableNodesResponse;
import io.github.hanbernate.guild.api.web.response.BlobUploadResponse;
import io.github.hanbernate.guild.api.web.response.ErrorResponse;
import io.github.hanbernate.guild.api.web.response.HttpResponse;
import io.github.hanbernate.guild.api.web.response.PublishQuestResponse;
import io.github.hanbernate.guild.api.web.response.QuestsQueryResponse;
import io.github.hanbernate.guild.api.web.response.ResumeQuestResponse;
import io.github.hanbernate.guild.api.web.response.event.GuildEvent;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * The one HTTP adapter shared by both editions.
 *
 * <p>Mappings, parameter binding, {@code @RequestAttribute} and Swagger
 * metadata come from {@link GuildControlApi}; this class owns the parts an
 * interface cannot express:</p>
 *
 * <ul>
 *   <li>wrapping the orchestrator payload in {@link HttpResponse};</li>
 *   <li>choosing {@code 201} versus {@code 200} for an idempotent replay;</li>
 *   <li>framing {@link GuildEvent}s into {@link ServerSentEvent};</li>
 *   <li>mapping {@link GuildException} to a wire code and HTTP status.</li>
 * </ul>
 *
 * <p>An edition supplies one {@link GuildOrchestrator} bean and registers this
 * controller, for example with {@code @Import(GuildControlController.class)}.
 * Because the adapter lives here, neither edition can drift on the envelope or
 * on error mapping.</p>
 */
@RestController
public class GuildControlController implements GuildControlApi {

    private final GuildOrchestrator orchestrator;

    public GuildControlController(GuildOrchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    @Override
    public Mono<AvailableNodesResponse> availableNodes(
            AvailableNodesRequest request, GuildPrincipal caller) {
        return orchestrator.availableNodes(caller, request)
                .map(AvailableNodesResponse::new);
    }

    @Override
    public Mono<ResponseEntity<PublishQuestResponse>> publishQuest(
            PublishQuestRequest request, GuildPrincipal caller) {
        return orchestrator.publish(caller, request).map(data -> {
            boolean replay = Boolean.TRUE.equals(data.getDuplicate());
            return ResponseEntity.status(replay ? HttpStatus.OK : HttpStatus.CREATED)
                    .body(new PublishQuestResponse(data));
        });
    }

    @Override
    public Mono<QuestsQueryResponse> queryQuests(
            QuestsQueryRequest request, GuildPrincipal caller) {
        return orchestrator.query(caller, request)
                .map(QuestsQueryResponse::new);
    }

    @Override
    public Mono<HttpResponse<Map<String, Object>>> appendQuest(
            String questId, AppendQuestRequest request, GuildPrincipal caller) {
        return orchestrator.append(caller, questId, request)
                .thenReturn(HttpResponse.of(Map.of()));
    }

    @Override
    public Mono<ResumeQuestResponse> resumeQuest(
            String questId, ResumeQuestRequest request, GuildPrincipal caller) {
        return orchestrator.resume(caller, questId, request)
                .map(ResumeQuestResponse::new);
    }

    @Override
    public Mono<HttpResponse<Map<String, Object>>> reportQuest(
            String questId, ReportQuestRequest request, GuildPrincipal caller) {
        return orchestrator.report(caller, questId, request)
                .thenReturn(HttpResponse.of(Map.of()));
    }

    @Override
    public Flux<ServerSentEvent<GuildEvent>> subscribeEvents(
            GuildPrincipal caller, String lastEventId) {
        return orchestrator.events(caller, lastEventId).map(event -> {
            ServerSentEvent.Builder<GuildEvent> frame =
                    ServerSentEvent.builder(event).event(event.eventName());
            if (event.id() != null) {
                frame.id(event.id());
            }
            return frame.build();
        });
    }

    @Override
    public Mono<ResponseEntity<BlobUploadResponse>> uploadBlob(
            GuildPrincipal caller, String fileName, Flux<DataBuffer> body) {
        return orchestrator.upload(caller, fileName, body)
                .map(data -> ResponseEntity.status(HttpStatus.CREATED)
                        .body(new BlobUploadResponse(data)));
    }

    /**
     * One failure shape for every route: the wire code and status come from
     * {@link GuildErrorCode}, so no edition invents its own mapping.
     */
    @ExceptionHandler(GuildException.class)
    public ResponseEntity<ErrorResponse> handleGuildException(GuildException failure) {
        GuildErrorCode code = failure.code();
        return ResponseEntity.status(code.httpStatus())
                .body(ErrorResponse.of(code, failure.getMessage(), null));
    }
}
