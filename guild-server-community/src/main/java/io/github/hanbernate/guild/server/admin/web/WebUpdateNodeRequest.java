package io.github.hanbernate.guild.server.admin.web;

/** Partial update; null fields keep their current value. */
public record WebUpdateNodeRequest(Boolean enabled, Boolean origin, Boolean worker) {
}
