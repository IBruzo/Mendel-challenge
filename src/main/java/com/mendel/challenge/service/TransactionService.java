package com.mendel.challenge.service;

import com.mendel.challenge.exception.TransactionNotFoundException;
import com.mendel.challenge.model.Transaction;
import com.mendel.challenge.repository.TransactionRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;

    public TransactionService(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    public void saveTransaction(long id, BigDecimal amount, String type, Long parentId) {
        Transaction transaction = new Transaction(id, amount, type, parentId);
        transactionRepository.save(transaction);
    }

    public List<Long> getTransactionIdsByType(String type) {
        return transactionRepository.findIdsByType(type);
    }

    public BigDecimal getTransitiveSum(long transactionId) {
        return transactionRepository.sumTransitiveById(transactionId)
                .orElseThrow(() -> new TransactionNotFoundException(transactionId));
    }
}
