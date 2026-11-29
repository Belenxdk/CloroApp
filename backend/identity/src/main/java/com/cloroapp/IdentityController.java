package com.cloroapp;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import static org.springframework.http.HttpStatus.NO_CONTENT;

@RestController
class IdentityController {
    record Login(@NotBlank @Email @Size(max = 150) String email,
                 @NotBlank @Size(max = 72) String password) {}

    private final IdentityService service;

    IdentityController(IdentityService service) {
        this.service = service;
    }

    @PostMapping("/login")
    IdentityService.Session login(@Valid @RequestBody Login login) {
        return service.login(login.email(), login.password());
    }

    @SecurityRequirement(name = "session")
    @GetMapping("/session")
    IdentityService.Profile session(@Parameter(hidden = true) @RequestHeader(value = "Authorization", required = false) String token) {
        return service.profile(token);
    }

    @SecurityRequirement(name = "session")
    @DeleteMapping("/session")
    @ResponseStatus(NO_CONTENT)
    void logout(@Parameter(hidden = true) @RequestHeader(value = "Authorization", required = false) String token) {
        service.logout(token);
    }
}
