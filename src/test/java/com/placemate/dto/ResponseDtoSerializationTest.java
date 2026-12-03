package com.placemate.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placemate.dto.response.AuthResponse;
import com.placemate.dto.response.ErrorResponse;
import com.placemate.dto.response.UserResponse;
import com.placemate.entity.enums.UserRole;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** Guards the shape of what the API sends out: no secrets, no nulls, stable field names. */
class ResponseDtoSerializationTest {

    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    @Test
    void authResponseExposesTokenAndUserButNeverAPasswordOrHash() throws Exception {
        UserResponse user = new UserResponse(7L, "a@placemate.test", UserRole.STUDENT, "Aarav", null, LocalDateTime.now());
        String json = mapper.writeValueAsString(AuthResponse.bearer("header.payload.signature", 3600, user));
        JsonNode node = mapper.readTree(json);

        assertThat(node.get("token").asText()).isEqualTo("header.payload.signature");
        assertThat(node.get("tokenType").asText()).isEqualTo("Bearer");
        assertThat(node.get("expiresInSeconds").asLong()).isEqualTo(3600);
        assertThat(node.get("user").get("role").asText()).isEqualTo("STUDENT");
        assertThat(json.toLowerCase()).doesNotContain("password").doesNotContain("hash");
    }

    @Test
    void userResponseOmitsApprovedForNonRecruitersAndShowsItForRecruiters() throws Exception {
        UserResponse student = new UserResponse(1L, "s@placemate.test", UserRole.STUDENT, "S", null, LocalDateTime.now());
        UserResponse recruiter = new UserResponse(2L, "r@placemate.test", UserRole.RECRUITER, "R", false, LocalDateTime.now());

        assertThat(mapper.readTree(mapper.writeValueAsString(student)).has("approved")).isFalse();
        assertThat(mapper.readTree(mapper.writeValueAsString(recruiter)).get("approved").asBoolean()).isFalse();
    }

    @Test
    void tokenIsMaskedInToStringSoItCannotLeakIntoLogs() {
        AuthResponse response = AuthResponse.bearer("super.secret.token", 60, null);
        assertThat(response.toString()).doesNotContain("super.secret.token");
    }

    @Test
    void errorResponseOmitsEmptyOptionalFields() throws Exception {
        JsonNode plain = mapper.readTree(mapper.writeValueAsString(ErrorResponse.of(HttpStatus.NOT_FOUND, "nope", "/x")));
        assertThat(plain.has("fieldErrors")).isFalse();
        assertThat(plain.has("errorId")).isFalse();

        ErrorResponse full = ErrorResponse.of(HttpStatus.BAD_REQUEST, "bad", "/x")
                .withFieldErrors(List.of(new ErrorResponse.FieldViolation("email", "invalid")))
                .withErrorId("abc");
        JsonNode node = mapper.readTree(mapper.writeValueAsString(full));
        assertThat(node.get("fieldErrors").get(0).get("field").asText()).isEqualTo("email");
        assertThat(node.get("errorId").asText()).isEqualTo("abc");
    }
}
