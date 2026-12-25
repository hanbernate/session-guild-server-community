package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.ValidationUtils;

import java.util.List;

/** One visible node row read for discovery; unselected fields may be null. */
public record NodeProjection(
        String id,
        String name,
        String description,
        List<String> groups
) {

    public NodeProjection {
        id = ValidationUtils.requireNodeId(id);
        groups = groups == null ? List.of() : List.copyOf(groups);
    }
}
