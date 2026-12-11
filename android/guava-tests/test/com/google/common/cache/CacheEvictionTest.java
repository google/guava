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
import static com.google.common.cache.TestingRemovalListeners.queuingRemovalListener;
import static com.google.common.cache.TestingWeighers.constantWeigher;
import static com.google.common.cache.TestingWeighers.countingWeigher;
import static com.google.common.cache.TestingWeighers.intKeyWeigher;
import static com.google.common.cache.TestingWeighers.intValueWeigher;
import static com.google.common.cache.TestingWeighers.negativeOrWeightedWeigher;
import static com.google.common.cache.TestingWeighers.throwingOrMappedWeigher;
import static com.google.common.cache.TestingWeighers.throwingOrWeightedWeigher;
import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;
import static java.lang.Math.min;
import static java.util.Arrays.asList;
import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.cache.CacheTesting.Receiver;
import com.google.common.cache.LocalCache.Segment;
import com.google.common.cache.TestingCacheLoaders.IdentityLoader;
import com.google.common.cache.TestingRemovalListeners.CountingRemovalListener;
import com.google.common.cache.TestingRemovalListeners.QueuingRemovalListener;
import com.google.common.collect.ImmutableMap;
import com.google.common.testing.FakeTicker;
import com.google.common.util.concurrent.SettableFuture;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import junit.framework.TestCase;
import org.jspecify.annotations.NullUnmarked;

/**
 * Tests relating to cache eviction: what does and doesn't count toward maximumSize, what happens
 * when maximumSize is reached, etc.
 *
 * @author mike nonemacher
 */
@GwtIncompatible
@J2ktIncompatible
@NullUnmarked
public class CacheEvictionTest extends TestCase {
  static final int MAX_SIZE = 100;
  // Strongly retained sentinel for simulateValueReclamation() tests so GC cannot collect and
  // enqueue the WeakValueReference before simulateValueReclamation() runs.
  private static final Object RECLAIMED_VALUE_SENTINEL = new Object();

  public void testEviction_setMaxSegmentSize() {
    IdentityLoader<Object> loader = identityLoader();
    for (int i = 1; i < 1000; i++) {
      LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().maximumSize(i).build(loader);
      assertThat(CacheTesting.getTotalSegmentSize(cache)).isEqualTo(i);
    }
  }

  public void testEviction_setMaxSegmentWeight() {
    IdentityLoader<Object> loader = identityLoader();
    for (int i = 1; i < 1000; i++) {
      LoadingCache<Object, Object> cache =
          CacheBuilder.newBuilder().maximumWeight(i).weigher(constantWeigher(1)).build(loader);
      assertThat(CacheTesting.getTotalSegmentSize(cache)).isEqualTo(i);
    }
  }

  public void testEviction_maxSizeOneSegment() {
    IdentityLoader<Integer> loader = identityLoader();
    LoadingCache<Integer, Integer> cache =
        CacheBuilder.newBuilder().concurrencyLevel(1).maximumSize(MAX_SIZE).build(loader);
    for (int i = 0; i < 2 * MAX_SIZE; i++) {
      cache.getUnchecked(i);
      assertThat(cache.size()).isEqualTo(min(i + 1, MAX_SIZE));
    }

    assertThat(cache.size()).isEqualTo(MAX_SIZE);
    CacheTesting.checkValidState(cache);
  }

  public void testEviction_maxWeightOneSegment() {
    IdentityLoader<Integer> loader = identityLoader();
    LoadingCache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(2 * MAX_SIZE)
            .weigher(constantWeigher(2))
            .build(loader);
    for (int i = 0; i < 2 * MAX_SIZE; i++) {
      cache.getUnchecked(i);
      assertThat(cache.size()).isEqualTo(min(i + 1, MAX_SIZE));
    }

    assertThat(cache.size()).isEqualTo(MAX_SIZE);
    CacheTesting.checkValidState(cache);
  }

  public void testEviction_maxSize() {
    CountingRemovalListener<Integer, Integer> removalListener = countingRemovalListener();
    IdentityLoader<Integer> loader = identityLoader();
    LoadingCache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .maximumSize(MAX_SIZE)
            .removalListener(removalListener)
            .build(loader);
    for (int i = 0; i < 2 * MAX_SIZE; i++) {
      cache.getUnchecked(i);
      assertThat(cache.size()).isAtMost(MAX_SIZE);
    }

    assertThat(CacheTesting.accessQueueSize(cache)).isEqualTo(MAX_SIZE);
    assertThat(cache.size()).isEqualTo(MAX_SIZE);
    CacheTesting.processPendingNotifications(cache);
    assertThat(removalListener.getCount()).isEqualTo(MAX_SIZE);
    CacheTesting.checkValidState(cache);
  }

  public void testEviction_maxWeight() {
    CountingRemovalListener<Integer, Integer> removalListener = countingRemovalListener();
    IdentityLoader<Integer> loader = identityLoader();
    LoadingCache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .maximumWeight(2 * MAX_SIZE)
            .weigher(constantWeigher(2))
            .removalListener(removalListener)
            .build(loader);
    for (int i = 0; i < 2 * MAX_SIZE; i++) {
      cache.getUnchecked(i);
      assertThat(cache.size()).isAtMost(MAX_SIZE);
    }

    assertThat(CacheTesting.accessQueueSize(cache)).isEqualTo(MAX_SIZE);
    assertThat(cache.size()).isEqualTo(MAX_SIZE);
    CacheTesting.processPendingNotifications(cache);
    assertThat(removalListener.getCount()).isEqualTo(MAX_SIZE);
    CacheTesting.checkValidState(cache);
  }

  /**
   * With an unlimited-size cache with maxWeight of 0, entries weighing 0 should still be cached.
   * Entries with positive weight should not be cached (nor dump existing cache).
   */
  public void testEviction_maxWeight_zero() {
    CountingRemovalListener<Integer, Integer> removalListener = countingRemovalListener();
    IdentityLoader<Integer> loader = identityLoader();

    // Even numbers are free, odd are too expensive
    Weigher<Integer, Integer> evensOnly = (k, v) -> k % 2;

    LoadingCache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(0)
            .weigher(evensOnly)
            .removalListener(removalListener)
            .build(loader);

    // 1 won't be cached
    assertThat(cache.getUnchecked(1)).isEqualTo(1);
    assertThat(cache.asMap().keySet()).isEmpty();

    CacheTesting.processPendingNotifications(cache);
    assertThat(removalListener.getCount()).isEqualTo(1);

    // 2 will be cached
    assertThat(cache.getUnchecked(2)).isEqualTo(2);
    assertThat(cache.asMap().keySet()).containsExactly(2);

    CacheTesting.processPendingNotifications(cache);
    CacheTesting.checkValidState(cache);
    assertThat(removalListener.getCount()).isEqualTo(1);

    // 4 will be cached
    assertThat(cache.getUnchecked(4)).isEqualTo(4);
    assertThat(cache.asMap().keySet()).containsExactly(2, 4);

    CacheTesting.processPendingNotifications(cache);
    assertThat(removalListener.getCount()).isEqualTo(1);

    // 5 won't be cached, won't dump cache
    assertThat(cache.getUnchecked(5)).isEqualTo(5);
    assertThat(cache.asMap().keySet()).containsExactly(2, 4);

    CacheTesting.processPendingNotifications(cache);
    assertThat(removalListener.getCount()).isEqualTo(2);

    // Should we pepper more of these calls throughout the above? Where?
    CacheTesting.checkValidState(cache);
  }

  /**
   * Tests that when a single entry exceeds the segment's max weight, the new entry is immediately
   * evicted and nothing else.
   */
  public void testEviction_maxWeight_entryTooBig() {
    CountingRemovalListener<Integer, Integer> removalListener = countingRemovalListener();
    IdentityLoader<Integer> loader = identityLoader();

    LoadingCache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(4)
            .weigher(intValueWeigher())
            .removalListener(removalListener)
            .build(loader);

    // caches 2
    assertThat(cache.getUnchecked(2)).isEqualTo(2);
    assertThat(cache.asMap().keySet()).containsExactly(2);

    CacheTesting.processPendingNotifications(cache);
    assertThat(removalListener.getCount()).isEqualTo(0);

    // caches 3, evicts 2
    assertThat(cache.getUnchecked(3)).isEqualTo(3);
    assertThat(cache.asMap().keySet()).containsExactly(3);

    CacheTesting.processPendingNotifications(cache);
    assertThat(removalListener.getCount()).isEqualTo(1);

    // doesn't cache 5, doesn't evict
    assertThat(cache.getUnchecked(5)).isEqualTo(5);
    assertThat(cache.asMap().keySet()).containsExactly(3);

    CacheTesting.processPendingNotifications(cache);
    assertThat(removalListener.getCount()).isEqualTo(2);

    // caches 1, evicts nothing
    assertThat(cache.getUnchecked(1)).isEqualTo(1);
    assertThat(cache.asMap().keySet()).containsExactly(3, 1);

    CacheTesting.processPendingNotifications(cache);
    assertThat(removalListener.getCount()).isEqualTo(2);

    // caches 4, evicts 1 and 3
    assertThat(cache.getUnchecked(4)).isEqualTo(4);
    assertThat(cache.asMap().keySet()).containsExactly(4);

    CacheTesting.processPendingNotifications(cache);
    assertThat(removalListener.getCount()).isEqualTo(4);

    // Should we pepper more of these calls throughout the above? Where?
    CacheTesting.checkValidState(cache);
  }

  public void testEviction_overflow() {
    CountingRemovalListener<Object, Object> removalListener = countingRemovalListener();
    IdentityLoader<Object> loader = identityLoader();
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(1L << 31)
            .weigher(constantWeigher(Integer.MAX_VALUE))
            .removalListener(removalListener)
            .build(loader);
    cache.getUnchecked(objectWithHash(0));
    cache.getUnchecked(objectWithHash(0));
    CacheTesting.processPendingNotifications(cache);
    assertThat(removalListener.getCount()).isEqualTo(1);
  }

  public void testUpdateRecency_onGet() {
    IdentityLoader<Integer> loader = identityLoader();
    LoadingCache<Integer, Integer> cache =
        CacheBuilder.newBuilder().maximumSize(MAX_SIZE).build(loader);
    CacheTesting.checkRecency(
        cache,
        MAX_SIZE,
        new Receiver<ReferenceEntry<Integer, Integer>>() {
          @Override
          public void accept(ReferenceEntry<Integer, Integer> entry) {
            cache.getUnchecked(entry.getKey());
          }
        });
  }

  public void testUpdateRecency_onInvalidate() {
    IdentityLoader<Integer> loader = identityLoader();
    LoadingCache<Integer, Integer> cache =
        CacheBuilder.newBuilder().maximumSize(MAX_SIZE).concurrencyLevel(1).build(loader);
    CacheTesting.checkRecency(
        cache,
        MAX_SIZE,
        new Receiver<ReferenceEntry<Integer, Integer>>() {
          @Override
          public void accept(ReferenceEntry<Integer, Integer> entry) {
            Integer key = entry.getKey();
            cache.invalidate(key);
          }
        });
  }

  public void testEviction_lru() {
    // test lru within a single segment
    IdentityLoader<Integer> loader = identityLoader();
    LoadingCache<Integer, Integer> cache =
        CacheBuilder.newBuilder().concurrencyLevel(1).maximumSize(10).build(loader);
    CacheTesting.warmUp(cache, 0, 10);
    Set<Integer> keySet = cache.asMap().keySet();
    assertThat(keySet).containsExactly(0, 1, 2, 3, 4, 5, 6, 7, 8, 9);

    // re-order
    getAll(cache, asList(0, 1, 2));
    CacheTesting.drainRecencyQueues(cache);
    assertThat(keySet).containsExactly(3, 4, 5, 6, 7, 8, 9, 0, 1, 2);

    // evict 3, 4, 5
    getAll(cache, asList(10, 11, 12));
    CacheTesting.drainRecencyQueues(cache);
    assertThat(keySet).containsExactly(6, 7, 8, 9, 0, 1, 2, 10, 11, 12);

    // re-order
    getAll(cache, asList(6, 7, 8));
    CacheTesting.drainRecencyQueues(cache);
    assertThat(keySet).containsExactly(9, 0, 1, 2, 10, 11, 12, 6, 7, 8);

    // evict 9, 0, 1
    getAll(cache, asList(13, 14, 15));
    CacheTesting.drainRecencyQueues(cache);
    assertThat(keySet).containsExactly(2, 10, 11, 12, 6, 7, 8, 13, 14, 15);
  }

  public void testEviction_weightedLru() {
    // test weighted lru within a single segment
    IdentityLoader<Integer> loader = identityLoader();
    LoadingCache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(45)
            .weigher(intKeyWeigher())
            .build(loader);
    CacheTesting.warmUp(cache, 0, 10);
    Set<Integer> keySet = cache.asMap().keySet();
    assertThat(keySet).containsExactly(0, 1, 2, 3, 4, 5, 6, 7, 8, 9);

    // re-order
    getAll(cache, asList(0, 1, 2));
    CacheTesting.drainRecencyQueues(cache);
    assertThat(keySet).containsExactly(3, 4, 5, 6, 7, 8, 9, 0, 1, 2);

    // evict 3, 4, 5
    getAll(cache, asList(10));
    CacheTesting.drainRecencyQueues(cache);
    assertThat(keySet).containsExactly(6, 7, 8, 9, 0, 1, 2, 10);

    // re-order
    getAll(cache, asList(6, 7, 8));
    CacheTesting.drainRecencyQueues(cache);
    assertThat(keySet).containsExactly(9, 0, 1, 2, 10, 6, 7, 8);

    // evict 9, 1, 2, 10
    getAll(cache, asList(15));
    CacheTesting.drainRecencyQueues(cache);
    assertThat(keySet).containsExactly(0, 6, 7, 8, 15);

    // fill empty space
    getAll(cache, asList(9));
    CacheTesting.drainRecencyQueues(cache);
    assertThat(keySet).containsExactly(0, 6, 7, 8, 15, 9);

    // evict 6
    getAll(cache, asList(1));
    CacheTesting.drainRecencyQueues(cache);
    assertThat(keySet).containsExactly(0, 7, 8, 15, 9, 1);
  }

  public void testEviction_overweight() {
    // test weighted lru within a single segment
    IdentityLoader<Integer> loader = identityLoader();
    LoadingCache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(45)
            .weigher(intKeyWeigher())
            .build(loader);
    CacheTesting.warmUp(cache, 0, 10);
    Set<Integer> keySet = cache.asMap().keySet();
    assertThat(keySet).containsExactly(0, 1, 2, 3, 4, 5, 6, 7, 8, 9);

    // add an at-the-maximum-weight entry
    getAll(cache, asList(45));
    CacheTesting.drainRecencyQueues(cache);
    assertThat(keySet).containsExactly(0, 45);

    // add an over-the-maximum-weight entry
    getAll(cache, asList(46));
    CacheTesting.drainRecencyQueues(cache);
    assertThat(keySet).contains(0);
  }

  public void testEviction_invalidateAll() {
    // test that .invalidateAll() resets total weight state correctly
    IdentityLoader<Integer> loader = identityLoader();
    LoadingCache<Integer, Integer> cache =
        CacheBuilder.newBuilder().concurrencyLevel(1).maximumSize(10).build(loader);

    Set<Integer> keySet = cache.asMap().keySet();
    assertThat(keySet).isEmpty();

    // add 0, 1, 2, 3, 4
    getAll(cache, asList(0, 1, 2, 3, 4));
    CacheTesting.drainRecencyQueues(cache);
    assertThat(keySet).containsExactly(0, 1, 2, 3, 4);

    // invalidate all
    cache.invalidateAll();
    CacheTesting.drainRecencyQueues(cache);
    assertThat(keySet).isEmpty();

    // add 5, 6, 7, 8, 9, 10, 11, 12
    getAll(cache, asList(5, 6, 7, 8, 9, 10, 11, 12));
    CacheTesting.drainRecencyQueues(cache);
    assertThat(keySet).containsExactly(5, 6, 7, 8, 9, 10, 11, 12);
  }

  public void testPut_liveReplacement_weigherThrows_preservesStateAndWeight() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> cache =
        createWeightedCache(10, throwingOrWeightedWeigher("bad", 5), listener);
    Segment<String, String> segment = CacheTesting.singleSegment(cache);

    cache.put("k", "v1");
    int modCountBefore = segment.modCount;

    IllegalArgumentException thrown =
        assertThrows(IllegalArgumentException.class, () -> cache.put("k", "bad"));
    assertThat(thrown).hasMessageThat().isEqualTo("weigh failed");

    assertThat(cache.getIfPresent("k")).isEqualTo("v1");
    assertThat(segment.count).isEqualTo(1);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    CacheTesting.assertSegmentTotalWeight(segment, 5);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testPut_liveReplacement_weigherThrows_subsequentEvictionPreservesWeight() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> cache =
        createWeightedCache(10, throwingOrWeightedWeigher("bad", 5), listener);
    Segment<String, String> segment = CacheTesting.singleSegment(cache);

    cache.put("k", "v1");
    assertThrows(IllegalArgumentException.class, () -> cache.put("k", "bad"));

    cache.put("k2", "v2");
    cache.put("k3", "v3"); // evicts LRU entry "k" (total weight 10)

    assertThat(cache.getIfPresent("k")).isNull();
    CacheTesting.assertSegmentTotalWeight(segment, 10);
    RemovalNotification<String, String> evicted = listener.poll();
    assertThat(evicted.getKey()).isEqualTo("k");
    assertThat(evicted.getValue()).isEqualTo("v1");
    assertThat(evicted.getCause()).isEqualTo(RemovalCause.SIZE);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testPut_liveReplacement_negativeWeight_preservesStateAndWeight() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> cache =
        createWeightedCache(100, negativeOrWeightedWeigher("neg", 5), listener);
    Segment<String, String> segment = CacheTesting.singleSegment(cache);

    cache.put("k", "v1");
    int modCountBefore = segment.modCount;

    IllegalStateException thrown =
        assertThrows(IllegalStateException.class, () -> cache.put("k", "neg"));
    assertThat(thrown).hasMessageThat().contains("non-negative");

    assertThat(cache.getIfPresent("k")).isEqualTo("v1");
    assertThat(segment.count).isEqualTo(1);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    CacheTesting.assertSegmentTotalWeight(segment, 5);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testPut_collectedWeakValue_weigherThrows_preservesWeightUntilCleanup() {
    QueuingRemovalListener<String, Object> listener = queuingRemovalListener();
    Object badValue = new Object();
    Cache<String, Object> cache =
        createWeakValueWeightedCache(throwingOrWeightedWeigher(badValue, 5), listener);
    Segment<String, Object> segment = CacheTesting.singleSegment(cache);

    cache.put("k", RECLAIMED_VALUE_SENTINEL);
    CacheTesting.simulateValueReclamation(cache, "k");
    int modCountBefore = segment.modCount;

    IllegalArgumentException thrown =
        assertThrows(IllegalArgumentException.class, () -> cache.put("k", badValue));
    assertThat(thrown).hasMessageThat().isEqualTo("weigh failed");

    assertThat(listener).isEmpty();
    assertThat(segment.count).isEqualTo(1);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    CacheTesting.assertSegmentTotalWeight(segment, 5);

    CacheTesting.enqueueValueReference(cache, "k");
    cache.cleanUp();

    RemovalNotification<String, Object> collected = listener.poll();
    assertThat(collected.getKey()).isEqualTo("k");
    assertThat(collected.getValue()).isNull();
    assertThat(collected.getCause()).isEqualTo(RemovalCause.COLLECTED);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentTotalWeight(segment, 0);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testPut_collectedWeakValue_negativeWeight_preservesWeightUntilCleanup() {
    QueuingRemovalListener<String, Object> listener = queuingRemovalListener();
    Object negValue = new Object();
    Cache<String, Object> cache =
        createWeakValueWeightedCache(negativeOrWeightedWeigher(negValue, 5), listener);
    Segment<String, Object> segment = CacheTesting.singleSegment(cache);

    cache.put("k", RECLAIMED_VALUE_SENTINEL);
    CacheTesting.simulateValueReclamation(cache, "k");
    int modCountBefore = segment.modCount;

    IllegalStateException thrown =
        assertThrows(IllegalStateException.class, () -> cache.put("k", negValue));
    assertThat(thrown).hasMessageThat().contains("non-negative");

    assertThat(listener).isEmpty();
    assertThat(segment.count).isEqualTo(1);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    CacheTesting.assertSegmentTotalWeight(segment, 5);

    CacheTesting.enqueueValueReference(cache, "k");
    cache.cleanUp();

    RemovalNotification<String, Object> collected = listener.poll();
    assertThat(collected.getKey()).isEqualTo("k");
    assertThat(collected.getValue()).isNull();
    assertThat(collected.getCause()).isEqualTo(RemovalCause.COLLECTED);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentTotalWeight(segment, 0);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testPutIfAbsent_collectedWeakValue_weigherThrows_preservesWeightUntilCleanup() {
    QueuingRemovalListener<String, Object> listener = queuingRemovalListener();
    Object badValue = new Object();
    Cache<String, Object> cache =
        createWeakValueWeightedCache(throwingOrWeightedWeigher(badValue, 5), listener);
    Segment<String, Object> segment = CacheTesting.singleSegment(cache);

    cache.put("k", RECLAIMED_VALUE_SENTINEL);
    CacheTesting.simulateValueReclamation(cache, "k");
    int modCountBefore = segment.modCount;

    ConcurrentMap<String, Object> map = cache.asMap();
    IllegalArgumentException thrown =
        assertThrows(IllegalArgumentException.class, () -> map.putIfAbsent("k", badValue));
    assertThat(thrown).hasMessageThat().isEqualTo("weigh failed");

    assertThat(listener).isEmpty();
    assertThat(segment.count).isEqualTo(1);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    CacheTesting.assertSegmentTotalWeight(segment, 5);

    CacheTesting.enqueueValueReference(cache, "k");
    cache.cleanUp();

    RemovalNotification<String, Object> collected = listener.poll();
    assertThat(collected.getKey()).isEqualTo("k");
    assertThat(collected.getValue()).isNull();
    assertThat(collected.getCause()).isEqualTo(RemovalCause.COLLECTED);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentTotalWeight(segment, 0);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testPut_absentKey_weigherThrows_leavesCacheEmpty() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> cache =
        createWeightedCache(100, throwingOrWeightedWeigher("bad", 5), listener);
    Segment<String, String> segment = CacheTesting.singleSegment(cache);
    int modCountBefore = segment.modCount;

    IllegalArgumentException thrown =
        assertThrows(IllegalArgumentException.class, () -> cache.put("k", "bad"));
    assertThat(thrown).hasMessageThat().isEqualTo("weigh failed");

    assertThat(cache.getIfPresent("k")).isNull();
    assertThat(segment.count).isEqualTo(0);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    CacheTesting.assertSegmentTotalWeight(segment, 0);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testPut_absentKey_negativeWeight_leavesCacheEmpty() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> cache =
        createWeightedCache(100, negativeOrWeightedWeigher("neg", 5), listener);
    Segment<String, String> segment = CacheTesting.singleSegment(cache);
    int modCountBefore = segment.modCount;

    IllegalStateException thrown =
        assertThrows(IllegalStateException.class, () -> cache.put("k", "neg"));
    assertThat(thrown).hasMessageThat().contains("non-negative");

    assertThat(cache.getIfPresent("k")).isNull();
    assertThat(segment.count).isEqualTo(0);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    CacheTesting.assertSegmentTotalWeight(segment, 0);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testPut_missedExpiredEntry_weigherThrows_purgesExpiredEntryCleanly() {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> cache =
        createExpiringWeightedCache(ticker, throwingOrWeightedWeigher("bad", 3), listener);
    Segment<String, String> segment = CacheTesting.singleSegment(cache);

    ticker.advance(1, NANOSECONDS);
    cache.put("k2", "v2");
    cache.put("k1", "v1");
    CacheTesting.expireEntryWhileKeepingHeadLive(cache, ticker, "k1");

    IllegalArgumentException thrown =
        assertThrows(IllegalArgumentException.class, () -> cache.put("k1", "bad"));
    assertThat(thrown).hasMessageThat().isEqualTo("weigh failed");

    assertThat(cache.getIfPresent("k1")).isNull();
    assertThat(cache.getIfPresent("k2")).isEqualTo("v2");
    assertThat(segment.count).isEqualTo(1);
    CacheTesting.assertSegmentTotalWeight(segment, 3);
    RemovalNotification<String, String> expired = listener.poll();
    assertThat(expired.getKey()).isEqualTo("k1");
    assertThat(expired.getValue()).isEqualTo("v1");
    assertThat(expired.getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testPut_missedExpiredEntry_negativeWeight_purgesExpiredEntryCleanly() {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> cache =
        createExpiringWeightedCache(ticker, negativeOrWeightedWeigher("neg", 3), listener);
    Segment<String, String> segment = CacheTesting.singleSegment(cache);

    ticker.advance(1, NANOSECONDS);
    cache.put("k2", "v2");
    cache.put("k1", "v1");
    CacheTesting.expireEntryWhileKeepingHeadLive(cache, ticker, "k1");

    IllegalStateException thrown =
        assertThrows(IllegalStateException.class, () -> cache.put("k1", "neg"));
    assertThat(thrown).hasMessageThat().contains("non-negative");

    assertThat(cache.getIfPresent("k1")).isNull();
    assertThat(cache.getIfPresent("k2")).isEqualTo("v2");
    assertThat(segment.count).isEqualTo(1);
    CacheTesting.assertSegmentTotalWeight(segment, 3);
    RemovalNotification<String, String> expired = listener.poll();
    assertThat(expired.getKey()).isEqualTo("k1");
    assertThat(expired.getValue()).isEqualTo("v1");
    assertThat(expired.getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testPut_duringConcurrentInitialLoad_weigherThrows_loaderCompletesAndWaiterUnblocks()
      throws Exception {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> cache =
        createWeightedCache(100, throwingOrWeightedWeigher("bad", 4), listener);
    Segment<String, String> segment = CacheTesting.singleSegment(cache);

    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadReturn = new CountDownLatch(1);
    CountDownLatch loadDone = new CountDownLatch(1);
    AtomicReference<Throwable> workerError = new AtomicReference<>();
    Thread loadThread =
        new Thread(() -> {
          try {
            assertThat(
                    cache.get(
                        "k",
                        () -> {
                          loadStarted.countDown();
                          allowLoadReturn.await();
                          return "loaded";
                        }))
                .isEqualTo("loaded");
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            loadDone.countDown();
          }
        });

    AtomicReference<String> waiterValue = new AtomicReference<>();
    CountDownLatch waiterDone = new CountDownLatch(1);
    Thread waiterThread =
        new Thread(() -> {
          try {
            waiterValue.set(cache.get("k", () -> "unexpected"));
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            waiterDone.countDown();
          }
        });

    try {
      loadThread.start();
      assertWithMessage("timed out waiting for load to start")
          .that(loadStarted.await(5, SECONDS))
          .isTrue();

      waiterThread.start();
      CacheTesting.awaitWaiting(waiterThread);

      int modCountBefore = segment.modCount;
      IllegalArgumentException thrown =
          assertThrows(IllegalArgumentException.class, () -> cache.put("k", "bad"));
      assertThat(thrown).hasMessageThat().isEqualTo("weigh failed");
      assertThat(segment.modCount).isEqualTo(modCountBefore);
      assertThat(listener).isEmpty();
      assertThat(waiterDone.getCount()).isEqualTo(1);

      allowLoadReturn.countDown();
      assertWithMessage("timed out waiting for waiter thread")
          .that(waiterDone.await(5, SECONDS))
          .isTrue();
      assertWithMessage("timed out waiting for loader thread")
          .that(loadDone.await(5, SECONDS))
          .isTrue();
    } finally {
      allowLoadReturn.countDown();
      loadThread.join(5000);
      waiterThread.join(5000);
    }

    assertThat(workerError.get()).isNull();
    assertThat(waiterValue.get()).isEqualTo("loaded");
    assertThat(cache.getIfPresent("k")).isEqualTo("loaded");
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentTotalWeight(segment, 4);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testPut_duringConcurrentActiveRefresh_weigherThrows_refreshCompletesCleanly() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    SettableFuture<String> reloadFuture = SettableFuture.create();
    LoadingCache<String, String> cache =
        CacheTesting.createRefreshableWeightedCache(
            listener,
            reloadFuture,
            throwingOrMappedWeigher("bad", ImmutableMap.of("v0", 3, "v1", 7), 1));
    Segment<String, String> segment = CacheTesting.singleSegment(cache);

    cache.put("k", "v0");
    cache.refresh("k");
    int modCountBefore = segment.modCount;

    IllegalArgumentException thrown =
        assertThrows(IllegalArgumentException.class, () -> cache.put("k", "bad"));
    assertThat(thrown).hasMessageThat().isEqualTo("weigh failed");

    assertThat(cache.getIfPresent("k")).isEqualTo("v0");
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    CacheTesting.assertSegmentTotalWeight(segment, 3);
    assertThat(listener).isEmpty();

    reloadFuture.set("v1");

    assertThat(cache.getIfPresent("k")).isEqualTo("v1");
    CacheTesting.assertSegmentTotalWeight(segment, 7);
    RemovalNotification<String, String> replaced = listener.poll();
    assertThat(replaced.getKey()).isEqualTo("k");
    assertThat(replaced.getValue()).isEqualTo("v0");
    assertThat(replaced.getCause()).isEqualTo(RemovalCause.REPLACED);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testReplaceTwoArg_liveEntry_weigherThrows_preservesStateAndWeight() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> cache =
        createWeightedCache(100, throwingOrWeightedWeigher("bad", 5), listener);
    Segment<String, String> segment = CacheTesting.singleSegment(cache);

    cache.put("k", "v1");
    int modCountBefore = segment.modCount;

    ConcurrentMap<String, String> map = cache.asMap();
    IllegalArgumentException thrown =
        assertThrows(IllegalArgumentException.class, () -> map.replace("k", "bad"));
    assertThat(thrown).hasMessageThat().isEqualTo("weigh failed");

    assertThat(cache.getIfPresent("k")).isEqualTo("v1");
    assertThat(segment.count).isEqualTo(1);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    CacheTesting.assertSegmentTotalWeight(segment, 5);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testReplaceTwoArg_liveEntry_negativeWeight_preservesStateAndWeight() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> cache =
        createWeightedCache(100, negativeOrWeightedWeigher("neg", 5), listener);
    Segment<String, String> segment = CacheTesting.singleSegment(cache);

    cache.put("k", "v1");
    int modCountBefore = segment.modCount;

    ConcurrentMap<String, String> map = cache.asMap();
    IllegalStateException thrown =
        assertThrows(IllegalStateException.class, () -> map.replace("k", "neg"));
    assertThat(thrown).hasMessageThat().contains("non-negative");

    assertThat(cache.getIfPresent("k")).isEqualTo("v1");
    assertThat(segment.count).isEqualTo(1);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    CacheTesting.assertSegmentTotalWeight(segment, 5);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testReplaceTwoArg_duringActiveRefresh_weigherThrows_refreshCompletesCleanly() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    SettableFuture<String> reloadFuture = SettableFuture.create();
    LoadingCache<String, String> cache =
        CacheTesting.createRefreshableWeightedCache(
            listener,
            reloadFuture,
            throwingOrMappedWeigher("bad", ImmutableMap.of("v0", 3, "v1", 7), 1));
    Segment<String, String> segment = CacheTesting.singleSegment(cache);

    cache.put("k", "v0");
    cache.refresh("k");
    int modCountBefore = segment.modCount;

    ConcurrentMap<String, String> map = cache.asMap();
    IllegalArgumentException thrown =
        assertThrows(IllegalArgumentException.class, () -> map.replace("k", "bad"));
    assertThat(thrown).hasMessageThat().isEqualTo("weigh failed");

    assertThat(cache.getIfPresent("k")).isEqualTo("v0");
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    CacheTesting.assertSegmentTotalWeight(segment, 3);
    assertThat(listener).isEmpty();

    reloadFuture.set("v1");

    assertThat(cache.getIfPresent("k")).isEqualTo("v1");
    CacheTesting.assertSegmentTotalWeight(segment, 7);
    RemovalNotification<String, String> replaced = listener.poll();
    assertThat(replaced.getKey()).isEqualTo("k");
    assertThat(replaced.getValue()).isEqualTo("v0");
    assertThat(replaced.getCause()).isEqualTo(RemovalCause.REPLACED);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testReplaceThreeArg_liveEntry_weigherThrows_preservesStateAndWeight() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> cache =
        createWeightedCache(100, throwingOrWeightedWeigher("bad", 5), listener);
    Segment<String, String> segment = CacheTesting.singleSegment(cache);

    cache.put("k", "v1");
    int modCountBefore = segment.modCount;

    ConcurrentMap<String, String> map = cache.asMap();
    IllegalArgumentException thrown =
        assertThrows(IllegalArgumentException.class, () -> map.replace("k", "v1", "bad"));
    assertThat(thrown).hasMessageThat().isEqualTo("weigh failed");

    assertThat(cache.getIfPresent("k")).isEqualTo("v1");
    assertThat(segment.count).isEqualTo(1);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    CacheTesting.assertSegmentTotalWeight(segment, 5);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testReplaceThreeArg_liveEntry_negativeWeight_preservesStateAndWeight() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> cache =
        createWeightedCache(100, negativeOrWeightedWeigher("neg", 5), listener);
    Segment<String, String> segment = CacheTesting.singleSegment(cache);

    cache.put("k", "v1");
    int modCountBefore = segment.modCount;

    ConcurrentMap<String, String> map = cache.asMap();
    IllegalStateException thrown =
        assertThrows(IllegalStateException.class, () -> map.replace("k", "v1", "neg"));
    assertThat(thrown).hasMessageThat().contains("non-negative");

    assertThat(cache.getIfPresent("k")).isEqualTo("v1");
    assertThat(segment.count).isEqualTo(1);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    CacheTesting.assertSegmentTotalWeight(segment, 5);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testReplaceThreeArg_duringActiveRefresh_weigherThrows_refreshCompletesCleanly() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    SettableFuture<String> reloadFuture = SettableFuture.create();
    LoadingCache<String, String> cache =
        CacheTesting.createRefreshableWeightedCache(
            listener,
            reloadFuture,
            throwingOrMappedWeigher("bad", ImmutableMap.of("v0", 3, "v1", 7), 1));
    Segment<String, String> segment = CacheTesting.singleSegment(cache);

    cache.put("k", "v0");
    cache.refresh("k");
    int modCountBefore = segment.modCount;

    ConcurrentMap<String, String> map = cache.asMap();
    IllegalArgumentException thrown =
        assertThrows(IllegalArgumentException.class, () -> map.replace("k", "v0", "bad"));
    assertThat(thrown).hasMessageThat().isEqualTo("weigh failed");

    assertThat(cache.getIfPresent("k")).isEqualTo("v0");
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    CacheTesting.assertSegmentTotalWeight(segment, 3);
    assertThat(listener).isEmpty();

    reloadFuture.set("v1");

    assertThat(cache.getIfPresent("k")).isEqualTo("v1");
    CacheTesting.assertSegmentTotalWeight(segment, 7);
    RemovalNotification<String, String> replaced = listener.poll();
    assertThat(replaced.getKey()).isEqualTo("k");
    assertThat(replaced.getValue()).isEqualTo("v0");
    assertThat(replaced.getCause()).isEqualTo(RemovalCause.REPLACED);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testPutIfAbsent_liveEntryHit_doesNotInvokeWeigher() {
    AtomicInteger weighCalls = new AtomicInteger();
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> cache =
        createWeightedCache(100, countingWeigher(weighCalls, 5), listener);
    Segment<String, String> segment = CacheTesting.singleSegment(cache);

    cache.put("k", "v1");
    weighCalls.set(0);
    int modCountBefore = segment.modCount;

    assertThat(cache.asMap().putIfAbsent("k", "v2")).isEqualTo("v1");
    assertThat(weighCalls.get()).isEqualTo(0);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
  }

  public void testReplaceTwoArg_absentKey_doesNotInvokeWeigher() {
    AtomicInteger weighCalls = new AtomicInteger();
    Cache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(100)
            .weigher(countingWeigher(weighCalls, 5))
            .build();
    Segment<String, String> segment = CacheTesting.singleSegment(cache);
    int modCountBefore = segment.modCount;

    assertThat(cache.asMap().replace("missing", "v2")).isNull();
    assertThat(weighCalls.get()).isEqualTo(0);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    CacheTesting.assertSegmentConsistent(cache);
  }

  public void testReplaceTwoArg_expiredEntry_doesNotInvokeWeigher() {
    FakeTicker ticker = new FakeTicker();
    AtomicInteger weighCalls = new AtomicInteger();
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> cache =
        createExpiringWeightedCache(ticker, countingWeigher(weighCalls, 3), listener);

    ticker.advance(1, NANOSECONDS);
    cache.put("k2", "v2");
    cache.put("k1", "v1");
    CacheTesting.expireEntryWhileKeepingHeadLive(cache, ticker, "k1");
    weighCalls.set(0);

    assertThat(cache.asMap().replace("k1", "v-new")).isNull();
    assertThat(weighCalls.get()).isEqualTo(0);
    RemovalNotification<String, String> expired = listener.poll();
    assertThat(expired.getKey()).isEqualTo("k1");
    assertThat(expired.getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
  }

  public void testReplaceTwoArg_collectedWeakValue_doesNotInvokeWeigher() {
    AtomicInteger weighCalls = new AtomicInteger();
    QueuingRemovalListener<String, Object> listener = queuingRemovalListener();
    Cache<String, Object> cache =
        createWeakValueWeightedCache(countingWeigher(weighCalls, 5), listener);
    Segment<String, Object> segment = CacheTesting.singleSegment(cache);

    cache.put("k", RECLAIMED_VALUE_SENTINEL);
    CacheTesting.simulateValueReclamation(cache, "k");
    weighCalls.set(0);

    assertThat(cache.asMap().replace("k", new Object())).isNull();
    assertThat(weighCalls.get()).isEqualTo(0);
    RemovalNotification<String, Object> collected = listener.poll();
    assertThat(collected.getKey()).isEqualTo("k");
    assertThat(collected.getCause()).isEqualTo(RemovalCause.COLLECTED);
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentTotalWeight(segment, 0);
    CacheTesting.assertSegmentConsistent(cache);
  }

  public void testReplaceThreeArg_absentKey_doesNotInvokeWeigher() {
    AtomicInteger weighCalls = new AtomicInteger();
    Cache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(100)
            .weigher(countingWeigher(weighCalls, 5))
            .build();
    Segment<String, String> segment = CacheTesting.singleSegment(cache);
    int modCountBefore = segment.modCount;

    assertThat(cache.asMap().replace("missing", "v1", "v2")).isFalse();
    assertThat(weighCalls.get()).isEqualTo(0);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    CacheTesting.assertSegmentConsistent(cache);
  }

  public void testReplaceThreeArg_oldValueMismatch_doesNotInvokeWeigher() {
    AtomicInteger weighCalls = new AtomicInteger();
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> cache =
        createWeightedCache(100, countingWeigher(weighCalls, 5), listener);
    Segment<String, String> segment = CacheTesting.singleSegment(cache);

    cache.put("k", "v1");
    weighCalls.set(0);
    int modCountBefore = segment.modCount;

    assertThat(cache.asMap().replace("k", "wrong", "v2")).isFalse();
    assertThat(weighCalls.get()).isEqualTo(0);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    assertThat(cache.getIfPresent("k")).isEqualTo("v1");
    assertThat(listener).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
  }

  private static Cache<String, String> createWeightedCache(
      long maxWeight,
      Weigher<? super String, ? super String> weigher,
      QueuingRemovalListener<String, String> listener) {
    return CacheBuilder.newBuilder()
        .concurrencyLevel(1)
        .maximumWeight(maxWeight)
        .weigher(weigher)
        .removalListener(listener)
        .build();
  }

  private static Cache<String, Object> createWeakValueWeightedCache(
      Weigher<? super String, ? super Object> weigher,
      QueuingRemovalListener<String, Object> listener) {
    return CacheBuilder.newBuilder()
        .concurrencyLevel(1)
        .weakValues()
        .maximumWeight(100)
        .weigher(weigher)
        .removalListener(listener)
        .build();
  }

  private static Cache<String, String> createExpiringWeightedCache(
      FakeTicker ticker,
      Weigher<? super String, ? super String> weigher,
      QueuingRemovalListener<String, String> listener) {
    return CacheBuilder.newBuilder()
        .concurrencyLevel(1)
        .maximumWeight(100)
        .weigher(weigher)
        .expireAfterAccess(Duration.ofNanos(2))
        .ticker(ticker)
        .removalListener(listener)
        .build();
  }

  private static void getAll(LoadingCache<Integer, Integer> cache, List<Integer> keys) {
    for (int i : keys) {
      cache.getUnchecked(i);
    }
  }

  private static Object objectWithHash(int hash) {
    return new Object() {
      @Override
      public int hashCode() {
        return hash;
      }
    };
  }
}
