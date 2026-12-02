package com.mendel.challenge.exception;

public class TransactionNotFoundException extends RuntimeException {

    public TransactionNotFoundException(long transactionId) {
        super("Transaction " + transactionId + " was not found");
    }
}
