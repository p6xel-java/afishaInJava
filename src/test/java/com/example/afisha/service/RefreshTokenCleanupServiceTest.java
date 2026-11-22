package com.example.afisha.service;

import com.example.afisha.repository.RefreshTokenRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenCleanupServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @InjectMocks
    private RefreshTokenCleanupService refreshTokenCleanupService;

    @Test
    void deleteExpiredTokensSuccessTest() {
        Instant before = Instant.now();
        refreshTokenCleanupService.deleteExpiredTokens();
        Instant after = Instant.now();
        ArgumentCaptor<Instant> captor = ArgumentCaptor.forClass(Instant.class);

        verify(refreshTokenRepository).deleteExpiredTokens(captor.capture());
        Instant cleanupTime = captor.getValue();
        assertFalse(cleanupTime.isBefore(before));
        assertFalse(cleanupTime.isAfter(after));
    }

    @Test
    void deleteExpiredTokensRepositoryExceptionTest() {
        doThrow(new RuntimeException("Database error")).when(refreshTokenRepository).deleteExpiredTokens(any(Instant.class));

        RuntimeException exception = assertThrows(RuntimeException.class, () -> refreshTokenCleanupService.deleteExpiredTokens());

        assertEquals("Database error", exception.getMessage());
        verify(refreshTokenRepository).deleteExpiredTokens(any(Instant.class));
    }

    @Test
    void deleteExpiredTokensCalledOnceTest() {
        refreshTokenCleanupService.deleteExpiredTokens();
        verify(refreshTokenRepository, times(1)).deleteExpiredTokens(any(Instant.class));
    }
}