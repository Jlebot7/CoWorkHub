package com.coworkhub.business.exception;

import lombok.Getter;

@Getter
public class ForbiddenException extends RuntimeException {

    private final String codigo = "RN-13";

    public ForbiddenException(String message) {
        super(message);
    }
}
