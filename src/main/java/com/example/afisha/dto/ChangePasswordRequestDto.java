package com.example.afisha.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ChangePasswordRequestDto {

    @NotBlank(message = "Пароль не должен быть пустым")
    private String currentPassword;

    @NotBlank(message = "Пароль не должен быть пустым")
    @Size(min = 8, max = 128, message = "Пароль должен быть от 8 до 128 символов")
    private String newPassword;

}
