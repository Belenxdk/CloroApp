package com.cloroapp;

import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.*;

@Service
class Directory {
    record Registration(@NotBlank @Size(max=120) String name,
                        @NotBlank @Email @Pattern(regexp=".+@.+[.].+") @Size(max=150) String email,
                        @NotBlank @Size(max=72) String password, @NotBlank @Size(max=72) String confirmation) {}
    record Assignment(@NotBlank @Pattern(regexp="Operario|Supervisor|Jefatura") String role,
                      @NotEmpty @Size(max=3) List<@NotNull @Pattern(regexp="F[123]") String> farms,
                      @NotNull Boolean enabled) {}
    record Member(String id, String name, String email, String role, List<String> farms, boolean enabled, boolean recoveryRequested) {}

    private final Accounts accounts;
    private final IdentityService identity;

    Directory(Accounts accounts, IdentityService identity) {
        this.accounts = accounts;
        this.identity = identity;
    }

    @Transactional
    void register(Registration form) {
        String email = form.email().toLowerCase(Locale.ROOT);
        if (email.endsWith("@cloro.demo")) throw new IllegalArgumentException("Dominio reservado al laboratorio");
        if (accounts.findByEmail(email).isPresent()) throw new ResponseStatusException(CONFLICT, "Correo ya registrado");
        var account = new Account(UUID.randomUUID().toString(), email, form.name().strip(), "Operario", "",
            identity.encode(form.password(), form.confirmation()));
        account.enabled = false;
        accounts.saveAndFlush(account);
    }

    List<Member> users(String auth) {
        identity.requireAdmin(auth);
        return accounts.findAll().stream().filter(a -> !a.roleName.equals("Administrador"))
            .map(a -> new Member(a.id, a.displayName, a.email, a.roleName, identity.view(a).farms(), a.enabled,
                a.requestUntil > System.currentTimeMillis()))
            .sorted(java.util.Comparator.comparing(Member::enabled).thenComparing(Member::email)).toList();
    }

    @Transactional
    void assign(String auth, String id, Assignment change) {
        identity.requireAdmin(auth);
        var account = accounts.lock(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Cuenta inexistente"));
        if (account.roleName.equals("Administrador")) throw new ResponseStatusException(FORBIDDEN, "Cuenta protegida");
        if (change.farms().stream().distinct().count() != change.farms().size()) {
            throw new IllegalArgumentException("Granjas repetidas");
        }
        account.roleName = change.role();
        account.farms = String.join(",", change.farms());
        account.enabled = change.enabled();
        account.revokeAccess();
    }
}
