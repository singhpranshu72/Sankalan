package com.playground.exception;

/** The code execution engine (e.g. the Judge0 server) can't be reached or failed. Maps to HTTP 503. */
public class EngineUnavailableException extends RuntimeException {
    public EngineUnavailableException(String message) {
        super(message);
    }

    public EngineUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
