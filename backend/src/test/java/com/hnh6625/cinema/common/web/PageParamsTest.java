package com.hnh6625.cinema.common.web;

import com.hnh6625.cinema.common.exception.InvalidRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class PageParamsTest {
    @Test
    void of_acceptsSmallestAndLargestValidValues() {
        assertThatCode(() -> PageParams.of(0, 1)).doesNotThrowAnyException();
        assertThatCode(() -> PageParams.of(0, 100)).doesNotThrowAnyException();
    }

    @Test
    void of_rejectsNegativePage() {
        assertThatThrownBy(() -> PageParams.of(-1, 20)).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void of_rejectsSizeBelowOne() {
        assertThatThrownBy(() -> PageParams.of(0, 0)).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void of_rejectsSizeAboveMaximum() {
        assertThatThrownBy(() -> PageParams.of(0, 101)).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void toPageable_keepsPageSizeAndSort() {
        Pageable pageable = PageParams.of(2, 20).toPageable(Sort.by("title"));

        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(20);
        assertThat(pageable.getSort()).isEqualTo(Sort.by("title"));
    }
}