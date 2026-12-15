/**
 * SSE payloads delivered over {@code GET /events}.
 *
 * <p>Uplink is HTTP, downlink is SSE, for both sides of a commission. The receiving
 * node gets commission and blob events here and reports back over HTTP
 * ({@code POST /commissions/{commissionId}/report}); the initiating node gets the report
 * event here after publishing, appending and resuming over HTTP.</p>
 */
package io.github.hanbernate.guild.api.web.response.event;
