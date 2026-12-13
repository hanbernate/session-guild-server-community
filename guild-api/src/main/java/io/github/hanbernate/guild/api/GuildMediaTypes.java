package io.github.hanbernate.guild.api;

/**
 * Media types of the three transports the protocol uses.
 */
public final class GuildMediaTypes {

    public static final String JSON = "application/json";
    public static final String JSON_UTF8 = "application/json; charset=utf-8";
    public static final String EVENT_STREAM = "text/event-stream";
    public static final String EVENT_STREAM_UTF8 = "text/event-stream; charset=utf-8";
    public static final String OCTET_STREAM = "application/octet-stream";

    private GuildMediaTypes() {
    }
}
