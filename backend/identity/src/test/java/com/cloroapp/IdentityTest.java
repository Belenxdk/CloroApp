package com.cloroapp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:identity;MODE=MySQL", "cloro.demo-password=test-only",
    "CLORO_ADMIN_PASSWORD=admin-test-only"})
@org.springframework.test.context.ActiveProfiles("demo")
@AutoConfigureMockMvc
class IdentityTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    @Autowired Accounts accounts;
    @Autowired IdentityService service;

    private String auth(String role) {
        return "Bearer " + service.login(role + "1@cloro.demo",
            role.equals("admin") ? "admin-test-only" : "test-only").token();
    }

    @Test void registrationRequiresApprovalAndRoleChangesRevokeAccess() throws Exception {
        String payload = """
            {"name":"Ana","email":"Ana@ejemplo.cl","password":"registro-test","confirmation":"registro-test"}
            """;
        mvc.perform(post("/register").contentType("application/json").content(payload.replace("}",
            ",\"role\":\"Administrador\"}"))).andExpect(status().isBadRequest());
        mvc.perform(post("/register").contentType("application/json").content(payload)).andExpect(status().isCreated());
        mvc.perform(post("/register").contentType("application/json").content(payload.toLowerCase()))
            .andExpect(status().isConflict());
        Account a = accounts.findByEmail("ana@ejemplo.cl").orElseThrow();
        org.junit.jupiter.api.Assertions.assertTrue(a.passwordHash.startsWith("$2") && !a.enabled && a.farms.isEmpty());
        mvc.perform(post("/login").contentType("application/json").content("""
            {"email":"ana@ejemplo.cl","password":"registro-test"}
            """)).andExpect(status().isForbidden());
        String admin = auth("admin");
        String assignment = """
            {"role":"Operario","farms":["F1"],"enabled":true}
            """;
        for (String role : java.util.List.of("operario", "supervisor", "jefatura")) {
            String bearer = auth(role);
            mvc.perform(get("/users").header("Authorization", bearer)).andExpect(status().isForbidden());
            mvc.perform(put("/users/" + a.id).header("Authorization", bearer).contentType("application/json")
                .content(assignment)).andExpect(status().isForbidden());
        }
        mvc.perform(get("/users").header("Authorization", admin)).andExpect(status().isOk())
            .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
        for (String invalid : java.util.List.of(assignment.replace("F1", "F4"),
                assignment.replace("Operario", "Administrador"))) {
            mvc.perform(put("/users/" + a.id).header("Authorization", admin).contentType("application/json")
                .content(invalid)).andExpect(status().isBadRequest());
        }
        mvc.perform(put("/users/U16").header("Authorization", admin).contentType("application/json")
            .content(assignment)).andExpect(status().isForbidden());
        mvc.perform(put("/users/" + a.id).header("Authorization", admin).contentType("application/json")
            .content(assignment)).andExpect(status().isNoContent());
        var token = service.login(a.email, "registro-test").token();
        mvc.perform(put("/users/" + a.id).header("Authorization", admin).contentType("application/json")
            .content(assignment.replace("F1","F2"))).andExpect(status().isNoContent());
        mvc.perform(get("/session").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
    }

    @Test void profileOnlyChangesNameAndPasswordRevokesEverySession() throws Exception {
        String token = "Bearer " + service.login("operario2@cloro.demo", "test-only").token();
        String other = "Bearer " + service.login("operario2@cloro.demo", "test-only").token();
        mvc.perform(put("/profile").header("Authorization", token).contentType("application/json")
            .content("{\"name\":\"Ana\",\"role\":\"Administrador\"}")).andExpect(status().isBadRequest());
        mvc.perform(put("/profile").header("Authorization", token).contentType("application/json")
            .content("{\"name\":\"Ana\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Ana"));
        mvc.perform(get("/session").header("Authorization", other)).andExpect(jsonPath("$.name").value("Ana"));
        String form = """
            {"current":"test-only","password":"changed-test","confirmation":"changed-test"}
            """;
        mvc.perform(put("/password").header("Authorization", token).contentType("application/json")
            .content(form.replace("test-only","bad"))).andExpect(status().isForbidden());
        mvc.perform(put("/password").header("Authorization", token).contentType("application/json")
            .content(form)).andExpect(status().isNoContent());
        for (String session : java.util.List.of(token, other)) {
            mvc.perform(get("/session").header("Authorization", session)).andExpect(status().isUnauthorized());
        }
        service.login("operario2@cloro.demo", "changed-test");
    }

    @Autowired Recovery recovery;

    @Test void recoveryIsPrivateTemporaryAndSingleUse() throws Exception {
        String email = "operario3@cloro.demo";
        var session = service.login(email, "test-only");
        var admin = auth("admin");
        for (String address : java.util.List.of(email, "absent@ejemplo.cl")) {
            mvc.perform(post("/recovery").contentType("application/json")
                .content(json.writeValueAsString(new RecoveryController.Request(address))))
                .andExpect(status().isAccepted()).andExpect(content().string(""));
        }
        mvc.perform(post("/users/U03/recovery").header("Authorization", auth("supervisor")))
            .andExpect(status().isForbidden());
        String token = recovery.issue(admin, "U03");
        Account account = accounts.findById("U03").orElseThrow();
        org.junit.jupiter.api.Assertions.assertNotEquals(token, account.resetHash);
        account.resetUntil = 1;
        accounts.save(account);
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
            () -> recovery.reset(email, token, "changed-test", "changed-test"));
        recovery.request(email);
        String code = recovery.issue(admin, "U03");
        var body = json.writeValueAsString(new RecoveryController.Reset(email, code, "changed-test", "changed-test"));
        mvc.perform(post("/recovery/reset").contentType("application/json").content(body.replace(code, token)))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/recovery/reset").contentType("application/json").content(body)).andExpect(status().isNoContent());
        mvc.perform(post("/recovery/reset").contentType("application/json").content(body)).andExpect(status().isBadRequest());
        mvc.perform(get("/session").header("Authorization", "Bearer " + session.token())).andExpect(status().isUnauthorized());
        service.login(email, "changed-test");
        var disabled = new Recovery(accounts, service, new org.springframework.mock.env.MockEnvironment());
        org.junit.jupiter.api.Assertions.assertThrows(org.springframework.web.server.ResponseStatusException.class,
            () -> disabled.request(email));
    }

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
