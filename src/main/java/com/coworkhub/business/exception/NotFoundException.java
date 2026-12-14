package com.coworkhub.business.exception;

import lombok.Getter;

@Getter
public class NotFoundException extends RuntimeException {

    private final String codigo = "NOT_FOUND";

    public NotFoundException(String message) {
        super(message);
    }
}
