/**
 * SSE payloads delivered over {@code GET /events}.
 *
 * <p>Uplink is HTTP, downlink is SSE, for both sides of a quest. The receiving
 * node gets quest and blob events here and reports back over HTTP
 * ({@code POST /quests/{questId}/report}); the initiating node gets the report
 * event here after publishing, appending and resuming over HTTP.</p>
 */
package io.github.hanbernate.guild.api.web.response.event;
