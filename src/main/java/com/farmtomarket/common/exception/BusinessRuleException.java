package com.farmtomarket.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Raised when a request is syntactically valid but violates a business rule,
 * for example insufficient stock or an invalid state transition (422).
 */
public class BusinessRuleException extends ApiException {

    public BusinessRuleException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, message);
    }
}
