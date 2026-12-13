package com.cloroapp;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import static org.springframework.http.HttpStatus.*;

@RestController
class RecoveryController {
    record Request(@NotBlank @Email @Pattern(regexp=".+@.+[.].+") @Size(max=150) String email) {}
    record Reset(@NotBlank @Email @Size(max=150) String email, @NotBlank @Size(min=22,max=22) String token,
                 @NotBlank @Size(max=72) String password, @NotBlank @Size(max=72) String confirmation) {}
    record Code(String token) {}
    private final Recovery service;

    RecoveryController(Recovery service) { this.service = service; }

    @PostMapping("/recovery")
    @ResponseStatus(ACCEPTED)
    void request(@RequestBody @Valid Request form) { service.request(form.email()); }

    @PostMapping("/users/{id}/recovery")
    @SecurityRequirement(name = "session")
    ResponseEntity<Code> issue(@RequestHeader(value="Authorization", required=false) String auth,
                               @PathVariable String id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Code(service.issue(auth, id)));
    }

    @PostMapping("/recovery/reset")
    @ResponseStatus(NO_CONTENT)
    void reset(@RequestBody @Valid Reset form) {
        service.reset(form.email(), form.token(), form.password(), form.confirmation());
    }
}
