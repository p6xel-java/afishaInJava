package com.example.afisha.service;

import com.example.afisha.dto.TokenPair;
import com.example.afisha.entity.RefreshToken;
import com.example.afisha.entity.User;
import com.example.afisha.repository.RefreshTokenRepository;
import com.example.afisha.repository.UserRepository;
import com.example.afisha.security.JwtUtils;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final JwtUtils jwtUtils;

    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${security.refresh-token.days}")
    private long refreshTokenDays;



    private String generateRandomToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Ошибка хеширования токена", e);
        }
    }

    private String saveRefreshToken(User user) {
        String token = generateRandomToken();
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setTokenHash(hashToken(token));
        refreshToken.setUser(user);
        refreshToken.setExpiresAt(Instant.now().plus(refreshTokenDays, ChronoUnit.DAYS));
        refreshToken.setRevoked(false);
        refreshTokenRepository.save(refreshToken);
        return token;
    }

    @Transactional
    public String createRefreshToken(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Пользователен не найден"));
        return saveRefreshToken(user);
    }

    @Transactional
    public TokenPair refreshToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }

        RefreshToken refreshToken = refreshTokenRepository
                .findByTokenHashForUpdate(hashToken(token))
                .orElse(null);

        if (refreshToken == null) {
            return null;
        }

        if (refreshToken.isRevoked()) {
            refreshTokenRepository.revokeAllByUserId(refreshToken.getUser().getId());
            return null;
        }

        if (refreshToken.getExpiresAt().isBefore(Instant.now()) || refreshToken.getExpiresAt().equals(Instant.now())) {
            refreshToken.setRevoked(true);
            return null;
        }

        refreshToken.setRevoked(true);

        User user = refreshToken.getUser();

        String newRefreshToken = saveRefreshToken(user);
        String newAccessToken = jwtUtils.generateToken(user.getEmail());
        return new TokenPair(newAccessToken, newRefreshToken);
    }

    @Transactional
    public void revokeRefreshToken(String token){
        if (token == null || token.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHashForUpdate(hashToken(token))
                .ifPresent(refreshToken -> refreshToken.setRevoked(true));
    }



}
