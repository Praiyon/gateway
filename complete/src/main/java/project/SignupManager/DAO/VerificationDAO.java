package project.SignupManager.DAO;

import org.springframework.stereotype.Repository;
import project.SignupManager.Entity.VerificationToken;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory verification token store. Nothing is persisted: all tokens are lost when the application stops.
 */
@Repository
public class VerificationDAO {
     private final Map<Long, VerificationToken> tokens = new ConcurrentHashMap<>();
     private final AtomicLong nextId = new AtomicLong(1);

     public VerificationToken findByToken(String token) {
          return tokens.values().stream()
                  .filter(verificationToken -> token != null && token.equals(verificationToken.getToken()))
                  .findFirst()
                  .orElse(null);
     }

     public VerificationToken save(VerificationToken verificationToken) {
          if (verificationToken.getId() == null) {
               verificationToken.setId(nextId.getAndIncrement());
          }
          tokens.put(verificationToken.getId(), verificationToken);
          return verificationToken;
     }

     public void delete(VerificationToken verificationToken) {
          if (verificationToken.getId() != null) {
               tokens.remove(verificationToken.getId());
          }
     }

     public long count() {
          return tokens.size();
     }
}
