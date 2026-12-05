package project.SignupManager.Manager;

import project.SignupManager.DAO.UserStore;
import project.SignupManager.Entity.ApplicationUser;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

public class UserRepositoryManager {
     private UserStore userStore;
     private BCryptPasswordEncoder bCryptPasswordEncoder;

     public UserRepositoryManager(UserStore userStore, BCryptPasswordEncoder bCryptPasswordEncoder){
          this.userStore = userStore;
          this.bCryptPasswordEncoder = bCryptPasswordEncoder;
     }

     // Accounts are usable immediately: there is no email confirmation step.
     // Returns false, storing nothing, if the username is already taken.
     public boolean createUser(ApplicationUser user){
          user.setPassword(bCryptPasswordEncoder.encode(user.getPassword()));
          user.setEnabled(true);
          return userStore.create(user);
     }

     // The user with this username, if the password is right and the account is enabled.
     public Optional<ApplicationUser> authenticate(String username, String password){
          if (username == null || password == null) {
               return Optional.empty();
          }
          return userStore.findByUsername(username)
                  .filter(ApplicationUser::isEnabled)
                  .filter(user -> bCryptPasswordEncoder.matches(password, user.getPassword()));
     }
}
