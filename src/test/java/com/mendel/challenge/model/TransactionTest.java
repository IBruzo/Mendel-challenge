package com.mendel.challenge.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class TransactionTest {

    @Test
    void createsTransactionWithValidFields() {
        Transaction transaction = new Transaction(10L, new BigDecimal("-25.50"), "refund", 1L);

        assertThat(transaction.id()).isEqualTo(10L);
        assertThat(transaction.amount()).isEqualByComparingTo("-25.50");
        assertThat(transaction.type()).isEqualTo("refund");
        assertThat(transaction.parentId()).isEqualTo(1L);
    }

    @Test
    void rejectsNullAmount() {
        assertThatThrownBy(() -> new Transaction(10L, null, "cars", null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("amount");
    }

    @Test
    void rejectsNullOrBlankType() {
        assertThatThrownBy(() -> new Transaction(10L, BigDecimal.TEN, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("type");

        assertThatThrownBy(() -> new Transaction(10L, BigDecimal.TEN, "   ", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("type");
    }
}
