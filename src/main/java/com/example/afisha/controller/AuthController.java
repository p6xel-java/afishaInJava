package com.example.afisha.controller;

import com.example.afisha.dto.*;
import com.example.afisha.service.RefreshTokenService;
import com.example.afisha.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Авторизация", description = "Регистрация и авторизация пользователя")
public class AuthController {

    private final UserService userService;
    private final RefreshTokenService refreshTokenService;

    @Value("${security.refresh-token.days}")
    private int refreshTokenDays;

    @Value("${security.refresh-token.secure-cookie}")
    private boolean secureCookie;

    @Value("${security.refresh-token.allowed-origin}")
    private String allowedOrigin;

    @PostMapping("/register")
    @Operation(summary = "Регистрация пользователя", description = "Регистрация нового пользователя для покупки билетов")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Пользователь успешно зарегистрирован",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = UserResponseDto.class))),
            @ApiResponse(responseCode = "400", description = "Некорректные данные регистрации",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(
                            name = "Ошибка 400", value = """
                {
                  "timestamp": "2026-11-16T19:30:00",
                  "status": 400,
                  "error": "Bad Request",
                  "message": "Ошибка валидации",
                  "fieldErrors": {
                    "email": "Некорректный формат email"
                  }
                }
                """))),
            @ApiResponse(responseCode = "409", description = "Пользователь с таким email уже зарегистрирован",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(
                            name = "Ошибка 409", value = """
                {
                  "timestamp": "2026-11-16T19:30:00",
                  "status": 409,
                  "error": "Conflict",
                  "message": "Пользователь с таким email уже зарегистрирован"
                }
                """))),
            @ApiResponse(responseCode = "500", description = "Внутренняя ошибка сервера",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(
                            name = "Ошибка 500", value = """
                {
                  "timestamp": "2026-11-16T19:30:00",
                  "status": 500,
                  "error": "Internal Server Error",
                  "message": "Внутренняя ошибка сервера"
                }
                """)))
    })
    public UserResponseDto register(@RequestBody  @Valid RegisterRequestDto registerDto) {
        return userService.register(registerDto);
    }




    @PostMapping("/login")
    @Operation(summary = "Авторизация пользователя", description = "Авторизация уже существующего пользователя для работы с сайтом")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Авторизация выполнена успешно",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = JwtResponseDto.class))),
            @ApiResponse(responseCode = "400", description = "Некорректные данные запроса",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(
                            name = "Ошибка 400", value = """
                {
                  "timestamp": "2026-11-16T19:30:00",
                  "status": 400,
                  "error": "Bad Request",
                  "message": "Ошибка валидации",
                  "fieldErrors": {
                    "email": "Некорректный формат email"
                  }
                }
                """))),
            @ApiResponse(responseCode = "401", description = "Неверный email или пароль (отказ аутентификации)",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(
                            name = "Ошибка 401", value = """
                {
                  "timestamp": "2026-11-16T19:30:00",
                  "status": 401,
                  "error": "Unauthorized",
                  "message": "Требуется авторизация"
                }
                """))),
            @ApiResponse(responseCode = "500", description = "Внутренняя ошибка сервера",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(
                            name = "Ошибка 500", value = """
                {
                  "timestamp": "2026-11-16T19:30:00",
                  "status": 500,
                  "error": "Internal Server Error",
                  "message": "Внутренняя ошибка сервера"
                }
                """)))
    })
    public JwtResponseDto login(@RequestBody @Valid LoginRequestDto loginDto, HttpServletResponse response) {
        JwtResponseDto jwtResponse = userService.login(loginDto);
        String refreshToken = refreshTokenService.createRefreshToken(loginDto.getEmail());
        setRefreshCookie(response, refreshToken);
        return jwtResponse;
    }

    @PostMapping("/refresh")
    @Operation(summary = "Обновление Access Token", description = "Получение нового JWT токена без повторной авторизации")
    public JwtResponseDto refresh(HttpServletRequest request, HttpServletResponse response) {
        validateOrigin(request);
        String token = getRefreshTokenFromCookie(request);
        TokenPair tokenPair = refreshTokenService.refreshToken(token);

        if (tokenPair == null) {
            clearRefreshCookie(response);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh Token недействитетелен или истек");
        }

        setRefreshCookie(response, tokenPair.getRefreshToken());
        return new JwtResponseDto(tokenPair.getAccessToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Выход из аккаунта", description = "Отзыв Refresh Token пользователя")
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        validateOrigin(request);
        String token = getRefreshTokenFromCookie(request);
        refreshTokenService.revokeRefreshToken(token);
        clearRefreshCookie(response);
    }

    private String getRefreshTokenFromCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();

        if (cookies == null) {
            return null;
        }

        for (Cookie cookie : cookies) {
            if ("refreshToken".equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private void setRefreshCookie(HttpServletResponse response, String token) {
        ResponseCookie cookie = ResponseCookie.from("refreshToken", token)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Strict")
                .path("/api/v1/auth")
                .maxAge(Duration.ofDays(refreshTokenDays)).build();

        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }


    private void clearRefreshCookie(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from("refreshToken", "")
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Strict")
                .path("/api/v1/auth")
                .maxAge(0).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void validateOrigin(HttpServletRequest request) {
        String requestedWith = request.getHeader("X-Requested-With");
        String origin = request.getHeader("Origin");
        String fetchSite = request.getHeader("Sec-Fetch-Site");

        if (!"XMLHttpRequest".equals(requestedWith)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Некорректный запрос");
        }

        if (fetchSite != null && !fetchSite.equals("same-origin") && !fetchSite.equals("none")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Межсайтовый запрос запрещен");
        }

        if (origin != null && !origin.equals(allowedOrigin)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Недопустимый Origin");
        }
    }

}
