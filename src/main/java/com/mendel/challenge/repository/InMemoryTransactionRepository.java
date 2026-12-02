package com.mendel.challenge.repository;

import com.mendel.challenge.exception.CyclicTransactionException;
import com.mendel.challenge.model.Transaction;
import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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
    private final Map<Long, Set<Long>> childrenByParentId = new HashMap<>();

    @Override
    public void save(Transaction transaction) {
        lock.writeLock().lock();
        try {
            validateNoCycle(transaction.id(), transaction.parentId());
            removeExistingIndexes(transaction.id());
            indexTransaction(transaction);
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
            BigDecimal total = BigDecimal.ZERO;
            Deque<Long> queue = new ArrayDeque<>();
            Set<Long> visited = new HashSet<>();
            queue.add(id);
            visited.add(id);

            
            while (!queue.isEmpty()) {
                Long currentId = queue.poll();
                Transaction current = transactionsById.get(currentId);
                if (current != null) {
                    total = total.add(current.amount());
                }
                Set<Long> children = childrenByParentId.get(currentId);
                if (children != null) {
                    for (Long childId : children) {
                        if (visited.add(childId)) {
                            queue.add(childId);
                        }
                    }
                }
            }
            return Optional.of(total);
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

    private void removeExistingIndexes(long transactionId) {
        Transaction existing = transactionsById.get(transactionId);
        if (existing == null) {
            return;
        }
        removeFromIndex(idsByType, existing.type(), transactionId);
        if (existing.parentId() != null) {
            removeFromIndex(childrenByParentId, existing.parentId(), transactionId);
        }
    }

    private void indexTransaction(Transaction transaction) {
        transactionsById.put(transaction.id(), transaction);
        idsByType.computeIfAbsent(transaction.type(), ignored -> new LinkedHashSet<>())
                .add(transaction.id());
        if (transaction.parentId() != null) {
            childrenByParentId.computeIfAbsent(transaction.parentId(), ignored -> new HashSet<>())
                    .add(transaction.id());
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
