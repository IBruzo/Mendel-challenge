package com.mendel.challenge.repository;

import com.mendel.challenge.exception.CyclicTransactionException;
import com.mendel.challenge.model.Transaction;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryTransactionRepository implements TransactionRepository {

    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    private final Map<Long, Transaction> transactionsById = new HashMap<>();
    private final Map<String, Set<Long>> idsByType = new HashMap<>();
    private final Map<Long, BigDecimal> subtreeSumById = new HashMap<>();

    @Override
    public void save(Transaction transaction) {
        lock.writeLock().lock();
        try {
            validateNoCycle(transaction.id(), transaction.parentId());
            Transaction existing = transactionsById.get(transaction.id());
            if (existing != null) {
                removeFromIndex(idsByType, existing.type(), existing.id());
            }
            transactionsById.put(transaction.id(), transaction);
            idsByType.computeIfAbsent(transaction.type(), ignored -> new LinkedHashSet<>())
                    .add(transaction.id());
            updateSubtreeSums(existing, transaction);
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Optional<Transaction> findById(long id) {
        lock.readLock().lock();
        try {
            return Optional.ofNullable(transactionsById.get(id));
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public List<Long> findIdsByType(String type) {
        lock.readLock().lock();
        try {
            Set<Long> ids = idsByType.get(type);
            return ids == null ? List.of() : List.copyOf(ids);
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Optional<BigDecimal> sumTransitiveById(long id) {
        lock.readLock().lock();
        try {
            if (!transactionsById.containsKey(id)) {
                return Optional.empty();
            }
            return Optional.of(subtreeSumById.getOrDefault(id, BigDecimal.ZERO));
        } finally {
            lock.readLock().unlock();
        }
    }

    private void validateNoCycle(long transactionId, Long parentId) {
        if (parentId == null) {
            return;
        }
        Long cursor = parentId;
        Set<Long> visited = new HashSet<>();
        while (cursor != null) {
            if (cursor == transactionId) {
                throw new CyclicTransactionException(transactionId, parentId);
            }
            if (!visited.add(cursor)) {
                break;
            }
            Transaction ancestor = transactionsById.get(cursor);
            cursor = ancestor != null ? ancestor.parentId() : null;
        }
    }

    private void updateSubtreeSums(Transaction existing, Transaction incoming) {
        long id = incoming.id();
        BigDecimal oldSubtreeSum = subtreeSumById.getOrDefault(id, BigDecimal.ZERO);
        BigDecimal oldAmount = existing != null ? existing.amount() : BigDecimal.ZERO;
        Long oldParentId = existing != null ? existing.parentId() : null;
        Long newParentId = incoming.parentId();
        BigDecimal newSubtreeSum = oldSubtreeSum.subtract(oldAmount).add(incoming.amount());

        setSubtreeSum(id, newSubtreeSum);

        if (Objects.equals(oldParentId, newParentId)) {
            BigDecimal delta = newSubtreeSum.subtract(oldSubtreeSum);
            if (delta.compareTo(BigDecimal.ZERO) != 0) {
                propagateDelta(newParentId, delta);
            }
            return;
        }

        if (oldParentId != null && oldSubtreeSum.compareTo(BigDecimal.ZERO) != 0) {
            propagateDelta(oldParentId, oldSubtreeSum.negate());
        }
        if (newParentId != null && newSubtreeSum.compareTo(BigDecimal.ZERO) != 0) {
            propagateDelta(newParentId, newSubtreeSum);
        }
    }

    private void propagateDelta(Long startParentId, BigDecimal delta) {
        Long cursor = startParentId;
        Set<Long> visited = new HashSet<>();
        while (cursor != null && visited.add(cursor)) {
            BigDecimal updated = subtreeSumById.getOrDefault(cursor, BigDecimal.ZERO).add(delta);
            setSubtreeSum(cursor, updated);
            Transaction ancestor = transactionsById.get(cursor);
            cursor = ancestor != null ? ancestor.parentId() : null;
        }
    }

    private void setSubtreeSum(long id, BigDecimal value) {
        if (value.compareTo(BigDecimal.ZERO) == 0) {
            subtreeSumById.remove(id);
        } else {
            subtreeSumById.put(id, value);
        }
    }

    private <K> void removeFromIndex(Map<K, Set<Long>> index, K key, long transactionId) {
        Set<Long> ids = index.get(key);
        if (ids != null) {
            ids.remove(transactionId);
            if (ids.isEmpty()) {
                index.remove(key);
            }
        }
    }
}
