package io.github.hanbernate.guild.server.adapter.in.security;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferFactory;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpRequestDecorator;
import reactor.core.publisher.Flux;

/**
 * Replays a body that the signature filter already consumed.
 *
 * <p>The signature covers the raw bytes, so the filter has to read them before
 * the controller. This decorator hands the same bytes to Spring's message
 * readers without serializing and re-parsing the JSON.</p>
 */
public class CachedBodyRequestDecorator extends ServerHttpRequestDecorator {

    private static final DataBufferFactory BUFFERS = new DefaultDataBufferFactory();

    private final byte[] body;

    public CachedBodyRequestDecorator(ServerHttpRequest request, byte[] body) {
        super(request);
        this.body = body == null ? new byte[0] : body;
    }

    @Override
    public Flux<DataBuffer> getBody() {
        return Flux.defer(() -> body.length == 0
                ? Flux.empty()
                : Flux.just(BUFFERS.wrap(body)));
    }
}
