package com.placemate.dto.response;

/** A company as shown in the admin's "create job" dropdown. */
public record CompanyResponse(Long id, String name, boolean verified) {
}
