package com.feitai.crm.service;

import java.time.Instant;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import com.feitai.crm.security.CurrentUser;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class AuthorizationCacheService {

    private final Cache<Long, CurrentUser> users;

    public AuthorizationCacheService(
            @Value("${app.authorization-cache.ttl-seconds:300}") long ttlSeconds,
            @Value("${app.authorization-cache.maximum-size:10000}") long maximumSize) {
        users = Caffeine.newBuilder()
                .maximumSize(maximumSize)
                .expireAfterWrite(ttlSeconds, TimeUnit.SECONDS)
                .build();
    }

    public CurrentUser get(Long userId, Supplier<CurrentUser> loader) {
        CurrentUser cached = users.getIfPresent(userId);
        if (cached != null && isCurrent(cached)) {
            return cached;
        }
        users.invalidate(userId);
        CurrentUser loaded = loader.get();
        users.put(userId, loaded);
        return loaded;
    }

    public void invalidate(Long userId) {
        if (userId != null) {
            users.invalidate(userId);
        }
    }

    public void invalidateAfterCommit(Long userId) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            invalidate(userId);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                invalidate(userId);
            }
        });
    }

    public void invalidateAllAfterCommit() {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            users.invalidateAll();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                users.invalidateAll();
            }
        });
    }

    public void invalidateAll() {
        users.invalidateAll();
    }

    private boolean isCurrent(CurrentUser user) {
        return user.authorizationNextChangeAt == null
                || user.authorizationNextChangeAt > Instant.now().getEpochSecond();
    }
}
