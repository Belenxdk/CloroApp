package com.cloroapp;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
class ControlService {
    record PointInput(@NotBlank @Size(max = 40) String barnId, @NotBlank @Size(max = 120) String name,
                      @NotNull @Size(max = 180) String location, @NotBlank @Size(max = 80) String type) {}
    record PointView(String id, String farm, String farmName, String barn, String name,
                     String location, String type, boolean active, String barnId) {}
    record Batch(String id, String type, JsonNode payload) {}

    private final Farms farms;
    private final Barns barns;
    private final Points points;
    private final Entries entries;
    private final Events events;
    private final ObjectMapper json;
    private final Rules rules;
    @jakarta.persistence.PersistenceContext private jakarta.persistence.EntityManager entityManager;

    ControlService(Farms farms, Barns barns, Points points, Entries entries, Events events,
                   ObjectMapper json, Rules rules) {
        this.farms = farms;
        this.barns = barns;
        this.points = points;
        this.entries = entries;
        this.events = events;
        this.json = json;
        this.rules = rules;
    }

    @Bean
    ApplicationRunner seed(@Value("${cloro.seed}") boolean enabled) {
        return args -> {
            if (!enabled || farms.count() > 0) return;
            var names = List.of("Granja Norte", "Granja Centro", "Granja Sur");
            var controlNames = List.of("Tanque principal", "Línea de distribución", "Bebedero", "Bebedero");
            for (int i = 1; i <= names.size(); i++) {
                var farm = farms.save(new Farm("F" + i, names.get(i - 1)));
                var first = barns.save(new Barn(farm.id + "-G1", "Galpón 1", farm));
                var second = barns.save(new Barn(farm.id + "-G2", "Galpón 2", farm));
                for (int j = 0; j < controlNames.size(); j++) {
                    var p = new Point("P%02d".formatted((i - 1) * 4 + j + 1), j == 3 ? second : first);
                    p.name = controlNames.get(j);
                    p.location = "Sector " + i + " · acceso " + (j + 1);
                    p.pointType = List.of("Tanque", "Línea", "Bebedero", "Bebedero").get(j);
                    points.save(p);
                }
            }
        };
    }

    @Transactional(readOnly = true)
    Map<String, Object> snapshot(Client.Profile user) {
        var result = new LinkedHashMap<String,Object>();
        result.put("points", list(user));
        var records = entries.findByPointBarnFarmIdInOrderByOccurred(user.farms());
        for (var kind : List.of("reading", "incident", "action")) {
            result.put(kind.equals("reading") ? "readings" : kind + "s",
                records.stream().filter(record -> record.kind.equals(kind)).map(this::body).toList());
        }
        result.put("synced", System.currentTimeMillis());
        return result;
    }

    @Transactional(readOnly = true)
    List<PointView> list(Client.Profile user) {
        return points.findByBarnFarmIdInOrderById(user.farms()).stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    PointView get(Client.Profile user, String id) {
        var point = points.findById(id).orElseThrow(() -> missing("Punto inexistente"));
        user.requireFarm(point.barn.farm.id);
        return view(point);
    }

    @Transactional
    PointView create(Client.Profile user, PointInput input) {
        user.requireSupervisor();
        return view(savePoint(user, new Point(UUID.randomUUID().toString(), null), input));
    }

    @Transactional
    PointView update(Client.Profile user, String id, PointInput input) {
        user.requireSupervisor();
        var p = lock(user, id);
        return view(savePoint(user, p, input));
    }

    @Transactional
    void archive(Client.Profile user, String id) {
        user.requireSupervisor();
        lock(user, id).active = false;
    }

    private Point savePoint(Client.Profile user, Point p, PointInput input) {
        var barn = barns.findById(input.barnId()).orElseThrow(() -> missing("Galpón inexistente"));
        user.requireFarm(barn.farm.id);
        if (p.barn != null && !p.barn.farm.id.equals(barn.farm.id)) {
            throw new IllegalArgumentException("El punto debe permanecer en su granja");
        }
        p.barn = barn;
        p.name = input.name().strip();
        p.location = input.location().strip();
        p.pointType = input.type().strip();
        return points.save(p);
    }

    private PointView view(Point p) {
        return new PointView(p.id, p.barn.farm.id, p.barn.farm.name, p.barn.name,
            p.name, p.location, p.pointType, p.active, p.barn.id);
    }

    @Transactional
    Map<String, Boolean> apply(Client.Profile user, Batch event) {
        var id = identifier(event.id());
        var key = switch (event.type() == null ? "" : event.type()) {
            case "reading" -> "readings";
            case "action" -> "actions";
            case "incident" -> "incidents";
            default -> throw new IllegalArgumentException("Tipo de evento inválido");
        };
        var rows = event.payload() == null ? null : event.payload().path(key);
        if (rows == null || !rows.isArray() || rows.size() != 1 || !rows.get(0).isObject()) {
            throw new IllegalArgumentException("Se requiere un registro por evento");
        }
        var row = (ObjectNode) rows.get(0).deepCopy();
        if (row.toString().length() > 10_000) throw new IllegalArgumentException("Registro demasiado extenso");
        var point = lock(user, row.path("point").asText());
        var digest = hash(json.valueToTree(event).toString());
        var previous = events.findById(id).orElse(null);
        if (previous != null) {
            if (!previous.owner.equals(user.id()) || !previous.bodyHash.equals(digest)) {
                throw new ResponseStatusException(CONFLICT, "Identificador de evento ya usado");
            }
            return Map.of("accepted", true, "duplicate", true);
        }
        switch (event.type()) {
            case "reading" -> reading(user, point, row);
            case "action" -> action(user, point, row);
            case "incident" -> incident(user, point, row);
            default -> throw new IllegalArgumentException("Tipo de evento inválido");
        }
        entityManager.persist(new Event(id, user.id(), digest));
        return Map.of("accepted", true, "duplicate", false);
    }

    private void reading(Client.Profile user, Point point, ObjectNode row) {
        user.requireWrite();
        var replaces = row.path("replaces").asText("");
        if (!point.active && replaces.isBlank()) throw new IllegalArgumentException("Punto archivado");
        var time = captureTime(row, "time");
        var number = row.path("value");
        if (!number.isNumber()) throw new IllegalArgumentException("Cloro inválido");
        var value = number.doubleValue();
        if (row.has("extras") && (!row.get("extras").isTextual() || row.get("extras").asText().length() > 1000)) {
            throw new IllegalArgumentException("Observaciones de hasta 1000 caracteres");
        }
        if (value > Float.MAX_VALUE) throw new IllegalArgumentException("Cloro fuera de escala");
        var range = rules.range(point.id);
        var status = range.level(value);
        verifyLocation(row.path("coordinates"), time);
        Entry original = null;
        if (!replaces.isBlank()) {
            user.requireSupervisor();
            original = entry(replaces, "reading", point);
            checkText(row, "reason");
            if (time < original.occurred) throw new IllegalArgumentException("Fecha anterior a la medición original");
        }
        row.put("author", user.id()).put("status", status).put("direction", range.direction(value))
            .put("limits", range.limits());
        var reading = insert(point, original, "reading", time, row);
        if (readings(point).getFirst().id.equals(reading.id) && !status.equals("NORMAL")) {
            var open = entries.findByPointIdAndKindOrderByOccurredDescIdDesc(point.id, "incident")
                .stream().filter(item -> !body(item).path("closed").asBoolean()).findFirst().orElse(null);
            var alert = open == null ? json.createObjectNode().put("id", "alert-" + reading.id)
                .put("point", point.id).put("opened", time).put("closed", false).put("acknowledged", false) : body(open);
            alert.put("level", status).put("direction", range.direction(value)).put("reading", reading.id);
            if (open == null) insert(point, reading, "incident", time, alert);
            else { open.body = alert.toString(); open.parent = reading; }
        }
    }

    private void action(Client.Profile user, Point point, ObjectNode row) {
        user.requireWrite();
        var incident = entry(row.path("incident").asText(), "incident", point);
        var alert = body(incident);
        var time = captureTime(row, "time");
        checkText(row, "text");
        if (alert.path("closed").asBoolean() || time < incident.occurred) {
            throw new IllegalArgumentException("Se requiere una alerta abierta y una fecha válida");
        }
        row.put("author", user.id()).put("reading", alert.path("reading").asText())
            .put("resolution", "Pendiente de validación");
        insert(point, incident, "action", time, row);
    }

    private void incident(Client.Profile user, Point point, ObjectNode input) {
        user.requireSupervisor();
        var incident = entry(input.path("id").asText(), "incident", point);
        var alert = body(incident);
        if (alert.path("closed").asBoolean()) throw new IllegalArgumentException("Alerta cerrada");
        if (!input.path("closed").isBoolean()) throw new IllegalArgumentException("Indique si desea cerrar");
        var close = input.path("closed").asBoolean();
        if (close) {
            var reading = readings(point).stream().findFirst().orElseThrow();
            var actions = entries.findByPointIdAndKindOrderByOccurredDescIdDesc(point.id, "action")
                .stream().filter(action -> incident.id.equals(action.parent.id)).toList();
            var now = System.currentTimeMillis();
            if (actions.isEmpty() || reading.occurred <= actions.getFirst().occurred
                    || now - reading.occurred > rules.staleMinutes * 60_000L
                    || !rules.range(point.id).level(body(reading).path("value").asDouble()).equals("NORMAL")) {
                throw new IllegalArgumentException("Falta acción y medición normal reciente posterior");
            }
            actions.forEach(action -> action.body = body(action).put("resolution", "Validada por " + user.id()).toString());
            alert.put("closed", true).put("closedBy", user.id()).put("closedAt", now);
        }
        incident.body = alert.put("acknowledged", true).toString();
    }

    @Transactional
    void simulate(Client.Profile user) {
        user.requireSupervisor();
        for (var p : list(user)) {
            if (!p.active()) continue;
            var value = List.of(1.8, 2.5, 3.5, 4.2, 5.5, 6.3).get(ThreadLocalRandom.current().nextInt(6));
            var row = json.createObjectNode().put("id", "sim-" + UUID.randomUUID())
                .put("point", p.id()).put("value", value).put("time", System.currentTimeMillis());
            reading(new Client.Profile("Simulador", user.name(), user.roles(), user.farms(), user.email()),
                lock(user, p.id()), row);
        }
    }

    private List<Entry> readings(Point point) {
        return entries.findByPointIdAndKindOrderByOccurredDescIdDesc(point.id, "reading");
    }

    private Entry insert(Point point, Entry parent, String kind, long time, ObjectNode body) {
        var id = identifier(body.path("id").asText());
        if (entries.existsById(id)) throw new ResponseStatusException(CONFLICT, "Registro original inalterable");
        var entry = new Entry(id, kind, point, parent, time, body.toString());
        entityManager.persist(entry);
        return entry;
    }

    private Entry entry(String id, String kind, Point point) {
        return entries.findById(id).filter(row -> row.kind.equals(kind) && row.point.id.equals(point.id))
            .orElseThrow(() -> missing("Registro inexistente en este punto"));
    }

    private Point lock(Client.Profile user, String id) {
        var p = points.lock(id).orElseThrow(() -> missing("Punto inexistente"));
        user.requireFarm(p.barn.farm.id);
        return p;
    }

    private ObjectNode body(Entry row) {
        try { return (ObjectNode) json.readTree(row.body); }
        catch (java.io.IOException ex) { throw new IllegalStateException("Registro inválido en la base", ex); }
    }

    private static long captureTime(JsonNode row, String field) {
        var timestamp = row.path(field);
        var value = timestamp.asLong();
        if (!timestamp.isIntegralNumber() || value <= 0 || value > System.currentTimeMillis() + 300_000) {
            throw new IllegalArgumentException("Fecha inválida");
        }
        return value;
    }

    private static void verifyLocation(JsonNode node, long readingTime) {
        if (node.isMissingNode() || node.isNull()) return;
        checkNumber(node, "latitude", -90, 90);
        checkNumber(node, "longitude", -180, 180);
        checkNumber(node, "accuracy", 0, Double.MAX_VALUE);
        if (captureTime(node, "capturedAt") > readingTime) {
            throw new IllegalArgumentException("Ubicación posterior a la medición");
        }
    }

    private static void checkNumber(JsonNode node, String field, double min, double max) {
        var number = node.path(field);
        if (!number.isNumber() || !Double.isFinite(number.asDouble())
                || number.asDouble() < min || number.asDouble() > max) {
            throw new IllegalArgumentException("Coordenadas inválidas");
        }
    }

    private static String identifier(String id) {
        if (id == null || !id.matches("[A-Za-z0-9_-]{1,100}")) {
            throw new IllegalArgumentException("Identificador inválido");
        }
        return id;
    }

    private static void checkText(JsonNode row, String field) {
        if (!row.path(field).isTextual()) throw new IllegalArgumentException("Se requiere texto");
        var text = row.path(field).asText("").strip();
        if (text.length() < 5 || text.length() > 1000) throw new IllegalArgumentException("Descripción inválida");
        ((ObjectNode) row).put(field, text);
    }

    private static ResponseStatusException missing(String message) {
        return new ResponseStatusException(NOT_FOUND, message);
    }

    private static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
