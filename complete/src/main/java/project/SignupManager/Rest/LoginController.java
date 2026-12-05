package project.SignupManager.Rest;

import io.jsonwebtoken.Jwts;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import project.SignupManager.Entity.ApplicationUser;
import project.SignupManager.Manager.UserRepositoryManager;
import project.SignupManager.Security.SecurityConstants;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.Map;

@RestController
public class LoginController {

     private final UserRepositoryManager userRepositoryManager;
     private final SecretKey jwtKey;

     public LoginController(UserRepositoryManager userRepositoryManager, SecretKey jwtKey) {
          this.userRepositoryManager = userRepositoryManager;
          this.jwtKey = jwtKey;
     }

     public record Credentials(String username, String password) {
     }

     // Returns a JWT for the user, both in the body and as a ready-to-use Authorization header.
     @PostMapping(SecurityConstants.LOGIN_URL)
     public ResponseEntity<Map<String, String>> login(@RequestBody Credentials credentials) {
          ApplicationUser user = userRepositoryManager
                  .authenticate(credentials.username(), credentials.password())
                  .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                          "Wrong username or password"));

          String token = Jwts.builder()
                  .subject(user.getUsername())
                  .expiration(Date.from(Instant.now().plus(SecurityConstants.TOKEN_LIFETIME)))
                  .signWith(jwtKey, Jwts.SIG.HS512)
                  .compact();
          return ResponseEntity.ok()
                  .header(HttpHeaders.AUTHORIZATION, SecurityConstants.TOKEN_PREFIX + token)
                  .body(Map.of("token", token));
     }
}
