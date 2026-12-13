package com.cloroapp;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:control;MODE=MySQL", "cloro.seed=true"})
@AutoConfigureMockMvc
class ControlTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockitoBean Client client;
    private static final String AUTH = "Authorization";

    @Test void archivesPointButPreservesHistoryAndChecksFarm() throws Exception {
        role("Bearer supervisor", "Supervisor");
        role("Bearer operator", "Operario");
        var created = mvc.perform(post("/points").header(AUTH, "Bearer supervisor").contentType("application/json")
            .content("""
                {"barnId":"F1-G1","name":"Nuevo","location":"A","type":"Tanque"}
                """)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        var id = json.readTree(created).path("id").asText();
        mvc.perform(get("/points/P05").header(AUTH, "Bearer operator")).andExpect(status().isForbidden());
        var point = """
            {"barnId":"F1-G2","name":"Editado","location":"B","type":"Línea"}
            """;
        mvc.perform(put("/points/" + id).header(AUTH, "Bearer operator").contentType("application/json")
            .content(point)).andExpect(status().isForbidden());
        mvc.perform(put("/points/" + id).header(AUTH, "Bearer supervisor").contentType("application/json")
            .content(point)).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Editado"));
        var now = System.currentTimeMillis();
        var reading = """
            {"id":"r-integracion","point":"%s","value":4,"time":%d}
            """.formatted(id, now);
        event("Bearer operator", "e-integracion", "reading", "readings", reading)
            .andExpect(status().isOk()).andExpect(jsonPath("$.duplicate").value(false));
        event("Bearer operator", "e-integracion", "reading", "readings", reading)
            .andExpect(status().isOk()).andExpect(jsonPath("$.duplicate").value(true));
        mvc.perform(delete("/points/" + id).header(AUTH, "Bearer supervisor")).andExpect(status().isNoContent());
        mvc.perform(get("/points/" + id).header(AUTH, "Bearer operator"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        mvc.perform(get("/snapshot").header(AUTH, "Bearer operator"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.readings[?(@.id == 'r-integracion')].author")
                .value(org.hamcrest.Matchers.hasItem("Operario")));
    }

    @Test void validatesCloseAfterNormalReadingAndRetainsCoordinates() throws Exception {
        role("Bearer supervisor", "Supervisor");
        role("Bearer operator", "Operario");
        long now = System.currentTimeMillis();
        event("Bearer operator", "e-low", "reading", "readings", """
            {"id":"r-low","point":"P02","value":1.4,"time":%d,
             "coordinates":{"latitude":-33.45,"longitude":-70.66,"accuracy":12,"capturedAt":%d}}
            """.formatted(now - 30, now - 50)).andExpect(status().isOk());
        String close = """
            {"id":"alert-r-low","point":"P02","closed":true}
            """;
        event("Bearer operator", "e-close", "incident", "incidents", close).andExpect(status().isForbidden());
        event("Bearer supervisor", "e-close", "incident", "incidents", close).andExpect(status().isBadRequest());
        event("Bearer operator", "e-action", "action", "actions", """
            {"id":"a-low","point":"P02","incident":"alert-r-low","text":"Se verificó el equipo","time":%d}
            """.formatted(now - 20)).andExpect(status().isOk());
        event("Bearer supervisor", "e-correction", "reading", "readings", """
            {"id":"r-normal","point":"P02","value":4,"time":%d,"replaces":"r-low","reason":"Corrige digitación"}
            """.formatted(now - 10)).andExpect(status().isOk());
        event("Bearer supervisor", "e-close", "incident", "incidents", close).andExpect(status().isOk());
        mvc.perform(get("/snapshot").header(AUTH, "Bearer operator")).andExpect(status().isOk())
            .andExpect(jsonPath("$.incidents[?(@.id == 'alert-r-low')].closed",
                org.hamcrest.Matchers.hasItem(true)))
            .andExpect(jsonPath("$.readings[?(@.id == 'r-low')].coordinates.accuracy",
                org.hamcrest.Matchers.hasItem(12)));
    }

    @Test void administratorCannotOperateOrClose() throws Exception {
        role("Bearer admin", "Administrador");
        mvc.perform(post("/simulate").header(AUTH,"Bearer admin")).andExpect(status().isForbidden());
        event("Bearer admin", "e-admin", "reading", "readings", """
            {"id":"r-admin","point":"P01","value":4.1,"time":10}
            """).andExpect(status().isForbidden());
        event("Bearer admin", "e-close-admin", "incident", "incidents", """
            {"id":"alert-other","point":"P01","closed":true}
            """).andExpect(status().isForbidden());
    }

    private void role(String token, String role) {
        when(client.profile(token)).thenReturn(new Client.Profile(role, role, List.of(role), List.of("F1"), ""));
    }

    private ResultActions event(String token, String id, String type, String key, String row) throws Exception {
        var payload = json.createObjectNode();
        payload.putArray(key).add(json.readTree(row));
        var event = json.createObjectNode().put("id", id).put("type", type);
        event.set("payload", payload);
        return mvc.perform(post("/events").header(AUTH, token).contentType("application/json").content(event.toString()));
    }
}
