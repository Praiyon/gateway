package project.SignupManager.Rest;

import project.SignupManager.Entity.ApplicationUser;
import project.SignupManager.Manager.UserRepositoryManager;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/sign-up")
public class UserController {

     private UserRepositoryManager userRepositoryManager;

     public UserController(UserRepositoryManager userRepositoryManager) {
          this.userRepositoryManager = userRepositoryManager;
     }

     @PostMapping("/user")
     public ApplicationUser signUp(@RequestBody ApplicationUser user) throws Exception {
          if (!userRepositoryManager.createUser(user)) {
               throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username: " +
                       user.getUsername() + " already exists");
          }
          return user;
     }

}
