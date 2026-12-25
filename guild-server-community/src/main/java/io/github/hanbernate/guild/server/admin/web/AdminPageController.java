package io.github.hanbernate.guild.server.admin.web;

import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Static console entry point.
 *
 * <p>Spring WebFlux serves {@code /admin/index.html} and its sibling assets
 * from {@code classpath:/static/admin/}; this handler makes both {@code /admin}
 * and {@code /admin/} render the same page without a redirect, so relative
 * asset URLs keep resolving under {@code /admin/}.</p>
 */
@Controller
public class AdminPageController {

    private final String page;

    public AdminPageController() throws IOException {
        this.page = new ClassPathResource("static/admin/index.html")
                .getContentAsString(StandardCharsets.UTF_8);
    }

    @GetMapping({"/admin", "/admin/"})
    @ResponseBody
    public ResponseEntity<String> index() {
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).body(page);
    }
}
