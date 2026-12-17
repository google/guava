/*
 * Copyright (C) 2026 The Guava Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.common.cache;

import static com.google.common.collect.Lists.cartesianProduct;
import static com.google.common.collect.Lists.transform;
import static com.google.common.testing.GcFinalization.awaitClear;
import static com.google.common.testing.GcFinalization.awaitDone;
import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;
import static java.lang.Math.log;
import static java.lang.Math.max;
import static java.util.Collections.nCopies;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.base.Equivalence;
import com.google.common.base.Joiner;
import com.google.common.cache.CacheLoader.InvalidCacheLoadException;
import com.google.common.cache.LocalCache.LocalManualCache;
import com.google.common.cache.LocalCache.Segment;
import com.google.common.cache.TestingRemovalListeners.QueuingRemovalListener;
import com.google.common.collect.ImmutableList;
import com.google.common.testing.FakeTicker;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.SettableFuture;
import com.google.common.util.concurrent.UncheckedExecutionException;
import com.google.common.util.concurrent.Uninterruptibles;
import java.lang.ref.WeakReference;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map.Entry;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import junit.framework.TestCase;
import org.jspecify.annotations.NullUnmarked;
import org.jspecify.annotations.Nullable;

/**
 * Tests that {@link LocalCache} resists hash flooding for strong-keyed caches using default
 * equality.
 */
@GwtIncompatible
@J2ktIncompatible
@NullUnmarked
public class LocalCacheFloodingTest extends TestCase {

  private static final int SMALL_POWER = 10;
  private static final int LARGE_POWER = 15;

  private interface CacheConstructor<C extends Cache<Object, Object>> {
    C create(List<CountsHashCodeAndEquals> keys);
  }

  private interface CacheQuery<C extends Cache<Object, Object>> {
    void apply(C cache, CountsHashCodeAndEquals key);
  }

  /**
   * A Comparable wrapper around a String that tracks calls to {@link #hashCode()}, {@link
   * #equals(Object)}, and {@link #compareTo(CountsHashCodeAndEquals)}.
   */
  private static final class CountsHashCodeAndEquals
      implements Comparable<CountsHashCodeAndEquals> {
    private final String delegateString;
    private final CallsCounter counter;

    CountsHashCodeAndEquals(String delegateString, CallsCounter counter) {
      this.delegateString = delegateString;
      this.counter = counter;
    }

    @Override
    public int hashCode() {
      counter.hashCode++;
      return delegateString.hashCode();
    }

    @Override
    public boolean equals(@Nullable Object other) {
      counter.equals++;
      return other instanceof CountsHashCodeAndEquals
          && delegateString.equals(((CountsHashCodeAndEquals) other).delegateString);
    }

    @Override
    public int compareTo(CountsHashCodeAndEquals o) {
      counter.compareTo++;
      return delegateString.compareTo(o.delegateString);
    }
  }

  private static final class NonComparableCollidingKey {
    private final int id;

    NonComparableCollidingKey(int id) {
      this.id = id;
    }

    @Override
    public int hashCode() {
      return 0x12345678;
    }

    @Override
    public boolean equals(@Nullable Object other) {
      return other instanceof NonComparableCollidingKey
          && this.id == ((NonComparableCollidingKey) other).id;
    }

    @Override
    public String toString() {
      return "NonComparableCollidingKey(" + id + ")";
    }
  }

  private static final class CallsCounter {
    long hashCode;
    long equals;
    long compareTo;

    long total() {
      return hashCode + equals + compareTo;
    }

    void zero() {
      hashCode = 0;
      equals = 0;
      compareTo = 0;
    }
  }

  private static List<CountsHashCodeAndEquals> createAdversarialInput(
      int power, CallsCounter counter) {
    String str1 = "Aa";
    String str2 = "BB";
    assertEquals(str1.hashCode(), str2.hashCode());
    ImmutableList<String> haveSameHashes2 = ImmutableList.of(str1, str2);
    List<CountsHashCodeAndEquals> result =
        new ArrayList<>(
            transform(
                cartesianProduct(nCopies(power, haveSameHashes2)),
                strs -> new CountsHashCodeAndEquals(Joiner.on("").join(strs), counter)));
    assertEquals(
        result.get(0).delegateString.hashCode(),
        result.get(result.size() - 1).delegateString.hashCode());
    return result;
  }

  private static <C extends Cache<Object, Object>> void assertResistsConstructionAndLookup(
      String description, CacheConstructor<C> constructor, CacheQuery<C> query) {
    CallsCounter smallCounter = new CallsCounter();
    List<CountsHashCodeAndEquals> smallKeys = createAdversarialInput(SMALL_POWER, smallCounter);
    int smallSize = smallKeys.size();

    CallsCounter largeCounter = new CallsCounter();
    List<CountsHashCodeAndEquals> largeKeys = createAdversarialInput(LARGE_POWER, largeCounter);
    int largeSize = largeKeys.size();

    smallCounter.zero();
    C smallCache = constructor.create(smallKeys);
    long smallConstructionOps = smallCounter.total();

    largeCounter.zero();
    C largeCache = constructor.create(largeKeys);
    long largeConstructionOps = largeCounter.total();

    double constructionRatio = (double) largeConstructionOps / smallConstructionOps;
    double maxConstructionRatio = 2.0 * (largeSize * log(largeSize)) / (smallSize * log(smallSize));
    assertWithMessage(
            "%s: ratio of ops to build %s entries vs %s entries", description, largeSize, smallSize)
        .that(constructionRatio)
        .isAtMost(maxConstructionRatio);

    long worstSmallOps = worstCaseQueryOps(smallCounter, smallCache, smallKeys, query);
    long worstLargeOps = worstCaseQueryOps(largeCounter, largeCache, largeKeys, query);

    double queryRatio = (double) worstLargeOps / worstSmallOps;
    double maxQueryRatio = 2.0 * log(largeSize) / log(smallSize);
    assertWithMessage(
            "%s: ratio of worst-case query ops on %s entries vs %s entries",
            description, largeSize, smallSize)
        .that(queryRatio)
        .isAtMost(maxQueryRatio);
  }

  private static <C extends Cache<Object, Object>> long worstCaseQueryOps(
      CallsCounter counter, C cache, List<CountsHashCodeAndEquals> keys, CacheQuery<C> query) {
    long worstOps = 0;
    for (CountsHashCodeAndEquals key : keys) {
      counter.zero();
      query.apply(cache, key);
      worstOps = max(worstOps, counter.total());
    }
    return worstOps;
  }

  private static Cache<Object, Object> populateCache(
      CacheBuilder<Object, Object> builder,
      List<CountsHashCodeAndEquals> keys,
      @Nullable List<Object> retainedValues) {
    Cache<Object, Object> cache = builder.build();
    for (CountsHashCodeAndEquals key : keys) {
      Object value = new Object();
      if (retainedValues != null) {
        retainedValues.add(value);
      }
      cache.put(key, value);
    }
    return cache;
  }

  public void testResistsHashFlooding_manualCacheConstructionAndLookup() {
    assertResistsConstructionAndLookup(
        "newBuilder",
        keys -> populateCache(CacheBuilder.newBuilder(), keys, null),
        Cache::getIfPresent);
  }

  public void testResistsHashFlooding_maximumSizeConstructionAndLookup() {
    assertResistsConstructionAndLookup(
        "maximumSize(100_000)",
        keys -> populateCache(CacheBuilder.newBuilder().maximumSize(100_000), keys, null),
        Cache::getIfPresent);
  }

  public void testResistsHashFlooding_maximumSizeWithEviction() {
    assertResistsConstructionAndLookup(
        "maximumSize(keys.size() / 2)",
        keys -> {
          int maxSize = keys.size() / 2;
          Cache<Object, Object> cache =
              populateCache(
                  CacheBuilder.newBuilder().concurrencyLevel(1).maximumSize(maxSize), keys, null);
          assertThat(cache.size()).isEqualTo(maxSize);
          assertThat(CacheTesting.singleSegment(cache).isFloodedForTesting()).isTrue();
          return cache;
        },
        Cache::getIfPresent);
  }

  public void testResistsHashFlooding_expireAfterWrite() {
    FakeTicker ticker = new FakeTicker();
    assertResistsConstructionAndLookup(
        "expireAfterWrite",
        keys ->
            populateCache(
                CacheBuilder.newBuilder().expireAfterWrite(Duration.ofSeconds(100)).ticker(ticker),
                keys,
                null),
        Cache::getIfPresent);
  }

  public void testResistsHashFlooding_weakValues() {
    List<Object> retainedValues = new ArrayList<>();
    assertResistsConstructionAndLookup(
        "weakValues",
        keys -> populateCache(CacheBuilder.newBuilder().weakValues(), keys, retainedValues),
        Cache::getIfPresent);
  }

  public void testResistsHashFlooding_softValues() {
    List<Object> retainedValues = new ArrayList<>();
    assertResistsConstructionAndLookup(
        "softValues",
        keys -> populateCache(CacheBuilder.newBuilder().softValues(), keys, retainedValues),
        Cache::getIfPresent);
  }

  public void testResistsHashFlooding_loadingCache() {
    assertResistsConstructionAndLookup(
        "LoadingCache",
        keys -> {
          LoadingCache<Object, Object> cache =
              CacheBuilder.newBuilder()
                  .build(
                      new CacheLoader<Object, Object>() {
                        @Override
                        public Object load(Object key) {
                          return new Object();
                        }
                      });
          for (CountsHashCodeAndEquals key : keys) {
            Object unused = cache.getUnchecked(key);
          }
          return cache;
        },
        (cache, key) -> {
          Object unused = ((LoadingCache<Object, Object>) cache).getUnchecked(key);
        });
  }

  public void testResistsHashFlooding_invalidation() {
    assertResistsConstructionAndLookup(
        "invalidate",
        keys -> populateCache(CacheBuilder.newBuilder(), keys, null),
        Cache::invalidate);
  }

  public void testFloodedSegment_switchesToFloodedTableAndClearsTable() {
    Cache<Object, Object> cache = CacheBuilder.newBuilder().concurrencyLevel(1).build();
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(5, new CallsCounter());
    for (int i = 0; i < keys.size(); i++) {
      cache.put(keys.get(i), i);
    }

    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(segment.table).isNull();
    assertThat(segment.floodedTable).isNotNull();
    for (int i = 0; i < keys.size(); i++) {
      assertThat(cache.getIfPresent(keys.get(i))).isEqualTo(i);
    }
    CacheTesting.checkValidState(cache);
  }

  public void testExpand_preservesLengthNineBucketUntilTenthCollision() {
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder().concurrencyLevel(1).initialCapacity(16).build();
    LocalCache<Object, Object> localCache = ((LocalManualCache<Object, Object>) cache).localCache;
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    assertThat(segment.threshold).isEqualTo(12);

    List<CountsHashCodeAndEquals> colliding = createAdversarialInput(4, new CallsCounter());
    int collidingBucket = localCache.hash(colliding.get(0)) & 15;
    List<Integer> otherBucketKeys = new ArrayList<>();
    for (int candidate = 0; otherBucketKeys.size() < 4; candidate++) {
      if ((localCache.hash(candidate) & 15) != collidingBucket) {
        otherBucketKeys.add(candidate);
      }
    }

    // 3 non-colliding + 9 colliding = 12 entries (== threshold), with a bucket chain of length 9.
    for (int i = 0; i < 3; i++) {
      cache.put(otherBucketKeys.get(i), "other-" + i);
    }
    for (int i = 0; i < 9; i++) {
      cache.put(colliding.get(i), "col-" + i);
    }
    assertThat(segment.isFloodedForTesting()).isFalse();
    assertThat(segment.table).isNotNull();

    // Inserting a 13th entry in a different bucket triggers expand(), leaving the segment
    // unflooded with capacity 32 while preserving all existing entries.
    cache.put(otherBucketKeys.get(3), "other-3");
    assertThat(segment.isFloodedForTesting()).isFalse();
    assertThat(segment.table).isNotNull();
    assertThat(segment.table.length()).isEqualTo(32);

    // Re-inserting up to 10 entries in the same post-expand bucket triggers flood migration.
    for (int i = 9; i < colliding.size(); i++) {
      cache.put(colliding.get(i), "col-" + i);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(segment.table).isNull();
    assertThat(segment.floodedTable).isNotNull();

    for (int i = 0; i < 4; i++) {
      assertThat(cache.getIfPresent(otherBucketKeys.get(i))).isEqualTo("other-" + i);
    }
    for (int i = 0; i < colliding.size(); i++) {
      assertThat(cache.getIfPresent(colliding.get(i))).isEqualTo("col-" + i);
    }
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testForceExpandOnFloodedSegment_isNoOp() {
    Cache<Object, Object> cache = CacheBuilder.newBuilder().concurrencyLevel(1).build();
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<CountsHashCodeAndEquals> colliding = createAdversarialInput(4, new CallsCounter());
    for (int i = 0; i < colliding.size(); i++) {
      cache.put(colliding.get(i), "col-" + i);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();
    Object floodedRef = segment.floodedTable;

    CacheTesting.forceExpandSegment(cache, colliding.get(0));

    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(segment.table).isNull();
    assertThat(segment.floodedTable).isSameInstanceAs(floodedRef);
    for (int i = 0; i < colliding.size(); i++) {
      assertThat(cache.getIfPresent(colliding.get(i))).isEqualTo("col-" + i);
    }
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testInvalidateAll_preservesFloodedTableAndAllowsReuse() {
    Cache<Object, Object> cache = CacheBuilder.newBuilder().concurrencyLevel(1).build();
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(5, new CallsCounter());
    for (int i = 0; i < keys.size(); i++) {
      cache.put(keys.get(i), i);
    }
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    assertThat(segment.isFloodedForTesting()).isTrue();

    cache.invalidateAll();
    assertThat(cache.size()).isEqualTo(0);
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(segment.table).isNull();
    assertThat(segment.floodedTable).isEmpty();

    for (int i = 0; i < keys.size(); i++) {
      cache.put(keys.get(i), "readded-" + i);
    }
    assertThat(cache.size()).isEqualTo(keys.size());
    assertThat(segment.isFloodedForTesting()).isTrue();
    for (int i = 0; i < keys.size(); i++) {
      assertThat(cache.getIfPresent(keys.get(i))).isEqualTo("readded-" + i);
    }
    CacheTesting.checkValidState(cache);
  }

  public void testInvalidateAll_floodedWithWeigherAndRemovalListener() {
    QueuingRemovalListener<Object, Object> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(100)
            .weigher((k, v) -> 3)
            .removalListener(listener)
            .build();
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    for (int i = 0; i < 15; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    assertThat(segment.isFloodedForTesting()).isTrue();
    CacheTesting.assertSegmentTotalWeight(segment, 45);

    cache.invalidateAll();
    assertThat(cache.size()).isEqualTo(0);
    CacheTesting.assertSegmentTotalWeight(segment, 0);
    assertThat(segment.floodedTable).isEmpty();
    for (int i = 0; i < 15; i++) {
      RemovalNotification<Object, Object> notification = listener.remove();
      assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPLICIT);
    }
    assertThat(listener).isEmpty();
    CacheTesting.checkValidState(cache);
  }

  public void testMaximumSizeAndExpireAfterWrite_evictionAndExpirationUnderFlooding() {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<Object, Object> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumSize(10)
            .expireAfterWrite(Duration.ofSeconds(10))
            .ticker(ticker)
            .removalListener(listener)
            .build();
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);

    List<CountsHashCodeAndEquals> keys = createAdversarialInput(5, new CallsCounter());
    for (int i = 0; i < 15; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.size()).isEqualTo(10);
    for (int i = 0; i < 5; i++) {
      assertThat(cache.getIfPresent(keys.get(i))).isNull();
      RemovalNotification<Object, Object> notification = listener.remove();
      assertThat(notification.getCause()).isEqualTo(RemovalCause.SIZE);
    }
    for (int i = 5; i < 15; i++) {
      assertThat(cache.getIfPresent(keys.get(i))).isEqualTo("v" + i);
    }
    CacheTesting.checkValidState(cache);

    ticker.advance(10, SECONDS);
    for (int i = 5; i < 15; i++) {
      assertThat(cache.getIfPresent(keys.get(i))).isNull();
    }
    cache.cleanUp();
    assertThat(cache.size()).isEqualTo(0);
    for (int i = 5; i < 15; i++) {
      RemovalNotification<Object, Object> notification = listener.remove();
      assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPIRED);
    }
    assertThat(listener).isEmpty();

    for (int i = 15; i < 20; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    assertThat(cache.size()).isEqualTo(5);
    CacheTesting.checkValidState(cache);
  }

  public void testExpireAfterAccess_floodsAndExpiresEntries() {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<Object, Object> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterAccess(Duration.ofSeconds(10))
            .ticker(ticker)
            .removalListener(listener)
            .build();
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());

    for (int i = 0; i < 6; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    ticker.advance(6, SECONDS);
    // Lock-free reads advance accessTime on keys[0..2] before flood migration.
    for (int i = 0; i < 3; i++) {
      assertThat(cache.getIfPresent(keys.get(i))).isEqualTo("v" + i);
    }
    for (int i = 6; i < 12; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.size()).isEqualTo(12);

    // At t=11s, keys[3..5] expire (last accessed at t=0s) while keys[0..2] and [6..11] stay live.
    ticker.advance(5, SECONDS);
    // Lock-free read refreshes keys[6] across flooded lookup at t=11s.
    assertThat(cache.getIfPresent(keys.get(6))).isEqualTo("v6");
    cache.cleanUp();
    assertThat(cache.size()).isEqualTo(9);
    for (int i = 3; i < 6; i++) {
      RemovalNotification<Object, Object> notification = listener.remove();
      assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPIRED);
      assertThat(cache.getIfPresent(keys.get(i))).isNull();
    }
    assertThat(listener).isEmpty();

    // At t=17s, keys[0..2] and keys[7..11] expire (t=6s + 11s >= 10s); keys[6] (t=11s) stays live.
    ticker.advance(6, SECONDS);
    cache.cleanUp();
    assertThat(cache.size()).isEqualTo(1);
    assertThat(cache.getIfPresent(keys.get(6))).isEqualTo("v6");
    for (int i = 0; i < 8; i++) {
      RemovalNotification<Object, Object> notification = listener.remove();
      assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPIRED);
    }
    assertThat(listener).isEmpty();
    cache.cleanUp();
    assertThat(segment.recencyQueue).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkExpiration(cache);
  }

  public void testWeakValues_reclamationBeforeAndAfterMigration() {
    QueuingRemovalListener<Object, Object> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .weakValues()
            .removalListener(listener)
            .build();
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);

    List<CountsHashCodeAndEquals> keys = createAdversarialInput(5, new CallsCounter());
    List<Object> strongValues = new ArrayList<>();
    for (int i = 0; i < 9; i++) {
      Object v = new Object();
      strongValues.add(v);
      cache.put(keys.get(i), v);
    }
    assertThat(segment.isFloodedForTesting()).isFalse();

    // Clear key 0 without enqueuing so migration itself must drop the collected entry.
    CacheTesting.simulateValueReclamation(cache, keys.get(0));
    strongValues.set(0, null);

    for (int i = 9; i < 15; i++) {
      Object v = new Object();
      strongValues.add(v);
      cache.put(keys.get(i), v);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.getIfPresent(keys.get(0))).isNull();

    // Clear and enqueue key 10 after migration, then cleanUp() to verify reclaimValue on flooded.
    CacheTesting.simulateValueReclamation(cache, keys.get(10));
    CacheTesting.enqueueValueReference(cache, keys.get(10));
    strongValues.set(10, null);
    cache.cleanUp();

    assertThat(cache.getIfPresent(keys.get(10))).isNull();
    assertThat(cache.size()).isEqualTo(13);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);

    List<RemovalCause> causes = new ArrayList<>();
    while (!listener.isEmpty()) {
      causes.add(listener.remove().getCause());
    }
    assertThat(causes).containsExactly(RemovalCause.COLLECTED, RemovalCause.COLLECTED);
    assertThat(strongValues).hasSize(15);
  }

  public void testSoftValues_reclamationAfterMigration() {
    QueuingRemovalListener<Object, Object> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .softValues()
            .removalListener(listener)
            .build();
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);

    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    List<Object> strongValues = new ArrayList<>();
    for (CountsHashCodeAndEquals key : keys) {
      Object v = new Object();
      strongValues.add(v);
      cache.put(key, v);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();

    CacheTesting.simulateValueReclamation(cache, keys.get(3));
    CacheTesting.enqueueValueReference(cache, keys.get(3));
    strongValues.set(3, null);
    cache.cleanUp();

    assertThat(cache.getIfPresent(keys.get(3))).isNull();
    assertThat(cache.size()).isEqualTo(keys.size() - 1);
    assertThat(listener.remove().getCause()).isEqualTo(RemovalCause.COLLECTED);
    assertThat(listener).isEmpty();
    CacheTesting.checkValidState(cache);
    assertThat(strongValues).hasSize(keys.size());
  }

  public void testConcurrentLoading_preservedAcrossFloodMigration() throws Exception {
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch releaseLoad = new CountDownLatch(1);
    AtomicInteger loadCount = new AtomicInteger();

    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    CountsHashCodeAndEquals loadingKey = keys.get(0);

    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<Object, Object>() {
                  @Override
                  public Object load(Object key) throws InterruptedException {
                    if (key.equals(loadingKey)) {
                      loadCount.incrementAndGet();
                      loadStarted.countDown();
                      assertWithMessage("timed out waiting to release load")
                          .that(releaseLoad.await(5, SECONDS))
                          .isTrue();
                      return "loaded-0";
                    }
                    return "loaded-other";
                  }
                });
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);

    AsyncResult<Object> firstLoader = startThread(() -> cache.get(loadingKey));
    assertWithMessage("timed out waiting for first load to start")
        .that(loadStarted.await(5, SECONDS))
        .isTrue();

    // Flood the same segment while loadingKey is still in synchronized (loadingValueReference)
    // loading.
    for (int i = 1; i < keys.size(); i++) {
      cache.put(keys.get(i), "manual-" + i);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();

    // Waiter should observe the exact migrated ReferenceEntry and wait on its
    // LoadingValueReference.
    AsyncResult<Object> waiter = startThread(() -> cache.get(loadingKey));
    CacheTesting.awaitWaiting(waiter.thread);

    releaseLoad.countDown();
    firstLoader.awaitDone();
    waiter.awaitDone();

    assertThat(firstLoader.error.get()).isNull();
    assertThat(waiter.error.get()).isNull();
    assertThat(firstLoader.result.get()).isEqualTo("loaded-0");
    assertThat(waiter.result.get()).isEqualTo("loaded-0");
    assertThat(loadCount.get()).isEqualTo(1);
    assertThat(cache.size()).isEqualTo(keys.size());
    CacheTesting.checkValidState(cache);
  }

  public void testMapOperationsAndIteration_onFloodedCache() {
    Cache<Object, Object> cache = CacheBuilder.newBuilder().concurrencyLevel(4).build();
    List<CountsHashCodeAndEquals> colliding = createAdversarialInput(5, new CallsCounter());
    for (int i = 0; i < colliding.size(); i++) {
      cache.put(colliding.get(i), "v" + i);
    }
    // Also add non-colliding entries across multiple segments.
    for (int i = 0; i < 16; i++) {
      cache.put("plain-" + i, "pv" + i);
    }

    assertThat(cache.asMap().containsValue("v17")).isTrue();
    assertThat(cache.asMap().containsValue("pv5")).isTrue();
    assertThat(cache.asMap().containsValue("missing")).isFalse();

    assertThat(cache.asMap().putIfAbsent(colliding.get(5), "ignored")).isEqualTo("v5");
    assertThat(cache.asMap().replace(colliding.get(5), "v5", "replaced5")).isTrue();
    assertThat(cache.asMap().replace(colliding.get(6), "replaced6")).isEqualTo("v6");
    assertThat(cache.asMap().remove(colliding.get(7), "wrong")).isFalse();
    assertThat(cache.asMap().remove(colliding.get(7), "v7")).isTrue();

    Set<Object> iteratedKeys = new HashSet<>();
    for (Iterator<Entry<Object, Object>> it = cache.asMap().entrySet().iterator(); it.hasNext(); ) {
      Entry<Object, Object> entry = it.next();
      iteratedKeys.add(entry.getKey());
      if (entry.getKey().equals(colliding.get(8))) {
        it.remove();
      }
    }
    assertThat(iteratedKeys).hasSize(colliding.size() + 16 - 1);
    assertThat(cache.getIfPresent(colliding.get(8))).isNull();
    assertThat(cache.getIfPresent(colliding.get(5))).isEqualTo("replaced5");
    assertThat(cache.getIfPresent(colliding.get(6))).isEqualTo("replaced6");
    CacheTesting.checkValidState(cache);
  }

  public void testWeakKeys_doesNotFloodToConcurrentHashMap() {
    Cache<Object, Object> cache = CacheBuilder.newBuilder().concurrencyLevel(1).weakKeys().build();
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    for (int i = 0; i < keys.size(); i++) {
      cache.put(keys.get(i), i);
    }
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    assertThat(segment.isFloodedForTesting()).isFalse();
    assertThat(segment.table).isNotNull();
    assertThat(segment.floodedTable).isNull();
  }

  public void testCustomKeyEquivalence_doesNotFloodToConcurrentHashMap() {
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .keyEquivalence(Equivalence.identity())
            .build();
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    for (int i = 0; i < keys.size(); i++) {
      cache.put(keys.get(i), i);
    }
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    assertThat(segment.isFloodedForTesting()).isFalse();
    assertThat(segment.table).isNotNull();
    assertThat(segment.floodedTable).isNull();
  }

  public void testPreMigrationTail_invalidateAllowsGcWhileHeadRemainsCached() {
    Cache<Object, Object> cache = CacheBuilder.newBuilder().concurrencyLevel(1).build();
    List<Object> retainedKeys = new ArrayList<>();
    List<Object> retainedValues = new ArrayList<>();
    ImmutableList<WeakReference<Object>> tailRefs =
        populatePreMigrationChainAndInvalidateTail(cache, retainedKeys, retainedValues);

    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.size()).isEqualTo(9);

    awaitClear(tailRefs.get(0));
    awaitClear(tailRefs.get(1));
    assertThat(cache.getIfPresent(retainedKeys.get(7))).isSameInstanceAs(retainedValues.get(7));
    CacheTesting.checkValidState(cache);
  }

  public void testPreMigrationTail_maximumSizeEvictionAllowsGcWhileHeadRemainsCached() {
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder().concurrencyLevel(1).maximumSize(10).build();
    List<Object> retainedKeys = new ArrayList<>();
    List<Object> retainedValues = new ArrayList<>();
    ImmutableList<WeakReference<Object>> tailRefs =
        populatePreMigrationChainAndEvictTail(cache, retainedKeys, retainedValues);

    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.size()).isEqualTo(10);

    awaitClear(tailRefs.get(0));
    awaitClear(tailRefs.get(1));
    assertThat(cache.getIfPresent(retainedKeys.get(7))).isSameInstanceAs(retainedValues.get(7));
    CacheTesting.checkValidState(cache);
  }

  public void testPreMigrationTail_expireAfterWriteAllowsGcWhileHeadRemainsCached() {
    FakeTicker ticker = new FakeTicker();
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterWrite(Duration.ofSeconds(10))
            .ticker(ticker)
            .build();
    List<Object> retainedKeys = new ArrayList<>();
    List<Object> retainedValues = new ArrayList<>();
    ImmutableList<WeakReference<Object>> tailRefs =
        populatePreMigrationChainWithStaggeredExpiry(cache, ticker, retainedKeys, retainedValues);

    ticker.advance(5, SECONDS);
    cache.cleanUp();
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.size()).isEqualTo(9);

    awaitClear(tailRefs.get(0));
    awaitClear(tailRefs.get(1));
    assertThat(cache.getIfPresent(retainedKeys.get(7))).isSameInstanceAs(retainedValues.get(7));
    CacheTesting.checkValidState(cache);
  }

  public void testExpireAfterAccess_preMigrationTail_expirationAllowsGcWhileHeadRemainsCached() {
    FakeTicker ticker = new FakeTicker();
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterAccess(Duration.ofSeconds(10))
            .ticker(ticker)
            .build();
    List<Object> retainedKeys = new ArrayList<>();
    List<Object> retainedValues = new ArrayList<>();
    ImmutableList<WeakReference<Object>> tailRefs =
        populatePreMigrationChainWithStaggeredAccess(cache, ticker, retainedKeys, retainedValues);

    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.size()).isEqualTo(10);

    // At t=11s, tail (last accessed at t=0s) expires while retained entries (t=9s) stay live.
    ticker.advance(2, SECONDS);
    cache.cleanUp();
    assertThat(cache.size()).isEqualTo(9);

    awaitClear(tailRefs.get(0));
    awaitClear(tailRefs.get(1));
    assertThat(cache.getIfPresent(retainedKeys.get(7))).isSameInstanceAs(retainedValues.get(7));
    assertThat(cache.getIfPresent(retainedKeys.get(8))).isSameInstanceAs(retainedValues.get(8));
    cache.cleanUp();
    assertThat(segment.recencyQueue).isEmpty();
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkExpiration(cache);
  }

  public void testPreMigrationTail_weakValueCollectionAllowsGcWhileHeadRemainsCached() {
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder().concurrencyLevel(1).weakValues().build();
    List<Object> retainedKeys = new ArrayList<>();
    List<Object> retainedValues = new ArrayList<>();
    ImmutableList<WeakReference<Object>> tailRefs =
        populatePreMigrationChainWithWeakValues(cache, retainedKeys, retainedValues);

    awaitDone(() -> {
      cache.cleanUp();
      return cache.size() == 9;
    });
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.size()).isEqualTo(9);

    awaitClear(tailRefs.get(0));
    awaitClear(tailRefs.get(1));
    assertThat(cache.getIfPresent(retainedKeys.get(7))).isSameInstanceAs(retainedValues.get(7));
    CacheTesting.checkValidState(cache);
  }

  public void
      testPreMigrationLoadingEntry_migratesWhileLoadingSupportsWaiterAndDetachesOnCompletion()
          throws Exception {
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch releaseLoad = new CountDownLatch(1);
    AtomicInteger loadCount = new AtomicInteger();
    Object loadedValue = new Object();
    Object loadingKey = collidingKey(8);

    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<Object, Object>() {
                  @Override
                  public Object load(Object key) throws InterruptedException {
                    loadCount.incrementAndGet();
                    loadStarted.countDown();
                    assertWithMessage("timed out waiting to release load")
                        .that(releaseLoad.await(5, SECONDS))
                        .isTrue();
                    return loadedValue;
                  }
                });
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);

    AtomicReference<Object> tailKeyBox = new AtomicReference<>();
    List<Object> retainedKeys = new ArrayList<>();
    List<Object> retainedValues = new ArrayList<>();
    ImmutableList<WeakReference<Object>> tailRefs =
        populatePartialBucket(cache, 8, tailKeyBox, retainedKeys, retainedValues);

    AsyncResult<Object> loaderThread = startThread(() -> cache.get(loadingKey));
    assertWithMessage("timed out waiting for load to start")
        .that(loadStarted.await(5, SECONDS))
        .isTrue();

    // Flood the bucket while loadingKey (head of the length-9 chain) is still loading.
    CountsHashCodeAndEquals floodKey = collidingKey(9);
    cache.put(floodKey, "flood-9");
    assertThat(segment.isFloodedForTesting()).isTrue();

    AsyncResult<Object> waiter = startThread(() -> cache.get(loadingKey));
    CacheTesting.awaitWaiting(waiter.thread);

    releaseLoad.countDown();
    loaderThread.awaitDone();
    waiter.awaitDone();

    assertThat(loaderThread.error.get()).isNull();
    assertThat(waiter.error.get()).isNull();
    assertThat(loaderThread.result.get()).isSameInstanceAs(loadedValue);
    assertThat(waiter.result.get()).isSameInstanceAs(loadedValue);
    assertThat(loadCount.get()).isEqualTo(1);

    invalidateBoxedKey(cache, tailKeyBox);
    awaitClear(tailRefs.get(0));
    awaitClear(tailRefs.get(1));
    assertThat(cache.getIfPresent(loadingKey)).isSameInstanceAs(loadedValue);
    CacheTesting.checkValidState(cache);
  }

  public void testPreMigrationLoadingEntry_recursiveLoadFailsFastAfterFloodMigration()
      throws Exception {
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch migratedLatch = new CountDownLatch(1);
    Object loadingKey = collidingKey(8);
    AtomicReference<LoadingCache<Object, Object>> cacheRef = new AtomicReference<>();

    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<Object, Object>() {
                  @Override
                  public Object load(Object key) throws Exception {
                    loadStarted.countDown();
                    assertWithMessage("timed out waiting for migration")
                        .that(migratedLatch.await(5, SECONDS))
                        .isTrue();
                    return cacheRef.get().get(key);
                  }
                });
    cacheRef.set(cache);
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);

    ImmutableList<WeakReference<Object>> unused =
        populatePartialBucket(
            cache, 8, new AtomicReference<>(), new ArrayList<>(), new ArrayList<>());

    AsyncResult<Object> loaderThread = startThread(() -> cache.get(loadingKey));
    assertWithMessage("timed out waiting for load to start")
        .that(loadStarted.await(5, SECONDS))
        .isTrue();

    cache.put(collidingKey(9), "flood-9");
    assertThat(segment.isFloodedForTesting()).isTrue();
    migratedLatch.countDown();

    loaderThread.awaitDone();
    assertThat(loaderThread.error.get()).isInstanceOf(UncheckedExecutionException.class);
    assertThat(loaderThread.error.get().getCause()).isInstanceOf(IllegalStateException.class);
    assertThat(loaderThread.error.get().getCause()).hasMessageThat().contains("Recursive load");
    assertThat(cache.getIfPresent(loadingKey)).isNull();
    assertThat(cache.size()).isEqualTo(9);
    CacheTesting.checkValidState(cache);
  }

  public void testPreMigrationLoadingEntry_failedLoadDoesNotLeakEntryOrPredecessor()
      throws Exception {
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch releaseLoad = new CountDownLatch(1);
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<Object, Object>() {
                  @Override
                  public Object load(Object key) throws InterruptedException {
                    loadStarted.countDown();
                    assertWithMessage("timed out waiting to release load")
                        .that(releaseLoad.await(5, SECONDS))
                        .isTrue();
                    throw new IllegalStateException("load failed");
                  }
                });
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);

    AtomicReference<Object> tailKeyBox = new AtomicReference<>();
    List<Object> retainedKeys = new ArrayList<>();
    List<Object> retainedValues = new ArrayList<>();
    ImmutableList<WeakReference<Object>> tailRefs =
        populatePartialBucket(cache, 8, tailKeyBox, retainedKeys, retainedValues);

    CountsHashCodeAndEquals floodKey = collidingKey(9);
    WeakReference<Object> loadingKeyRef =
        runFailingLoadAcrossFloodMigration(cache, segment, loadStarted, releaseLoad, floodKey);

    invalidateBoxedKey(cache, tailKeyBox);
    assertThat(cache.size()).isEqualTo(8);
    awaitClear(tailRefs.get(0));
    awaitClear(tailRefs.get(1));
    awaitClear(loadingKeyRef);
    assertThat(cache.getIfPresent(floodKey)).isEqualTo("flood-9");
    CacheTesting.checkValidState(cache);
  }

  public void testPreMigrationRefreshingEntry_detachesOnReloadCompletion() {
    SettableFuture<Object> reloadFuture = SettableFuture.create();
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<Object, Object>() {
                  @Override
                  public Object load(Object key) {
                    return "unused";
                  }

                  @Override
                  public ListenableFuture<Object> reload(Object key, Object oldValue) {
                    return reloadFuture;
                  }
                });
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);

    AtomicReference<Object> tailKeyBox = new AtomicReference<>();
    List<Object> retainedKeys = new ArrayList<>();
    List<Object> retainedValues = new ArrayList<>();
    ImmutableList<WeakReference<Object>> tailRefs =
        populatePartialBucket(cache, 8, tailKeyBox, retainedKeys, retainedValues);
    Object headKey = collidingKey(8);
    cache.put(headKey, "initial-8");

    cache.refresh(headKey);
    cache.put(collidingKey(9), "flood-9");
    assertThat(segment.isFloodedForTesting()).isTrue();

    Object reloadedValue = new Object();
    reloadFuture.set(reloadedValue);

    invalidateBoxedKey(cache, tailKeyBox);
    awaitClear(tailRefs.get(0));
    awaitClear(tailRefs.get(1));
    assertThat(cache.getIfPresent(headKey)).isSameInstanceAs(reloadedValue);
    CacheTesting.checkValidState(cache);
  }

  public void testPreMigrationRefreshingEntry_detachesOnFailedReload() {
    SettableFuture<Object> reloadFuture = SettableFuture.create();
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<Object, Object>() {
                  @Override
                  public Object load(Object key) {
                    return "unused";
                  }

                  @Override
                  public ListenableFuture<Object> reload(Object key, Object oldValue) {
                    return reloadFuture;
                  }
                });
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);

    AtomicReference<Object> tailKeyBox = new AtomicReference<>();
    List<Object> retainedKeys = new ArrayList<>();
    List<Object> retainedValues = new ArrayList<>();
    ImmutableList<WeakReference<Object>> tailRefs =
        populatePartialBucket(cache, 8, tailKeyBox, retainedKeys, retainedValues);
    Object headKey = collidingKey(8);
    Object initialValue = new Object();
    cache.put(headKey, initialValue);

    cache.refresh(headKey);
    cache.put(collidingKey(9), "flood-9");
    assertThat(segment.isFloodedForTesting()).isTrue();

    reloadFuture.setException(new IllegalStateException("reload failed"));

    invalidateBoxedKey(cache, tailKeyBox);
    awaitClear(tailRefs.get(0));
    awaitClear(tailRefs.get(1));
    assertThat(cache.getIfPresent(headKey)).isSameInstanceAs(initialValue);
    CacheTesting.checkValidState(cache);
  }

  public void testPreMigrationRefreshingEntry_detachesWhenSupersededByPut() {
    SettableFuture<Object> reloadFuture = SettableFuture.create();
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<Object, Object>() {
                  @Override
                  public Object load(Object key) {
                    return "unused";
                  }

                  @Override
                  public ListenableFuture<Object> reload(Object key, Object oldValue) {
                    return reloadFuture;
                  }
                });
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);

    AtomicReference<Object> tailKeyBox = new AtomicReference<>();
    List<Object> retainedKeys = new ArrayList<>();
    List<Object> retainedValues = new ArrayList<>();
    ImmutableList<WeakReference<Object>> tailRefs =
        populatePartialBucket(cache, 8, tailKeyBox, retainedKeys, retainedValues);
    Object headKey = collidingKey(8);
    cache.put(headKey, "initial-8");

    cache.refresh(headKey);
    cache.put(collidingKey(9), "flood-9");
    assertThat(segment.isFloodedForTesting()).isTrue();

    Object manualValue = new Object();
    cache.put(headKey, manualValue);
    reloadFuture.set("stale-reloaded");

    invalidateBoxedKey(cache, tailKeyBox);
    awaitClear(tailRefs.get(0));
    awaitClear(tailRefs.get(1));
    assertThat(cache.getIfPresent(headKey)).isSameInstanceAs(manualValue);
    CacheTesting.checkValidState(cache);
  }

  public void
      testPreMigrationRefreshingEntry_weakValueCollectedDuringReload_completesReloadAndDetachesPredecessor() {
    SettableFuture<Object> reloadFuture = SettableFuture.create();
    AtomicInteger loadCount = new AtomicInteger();
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .weakValues()
            .build(
                new CacheLoader<Object, Object>() {
                  @Override
                  public Object load(Object key) {
                    loadCount.incrementAndGet();
                    return "unexpected-load";
                  }

                  @Override
                  public ListenableFuture<Object> reload(Object key, Object oldValue) {
                    return reloadFuture;
                  }
                });
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);

    AtomicReference<Object> tailKeyBox = new AtomicReference<>(collidingKey(0));
    Object tailValueBox = new Object();
    WeakReference<Object> tailKeyRef = new WeakReference<>(tailKeyBox.get());
    WeakReference<Object> tailValueRef = new WeakReference<>(tailValueBox);
    cache.put(tailKeyBox.get(), tailValueBox);

    List<Object> retainedKeys = new ArrayList<>();
    List<Object> retainedValues = new ArrayList<>();
    for (int i = 1; i < 8; i++) {
      Object key = collidingKey(i);
      Object value = new Object();
      retainedKeys.add(key);
      retainedValues.add(value);
      cache.put(key, value);
    }
    Object headKey = collidingKey(8);
    Object initialValueBox = new Object();
    WeakReference<Object> initialValueRef = new WeakReference<>(initialValueBox);
    cache.put(headKey, initialValueBox);

    cache.refresh(headKey);
    initialValueBox = null;
    awaitDone(() -> {
      cache.cleanUp();
      return initialValueRef.get() == null;
    });

    // Flood the bucket while headKey's reload is pending and its old weak value has been GC'd.
    cache.put(collidingKey(9), "flood-9");
    assertThat(segment.isFloodedForTesting()).isTrue();

    // Refresh must still see the migrated in-flight reload rather than starting a fresh load().
    cache.refresh(headKey);
    assertThat(loadCount.get()).isEqualTo(0);

    Object reloadedValue = new Object();
    reloadFuture.set(reloadedValue);

    invalidateBoxedKey(cache, tailKeyBox);
    tailValueBox = null;
    awaitDone(() -> {
      cache.cleanUp();
      return tailKeyRef.get() == null;
    });
    awaitDone(() -> {
      cache.cleanUp();
      return tailValueRef.get() == null;
    });
    assertThat(cache.getIfPresent(headKey)).isSameInstanceAs(reloadedValue);
    assertThat(cache.getIfPresent(retainedKeys.get(6))).isSameInstanceAs(retainedValues.get(6));
    CacheTesting.checkValidState(cache);
  }

  public void testRefresh_triggersFloodMigration() {
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<Object, Object>() {
                  @Override
                  public Object load(Object key) {
                    return "loaded-" + ((CountsHashCodeAndEquals) key).delegateString;
                  }
                });
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    for (int i = 0; i < 9; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    assertThat(segment.isFloodedForTesting()).isFalse();

    CountsHashCodeAndEquals key9 = keys.get(9);
    cache.refresh(key9);
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.getIfPresent(key9)).isEqualTo("loaded-" + key9.delegateString);
    assertThat(cache.size()).isEqualTo(10);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testRefresh_onFloodedSegment_updatesValue() {
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<Object, Object>() {
                  @Override
                  public Object load(Object key) {
                    return "initial";
                  }

                  @Override
                  public ListenableFuture<Object> reload(Object key, Object oldValue) {
                    return Futures.immediateFuture("reloaded-" + oldValue);
                  }
                });
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    for (int i = 0; i < keys.size(); i++) {
      cache.put(keys.get(i), "v" + i);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();

    cache.refresh(keys.get(5));
    assertThat(cache.getIfPresent(keys.get(5))).isEqualTo("reloaded-v5");
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testLoadThrows_onFloodedSegment_removesLoadingEntry() {
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<Object, Object>() {
                  @Override
                  public Object load(Object key) {
                    throw new IllegalStateException("load boom");
                  }
                });
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    for (int i = 0; i < 12; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();

    CountsHashCodeAndEquals key12 = keys.get(12);
    UncheckedExecutionException thrown =
        assertThrows(UncheckedExecutionException.class, () -> cache.getUnchecked(key12));
    assertThat(thrown).hasCauseThat().isInstanceOf(IllegalStateException.class);
    assertThat(cache.getIfPresent(key12)).isNull();
    assertThat(cache.size()).isEqualTo(12);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testLoadReturnsNull_onFloodedSegment_removesLoadingEntry() {
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(TestingCacheLoaders.constantLoader(null));
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    for (int i = 0; i < 12; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();

    CountsHashCodeAndEquals key12 = keys.get(12);
    assertThrows(InvalidCacheLoadException.class, () -> cache.getUnchecked(key12));
    assertThat(cache.getIfPresent(key12)).isNull();
    assertThat(cache.size()).isEqualTo(12);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testLoadThrows_atMigrationBoundary_migratesAndRemovesLoadingEntry() {
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<Object, Object>() {
                  @Override
                  public Object load(Object key) {
                    throw new IllegalStateException("load boom");
                  }
                });
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    for (int i = 0; i < 9; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    assertThat(segment.isFloodedForTesting()).isFalse();

    CountsHashCodeAndEquals key9 = keys.get(9);
    assertThrows(UncheckedExecutionException.class, () -> cache.getUnchecked(key9));
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.getIfPresent(key9)).isNull();
    assertThat(cache.size()).isEqualTo(9);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testLoadReturnsNull_atMigrationBoundary_migratesAndRemovesLoadingEntry() {
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(TestingCacheLoaders.constantLoader(null));
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    for (int i = 0; i < 9; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    assertThat(segment.isFloodedForTesting()).isFalse();

    CountsHashCodeAndEquals key9 = keys.get(9);
    assertThrows(InvalidCacheLoadException.class, () -> cache.getUnchecked(key9));
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.getIfPresent(key9)).isNull();
    assertThat(cache.size()).isEqualTo(9);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testRefreshLoadThrows_atMigrationBoundary_migratesAndRemovesLoadingEntry() {
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<Object, Object>() {
                  @Override
                  public Object load(Object key) {
                    throw new IllegalStateException("load boom");
                  }
                });
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    for (int i = 0; i < 9; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    assertThat(segment.isFloodedForTesting()).isFalse();

    cache.refresh(keys.get(9));
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.getIfPresent(keys.get(9))).isNull();
    assertThat(cache.size()).isEqualTo(9);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testRefreshLoadReturnsNull_atMigrationBoundary_migratesAndRemovesLoadingEntry() {
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(TestingCacheLoaders.constantLoader(null));
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    for (int i = 0; i < 9; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    assertThat(segment.isFloodedForTesting()).isFalse();

    cache.refresh(keys.get(9));
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.getIfPresent(keys.get(9))).isNull();
    assertThat(cache.size()).isEqualTo(9);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testReloadThrows_onFloodedSegment_preservesOldValue() {
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<Object, Object>() {
                  @Override
                  public Object load(Object key) {
                    return "initial";
                  }

                  @Override
                  public ListenableFuture<Object> reload(Object key, Object oldValue) {
                    throw new IllegalStateException("reload boom");
                  }
                });
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    for (int i = 0; i < keys.size(); i++) {
      cache.put(keys.get(i), "v" + i);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();

    cache.refresh(keys.get(5));
    assertThat(cache.getIfPresent(keys.get(5))).isEqualTo("v5");
    assertThat(cache.size()).isEqualTo(keys.size());
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testReloadReturnsNull_onFloodedSegment_preservesOldValue() {
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<Object, Object>() {
                  @Override
                  public Object load(Object key) {
                    return "initial";
                  }

                  @Override
                  public ListenableFuture<Object> reload(Object key, Object oldValue) {
                    return Futures.immediateFuture(null);
                  }
                });
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    for (int i = 0; i < keys.size(); i++) {
      cache.put(keys.get(i), "v" + i);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();

    cache.refresh(keys.get(5));
    assertThat(cache.getIfPresent(keys.get(5))).isEqualTo("v5");
    assertThat(cache.size()).isEqualTo(keys.size());
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testMaximumWeight_evictsByWeightAcrossFloodedSegment() {
    QueuingRemovalListener<Object, Object> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(32)
            .weigher((k, v) -> (Integer) v)
            .removalListener(listener)
            .build();
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    for (int i = 0; i < 15; i++) {
      cache.put(keys.get(i), 3);
    }

    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.size()).isEqualTo(10);
    CacheTesting.assertSegmentTotalWeight(segment, 30);
    for (int i = 0; i < 5; i++) {
      assertThat(cache.getIfPresent(keys.get(i))).isNull();
      assertThat(listener.remove().getCause()).isEqualTo(RemovalCause.SIZE);
    }
    assertThat(listener).isEmpty();
    for (int i = 5; i < 15; i++) {
      assertThat(cache.getIfPresent(keys.get(i))).isEqualTo(3);
    }
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testThrowingWeigher_atMigrationBoundary_leavesSegmentUncorrupted() {
    AtomicBoolean shouldThrow = new AtomicBoolean();
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(100)
            .weigher((k, v) -> {
              if (shouldThrow.get()) {
                throw new IllegalStateException("weigher boom");
              }
              return 1;
            })
            .build();
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    for (int i = 0; i < 9; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    assertThat(segment.isFloodedForTesting()).isFalse();

    CountsHashCodeAndEquals key9 = keys.get(9);
    shouldThrow.set(true);
    assertThrows(IllegalStateException.class, () -> cache.put(key9, "v9"));
    assertThat(segment.isFloodedForTesting()).isFalse();
    assertThat(segment.table).isNotNull();
    assertThat(segment.floodedTable).isNull();
    assertThat(cache.size()).isEqualTo(9);
    CacheTesting.assertSegmentTotalWeight(segment, 9);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);

    shouldThrow.set(false);
    cache.put(key9, "v9");
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.size()).isEqualTo(10);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testPut_overwritesUncleanedExpiredEntryOnFloodedSegment() {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<Object, Object> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterWrite(Duration.ofSeconds(10))
            .ticker(ticker)
            .removalListener(listener)
            .build();
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());

    ticker.advance(1, SECONDS);
    for (int i = 0; i < 15; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();

    // Mark keys.get(5) expired while keeping writeQueue head keys.get(0) live so preWriteCleanup
    // stops before reaching keys.get(5), so Segment.put handles the expired entry directly.
    CacheTesting.getReferenceEntry(cache, keys.get(5)).setWriteTime(0);
    ticker.advance(9, SECONDS);

    assertThat(cache.asMap().put(keys.get(5), "replaced-5")).isNull();
    RemovalNotification<Object, Object> notification = listener.remove();
    assertThat(notification.getKey()).isEqualTo(keys.get(5));
    assertThat(notification.getValue()).isEqualTo("v5");
    assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertThat(listener).isEmpty();
    assertThat(cache.getIfPresent(keys.get(5))).isEqualTo("replaced-5");
    assertThat(cache.size()).isEqualTo(15);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testPut_overwritesUncleanedCollectedWeakValueOnFloodedSegment() {
    QueuingRemovalListener<Object, Object> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .weakValues()
            .removalListener(listener)
            .build();
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    List<Object> retainedValues = new ArrayList<>();
    for (int i = 0; i < 15; i++) {
      Object value = new Object();
      retainedValues.add(value);
      cache.put(keys.get(i), value);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();

    // Clear the ValueReference directly without enqueuing it so Segment.put encounters the
    // uncleaned collected entry in floodedTable rather than preWriteCleanup draining it first.
    ((WeakReference<?>) CacheTesting.getReferenceEntry(cache, keys.get(5)).getValueReference())
        .clear();

    Object replacement = new Object();
    assertThat(cache.asMap().put(keys.get(5), replacement)).isNull();
    RemovalNotification<Object, Object> notification = listener.remove();
    assertThat(notification.getKey()).isEqualTo(keys.get(5));
    assertThat(notification.getValue()).isNull();
    assertThat(notification.getCause()).isEqualTo(RemovalCause.COLLECTED);
    assertThat(listener).isEmpty();
    assertThat(cache.getIfPresent(keys.get(5))).isSameInstanceAs(replacement);
    assertThat(cache.size()).isEqualTo(15);
    assertThat(retainedValues).hasSize(15);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testReplaceConditionally_onExpiredFloodedEntry_returnsFalseAndEvicts() {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<Object, Object> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterWrite(Duration.ofSeconds(10))
            .ticker(ticker)
            .removalListener(listener)
            .build();
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());

    ticker.advance(1, SECONDS);
    for (int i = 0; i < 15; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    CacheTesting.getReferenceEntry(cache, keys.get(5)).setWriteTime(0);
    ticker.advance(9, SECONDS);

    assertThat(cache.asMap().replace(keys.get(5), "v5", "new-5")).isFalse();
    RemovalNotification<Object, Object> notification = listener.remove();
    assertThat(notification.getKey()).isEqualTo(keys.get(5));
    assertThat(notification.getValue()).isEqualTo("v5");
    assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertThat(listener).isEmpty();
    assertThat(cache.getIfPresent(keys.get(5))).isNull();
    assertThat(cache.size()).isEqualTo(14);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testReplaceUnconditionally_onExpiredFloodedEntry_returnsNullAndEvicts() {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<Object, Object> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterWrite(Duration.ofSeconds(10))
            .ticker(ticker)
            .removalListener(listener)
            .build();
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());

    ticker.advance(1, SECONDS);
    for (int i = 0; i < 15; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    CacheTesting.getReferenceEntry(cache, keys.get(5)).setWriteTime(0);
    ticker.advance(9, SECONDS);

    assertThat(cache.asMap().replace(keys.get(5), "new-5")).isNull();
    RemovalNotification<Object, Object> notification = listener.remove();
    assertThat(notification.getKey()).isEqualTo(keys.get(5));
    assertThat(notification.getValue()).isEqualTo("v5");
    assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertThat(listener).isEmpty();
    assertThat(cache.getIfPresent(keys.get(5))).isNull();
    assertThat(cache.size()).isEqualTo(14);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testReplaceConditionally_onCollectedWeakValueFloodedEntry_returnsFalseAndRemoves() {
    QueuingRemovalListener<Object, Object> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .weakValues()
            .removalListener(listener)
            .build();
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    List<Object> strongValues = new ArrayList<>();
    for (int i = 0; i < 15; i++) {
      Object value = new Object();
      strongValues.add(value);
      cache.put(keys.get(i), value);
    }
    CacheTesting.simulateValueReclamation(cache, keys.get(5));

    assertThat(cache.asMap().replace(keys.get(5), strongValues.get(5), new Object())).isFalse();
    RemovalNotification<Object, Object> notification = listener.remove();
    assertThat(notification.getKey()).isEqualTo(keys.get(5));
    assertThat(notification.getCause()).isEqualTo(RemovalCause.COLLECTED);
    assertThat(listener).isEmpty();
    assertThat(cache.size()).isEqualTo(14);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testReplaceUnconditionally_onCollectedWeakValueFloodedEntry_returnsNullAndRemoves() {
    QueuingRemovalListener<Object, Object> listener =
        TestingRemovalListeners.queuingRemovalListener();
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .weakValues()
            .removalListener(listener)
            .build();
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(4, new CallsCounter());
    List<Object> strongValues = new ArrayList<>();
    for (int i = 0; i < 15; i++) {
      Object value = new Object();
      strongValues.add(value);
      cache.put(keys.get(i), value);
    }
    CacheTesting.simulateValueReclamation(cache, keys.get(5));

    assertThat(cache.asMap().replace(keys.get(5), new Object())).isNull();
    RemovalNotification<Object, Object> notification = listener.remove();
    assertThat(notification.getKey()).isEqualTo(keys.get(5));
    assertThat(notification.getCause()).isEqualTo(RemovalCause.COLLECTED);
    assertThat(listener).isEmpty();
    assertThat(cache.size()).isEqualTo(14);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
    assertThat(strongValues).hasSize(15);
  }

  public void testConcurrentReadsAndIterationDuringFloodMigration() throws Exception {
    Cache<Object, Object> cache = CacheBuilder.newBuilder().concurrencyLevel(1).build();
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<CountsHashCodeAndEquals> keys = createAdversarialInput(8, new CallsCounter());
    AtomicBoolean writerDone = new AtomicBoolean();
    CountDownLatch started = new CountDownLatch(1);

    List<AsyncResult<Void>> workers = new ArrayList<>();
    for (int r = 0; r < 2; r++) {
      workers.add(
          startThread(() -> {
            assertWithMessage("timed out waiting for start")
                .that(started.await(5, SECONDS))
                .isTrue();
            while (!writerDone.get()) {
              for (int i = 0; i < keys.size(); i += 7) {
                Object value = cache.getIfPresent(keys.get(i));
                if (value != null) {
                  assertThat(value).isEqualTo("v" + i);
                }
              }
            }
            return null;
          }));
      workers.add(
          startThread(() -> {
            assertWithMessage("timed out waiting for start")
                .that(started.await(5, SECONDS))
                .isTrue();
            while (!writerDone.get()) {
              for (Entry<Object, Object> entry : cache.asMap().entrySet()) {
                assertThat(entry.getKey()).isNotNull();
                assertThat(entry.getValue()).isNotNull();
              }
            }
            return null;
          }));
    }

    AsyncResult<Void> writer =
        startThread(() -> {
          assertWithMessage("timed out waiting for start").that(started.await(5, SECONDS)).isTrue();
          try {
            for (int i = 0; i < keys.size(); i++) {
              cache.put(keys.get(i), "v" + i);
            }
          } finally {
            writerDone.set(true);
          }
          return null;
        });

    started.countDown();
    writer.awaitDone();
    assertThat(writer.error.get()).isNull();
    for (AsyncResult<Void> worker : workers) {
      worker.awaitDone();
      assertThat(worker.error.get()).isNull();
    }

    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.size()).isEqualTo(keys.size());
    for (int i = 0; i < keys.size(); i++) {
      assertThat(cache.getIfPresent(keys.get(i))).isEqualTo("v" + i);
    }
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testNonComparableCollidingKeys_functionalCorrectnessAfterFlooding() {
    Cache<Object, Object> cache =
        CacheBuilder.newBuilder().concurrencyLevel(1).maximumSize(32).build();
    Segment<Object, Object> segment = CacheTesting.singleSegment(cache);
    List<NonComparableCollidingKey> keys = new ArrayList<>();
    for (int i = 0; i < 40; i++) {
      keys.add(new NonComparableCollidingKey(i));
    }

    for (int i = 0; i < 20; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.size()).isEqualTo(20);
    for (int i = 0; i < 20; i++) {
      assertThat(cache.getIfPresent(keys.get(i))).isEqualTo("v" + i);
    }

    cache.put(keys.get(0), "v0-overwritten");
    assertThat(cache.getIfPresent(keys.get(0))).isEqualTo("v0-overwritten");
    assertThat(cache.size()).isEqualTo(20);

    cache.invalidate(keys.get(1));
    assertThat(cache.getIfPresent(keys.get(1))).isNull();
    assertThat(cache.size()).isEqualTo(19);

    assertThat(cache.asMap().replace(keys.get(2), "wrong", "nope")).isFalse();
    assertThat(cache.asMap().replace(keys.get(2), "v2", "v2-replaced")).isTrue();
    assertThat(cache.asMap().replace(keys.get(3), "v3-replaced")).isEqualTo("v3");
    assertThat(cache.asMap().replace(keys.get(1), "absent")).isNull();
    assertThat(cache.asMap().remove(keys.get(4), "wrong")).isFalse();
    assertThat(cache.asMap().remove(keys.get(4), "v4")).isTrue();
    assertThat(cache.size()).isEqualTo(18);

    for (int i = 20; i < 40; i++) {
      cache.put(keys.get(i), "v" + i);
    }
    assertThat(cache.size()).isEqualTo(32);

    Set<Object> iteratedKeys = new HashSet<>();
    for (Entry<Object, Object> entry : cache.asMap().entrySet()) {
      assertThat(entry.getKey()).isInstanceOf(NonComparableCollidingKey.class);
      assertThat(entry.getValue()).isNotNull();
      assertThat(iteratedKeys.add(entry.getKey())).isTrue();
    }
    assertThat(iteratedKeys).hasSize(32);
    CacheTesting.assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  private static CountsHashCodeAndEquals collidingKey(int index) {
    StringBuilder sb = new StringBuilder(10);
    for (int bit = 4; bit >= 0; bit--) {
      sb.append(((index >> bit) & 1) == 0 ? "Aa" : "BB");
    }
    return new CountsHashCodeAndEquals(sb.toString(), new CallsCounter());
  }

  private static ImmutableList<WeakReference<Object>> populatePartialBucket(
      Cache<Object, Object> cache,
      int count,
      AtomicReference<Object> tailKeyBox,
      List<Object> retainedKeys,
      List<Object> retainedValues) {
    Object tailKey = collidingKey(0);
    Object tailValue = new Object();
    tailKeyBox.set(tailKey);
    cache.put(tailKey, tailValue);
    for (int i = 1; i < count; i++) {
      Object key = collidingKey(i);
      Object value = new Object();
      retainedKeys.add(key);
      retainedValues.add(value);
      cache.put(key, value);
    }
    return ImmutableList.of(new WeakReference<>(tailKey), new WeakReference<>(tailValue));
  }

  private static ImmutableList<WeakReference<Object>> populatePreMigrationChainAndInvalidateTail(
      Cache<Object, Object> cache, List<Object> retainedKeys, List<Object> retainedValues) {
    AtomicReference<Object> tailKeyBox = new AtomicReference<>();
    ImmutableList<WeakReference<Object>> refs =
        populatePartialBucket(cache, 10, tailKeyBox, retainedKeys, retainedValues);
    invalidateBoxedKey(cache, tailKeyBox);
    return refs;
  }

  private static ImmutableList<WeakReference<Object>> populatePreMigrationChainAndEvictTail(
      Cache<Object, Object> cache, List<Object> retainedKeys, List<Object> retainedValues) {
    return populatePartialBucket(cache, 11, new AtomicReference<>(), retainedKeys, retainedValues);
  }

  private static ImmutableList<WeakReference<Object>> populatePreMigrationChainWithStaggeredExpiry(
      Cache<Object, Object> cache,
      FakeTicker ticker,
      List<Object> retainedKeys,
      List<Object> retainedValues) {
    Object tailKey = collidingKey(0);
    Object tailValue = new Object();
    cache.put(tailKey, tailValue);
    ticker.advance(5, SECONDS);
    for (int i = 1; i < 10; i++) {
      Object key = collidingKey(i);
      Object value = new Object();
      retainedKeys.add(key);
      retainedValues.add(value);
      cache.put(key, value);
    }
    return ImmutableList.of(new WeakReference<>(tailKey), new WeakReference<>(tailValue));
  }

  private static ImmutableList<WeakReference<Object>> populatePreMigrationChainWithStaggeredAccess(
      Cache<Object, Object> cache,
      FakeTicker ticker,
      List<Object> retainedKeys,
      List<Object> retainedValues) {
    Object tailKey = collidingKey(0);
    Object tailValue = new Object();
    cache.put(tailKey, tailValue);
    ticker.advance(5, SECONDS);
    for (int i = 1; i < 9; i++) {
      Object key = collidingKey(i);
      Object value = new Object();
      retainedKeys.add(key);
      retainedValues.add(value);
      cache.put(key, value);
    }
    ticker.advance(4, SECONDS);
    // Keep pre-migration entries [1..8] alive via reads at t=9s while tailKey stays at t=0s.
    for (int i = 0; i < retainedKeys.size(); i++) {
      assertThat(cache.getIfPresent(retainedKeys.get(i))).isSameInstanceAs(retainedValues.get(i));
    }
    Object floodKey = collidingKey(9);
    Object floodValue = new Object();
    retainedKeys.add(floodKey);
    retainedValues.add(floodValue);
    cache.put(floodKey, floodValue);
    return ImmutableList.of(new WeakReference<>(tailKey), new WeakReference<>(tailValue));
  }

  private static ImmutableList<WeakReference<Object>> populatePreMigrationChainWithWeakValues(
      Cache<Object, Object> cache, List<Object> retainedKeys, List<Object> retainedValues) {
    return populatePartialBucket(cache, 10, new AtomicReference<>(), retainedKeys, retainedValues);
  }

  private static WeakReference<Object> runFailingLoadAcrossFloodMigration(
      LoadingCache<Object, Object> cache,
      Segment<Object, Object> segment,
      CountDownLatch loadStarted,
      CountDownLatch releaseLoad,
      Object floodKey)
      throws InterruptedException {
    Object loadingKey = collidingKey(8);
    AsyncResult<Object> loaderThread = startThread(() -> cache.get(loadingKey));
    assertWithMessage("timed out waiting for load to start")
        .that(loadStarted.await(5, SECONDS))
        .isTrue();

    cache.put(floodKey, "flood-9");
    assertThat(segment.isFloodedForTesting()).isTrue();

    releaseLoad.countDown();
    loaderThread.awaitDone();
    assertThat(loaderThread.error.get()).isInstanceOf(UncheckedExecutionException.class);
    assertThat(loaderThread.error.get().getCause()).isInstanceOf(IllegalStateException.class);
    return new WeakReference<>(loadingKey);
  }

  private static void invalidateBoxedKey(
      Cache<Object, Object> cache, AtomicReference<Object> keyBox) {
    Object key = keyBox.getAndSet(null);
    if (key != null) {
      cache.invalidate(key);
    }
  }

  private static <T> AsyncResult<T> startThread(Callable<T> task) {
    AsyncResult<T> result = new AsyncResult<>(task);
    result.thread.start();
    return result;
  }

  private static final class AsyncResult<T> {
    final AtomicReference<T> result = new AtomicReference<>();
    final AtomicReference<Throwable> error = new AtomicReference<>();
    final CountDownLatch done = new CountDownLatch(1);
    final Thread thread;

    AsyncResult(Callable<T> task) {
      this.thread =
          new Thread(() -> {
            try {
              result.set(task.call());
            } catch (Throwable t) {
              error.set(t);
            } finally {
              done.countDown();
            }
          });
    }

    void awaitDone() throws InterruptedException {
      assertWithMessage("timed out waiting for thread").that(done.await(5, SECONDS)).isTrue();
      Uninterruptibles.joinUninterruptibly(thread, 5, SECONDS);
    }
  }
}
