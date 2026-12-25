package io.github.hanbernate.guild.server.domain.model;

import io.github.hanbernate.guild.api.ValidationUtils;

/**
 * Commission ACL value object used by orchestration commands and results.
 *
 * <p>The value is the plugin-compatible three-octal-digit mode: owner,
 * receiving group and other, in that order. The plugin never uses symbolic
 * {@code rwx} strings, so neither does the Guild Server.</p>
 */
public record CommissionAcl(String mode) {

    public CommissionAcl {
        mode = ValidationUtils.requireAccessMode(mode);
    }

    public static CommissionAcl default750() {
        return new CommissionAcl("750");
    }

    public static CommissionAcl fromMode(String mode) {
        return new CommissionAcl(mode);
    }
}
