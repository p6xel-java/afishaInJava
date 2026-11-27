package com.example.afisha.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateUserRequestDto {

    @Size(min = 2, max = 64)
    @Pattern(regexp = ".*\\S.*", message = "Имя не может быть пустым")
    private String firstName;

    @Size(min = 2, max = 64)
    @Pattern(regexp = ".*\\S.*", message = "Фамилия не может быть пустым")
    private String lastName;
}
