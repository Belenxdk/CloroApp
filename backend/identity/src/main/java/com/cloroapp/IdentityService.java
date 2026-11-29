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
    private record Grant(Profile user, Instant expiry) {}

    private final Accounts accounts;
    private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder();
    private final String unknownPasswordHash = passwords.encode("unused");
    private final SecureRandom random = new SecureRandom();
    private final ConcurrentHashMap<String, Grant> sessions = new ConcurrentHashMap<>();

    IdentityService(Accounts accounts) {
        this.accounts = accounts;
    }

    @Bean
    ApplicationRunner seed(@Value("${cloro.demo-password}") String demoPassword) {
        return args -> {
            if (demoPassword.isBlank() || accounts.count() != 0) return;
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
        if (!passwords.matches(password, account == null ? unknownPasswordHash : account.passwordHash)
                || account == null) {
            throw new ResponseStatusException(UNAUTHORIZED, "Correo o contraseña incorrectos");
        }
        var now = Instant.now();
        sessions.entrySet().removeIf(entry -> !entry.getValue().expiry().isAfter(now));
        var bytes = new byte[32];
        random.nextBytes(bytes);
        var token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        var profile = new Profile(account.id, account.displayName, List.of(account.roleName),
            List.of(account.farms.split(",")), account.email);
        sessions.put(token, new Grant(profile, now.plusSeconds(28_800)));
        return new Session(token, profile);
    }

    Profile profile(String authorization) {
        var grant = sessions.get(token(authorization));
        if (grant == null || !grant.expiry().isAfter(Instant.now())) {
            throw new ResponseStatusException(UNAUTHORIZED, "Sesión vencida o inválida");
        }
        return grant.user();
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
