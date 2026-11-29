package project.SignupManager.DAO;

import project.SignupManager.Entity.ApplicationUser;

import java.util.Optional;

/**
 * Storage for users, keyed by username. This is the only persistence API the rest of the
 * application uses, so changing database means writing another implementation of this
 * interface (see DAO.Jpa.JpaUserStore for the PostgreSQL one).
 */
public interface UserStore {

     Optional<ApplicationUser> findByUsername(String username);

     /**
      * Stores a new user. Must be atomic: of two concurrent calls with the same username,
      * exactly one succeeds.
      *
      * @return false if the username is already taken, in which case nothing is stored
      */
     boolean create(ApplicationUser user);
}
