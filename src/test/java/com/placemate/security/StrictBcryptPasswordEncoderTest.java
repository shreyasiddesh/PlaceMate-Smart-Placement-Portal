package com.placemate.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** Pure unit test of the encoder that refuses BCrypt's silent 72-byte truncation. */
class StrictBcryptPasswordEncoderTest {

    private final StrictBcryptPasswordEncoder encoder = new StrictBcryptPasswordEncoder();

    @Test
    void producesRealSaltedBcryptHashes() {
        String first = encoder.encode("Str0ng!Pass");
        String second = encoder.encode("Str0ng!Pass");

        assertThat(first).startsWith("$2").hasSize(60).isNotEqualTo("Str0ng!Pass").isNotEqualTo(second);
        assertThat(encoder.matches("Str0ng!Pass", first)).isTrue();
        assertThat(encoder.matches("Str0ng!Pasx", first)).isFalse();
    }

    @Test
    void acceptsExactlySeventyTwoBytes() {
        String password = "Aa1!" + "x".repeat(68);
        assertThat(password.getBytes(StandardCharsets.UTF_8)).hasSize(72);
        assertThat(encoder.matches(password, encoder.encode(password))).isTrue();
    }

    @Test
    void refusesToEncodeSeventyThreeBytes() {
        assertThatThrownBy(() -> encoder.encode("Aa1!" + "x".repeat(69))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void countsUtf8BytesNotCharacters() {
        String multiByte = "Aa1!" + "é".repeat(35); // only 39 characters but 74 bytes
        assertThatThrownBy(() -> encoder.encode(multiByte)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void neverMatchesALongerPasswordAgainstAHashOfItsFirst72Bytes() {
        String seventyTwo = "Aa1!" + "x".repeat(68);
        String hashFromPlainBcrypt = new BCryptPasswordEncoder().encode(seventyTwo);

        // the plain encoder is fooled by the truncation ...
        assertThat(new BCryptPasswordEncoder().matches(seventyTwo + "ANYTHING", hashFromPlainBcrypt)).isTrue();
        // ... ours is not
        assertThat(encoder.matches(seventyTwo + "ANYTHING", hashFromPlainBcrypt)).isFalse();
        assertThat(encoder.matches(seventyTwo, hashFromPlainBcrypt)).isTrue();
    }
}
