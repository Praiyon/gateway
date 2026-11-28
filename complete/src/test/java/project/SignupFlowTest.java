package project;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import project.SignupManager.DAO.UserDAO;
import project.SignupManager.DAO.VerificationDAO;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

/**
 * Runs the whole sign-up / confirm / login flow over HTTP against the in-memory stores.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SignupFlowTest {

     @MockitoBean
     JavaMailSenderImpl mailSender;

     @Value("${local.server.port}")
     int port;

     @Autowired
     UserDAO userDAO;

     @Autowired
     VerificationDAO verificationDAO;

     private final HttpClient client = HttpClient.newHttpClient();

     @Test
     void signUpConfirmLoginAndCallProtectedEndpoint() throws Exception {
          String credentials = "{\"username\":\"alice\",\"password\":\"s3cret\",\"email\":\"alice@example.com\"}";

          assertThat(post("/sign-up/user", credentials).statusCode()).isEqualTo(200);
          assertThat(userDAO.findByUsername("alice").isEnabled()).isFalse();
          assertThat(userDAO.findByUsername("alice").getPassword()).startsWith("$2");

          // duplicate usernames are rejected, unconfirmed users cannot log in
          assertThat(post("/sign-up/user", credentials).statusCode()).isEqualTo(400);
          assertThat(post("/login", credentials).statusCode()).isEqualTo(401);

          ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
          verify(mailSender).send(mail.capture());
          String token = mail.getValue().getText().replaceAll(".*token=", "");
          assertThat(get("/sign-up/token?token=" + token, null).statusCode()).isEqualTo(200);
          assertThat(userDAO.findByUsername("alice").isEnabled()).isTrue();
          assertThat(verificationDAO.count()).isZero();

          HttpResponse<String> login = post("/login", credentials);
          assertThat(login.statusCode()).isEqualTo(200);
          String bearer = login.headers().firstValue("Authorization").orElseThrow();
          assertThat(bearer).startsWith("Bearer ");

          // no handler is mapped here: 403 means rejected by security, 404 means the JWT was accepted
          assertThat(get("/protected", null).statusCode()).isEqualTo(403);
          assertThat(get("/protected", bearer).statusCode()).isEqualTo(404);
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
