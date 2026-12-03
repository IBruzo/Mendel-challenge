package com.mendel.challenge.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mendel.challenge.exception.CyclicTransactionException;
import com.mendel.challenge.model.Transaction;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class InMemoryTransactionRepositoryTest {

    private InMemoryTransactionRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemoryTransactionRepository();
    }

    @Test
    void savesAndFindsTransactionById() {
        Transaction transaction = new Transaction(10L, new BigDecimal("5000"), "cars", null);

        repository.save(transaction);

        assertThat(repository.findById(10L)).contains(transaction);
    }

    @Test
    void overwritesExistingTransactionOnUpsert() {
        repository.save(new Transaction(10L, new BigDecimal("5000"), "cars", null));
        Transaction updated = new Transaction(10L, new BigDecimal("7500.50"), "shopping", 1L);

        repository.save(updated);

        assertThat(repository.findById(10L)).contains(updated);
    }

    @Test
    void allowsOutOfOrderParentReference() {
        Transaction child = new Transaction(11L, new BigDecimal("10000"), "shopping", 10L);
        Transaction parent = new Transaction(10L, new BigDecimal("5000"), "cars", null);

        repository.save(child);
        repository.save(parent);

        assertThat(repository.findById(11L)).contains(child);
        assertThat(repository.findById(10L)).contains(parent);
    }

    @Test
    void allowsNegativeAndZeroAmountsWithExactPrecision() {
        Transaction refund = new Transaction(1L, new BigDecimal("-12.34"), "refund", null);
        Transaction zero = new Transaction(2L, BigDecimal.ZERO, "auth", null);

        repository.save(refund);
        repository.save(zero);

        assertThat(repository.findById(1L).orElseThrow().amount()).isEqualByComparingTo("-12.34");
        assertThat(repository.findById(2L).orElseThrow().amount()).isEqualByComparingTo("0");
    }

    @Test
    void rejectsSelfReferencingTransaction() {
        Transaction selfParent = new Transaction(10L, new BigDecimal("100"), "cars", 10L);

        assertThatThrownBy(() -> repository.save(selfParent))
                .isInstanceOf(CyclicTransactionException.class);
        assertThat(repository.findById(10L)).isEmpty();
    }

    @Test
    void rejectsTwoNodeCycleAndPreservesExistingState() {
        Transaction first = new Transaction(10L, new BigDecimal("100"), "cars", null);
        Transaction second = new Transaction(11L, new BigDecimal("200"), "shopping", 10L);
        repository.save(first);
        repository.save(second);

        Transaction cyclicUpdate = new Transaction(10L, new BigDecimal("100"), "cars", 11L);

        assertThatThrownBy(() -> repository.save(cyclicUpdate))
                .isInstanceOf(CyclicTransactionException.class);
        assertThat(repository.findById(10L)).contains(first);
    }

    @Test
    void rejectsMultiHopCycle() {
        repository.save(new Transaction(10L, new BigDecimal("100"), "cars", null));
        repository.save(new Transaction(11L, new BigDecimal("200"), "shopping", 10L));
        repository.save(new Transaction(12L, new BigDecimal("300"), "shopping", 11L));

        Transaction cyclicUpdate = new Transaction(10L, new BigDecimal("100"), "cars", 12L);

        assertThatThrownBy(() -> repository.save(cyclicUpdate))
                .isInstanceOf(CyclicTransactionException.class);
    }

    @Test
    void findsTransactionIdsByType() {
        repository.save(new Transaction(10L, new BigDecimal("5000"), "cars", null));
        repository.save(new Transaction(11L, new BigDecimal("10000"), "shopping", 10L));
        repository.save(new Transaction(12L, new BigDecimal("5000"), "shopping", 11L));

        assertThat(repository.findIdsByType("cars")).containsExactly(10L);
        assertThat(repository.findIdsByType("shopping")).containsExactly(11L, 12L);
        assertThat(repository.findIdsByType("unknown")).isEmpty();
    }

    @Test
    void updatesTypeIndexWhenTransactionTypeChangesOnUpsert() {
        repository.save(new Transaction(10L, new BigDecimal("5000"), "cars", null));
        repository.save(new Transaction(10L, new BigDecimal("5000"), "travel", null));

        assertThat(repository.findIdsByType("cars")).isEmpty();
        assertThat(repository.findIdsByType("travel")).containsExactly(10L);
    }

    @Test
    void sumsTransitivelyConnectedTransactionsAndReturnsEmptyWhenMissing() {
        repository.save(new Transaction(10L, new BigDecimal("5000"), "cars", null));
        repository.save(new Transaction(11L, new BigDecimal("10000"), "shopping", 10L));
        repository.save(new Transaction(12L, new BigDecimal("5000"), "shopping", 11L));

        assertThat(repository.sumTransitiveById(10L)).get().usingComparator(BigDecimal::compareTo).isEqualTo(new BigDecimal("20000"));
        assertThat(repository.sumTransitiveById(11L)).get().usingComparator(BigDecimal::compareTo).isEqualTo(new BigDecimal("15000"));
        assertThat(repository.sumTransitiveById(12L)).get().usingComparator(BigDecimal::compareTo).isEqualTo(new BigDecimal("5000"));
        assertThat(repository.sumTransitiveById(999L)).isEmpty();
    }

    @Test
    void sumsDeepChainIterativelyWithoutStackOverflow() {
        int chainLength = 10_000;
        repository.save(new Transaction(1L, BigDecimal.ONE, "chain", null));
        for (long i = 2; i <= chainLength; i++) {
            repository.save(new Transaction(i, BigDecimal.ONE, "chain", i - 1));
        }

        assertThat(repository.sumTransitiveById(1L))
                .get()
                .usingComparator(BigDecimal::compareTo)
                .isEqualTo(BigDecimal.valueOf(chainLength));
    }

    @Test
    void propagatesPreAccumulatedOutOfOrderChildrenWhenMiddleNodeArrives() {
        repository.save(new Transaction(12L, new BigDecimal("5000"), "shopping", 11L));
        repository.save(new Transaction(10L, new BigDecimal("1000"), "cars", null));
        repository.save(new Transaction(11L, new BigDecimal("2000"), "shopping", 10L));

        assertThat(repository.sumTransitiveById(10L)).get().usingComparator(BigDecimal::compareTo).isEqualTo(new BigDecimal("8000"));
        assertThat(repository.sumTransitiveById(11L)).get().usingComparator(BigDecimal::compareTo).isEqualTo(new BigDecimal("7000"));
        assertThat(repository.sumTransitiveById(12L)).get().usingComparator(BigDecimal::compareTo).isEqualTo(new BigDecimal("5000"));
    }

    @Test
    void movesEntireSubtreeSumOnReparentingWithAmountChange() {
        repository.save(new Transaction(1L, new BigDecimal("100"), "rootA", null));
        repository.save(new Transaction(2L, new BigDecimal("200"), "rootB", null));
        repository.save(new Transaction(3L, new BigDecimal("50"), "mid", 1L));
        repository.save(new Transaction(4L, new BigDecimal("25"), "leaf", 3L));

        repository.save(new Transaction(3L, new BigDecimal("80"), "mid", 2L));

        assertThat(repository.sumTransitiveById(1L)).get().usingComparator(BigDecimal::compareTo).isEqualTo(new BigDecimal("100"));
        assertThat(repository.sumTransitiveById(2L)).get().usingComparator(BigDecimal::compareTo).isEqualTo(new BigDecimal("305"));
        assertThat(repository.sumTransitiveById(3L)).get().usingComparator(BigDecimal::compareTo).isEqualTo(new BigDecimal("105"));
        assertThat(repository.sumTransitiveById(4L)).get().usingComparator(BigDecimal::compareTo).isEqualTo(new BigDecimal("25"));
    }

    @Test
    void cleansPhantomParentSumWhenOutOfOrderChildReparentsBeforeParentArrives() {
        repository.save(new Transaction(11L, new BigDecimal("500"), "shopping", 10L));
        repository.save(new Transaction(11L, new BigDecimal("500"), "shopping", null));
        repository.save(new Transaction(10L, new BigDecimal("100"), "cars", null));

        assertThat(repository.sumTransitiveById(10L)).get().usingComparator(BigDecimal::compareTo).isEqualTo(new BigDecimal("100"));
        assertThat(repository.sumTransitiveById(11L)).get().usingComparator(BigDecimal::compareTo).isEqualTo(new BigDecimal("500"));
    }

    @Test
    void returnsZeroSumWhenTransactionAndChildrenCancelOut() {
        repository.save(new Transaction(1L, new BigDecimal("100"), "charge", null));
        repository.save(new Transaction(2L, new BigDecimal("-100"), "refund", 1L));

        assertThat(repository.sumTransitiveById(1L)).get().usingComparator(BigDecimal::compareTo).isEqualTo(BigDecimal.ZERO);
    }
}
