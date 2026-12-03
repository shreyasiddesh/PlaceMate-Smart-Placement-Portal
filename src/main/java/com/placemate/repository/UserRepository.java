package com.placemate.repository;

import com.placemate.entity.User;
import com.placemate.entity.enums.UserRole;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data generates the implementation at startup from the method names
 * (e.g. findByEmailIgnoreCase becomes: SELECT ... WHERE lower(email) = lower(?)).
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<User> findByRole(UserRole role);
}
