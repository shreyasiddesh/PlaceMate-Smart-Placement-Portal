package com.placemate.service;

import com.placemate.dto.request.ChangePasswordRequest;
import com.placemate.dto.request.LoginRequest;
import com.placemate.dto.request.RegisterRecruiterRequest;
import com.placemate.dto.request.RegisterStudentRequest;
import com.placemate.dto.response.AuthResponse;
import com.placemate.dto.response.UserResponse;

/** Business operations around accounts. Controllers call this interface and contain no logic themselves. */
public interface AuthService {

    UserResponse registerStudent(RegisterStudentRequest request);

    /** Creates the recruiter as NOT approved; an admin must approve before jobs can be posted. */
    UserResponse registerRecruiter(RegisterRecruiterRequest request);

    AuthResponse login(LoginRequest request);

    UserResponse getCurrentUser(Long userId);

    void changePassword(Long userId, ChangePasswordRequest request);
}
