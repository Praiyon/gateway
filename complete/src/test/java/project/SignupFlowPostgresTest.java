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

import javax.crypto.SecretKey;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs sign-up, login and JWT verification over HTTP against a real PostgreSQL (needs Docker).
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
     void signUpLogInAndCallProtectedEndpoint() throws Exception {
          String credentials = "{\"username\":\"alice\",\"password\":\"s3cret\",\"email\":\"alice@example.com\"}";

          assertThat(post("/sign-up/user", credentials).statusCode()).isEqualTo(200);
          assertThat(userStore.findByUsername("alice").orElseThrow().isEnabled()).isTrue();
          assertThat(userStore.findByUsername("alice").orElseThrow().getPassword()).startsWith("$2");

          // duplicate usernames are rejected
          assertThat(post("/sign-up/user", credentials).statusCode()).isEqualTo(400);

          // login needs the right password for an existing user
          assertThat(post("/login", "{\"username\":\"alice\",\"password\":\"wrong\"}").statusCode()).isEqualTo(401);
          assertThat(post("/login", "{\"username\":\"nobody\",\"password\":\"s3cret\"}").statusCode()).isEqualTo(401);
          HttpResponse<String> login = post("/login", credentials);
          assertThat(login.statusCode()).isEqualTo(200);
          String bearer = login.headers().firstValue("Authorization").orElseThrow();
          assertThat(login.body()).isEqualTo("{\"token\":\"" + bearer.substring("Bearer ".length()) + "\"}");

          SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
          assertThat(Jwts.parser().verifyWith(key).build().parseSignedClaims(bearer.substring("Bearer ".length()))
                  .getPayload().getSubject()).isEqualTo("alice");
          String expired = "Bearer " + Jwts.builder().subject("alice").expiration(new Date(0))
                  .signWith(key, Jwts.SIG.HS512).compact();

          // no handler is mapped here: 403 means rejected by security, 404 means the JWT was accepted
          assertThat(get("/protected", null).statusCode()).isEqualTo(403);
          assertThat(get("/protected", expired).statusCode()).isEqualTo(403);
          assertThat(get("/protected", "Bearer not-a-token").statusCode()).isEqualTo(403);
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
