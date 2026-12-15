package io.github.hanbernate.guild.api.web;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Commission-level access control, modelled after Unix rwx bits.
 *
 * <p>Three subjects (owner, receiving group, other authenticated nodes) and
 * three actions (read, write, complete). The nine-character form is
 * {@code rwxr-x---}; {@link #mode()} returns {@code 750}. This is independent
 * of the sandbox preset ({@code sandboxPermission}) that constrains what the
 * agent may execute.</p>
 */
@Schema(description = "Commission ACL: owner/group/other x read/write/complete")
public class CommissionAccess {

    private static final Pattern BITS = Pattern.compile("^[r-][w-][x-]$");

    @Schema(description = "Owner bits: rwx", example = "rwx")
    private String owner = "rwx";

    @Schema(description = "Receiving group bits: r-x", example = "r-x")
    private String group = "r-x";

    @Schema(description = "Other authenticated nodes bits: ---", example = "---")
    private String other = "---";

    public CommissionAccess() {
    }

    public String getOwner() {
        return owner;
    }

    public void setOwner(String owner) {
        this.owner = requireBits(owner, "owner");
    }

    public String getGroup() {
        return group;
    }

    public void setGroup(String group) {
        this.group = requireBits(group, "group");
    }

    public String getOther() {
        return other;
    }

    public void setOther(String other) {
        this.other = requireBits(other, "other");
    }

    /** Nine-character form, for example {@code rwxr-x---}. */
    public String symbolic() {
        return owner + group + other;
    }

    /** Three-digit octal form, for example {@code 750}. */
    public String mode() {
        return "" + octal(owner) + octal(group) + octal(other);
    }

    /** Parse {@code 750}, {@code "0750"} or {@code "rwxr-x---"}. */
    public static CommissionAccess fromMode(String mode) {
        String value = GuildIds.requireNonBlank(mode, "access mode").toLowerCase(Locale.ROOT);
        if (value.startsWith("0")) {
            value = value.substring(1);
        }
        if (value.length() == 9) {
            return fromSymbolic(value);
        }
        if (value.length() != 3 || !value.chars().allMatch(c -> c >= '0' && c <= '7')) {
            throw new IllegalArgumentException("access mode must be 3 octal digits or rwxrwxrwx");
        }
        CommissionAccess access = new CommissionAccess();
        access.setOwner(bitsFor(value.charAt(0)));
        access.setGroup(bitsFor(value.charAt(1)));
        access.setOther(bitsFor(value.charAt(2)));
        return access;
    }

    public static CommissionAccess fromSymbolic(String symbolic) {
        String value = GuildIds.requireNonBlank(symbolic, "access symbolic");
        if (value.length() != 9) {
            throw new IllegalArgumentException("access symbolic must be 9 characters");
        }
        CommissionAccess access = new CommissionAccess();
        access.setOwner(value.substring(0, 3));
        access.setGroup(value.substring(3, 6));
        access.setOther(value.substring(6, 9));
        return access;
    }

    public static CommissionAccess ownerOnly() {
        CommissionAccess access = new CommissionAccess();
        access.setGroup("---");
        access.setOther("---");
        return access;
    }

    /** Default 750: owner rwx, receiving group r-x, others nothing. */
    public static CommissionAccess default750() {
        return new CommissionAccess();
    }

    /** Check one subject/action; subject is owner, group or other. */
    public boolean allows(String subject, char action) {
        String bits = switch (subject) {
            case "owner" -> owner;
            case "group" -> group;
            case "other" -> other;
            default -> throw new IllegalArgumentException("unknown access subject: " + subject);
        };
        int index = switch (action) {
            case 'r', 'R' -> 0;
            case 'w', 'W' -> 1;
            case 'x', 'X' -> 2;
            default -> throw new IllegalArgumentException("unknown access action: " + action);
        };
        return bits.charAt(index) != '-';
    }

    private static String requireBits(String bits, String subject) {
        if (bits == null || !BITS.matcher(bits).matches()) {
            throw new IllegalArgumentException(
                    subject + " access bits must be three characters from r/w/x/-");
        }
        return bits;
    }

    private static int octal(String bits) {
        int value = 0;
        if (bits.charAt(0) != '-') {
            value += 4;
        }
        if (bits.charAt(1) != '-') {
            value += 2;
        }
        if (bits.charAt(2) != '-') {
            value += 1;
        }
        return value;
    }

    private static String bitsFor(char digit) {
        int value = digit - '0';
        return new String(new char[]{
                (value & 4) != 0 ? 'r' : '-',
                (value & 2) != 0 ? 'w' : '-',
                (value & 1) != 0 ? 'x' : '-'
        });
    }
}
