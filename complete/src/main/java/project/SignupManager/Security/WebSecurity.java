package project.SignupManager.Security;

import io.jsonwebtoken.security.Keys;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

import static project.SignupManager.Security.SecurityConstants.*;

@Configuration
@EnableWebSecurity
public class WebSecurity {

     // The UserDetailsService and BCryptPasswordEncoder beans are picked up
     // automatically by the global AuthenticationManager.
     @Bean
     SecurityFilterChain securityFilterChain(HttpSecurity http,
                                             AuthenticationConfiguration authenticationConfiguration,
                                             @Value("${jwt.secret}") String jwtSecret) throws Exception {
          AuthenticationManager authenticationManager = authenticationConfiguration.getAuthenticationManager();
          SecretKey jwtKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));

          http.cors(Customizer.withDefaults())
                  .csrf(csrf -> csrf.disable())
                  .authorizeHttpRequests(auth -> auth
                          // let error responses (400, 404, ...) through instead of masking them as 403
                          .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                          .requestMatchers(HttpMethod.GET, CUSTOMER_URL, CONFIRM, GREETING).permitAll()
                          .requestMatchers(HttpMethod.POST, SIGN_UP_URL).permitAll()
                          .anyRequest().authenticated())
                  .addFilter(new JWTAuthenticationFilter(authenticationManager, jwtKey))
                  .addFilter(new JWTAuthorizationFilter(authenticationManager, jwtKey))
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
