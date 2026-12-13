/**
 * Dependency-free wire contract for the Session Guild control protocol.
 *
 * <p>Record component names are the JSON names. Enum-valued wire fields are
 * stored as their exact lowercase wire strings and exposed through typed
 * {@code *Value()} helpers; this keeps the artifact free of Jackson or Spring
 * annotations while still letting an adapter serialize a record directly.</p>
 */
package io.github.hanbernate.guild.api;
