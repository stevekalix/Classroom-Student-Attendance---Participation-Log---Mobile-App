package com.classtrack;

import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Pattern;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties={"spring.mail.username=mailer@example.test","spring.mail.password=test-only"})
@AutoConfigureMockMvc
class RecoveryIntegrationTest extends IsolatedMySqlTest {
    private static final String AUTH = "/api/v1/auth/";
    private static final String ORIGINAL = "Initial9!";
    private static final String NEW_PASSWORD = "Change7!";
    private final String email = UUID.randomUUID() + "@example.test";
    private final String client = UUID.randomUUID().toString();
    private final BlockingQueue<SimpleMailMessage> inbox = new LinkedBlockingQueue<>();
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate sql;
    @MockitoBean JavaMailSender sender;

    @BeforeEach void captureMail() {
        doAnswer(invocation -> inbox.add(invocation.getArgument(0, SimpleMailMessage.class)))
                .when(sender).send(any(SimpleMailMessage.class));
    }

    private JsonNode postAuth(String route, Map<String,String> body, int expected) throws Exception {
        return json.readTree(mvc.perform(post(AUTH + route).with(r -> { r.setRemoteAddr(client); return r; })
                .contentType("application/json").content(json.writeValueAsBytes(body)))
                .andExpect(status().is(expected)).andReturn().getResponse().getContentAsString());
    }
    private String register() throws Exception {
        return postAuth("register", Map.of("fullName","Teacher","email",email,"password",ORIGINAL),201)
                .path("data").path("token").asString();
    }
    private String readCode() throws Exception {
        var message = inbox.poll(5, TimeUnit.SECONDS);
        assertNotNull(message);
        assertArrayEquals(new String[]{email},message.getTo());
        assertEquals("mailer@example.test",message.getFrom());
        assertTrue(message.getText().contains("5 minutes"));
        var match = Pattern.compile("\\b[0-9]{6}\\b").matcher(message.getText());
        assertTrue(match.find());
        return match.group();
    }
    private void request() throws Exception { postAuth("forgot-password",Map.of("email",email),200); }
    private JsonNode verify(String code, int status) throws Exception {
        return postAuth("verify-otp", Map.of("email",email,"otp",code),status);
    }
    private String token() throws Exception {
        request();
        return verify(readCode(),200).path("data").path("resetToken").asString();
    }
    private Map<String,String> reset(String token, String password, String confirm) {
        return Map.of("resetToken",token,"newPassword",password,"confirmPassword",confirm);
    }
    private void age(String column) {
        sql.update("UPDATE password_reset_tokens SET " + column + "=UTC_TIMESTAMP(6)-INTERVAL 2 HOUR " +
                "WHERE user_id=(SELECT id FROM teachers WHERE email=?)", email);
    }

    @Test void registeredAndUnknownAddressesHaveTheSameResponsesAndCooldown() throws Exception {
        register();
        var known = postAuth("forgot-password",Map.of("email",email),200);
        readCode();
        var unknown = Map.of("email", UUID.randomUUID()+"@example.test");
        assertEquals(known, postAuth("forgot-password",unknown,200));
        assertEquals(postAuth("resend-otp",Map.of("email",email),429),postAuth("resend-otp",unknown,429));
        assertTrue(known.path("data").isNull());
        assertNull(inbox.poll(150,TimeUnit.MILLISECONDS));
    }

    @Test void failedGuessesSurviveTransactionsAndLockTheChallenge() throws Exception {
        register();
        request();
        var code = readCode();
        String wrong = code.equals("000000") ? "000001" : "000000";
        for (int i=1; i<5; i++) assertEquals("INVALID_OTP",verify(wrong,400).path("code").asString());
        assertEquals("OTP_ATTEMPTS_EXCEEDED",verify(wrong,429).path("code").asString());
        assertEquals("OTP_ATTEMPTS_EXCEEDED",verify(code,429).path("code").asString());
    }

    @Test void resendReplacesCodeAndEnforcesHourlyCap() throws Exception {
        register();
        request();
        String first = readCode();
        age("last_sent_at");
        postAuth("resend-otp",Map.of("email",email),200);
        String next = readCode();
        assertNotEquals(first,next);
        verify(first,400);
        String oldToken = verify(next,200).path("data").path("resetToken").asString();
        for(int i=2; i<5; i++) {
            age("last_sent_at");
            postAuth("resend-otp",Map.of("email",email),200);
            readCode();
        }
        postAuth("reset-password",reset(oldToken, NEW_PASSWORD, NEW_PASSWORD),400);
        age("last_sent_at");
        assertEquals("EMAIL_RATE_LIMITED",postAuth("forgot-password",Map.of("email",email),429).path("code").asString());
    }

    @Test void expiredCodeAndTokenAreRejected() throws Exception {
        register();
        request();
        var code = readCode();
        age("otp_expires_at");
        assertEquals("OTP_EXPIRED",verify(code,400).path("code").asString());
        age("last_sent_at");
        String token = token();
        age("reset_token_expires_at");
        assertEquals("INVALID_RESET_TOKEN",postAuth("reset-password",reset(token,NEW_PASSWORD,NEW_PASSWORD),400).path("code").asString());
    }

    @Test void resetValidatesAndConsumesTokenOnceAndRevokesExistingSessions() throws Exception {
        String jwt = register();
        var signingKey = io.jsonwebtoken.security.Keys.hmacShaKeyFor(IsolatedMySqlTest.SIGNING_KEY.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String legacy = io.jsonwebtoken.Jwts.builder().issuer("classtrack").subject(email)
                .expiration(new Date(System.currentTimeMillis() + 60_000)).signWith(signingKey).compact();
        mvc.perform(get(AUTH+"me").header("Authorization","Bearer "+legacy)).andExpect(status().isOk());
        request();
        String code = readCode();
        String token = verify(code,200).path("data").path("resetToken").asString();
        verify(code,400);
        postAuth("reset-password",reset("A".repeat(43),NEW_PASSWORD,NEW_PASSWORD),400);
        postAuth("reset-password",reset(token,NEW_PASSWORD,ORIGINAL),400);
        postAuth("reset-password",reset(token,"Weak1234","Weak1234"),400);
        assertEquals("PASSWORD_UNCHANGED",postAuth("reset-password",reset(token,ORIGINAL,ORIGINAL),400).path("code").asString());
        var body = reset(token,NEW_PASSWORD,NEW_PASSWORD);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var start = new CountDownLatch(1);
            Callable<Integer> useToken = () -> {
                start.await();
                return mvc.perform(post(AUTH+"reset-password").contentType("application/json")
                        .content(json.writeValueAsBytes(body))).andReturn().getResponse().getStatus();
            };
            var a = pool.submit(useToken);
            var b = pool.submit(useToken);
            start.countDown();
            assertEquals(List.of(200,400),java.util.stream.Stream.of(a.get(10,TimeUnit.SECONDS),b.get(10,TimeUnit.SECONDS)).sorted().toList());
        }
        postAuth("reset-password",body,400);
        mvc.perform(get(AUTH+"me").header("Authorization","Bearer "+jwt)).andExpect(status().isUnauthorized());
        mvc.perform(get(AUTH+"me").header("Authorization","Bearer "+legacy)).andExpect(status().isUnauthorized());
        postAuth("login",Map.of("email",email,"password",ORIGINAL),401);
        var fresh = postAuth("login",Map.of("email",email,"password",NEW_PASSWORD),200).path("data").path("token").asString();
        mvc.perform(get(AUTH+"me").header("Authorization","Bearer "+fresh)).andExpect(status().isOk());
    }

    @Test void limitsRecoveryBySourceAcrossAddresses() throws Exception {
        for(int i=0;i<20;i++) postAuth("verify-otp",Map.of("email",UUID.randomUUID()+"@example.test","otp","000000"),400);
        assertEquals("RATE_LIMITED",postAuth("forgot-password",Map.of("email",email),429).path("code").asString());
    }
}
