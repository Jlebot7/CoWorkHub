package com.coworkhub.persistence.repository;

import com.coworkhub.persistence.entity.UserAccount;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    boolean existsByUsernameIgnoreCase(String username);

    @EntityGraph(attributePaths = "member")
    Optional<UserAccount> findByUsernameIgnoreCase(String username);
}
