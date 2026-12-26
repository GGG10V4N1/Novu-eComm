package com.soft.ecommerce.security.jwt;

import com.soft.ecommerce.security.services.UserDetailsImpl;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JwtUtilsTest {

    private JwtUtils jwtUtils;

    @BeforeEach
    void setUp() {
        jwtUtils = new JwtUtils();
        String base64Secret = Base64.getEncoder()
                .encodeToString("0123456789abcdef0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));
        ReflectionTestUtils.setField(jwtUtils, "jwtSecret", base64Secret);
        ReflectionTestUtils.setField(jwtUtils, "jwtExpirationMs", 60_000);
        ReflectionTestUtils.setField(jwtUtils, "jwtCookie", "novuJwt");
        ReflectionTestUtils.setField(jwtUtils, "cookieSecure", true);
        ReflectionTestUtils.setField(jwtUtils, "cookieSameSite", "None");
        ReflectionTestUtils.setField(jwtUtils, "cookieDomain", "");
    }

    @Test
    void generateAndParseToken_whenValid_shouldRoundTripUsernameAndValidateTrue() {
        String token = jwtUtils.generateTokenFromUsername("carlos_mendoza");

        assertThat(jwtUtils.validateJwtToken(token)).isTrue();
        assertThat(jwtUtils.getUserNameFromJwtToken(token)).isEqualTo("carlos_mendoza");
    }

    @Test
    void validateJwtToken_whenMalformedExpiredOrEmpty_shouldReturnFalse() {
        assertThat(jwtUtils.validateJwtToken("not-a-valid-jwt")).isFalse();
        assertThat(jwtUtils.validateJwtToken("")).isFalse();

        ReflectionTestUtils.setField(jwtUtils, "jwtExpirationMs", -5_000);
        String expiredToken = jwtUtils.generateTokenFromUsername("expired_user");
        assertThat(jwtUtils.validateJwtToken(expiredToken)).isFalse();
    }

    @Test
    void getJwtFromHeaderAndCookies_shouldExtractTokensProperly() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer header-token-123");
        request.setCookies(new Cookie("novuJwt", "cookie-token-456"));

        assertThat(jwtUtils.getJwtFromHeader(request)).isEqualTo("header-token-123");
        assertThat(jwtUtils.getJwtFromCookies(request)).isEqualTo("cookie-token-456");

        MockHttpServletRequest emptyRequest = new MockHttpServletRequest();
        assertThat(jwtUtils.getJwtFromHeader(emptyRequest)).isNull();
        assertThat(jwtUtils.getJwtFromCookies(emptyRequest)).isNull();
    }

    @Test
    void generateAndCleanJwtCookie_shouldSetExpectedAttributes() {
        UserDetailsImpl user = new UserDetailsImpl(1L, "pwd", "c@demo.pe", "carlos", List.of());

        ResponseCookie cookie = jwtUtils.generateJwtCookie(user);
        ResponseCookie cleanCookie = jwtUtils.getCleanJwtCookie();

        assertThat(cookie.getName()).isEqualTo("novuJwt");
        assertThat(cookie.getValue()).isNotBlank();
        assertThat(cookie.isSecure()).isTrue();
        assertThat(cookie.getSameSite()).isEqualTo("None");

        assertThat(cleanCookie.getName()).isEqualTo("novuJwt");
        assertThat(cleanCookie.getMaxAge().isZero()).isTrue();
    }
}
