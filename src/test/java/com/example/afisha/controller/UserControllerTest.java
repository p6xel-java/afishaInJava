package com.example.afisha.controller;

import com.example.afisha.dto.ChangeEmailRequestDto;
import com.example.afisha.dto.ChangePasswordRequestDto;
import com.example.afisha.dto.UpdateUserRequestDto;
import com.example.afisha.dto.UserResponseDto;
import com.example.afisha.entity.Role;
import com.example.afisha.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock
    private UserService userService;

    @Mock
    private UserDetails userDetails;

    @InjectMocks
    private UserController userController;

    @Test
    void myProfileUsesEmailOfAuthenticatedPrincipal() {
        when(userDetails.getUsername()).thenReturn("example@mail.ru");
        UserResponseDto expect = new UserResponseDto(1L, "example@mail.ru", "Mike", "Putin", Role.ROLE_USER);
        when(userService.getCurrentUser("example@mail.ru")).thenReturn(expect);
        assertSame(expect, userController.getMyProfile(userDetails));
        verify(userService).getCurrentUser("example@mail.ru");
    }


    @Test
    void updateMyProfileUsesAuthenticatedPrincipal() {
        UpdateUserRequestDto dto = new UpdateUserRequestDto();
        dto.setFirstName("Alex");

        UserResponseDto expected = new UserResponseDto(1L, "example@mail.ru", "Alex", "Ivanov", Role.ROLE_USER);

        when(userDetails.getUsername()).thenReturn("example@mail.ru");

        when(userService.updateCurrentUser("example@mail.ru", dto)).thenReturn(expected);

        UserResponseDto result = userController.updateMyProfile(userDetails, dto);

        assertSame(expected, result);

        verify(userService).updateCurrentUser("example@mail.ru", dto);
    }

    @Test
    void changeEmailUsesAuthenticatedPrincipal() {
        ChangeEmailRequestDto dto = new ChangeEmailRequestDto();
        dto.setNewEmail("new@mail.ru");
        dto.setCurrentPassword("password123");

        UserResponseDto expected = new UserResponseDto(1L, "new@mail.ru", "Mike", "Ivanov", Role.ROLE_USER);

        when(userDetails.getUsername()).thenReturn("example@mail.ru");

        when(userService.changeEmail("example@mail.ru", dto)).thenReturn(expected);

        UserResponseDto result = userController.changeEmail(userDetails, dto);

        assertSame(expected, result);

        verify(userService).changeEmail("example@mail.ru", dto);
    }


    @Test
    void changePasswordUsesAuthenticatedPrincipal() {
        ChangePasswordRequestDto dto = new ChangePasswordRequestDto();

        dto.setCurrentPassword("password123");
        dto.setNewPassword("newPassword123");

        when(userDetails.getUsername()).thenReturn("example@mail.ru");

        userController.changePassword(userDetails, dto);

        verify(userService).changePassword("example@mail.ru", dto);
    }


}