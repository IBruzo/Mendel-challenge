package com.mendel.challenge.repository;

import com.mendel.challenge.model.Transaction;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository {

    void save(Transaction transaction);

    Optional<Transaction> findById(long id);

    List<Long> findIdsByType(String type);

    Optional<BigDecimal> sumTransitiveById(long id);
}
