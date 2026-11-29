package project.SignupManager.DAO.Jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import project.SignupManager.Entity.ApplicationUser;

/** Row of the application_user table. Never leaves this package. */
@Entity
@Table(name = "application_user")
class JpaUserEntity {
     @Id
     @GeneratedValue(strategy = GenerationType.IDENTITY)
     private long id;

     // The unique constraint is what makes JpaUserStore.create atomic.
     @Column(unique = true)
     private String username;
     private String password;
     private String email;
     private boolean enabled;

     protected JpaUserEntity() {
     }

     JpaUserEntity(ApplicationUser user) {
          this.username = user.getUsername();
          this.password = user.getPassword();
          this.email = user.getEmail();
          this.enabled = user.isEnabled();
     }

     ApplicationUser toUser() {
          ApplicationUser user = new ApplicationUser();
          user.setUsername(username);
          user.setPassword(password);
          user.setEmail(email);
          user.setEnabled(enabled);
          return user;
     }
}
