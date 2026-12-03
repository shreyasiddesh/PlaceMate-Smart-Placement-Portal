package com.placemate.dto.response;

import java.util.List;
import org.springframework.data.domain.Page;

/** Our own JSON shape for a page of results (Spring's PageImpl is not meant to be serialised directly). */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
