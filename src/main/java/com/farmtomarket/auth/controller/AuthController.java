package com.farmtomarket.auth.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.farmtomarket.auth.dto.AuthResponse;
import com.farmtomarket.auth.dto.ChangePasswordRequest;
import com.farmtomarket.auth.dto.ForgotPasswordRequest;
import com.farmtomarket.auth.dto.ForgotPasswordResponse;
import com.farmtomarket.auth.dto.LoginRequest;
import com.farmtomarket.auth.dto.LogoutRequest;
import com.farmtomarket.auth.dto.RefreshTokenRequest;
import com.farmtomarket.auth.dto.RegisterRequest;
import com.farmtomarket.auth.dto.ResetPasswordRequest;
import com.farmtomarket.auth.dto.VerifyEmailRequest;
import com.farmtomarket.auth.service.AuthService;
import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.security.CurrentUser;
import com.farmtomarket.user.dto.UserResponse;

@Tag(name = "Authentication", description = "Registration, login, token lifecycle, password recovery and profile")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final CurrentUser currentUser;

    @Operation(summary = "Register a buyer or farmer account")
    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Account registered successfully", authService.register(request)));
    }

    @Operation(summary = "Authenticate and obtain access and refresh tokens")
    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request,
                                           HttpServletRequest httpRequest) {
        AuthResponse response = authService.login(
                request,
                httpRequest.getRemoteAddr(),
                httpRequest.getHeader("User-Agent"));
        return ApiResponse.ok("Login successful", response);
    }

    @Operation(summary = "Exchange a refresh token for a new token pair (rotation)")
    @PostMapping("/refresh")
    public ApiResponse<AuthResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ApiResponse.ok("Token refreshed", authService.refresh(request.refreshToken()));
    }

    @Operation(summary = "Revoke a refresh token")
    @PostMapping("/logout")
    public ApiResponse<Void> logout(@Valid @RequestBody LogoutRequest request) {
        authService.logout(request.refreshToken());
        return ApiResponse.success("Logged out successfully");
    }

    @Operation(summary = "Request a password reset token")
    @PostMapping("/forgot-password")
    public ApiResponse<ForgotPasswordResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return ApiResponse.ok(authService.forgotPassword(request.email()));
    }

    @Operation(summary = "Reset the password using a reset token")
    @PostMapping("/reset-password")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request.token(), request.newPassword());
        return ApiResponse.success("Password has been reset successfully");
    }

    @Operation(summary = "Verify an email address")
    @PostMapping("/verify-email")
    public ApiResponse<Void> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        authService.verifyEmail(request.token());
        return ApiResponse.success("Email address verified successfully");
    }

    @Operation(summary = "Re-send the email verification token for the current user")
    @PostMapping("/resend-verification")
    public ApiResponse<Void> resendVerification() {
        authService.resendVerification(currentUser.id());
        return ApiResponse.success("Verification email resent");
    }

    @Operation(summary = "Get the authenticated user's profile and roles")
    @GetMapping("/me")
    public ApiResponse<UserResponse> me() {
        return ApiResponse.ok("Profile retrieved successfully", authService.me(currentUser.id()));
    }

    @Operation(summary = "Change the authenticated user's password")
    @PostMapping("/change-password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(currentUser.id(), request.currentPassword(), request.newPassword());
        return ApiResponse.success("Password changed successfully");
    }
}
