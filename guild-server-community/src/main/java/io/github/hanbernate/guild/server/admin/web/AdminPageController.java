package io.github.hanbernate.guild.server.admin.web;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Static console entry point, loaded lazily on first request.
 *
 * <p>Spring WebFlux serves {@code /admin/index.html} and its sibling assets from
 * {@code classpath:/static/admin/}; this handler makes both {@code /admin} and
 * {@code /admin/} render the same page without a redirect. Loading on demand
 * keeps a {@code -PskipWeb} jar (no bundled frontend) starting cleanly and
 * answering 404 for the console page.</p>
 */
@Controller
public class AdminPageController {

    private static final ClassPathResource PAGE =
            new ClassPathResource("static/admin/index.html");

    private final AtomicReference<Optional<String>> cached = new AtomicReference<>();

    @GetMapping({"/admin", "/admin/"})
    @ResponseBody
    public ResponseEntity<String> index() {
        Optional<String> page = cached.updateAndGet(previous ->
                previous != null ? previous : readPage());
        return page.map(html -> ResponseEntity.ok().contentType(MediaType.TEXT_HTML).body(html))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body("admin console is not bundled"));
    }

    private static Optional<String> readPage() {
        try {
            return Optional.of(PAGE.getContentAsString(StandardCharsets.UTF_8));
        } catch (FileNotFoundException missing) {
            return Optional.empty();
        } catch (IOException failure) {
            throw new GuildException(GuildErrorCode.SERVER,
                    "could not read admin console page", failure);
        }
    }
}
