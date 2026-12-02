package com.mendel.challenge.exception;

public class CyclicTransactionException extends RuntimeException {

    public CyclicTransactionException(long transactionId, long parentId) {
        super("Transaction " + transactionId + " cannot reference parent " + parentId + " because it creates a cycle");
    }
}
