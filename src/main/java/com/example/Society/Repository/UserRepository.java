package com.example.Society.Repository;

import com.example.Society.Config.RoleName;
import com.example.Society.Model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByUsername(String username);
    boolean existsByEmail(String email);

    boolean existsByRole_Name(RoleName roleName);

    Optional<User> findByUsername(String username);
}
