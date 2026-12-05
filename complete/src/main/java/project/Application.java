package project;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

// Login is handled by LoginController, so do not let Spring Boot create its default "user" account.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class Application {



    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
