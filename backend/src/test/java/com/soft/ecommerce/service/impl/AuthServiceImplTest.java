package com.soft.ecommerce.service.impl;

import com.soft.ecommerce.exception.APIException;
import com.soft.ecommerce.model.AppRole;
import com.soft.ecommerce.model.Role;
import com.soft.ecommerce.model.User;
import com.soft.ecommerce.payload.AuthenticationResult;
import com.soft.ecommerce.payload.PageResponse;
import com.soft.ecommerce.payload.UserDTO;
import com.soft.ecommerce.repository.RoleRepository;
import com.soft.ecommerce.repository.UserRepository;
import com.soft.ecommerce.security.jwt.JwtUtils;
import com.soft.ecommerce.security.request.LoginRequest;
import com.soft.ecommerce.security.request.SignUpRequest;
import com.soft.ecommerce.security.request.UpdateEmailRequest;
import com.soft.ecommerce.security.request.UpdatePasswordRequest;
import com.soft.ecommerce.security.response.MessageResponse;
import com.soft.ecommerce.security.response.UserInfoResponse;
import com.soft.ecommerce.security.services.UserDetailsImpl;
import com.soft.ecommerce.utils.AuthUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtUtils jwtUtils;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PasswordEncoder encoder;

    @Spy
    private ModelMapper modelMapper = new ModelMapper();

    @Mock
    private AuthUtil authUtil;

    @InjectMocks
    private AuthServiceImpl authService;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void login_whenValidCredentials_shouldAuthenticateAndReturnCookieAndToken() {
        LoginRequest request = new LoginRequest();
        request.setUsername("carlos_mendoza");
        request.setPassword("secret");

        UserDetailsImpl principal = new UserDetailsImpl(
                1L,
                "encoded",
                "carlos@demo.pe",
                "carlos_mendoza",
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
        Authentication auth = mock(Authentication.class);
        ResponseCookie cookie = ResponseCookie.from("jwt", "jwt-token").build();

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(auth);
        when(auth.getPrincipal()).thenReturn(principal);
        when(jwtUtils.generateJwtCookie(principal)).thenReturn(cookie);
        when(jwtUtils.generateTokenFromUsername("carlos_mendoza")).thenReturn("jwt-token");

        AuthenticationResult result = authService.login(request);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(auth);
        assertThat(result.getJwtCookie().getValue()).isEqualTo("jwt-token");
        assertThat(result.getResponse().getUsername()).isEqualTo("carlos_mendoza");
        assertThat(result.getResponse().getRoles()).containsExactly("ROLE_USER");
    }

    @Test
    void logoutUser_shouldReturnCleanJwtCookie() {
        ResponseCookie clean = ResponseCookie.from("jwt", "").maxAge(0).build();
        when(jwtUtils.getCleanJwtCookie()).thenReturn(clean);

        ResponseCookie result = authService.logoutUser();

        assertThat(result.getMaxAge().isZero()).isTrue();
    }

    @Test
    void register_whenUsernameExists_shouldReturnBadRequest() {
        SignUpRequest req = new SignUpRequest();
        req.setUsername("carlos");
        req.setEmail("c@demo.pe");
        req.setPassword("123456");

        when(userRepository.existsByUsernameIgnoreCase("carlos")).thenReturn(true);

        ResponseEntity<MessageResponse> response = authService.register(req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().getMessage()).contains("Username");
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void register_whenEmailExists_shouldReturnBadRequest() {
        SignUpRequest req = new SignUpRequest();
        req.setUsername("nuevo");
        req.setEmail("used@demo.pe");
        req.setPassword("123456");

        when(userRepository.existsByUsernameIgnoreCase("nuevo")).thenReturn(false);
        when(userRepository.existsByEmail("used@demo.pe")).thenReturn(true);

        ResponseEntity<MessageResponse> response = authService.register(req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().getMessage()).contains("Email");
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void register_whenRolesNull_shouldAssignDefaultUserRoleAndSave() {
        SignUpRequest req = new SignUpRequest();
        req.setUsername("nuevo");
        req.setEmail("nuevo@demo.pe");
        req.setPassword("rawPass");
        req.setRoles(null);

        Role userRole = new Role(1L, AppRole.ROLE_USER);

        when(userRepository.existsByUsernameIgnoreCase("nuevo")).thenReturn(false);
        when(userRepository.existsByEmail("nuevo@demo.pe")).thenReturn(false);
        when(encoder.encode("rawPass")).thenReturn("hashed");
        when(roleRepository.findByName(AppRole.ROLE_USER)).thenReturn(Optional.of(userRole));

        ResponseEntity<MessageResponse> response = authService.register(req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getMessage()).isEqualTo("User registered successfully!");
        verify(userRepository).save(any(User.class));
    }

    @Test
    void register_whenSellerAndAdminRolesRequested_shouldAssignMatchingRoles() {
        SignUpRequest req = new SignUpRequest();
        req.setUsername("multi");
        req.setEmail("multi@demo.pe");
        req.setPassword("rawPass");
        req.setRoles(Set.of("seller", "admin"));

        when(userRepository.existsByUsernameIgnoreCase("multi")).thenReturn(false);
        when(userRepository.existsByEmail("multi@demo.pe")).thenReturn(false);
        when(encoder.encode("rawPass")).thenReturn("hashed");
        when(roleRepository.findByName(AppRole.ROLE_SELLER)).thenReturn(Optional.of(new Role(2L, AppRole.ROLE_SELLER)));
        when(roleRepository.findByName(AppRole.ROLE_ADMIN)).thenReturn(Optional.of(new Role(3L, AppRole.ROLE_ADMIN)));

        ResponseEntity<MessageResponse> response = authService.register(req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(userRepository).save(any(User.class));
    }

    @Test
    void register_whenRoleMissingInDatabase_shouldThrowApiException() {
        SignUpRequest req = new SignUpRequest();
        req.setUsername("nuevo");
        req.setEmail("nuevo@demo.pe");
        req.setPassword("rawPass");

        when(userRepository.existsByUsernameIgnoreCase("nuevo")).thenReturn(false);
        when(userRepository.existsByEmail("nuevo@demo.pe")).thenReturn(false);
        when(encoder.encode("rawPass")).thenReturn("hashed");
        when(roleRepository.findByName(AppRole.ROLE_USER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.register(req))
                .isInstanceOf(APIException.class)
                .hasMessage("Error: Role is not found.");
    }

    @Test
    void getAllSellers_whenSellersExist_shouldReturnPagedDtos() {
        User seller = User.builder().id(1L).username("techstore_pe").email("ventas@techstore.pe").roles(Set.of()).build();
        Page<User> page = new PageImpl<>(List.of(seller), PageRequest.of(0, 10), 1);

        when(userRepository.findByRoleName(any(AppRole.class), any(Pageable.class))).thenReturn(page);

        PageResponse<UserDTO> response = authService.getAllSellers(0);

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getUsername()).isEqualTo("techstore_pe");
    }

    @Test
    void updatePassword_whenCurrentMatchesAndNewDifferent_shouldEncodeAndSave() {
        User user = User.builder().id(1L).username("user").email("u@demo.pe").password("encodedOld")
                .roles(Set.of(new Role(1L, AppRole.ROLE_USER))).build();
        UpdatePasswordRequest req = new UpdatePasswordRequest();
        req.setCurrentPassword("oldPass");
        req.setNewPassword("newPass123");

        when(authUtil.loggedInUser()).thenReturn(user);
        when(encoder.matches("oldPass", "encodedOld")).thenReturn(true);
        when(encoder.matches("newPass123", "encodedOld")).thenReturn(false);
        when(encoder.encode("newPass123")).thenReturn("encodedNew");

        UserInfoResponse result = authService.updatePassword(req);

        assertThat(user.getPassword()).isEqualTo("encodedNew");
        assertThat(result.getRoles()).containsExactly("ROLE_USER");
        verify(userRepository).save(user);
    }

    @Test
    void updatePassword_whenCurrentIncorrect_shouldThrowApiException() {
        User user = User.builder().id(1L).password("encodedOld").build();
        UpdatePasswordRequest req = new UpdatePasswordRequest();
        req.setCurrentPassword("wrong");
        req.setNewPassword("newPass123");

        when(authUtil.loggedInUser()).thenReturn(user);
        when(encoder.matches("wrong", "encodedOld")).thenReturn(false);

        assertThatThrownBy(() -> authService.updatePassword(req))
                .isInstanceOf(APIException.class)
                .hasMessage("Current password is incorrect");
    }

    @Test
    void updatePassword_whenNewSameAsCurrent_shouldThrowApiException() {
        User user = User.builder().id(1L).password("encodedOld").build();
        UpdatePasswordRequest req = new UpdatePasswordRequest();
        req.setCurrentPassword("oldPass");
        req.setNewPassword("oldPass");

        when(authUtil.loggedInUser()).thenReturn(user);
        when(encoder.matches("oldPass", "encodedOld")).thenReturn(true);

        assertThatThrownBy(() -> authService.updatePassword(req))
                .isInstanceOf(APIException.class)
                .hasMessage("New password must be different from the current one");
    }

    @Test
    void updateEmail_whenValid_shouldUpdateAndReturnUserInfo() {
        User user = User.builder().id(1L).username("user").email("old@demo.pe").password("encoded")
                .roles(Set.of(new Role(1L, AppRole.ROLE_USER))).build();
        UpdateEmailRequest req = new UpdateEmailRequest();
        req.setCurrentPassword("pass");
        req.setNewEmail("new@demo.pe");

        when(authUtil.loggedInUser()).thenReturn(user);
        when(encoder.matches("pass", "encoded")).thenReturn(true);
        when(userRepository.existsByEmail("new@demo.pe")).thenReturn(false);

        UserInfoResponse result = authService.updateEmail(req);

        assertThat(result.getEmail()).isEqualTo("new@demo.pe");
        verify(userRepository).save(user);
    }

    @Test
    void updateEmail_whenEmailAlreadyInUse_shouldThrowApiException() {
        User user = User.builder().id(1L).email("old@demo.pe").password("encoded").build();
        UpdateEmailRequest req = new UpdateEmailRequest();
        req.setCurrentPassword("pass");
        req.setNewEmail("taken@demo.pe");

        when(authUtil.loggedInUser()).thenReturn(user);
        when(encoder.matches("pass", "encoded")).thenReturn(true);
        when(userRepository.existsByEmail("taken@demo.pe")).thenReturn(true);

        assertThatThrownBy(() -> authService.updateEmail(req))
                .isInstanceOf(APIException.class)
                .hasMessageContaining("is already in use");
    }
}
