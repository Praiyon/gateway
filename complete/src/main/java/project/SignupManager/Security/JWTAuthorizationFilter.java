package project.SignupManager.Security;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import javax.crypto.SecretKey;
import java.io.IOException;
import java.util.ArrayList;

public class JWTAuthorizationFilter extends OncePerRequestFilter {

     private final SecretKey key;

     public JWTAuthorizationFilter(SecretKey key) {
          this.key = key;
     }

     @Override
     protected void doFilterInternal(HttpServletRequest req,
                                     HttpServletResponse res,
                                     FilterChain chain) throws IOException, ServletException {
          String header = req.getHeader(SecurityConstants.HEADER_STRING);

          if (header == null || !header.startsWith(SecurityConstants.TOKEN_PREFIX)) {
               chain.doFilter(req, res);
               return;
          }

          try {
               SecurityContextHolder.getContext().setAuthentication(getAuthentication(req));
          } catch (JwtException e) {
               // expired, malformed or wrongly signed: carry on unauthenticated
          }
          chain.doFilter(req, res);
     }

     private UsernamePasswordAuthenticationToken getAuthentication(HttpServletRequest request) {
          String token = request.getHeader(SecurityConstants.HEADER_STRING);
          if (token != null) {
               // parse the token.
               String user = Jwts.parser()
                       .verifyWith(key)
                       .build()
                       .parseSignedClaims(token.replace(SecurityConstants.TOKEN_PREFIX, ""))
                       .getPayload()
                       .getSubject();

               if (user != null) {
                    return new UsernamePasswordAuthenticationToken(user, null, new ArrayList<>());
               }
               return null;
          }
          return null;
     }
}