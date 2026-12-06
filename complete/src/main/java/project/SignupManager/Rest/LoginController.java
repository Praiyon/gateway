package project.SignupManager.Rest;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import project.SignupManager.Entity.ApplicationUser;
import project.SignupManager.Manager.UserRepositoryManager;

import java.util.Date;
import java.util.Map;

import static project.SignupManager.Security.SecurityConstants.LOGIN_URL;

@RestController
public class LoginController {

     @Value("${jwt.secret}")
     private String jwtSecret;
     private final UserRepositoryManager userRepositoryManager;

     public LoginController(UserRepositoryManager userRepositoryManager) {
          this.userRepositoryManager = userRepositoryManager;
     }

     // Returns a JWT, valid for 10 days, for the right username and password.
     @PostMapping(LOGIN_URL)
     public Map<String, String> login(@RequestBody ApplicationUser user) {
          if (!userRepositoryManager.passwordMatches(user.getUsername(), user.getPassword())) {
               throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong username or password");
          }
          return Map.of("token", Jwts.builder().subject(user.getUsername())
                  .expiration(new Date(System.currentTimeMillis() + 10 * 86_400_000L))
                  .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes())).compact());
     }
}
