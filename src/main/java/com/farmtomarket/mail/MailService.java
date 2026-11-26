package com.farmtomarket.mail;

public interface MailService {

    void sendPasswordResetEmail(String email, String token);

    void sendVerificationEmail(String email, String token);
}
