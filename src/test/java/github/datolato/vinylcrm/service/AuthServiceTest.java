package github.datolato.vinylcrm.service;

import github.datolato.vinylcrm.domain.User;
import github.datolato.vinylcrm.repository.CopyRepository;
import github.datolato.vinylcrm.repository.UserRepository;
import github.datolato.vinylcrm.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository users;
    @Mock CopyRepository copies;
    @Mock JwtService jwt;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    private AuthService service() {
        return new AuthService(users, copies, encoder, jwt);
    }

    @Test
    void registerHashesPasswordAndAdoptsOrphans() {
        when(users.existsByUsername("vinylman")).thenReturn(false);
        when(users.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User user = service().register("vinylman", "long-password");

        assertThat(user.getUsername()).isEqualTo("vinylman");
        assertThat(user.getPasswordHash()).isNotEqualTo("long-password");
        assertThat(encoder.matches("long-password", user.getPasswordHash())).isTrue();

        ArgumentCaptor<User> adopted = ArgumentCaptor.forClass(User.class);
        verify(copies).adoptOrphans(adopted.capture());
        assertThat(adopted.getValue().getUsername()).isEqualTo("vinylman");
    }

    @Test
    void registerRejectsShortPassword() {
        assertThatThrownBy(() -> service().register("vinylman", "1234567"))
                .isInstanceOf(Exceptions.BadRequest.class);
    }

    @Test
    void registerRejectsBadLogin() {
        assertThatThrownBy(() -> service().register("ви", "long-password"))
                .isInstanceOf(Exceptions.BadRequest.class);
    }

    @Test
    void registerRejectsDuplicateLogin() {
        when(users.existsByUsername("vinylman")).thenReturn(true);
        assertThatThrownBy(() -> service().register("vinylman", "long-password"))
                .isInstanceOf(Exceptions.BadRequest.class);
    }

    @Test
    void loginReturnsUserOnCorrectPassword() {
        User user = new User();
        user.setUsername("vinylman");
        user.setPasswordHash(encoder.encode("long-password"));
        when(users.findByUsername("vinylman")).thenReturn(Optional.of(user));

        assertThat(service().login("vinylman", "long-password")).isSameAs(user);
    }

    @Test
    void loginRejectsWrongPassword() {
        User user = new User();
        user.setUsername("vinylman");
        user.setPasswordHash(encoder.encode("long-password"));
        when(users.findByUsername("vinylman")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service().login("vinylman", "wrong-password"))
                .isInstanceOf(Exceptions.Unauthorized.class);
    }

    @Test
    void loginRejectsUnknownUser() {
        when(users.findByUsername("ghost")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service().login("ghost", "long-password"))
                .isInstanceOf(Exceptions.Unauthorized.class);
    }
}
