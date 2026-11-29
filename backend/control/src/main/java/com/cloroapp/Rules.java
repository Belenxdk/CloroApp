package com.cloroapp;

import com.fasterxml.jackson.databind.*;
import java.io.IOException;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class Rules {
    record Range(double criticalLow, double normalMin, double normalMax, double criticalHigh) {
        Range {
            if (!(0 <= criticalLow && criticalLow < normalMin && normalMin < normalMax
                    && normalMax < criticalHigh && Double.isFinite(criticalHigh))) {
                throw new IllegalArgumentException("Umbrales inválidos");
            }
        }

        String level(double value) {
            if (!Double.isFinite(value) || value < 0) throw new IllegalArgumentException("Cloro inválido");
            if (value < criticalLow || value > criticalHigh) return "CRITICAL";
            return value < normalMin || value > normalMax ? "WARNING" : "NORMAL";
        }

        String direction(double value) {
            if (value < normalMin) return "Cloro insuficiente";
            return value > normalMax ? "Cloro excesivo" : "Dentro de rango";
        }

        String limits() { return criticalLow + "/" + normalMin + "/" + normalMax + "/" + criticalHigh; }
    }

    final JsonNode config;
    final int staleMinutes;
    private final ObjectMapper mapper;
    private final Range defaults;

    Rules(ObjectMapper mapper, @Value("${cloro.rules-file}") String file) throws IOException {
        this.mapper = mapper;
        var source = file.isBlank()
            ? mapper.readTree("{\"criticalLow\":2,\"normalMin\":3,\"normalMax\":5,\"criticalHigh\":6,\"pointRanges\":{},\"staleMinutes\":15}")
            : mapper.readTree(Path.of(file).toFile());
        var publicConfig = mapper.createObjectNode();
        for (var key : java.util.List.of("criticalLow", "normalMin", "normalMax", "criticalHigh", "pointRanges")) {
            if (source.has(key)) publicConfig.set(key, source.get(key));
        }
        defaults = read(publicConfig);
        config = publicConfig;
        staleMinutes = source.path("staleMinutes").asInt(15);
        if (staleMinutes < 1) throw new IllegalArgumentException("Vigencia inválida");
        config.path("pointRanges").forEach(this::read);
        publicConfig.put("staleMinutes", staleMinutes);
    }

    Range range(String point) {
        var node = config.path("pointRanges").path(point);
        return node.isMissingNode() ? defaults : read(node);
    }

    private Range read(JsonNode node) {
        return mapper.convertValue(node, Range.class);
    }
}
