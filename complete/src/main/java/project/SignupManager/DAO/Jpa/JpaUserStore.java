package project.SignupManager.DAO.Jpa;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import project.SignupManager.DAO.UserStore;
import project.SignupManager.Entity.ApplicationUser;

import java.util.Optional;

/** UserStore backed by PostgreSQL through Spring Data JPA. */
@Repository
class JpaUserStore implements UserStore {

     private final JpaUserRepository repository;

     JpaUserStore(JpaUserRepository repository) {
          this.repository = repository;
     }

     @Override
     public Optional<ApplicationUser> findByUsername(String username) {
          return repository.findByUsername(username).map(JpaUserEntity::toUser);
     }

     @Override
     public boolean create(ApplicationUser user) {
          if (repository.existsByUsername(user.getUsername())) {
               return false;
          }
          try {
               repository.saveAndFlush(new JpaUserEntity(user));
               return true;
          } catch (DataIntegrityViolationException e) {
               // lost a race with a concurrent sign-up for the same username
               return false;
          }
     }
}
