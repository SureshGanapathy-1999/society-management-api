package com.example.Society.Config;

import com.example.Society.Model.Role;
import com.example.Society.Model.User;
import com.example.Society.Repository.RoleRepository;
import com.example.Society.Repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("bootstrap-admin")
public class AdminBootstrap implements CommandLineRunner {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${BOOTSTRAP_ADMIN_USERNAME}")
    private String username;

    @Value("${BOOTSTRAP_ADMIN_EMAIL}")
    private String email;

    @Value("${BOOTSTRAP_ADMIN_PASSWORD}")
    private String password;

    public AdminBootstrap(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {

        // Ensure all application roles exist.
        for (RoleName roleName : RoleName.values()) {
            if (!roleRepository.existsByName(roleName)) {
                Role role = new Role();
                role.setName(roleName);
                roleRepository.save(role);
            }
        }

        // Never create another ADMIN if one already exists.
        if (userRepository.existsByRole_Name(RoleName.ADMIN)) {
            System.out.println("ADMIN already exists. Bootstrap skipped.");
            return;
        }

        if (userRepository.existsByUsername(username)) {
            throw new IllegalStateException(
                    "Bootstrap username already belongs to another account.");
        }

        if (userRepository.existsByEmail(email)) {
            throw new IllegalStateException(
                    "Bootstrap email already belongs to another account.");
        }

        Role adminRole = roleRepository.findByName(RoleName.ADMIN)
                .orElseThrow(() ->
                        new IllegalStateException("ADMIN role not found"));

        User admin = new User();
        admin.setUsername(username);
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode(password));
        admin.setRole(adminRole);
        admin.setActive(true);
        admin.setAccountLocked(false);
        admin.setCredentialsExpired(false);

        userRepository.save(admin);

        System.out.println("Initial ADMIN account created successfully.");
    }
}