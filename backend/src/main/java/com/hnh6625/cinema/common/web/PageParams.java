package com.hnh6625.cinema.common.web;

import com.hnh6625.cinema.common.exception.InvalidRequestException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public record PageParams(int page, int size) {
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    public static PageParams of(int page, int size) {
        if (page < 0) {
            throw new InvalidRequestException("Page must be 0 or greater.");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new InvalidRequestException("Size must be between 1 and " + MAX_SIZE + ".");
        }
        return new PageParams(page, size);
    }

    public Pageable toPageable(Sort sort) {
        return PageRequest.of(page, size, sort);
    }
}