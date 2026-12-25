package io.github.hanbernate.guild.server.admin.web;

import io.github.hanbernate.guild.api.validation.ValidAvailableNodesBom;
import io.github.hanbernate.jsonbom.api.Bom;
import jakarta.validation.constraints.NotNull;

/**
 * Admin node query. The browser composes one BOM from the field sets each
 * component needs; the server returns only those fields on the shared
 * {@code NodeView}/{@code WorkspaceView} shape. There is no server-side default
 * BOM. {@code enabled}, {@code origin}, {@code worker}, {@code available},
 * {@code reported}, {@code publicKeyFingerprint} and {@code profileUpdatedAt}
 * are admin-selectable fields on that shared shape.
 */
public record WebNodeQueryRequest(
        @NotNull
        @ValidAvailableNodesBom
        Bom bom
) {
}
