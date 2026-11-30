package com.trinet.hw.bss.datasetup.dto.common;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** The one envelope for every collection: the rows of this page and where the page sits. */
public record PageResponse<T>(List<T> content, PageInfo page) {

    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(page.getContent(),
                new PageInfo(page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages()));
    }

    public static <S, T> PageResponse<T> of(Page<S> page, Function<S, T> mapper) {
        return new PageResponse<>(page.getContent().stream().map(mapper).toList(),
                new PageInfo(page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages()));
    }

    /** One page of a list that is already in memory (collections bounded by one cohort or one setup). */
    public static <T> PageResponse<T> of(List<T> all, Pageable pageable) {
        int size = pageable.isPaged() ? pageable.getPageSize() : Math.max(all.size(), 1);
        int number = pageable.isPaged() ? pageable.getPageNumber() : 0;
        int from = Math.min(number * size, all.size());
        int to = Math.min(from + size, all.size());
        int pages = (int) Math.ceil(all.size() / (double) size);
        return new PageResponse<>(List.copyOf(all.subList(from, to)), new PageInfo(number, size, all.size(), pages));
    }
}
