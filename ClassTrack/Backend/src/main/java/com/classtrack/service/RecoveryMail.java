package com.classtrack.service;

import com.classtrack.config.RecoveryConfig.Settings;
import com.classtrack.exception.ApiException;
import jakarta.annotation.PreDestroy;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import java.util.concurrent.*;

@Service
public class RecoveryMail {
    private final JavaMailSender sender;
    private final Settings settings;
    private final ApplicationEventPublisher events;
    private final boolean configured;
    private final ThreadPoolExecutor deliveries = new ThreadPoolExecutor(1, 2, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(128), Thread.ofPlatform().daemon().name("recovery-mail-", 0).factory());

    public RecoveryMail(JavaMailSender sender, Settings settings, ApplicationEventPublisher events,
                        @Value("${spring.mail.username}") String username, @Value("${spring.mail.password}") String password) {
        this.sender = sender;
        this.settings = settings;
        this.events = events;
        configured = !username.isBlank() && !password.isBlank() && !settings.from().isBlank();
    }

    public void requireConfigured() {
        if (!configured) throw new ApiException(503, "MAIL_UNAVAILABLE", "Email delivery is unavailable. Try again later.");
    }

    // Keep the code in memory until transaction commit. Never serialize the event or log mail exceptions.
    public void enqueue(String email, String code) {
        events.publishEvent(new Delivery(email, code));
    }
    static final class Delivery {
        final String email, code;
        Delivery(String email, String code) { this.email = email; this.code = code; }
    }

    @TransactionalEventListener
    public void afterCommit(Delivery delivery) {
        try { deliveries.execute(() -> send(delivery)); }
        catch (RejectedExecutionException e) { reportFailure(); }
    }

    private void send(Delivery delivery) {
        try {
            var message = new SimpleMailMessage();
            message.setFrom(settings.from());
            message.setTo(delivery.email);
            message.setSubject("ClassTrack – Password Reset Verification Code");
            message.setText("Your ClassTrack password reset verification code is " + delivery.code +
                    ". It expires in " + settings.otpExpirationMinutes() + " minutes. Never share this code. " +
                    "If you did not request a password reset, ignore this email.");
            sender.send(message);
        } catch (RuntimeException e) { reportFailure(); }
    }
    private void reportFailure() {
        LoggerFactory.getLogger(RecoveryMail.class).warn("Password recovery email delivery failed. Check SMTP and delivery capacity.");
    }
    @PreDestroy public void close() { deliveries.shutdown(); }
}
