package com.coworkhub.business.exception;

public class TooManyRequestsException extends RuntimeException {

    private final String codigo;

    public TooManyRequestsException(String message) {
        super(message);
        this.codigo = "RATE_LIMIT";
    }

    public String getCodigo() {
        return codigo;
    }
}
