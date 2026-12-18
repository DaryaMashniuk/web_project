package com.example.photogallery.controller;

import com.example.photogallery.dto.*;
import com.example.photogallery.service.AwsAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/aws/auth")
@Tag(name = "AWS Cloud Auth (Лабораторная 10)", description = "Аутентификация через AWS DynamoDB и логирование в S3")
public class AwsAuthController {

    private final AwsAuthService authService;

    public AwsAuthController(AwsAuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "Регистрация (сохранение в AWS DynamoDB)")
    @PostMapping("/register")
    public ResponseEntity<String> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body("User successfully registered in AWS DynamoDB");
    }

    @Operation(summary = "Вход (проверка в AWS DynamoDB и лог в AWS S3)")
    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @Operation(summary = "Обновление токенов")
    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.refreshTokens(request));
    }

    @Operation(summary = "Выход из системы")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestBody RefreshTokenRequest request) {
        authService.logout(request.getRefreshToken());
        return ResponseEntity.noContent().build();
    }
}