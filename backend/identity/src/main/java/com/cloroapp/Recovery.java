package com.cloroapp;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
class Recovery {
    private final Accounts accounts;
    private final IdentityService identity;
    private final boolean demo;
    private final SecureRandom random = new SecureRandom();

    Recovery(Accounts accounts, IdentityService identity, Environment environment) {
        this.accounts = accounts;
        this.identity = identity;
        this.demo = environment.matchesProfiles("demo & !prod & !production");
    }

    private void requireDemo() {
        if (!demo) throw new ResponseStatusException(SERVICE_UNAVAILABLE,
            "Recuperación sin canal de entrega configurado. Contacte a soporte.");
    }

    private boolean eligible(Account account) {
        return account.enabled && !account.roleName.equals("Administrador");
    }

    @Transactional
    void request(String email) {
        requireDemo();
        accounts.lockEmail(email.toLowerCase(Locale.ROOT)).filter(this::eligible).ifPresent(account ->
            account.requestUntil = System.currentTimeMillis() + 900_000);
    }

    @Transactional
    String issue(String auth, String id) {
        requireDemo();
        identity.requireAdmin(auth);
        long now = System.currentTimeMillis();
        var account = accounts.lock(id).filter(this::eligible).filter(a -> a.requestUntil > now)
            .orElseThrow(() -> new ResponseStatusException(CONFLICT, "Sin solicitud vigente"));
        byte[] bytes = new byte[16];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        account.requestUntil = 0;
        account.resetHash = digest(token);
        account.resetUntil = now + 600_000;
        return token;
    }

    @Transactional
    void reset(String email, String token, String password, String confirmation) {
        requireDemo();
        var account = accounts.lockEmail(email.toLowerCase(Locale.ROOT)).filter(this::eligible)
            .filter(a -> a.resetUntil > System.currentTimeMillis() && a.resetHash != null)
            .filter(a -> MessageDigest.isEqual(a.resetHash.getBytes(StandardCharsets.US_ASCII),
                digest(token).getBytes(StandardCharsets.US_ASCII)))
            .orElseThrow(() -> new IllegalArgumentException("Código inválido o vencido"));
        account.passwordHash = identity.encode(password, confirmation);
        account.revokeAccess();
    }

    private String digest(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
