package com.example.afisha.service;

import com.example.afisha.dto.*;

public interface UserService {

    UserResponseDto register(RegisterRequestDto requestDto);

    JwtResponseDto login(LoginRequestDto loginDto);

    UserResponseDto getCurrentUser(String email);

    UserResponseDto updateCurrentUser(String email, UpdateUserRequestDto updateDto);

    void changePassword(String email, ChangePasswordRequestDto changeDto);

    UserResponseDto changeEmail(String email, ChangeEmailRequestDto changeDto);


}
