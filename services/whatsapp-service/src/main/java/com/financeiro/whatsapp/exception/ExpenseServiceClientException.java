package com.financeiro.whatsapp.exception;

public class ExpenseServiceClientException extends RuntimeException {

    public ExpenseServiceClientException(String message, Throwable cause) {
        super(message, cause);
    }

    public ExpenseServiceClientException(String message) {
        super(message);
    }
}
