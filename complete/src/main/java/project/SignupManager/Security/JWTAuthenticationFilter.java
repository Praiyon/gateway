package project.SignupManager.Security;

import tools.jackson.databind.ObjectMapper;
import project.SignupManager.Entity.ApplicationUser;
import io.jsonwebtoken.Jwts;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import javax.crypto.SecretKey;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;


public class JWTAuthenticationFilter extends UsernamePasswordAuthenticationFilter {
     private AuthenticationManager authenticationManager;
     private final SecretKey key;

     public JWTAuthenticationFilter(AuthenticationManager authenticationManager, SecretKey key) {
          this.authenticationManager = authenticationManager;
          this.key = key;
     }

     @Override
     public Authentication attemptAuthentication(HttpServletRequest req,
                                                 HttpServletResponse res) throws AuthenticationException {
          try {
               ApplicationUser creds = new ObjectMapper()
                       .readValue(req.getInputStream(), ApplicationUser.class);

               return authenticationManager.authenticate(
                       new UsernamePasswordAuthenticationToken(
                               creds.getUsername(),
                               creds.getPassword(),
                               new ArrayList<>())
               );
          } catch (IOException e) {
               throw new RuntimeException(e);
          }
     }

     @Override
     protected void successfulAuthentication(HttpServletRequest req,
                                             HttpServletResponse res,
                                             FilterChain chain,
                                             Authentication auth) throws IOException, ServletException {

          String token = Jwts.builder()
                  .subject(((User) auth.getPrincipal()).getUsername())
                  .expiration(new Date(System.currentTimeMillis() + SecurityConstants.EXPIRATION_TIME))
                  .signWith(key, Jwts.SIG.HS512)
                  .compact();
          res.addHeader(SecurityConstants.HEADER_STRING, SecurityConstants.TOKEN_PREFIX + token);
     }
}