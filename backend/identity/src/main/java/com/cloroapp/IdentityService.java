package com.cloroapp;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
class IdentityService {
    record Profile(String id, String name, List<String> roles, List<String> farms, String email) {}
    record Session(String token, Profile user) {}
    private record Grant(String id, long version, Instant expiry) {}

    private final Accounts accounts;
    private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder();
    private final String unknownPasswordHash = passwords.encode("unused");
    private final SecureRandom random = new SecureRandom();
    private final ConcurrentHashMap<String, Grant> sessions = new ConcurrentHashMap<>();

    IdentityService(Accounts accounts) {
        this.accounts = accounts;
    }

    @Bean
    ApplicationRunner bootstrapAdmin(@Value("${CLORO_ADMIN_PASSWORD:}") String password) {
        return args -> {
            if (!password.isBlank() && !accounts.existsById("U16")) {
                accounts.save(new Account("U16", "admin1@cloro.demo", "Administración",
                    "Administrador", "", encode(password, password)));
            }
        };
    }

    String encode(String password, String confirmation) {
        if (password == null || password.strip().length() < 10 ||
                password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Use al menos 10 caracteres y hasta 72 bytes");
        }
        if (!password.equals(confirmation)) throw new IllegalArgumentException("Las contraseñas no coinciden");
        return passwords.encode(password);
    }

    @Bean
    ApplicationRunner seed(@Value("${cloro.demo-password}") String demoPassword) {
        return args -> {
            if (demoPassword.isBlank() || accounts.count() > (accounts.existsById("U16") ? 1 : 0)) return;
            String hash = passwords.encode(demoPassword);
            for (int i = 1; i <= 9; i++) {
                accounts.save(new Account("U0" + i, "operario" + i + "@cloro.demo",
                    "Operario " + i, "Operario", "F" + ((i - 1) / 3 + 1), hash));
            }
            for (int i = 1; i <= 3; i++) {
                accounts.save(new Account("U" + (9 + i), "supervisor" + i + "@cloro.demo",
                    "Supervisor " + i, "Supervisor", "F" + i, hash));
                accounts.save(new Account("U" + (12 + i), "jefatura" + i + "@cloro.demo",
                    "Jefatura " + i, "Jefatura", "F1,F2,F3", hash));
            }
        };
    }

    Session login(String email, String password) {
        var account = accounts.findByEmail(email.strip().toLowerCase(Locale.ROOT)).orElse(null);
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72 || !passwords.matches(password, account == null ? unknownPasswordHash : account.passwordHash)
                || account == null) {
            throw new ResponseStatusException(UNAUTHORIZED, "Correo o contraseña incorrectos");
        }
        if (!account.enabled) throw new ResponseStatusException(FORBIDDEN, "Cuenta pendiente o suspendida");
        var now = Instant.now();
        sessions.entrySet().removeIf(entry -> !entry.getValue().expiry().isAfter(now));
        var bytes = new byte[32];
        random.nextBytes(bytes);
        var token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.put(token, new Grant(account.id, account.sessionVersion, now.plusSeconds(28_800)));
        return new Session(token, view(account));
    }

    Profile view(Account account) {
        return new Profile(account.id, account.displayName, List.of(account.roleName),
            account.farms.isEmpty() ? List.of() : List.of(account.farms.split(",")), account.email);
    }

    Profile profile(String authorization) {
        return view(account(authorization, false));
    }

    private Account account(String authorization, boolean lock) {
        var grant = sessions.get(token(authorization));
        if (grant == null || !grant.expiry().isAfter(Instant.now())) {
            throw new ResponseStatusException(UNAUTHORIZED, "Sesión vencida o inválida");
        }
        return (lock ? accounts.lock(grant.id()) : accounts.findById(grant.id()))
            .filter(a -> a.enabled && a.sessionVersion == grant.version())
            .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED, "Inicie sesión nuevamente"));
    }

    @org.springframework.transaction.annotation.Transactional
    Profile rename(String authorization, String name) {
        var account = account(authorization, true);
        account.displayName = name.strip();
        return view(account);
    }

    @org.springframework.transaction.annotation.Transactional
    void changePassword(String authorization, String current, String password, String confirmation) {
        var account = account(authorization, true);
        if (current.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72 ||
                !passwords.matches(current, account.passwordHash)) {
            throw new ResponseStatusException(FORBIDDEN, "La contraseña actual es incorrecta");
        }
        account.passwordHash = encode(password, confirmation);
        account.sessionVersion++;
    }

    void requireAdmin(String authorization) {
        if (!profile(authorization).roles().contains("Administrador")) {
            throw new ResponseStatusException(FORBIDDEN, "Se requiere un administrador");
        }
    }

    void logout(String authorization) {
        sessions.remove(token(authorization));
    }

    private String token(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new ResponseStatusException(UNAUTHORIZED, "Se requiere una sesión");
        }
        return authorization.substring(7);
    }
}
