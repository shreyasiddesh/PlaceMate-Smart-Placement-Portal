package com.placemate.entity.enums;

/** Role of an account. Stored in users.role as text; Spring Security will use ROLE_<name> in Phase 2. */
public enum UserRole {
    STUDENT,
    RECRUITER,
    ADMIN
}
