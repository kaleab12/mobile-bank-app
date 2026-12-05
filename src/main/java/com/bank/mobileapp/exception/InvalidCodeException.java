package com.bank.mobileapp.exception;

public class InvalidCodeException extends RuntimeException {
    public InvalidCodeException(String message) { super(message); }
}