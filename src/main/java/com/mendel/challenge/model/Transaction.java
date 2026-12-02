package com.mendel.challenge.model;

import java.math.BigDecimal;
import java.util.Objects;

public record Transaction(long id, BigDecimal amount, String type, Long parentId) {

    public Transaction {
        Objects.requireNonNull(amount, "amount must not be null");
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("type must not be blank");
        }
    }
}
