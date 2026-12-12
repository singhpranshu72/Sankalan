package com.playground.exception;

/** All code-execution slots are in use (HTTP 429). */
public class TooBusyException extends RuntimeException {
    public TooBusyException(String message) {
        super(message);
    }
}
