package com.cloroapp;

import java.net.http.HttpClient;
import java.time.Duration;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpMethod;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Component
class Client {
    record Profile(String id, String name, List<String> roles, List<String> farms, String email) {
        boolean supervisor() { return roles.contains("Supervisor"); }
        void requireWrite() {
            if (!supervisor() && !roles.contains("Operario")) forbidden();
        }
        void requireSupervisor() {
            if (!supervisor()) forbidden();
        }
        void requireFarm(String id) {
            if (!farms.contains(id)) forbidden();
        }
        private void forbidden() { throw new ResponseStatusException(FORBIDDEN, "Perfil sin permiso"); }
    }

    private final RestClient identity;

    Client(@Value("${cloro.identity-url}") String url) {
        // HttpURLConnection puede descartar el cuerpo de un 401 en un POST.
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(3));
        identity = RestClient.builder().requestFactory(factory).baseUrl(url).build();
    }

    Profile profile(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new ResponseStatusException(UNAUTHORIZED, "Se requiere una sesión");
        }
        try {
            return identity.get().uri("/session").header("Authorization", authorization)
                .retrieve().body(Profile.class);
        } catch (HttpClientErrorException.Unauthorized ex) {
            throw new ResponseStatusException(UNAUTHORIZED, "Sesión vencida o inválida");
        } catch (RestClientException ex) {
            throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Identidad no disponible");
        }
    }


    JsonNode account(HttpMethod method, String path, String authorization, JsonNode body) {
        try {
            var request = identity.method(method).uri(path);
            if (authorization != null) request.header("Authorization", authorization);
            if (body != null) request.body(body);
            return request.retrieve().body(JsonNode.class);
        } catch (HttpClientErrorException ex) {
            var problem = ex.getResponseBodyAs(JsonNode.class);
            String message = problem == null ? "Solicitud inválida" : problem.path("error").asText("Solicitud inválida");
            throw new ResponseStatusException(ex.getStatusCode(), message);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Identidad o recuperación no disponible");
        }
    }

    void logout(String authorization) {
        profile(authorization);
        try {
            identity.delete().uri("/session").header("Authorization", authorization).retrieve().toBodilessEntity();
        } catch (RestClientException ex) {
            throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Identidad no disponible");
        }
    }
}
