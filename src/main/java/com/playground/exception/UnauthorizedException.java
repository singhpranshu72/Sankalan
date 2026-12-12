package com.playground.exception;

/** Authentication failed, e.g. wrong password or wrong login tab (HTTP 401). */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
