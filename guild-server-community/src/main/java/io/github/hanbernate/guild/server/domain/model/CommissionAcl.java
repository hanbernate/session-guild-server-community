package io.github.hanbernate.guild.server.domain.model;

import java.util.regex.Pattern;

/**
 * Commission ACL value object used by orchestration commands and results.
 *
 * <p>Transport DTOs ({@code web.CommissionAccess}) map to and from this type; the
 * orchestrator never sees a web request/response object.</p>
 */
public record CommissionAcl(String owner, String group, String other) {

    private static final Pattern BITS = Pattern.compile("^[r-][w-][x-]$");

    public CommissionAcl {
        owner = bits(owner, "owner");
        group = bits(group, "group");
        other = bits(other, "other");
    }

    public static CommissionAcl default750() {
        return new CommissionAcl("rwx", "r-x", "---");
    }

    /** Parse the nine-character form, for example {@code rwxr-x---}. */
    public static CommissionAcl fromSymbolic(String value) {
        if (value == null || value.length() != 9 || !BITS.matcher(value.substring(0, 3)).matches()
                || !BITS.matcher(value.substring(3, 6)).matches()
                || !BITS.matcher(value.substring(6)).matches()) {
            throw new IllegalArgumentException("access mode must be rwxrwxrwx form: " + value);
        }
        return new CommissionAcl(value.substring(0, 3), value.substring(3, 6), value.substring(6));
    }

    public String symbolic() {
        return owner + group + other;
    }

    private static String bits(String value, String subject) {
        if (value == null || !BITS.matcher(value).matches()) {
            throw new IllegalArgumentException(subject + " bits must match [r-][w-][x-]: " + value);
        }
        return value;
    }
}
