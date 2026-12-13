package io.github.hanbernate.guild.api.orchestrator;

import io.github.hanbernate.guild.api.web.response.BlobUploadResponse;
import io.github.hanbernate.guild.api.model.BlobContent;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import org.springframework.core.io.buffer.DataBuffer;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Content-addressed file upload/download.
 */
public interface GuildBlobOrchestrator {

    Mono<BlobUploadResponse> upload(GuildPrincipal caller, String fileName, Flux<DataBuffer> body);

    Mono<BlobContent> download(GuildPrincipal caller, String digest);
}
