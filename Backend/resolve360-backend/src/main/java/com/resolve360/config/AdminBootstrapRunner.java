package com.resolve360.config;

import com.resolve360.model.User;
import com.resolve360.repository.ProfileRepository;
import com.resolve360.security.SupabaseAuthClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Provisions the initial ADMIN user in Supabase Auth and public.profiles/public.users
 * when bootstrap credentials and SUPABASE_SERVICE_ROLE_KEY are configured.
 */
@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final ProfileRepository profileRepository;
    private final SupabaseAuthClient supabaseAuthClient;
    private final String name;
    private final String email;
    private final String password;
    private final String phone;

    public AdminBootstrapRunner(
            ProfileRepository profileRepository,
            SupabaseAuthClient supabaseAuthClient,
            @Value("${app.security.bootstrap-admin.name:System Admin}") String name,
            @Value("${app.security.bootstrap-admin.email:}") String email,
            @Value("${app.security.bootstrap-admin.password:}") String password,
            @Value("${app.security.bootstrap-admin.phone:}") String phone
    ) {
        this.profileRepository = profileRepository;
        this.supabaseAuthClient = supabaseAuthClient;
        this.name = name;
        this.email = email;
        this.password = password;
        this.phone = phone;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(email) || !StringUtils.hasText(password)) {
            return;
        }

        if (profileRepository.existsByRole(User.Role.ADMIN)
                || profileRepository.existsByEmail(email.trim().toLowerCase())) {
            return;
        }

        if (!supabaseAuthClient.isAdminProvisioningConfigured()) {
            log.warn("Skipping initial Supabase ADMIN bootstrap: SUPABASE_SERVICE_ROLE_KEY is not configured.");
            return;
        }

        try {
            User admin = supabaseAuthClient.createAdminProvisionedUser(
                    name,
                    email,
                    password,
                    phone,
                    User.Role.ADMIN
            );
            log.info("Provisioned initial Supabase ADMIN user for {}", admin.getEmail());
        } catch (Exception ex) {
            log.warn("Initial Supabase ADMIN bootstrap skipped: {}", ex.getMessage());
        }
    }
}
