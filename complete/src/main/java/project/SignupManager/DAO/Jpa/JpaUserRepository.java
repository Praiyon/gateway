package project.SignupManager.DAO.Jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

interface JpaUserRepository extends JpaRepository<JpaUserEntity, Long> {
     Optional<JpaUserEntity> findByUsername(String username);

     boolean existsByUsername(String username);
}
