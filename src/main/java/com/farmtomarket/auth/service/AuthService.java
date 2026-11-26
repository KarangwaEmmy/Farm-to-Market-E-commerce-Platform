package com.farmtomarket.auth.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.farmtomarket.auth.dto.AuthResponse;
import com.farmtomarket.auth.dto.ForgotPasswordResponse;
import com.farmtomarket.auth.dto.LoginRequest;
import com.farmtomarket.auth.dto.RegisterRequest;
import com.farmtomarket.auth.entity.EmailVerificationToken;
import com.farmtomarket.auth.entity.LoginHistory;
import com.farmtomarket.auth.entity.PasswordResetToken;
import com.farmtomarket.auth.entity.RefreshToken;
import com.farmtomarket.auth.repository.EmailVerificationTokenRepository;
import com.farmtomarket.auth.repository.LoginHistoryRepository;
import com.farmtomarket.auth.repository.PasswordResetTokenRepository;
import com.farmtomarket.auth.repository.RefreshTokenRepository;
import com.farmtomarket.buyer.entity.BuyerProfile;
import com.farmtomarket.buyer.repository.BuyerProfileRepository;
import com.farmtomarket.common.enums.BuyerType;
import com.farmtomarket.common.enums.FarmerVerificationStatus;
import com.farmtomarket.common.enums.RegistrationRole;
import com.farmtomarket.common.enums.UserStatus;
import com.farmtomarket.common.exception.BusinessRuleException;
import com.farmtomarket.common.exception.ConflictException;
import com.farmtomarket.common.exception.ForbiddenOperationException;
import com.farmtomarket.common.exception.ResourceNotFoundException;
import com.farmtomarket.common.exception.UnauthorizedException;
import com.farmtomarket.config.JwtProperties;
import com.farmtomarket.config.SecurityProperties;
import com.farmtomarket.farmer.entity.FarmerProfile;
import com.farmtomarket.farmer.repository.FarmerProfileRepository;
import com.farmtomarket.mail.MailService;
import com.farmtomarket.security.CustomUserDetailsService;
import com.farmtomarket.security.JwtService;
import com.farmtomarket.security.SecureTokenService;
import com.farmtomarket.security.UserPrincipal;
import com.farmtomarket.user.dto.UserResponse;
import com.farmtomarket.user.entity.Role;
import com.farmtomarket.user.entity.User;
import com.farmtomarket.user.repository.RoleRepository;
import com.farmtomarket.user.repository.UserRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final FarmerProfileRepository farmerProfileRepository;
    private final BuyerProfileRepository buyerProfileRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final LoginHistoryRepository loginHistoryRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final SecureTokenService secureTokenService;
    private final JwtProperties jwtProperties;
    private final SecurityProperties securityProperties;
    private final MailService mailService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with this email already exists.");
        }

        Role role = roleRepository.findByCode(request.role().name())
                .orElseThrow(() -> new IllegalStateException("Role " + request.role() + " is not configured."));

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setPhone(request.phone());
        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerified(false);
        user.addRole(role);
        userRepository.save(user);

        if (request.role() == RegistrationRole.FARMER) {
            FarmerProfile farmer = new FarmerProfile();
            farmer.setUser(user);
            farmer.setBusinessName(StringUtils.hasText(request.businessName())
                    ? request.businessName().trim()
                    : user.fullName() + " Farm");
            farmer.setDistrict(request.district());
            farmer.setNationalId(request.nationalId());
            farmer.setBio(request.bio());
            farmer.setVerificationStatus(FarmerVerificationStatus.PENDING);
            farmerProfileRepository.save(farmer);
        } else {
            BuyerProfile buyer = new BuyerProfile();
            buyer.setUser(user);
            buyer.setBusinessName(request.businessName());
            buyer.setBuyerType(request.buyerType() == null ? BuyerType.HOUSEHOLD : request.buyerType());
            buyerProfileRepository.save(buyer);
        }

        issueVerificationToken(user);
        log.info("New {} account registered: {}", request.role(), email);
        return issueTokens(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request, String ipAddress, String userAgent) {
        String email = normalizeEmail(request.email());
        User user = userRepository.findDetailedByEmail(email).orElse(null);

        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            recordLogin(user, email, false, ipAddress, userAgent);
            throw new UnauthorizedException("Invalid email or password.");
        }
        if (user.getStatus() == UserStatus.SUSPENDED) {
            recordLogin(user, email, false, ipAddress, userAgent);
            throw new ForbiddenOperationException(
                    "Your account has been suspended. Please contact the platform administrator.");
        }

        recordLogin(user, email, true, ipAddress, userAgent);
        log.info("User {} logged in", email);
        return issueTokens(user);
    }

    @Transactional
    public AuthResponse refresh(String rawRefreshToken) {
        RefreshToken token = refreshTokenRepository.findByTokenHash(secureTokenService.hash(rawRefreshToken))
                .orElseThrow(() -> new UnauthorizedException("Refresh token is invalid or expired."));
        if (!token.isActive()) {
            throw new UnauthorizedException("Refresh token is invalid or expired.");
        }
        User user = userRepository.findDetailedById(token.getUser().getId())
                .orElseThrow(() -> new UnauthorizedException("Refresh token owner no longer exists."));
        if (user.getStatus() == UserStatus.SUSPENDED) {
            throw new ForbiddenOperationException("Your account has been suspended.");
        }

        token.setRevokedAt(Instant.now());
        return issueTokens(user);
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokenRepository.findByTokenHash(secureTokenService.hash(rawRefreshToken))
                .ifPresent(token -> token.setRevokedAt(Instant.now()));
    }

    @Transactional
    public ForgotPasswordResponse forgotPassword(String emailRaw) {
        String email = normalizeEmail(emailRaw);
        String rawToken = null;
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user != null) {
            rawToken = secureTokenService.generateToken();
            passwordResetTokenRepository.save(new PasswordResetToken(
                    user,
                    secureTokenService.hash(rawToken),
                    Instant.now().plus(30, ChronoUnit.MINUTES)));
            mailService.sendPasswordResetEmail(email, rawToken);
        }
        String message = "If an account with that email exists, a password reset link has been sent.";
        return new ForgotPasswordResponse(message, securityProperties.exposeAuthTokens() ? rawToken : null);
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        PasswordResetToken token = passwordResetTokenRepository
                .findByTokenHash(secureTokenService.hash(rawToken))
                .filter(t -> t.getUsedAt() == null)
                .orElseThrow(() -> new BusinessRuleException("Password reset token is invalid or has been used."));
        if (token.getExpiresAt().isBefore(Instant.now())) {
            throw new BusinessRuleException("Password reset token has expired.");
        }
        User user = token.getUser();
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        token.setUsedAt(Instant.now());
        refreshTokenRepository.revokeAllForUser(user.getId(), Instant.now());
        log.info("Password reset completed for {}", user.getEmail());
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        EmailVerificationToken token = emailVerificationTokenRepository
                .findByTokenHash(secureTokenService.hash(rawToken))
                .filter(t -> t.getUsedAt() == null)
                .orElseThrow(() -> new BusinessRuleException("Verification token is invalid or has been used."));
        if (token.getExpiresAt().isBefore(Instant.now())) {
            throw new BusinessRuleException("Verification token has expired.");
        }
        token.setUsedAt(Instant.now());
        token.getUser().setEmailVerified(true);
    }

    @Transactional
    public void resendVerification(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (user.isEmailVerified()) {
            throw new BusinessRuleException("This email address is already verified.");
        }
        issueVerificationToken(user);
    }

    @Transactional(readOnly = true)
    public UserResponse me(Long userId) {
        User user = userRepository.findDetailedById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return buildUserResponse(user);
    }

    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        User user = userRepository.findDetailedById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new BusinessRuleException("Current password is incorrect.");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        refreshTokenRepository.revokeAllForUser(userId, Instant.now());
        log.info("Password changed for {}", user.getEmail());
    }

    private AuthResponse issueTokens(User user) {
        UserPrincipal principal = CustomUserDetailsService.toPrincipal(user);
        String accessToken = jwtService.generateAccessToken(principal);
        String rawRefreshToken = secureTokenService.generateToken();
        refreshTokenRepository.save(new RefreshToken(
                user,
                secureTokenService.hash(rawRefreshToken),
                Instant.now().plus(jwtProperties.refreshTokenDays(), ChronoUnit.DAYS)));
        return new AuthResponse(
                accessToken,
                rawRefreshToken,
                "Bearer",
                jwtService.accessTokenSeconds(),
                buildUserResponse(user));
    }

    private void issueVerificationToken(User user) {
        String rawToken = secureTokenService.generateToken();
        emailVerificationTokenRepository.save(new EmailVerificationToken(
                user,
                secureTokenService.hash(rawToken),
                Instant.now().plus(2, ChronoUnit.DAYS)));
        mailService.sendVerificationEmail(user.getEmail(), rawToken);
    }

    private void recordLogin(User user, String email, boolean success, String ipAddress, String userAgent) {
        LoginHistory history = new LoginHistory();
        history.setUser(user);
        history.setEmailAttempted(email);
        history.setSuccess(success);
        history.setIpAddress(ipAddress);
        history.setUserAgent(userAgent == null || userAgent.length() <= 250 ? userAgent : userAgent.substring(0, 250));
        loginHistoryRepository.save(history);
    }

    private UserResponse buildUserResponse(User user) {
        FarmerProfile farmer = farmerProfileRepository.findByUserId(user.getId()).orElse(null);
        BuyerProfile buyer = buyerProfileRepository.findByUserId(user.getId()).orElse(null);
        return UserResponse.from(user, farmer, buyer);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
