package io.github.hanbernate.guild.server.admin.web;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.api.web.response.HttpResponse;
import io.github.hanbernate.guild.server.adapter.in.web.BaseGuildController;
import io.github.hanbernate.guild.server.admin.application.NodeAdminOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesResult;
import io.github.hanbernate.guild.server.application.orchestrator.NodeView;
import io.github.hanbernate.guild.server.application.orchestrator.RegisterNodeCommand;
import io.github.hanbernate.guild.server.application.orchestrator.RotateNodePublicKeyCommand;
import io.github.hanbernate.guild.server.application.orchestrator.UpdateNodeCommand;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.JsonBomMapper;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.Map;
import java.util.Optional;

/**
 * Community admin web adapter.
 *
 * <p>Session handling is owned by {@link WebAdminSession} and the cookie/CSRF
 * boundary by {@link WebAdminFilter}. Controller methods map admin DTOs to
 * commands/queries, apply the caller's BOM with jsonbom and wrap results in the
 * shared response envelope.</p>
 */
@RestController
public class AdminWebController extends BaseGuildController implements AdminWebApi {

    private final WebAdminSession sessions;
    private final NodeAdminOrchestrator orchestrator;
    private final JsonBomMapper jsonBomMapper;

    public AdminWebController(
            WebAdminSession sessions,
            NodeAdminOrchestrator orchestrator,
            JsonBomMapper jsonBomMapper
    ) {
        this.sessions = sessions;
        this.orchestrator = orchestrator;
        this.jsonBomMapper = jsonBomMapper;
    }

    @Override
    public Mono<ResponseEntity<Void>> login(@Valid WebLoginRequest request) {
        Optional<String> session = sessions.login(request == null ? null : request.password());
        if (session.isEmpty()) {
            return Mono.just(ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
        }
        return Mono.just(ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, sessions.sessionCookie(session.get()).toString())
                .build());
    }

    @Override
    public Mono<ResponseEntity<Void>> logout() {
        return Mono.just(ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, sessions.clearedCookie().toString())
                .build());
    }

    @Override
    public Mono<HttpResponse<AdminNodeList>> queryNodes(@Valid WebNodeQueryRequest request) {
        if (request == null || request.bom() == null) {
            throw new GuildException(GuildErrorCode.REQUEST, "bom is required");
        }
        return orchestrator.queryNodes(Mono.just(request.bom()))
                .flatMap(result -> mapNodes(request.bom(), result))
                .map(data -> HttpResponse.of(new AdminNodeList(data.getNodes())))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<ResponseEntity<HttpResponse<NodeView>>> registerNode(
            @Valid WebRegisterNodeRequest request) {
        RegisterNodeCommand command = request == null
                ? null : new RegisterNodeCommand(request.nodeId(), request.publicKey());
        return orchestrator.registerNode(Mono.justOrEmpty(command))
                .map(view -> ResponseEntity.ok(HttpResponse.of(view)));
    }

    @Override
    public Mono<HttpResponse<NodeView>> rotatePublicKey(
            String nodeId, @Valid WebRotatePublicKeyRequest request) {
        RotateNodePublicKeyCommand command = request == null
                ? null : new RotateNodePublicKeyCommand(nodeId, request.publicKey());
        return orchestrator.rotatePublicKey(Mono.justOrEmpty(command))
                .map(HttpResponse::of);
    }

    @Override
    public Mono<HttpResponse<NodeView>> updateNode(
            String nodeId, @Valid WebUpdateNodeRequest request) {
        UpdateNodeCommand command = request == null
                ? null : new UpdateNodeCommand(nodeId, request.enabled(), request.origin(),
                        request.worker());
        return orchestrator.updateNode(Mono.justOrEmpty(command))
                .map(HttpResponse::of);
    }

    private Mono<AvailableNodesResult> mapNodes(Bom selection, AvailableNodesResult result) {
        return Mono.from(jsonBomMapper.map(
                Mono.just(selection),
                AvailableNodesResult.class,
                Map.of("nodes", Flux.fromIterable(result.getNodes()))));
    }

}
