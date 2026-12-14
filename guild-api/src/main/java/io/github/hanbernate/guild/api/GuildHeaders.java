package io.github.hanbernate.guild.api;

/**
 * HTTP header names used by the signed control protocol.
 */
public final class GuildHeaders {

    public static final String NODE = "X-Guild-Node";
    public static final String AUTH = "X-Guild-Auth";
    public static final String FILE_NAME = "X-Guild-File-Name";
    public static final String DIGEST = "X-Guild-Digest";
    public static final String LAST_EVENT_ID = "Last-Event-ID";
    public static final String CONTENT_TYPE = "Content-Type";
    public static final String ACCEPT = "Accept";
    public static final String CACHE_CONTROL = "Cache-Control";
    public static final String ACCEL_BUFFERING = "X-Accel-Buffering";

    private GuildHeaders() {
    }
}
