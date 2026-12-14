package com.coworkhub.business.exception;

import lombok.Getter;

@Getter
public class BusinessRuleException extends RuntimeException {

    private final String codigo;

    public BusinessRuleException(String codigo, String message) {
        super(message);
        this.codigo = codigo;
    }
}
