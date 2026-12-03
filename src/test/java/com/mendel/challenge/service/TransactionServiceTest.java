package com.mendel.challenge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mendel.challenge.exception.TransactionNotFoundException;
import com.mendel.challenge.repository.InMemoryTransactionRepository;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TransactionServiceTest {

    private TransactionService service;

    @BeforeEach
    void setUp() {
        service = new TransactionService(new InMemoryTransactionRepository());
    }

    @Test
    void savesQueriesByTypeAndComputesTransitiveSum() {
        service.saveTransaction(10L, new BigDecimal("5000"), "cars", null);
        service.saveTransaction(11L, new BigDecimal("10000"), "shopping", 10L);

        assertThat(service.getTransactionIdsByType("cars")).containsExactly(10L);
        assertThat(service.getTransactionIdsByType("shopping")).containsExactly(11L);
        assertThat(service.getTransitiveSum(10L)).isEqualByComparingTo("15000");
    }

    @Test
    void throwsNotFoundWhenSummingUnknownTransaction() {
        assertThatThrownBy(() -> service.getTransitiveSum(999L))
                .isInstanceOf(TransactionNotFoundException.class)
                .hasMessageContaining("999");
    }
}
