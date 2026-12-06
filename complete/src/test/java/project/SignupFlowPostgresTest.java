package project;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import project.SignupManager.DAO.UserStore;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs sign-up and JWT verification over HTTP against a real PostgreSQL (needs Docker).
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SignupFlowPostgresTest {

     @Container
     @ServiceConnection
     static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

     @Value("${local.server.port}")
     int port;

     @Value("${jwt.secret}")
     String jwtSecret;

     @Autowired
     UserStore userStore;

     private final HttpClient client = HttpClient.newHttpClient();

     @Test
     void signUpAndCallProtectedEndpoint() throws Exception {
          String credentials = "{\"username\":\"alice\",\"password\":\"s3cret\",\"email\":\"alice@example.com\"}";

          assertThat(post("/sign-up/user", credentials).statusCode()).isEqualTo(200);
          assertThat(userStore.findByUsername("alice").orElseThrow().isEnabled()).isTrue();
          assertThat(userStore.findByUsername("alice").orElseThrow().getPassword()).startsWith("$2");

          // duplicate usernames are rejected, and there is no login endpoint
          assertThat(post("/sign-up/user", credentials).statusCode()).isEqualTo(400);
          assertThat(post("/login", credentials).statusCode()).isEqualTo(403);

          // the service no longer issues tokens, but still accepts ones signed with jwt.secret
          String bearer = "Bearer " + Jwts.builder().subject("alice")
                  .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS512)
                  .compact();

          // no handler is mapped here: 403 means rejected by security, 404 means the JWT was accepted
          assertThat(get("/protected", null).statusCode()).isEqualTo(403);
          assertThat(get("/protected", bearer).statusCode()).isEqualTo(404);
     }

     @Test
     void healthCheckIsPublicAndTheOnlyActuatorEndpoint() throws Exception {
          HttpResponse<String> health = get("/actuator/health", null);
          assertThat(health.statusCode()).isEqualTo(200);
          // overall status only: no per-component details for anonymous callers
          assertThat(health.body()).contains("\"status\":\"UP\"").doesNotContain("components", "details");

          assertThat(get("/actuator/env", null).statusCode()).isEqualTo(403);
          assertThat(get("/actuator/health/db", null).statusCode()).isEqualTo(403);
     }

     private HttpResponse<String> post(String path, String json) throws Exception {
          return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                  .header("Content-Type", "application/json")
                  .POST(HttpRequest.BodyPublishers.ofString(json)).build(), HttpResponse.BodyHandlers.ofString());
     }

     private HttpResponse<String> get(String path, String bearer) throws Exception {
          HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
          if (bearer != null) {
               request.header("Authorization", bearer);
          }
          return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
     }
}
