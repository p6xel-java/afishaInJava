package com.example.afisha.service;

import com.example.afisha.dto.*;
import com.example.afisha.entity.Role;
import com.example.afisha.entity.User;
import com.example.afisha.exception.UserAlreadyExistsException;
import com.example.afisha.repository.RefreshTokenRepository;
import com.example.afisha.repository.UserRepository;
import com.example.afisha.security.JwtUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {
    @Mock
    UserRepository userRepository;

    @Mock
    PasswordEncoder passwordEncoder;

    @Mock
    AuthenticationManager authenticationManager;

    @Mock
    JwtUtils jwtUtils;

    @InjectMocks
    UserServiceImpl service;

    @Mock
    RefreshTokenRepository refreshTokenRepository;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private User createTestUser() {
        return new User(1L, "example@mail.ru", "hashedPassword", "Mike", "Zhuchenko", Role.ROLE_USER);
    }

    @Test
    void registerCreatesUserWithEncodedPasswordAndDefaultRole() {
        RegisterRequestDto request = new RegisterRequestDto("example@mail.ru", "password", "Mike", "Zhuchenko");
        when(userRepository.existsByEmail("example@mail.ru")).thenReturn(false);
        when(passwordEncoder.encode("password")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(7L);
            return user;
        });

        UserResponseDto result = service.register(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertAll(
                () -> assertEquals("example@mail.ru", saved.getEmail()),
                () -> assertEquals("hashed", saved.getPassword()),
                () -> assertEquals("Mike", saved.getFirstName()),
                () -> assertEquals("Zhuchenko", saved.getLastName()),
                () -> assertEquals(Role.ROLE_USER, saved.getRole()),
                () -> assertEquals(7L, result.getId()),
                () -> assertEquals(Role.ROLE_USER, result.getRole())
        );
        verify(passwordEncoder).encode("password");
    }


    @Test
    void updateCurrentUserChangesFirstAndLastName() {
        User user = createTestUser();

        UpdateUserRequestDto dto = new UpdateUserRequestDto();
        dto.setFirstName("Alex");
        dto.setLastName("Petrov");

        when(userRepository.findByEmail("example@mail.ru")).thenReturn(Optional.of(user));

        UserResponseDto result = service.updateCurrentUser("example@mail.ru", dto);

        assertAll(
                () -> assertEquals("Alex", user.getFirstName()),
                () -> assertEquals("Petrov", user.getLastName()),
                () -> assertEquals("Alex", result.getFirstName()),
                () -> assertEquals("Petrov", result.getLastName()),
                () -> assertEquals("example@mail.ru", result.getEmail()),
                () -> assertEquals(Role.ROLE_USER, result.getRole()),
                () -> assertEquals("hashedPassword", user.getPassword())
        );
    }

    @Test
    void updateCurrentUserChangesOnlyFirstName() {
        User user = createTestUser();

        UpdateUserRequestDto dto = new UpdateUserRequestDto();
        dto.setFirstName("Alex");

        when(userRepository.findByEmail("example@mail.ru")).thenReturn(Optional.of(user));

        UserResponseDto result = service.updateCurrentUser("example@mail.ru", dto);

        assertAll(
                () -> assertEquals("Alex", user.getFirstName()),
                () -> assertEquals("Zhuchenko", user.getLastName()),
                () -> assertEquals("Alex", result.getFirstName()),
                () -> assertEquals("Zhuchenko", result.getLastName())
        );
    }

    @Test
    void updateCurrentUserChangesOnlyLastName() {
        User user = createTestUser();

        UpdateUserRequestDto dto = new UpdateUserRequestDto();
        dto.setLastName("Petrov");

        when(userRepository.findByEmail("example@mail.ru")).thenReturn(Optional.of(user));

        UserResponseDto result = service.updateCurrentUser("example@mail.ru", dto);

        assertAll(
                () -> assertEquals("Mike", user.getFirstName()),
                () -> assertEquals("Petrov", user.getLastName()),
                () -> assertEquals("Mike", result.getFirstName()),
                () -> assertEquals("Petrov", result.getLastName())
        );
    }


    @Test
    void updateCurrentUserDoesNotChangeEmptyFields() {
        User user = createTestUser();

        UpdateUserRequestDto dto = new UpdateUserRequestDto();

        when(userRepository.findByEmail("example@mail.ru")).thenReturn(Optional.of(user));

        UserResponseDto result = service.updateCurrentUser("example@mail.ru", dto);

        assertAll(
                () -> assertEquals("Mike", result.getFirstName()),
                () -> assertEquals("Zhuchenko", result.getLastName()),
                () -> assertEquals("example@mail.ru", result.getEmail()),
                () -> assertEquals("Mike", user.getFirstName()),
                () -> assertEquals("Zhuchenko", user.getLastName())
        );
    }


    @Test
    void updateCurrentUserThrowsWhenUserNotFound() {
        UpdateUserRequestDto dto = new UpdateUserRequestDto();
        dto.setFirstName("Alex");

        when(userRepository.findByEmail("missing@mail.ru")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> service.updateCurrentUser("missing@mail.ru", dto));
    }

    @Test
    void changeEmailSuccessfully() {
        User user = createTestUser();

        ChangeEmailRequestDto dto = new ChangeEmailRequestDto();
        dto.setNewEmail("new@mail.ru");
        dto.setCurrentPassword("password123");

        when(userRepository.findByEmail("example@mail.ru")).thenReturn(Optional.of(user));

        when(passwordEncoder.matches("password123", "hashedPassword")).thenReturn(true);

        when(userRepository.existsByEmail("new@mail.ru")).thenReturn(false);

        UserResponseDto result = service.changeEmail("example@mail.ru", dto);

        assertAll(
                () -> assertEquals("new@mail.ru", user.getEmail()),
                () -> assertEquals("new@mail.ru", result.getEmail()),
                () -> assertEquals(1L, result.getId()),
                () -> assertEquals("Mike", result.getFirstName()),
                () -> assertEquals("Zhuchenko", result.getLastName()),
                () -> assertEquals("hashedPassword", user.getPassword())
        );
    }

    @Test
    void changeEmailRejectsIncorrectPassword() {
        User user = createTestUser();

        ChangeEmailRequestDto dto = new ChangeEmailRequestDto();
        dto.setNewEmail("new@mail.ru");
        dto.setCurrentPassword("wrongPassword");

        when(userRepository.findByEmail("example@mail.ru")).thenReturn(Optional.of(user));

        when(passwordEncoder.matches("wrongPassword", "hashedPassword")).thenReturn(false);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () -> service.changeEmail("example@mail.ru", dto));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("example@mail.ru", user.getEmail());

        verify(userRepository, never()).existsByEmail(anyString());
    }

    @Test
    void changeEmailRejectsDuplicateEmail() {
        User user = createTestUser();

        ChangeEmailRequestDto dto = new ChangeEmailRequestDto();
        dto.setNewEmail("occupied@mail.ru");
        dto.setCurrentPassword("password123");

        when(userRepository.findByEmail("example@mail.ru")).thenReturn(Optional.of(user));

        when(passwordEncoder.matches("password123", "hashedPassword")).thenReturn(true);

        when(userRepository.existsByEmail("occupied@mail.ru")).thenReturn(true);

        assertThrows(UserAlreadyExistsException.class, () -> service.changeEmail("example@mail.ru", dto));

        assertEquals("example@mail.ru", user.getEmail());
    }

    @Test
    void changeEmailDoesNothingWhenEmailIsSame() {
        User user = createTestUser();

        ChangeEmailRequestDto dto = new ChangeEmailRequestDto();
        dto.setNewEmail("example@mail.ru");
        dto.setCurrentPassword("password123");

        when(userRepository.findByEmail("example@mail.ru")).thenReturn(Optional.of(user));

        when(passwordEncoder.matches("password123", "hashedPassword")).thenReturn(true);

        UserResponseDto result = service.changeEmail("example@mail.ru", dto);

        assertEquals("example@mail.ru", result.getEmail());
        assertEquals("example@mail.ru", user.getEmail());

        verify(userRepository, never()).existsByEmail(anyString());
    }

    @Test
    void changeEmailThrowsWhenUserNotFound() {
        ChangeEmailRequestDto dto = new ChangeEmailRequestDto();
        dto.setNewEmail("new@mail.ru");
        dto.setCurrentPassword("password123");

        when(userRepository.findByEmail("missing@mail.ru")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> service.changeEmail("missing@mail.ru", dto));

        verifyNoInteractions(passwordEncoder);
    }


    @Test
    void changePasswordEncodesNewPasswordAndRevokesTokens() {
        User user = createTestUser();

        ChangePasswordRequestDto dto = new ChangePasswordRequestDto();

        dto.setCurrentPassword("password123");
        dto.setNewPassword("newPassword123");

        when(userRepository.findByEmail("example@mail.ru")).thenReturn(Optional.of(user));

        when(passwordEncoder.matches("password123", "hashedPassword")).thenReturn(true);

        when(passwordEncoder.encode("newPassword123")).thenReturn("newHashedPassword");

        service.changePassword("example@mail.ru", dto);

        assertEquals("newHashedPassword", user.getPassword());

        verify(passwordEncoder).encode("newPassword123");
        verify(refreshTokenRepository).revokeAllByUserId(1L);
    }

    @Test
    void changePasswordRejectsIncorrectCurrentPassword() {
        User user = createTestUser();

        ChangePasswordRequestDto dto = new ChangePasswordRequestDto();

        dto.setCurrentPassword("wrongPassword");
        dto.setNewPassword("newPassword123");

        when(userRepository.findByEmail("example@mail.ru")).thenReturn(Optional.of(user));

        when(passwordEncoder.matches("wrongPassword", "hashedPassword")).thenReturn(false);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () -> service.changePassword("example@mail.ru", dto));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        assertEquals("hashedPassword", user.getPassword());

        verify(passwordEncoder, never()).encode(anyString());
        verifyNoInteractions(refreshTokenRepository);
    }


    @Test
    void changePasswordThrowsWhenUserNotFound() {
        ChangePasswordRequestDto dto = new ChangePasswordRequestDto();

        dto.setCurrentPassword("password123");
        dto.setNewPassword("newPassword123");

        when(userRepository.findByEmail("missing@mail.ru")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> service.changePassword("missing@mail.ru", dto));

        verifyNoInteractions(passwordEncoder);
        verifyNoInteractions(refreshTokenRepository);
    }




    @Test
    void registerRejectsDuplicateEmailWithoutSaving() {
        RegisterRequestDto request = new RegisterRequestDto("example@mail.ru", "password", "Mike", "Zhuchenko");
        when(userRepository.existsByEmail("example@mail.ru")).thenReturn(true);

        assertThrows(UserAlreadyExistsException.class, () -> service.register(request));

        verify(userRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void loginAuthenticatesSetsContextAndReturnsJwt() {
        LoginRequestDto request = new LoginRequestDto();

        request.setEmail("example@mail.ru");
        request.setPassword("password");

        User user = createTestUser();

        Authentication auth = mock(Authentication.class);

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(auth);
        when(auth.getName()).thenReturn("example@mail.ru");
        when(userRepository.findByEmail("example@mail.ru")).thenReturn(Optional.of(user));
        when(jwtUtils.generateToken(1L)).thenReturn("jwt-token");

        JwtResponseDto result = service.login(request);
        ArgumentCaptor<UsernamePasswordAuthenticationToken> captor = ArgumentCaptor.forClass(UsernamePasswordAuthenticationToken.class);

        verify(authenticationManager).authenticate(captor.capture());

        assertEquals("example@mail.ru", captor.getValue().getPrincipal());
        assertEquals("password", captor.getValue().getCredentials());
        assertSame(auth, SecurityContextHolder.getContext().getAuthentication());
        assertEquals("jwt-token", result.getToken());
        verify(jwtUtils).generateToken(1L);
    }

    @Test
    void loginPropagatesAuthenticationErrorAndDoesNotCreateJwt() {
        LoginRequestDto request = new LoginRequestDto();
        request.setEmail("example@mail.ru");
        request.setPassword("incorrect");
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("wrong password"));

        assertThrows(BadCredentialsException.class, () -> service.login(request));
        verifyNoInteractions(jwtUtils);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void getCurrentUserReturnsMappedProfile() {
        User user = new User(9L, "example@mail.ru", "password", "Mike", "Zhuchenko", Role.ROLE_ADMIN);
        when(userRepository.findByEmail("example@mail.ru")).thenReturn(Optional.of(user));

        UserResponseDto profile = service.getCurrentUser("example@mail.ru");

        assertAll(
                () -> assertEquals(9L, profile.getId()),
                () -> assertEquals("example@mail.ru", profile.getEmail()),
                () -> assertEquals("Mike", profile.getFirstName()),
                () -> assertEquals("Zhuchenko", profile.getLastName()),
                () -> assertEquals(Role.ROLE_ADMIN, profile.getRole())
        );
    }

    @Test
    void getCurrentUserThrowsForUnknownEmail() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class,
                () -> service.getCurrentUser("missing@example.com"));
    }
}
