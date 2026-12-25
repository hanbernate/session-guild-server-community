package io.github.hanbernate.guild.server.admin.web;

import io.github.hanbernate.guild.api.web.response.HttpResponse;
import io.github.hanbernate.guild.server.application.orchestrator.NodeView;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import reactor.core.publisher.Mono;

/**
 * Community-only admin web boundary. The implementation lives in this module
 * and is not part of the plugin-facing {@code guild-api} contract.
 */
@Tag(name = "Guild Web Admin")
@RequestMapping("/api/web")
public interface AdminWebApi {

    @PostMapping("/login")
    Mono<ResponseEntity<Void>> login(@Valid @RequestBody WebLoginRequest request);

    @PostMapping("/logout")
    Mono<ResponseEntity<Void>> logout();

    @PostMapping("/nodes/query")
    Mono<HttpResponse<AdminNodeList>> queryNodes(
            @Valid @RequestBody WebNodeQueryRequest request
    );

    @PostMapping("/nodes")
    Mono<ResponseEntity<HttpResponse<NodeView>>> registerNode(
            @Valid @RequestBody WebRegisterNodeRequest request
    );

    @PutMapping("/nodes/{nodeId}/public-key")
    Mono<HttpResponse<NodeView>> rotatePublicKey(
            @PathVariable String nodeId,
            @Valid @RequestBody WebRotatePublicKeyRequest request
    );

    @PatchMapping("/nodes/{nodeId}")
    Mono<HttpResponse<NodeView>> updateNode(
            @PathVariable String nodeId,
            @Valid @RequestBody WebUpdateNodeRequest request
    );
}
