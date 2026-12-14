package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.server.domain.model.BlobDownload;
import io.github.hanbernate.guild.server.domain.model.BlobRef;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import org.springframework.core.io.buffer.DataBuffer;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Attachment relay: upload by the sender, pull by the reader.
 *
 * <p>The upload body stays a stream and is not wrapped in a DTO. The result is
 * a {@link BlobRef}; the download result carries the stream plus metadata.</p>
 */
public interface GuildBlobOrchestrator {

    Mono<BlobRef> upload(
            Mono<BlobUploadCommand> command,
            Flux<DataBuffer> body,
            Mono<GuildPrincipal> caller
    );

    Mono<BlobDownload> download(
            Mono<BlobDownloadQuery> query,
            Mono<GuildPrincipal> caller
    );
}
