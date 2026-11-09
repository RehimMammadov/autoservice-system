package com.autoservice.gateway.exception;

public class BadLoginException extends RuntimeException {

    public BadLoginException() {
        super("Invalid username or password");
    }
}
