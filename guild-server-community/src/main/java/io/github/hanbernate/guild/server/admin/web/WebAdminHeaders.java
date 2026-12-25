package io.github.hanbernate.guild.server.admin.web;

/** Fixed browser boundary values for the admin-only web API. */
public final class WebAdminHeaders {

    public static final String CSRF_HEADER = "X-Guild-Web-Request";
    public static final String CSRF_VALUE = "1";
    public static final String SESSION_COOKIE = "guild_web_session";
    public static final String COOKIE_PATH = "/api/web";

    private WebAdminHeaders() {
    }
}
