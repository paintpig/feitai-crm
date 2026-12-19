package com.feitai.crm.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.concurrent.atomic.AtomicInteger;

import com.feitai.crm.security.CurrentUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class AuthorizationCacheServiceTest {

    private final AuthorizationCacheService cache = new AuthorizationCacheService(300, 100);

    @AfterEach
    void clearTransactionSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void reusesCachedAuthorizationBeforeNextBoundary() {
        CurrentUser user = user(7L, Long.MAX_VALUE);
        AtomicInteger loads = new AtomicInteger();

        assertSame(user, cache.get(7L, () -> load(loads, user)));
        assertSame(user, cache.get(7L, () -> load(loads, user)));
        assertEquals(1, loads.get());
    }

    @Test
    void reloadsAuthorizationAfterBoundary() {
        CurrentUser expired = user(7L, 0L);
        CurrentUser current = user(7L, null);
        AtomicInteger loads = new AtomicInteger();

        assertSame(expired, cache.get(7L, () -> load(loads, expired)));
        assertSame(current, cache.get(7L, () -> load(loads, current)));
        assertEquals(2, loads.get());
    }

    @Test
    void invalidatesOnlyRequestedUserOutsideTransaction() {
        CurrentUser first = user(7L, null);
        CurrentUser second = user(8L, null);
        AtomicInteger firstLoads = new AtomicInteger();

        assertSame(first, cache.get(7L, () -> load(firstLoads, first)));
        assertSame(second, cache.get(8L, () -> load(new AtomicInteger(), second)));
        cache.invalidateAfterCommit(7L);

        CurrentUser refreshed = user(7L, null);
        assertSame(refreshed, cache.get(7L, () -> load(firstLoads, refreshed)));
        assertSame(second, cache.get(8L, () -> user(8L, null)));
        assertEquals(2, firstLoads.get());
    }

    @Test
    void defersUserInvalidationUntilCommit() {
        CurrentUser cached = user(7L, null);
        CurrentUser refreshed = user(7L, null);
        AtomicInteger loads = new AtomicInteger();
        assertSame(cached, cache.get(7L, () -> load(loads, cached)));

        TransactionSynchronizationManager.initSynchronization();
        cache.invalidateAfterCommit(7L);

        assertSame(cached, cache.get(7L, () -> load(loads, refreshed)));
        completeCommit();
        assertSame(refreshed, cache.get(7L, () -> load(loads, refreshed)));
        assertEquals(2, loads.get());
    }

    @Test
    void defersGlobalInvalidationUntilCommit() {
        CurrentUser first = user(7L, null);
        CurrentUser refreshed = user(7L, null);
        AtomicInteger loads = new AtomicInteger();
        assertSame(first, cache.get(7L, () -> load(loads, first)));

        TransactionSynchronizationManager.initSynchronization();
        cache.invalidateAllAfterCommit();

        assertSame(first, cache.get(7L, () -> load(loads, refreshed)));
        completeCommit();
        assertSame(refreshed, cache.get(7L, () -> load(loads, refreshed)));
        assertEquals(2, loads.get());
    }

    private void completeCommit() {
        TransactionSynchronization synchronization =
                TransactionSynchronizationManager.getSynchronizations().get(0);
        synchronization.afterCommit();
    }

    private CurrentUser load(AtomicInteger loads, CurrentUser user) {
        loads.incrementAndGet();
        return user;
    }

    private CurrentUser user(Long userId, Long authorizationNextChangeAt) {
        CurrentUser user = new CurrentUser();
        user.userId = userId;
        user.authorizationNextChangeAt = authorizationNextChangeAt;
        return user;
    }
}
