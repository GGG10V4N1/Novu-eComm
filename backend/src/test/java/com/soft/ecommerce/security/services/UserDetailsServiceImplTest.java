package com.soft.ecommerce.security.services;

import com.soft.ecommerce.model.AppRole;
import com.soft.ecommerce.model.Role;
import com.soft.ecommerce.model.User;
import com.soft.ecommerce.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserDetailsServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserDetailsServiceImpl userDetailsService;

    @Test
    void loadUserByUsername_whenUserExists_shouldReturnPopulatedUserDetails() {
        User user = User.builder()
                .id(15L)
                .username("techstore_pe")
                .email("ventas@techstore.pe")
                .password("hashedPwd")
                .roles(Set.of(new Role(1L, AppRole.ROLE_SELLER)))
                .build();

        when(userRepository.findByUsername("techstore_pe")).thenReturn(Optional.of(user));

        UserDetailsImpl details = userDetailsService.loadUserByUsername("techstore_pe");

        assertThat(details.getId()).isEqualTo(15L);
        assertThat(details.getUsername()).isEqualTo("techstore_pe");
        assertThat(details.getEmail()).isEqualTo("ventas@techstore.pe");
        assertThat(details.getAuthorities())
                .extracting(auth -> auth.getAuthority())
                .containsExactly("ROLE_SELLER");
    }

    @Test
    void loadUserByUsername_whenUserDoesNotExist_shouldThrowUsernameNotFoundException() {
        when(userRepository.findByUsername("unknown")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("unknown"))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessage("User Not Found with username: unknown");
    }
}
