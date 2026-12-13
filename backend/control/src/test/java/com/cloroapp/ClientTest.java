package com.cloroapp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

class ClientTest {
    @Test void preservesIdentityMessageOnUnauthorizedLogin() throws Exception {
        // Una conexión HTTP real detecta la pérdida del cuerpo de un 401 en el transporte.
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/login", exchange -> {
            try (exchange) {
                exchange.getRequestBody().readAllBytes();
                var body = """
                    {"error":"Correo o contraseña incorrectos"}
                    """.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(401, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        try {
            var client = new Client("http://127.0.0.1:" + server.getAddress().getPort());
            var payload = new ObjectMapper().createObjectNode();
            var error = assertThrows(ResponseStatusException.class,
                () -> client.account(HttpMethod.POST, "/login", null, payload));
            assertEquals(401, error.getStatusCode().value());
            assertEquals("Correo o contraseña incorrectos", error.getReason());
        } finally {
            server.stop(0);
        }
    }
}
