package project.SignupManager.Security;

import java.time.Duration;

public class SecurityConstants {
     public static final String TOKEN_PREFIX = "Bearer ";
     public static final String HEADER_STRING = "Authorization";
     public static final Duration TOKEN_LIFETIME = Duration.ofDays(10);
     public static final String LOGIN_URL = "/login";
     public static final String SIGN_UP_URL = "/sign-up/user";
     public static final String CUSTOMER_URL = "/customer";
     public static final String GREETING = "/greeting";
     public static final String HEALTH_URL = "/actuator/health";
}
