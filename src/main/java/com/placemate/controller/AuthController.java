package com.placemate.controller;

import com.placemate.dto.request.ChangePasswordRequest;
import com.placemate.dto.request.LoginRequest;
import com.placemate.dto.request.RegisterRecruiterRequest;
import com.placemate.dto.request.RegisterStudentRequest;
import com.placemate.dto.response.AuthResponse;
import com.placemate.dto.response.MessageResponse;
import com.placemate.dto.response.UserResponse;
import com.placemate.security.AuthenticatedUser;
import com.placemate.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP layer for accounts: it only reads the request, calls AuthService and picks the status code.
 *
 * @RestController = @Controller + @ResponseBody (return values are written as JSON).
 * @RequestBody    converts the JSON body into the DTO; @Valid runs the Bean Validation rules on it
 *                 (failures become a 400 through GlobalExceptionHandler).
 * @AuthenticationPrincipal injects the logged-in user that JwtAuthFilter put into the SecurityContext.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** Public. There is deliberately no admin registration endpoint. */
    @PostMapping("/register/student")
    public ResponseEntity<UserResponse> registerStudent(@Valid @RequestBody RegisterStudentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerStudent(request));
    }

    /** Public. The recruiter cannot post jobs until an admin approves the account. */
    @PostMapping("/register/recruiter")
    public ResponseEntity<UserResponse> registerRecruiter(@Valid @RequestBody RegisterRecruiterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerRecruiter(request));
    }

    /** Public. */
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public UserResponse me(@AuthenticationPrincipal AuthenticatedUser user) {
        return authService.getCurrentUser(user.getId());
    }

    @PutMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    public MessageResponse changePassword(@AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(user.getId(), request);
        return new MessageResponse("Password changed successfully");
    }
}
