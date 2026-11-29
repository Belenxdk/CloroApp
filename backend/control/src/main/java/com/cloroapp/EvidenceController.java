package com.cloroapp;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import java.io.IOException;
import java.security.MessageDigest;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/points/{point}/evidence")
class EvidenceController {
    record Evidence(String id, long capturedAt, String author) {}
    private static final String AUTH = ControlController.AUTH;
    private final Client client;
    private final ControlService control;
    private final JdbcTemplate db;

    EvidenceController(Client client, ControlService control, JdbcTemplate db) {
        this.client = client;
        this.control = control;
        this.db = db;
    }

    @SecurityRequirement(name = "session")
    @GetMapping
    List<Evidence> list(@Parameter(hidden = true) @RequestHeader(value = AUTH, required = false) String token, @PathVariable String point) {
        var profile = client.profile(token);
        profile.requireWrite();
        control.get(profile, point);
        return db.query("""
            SELECT id,captured_at,author FROM evidence WHERE point_id = ? ORDER BY captured_at DESC LIMIT 100
            """, (row, n) -> new Evidence(row.getString(1), row.getLong(2), row.getString(3)), point);
    }

    @SecurityRequirement(name = "session")
    @GetMapping("/{id}")
    ResponseEntity<byte[]> image(@Parameter(hidden = true) @RequestHeader(value = AUTH, required = false) String token,
                                 @PathVariable String point, @PathVariable String id) {
        var profile = client.profile(token);
        profile.requireWrite();
        control.get(profile, point);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.IMAGE_JPEG)
            .body(bytes(point, id));
    }

    @SecurityRequirement(name = "session")
    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(NO_CONTENT)
    void save(@Parameter(hidden = true) @RequestHeader(value = AUTH, required = false) String token, @PathVariable String point,
              @PathVariable String id, @RequestParam long capturedAt, @RequestPart MultipartFile image) throws IOException {
        var profile = client.profile(token);
        profile.requireWrite();
        control.get(profile, point);
        if (!id.matches("[a-zA-Z0-9-]{1,100}") || capturedAt <= 0 || capturedAt > System.currentTimeMillis() + 300_000
                || image.getSize() < 4 || image.getSize() > 2_000_000) {
            throw new IllegalArgumentException("Evidencia o fecha inválida");
        }
        var content = image.getBytes();
        if ((content[0] & 255) != 255 || (content[1] & 255) != 216 ||
                (content[content.length - 2] & 255) != 255 || (content[content.length - 1] & 255) != 217) {
            throw new IllegalArgumentException("Se requiere una evidencia JPEG");
        }
        try {
            db.update("INSERT INTO evidence(point_id,id,captured_at,author,image_bytes) VALUES (?,?,?,?,?)",
                point, id, capturedAt, profile.id(), content);
        } catch (DuplicateKeyException ex) {
            var metadata = db.queryForObject("SELECT id,captured_at,author FROM evidence WHERE point_id = ? AND id = ?",
                (row, n) -> new Evidence(row.getString(1), row.getLong(2), row.getString(3)), point, id);
            if (metadata == null || !metadata.author().equals(profile.id()) || metadata.capturedAt() != capturedAt
                    || !MessageDigest.isEqual(bytes(point, id), content)) {
                throw new ResponseStatusException(CONFLICT, "La evidencia ya existe");
            }
        }
    }

    private byte[] bytes(String point, String id) {
        return db.query("SELECT image_bytes FROM evidence WHERE point_id = ? AND id = ?",
            (row, n) -> row.getBytes(1), point, id).stream().findFirst()
            .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Evidencia inexistente"));
    }
}
