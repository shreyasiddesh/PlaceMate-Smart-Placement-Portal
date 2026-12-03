package com.placemate.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Pure unit test of the password rules (no Spring). Non-ASCII characters use \\u escapes to stay encoding-safe. */
class PasswordPolicyTest {

    private static final String E_ACUTE = "é";            // 2 bytes in UTF-8
    private static final String EMOJI = "😀";        // 4 bytes in UTF-8, 1 code point

    // ------------------------------------------------------------------ accepted

    @ParameterizedTest
    @ValueSource(strings = {
            "Str0ng!Pass",
            "Aa1!aaaa",                 // exactly 8 characters
            "Über1!xx",            // Unicode uppercase letter is accepted as uppercase
            "Pass-w0rd_ok#",
    })
    void acceptsStrongPasswords(String password) {
        assertThat(PasswordPolicy.violations(password)).isEmpty();
        assertThat(PasswordPolicy.isStrong(password)).isTrue();
    }

    @Test
    void acceptsExactlySixtyFourCharacters() {
        assertThat(PasswordPolicy.violations("Aa1!" + "x".repeat(60))).isEmpty();
    }

    // ------------------------------------------------------------------ length

    @Test
    void rejectsSevenCharacters() {
        assertThat(PasswordPolicy.violations("Aa1!aaa")).containsExactly(PasswordPolicy.MSG_TOO_SHORT);
    }

    @Test
    void rejectsSixtyFiveCharacters() {
        assertThat(PasswordPolicy.violations("Aa1!" + "x".repeat(61))).containsExactly(PasswordPolicy.MSG_TOO_LONG);
    }

    // ------------------------------------------------------------------ character classes

    @Test
    void rejectsMissingUppercase() {
        assertThat(PasswordPolicy.violations("str0ng!pass")).containsExactly(PasswordPolicy.MSG_UPPERCASE);
    }

    @Test
    void rejectsMissingLowercase() {
        assertThat(PasswordPolicy.violations("STR0NG!PASS")).containsExactly(PasswordPolicy.MSG_LOWERCASE);
    }

    @Test
    void rejectsMissingDigit() {
        assertThat(PasswordPolicy.violations("Strong!Pass")).containsExactly(PasswordPolicy.MSG_DIGIT);
    }

    @Test
    void rejectsMissingSpecialCharacter() {
        assertThat(PasswordPolicy.violations("Str0ngPass1")).containsExactly(PasswordPolicy.MSG_SPECIAL);
    }

    @Test
    void reportsEveryBrokenRuleAtOnce() {
        assertThat(PasswordPolicy.violations("abc")).containsExactlyInAnyOrder(
                PasswordPolicy.MSG_TOO_SHORT, PasswordPolicy.MSG_UPPERCASE,
                PasswordPolicy.MSG_DIGIT, PasswordPolicy.MSG_SPECIAL);
    }

    // ------------------------------------------------------------------ whitespace

    @ParameterizedTest
    @ValueSource(strings = {
            "Str0ng! Pass",             // space
            "Str0ng!\tPass",            // tab
            "Str0ng!\nPass",            // newline
            "Str0ng! Pass",        // non-breaking space
            " Str0ng!Pass",             // leading space
            "Str0ng!Pass ",             // trailing space
    })
    void rejectsAnyWhitespace(String password) {
        assertThat(PasswordPolicy.violations(password)).containsExactly(PasswordPolicy.MSG_WHITESPACE);
    }

    // ------------------------------------------------------------------ BCrypt 72-byte limit (UTF-8)

    @Test
    void acceptsExactlySeventyTwoBytesOfMultiByteCharacters() {
        String password = "Aa1!" + E_ACUTE.repeat(34); // 4 + 68 = 72 bytes, but only 38 characters
        assertThat(password.getBytes(StandardCharsets.UTF_8)).hasSize(72);
        assertThat(PasswordPolicy.violations(password)).isEmpty();
        assertThat(PasswordPolicy.exceedsBcryptLimit(password)).isFalse();
    }

    @Test
    void rejectsSeventyFourBytesEvenThoughCharacterCountIsFine() {
        String password = "Aa1!" + E_ACUTE.repeat(35); // 4 + 70 = 74 bytes, 39 characters
        assertThat(password.codePointCount(0, password.length())).isLessThanOrEqualTo(PasswordPolicy.MAX_LENGTH);
        assertThat(PasswordPolicy.violations(password)).containsExactly(PasswordPolicy.MSG_TOO_MANY_BYTES);
        assertThat(PasswordPolicy.exceedsBcryptLimit(password)).isTrue();
    }

    @Test
    void emojiCountAsOneCharacterButFourBytes() {
        String ok = "Aa1" + EMOJI.repeat(17);          // 3 + 68 = 71 bytes, 20 characters, emoji = special
        String tooBig = "Aa1" + EMOJI.repeat(18);      // 3 + 72 = 75 bytes
        assertThat(PasswordPolicy.violations(ok)).isEmpty();
        assertThat(PasswordPolicy.violations(tooBig)).containsExactly(PasswordPolicy.MSG_TOO_MANY_BYTES);
    }

    // ------------------------------------------------------------------ email local part

    @Test
    void detectsEmailLocalPartCaseInsensitively() {
        assertThat(PasswordPolicy.containsEmailLocalPart("My-JOHN.DOE-1!", "john.doe@placemate.test")).isTrue();
        assertThat(PasswordPolicy.containsEmailLocalPart("john.doe", "John.Doe@placemate.test")).isTrue();
    }

    @Test
    void acceptsPasswordWithoutTheEmailName() {
        assertThat(PasswordPolicy.containsEmailLocalPart("Str0ng!Pass", "john.doe@placemate.test")).isFalse();
        // the domain part is not forbidden, only the name before the @
        assertThat(PasswordPolicy.containsEmailLocalPart("Placemate#1x", "john.doe@placemate.test")).isFalse();
    }

    @Test
    void ignoresVeryShortEmailNames() {
        assertThat(PasswordPolicy.containsEmailLocalPart("Abc1!defgh", "ab@placemate.test")).isFalse();
        assertThat(PasswordPolicy.containsEmailLocalPart("Abc1!defgh", "abc@placemate.test")).isTrue();
    }

    @Test
    void emailCheckIsNullSafe() {
        assertThat(PasswordPolicy.containsEmailLocalPart(null, "john.doe@x.com")).isFalse();
        assertThat(PasswordPolicy.containsEmailLocalPart("Str0ng!Pass", null)).isFalse();
    }

    // ------------------------------------------------------------------ misc

    @Test
    void nullPasswordIsReportedAsRequired() {
        assertThat(PasswordPolicy.violations(null)).containsExactly(PasswordPolicy.MSG_REQUIRED);
    }

    @Test
    void messagesNeverRevealThePassword() {
        String password = "Secr3t-Pa55 word";
        PasswordPolicy.violations(password).forEach(message -> assertThat(message).doesNotContain("Secr3t"));
    }
}
