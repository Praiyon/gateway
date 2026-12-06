package project.SignupManager.Manager;

import project.SignupManager.DAO.UserStore;
import project.SignupManager.Entity.ApplicationUser;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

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
}
