package com.classtrack;

import com.classtrack.dto.request.StrongPassword;
import com.classtrack.service.RecoverySecrets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecoveryUnitTest {
    @Test void passwordPolicyChecksEachRequirementAndBCryptByteLimit() {
        var policy = new StrongPassword.Validator();
        for (String value : new String[]{"Aa1!", "abcdefgh1!", "ABCDEFGH1!", "Abcdefgh!", "Abcdefg1", "Ab1!"+"é".repeat(35)})
            assertFalse(policy.isValid(value,null));
        assertTrue(policy.isValid("Abcdef1!",null));
        assertTrue(policy.isValid("Ab1!"+"é".repeat(34),null));
    }

    @Test void recoveryDigestsAreKeyedAndBoundToPurposeAndAddress() {
        var secrets = new RecoverySecrets("test recovery key");
        var code = secrets.code();
        assertTrue(code.matches("[0-9]{6}"));
        assertEquals(43,secrets.token().length());
        var hash = secrets.digest("otp/a",code);
        assertNotEquals(hash,secrets.digest("otp/b",code));
        assertNotEquals(hash,secrets.digest("token",code));
        assertNotEquals(hash,new RecoverySecrets("other key").digest("otp/a",code));
    }
}
