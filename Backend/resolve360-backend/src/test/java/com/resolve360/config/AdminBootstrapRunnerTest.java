package com.resolve360.config;

import com.resolve360.model.User;
import com.resolve360.repository.ProfileRepository;
import com.resolve360.security.SupabaseAuthClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminBootstrapRunnerTest {

    @Test
    void provisionsInitialAdminViaSupabaseAuthWhenConfiguredAndNoAdminExists() {
        ProfileRepository profileRepository = mock(ProfileRepository.class);
        SupabaseAuthClient supabaseAuthClient = mock(SupabaseAuthClient.class);

        when(profileRepository.existsByRole(User.Role.ADMIN)).thenReturn(false);
        when(profileRepository.existsByEmail("admin@example.com")).thenReturn(false);
        when(supabaseAuthClient.isAdminProvisioningConfigured()).thenReturn(true);

        User created = new User();
        created.setId(1L);
        created.setAuthUserId(UUID.randomUUID());
        created.setEmail("admin@example.com");
        created.setRole(User.Role.ADMIN);
        when(supabaseAuthClient.createAdminProvisionedUser(
                "Admin User",
                "admin@example.com",
                "StrongPass123!",
                "9876543211",
                User.Role.ADMIN
        )).thenReturn(created);

        AdminBootstrapRunner runner = new AdminBootstrapRunner(
                profileRepository,
                supabaseAuthClient,
                "Admin User",
                "admin@example.com",
                "StrongPass123!",
                "9876543211"
        );

        runner.run(new DefaultApplicationArguments());

        verify(supabaseAuthClient).createAdminProvisionedUser(
                "Admin User",
                "admin@example.com",
                "StrongPass123!",
                "9876543211",
                User.Role.ADMIN
        );
    }

    @Test
    void skipsWhenAdminAlreadyExists() {
        ProfileRepository profileRepository = mock(ProfileRepository.class);
        SupabaseAuthClient supabaseAuthClient = mock(SupabaseAuthClient.class);
        when(profileRepository.existsByRole(User.Role.ADMIN)).thenReturn(true);

        AdminBootstrapRunner runner = new AdminBootstrapRunner(
                profileRepository,
                supabaseAuthClient,
                "Admin User",
                "admin@example.com",
                "StrongPass123!",
                "9876543211"
        );

        runner.run(new DefaultApplicationArguments());

        verify(supabaseAuthClient, never()).createAdminProvisionedUser(any(), any(), any(), any(), any());
    }

    @Test
    void skipsWhenServiceRoleKeyOrCredentialsMissing() {
        ProfileRepository profileRepository = mock(ProfileRepository.class);
        SupabaseAuthClient supabaseAuthClient = mock(SupabaseAuthClient.class);
        when(profileRepository.existsByRole(User.Role.ADMIN)).thenReturn(false);
        when(profileRepository.existsByEmail("admin@example.com")).thenReturn(false);
        when(supabaseAuthClient.isAdminProvisioningConfigured()).thenReturn(false);

        AdminBootstrapRunner runner = new AdminBootstrapRunner(
                profileRepository,
                supabaseAuthClient,
                "Admin User",
                "admin@example.com",
                "StrongPass123!",
                "9876543211"
        );

        runner.run(new DefaultApplicationArguments());

        verify(supabaseAuthClient, never()).createAdminProvisionedUser(any(), any(), any(), any(), any());
    }
}
