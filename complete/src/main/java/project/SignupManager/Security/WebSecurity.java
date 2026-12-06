package project.SignupManager.Security;

import io.jsonwebtoken.security.Keys;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

import static project.SignupManager.Security.SecurityConstants.*;

@Configuration
@EnableWebSecurity
public class WebSecurity {

     // There is no login endpoint: this service does not issue JWTs, it only verifies
     // ones signed with jwt.secret.
     @Bean
     SecurityFilterChain securityFilterChain(HttpSecurity http,
                                             @Value("${jwt.secret}") String jwtSecret) throws Exception {
          SecretKey jwtKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));

          http.cors(Customizer.withDefaults())
                  .csrf(csrf -> csrf.disable())
                  .authorizeHttpRequests(auth -> auth
                          // let error responses (400, 404, ...) through instead of masking them as 403
                          .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                          .requestMatchers(HttpMethod.GET, CUSTOMER_URL, GREETING, HEALTH_URL).permitAll()
                          .requestMatchers(HttpMethod.POST, SIGN_UP_URL).permitAll()
                          .anyRequest().authenticated())
                  .addFilterBefore(new JWTAuthorizationFilter(jwtKey), UsernamePasswordAuthenticationFilter.class)
                  // this disables session creation on Spring Security
                  .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
          return http.build();
     }

     @Bean
     CorsConfigurationSource corsConfigurationSource() {
          final UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
          source.registerCorsConfiguration("/**", new CorsConfiguration().applyPermitDefaultValues());
          return source;
     }
}
