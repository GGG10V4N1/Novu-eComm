package com.soft.ecommerce.utils;

import com.soft.ecommerce.model.User;
import com.soft.ecommerce.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthUtilTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AuthUtil authUtil;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(String username) {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(username, "password"));
    }

    @Test
    void loggedInMethods_whenAuthenticatedUserExists_shouldReturnEmailIdAndUser() {
        authenticateAs("carlos_mendoza");
        User user = User.builder().id(90005L).username("carlos_mendoza").email("carlos@demo.pe").build();

        when(userRepository.findByUsername("carlos_mendoza")).thenReturn(Optional.of(user));

        assertThat(authUtil.loggedInEmail()).isEqualTo("carlos@demo.pe");
        assertThat(authUtil.loggedInUserId()).isEqualTo(90005L);
        assertThat(authUtil.loggedInUser()).isSameAs(user);
    }

    @Test
    void loggedInUser_whenUserMissingInRepository_shouldThrowUsernameNotFoundException() {
        authenticateAs("ghost_user");
        when(userRepository.findByUsername("ghost_user")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authUtil.loggedInUser())
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessageContaining("ghost_user");
    }
}
