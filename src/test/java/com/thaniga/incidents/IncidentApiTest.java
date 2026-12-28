package com.thaniga.incidents;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = {"app.demo=true", "app.ai.api-key=", "app.engineer-email=Lead@example.com",
        "app.engineer-password=Lead-password-1"})
@AutoConfigureMockMvc
class IncidentApiTest {

    @Autowired MockMvc mvc;
    private String reporter;
    private String engineer;

    @BeforeEach
    void signIn() throws Exception {
        reporter = read(send(null, "/api/auth/demo", "{\"role\":\"REPORTER\"}"), "$.token");
        engineer = read(send(null, "/api/auth/demo", "{\"role\":\"ENGINEER\"}"), "$.token");
    }

    private ResultActions send(String token, String path, String json) throws Exception {
        var request = post(path).contentType(MediaType.APPLICATION_JSON).content(json);
        return mvc.perform(token == null ? request : request.header("Authorization", "Bearer " + token));
    }

    private ResultActions fetch(String token, String path) throws Exception {
        return mvc.perform(get(path).header("Authorization", "Bearer " + token));
    }

    private static <T> T read(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
    }

    private String reported() throws Exception {
        Integer id = read(send(reporter, "/api/incidents", """
                {"title":"Calls not reaching the sales queue","description":"Callers wait but nobody gets the call"}""")
                .andExpect(status().isCreated()), "$.id");
        return "/api/incidents/" + id;
    }

    private String withSuggestion() throws Exception {
        String path = reported();
        await().untilAsserted(() -> fetch(engineer, path).andExpect(jsonPath("$.suggestion.category").value("ROUTING")));
        return path;
    }

    private ResultActions triage(String token, String path) throws Exception {
        return send(token, path + "/triage", "{\"category\":\"ROUTING\",\"priority\":\"P1\"}");
    }

    @Test
    void incidentGoesFromReportToResolved() throws Exception {
        String path = withSuggestion();
        fetch(engineer, path)
                .andExpect(jsonPath("$.suggestion.source").value("RULES"))
                .andExpect(jsonPath("$.suggestion.priority").value("P2"))
                .andExpect(jsonPath("$.similar[0].title").value("Calls not reaching the billing queue"));

        send(engineer, path + "/resolve", "{\"resolution\":\"Too early\"}").andExpect(status().isConflict());
        triage(engineer, path).andExpect(status().isOk())
                .andExpect(jsonPath("$.incident.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.incident.priority").value("P1"))
                .andExpect(jsonPath("$.suggestion.priority").value("P2"));
        triage(engineer, path).andExpect(status().isConflict());
        send(engineer, path + "/resolve", "{\"resolution\":\"Added the skill\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.incident.status").value("RESOLVED"));
        fetch(reporter, path).andExpect(jsonPath("$.resolution").value("Added the skill"));
    }

    @Test
    void reportersCannotSeeSuggestionsOrDoEngineerWork() throws Exception {
        String path = withSuggestion();
        fetch(reporter, path).andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestion").isEmpty()).andExpect(jsonPath("$.similar").isEmpty());
        triage(reporter, path).andExpect(status().isForbidden());
        send(reporter, path + "/resolve", "{\"resolution\":\"x\"}").andExpect(status().isForbidden());
        fetch(reporter, "/api/dashboard").andExpect(status().isForbidden());
    }

    @Test
    void reportersSeeOnlyTheirOwnIncidents() throws Exception {
        String path = reported();
        String other = read(send(null, "/api/auth/register", """
                {"fullName":"Asha","email":"asha@example.com","password":"Password1","role":"ENGINEER"}""")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("REPORTER")), "$.token");
        fetch(other, path).andExpect(status().isNotFound());
        fetch(other, "/api/incidents").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void dashboardCountsTheSampleData() throws Exception {
        var result = fetch(engineer, "/api/dashboard").andExpect(status().isOk());
        assertThat(JsonPath.<Integer>read(result.andReturn().getResponse().getContentAsString(), "$.overdue")).isEqualTo(1);
        result.andExpect(jsonPath("$.averageFixHours").isNumber()).andExpect(jsonPath("$.acceptedPercent").isNumber());
    }

    @Test
    void signInRules() throws Exception {
        send(null, "/api/auth/login", "{\"email\":\"lead@EXAMPLE.com\",\"password\":\"Lead-password-1\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ENGINEER"));
        send(null, "/api/auth/login", "{\"email\":\"lead@example.com\",\"password\":\"wrong\"}")
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/incidents")).andExpect(status().isUnauthorized());
        send(reporter, "/api/incidents", "{\"title\":\"\",\"description\":\"\"}").andExpect(status().isBadRequest());
    }
}
