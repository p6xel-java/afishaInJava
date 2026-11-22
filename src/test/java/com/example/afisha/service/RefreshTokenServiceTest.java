package com.example.afisha.service;

import com.example.afisha.dto.TokenPair;
import com.example.afisha.entity.RefreshToken;
import com.example.afisha.entity.User;
import com.example.afisha.repository.RefreshTokenRepository;
import com.example.afisha.repository.UserRepository;
import com.example.afisha.security.JwtUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private JwtUtils jwtUtils;

    @InjectMocks
    private RefreshTokenService refreshTokenService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setEmail("example@mail.ru");

        ReflectionTestUtils.setField(
                refreshTokenService, "refreshTokenDays", 7L
        );
    }

    @Test
    void createRefreshTokenReturnsTokenTest() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        String token = refreshTokenService.createRefreshToken(user.getEmail());
        assertNotNull(token);
        assertFalse(token.isBlank());
        verify(userRepository).findByEmail(user.getEmail());
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void createRefreshTokenSavesCorrectDataTest() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        Instant before = Instant.now();
        String token = refreshTokenService.createRefreshToken(user.getEmail());

        Instant after = Instant.now();

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);

        verify(refreshTokenRepository).save(captor.capture());
        RefreshToken savedToken = captor.getValue();

        assertNotNull(token);
        assertNotEquals(token, savedToken.getTokenHash());
        assertEquals(64, savedToken.getTokenHash().length());
        assertSame(user, savedToken.getUser());
        assertFalse(savedToken.isRevoked());
        assertFalse(savedToken.getExpiresAt().isBefore(before.plus(7, ChronoUnit.DAYS)));
        assertFalse(savedToken.getExpiresAt().isAfter(after.plus(7, ChronoUnit.DAYS)));
    }

    @Test
    void createRefreshTokenUserNotFoundTest() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> refreshTokenService.createRefreshToken(user.getEmail()));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());

        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test
    void refreshTokenSuccessTest() {
        RefreshToken oldToken = new RefreshToken();
        oldToken.setUser(user);
        oldToken.setRevoked(false);
        oldToken.setExpiresAt(Instant.now().plus(7, ChronoUnit.DAYS));

        when(refreshTokenRepository.findByTokenHashForUpdate(anyString())).thenReturn(Optional.of(oldToken));

        when(jwtUtils.generateToken(user.getEmail())).thenReturn("new-access-token");

        TokenPair result = refreshTokenService.refreshToken("old-refresh-token");

        assertNotNull(result);
        assertEquals("new-access-token", result.getAccessToken());
        assertNotNull(result.getRefreshToken());
        assertFalse(result.getRefreshToken().isBlank());
        assertNotEquals("old-refresh-token", result.getRefreshToken());

        assertTrue(oldToken.isRevoked());

        verify(jwtUtils).generateToken(user.getEmail());
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void refreshTokenNotFoundTest() {
        when(refreshTokenRepository.findByTokenHashForUpdate(anyString())).thenReturn(Optional.empty());

        TokenPair result = refreshTokenService.refreshToken("unknown-token");

        assertNull(result);

        verify(jwtUtils, never()).generateToken(anyString());
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test
    void refreshTokenNullTest() {
        TokenPair result = refreshTokenService.refreshToken(null);
        assertNull(result);
        verifyNoInteractions(refreshTokenRepository, userRepository, jwtUtils);
    }

    @Test
    void refreshTokenBlankTest() {
        TokenPair result = refreshTokenService.refreshToken("   ");
        assertNull(result);
        verifyNoInteractions(refreshTokenRepository, userRepository, jwtUtils);
    }

    @Test
    void refreshTokenExpiredTest() {
        RefreshToken expiredToken = new RefreshToken();
        expiredToken.setUser(user);
        expiredToken.setRevoked(false);
        expiredToken.setExpiresAt(Instant.now().minus(1, ChronoUnit.DAYS));

        when(refreshTokenRepository.findByTokenHashForUpdate(anyString())).thenReturn(Optional.of(expiredToken));

        TokenPair result = refreshTokenService.refreshToken("expired-token");

        assertNull(result);
        assertTrue(expiredToken.isRevoked());

        verify(jwtUtils, never()).generateToken(anyString());
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test
    void refreshTokenRevokedTest() {
        RefreshToken revokedToken = new RefreshToken();
        revokedToken.setUser(user);
        revokedToken.setRevoked(true);
        revokedToken.setExpiresAt(Instant.now().plus(7, ChronoUnit.DAYS));

        when(refreshTokenRepository.findByTokenHashForUpdate(anyString())).thenReturn(Optional.of(revokedToken));

        TokenPair result = refreshTokenService.refreshToken("revoked-token");

        assertNull(result);
        verify(refreshTokenRepository).revokeAllByUserId(user.getId());

        verify(jwtUtils, never()).generateToken(anyString());
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test
    void revokeRefreshTokenSuccessTest() {
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setRevoked(false);

        when(refreshTokenRepository.findByTokenHashForUpdate(anyString())).thenReturn(Optional.of(token));

        refreshTokenService.revokeRefreshToken("refresh-token");

        assertTrue(token.isRevoked());
        verify(refreshTokenRepository).findByTokenHashForUpdate(anyString());
    }

    @Test
    void revokeRefreshTokenNotFoundTest() {
        when(refreshTokenRepository.findByTokenHashForUpdate(anyString())).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> refreshTokenService.revokeRefreshToken("unknown-token"));
        verify(refreshTokenRepository).findByTokenHashForUpdate(anyString());
    }

    @Test
    void revokeRefreshTokenNullTest() {
        assertDoesNotThrow(() -> refreshTokenService.revokeRefreshToken(null));

        verifyNoInteractions(refreshTokenRepository);
    }

}
