package com.diet.dietrx.service;

public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) { super(message); }
}
