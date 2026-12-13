package com.cloroapp;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import static org.springframework.http.HttpMethod.*;
import static org.springframework.http.HttpStatus.*;

@RestController
class AccountController {
    private final Client client;

    AccountController(Client client) { this.client = client; }

    @PostMapping("/register")
    @ResponseStatus(CREATED)
    void register(@RequestBody JsonNode form) { client.account(POST, "/register", null, form); }

    @PostMapping("/recovery")
    @ResponseStatus(ACCEPTED)
    void request(@RequestBody JsonNode form) { client.account(POST, "/recovery", null, form); }

    @PostMapping("/recovery/reset")
    @ResponseStatus(NO_CONTENT)
    void reset(@RequestBody JsonNode form) { client.account(POST, "/recovery/reset", null, form); }

    @GetMapping("/session")
    @SecurityRequirement(name="session")
    Client.Profile profile(@RequestHeader(value="Authorization", required=false) String token) {
        return client.profile(token);
    }

    @PutMapping("/profile")
    @SecurityRequirement(name="session")
    JsonNode rename(@RequestHeader(value="Authorization", required=false) String token, @RequestBody JsonNode form) {
        return client.account(PUT, "/profile", token, form);
    }

    @PutMapping("/password")
    @SecurityRequirement(name="session")
    @ResponseStatus(NO_CONTENT)
    void password(@RequestHeader(value="Authorization", required=false) String token, @RequestBody JsonNode form) {
        client.account(PUT, "/password", token, form);
    }

    @GetMapping("/users")
    @SecurityRequirement(name="session")
    JsonNode users(@RequestHeader(value="Authorization", required=false) String token) {
        return client.account(GET, "/users", token, null);
    }

    @PutMapping("/users/{id:[a-zA-Z0-9-]+}")
    @SecurityRequirement(name="session")
    @ResponseStatus(NO_CONTENT)
    void assign(@RequestHeader(value="Authorization", required=false) String token,
                @PathVariable String id, @RequestBody JsonNode form) {
        client.account(PUT, "/users/" + id, token, form);
    }

    @PostMapping("/users/{id:[a-zA-Z0-9-]+}/recovery")
    @SecurityRequirement(name="session")
    ResponseEntity<JsonNode> issue(@RequestHeader(value="Authorization", required=false) String token, @PathVariable String id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(client.account(POST, "/users/" + id + "/recovery", token, null));
    }
}
