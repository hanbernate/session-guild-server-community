package io.github.hanbernate.guild.api.orchestrator;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.api.web.response.BlobUploadResponse;
import org.springframework.core.io.buffer.DataBuffer;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Upload side of the attachment relay.
 *
 * <p>There is intentionally no download counterpart: the hub stores no quest
 * artifacts and exposes no file retrieval. A publish or append names the
 * uploaded digest, and the hub pushes those bytes to the target node. Report
 * outputs travel as agreed locations in the report, not through the hub.</p>
 */
public interface GuildBlobOrchestrator {

    Mono<BlobUploadResponse.Data> upload(
            GuildPrincipal caller, String fileName, Flux<DataBuffer> body);
}
