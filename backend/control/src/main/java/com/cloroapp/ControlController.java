package com.cloroapp;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import static org.springframework.http.HttpStatus.*;

@RestController
class ControlController {
    static final String AUTH = "Authorization";
    private final Client client;
    private final ControlService control;
    private final Rules rules;

    ControlController(Client client, ControlService control, Rules rules) {
        this.client = client;
        this.control = control;
        this.rules = rules;
    }

    @PostMapping("/login")
    JsonNode login(@RequestBody JsonNode login) { return client.account(org.springframework.http.HttpMethod.POST, "/login", null, login); }

    @SecurityRequirement(name = "session")
    @DeleteMapping("/session")
    @ResponseStatus(NO_CONTENT)
    void logout(@Parameter(hidden = true) @RequestHeader(value = AUTH, required = false) String token) { client.logout(token); }

    @SecurityRequirement(name = "session")
    @GetMapping("/config")
    JsonNode config(@Parameter(hidden = true) @RequestHeader(value = AUTH, required = false) String token) {
        client.profile(token);
        return rules.config;
    }

    @SecurityRequirement(name = "session")
    @GetMapping("/snapshot")
    Map<String,Object> snapshot(@Parameter(hidden = true) @RequestHeader(value = AUTH, required = false) String token) {
        return control.snapshot(client.profile(token));
    }

    @SecurityRequirement(name = "session")
    @PostMapping("/events")
    Map<String,Boolean> events(@Parameter(hidden = true) @RequestHeader(value = AUTH, required = false) String token,
                              @RequestBody ControlService.Batch event) {
        return control.apply(client.profile(token), event);
    }

    @SecurityRequirement(name = "session")
    @PostMapping("/simulate")
    Map<String,Boolean> simulate(@Parameter(hidden = true) @RequestHeader(value = AUTH, required = false) String token) {
        control.simulate(client.profile(token));
        return Map.of("generated", true);
    }

    @SecurityRequirement(name = "session")
    @GetMapping("/points")
    List<ControlService.PointView> points(@Parameter(hidden = true) @RequestHeader(value = AUTH, required = false) String token) {
        return control.list(client.profile(token));
    }

    @SecurityRequirement(name = "session")
    @GetMapping("/points/{id}")
    ControlService.PointView point(@Parameter(hidden = true) @RequestHeader(value = AUTH, required = false) String token, @PathVariable String id) {
        return control.get(client.profile(token), id);
    }

    @SecurityRequirement(name = "session")
    @PostMapping("/points")
    @ResponseStatus(CREATED)
    ControlService.PointView create(@Parameter(hidden = true) @RequestHeader(value = AUTH, required = false) String token,
                                    @Valid @RequestBody ControlService.PointInput point) {
        return control.create(client.profile(token), point);
    }

    @SecurityRequirement(name = "session")
    @PutMapping("/points/{id}")
    ControlService.PointView update(@Parameter(hidden = true) @RequestHeader(value = AUTH, required = false) String token,
                                    @PathVariable String id, @Valid @RequestBody ControlService.PointInput point) {
        return control.update(client.profile(token), id, point);
    }

    @SecurityRequirement(name = "session")
    @DeleteMapping("/points/{id}")
    @ResponseStatus(NO_CONTENT)
    void archive(@Parameter(hidden = true) @RequestHeader(value = AUTH, required = false) String token, @PathVariable String id) {
        control.archive(client.profile(token), id);
    }
}
