package com.playground.exception;

/** The request is understood but not allowed, e.g. wrong admin registration key (HTTP 403). */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
