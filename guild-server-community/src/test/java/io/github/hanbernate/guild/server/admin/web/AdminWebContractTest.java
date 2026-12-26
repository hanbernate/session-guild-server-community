package io.github.hanbernate.guild.server.admin.web;

import io.github.hanbernate.guild.api.web.response.HttpResponse;
import io.github.hanbernate.guild.server.admin.application.NodeAdminOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.NodeView;
import io.github.hanbernate.guild.server.config.GuildProperties;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.jackson.Jackson3Deserializer;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.time.Duration;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Frozen contract of the admin web boundary: route table of
 * {@code AdminWebApi}, the browser cookie/CSRF constants, the disabled-by-
 * default console configuration and the JSR303 rules of every admin request
 * body. Session issuance, CSRF enforcement and status mapping are behaviour of
 * the not-yet-written admin controller and are asserted here only where the
 * contract itself fixes them (request validation).
 */
class AdminWebContractTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    private static final JsonMapper JSON = JsonMapper.builder()
            .addModule(new SimpleModule().addDeserializer(Bom.class, new Jackson3Deserializer()))
            .build();

    @BeforeAll
    static void openValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        if (factory != null) {
            factory.close();
        }
    }

    // ------------------------------------------------------------- routes

    @Test
    void adminApiLivesUnderTheWebPrefix() {
        RequestMapping mapping = AdminWebApi.class.getAnnotation(RequestMapping.class);
        assertNotNull(mapping);
        assertEquals("/api/web", mapping.value()[0]);
    }

    @Test
    void loginAndLogoutArePostsWithoutPathVariables() throws Exception {
        Method login = AdminWebApi.class.getMethod("login", WebLoginRequest.class);
        assertMapping(login, PostMapping.class, "/login");
        assertBodyParameter(login, 0, WebLoginRequest.class);
        assertEquals(Mono.class, login.getReturnType());
        assertTrue(login.getGenericReturnType().toString().contains("ResponseEntity"),
                login.getGenericReturnType().toString());

        Method logout = AdminWebApi.class.getMethod("logout");
        assertMapping(logout, PostMapping.class, "/logout");
        assertEquals(0, logout.getParameterCount());
    }

    @Test
    void nodeQueriesAndMutationsUseTheirFrozenVerbsAndPaths() throws Exception {
        Method query = AdminWebApi.class.getMethod("queryNodes", WebNodeQueryRequest.class);
        assertMapping(query, PostMapping.class, "/nodes/query");
        assertBodyParameter(query, 0, WebNodeQueryRequest.class);
        assertTrue(query.getGenericReturnType().toString()
                .contains(HttpResponse.class.getSimpleName()), query.getGenericReturnType().toString());
        assertTrue(query.getGenericReturnType().toString()
                .contains(AdminNodeList.class.getSimpleName()), query.getGenericReturnType().toString());

        Method register = AdminWebApi.class.getMethod("registerNode", WebRegisterNodeRequest.class);
        assertMapping(register, PostMapping.class, "/nodes");
        assertBodyParameter(register, 0, WebRegisterNodeRequest.class);

        Method rotate = AdminWebApi.class.getMethod(
                "rotatePublicKey", String.class, WebRotatePublicKeyRequest.class);
        assertMapping(rotate, PutMapping.class, "/nodes/{nodeId}/public-key");
        assertTrue(rotate.getParameters()[0].isAnnotationPresent(PathVariable.class));
        assertBodyParameter(rotate, 1, WebRotatePublicKeyRequest.class);

        Method update = AdminWebApi.class.getMethod(
                "updateNode", String.class, WebUpdateNodeRequest.class);
        assertMapping(update, PatchMapping.class, "/nodes/{nodeId}");
        assertTrue(update.getParameters()[0].isAnnotationPresent(PathVariable.class));
        assertBodyParameter(update, 1, WebUpdateNodeRequest.class);
    }

    // -------------------------------------------------- browser boundary

    @Test
    void browserBoundaryConstantsAreFixed() {
        assertEquals("X-Guild-Web-Request", WebAdminHeaders.CSRF_HEADER);
        assertEquals("1", WebAdminHeaders.CSRF_VALUE);
        assertEquals("guild_web_session", WebAdminHeaders.SESSION_COOKIE);
        assertEquals("/api/web", WebAdminHeaders.COOKIE_PATH);
    }

    @Test
    void theConsoleIsDisabledUntilAnAdminTokenIsConfigured() {
        GuildProperties properties = new GuildProperties();

        assertEquals("", properties.getWeb().getAdminToken(),
                "an empty token keeps the console disabled");
        assertEquals(Duration.ofHours(12), properties.getWeb().getSessionTtl());

        GuildProperties.Web defaults = new GuildProperties.Web();
        assertEquals("", defaults.getAdminToken());
        assertEquals(Duration.ofHours(12), defaults.getSessionTtl());
    }

    @Test
    void adminAndPluginShareTheSameNodeViewShape() throws Exception {
        // The admin list reuses the plugin-facing read model; only the BOM differs.
        assertTrue(NodeAdminOrchestrator.class
                .getMethod("queryNodes", Mono.class)
                .getGenericReturnType().toString()
                .contains(io.github.hanbernate.guild.server.application.orchestrator
                        .AvailableNodesResult.class.getSimpleName()),
                "admin queries return the shared node shape");
        assertTrue(NodeView.class.getDeclaredField("enabled")
                .isAnnotationPresent(io.github.hanbernate.jsonbom.api.BomMapping.class));
        assertTrue(NodeView.class.getDeclaredField("publicKeyFingerprint")
                .isAnnotationPresent(io.github.hanbernate.jsonbom.api.BomMapping.class));
    }

    // ------------------------------------------------------ request bodies

    @Test
    void loginNeedsAPassword() {
        assertEquals(Set.of("password"), fields(validator.validate(new WebLoginRequest(null))));
        assertEquals(Set.of("password"), fields(validator.validate(new WebLoginRequest("   "))));
        assertTrue(validator.validate(new WebLoginRequest("s3cret")).isEmpty());
    }

    @Test
    void nodeQueryRequiresANonEmptyBomWithANodesObject() {
        assertEquals(Set.of("bom"), fields(validator.validate(new WebNodeQueryRequest(null))));

        assertEquals(Set.of("bom"), fields(validator.validate(new WebNodeQueryRequest(new Bom()))));
        assertEquals(Set.of("bom"),
                fields(validator.validate(new WebNodeQueryRequest(bom("{\"nodes\":\"\"}")))));
        assertEquals(Set.of("bom"),
                fields(validator.validate(new WebNodeQueryRequest(bom("{\"groups\":\"\"}")))));

        assertTrue(validator.validate(new WebNodeQueryRequest(
                bom("{\"nodes\":{\"id\":\"\",\"enabled\":\"\"}}"))).isEmpty());
    }

    @Test
    void registrationNeedsAValidNodeIdAndAPublicKey() {
        assertTrue(validator.validate(new WebRegisterNodeRequest("winbox", "c3BraQ==")).isEmpty());

        assertEquals(Set.of("nodeId"),
                fields(validator.validate(new WebRegisterNodeRequest("bad node", "key"))));
        assertEquals(Set.of("nodeId"),
                fields(validator.validate(new WebRegisterNodeRequest(" ", "key"))));
        assertEquals(Set.of("publicKey"),
                fields(validator.validate(new WebRegisterNodeRequest("winbox", " "))));
        assertEquals(Set.of("nodeId", "publicKey"),
                fields(validator.validate(new WebRegisterNodeRequest(null, null))));
    }

    @Test
    void rotationNeedsAPublicKey() {
        assertTrue(validator.validate(new WebRotatePublicKeyRequest("c3BraQ==")).isEmpty());
        assertEquals(Set.of("publicKey"),
                fields(validator.validate(new WebRotatePublicKeyRequest(null))));
        assertEquals(Set.of("publicKey"),
                fields(validator.validate(new WebRotatePublicKeyRequest("  "))));
    }

    @Test
    void updateAcceptsAnyPartialFlagCombinationAtTheWireLevel() {
        // The DTO carries no constraints: an all-null body is well-formed and
        // is rejected later by UpdateNodeCommand with 400 request.
        assertTrue(validator.validate(new WebUpdateNodeRequest(null, null, null)).isEmpty());
        assertTrue(validator.validate(new WebUpdateNodeRequest(true, null, null)).isEmpty());
        assertTrue(validator.validate(new WebUpdateNodeRequest(null, false, true)).isEmpty());
    }

    // -------------------------------------------------------------- helpers

    private static void assertMapping(
            Method method,
            Class<? extends java.lang.annotation.Annotation> annotation,
            String path) throws Exception {
        java.lang.annotation.Annotation present = method.getAnnotation(annotation);
        assertNotNull(present, method.getName() + " needs @" + annotation.getSimpleName());
        String[] value = (String[]) annotation.getMethod("value").invoke(present);
        assertEquals(1, value.length, method.getName() + " maps exactly one path");
        assertEquals(path, value[0]);
    }

    private static void assertBodyParameter(Method method, int index, Class<?> type) {
        Parameter parameter = method.getParameters()[index];
        assertEquals(type, parameter.getType());
        assertTrue(parameter.isAnnotationPresent(RequestBody.class),
                method.getName() + " parameter " + index + " needs @RequestBody");
        assertTrue(parameter.isAnnotationPresent(Valid.class),
                method.getName() + " parameter " + index + " needs @Valid");
    }

    private static Bom bom(String json) {
        try {
            return JSON.readValue(json, Bom.class);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static Set<String> fields(Set<? extends ConstraintViolation<?>> violations) {
        return violations.stream()
                .map(violation -> {
                    var path = violation.getPropertyPath();
                    var nodes = path.iterator();
                    return nodes.hasNext() ? nodes.next().getName() : "";
                })
                .collect(Collectors.toSet());
    }
}
