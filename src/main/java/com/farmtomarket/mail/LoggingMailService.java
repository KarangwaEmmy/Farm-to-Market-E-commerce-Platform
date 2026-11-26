package com.farmtomarket.mail;

import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;

/**
 * Development mail adapter. It logs the message instead of sending it so the
 * password-reset and verification flows can be demonstrated without an SMTP
 * server. A real provider can implement {@link MailService} later without
 * touching the authentication module.
 */
@Slf4j
@Service
public class LoggingMailService implements MailService {

    @Override
    public void sendPasswordResetEmail(String email, String token) {
        log.info("SIMULATED EMAIL to {} :: password reset token={}", email, token);
    }

    @Override
    public void sendVerificationEmail(String email, String token) {
        log.info("SIMULATED EMAIL to {} :: email verification token={}", email, token);
    }
}
