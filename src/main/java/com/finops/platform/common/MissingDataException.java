package com.finops.platform.common;

public class MissingDataException extends IllegalArgumentException {

    public MissingDataException(String message) {
        super(message);
    }
}
