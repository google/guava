/*
 * Copyright (C) 2011 The Guava Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */

package com.google.common.cache;

import static com.google.common.cache.TestingCacheLoaders.identityLoader;
import static com.google.common.cache.TestingRemovalListeners.countingRemovalListener;
import static com.google.common.collect.Iterators.size;
import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;
import static java.lang.Integer.parseInt;
import static java.util.Arrays.asList;
import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.MINUTES;
import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.cache.LocalCache.LoadingValueReference;
import com.google.common.cache.LocalCache.LocalManualCache;
import com.google.common.cache.LocalCache.Segment;
import com.google.common.cache.LocalCache.ValueReference;
import com.google.common.cache.TestingCacheLoaders.IdentityLoader;
import com.google.common.cache.TestingRemovalListeners.CountingRemovalListener;
import com.google.common.cache.TestingRemovalListeners.QueuingRemovalListener;
import com.google.common.testing.FakeTicker;
import com.google.common.util.concurrent.Callables;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import junit.framework.TestCase;
import org.jspecify.annotations.NullUnmarked;

/**
 * Tests relating to cache expiration: make sure entries expire at the right times, make sure
 * expired entries don't show up, etc.
 *
 * @author mike nonemacher
 */
@SuppressWarnings("deprecation") // tests of deprecated method
@GwtIncompatible
@J2ktIncompatible
@NullUnmarked
public class CacheExpirationTest extends TestCase {

  private static final long EXPIRING_TIME = 1000;
  private static final int VALUE_PREFIX = 12345;
  private static final String KEY_PREFIX = "key prefix:";

  public void testExpiration_expireAfterWrite() {
    FakeTicker ticker = new FakeTicker();
    CountingRemovalListener<String, Integer> removalListener = countingRemovalListener();
    WatchedCreatorLoader loader = new WatchedCreatorLoader();
    LoadingCache<String, Integer> cache =
        CacheBuilder.newBuilder()
            .expireAfterWrite(EXPIRING_TIME, MILLISECONDS)
            .removalListener(removalListener)
            .ticker(ticker)
            .build(loader);
    checkExpiration(cache, loader, ticker, removalListener);
  }

  public void testExpiration_expireAfterAccess() {
    FakeTicker ticker = new FakeTicker();
    CountingRemovalListener<String, Integer> removalListener = countingRemovalListener();
    WatchedCreatorLoader loader = new WatchedCreatorLoader();
    LoadingCache<String, Integer> cache =
        CacheBuilder.newBuilder()
            .expireAfterAccess(EXPIRING_TIME, MILLISECONDS)
            .removalListener(removalListener)
            .ticker(ticker)
            .build(loader);
    checkExpiration(cache, loader, ticker, removalListener);
  }

  private static void checkExpiration(
      LoadingCache<String, Integer> cache,
      WatchedCreatorLoader loader,
      FakeTicker ticker,
      CountingRemovalListener<String, Integer> removalListener) {

    for (int i = 0; i < 10; i++) {
      assertThat(cache.getUnchecked(KEY_PREFIX + i)).isEqualTo(VALUE_PREFIX + i);
    }

    for (int i = 0; i < 10; i++) {
      loader.reset();
      assertThat(cache.getUnchecked(KEY_PREFIX + i)).isEqualTo(VALUE_PREFIX + i);
      assertWithMessage("Creator should not have been called @#%s", i)
          .that(loader.wasCalled())
          .isFalse();
    }

    CacheTesting.expireEntries((LoadingCache<?, ?>) cache, EXPIRING_TIME, ticker);

    assertWithMessage("Map must be empty by now").that(cache.size()).isEqualTo(0);
    assertWithMessage("Eviction notifications must be received")
        .that(removalListener.getCount())
        .isEqualTo(10);

    CacheTesting.expireEntries((LoadingCache<?, ?>) cache, EXPIRING_TIME, ticker);
    // ensure that no new notifications are sent
    assertWithMessage("Eviction notifications must be received")
        .that(removalListener.getCount())
        .isEqualTo(10);
  }

  public void testExpiringGet_expireAfterWrite() {
    FakeTicker ticker = new FakeTicker();
    CountingRemovalListener<String, Integer> removalListener = countingRemovalListener();
    WatchedCreatorLoader loader = new WatchedCreatorLoader();
    LoadingCache<String, Integer> cache =
        CacheBuilder.newBuilder()
            .expireAfterWrite(EXPIRING_TIME, MILLISECONDS)
            .removalListener(removalListener)
            .ticker(ticker)
            .build(loader);
    runExpirationTest(cache, loader, ticker, removalListener);
  }

  public void testExpiringGet_expireAfterAccess() {
    FakeTicker ticker = new FakeTicker();
    CountingRemovalListener<String, Integer> removalListener = countingRemovalListener();
    WatchedCreatorLoader loader = new WatchedCreatorLoader();
    LoadingCache<String, Integer> cache =
        CacheBuilder.newBuilder()
            .expireAfterAccess(EXPIRING_TIME, MILLISECONDS)
            .removalListener(removalListener)
            .ticker(ticker)
            .build(loader);
    runExpirationTest(cache, loader, ticker, removalListener);
  }

  private static void runExpirationTest(
      LoadingCache<String, Integer> cache,
      WatchedCreatorLoader loader,
      FakeTicker ticker,
      CountingRemovalListener<String, Integer> removalListener) {

    for (int i = 0; i < 10; i++) {
      assertThat(cache.getUnchecked(KEY_PREFIX + i)).isEqualTo(VALUE_PREFIX + i);
    }

    for (int i = 0; i < 10; i++) {
      loader.reset();
      assertThat(cache.getUnchecked(KEY_PREFIX + i)).isEqualTo(VALUE_PREFIX + i);
      assertWithMessage("Loader should NOT have been called @#%s", i)
          .that(loader.wasCalled())
          .isFalse();
    }

    // wait for entries to expire, but don't call expireEntries
    ticker.advance(EXPIRING_TIME * 10, MILLISECONDS);

    // add a single unexpired entry
    cache.getUnchecked(KEY_PREFIX + 11);

    // collections views shouldn't expose expired entries
    assertThat(size(cache.asMap().entrySet().iterator())).isEqualTo(1);
    assertThat(size(cache.asMap().keySet().iterator())).isEqualTo(1);
    assertThat(size(cache.asMap().values().iterator())).isEqualTo(1);

    CacheTesting.expireEntries((LoadingCache<?, ?>) cache, EXPIRING_TIME, ticker);

    for (int i = 0; i < 11; i++) {
      assertThat(cache.asMap().containsKey(KEY_PREFIX + i)).isFalse();
    }
    assertThat(removalListener.getCount()).isEqualTo(11);

    for (int i = 0; i < 10; i++) {
      assertThat(cache.asMap().containsKey(KEY_PREFIX + i)).isFalse();
      loader.reset();
      assertThat(cache.getUnchecked(KEY_PREFIX + i)).isEqualTo(VALUE_PREFIX + i);
      assertWithMessage("Loader should have been called @#%s", i).that(loader.wasCalled()).isTrue();
    }

    // expire new values we just created
    CacheTesting.expireEntries((LoadingCache<?, ?>) cache, EXPIRING_TIME, ticker);
    assertWithMessage("Eviction notifications must be received")
        .that(removalListener.getCount())
        .isEqualTo(21);

    CacheTesting.expireEntries((LoadingCache<?, ?>) cache, EXPIRING_TIME, ticker);
    // ensure that no new notifications are sent
    assertWithMessage("Eviction notifications must be received")
        .that(removalListener.getCount())
        .isEqualTo(21);
  }

  public void testRemovalListener_expireAfterWrite() {
    FakeTicker ticker = new FakeTicker();
    AtomicInteger evictionCount = new AtomicInteger();
    AtomicInteger applyCount = new AtomicInteger();
    AtomicInteger totalSum = new AtomicInteger();

    RemovalListener<Integer, AtomicInteger> removalListener =
        notification -> {
          if (notification.wasEvicted()) {
            evictionCount.incrementAndGet();
            totalSum.addAndGet(notification.getValue().get());
          }
        };

    CacheLoader<Integer, AtomicInteger> loader =
        new CacheLoader<Integer, AtomicInteger>() {
          @Override
          public AtomicInteger load(Integer key) {
            applyCount.incrementAndGet();
            return new AtomicInteger();
          }
        };

    LoadingCache<Integer, AtomicInteger> cache =
        CacheBuilder.newBuilder()
            .removalListener(removalListener)
            .expireAfterWrite(10, MILLISECONDS)
            .ticker(ticker)
            .build(loader);

    // Increment 100 times
    for (int i = 0; i < 100; ++i) {
      cache.getUnchecked(10).incrementAndGet();
      ticker.advance(1, MILLISECONDS);
    }

    assertThat(applyCount.get()).isEqualTo(evictionCount.get() + 1);
    int remaining = cache.getUnchecked(10).get();
    assertThat(totalSum.get() + remaining).isEqualTo(100);
  }

  public void testRemovalScheduler_expireAfterWrite() {
    FakeTicker ticker = new FakeTicker();
    CountingRemovalListener<String, Integer> removalListener = countingRemovalListener();
    WatchedCreatorLoader loader = new WatchedCreatorLoader();
    LoadingCache<String, Integer> cache =
        CacheBuilder.newBuilder()
            .expireAfterWrite(EXPIRING_TIME, MILLISECONDS)
            .removalListener(removalListener)
            .ticker(ticker)
            .build(loader);
    runRemovalScheduler(cache, removalListener, loader, ticker, KEY_PREFIX, EXPIRING_TIME);
  }

  public void testRemovalScheduler_expireAfterAccess() {
    FakeTicker ticker = new FakeTicker();
    CountingRemovalListener<String, Integer> removalListener = countingRemovalListener();
    WatchedCreatorLoader loader = new WatchedCreatorLoader();
    LoadingCache<String, Integer> cache =
        CacheBuilder.newBuilder()
            .expireAfterAccess(EXPIRING_TIME, MILLISECONDS)
            .removalListener(removalListener)
            .ticker(ticker)
            .build(loader);
    runRemovalScheduler(cache, removalListener, loader, ticker, KEY_PREFIX, EXPIRING_TIME);
  }

  public void testRemovalScheduler_expireAfterBoth() {
    FakeTicker ticker = new FakeTicker();
    CountingRemovalListener<String, Integer> removalListener = countingRemovalListener();
    WatchedCreatorLoader loader = new WatchedCreatorLoader();
    LoadingCache<String, Integer> cache =
        CacheBuilder.newBuilder()
            .expireAfterAccess(EXPIRING_TIME, MILLISECONDS)
            .expireAfterWrite(EXPIRING_TIME, MILLISECONDS)
            .removalListener(removalListener)
            .ticker(ticker)
            .build(loader);
    runRemovalScheduler(cache, removalListener, loader, ticker, KEY_PREFIX, EXPIRING_TIME);
  }

  public void testExpirationOrder_access() {
    // test lru within a single segment
    FakeTicker ticker = new FakeTicker();
    IdentityLoader<Integer> loader = identityLoader();
    LoadingCache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterAccess(11, MILLISECONDS)
            .ticker(ticker)
            .build(loader);
    for (int i = 0; i < 10; i++) {
      cache.getUnchecked(i);
      ticker.advance(1, MILLISECONDS);
    }
    Set<Integer> keySet = cache.asMap().keySet();
    assertThat(keySet).containsExactly(0, 1, 2, 3, 4, 5, 6, 7, 8, 9);

    // 0 expires
    ticker.advance(1, MILLISECONDS);
    assertThat(keySet).containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9);

    // reorder
    getAll(cache, asList(0, 1, 2));
    CacheTesting.drainRecencyQueues(cache);
    ticker.advance(2, MILLISECONDS);
    assertThat(keySet).containsExactly(3, 4, 5, 6, 7, 8, 9, 0, 1, 2);

    // 3 expires
    ticker.advance(1, MILLISECONDS);
    assertThat(keySet).containsExactly(4, 5, 6, 7, 8, 9, 0, 1, 2);

    // reorder
    getAll(cache, asList(5, 7, 9));
    CacheTesting.drainRecencyQueues(cache);
    assertThat(keySet).containsExactly(4, 6, 8, 0, 1, 2, 5, 7, 9);

    // 4 expires
    ticker.advance(1, MILLISECONDS);
    assertThat(keySet).containsExactly(6, 8, 0, 1, 2, 5, 7, 9);
    ticker.advance(1, MILLISECONDS);
    assertThat(keySet).containsExactly(6, 8, 0, 1, 2, 5, 7, 9);

    // 6 expires
    ticker.advance(1, MILLISECONDS);
    assertThat(keySet).containsExactly(8, 0, 1, 2, 5, 7, 9);
    ticker.advance(1, MILLISECONDS);
    assertThat(keySet).containsExactly(8, 0, 1, 2, 5, 7, 9);

    // 8 expires
    ticker.advance(1, MILLISECONDS);
    assertThat(keySet).containsExactly(0, 1, 2, 5, 7, 9);
  }

  public void testExpirationOrder_write() throws ExecutionException {
    // test lru within a single segment
    FakeTicker ticker = new FakeTicker();
    IdentityLoader<Integer> loader = identityLoader();
    LoadingCache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterWrite(11, MILLISECONDS)
            .ticker(ticker)
            .build(loader);
    for (int i = 0; i < 10; i++) {
      cache.getUnchecked(i);
      ticker.advance(1, MILLISECONDS);
    }
    Set<Integer> keySet = cache.asMap().keySet();
    assertThat(keySet).containsExactly(0, 1, 2, 3, 4, 5, 6, 7, 8, 9);

    // 0 expires
    ticker.advance(1, MILLISECONDS);
    assertThat(keySet).containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9);

    // get doesn't stop 1 from expiring
    getAll(cache, asList(0, 1, 2));
    CacheTesting.drainRecencyQueues(cache);
    ticker.advance(1, MILLISECONDS);
    assertThat(keySet).containsExactly(2, 3, 4, 5, 6, 7, 8, 9, 0);

    // get(K, Callable) doesn't stop 2 from expiring
    Integer unused = cache.get(2, Callables.returning(-2));
    CacheTesting.drainRecencyQueues(cache);
    ticker.advance(1, MILLISECONDS);
    assertThat(keySet).containsExactly(3, 4, 5, 6, 7, 8, 9, 0);

    // asMap.put saves 3
    cache.asMap().put(3, -3);
    ticker.advance(1, MILLISECONDS);
    assertThat(keySet).containsExactly(4, 5, 6, 7, 8, 9, 0, 3);

    // asMap.replace saves 4
    cache.asMap().replace(4, -4);
    ticker.advance(1, MILLISECONDS);
    assertThat(keySet).containsExactly(5, 6, 7, 8, 9, 0, 3, 4);

    // 5 expires
    ticker.advance(1, MILLISECONDS);
    assertThat(keySet).containsExactly(6, 7, 8, 9, 0, 3, 4);
  }

  public void testExpirationOrder_writeAccess() throws ExecutionException {
    // test lru within a single segment
    FakeTicker ticker = new FakeTicker();
    IdentityLoader<Integer> loader = identityLoader();
    LoadingCache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterWrite(5, MILLISECONDS)
            .expireAfterAccess(3, MILLISECONDS)
            .ticker(ticker)
            .build(loader);
    for (int i = 0; i < 5; i++) {
      cache.getUnchecked(i);
    }
    ticker.advance(1, MILLISECONDS);
    for (int i = 5; i < 10; i++) {
      cache.getUnchecked(i);
    }
    ticker.advance(1, MILLISECONDS);

    Set<Integer> keySet = cache.asMap().keySet();
    assertThat(keySet).containsExactly(0, 1, 2, 3, 4, 5, 6, 7, 8, 9);

    // get saves 1, 3; 0, 2, 4 expire
    getAll(cache, asList(1, 3));
    CacheTesting.drainRecencyQueues(cache);
    ticker.advance(1, MILLISECONDS);
    assertThat(keySet).containsExactly(5, 6, 7, 8, 9, 1, 3);

    // get saves 6, 8; 5, 7, 9 expire
    getAll(cache, asList(6, 8));
    CacheTesting.drainRecencyQueues(cache);
    ticker.advance(1, MILLISECONDS);
    assertThat(keySet).containsExactly(1, 3, 6, 8);

    // get fails to save 1, put saves 3
    cache.asMap().put(3, -3);
    getAll(cache, asList(1));
    CacheTesting.drainRecencyQueues(cache);
    ticker.advance(1, MILLISECONDS);
    assertThat(keySet).containsExactly(6, 8, 3);

    // get(K, Callable) fails to save 8, replace saves 6
    cache.asMap().replace(6, -6);
    Integer unused = cache.get(8, Callables.returning(-8));
    CacheTesting.drainRecencyQueues(cache);
    ticker.advance(1, MILLISECONDS);
    assertThat(keySet).containsExactly(3, 6);
  }

  public void testExpiration_invalidateAll() {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<Integer, Integer> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .expireAfterAccess(1, MINUTES)
            .removalListener(listener)
            .ticker(ticker)
            .build();
    cache.put(1, 1);
    ticker.advance(10, MINUTES);
    cache.invalidateAll();

    assertThat(listener.poll().getCause()).isEqualTo(RemovalCause.EXPIRED);
  }

  public void testDelayedRecordReadDoesNotMoveAccessTimeBackwards() {
    for (boolean weakKeys : new boolean[] {false, true}) {
      for (boolean expireAfterWrite : new boolean[] {false, true}) {
        FakeTicker ticker = new FakeTicker();
        CacheBuilder<Object, Object> builder =
            CacheBuilder.newBuilder()
                .concurrencyLevel(1)
                .expireAfterAccess(2, NANOSECONDS)
                .ticker(ticker);
        if (weakKeys) {
          builder.weakKeys();
        }
        if (expireAfterWrite) {
          builder.expireAfterWrite(100, NANOSECONDS);
        }
        Cache<Integer, Integer> cache = builder.build();
        LocalCache<Integer, Integer> localCache = toLocalCache(cache);
        Segment<Integer, Integer> segment = localCache.segments[0];

        Integer key = 1;
        cache.put(key, 1);
        ReferenceEntry<Integer, Integer> entry = localCache.getEntry(key);
        assertThat(entry.getAccessTime()).isEqualTo(0L);

        // Advance clock and overwrite the entry at t=1.
        ticker.advance(1, NANOSECONDS);
        cache.put(key, 2);
        assertThat(entry.getAccessTime()).isEqualTo(1L);

        // Simulate a delayed lock-free reader with older timestamp now=0.
        segment.recordRead(entry, 0L);
        assertThat(entry.getAccessTime()).isEqualTo(1L);

        // At t=2, the entry written at t=1 must still be live (not prematurely expired).
        ticker.advance(1, NANOSECONDS);
        assertThat(cache.getIfPresent(key)).isEqualTo(2);
      }
    }
  }

  public void testRecordReadAndWriteWithNegativeTickerTimestamps() {
    FakeTicker ticker = new FakeTicker();
    ticker.advance(-100, NANOSECONDS);
    Cache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterAccess(10, NANOSECONDS)
            .ticker(ticker)
            .build();
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    Segment<Integer, Integer> segment = localCache.segments[0];

    cache.put(1, 1);
    ReferenceEntry<Integer, Integer> entry = localCache.getEntry(1);
    assertThat(entry.getAccessTime()).isEqualTo(-100L);

    // Delayed reader with even older negative timestamp must not move accessTime backwards.
    segment.recordRead(entry, -105L);
    assertThat(entry.getAccessTime()).isEqualTo(-100L);

    // Newer negative timestamp advances accessTime monotonically.
    ticker.advance(5, NANOSECONDS);
    segment.recordRead(entry, -95L);
    assertThat(entry.getAccessTime()).isEqualTo(-95L);

    // Still live at t=-86 (9ns after -95), which refreshes accessTime to -86; expired at t=-76
    // (10ns after -86).
    ticker.advance(9, NANOSECONDS);
    assertThat(cache.getIfPresent(1)).isEqualTo(1);
    ticker.advance(10, NANOSECONDS);
    assertThat(cache.getIfPresent(1)).isNull();
  }

  public void testAccessTimeWraparoundAcrossLongMaxValue() {
    FakeTicker ticker = new FakeTicker();
    ticker.advance(Long.MAX_VALUE - 1L, NANOSECONDS);
    Cache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterAccess(5, NANOSECONDS)
            .ticker(ticker)
            .build();
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    Segment<Integer, Integer> segment = localCache.segments[0];

    // Write key 1 at Long.MAX_VALUE - 1, then advance to Long.MAX_VALUE and read it.
    cache.put(1, 1);
    ReferenceEntry<Integer, Integer> entry1 = localCache.getEntry(1);
    assertThat(entry1.getAccessTime()).isEqualTo(Long.MAX_VALUE - 1L);

    ticker.advance(1, NANOSECONDS); // t = Long.MAX_VALUE
    assertThat(cache.getIfPresent(1)).isEqualTo(1);
    // Write key 2 and key 3 directly at Long.MAX_VALUE: mapped to Long.MIN_VALUE (+1ns shift) so
    // Long.MAX_VALUE remains exclusively the uninitialized sentinel.
    cache.put(2, 2);
    cache.put(3, 3);
    ReferenceEntry<Integer, Integer> entry2 = localCache.getEntry(2);
    ReferenceEntry<Integer, Integer> entry3 = localCache.getEntry(3);
    assertThat(entry1.getAccessTime()).isEqualTo(Long.MIN_VALUE);
    assertThat(entry2.getAccessTime()).isEqualTo(Long.MIN_VALUE);
    assertThat(entry3.getAccessTime()).isEqualTo(Long.MIN_VALUE);

    // Delayed lock-free and locked reads with older timestamp Long.MAX_VALUE - 1 must not move
    // accessTime backwards.
    segment.recordRead(entry1, Long.MAX_VALUE - 1L);
    segment.lock();
    try {
      segment.recordLockedRead(entry2, Long.MAX_VALUE - 1L);
    } finally {
      segment.unlock();
    }
    assertThat(entry1.getAccessTime()).isEqualTo(Long.MIN_VALUE);
    assertThat(entry2.getAccessTime()).isEqualTo(Long.MIN_VALUE);

    // Wrap across Long.MAX_VALUE -> Long.MIN_VALUE + 2: lock-free reads must continue advancing
    // accessTime (not freeze at the uninitialized sentinel).
    ticker.advance(3, NANOSECONDS); // t = Long.MIN_VALUE + 2
    assertThat(cache.getIfPresent(1)).isEqualTo(1);
    assertThat(cache.getIfPresent(2)).isEqualTo(2);
    assertThat(entry1.getAccessTime()).isEqualTo(Long.MIN_VALUE + 2L);
    assertThat(entry2.getAccessTime()).isEqualTo(Long.MIN_VALUE + 2L);

    // Key 3 (unread since Long.MAX_VALUE, stored as Long.MIN_VALUE) reflects the documented +1ns
    // shift: still live at Long.MIN_VALUE + 4 (5ns after Long.MAX_VALUE), expired at
    // Long.MIN_VALUE + 5.
    ticker.advance(2, NANOSECONDS); // t = Long.MIN_VALUE + 4
    assertThat(cache.asMap().containsKey(3)).isTrue();
    ticker.advance(1, NANOSECONDS); // t = Long.MIN_VALUE + 5
    assertThat(cache.getIfPresent(3)).isNull();

    // Keys 1 and 2 (refreshed at Long.MIN_VALUE + 2) stay live at Long.MIN_VALUE + 6 and expire
    // 5ns later at Long.MIN_VALUE + 11.
    ticker.advance(1, NANOSECONDS); // t = Long.MIN_VALUE + 6
    assertThat(cache.getIfPresent(1)).isEqualTo(1);
    assertThat(cache.getIfPresent(2)).isEqualTo(2);
    ticker.advance(5, NANOSECONDS); // t = Long.MIN_VALUE + 11
    assertThat(cache.getIfPresent(1)).isNull();
    assertThat(cache.getIfPresent(2)).isNull();
  }

  public void testDelayedRecencyQueueEntryRemainsInvisibleOnReadAndWrite() {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<Integer, Integer> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterAccess(2, NANOSECONDS)
            .removalListener(listener)
            .ticker(ticker)
            .build();
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    Segment<Integer, Integer> segment = localCache.segments[0];

    cache.put(1, 10);
    ReferenceEntry<Integer, Integer> entry1 = localCache.getEntry(1);

    // Write key 2 at t=1, placing entry2(1) at the tail of accessQueue after entry1(0).
    ticker.advance(1, NANOSECONDS);
    cache.put(2, 20);

    // Simulate a delayed reader of key 1 from t=0 enqueueing entry1 into recencyQueue after key 2.
    segment.recordRead(entry1, 0L);

    // Advance clock to t=2 and cleanUp(): O(1) tail-append leaves entry1 behind live entry2,
    // but key 1 must remain invisible to both reads and writes.
    ticker.advance(1, NANOSECONDS);
    cache.cleanUp();
    assertThat(localCache.getEntry(1)).isSameInstanceAs(entry1);
    assertThat(listener.isEmpty()).isTrue();

    assertThat(cache.getIfPresent(1)).isNull();
    assertThat(cache.asMap().putIfAbsent(1, 99)).isNull();
    assertThat(cache.getIfPresent(1)).isEqualTo(99);
    assertThat(cache.getIfPresent(2)).isEqualTo(20);
    assertSegmentCounts(segment, /* expectedCount= */ 2, /* expectedTotalWeight= */ 2L);

    RemovalNotification<Integer, Integer> notification = listener.poll();
    assertThat(notification.getKey()).isEqualTo(1);
    assertThat(notification.getValue()).isEqualTo(10);
    assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertThat(listener.isEmpty()).isTrue();
  }

  public void testDelayedRecencyQueueEntryExpiresOnceNewerHeadExpires() {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<Integer, Integer> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterAccess(2, NANOSECONDS)
            .removalListener(listener)
            .ticker(ticker)
            .build();
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    Segment<Integer, Integer> segment = localCache.segments[0];

    cache.put(1, 10);
    ReferenceEntry<Integer, Integer> entry1 = localCache.getEntry(1);

    ticker.advance(1, NANOSECONDS);
    cache.put(2, 20);
    segment.recordRead(entry1, 0L);

    // At t=2, cleanUp() drains recencyQueue using O(1) tail-append and stops at live entry2.
    ticker.advance(1, NANOSECONDS);
    cache.cleanUp();
    assertThat(listener.isEmpty()).isTrue();

    // At t=3, entry2 expires and exposes entry1, so cleanUp() evicts both.
    ticker.advance(1, NANOSECONDS);
    cache.cleanUp();

    assertSegmentCounts(segment, /* expectedCount= */ 0, /* expectedTotalWeight= */ 0L);
    RemovalNotification<Integer, Integer> first = listener.poll();
    RemovalNotification<Integer, Integer> second = listener.poll();
    assertThat(listener.isEmpty()).isTrue();
    assertThat(first.getKey()).isEqualTo(2);
    assertThat(first.getValue()).isEqualTo(20);
    assertThat(first.getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertThat(second.getKey()).isEqualTo(1);
    assertThat(second.getValue()).isEqualTo(10);
    assertThat(second.getCause()).isEqualTo(RemovalCause.EXPIRED);
  }

  public void testPostReadCleanupCapsRecencyQueueDrain() {
    FakeTicker ticker = new FakeTicker();
    Cache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterAccess(10, NANOSECONDS)
            .ticker(ticker)
            .build();
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    Segment<Integer, Integer> segment = localCache.segments[0];

    cache.put(1, 10);
    ReferenceEntry<Integer, Integer> entry1 = localCache.getEntry(1);

    int excess = 5;
    for (int i = 0; i < LocalCache.DRAIN_RECENCY_MAX + excess; i++) {
      segment.recordRead(entry1, 0L);
    }
    assertThat(segment.recencyQueue).hasSize(LocalCache.DRAIN_RECENCY_MAX + excess);

    segment.readCount.set(LocalCache.DRAIN_THRESHOLD);
    segment.postReadCleanup();
    assertThat(segment.recencyQueue).hasSize(excess);
    // Keep readCount primed so the next read continues draining the backlog without a 64-read gap.
    assertThat(segment.readCount.get()).isEqualTo(LocalCache.DRAIN_THRESHOLD);

    segment.postReadCleanup();
    assertThat(segment.recencyQueue).isEmpty();
    assertThat(segment.readCount.get()).isEqualTo(0);
  }

  public void testPostReadCleanupResetsReadCountWhenExactlyAtRecencyDrainCap() {
    FakeTicker ticker = new FakeTicker();
    Cache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterAccess(10, NANOSECONDS)
            .ticker(ticker)
            .build();
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    Segment<Integer, Integer> segment = localCache.segments[0];

    cache.put(1, 10);
    ReferenceEntry<Integer, Integer> entry1 = localCache.getEntry(1);

    for (int i = 0; i < LocalCache.DRAIN_RECENCY_MAX; i++) {
      segment.recordRead(entry1, 0L);
    }
    assertThat(segment.recencyQueue).hasSize(LocalCache.DRAIN_RECENCY_MAX);

    segment.readCount.set(LocalCache.DRAIN_THRESHOLD);
    segment.postReadCleanup();
    assertThat(segment.recencyQueue).isEmpty();
    assertThat(segment.readCount.get()).isEqualTo(0);
  }

  public void testPostReadCleanupCountsRemovedEntriesTowardRecencyDrainCap() {
    FakeTicker ticker = new FakeTicker();
    Cache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterAccess(10, NANOSECONDS)
            .ticker(ticker)
            .build();
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    Segment<Integer, Integer> segment = localCache.segments[0];

    cache.put(1, 10);
    cache.put(2, 20);
    ReferenceEntry<Integer, Integer> removedEntry = localCache.getEntry(1);
    ReferenceEntry<Integer, Integer> liveEntry = localCache.getEntry(2);
    cache.invalidate(1);

    int excess = 5;
    for (int i = 0; i < LocalCache.DRAIN_RECENCY_MAX; i++) {
      segment.recordRead(removedEntry, 0L);
    }
    for (int i = 0; i < excess; i++) {
      segment.recordRead(liveEntry, 0L);
    }
    assertThat(segment.recencyQueue).hasSize(LocalCache.DRAIN_RECENCY_MAX + excess);

    segment.readCount.set(LocalCache.DRAIN_THRESHOLD);
    segment.postReadCleanup();
    assertThat(segment.recencyQueue).hasSize(excess);
    assertThat(segment.readCount.get()).isEqualTo(LocalCache.DRAIN_THRESHOLD);
  }

  public void testCleanUpDrainsRecencyQueueBeyondReadCap() {
    FakeTicker ticker = new FakeTicker();
    Cache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterAccess(10, NANOSECONDS)
            .ticker(ticker)
            .build();
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    Segment<Integer, Integer> segment = localCache.segments[0];

    cache.put(1, 10);
    ReferenceEntry<Integer, Integer> entry1 = localCache.getEntry(1);

    for (int i = 0; i < LocalCache.DRAIN_RECENCY_MAX + 5; i++) {
      segment.recordRead(entry1, 0L);
    }
    assertThat(segment.recencyQueue).hasSize(LocalCache.DRAIN_RECENCY_MAX + 5);

    cache.cleanUp();
    assertThat(segment.recencyQueue).isEmpty();
  }

  public void testPutDrainsRecencyQueueBeyondReadCap() {
    FakeTicker ticker = new FakeTicker();
    Cache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterAccess(10, NANOSECONDS)
            .ticker(ticker)
            .build();
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    Segment<Integer, Integer> segment = localCache.segments[0];

    cache.put(1, 10);
    ReferenceEntry<Integer, Integer> entry1 = localCache.getEntry(1);

    for (int i = 0; i < LocalCache.DRAIN_RECENCY_MAX + 5; i++) {
      segment.recordRead(entry1, 0L);
    }
    assertThat(segment.recencyQueue).hasSize(LocalCache.DRAIN_RECENCY_MAX + 5);

    cache.put(2, 20);
    assertThat(segment.recencyQueue).isEmpty();
  }

  public void testTryExpireEntriesCapsRecencyQueueDrain() {
    FakeTicker ticker = new FakeTicker();
    Cache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterAccess(10, NANOSECONDS)
            .ticker(ticker)
            .build();
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    Segment<Integer, Integer> segment = localCache.segments[0];

    cache.put(1, 10);
    ReferenceEntry<Integer, Integer> entry1 = localCache.getEntry(1);

    int excess = 5;
    for (int i = 0; i < LocalCache.DRAIN_RECENCY_MAX + excess; i++) {
      segment.recordRead(entry1, 0L);
    }
    assertThat(segment.recencyQueue).hasSize(LocalCache.DRAIN_RECENCY_MAX + excess);

    segment.readCount.set(7);
    segment.tryExpireEntries(ticker.read());
    assertThat(segment.recencyQueue).hasSize(excess);
    assertThat(segment.readCount.get()).isEqualTo(7);
  }

  public void testTryExpireEntriesExpiresHeadEntryWhenRecencyQueueExceedsCap() {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<Integer, Integer> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterAccess(10, NANOSECONDS)
            .ticker(ticker)
            .removalListener(listener)
            .build();
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    Segment<Integer, Integer> segment = localCache.segments[0];

    cache.put(1, 10);
    ticker.advance(5, NANOSECONDS);
    cache.put(2, 20);
    ReferenceEntry<Integer, Integer> entry2 = localCache.getEntry(2);

    int excess = 5;
    for (int i = 0; i < LocalCache.DRAIN_RECENCY_MAX + excess; i++) {
      segment.recordRead(entry2, 5L);
    }
    ticker.advance(5, NANOSECONDS); // now=10: key 1 expired (accessTime=0), key 2 live (5)

    segment.tryExpireEntries(ticker.read());
    assertThat(segment.recencyQueue).hasSize(excess);
    assertThat(localCache.getEntry(1)).isNull();
    assertThat(localCache.getEntry(2)).isSameInstanceAs(entry2);
    localCache.processPendingNotifications();
    RemovalNotification<Integer, Integer> notification = listener.poll();
    assertThat(notification.getKey()).isEqualTo(1);
    assertThat(notification.getValue()).isEqualTo(10);
    assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPIRED);
  }

  /**
   * Simulates the narrow race where an expired entry for key 2 remains in the segment table after
   * {@code preWriteCleanup} because key 1 at the head of {@code accessQueue} had its {@code
   * accessTime} updated by a concurrent lock-free reader before enqueueing into {@code
   * recencyQueue}.
   */
  private static Cache<Integer, Integer> createCacheWithMissedExpiredKey2(
      FakeTicker ticker, QueuingRemovalListener<Integer, Integer> listener) {
    return createCacheWithMissedExpiredKey2(ticker, listener, (Integer k, Integer v) -> 3);
  }

  private static Cache<Integer, Integer> createCacheWithMissedExpiredKey2(
      FakeTicker ticker,
      QueuingRemovalListener<Integer, Integer> listener,
      Weigher<Integer, Integer> weigher) {
    Cache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(100)
            .weigher(weigher)
            .expireAfterAccess(2, NANOSECONDS)
            .recordStats()
            .removalListener(listener)
            .ticker(ticker)
            .build();
    cache.put(1, 1);
    cache.put(2, 10);
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    ReferenceEntry<Integer, Integer> entry1 = localCache.getEntry(1);

    // Advance accessTime of entry1 at the head of accessQueue without enqueueing into recencyQueue.
    ticker.advance(1, NANOSECONDS);
    entry1.setAccessTime(1L);

    // At t=2, key 1 is still live (2 - 1 < 2), while key 2 is expired (2 - 0 >= 2) behind it.
    ticker.advance(1, NANOSECONDS);
    return cache;
  }

  private static <K, V> LocalCache<K, V> toLocalCache(Cache<K, V> cache) {
    return ((LocalManualCache<K, V>) cache).localCache;
  }

  private static void assertSegmentCounts(
      Segment<?, ?> segment, int expectedCount, long expectedTotalWeight) {
    segment.lock();
    try {
      assertThat(segment.count).isEqualTo(expectedCount);
      assertThat(segment.totalWeight).isEqualTo(expectedTotalWeight);
      assertThat(segment.accessQueue).hasSize(expectedCount);
    } finally {
      segment.unlock();
    }
  }

  public void testPutIfAbsentDoesNotReviveMissedExpiredEntry() {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<Integer, Integer> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Integer, Integer> cache = createCacheWithMissedExpiredKey2(ticker, listener);
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    Segment<Integer, Integer> segment = localCache.segments[0];
    ReferenceEntry<Integer, Integer> expiredEntry2 = localCache.getEntry(2);

    assertThat(cache.asMap().putIfAbsent(2, 99)).isNull();
    assertThat(cache.getIfPresent(2)).isEqualTo(99);
    // Expired entry was replaced with a fresh entry rather than mutated in place.
    assertThat(expiredEntry2.getAccessTime()).isEqualTo(0L);
    assertSegmentCounts(segment, /* expectedCount= */ 2, /* expectedTotalWeight= */ 6L);

    RemovalNotification<Integer, Integer> notification = listener.poll();
    assertThat(notification.getKey()).isEqualTo(2);
    assertThat(notification.getValue()).isEqualTo(10);
    assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertThat(listener.isEmpty()).isTrue();
  }

  public void testPutDoesNotReturnMissedExpiredEntryOrEmitReplaced() {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<Integer, Integer> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Integer, Integer> cache = createCacheWithMissedExpiredKey2(ticker, listener);
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    Segment<Integer, Integer> segment = localCache.segments[0];
    ReferenceEntry<Integer, Integer> expiredEntry2 = localCache.getEntry(2);

    assertThat(cache.asMap().put(2, 99)).isNull();
    assertThat(cache.getIfPresent(2)).isEqualTo(99);
    assertThat(expiredEntry2.getAccessTime()).isEqualTo(0L);
    assertSegmentCounts(segment, /* expectedCount= */ 2, /* expectedTotalWeight= */ 6L);

    RemovalNotification<Integer, Integer> notification = listener.poll();
    assertThat(notification.getKey()).isEqualTo(2);
    assertThat(notification.getValue()).isEqualTo(10);
    assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertThat(listener.isEmpty()).isTrue();
  }

  public void testReplaceConditionalDoesNotReviveMissedExpiredEntry() {
    for (int expectedOldValue : new int[] {10, 999}) {
      FakeTicker ticker = new FakeTicker();
      QueuingRemovalListener<Integer, Integer> listener =
          TestingRemovalListeners.queuingRemovalListener();
      Cache<Integer, Integer> cache = createCacheWithMissedExpiredKey2(ticker, listener);
      LocalCache<Integer, Integer> localCache = toLocalCache(cache);
      Segment<Integer, Integer> segment = localCache.segments[0];

      assertThat(cache.asMap().replace(2, expectedOldValue, 99)).isFalse();
      assertThat(cache.getIfPresent(2)).isNull();
      assertThat(localCache.getEntry(2)).isNull();
      assertSegmentCounts(segment, /* expectedCount= */ 1, /* expectedTotalWeight= */ 3L);

      RemovalNotification<Integer, Integer> notification = listener.poll();
      assertThat(notification.getKey()).isEqualTo(2);
      assertThat(notification.getValue()).isEqualTo(10);
      assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPIRED);
      assertThat(listener.isEmpty()).isTrue();
    }
  }

  public void testReplaceUnconditionalDoesNotReviveMissedExpiredEntry() {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<Integer, Integer> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Integer, Integer> cache = createCacheWithMissedExpiredKey2(ticker, listener);
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    Segment<Integer, Integer> segment = localCache.segments[0];

    assertThat(cache.asMap().replace(2, 99)).isNull();
    assertThat(cache.getIfPresent(2)).isNull();
    assertThat(localCache.getEntry(2)).isNull();
    assertSegmentCounts(segment, /* expectedCount= */ 1, /* expectedTotalWeight= */ 3L);

    RemovalNotification<Integer, Integer> notification = listener.poll();
    assertThat(notification.getKey()).isEqualTo(2);
    assertThat(notification.getValue()).isEqualTo(10);
    assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertThat(listener.isEmpty()).isTrue();
  }

  public void testRemoveDoesNotReturnMissedExpiredEntryOrEmitExplicit() {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<Integer, Integer> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Integer, Integer> cache = createCacheWithMissedExpiredKey2(ticker, listener);
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    Segment<Integer, Integer> segment = localCache.segments[0];

    assertThat(cache.asMap().remove(2)).isNull();
    assertThat(localCache.getEntry(2)).isNull();
    assertSegmentCounts(segment, /* expectedCount= */ 1, /* expectedTotalWeight= */ 3L);

    RemovalNotification<Integer, Integer> notification = listener.poll();
    assertThat(notification.getKey()).isEqualTo(2);
    assertThat(notification.getValue()).isEqualTo(10);
    assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertThat(listener.isEmpty()).isTrue();
  }

  public void testRemoveConditionalDoesNotMatchMissedExpiredEntry() {
    for (int valueToRemove : new int[] {10, 999}) {
      FakeTicker ticker = new FakeTicker();
      QueuingRemovalListener<Integer, Integer> listener =
          TestingRemovalListeners.queuingRemovalListener();
      Cache<Integer, Integer> cache = createCacheWithMissedExpiredKey2(ticker, listener);
      LocalCache<Integer, Integer> localCache = toLocalCache(cache);
      Segment<Integer, Integer> segment = localCache.segments[0];

      assertThat(cache.asMap().remove(2, valueToRemove)).isFalse();
      assertThat(localCache.getEntry(2)).isNull();
      assertSegmentCounts(segment, /* expectedCount= */ 1, /* expectedTotalWeight= */ 3L);

      RemovalNotification<Integer, Integer> notification = listener.poll();
      assertThat(notification.getKey()).isEqualTo(2);
      assertThat(notification.getValue()).isEqualTo(10);
      assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPIRED);
      assertThat(listener.isEmpty()).isTrue();
    }
  }

  public void testInvalidateAllEmitsExpiredForMissedExpiredEntry() {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<Integer, Integer> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Integer, Integer> cache = createCacheWithMissedExpiredKey2(ticker, listener);

    cache.invalidateAll();

    RemovalNotification<Integer, Integer> first = listener.poll();
    RemovalNotification<Integer, Integer> second = listener.poll();
    assertThat(listener.isEmpty()).isTrue();
    RemovalNotification<Integer, Integer> key1Notification = (first.getKey() == 1) ? first : second;
    RemovalNotification<Integer, Integer> key2Notification = (first.getKey() == 2) ? first : second;
    assertThat(key1Notification.getCause()).isEqualTo(RemovalCause.EXPLICIT);
    assertThat(key2Notification.getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertThat(cache.stats().evictionCount()).isEqualTo(1L);
  }

  public void testPutOnMissedExpiredRefreshingEntry() throws Exception {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<Integer, Integer> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Integer, Integer> cache = createCacheWithMissedExpiredKey2(ticker, listener);
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    Segment<Integer, Integer> segment = localCache.segments[0];
    ReferenceEntry<Integer, Integer> entry2 = localCache.getEntry(2);
    ValueReference<Integer, Integer> activeOldRef = entry2.getValueReference();
    LoadingValueReference<Integer, Integer> refreshingRef =
        new LoadingValueReference<>(activeOldRef);
    entry2.setValueReference(refreshingRef);

    assertThat(cache.asMap().put(2, 99)).isNull();
    assertThat(cache.getIfPresent(2)).isEqualTo(99);
    // Expired refreshing entry was unlinked rather than revived in place, while refresh waiters are
    // unblocked with the newly written value.
    assertThat(entry2.getAccessTime()).isEqualTo(0L);
    assertThat(localCache.getEntry(2)).isNotSameInstanceAs(entry2);
    assertThat(refreshingRef.waitForValue()).isEqualTo(99);
    assertThat(refreshingRef.waitForPublishedValue()).isEqualTo(99);
    assertSegmentCounts(segment, /* expectedCount= */ 2, /* expectedTotalWeight= */ 6L);

    RemovalNotification<Integer, Integer> notification = listener.poll();
    assertThat(notification.getKey()).isEqualTo(2);
    assertThat(notification.getValue()).isEqualTo(10);
    assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertThat(listener.isEmpty()).isTrue();
  }

  public void testPutWeigherThrowsOnMissedExpiredRefreshingEntryDoesNotPublish() {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<Integer, Integer> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Integer, Integer> cache =
        createCacheWithMissedExpiredKey2(
            ticker,
            listener,
            (Integer k, Integer v) -> {
              if (k == 2 && v == 99) {
                throw new IllegalStateException("weigh failed");
              }
              return 3;
            });
    LocalCache<Integer, Integer> localCache = toLocalCache(cache);
    ReferenceEntry<Integer, Integer> entry2 = localCache.getEntry(2);
    ValueReference<Integer, Integer> activeOldRef = entry2.getValueReference();
    LoadingValueReference<Integer, Integer> refreshingRef =
        new LoadingValueReference<>(activeOldRef);
    entry2.setValueReference(refreshingRef);

    assertThrows(IllegalStateException.class, () -> cache.put(2, 99));
    assertThat(cache.getIfPresent(2)).isNull();
    assertThat(localCache.getEntry(2)).isNull();
    assertThat(refreshingRef.futureValue.isDone()).isFalse();
    assertThat(refreshingRef.publishedValue.isDone()).isFalse();

    RemovalNotification<Integer, Integer> notification = listener.poll();
    assertThat(notification.getKey()).isEqualTo(2);
    assertThat(notification.getValue()).isEqualTo(10);
    assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertThat(listener.isEmpty()).isTrue();
  }

  private static void runRemovalScheduler(
      LoadingCache<String, Integer> cache,
      CountingRemovalListener<String, Integer> removalListener,
      WatchedCreatorLoader loader,
      FakeTicker ticker,
      String keyPrefix,
      long ttl) {
    loader.setKeyPrefix(keyPrefix);

    int shift1 = 10 + VALUE_PREFIX;
    loader.setValuePrefix(shift1);
    // fill with initial data
    for (int i = 0; i < 10; i++) {
      assertThat(cache.getUnchecked(keyPrefix + i)).isEqualTo(i + shift1);
    }
    assertThat(CacheTesting.expirationQueueSize(cache)).isEqualTo(10);
    assertThat(removalListener.getCount()).isEqualTo(0);

    // wait, so that entries have just 10 ms to live
    ticker.advance(ttl * 2 / 3, MILLISECONDS);

    assertThat(CacheTesting.expirationQueueSize(cache)).isEqualTo(10);
    assertThat(removalListener.getCount()).isEqualTo(0);

    int shift2 = shift1 + 10;
    loader.setValuePrefix(shift2);
    // fill with new data - has to live for 20 ms more
    for (int i = 0; i < 10; i++) {
      cache.invalidate(keyPrefix + i);
      assertWithMessage("key: %s%s", keyPrefix, i)
          .that(cache.getUnchecked(keyPrefix + i))
          .isEqualTo(i + shift2);
    }
    assertThat(CacheTesting.expirationQueueSize(cache)).isEqualTo(10);
    assertThat(removalListener.getCount()).isEqualTo(10); // these are the invalidated ones

    // old timeouts must expire after this wait
    ticker.advance(ttl * 2 / 3, MILLISECONDS);

    assertThat(CacheTesting.expirationQueueSize(cache)).isEqualTo(10);
    assertThat(removalListener.getCount()).isEqualTo(10);

    // check that new values are still there - they still have 10 ms to live
    for (int i = 0; i < 10; i++) {
      loader.reset();
      assertThat(cache.getUnchecked(keyPrefix + i)).isEqualTo(i + shift2);
      assertWithMessage("Creator should NOT have been called @#%s", i)
          .that(loader.wasCalled())
          .isFalse();
    }
    assertThat(removalListener.getCount()).isEqualTo(10);
  }

  private static void getAll(LoadingCache<Integer, Integer> cache, List<Integer> keys) {
    for (int i : keys) {
      cache.getUnchecked(i);
    }
  }

  private static class WatchedCreatorLoader extends CacheLoader<String, Integer> {
    boolean wasCalled = false; // must be set in load()
    String keyPrefix = KEY_PREFIX;
    int valuePrefix = VALUE_PREFIX;

    WatchedCreatorLoader() {}

    void reset() {
      wasCalled = false;
    }

    boolean wasCalled() {
      return wasCalled;
    }

    void setKeyPrefix(String keyPrefix) {
      this.keyPrefix = keyPrefix;
    }

    void setValuePrefix(int valuePrefix) {
      this.valuePrefix = valuePrefix;
    }

    @Override
    public Integer load(String key) {
      wasCalled = true;
      return valuePrefix + parseInt(key.substring(keyPrefix.length()));
    }
  }
}
