package project.SignupManager.Configuration;

import project.SignupManager.DAO.UserStore;
import project.SignupManager.Manager.UserRepositoryManager;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@org.springframework.context.annotation.Configuration

public class Configuration {
     @Bean
     public BCryptPasswordEncoder bCryptPasswordEncoder() {
          return new BCryptPasswordEncoder();
     }

     @Bean
     public UserRepositoryManager userRepositoryManager(UserStore userStore, BCryptPasswordEncoder bCryptPasswordEncoder){
          return new UserRepositoryManager(userStore, bCryptPasswordEncoder);
     }
}
