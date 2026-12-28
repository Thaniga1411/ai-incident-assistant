package com.thaniga.incidents.suggestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sun.net.httpserver.HttpServer;
import com.thaniga.incidents.incident.Category;
import com.thaniga.incidents.incident.Incident;
import com.thaniga.incidents.incident.IncidentDtos.SimilarIncident;
import com.thaniga.incidents.incident.Priority;
import com.thaniga.incidents.incident.SimilarIncidents;
import com.thaniga.incidents.user.Role;
import com.thaniga.incidents.user.User;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Runs the real Anthropic SDK against a small local server, so no key or money is needed. */
class SuggestionServiceTest {

    private static final String GOOD = "{\\\"category\\\":\\\"INTEGRATION\\\",\\\"priority\\\":\\\"P1\\\","
            + "\\\"reason\\\":\\\"Contacts are lost.\\\",\\\"steps\\\":[\\\"Check the logs\\\"]}";

    private final List<String> requests = new CopyOnWriteArrayList<>();
    private HttpServer server;
    private volatile int status = 200;
    private volatile String stopReason = "end_turn";

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/messages", exchange -> {
            requests.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = (status != 200 ? "{\"type\":\"error\",\"error\":{\"type\":\"api_error\",\"message\":\"down\"}}" : """
                    {"id":"msg_1","type":"message","role":"assistant","model":"claude-opus-5-6","stop_reason":"%s",
                     "stop_sequence":null,"content":[{"type":"text","text":"%s"}],
                     "usage":{"input_tokens":1,"output_tokens":1}}""".formatted(stopReason, GOOD))
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private SuggestionService service(String key, int dailyLimit) {
        var similar = mock(SimilarIncidents.class);
        when(similar.to(any())).thenReturn(List.of(new SimilarIncident(1L, "Old sync error", "Renewed the token", 60)));
        var claude = new ClaudeSuggester(key, "http://127.0.0.1:" + server.getAddress().getPort(), "claude-opus-5-6");
        return new SuggestionService(null, similar, claude, new RuleSuggester(), dailyLimit);
    }

    private static Incident incident() {
        return new Incident("CRM contacts not syncing", "Call me on +91 98765 43210 or mail asha@example.com",
                new User("Asha", "a@example.com", "x", Role.REPORTER), Instant.now());
    }

    @Test
    void usesClaudeAndHidesPersonalData() {
        var suggestion = service("test-key", 5).suggest(incident());
        assertThat(suggestion).isEqualTo(new Suggestion(Category.INTEGRATION, Priority.P1, "Contacts are lost.",
                List.of("Check the logs"), Suggestion.Source.AI));
        assertThat(requests).singleElement().asString()
                .contains("Renewed the token", "AUDIO_QUALITY", "[number]", "[email]")
                .doesNotContain("98765", "asha@example.com");
    }

    @Test
    void fallsBackToRulesWhenClaudeFailsOrDeclines() {
        status = 500;
        assertThat(service("test-key", 5).suggest(incident()).source()).isEqualTo(Suggestion.Source.RULES);
        status = 200;
        stopReason = "refusal";
        assertThat(service("test-key", 5).suggest(incident()).source()).isEqualTo(Suggestion.Source.RULES);
    }

    @Test
    void stopsCallingClaudeAtTheDailyLimit() {
        var service = service("test-key", 1);
        assertThat(service.suggest(incident()).source()).isEqualTo(Suggestion.Source.AI);
        assertThat(service.suggest(incident()).source()).isEqualTo(Suggestion.Source.RULES);
        assertThat(requests).hasSize(1);
    }

    @Test
    void makesNoCallWithoutAKey() {
        assertThat(service("", 5).suggest(incident()).source()).isEqualTo(Suggestion.Source.RULES);
        assertThat(requests).isEmpty();
    }
}
