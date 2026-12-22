package dev.stageflow.config;
import dev.stageflow.user.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
class AdminBootstrapTest {
    private final UserRepository users = mock(UserRepository.class);
    private final String hash = "$2a$12$" + "A".repeat(53); // test fixture, not a real password hash
    @Test void noRoleEscalationOfExistingAccount() {
        when(users.existsByEmailIgnoreCase("owner@example.com")).thenReturn(true);
        assertThatThrownBy(() -> new AdminBootstrap(users,"owner@example.com",hash,"Manar",false).run(null)).hasMessageContaining("refuses");
        verify(users,never()).save(any());
    }
    @Test void firstAdminOnlyAndVerified() {
        new AdminBootstrap(users,"OWNER@example.com",hash,"Manar",false).run(null);
        ArgumentCaptor<User> user = ArgumentCaptor.forClass(User.class);
        verify(users).save(user.capture());
        assertThat(user.getValue().getFullName()).isEqualTo("Manar");
        assertThat(user.getValue().getRole()).isEqualTo(Role.ADMIN);
        assertThat(user.getValue().isEmailVerified()).isTrue();
        assertThat(user.getValue().getEmail()).isEqualTo("owner@example.com");
    }
    @Test void refusesPlaintext() {
        assertThatThrownBy(() -> new AdminBootstrap(users,"owner@example.com","not-a-hash","Manar",false).run(null)).hasMessageContaining("BCrypt");
        verify(users,never()).save(any());
    }
    @Test void refusesDemoMode() {
        assertThatThrownBy(() -> new AdminBootstrap(users,"owner@example.com",hash,"Manar",true).run(null)).hasMessageContaining("demo mode");
        verify(users,never()).save(any());
    }
    @Test void preservesExistingAdmin() {
        when(users.countByRole(Role.ADMIN)).thenReturn(1L);
        new AdminBootstrap(users,"owner@example.com",hash,"Manar",false).run(null);
        verify(users,never()).save(any());
    }
}
