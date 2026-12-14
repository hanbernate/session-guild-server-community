package io.github.hanbernate.guild.server.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

/**
 * Web/daemon JSON wiring.
 *
 * <p>{@code Bom} is jsonbom's field-selection tree; Jackson 3 needs an explicit
 * deserializer for it or every query request with a {@code bom} fails before
 * the controller runs.</p>
 */
@Configuration
public class JacksonConfig {

    @Bean
    public JsonMapperBuilderCustomizer jsonBomCustomizer() {
        return builder -> builder.addModule(new SimpleModule()
                .addDeserializer(io.github.hanbernate.jsonbom.api.Bom.class,
                        new io.github.hanbernate.jsonbom.jackson.Jackson3Deserializer()));
    }

    @Bean
    public io.github.hanbernate.jsonbom.spring.ReactorJsonBomMapper reactorJsonBomMapper() {
        return new io.github.hanbernate.jsonbom.spring.ReactorJsonBomMapper();
    }
}
