package project.SignupManager.DAO;

import org.springframework.stereotype.Repository;
import project.SignupManager.Entity.ApplicationUser;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory user store. Nothing is persisted: all users are lost when the application stops.
 */
@Repository
public class UserDAO {
     private final Map<Long, ApplicationUser> users = new ConcurrentHashMap<>();
     private final AtomicLong nextId = new AtomicLong(1);

     public ApplicationUser findByUsername(String username) {
          return users.values().stream()
                  .filter(user -> username != null && username.equals(user.getUsername()))
                  .findFirst()
                  .orElse(null);
     }

     public ApplicationUser save(ApplicationUser user) {
          if (user.getId() == 0) {
               user.setId(nextId.getAndIncrement());
          }
          users.put(user.getId(), user);
          return user;
     }
}
