package com.ethnicretail.config;

import com.ethnicretail.auth.User;
import com.ethnicretail.auth.UserRepository;
import com.ethnicretail.security.UserRole;
import com.ethnicretail.store.Store;
import com.ethnicretail.store.StoreRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Creates the initial store owner user ONLY when no users exist in the database
 * and bootstrap credentials are supplied via environment variables.
 */
@Component
@Order(1)
public class BootstrapInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapInitializer.class);

    private final UserRepository userRepository;
    private final StoreRepository storeRepository;
    private final PasswordEncoder passwordEncoder;
    private final String ownerUsername;
    private final String ownerPassword;
    private final String ownerFullName;

    public BootstrapInitializer(
            UserRepository userRepository,
            StoreRepository storeRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.bootstrap.owner-username:}") String ownerUsername,
            @Value("${app.bootstrap.owner-password:}") String ownerPassword,
            @Value("${app.bootstrap.owner-fullname:Store Owner}") String ownerFullName
    ) {
        this.userRepository = userRepository;
        this.storeRepository = storeRepository;
        this.passwordEncoder = passwordEncoder;
        this.ownerUsername = ownerUsername;
        this.ownerPassword = ownerPassword;
        this.ownerFullName = ownerFullName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }
        if (ownerUsername == null || ownerUsername.isBlank() || ownerPassword == null || ownerPassword.isBlank()) {
            log.info("No users found and BOOTSTRAP_OWNER_USERNAME/PASSWORD not set; skipping automatic owner creation.");
            return;
        }

        Store store = storeRepository.findFirstByActiveTrueOrderByCreatedAtAsc()
                .orElseThrow(() -> new IllegalStateException("Default store missing from database"));

        OffsetDateTime now = OffsetDateTime.now();
        User owner = new User();
        owner.setId(UUID.randomUUID());
        owner.setStoreId(store.getId());
        owner.setUsername(ownerUsername.trim().toLowerCase());
        owner.setFullName(ownerFullName);
        owner.setPasswordHash(passwordEncoder.encode(ownerPassword));
        owner.setRole(UserRole.OWNER);
        owner.setActive(true);
        owner.setCreatedAt(now);
        owner.setUpdatedAt(now);
        userRepository.save(owner);
        log.info("Bootstrapped initial OWNER account '{}' for store {}", owner.getUsername(), store.getCode());
    }
}
