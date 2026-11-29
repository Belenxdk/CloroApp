package com.cloroapp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:identity;MODE=MySQL", "cloro.demo-password=test-only"})
@AutoConfigureMockMvc
class IdentityTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    @Test void validatesLoginAndRevokesSession() throws Exception {
        var response = mvc.perform(post("/login").contentType("application/json")
            .content("""
                {"email":" supervisor1@cloro.demo","password":"test-only"}
                """)).andExpect(status().isBadRequest());
        response.andExpect(jsonPath("$.error").exists());
        mvc.perform(post("/login").contentType("application/json")
            .content("""
                {"email":"supervisor1@cloro.demo","password":"wrong"}
                """)).andExpect(status().isUnauthorized());
        var issued = mvc.perform(post("/login").contentType("application/json")
            .content("""
                {"email":"supervisor1@cloro.demo","password":"test-only"}
                """)).andExpect(status().isOk()).andExpect(jsonPath("$.user.roles[0]").value("Supervisor"))
            .andReturn().getResponse().getContentAsString();
        var header = "Bearer " + json.readTree(issued).path("token").asText();
        mvc.perform(get("/session").header("Authorization", header)).andExpect(status().isOk())
            .andExpect(jsonPath("$.farms[0]").value("F1")).andExpect(jsonPath("$.passwordHash").doesNotExist());
        mvc.perform(delete("/session").header("Authorization", header)).andExpect(status().isNoContent());
        mvc.perform(get("/session").header("Authorization", header)).andExpect(status().isUnauthorized());
    }
}
