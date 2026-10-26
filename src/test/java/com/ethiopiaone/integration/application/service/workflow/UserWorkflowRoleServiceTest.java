package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.UserWorkflowRoleRepository;
import com.ethiopiaone.integration.domain.exception.DuplicateUserRoleException;
import com.ethiopiaone.integration.domain.exception.UserManagementValidationException;
import com.ethiopiaone.integration.domain.exception.UserNotFoundException;
import com.ethiopiaone.integration.domain.model.UserWorkflowRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The admin user management contract.
 *
 * <p>Two things are load bearing here. First, every row of a user carries that
 * user's password hash and the column is NOT NULL, so a new row can never be
 * written without one - a brand new user needs a password, an existing user
 * reuses the hash already on their rows. Second, the (username,
 * workflow_role) pair is unique, so a repeated assignment is a conflict
 * rather than a second row.</p>
 */
class UserWorkflowRoleServiceTest {

    private UserWorkflowRoleRepository repository;
    private PasswordEncoder passwordEncoder;
    private UserWorkflowRoleService service;

    @BeforeEach
    void setUp() {
        repository = mock(UserWorkflowRoleRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.encode(anyString())).thenAnswer(inv -> "hashed:" + inv.getArgument(0));
        service = new UserWorkflowRoleService(repository, passwordEncoder);
    }

    private static UserWorkflowRole row(String username, String role, String displayName,
                                        String email, String hash) {
        return UserWorkflowRole.builder()
                .id(java.util.UUID.randomUUID())
                .username(username)
                .workflowRole(role)
                .displayName(displayName)
                .email(email)
                .passwordHash(hash)
                .active(true)
                .build();
    }

    @Test
    void creatingANewUserWithoutAPasswordIsRejected() {
        when(repository.findByUsername("newuser")).thenReturn(List.of());

        assertThatThrownBy(() -> service.assign("newuser", "REVIEWER", null, null, null))
                .isInstanceOf(UserManagementValidationException.class)
                .hasMessageContaining("password is required");

        verify(repository, never()).save(any());
    }

    @Test
    void creatingAUserStoresAHashedPassword() {
        when(repository.findByUsername("newuser")).thenReturn(List.of());

        service.assign("newuser", "REVIEWER", "New User", "new@example.gov.et", "secret123");

        ArgumentCaptor<UserWorkflowRole> captor = ArgumentCaptor.forClass(UserWorkflowRole.class);
        verify(repository).save(captor.capture());
        UserWorkflowRole saved = captor.getValue();

        assertThat(saved.getPasswordHash()).isEqualTo("hashed:secret123");
        assertThat(saved.getPasswordHash()).isNotEqualTo("secret123");
        assertThat(saved.getUsername()).isEqualTo("newuser");
        assertThat(saved.getDisplayName()).isEqualTo("New User");
        assertThat(saved.getEmail()).isEqualTo("new@example.gov.et");
        assertThat(saved.isActive()).isTrue();
    }

    @Test
    void addingARoleToAnExistingUserReusesTheirHash() {
        when(repository.findByUsername("reviewer"))
                .thenReturn(List.of(row("reviewer", "REVIEWER", "Reviewer", "r@example.gov.et", "hashed:old")));

        service.assign("reviewer", "SUPERVISOR", null, null, null);

        ArgumentCaptor<UserWorkflowRole> captor = ArgumentCaptor.forClass(UserWorkflowRole.class);
        verify(repository).save(captor.capture());
        UserWorkflowRole saved = captor.getValue();

        assertThat(saved.getWorkflowRole()).isEqualTo("SUPERVISOR");
        assertThat(saved.getPasswordHash()).isEqualTo("hashed:old");
        // The identity details are inherited from the row that already exists.
        assertThat(saved.getDisplayName()).isEqualTo("Reviewer");
        assertThat(saved.getEmail()).isEqualTo("r@example.gov.et");
        // No password was supplied, so no password update is issued.
        verify(repository, never()).updatePasswordHashByUsername(anyString(), anyString());
    }

    @Test
    void assigningTheSameRoleTwiceIsRejected() {
        when(repository.findByUsername("reviewer"))
                .thenReturn(List.of(row("reviewer", "REVIEWER", "Reviewer", "r@example.gov.et", "hashed:old")));

        assertThatThrownBy(() -> service.assign("reviewer", "reviewer", null, null, null))
                .isInstanceOf(DuplicateUserRoleException.class)
                .hasMessageContaining("already holds the role");

        verify(repository, never()).save(any());
    }

    @Test
    void theRoleIsStoredUpperCased() {
        when(repository.findByUsername("reviewer")).thenReturn(List.of());

        service.assign("reviewer", "payment_officer", null, null, "secret123");

        ArgumentCaptor<UserWorkflowRole> captor = ArgumentCaptor.forClass(UserWorkflowRole.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getWorkflowRole()).isEqualTo("PAYMENT_OFFICER");
    }

    @Test
    void supplyingAPasswordWhileAddingARoleRehashesEveryRowOfTheUser() {
        when(repository.findByUsername("reviewer"))
                .thenReturn(List.of(row("reviewer", "REVIEWER", "Reviewer", "r@example.gov.et", "hashed:old")));

        service.assign("reviewer", "SUPERVISOR", null, null, "newsecret");

        verify(repository).updatePasswordHashByUsername("reviewer", "hashed:newsecret");
    }

    @Test
    void updatingTheProfileWritesEveryRowOfTheUser() {
        List<UserWorkflowRole> rows = new ArrayList<>(List.of(
                row("reviewer", "REVIEWER", "Reviewer", "r@example.gov.et", "hashed:old"),
                row("reviewer", "SUPERVISOR", "Reviewer", "r@example.gov.et", "hashed:old")));
        when(repository.findByUsername("reviewer")).thenReturn(rows);
        when(repository.save(any(UserWorkflowRole.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        List<UserWorkflowRole> updated = service.updateProfile("reviewer", "Chief Reviewer", "chief@example.gov.et");

        assertThat(updated).hasSize(2);
        assertThat(updated).allSatisfy(u -> {
            assertThat(u.getDisplayName()).isEqualTo("Chief Reviewer");
            assertThat(u.getEmail()).isEqualTo("chief@example.gov.et");
            // The hash and the role of each row are carried through untouched.
            assertThat(u.getPasswordHash()).isEqualTo("hashed:old");
        });
        assertThat(updated).extracting(UserWorkflowRole::getWorkflowRole)
                .containsExactlyInAnyOrder("REVIEWER", "SUPERVISOR");
    }

    @Test
    void updatingTheProfileOfAnUnknownUserIsRejected() {
        when(repository.findByUsername("ghost")).thenReturn(List.of());

        assertThatThrownBy(() -> service.updateProfile("ghost", "Ghost", null))
                .isInstanceOf(UserNotFoundException.class)
                .hasMessageContaining("ghost");

        verify(repository, never()).save(any());
    }
}
