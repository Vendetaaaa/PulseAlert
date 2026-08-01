package com.pulsealert.common.exception;

public class ERCapacityExceededException extends RuntimeException {

    public ERCapacityExceededException(String message) {
        super(message);
    }

    public ERCapacityExceededException(String message, Throwable cause) {
        super(message, cause);
    }
}
