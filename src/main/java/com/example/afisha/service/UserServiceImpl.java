package com.example.afisha.service;

import com.example.afisha.dto.*;
import com.example.afisha.entity.Role;
import com.example.afisha.entity.User;
import com.example.afisha.exception.UserAlreadyExistsException;
import com.example.afisha.repository.RefreshTokenRepository;
import com.example.afisha.repository.UserRepository;
import com.example.afisha.security.JwtUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtils jwtUtils;
    private final RefreshTokenRepository refreshTokenRepository;

    @Override
    public UserResponseDto register(RegisterRequestDto registerDto) {
        if (userRepository.existsByEmail(registerDto.getEmail())) {
            throw new UserAlreadyExistsException(
                    "Пользователь с email " + registerDto.getEmail() + " уже зарегистрирован"
            );
        }

        User user = new User();
        user.setEmail(registerDto.getEmail());
        user.setPassword(passwordEncoder.encode(registerDto.getPassword()));
        user.setFirstName(registerDto.getFirstName());
        user.setLastName(registerDto.getLastName());
        user.setRole(Role.ROLE_USER);

        User savedUser = userRepository.save(user);

        return mapToUserResponseDto(savedUser);
    }

    @Override
    @Transactional
    public UserResponseDto updateCurrentUser(String email, UpdateUserRequestDto updateDto) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new UsernameNotFoundException("Пользователь не найден"));

        if (updateDto.getFirstName() != null) {
            user.setFirstName(updateDto.getFirstName());
        }
        if (updateDto.getLastName() != null) {
            user.setLastName(updateDto.getLastName());
        }


        return mapToUserResponseDto(user);
    }


    @Override
    @Transactional
    public void changePassword(String email, ChangePasswordRequestDto changeDto) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new UsernameNotFoundException("Пользователь не найден"));

        if (!passwordEncoder.matches(changeDto.getCurrentPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Неверный текущий пароль");
        }

        if (changeDto.getNewPassword().getBytes(StandardCharsets.UTF_8).length > 128 || changeDto.getNewPassword().getBytes(StandardCharsets.UTF_8).length < 8) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Пароль не соответсвует допустимой длине");
        }

        user.setPassword(passwordEncoder.encode(changeDto.getNewPassword()));
        refreshTokenRepository.revokeAllByUserId(user.getId());
    }


    @Override
    @Transactional
    public UserResponseDto changeEmail(String email, ChangeEmailRequestDto changeDto) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new UsernameNotFoundException("Пользователь не найден"));
        if (!passwordEncoder.matches(changeDto.getCurrentPassword(), user.getPassword())) {
            throw  new ResponseStatusException(HttpStatus.BAD_REQUEST, "Неверный текущий пароль");
        }

        String newEmail = changeDto.getNewEmail();

        if (user.getEmail().equals(newEmail)) {
            return mapToUserResponseDto(user);
        }

        if (userRepository.existsByEmail(newEmail)) {
            throw new UserAlreadyExistsException("Пользователь с таким email уже существует");
        }

        user.setEmail(newEmail);
        return mapToUserResponseDto(user);
    }

    @Override
    public JwtResponseDto login(LoginRequestDto loginDto) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(loginDto.getEmail(), loginDto.getPassword())
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);
        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new UsernameNotFoundException("Пользователь не найден"));

        String token = jwtUtils.generateToken(user.getId());

        return new JwtResponseDto(token);
    }

    @Override
    public UserResponseDto getCurrentUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("Пользователь не найден"));
        return mapToUserResponseDto(user);
    }

    private UserResponseDto mapToUserResponseDto(User user) {
        UserResponseDto dto = new UserResponseDto();
        dto.setId(user.getId());
        dto.setEmail(user.getEmail());
        dto.setFirstName(user.getFirstName());
        dto.setLastName(user.getLastName());
        dto.setRole(user.getRole());
        return dto;
    }
}