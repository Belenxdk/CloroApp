package com.cloroapp;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.*;
import static org.springframework.http.HttpStatus.*;

@RestController
class DirectoryController {
    private final Directory directory;

    DirectoryController(Directory directory) { this.directory = directory; }

    @PostMapping("/register")
    @ResponseStatus(CREATED)
    void register(@RequestBody @Valid Directory.Registration form) { directory.register(form); }

    @GetMapping("/users")
    @SecurityRequirement(name = "session")
    List<Directory.Member> users(@RequestHeader(value="Authorization", required=false) String auth) {
        return directory.users(auth);
    }

    @PutMapping("/users/{id}")
    @ResponseStatus(NO_CONTENT)
    @SecurityRequirement(name = "session")
    void assign(@RequestHeader(value="Authorization", required=false) String auth, @PathVariable String id,
                @RequestBody @Valid Directory.Assignment change) {
        directory.assign(auth, id, change);
    }
}
