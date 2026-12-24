/*
 * Copyright (C) 2017 The Guava Authors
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

import static com.google.common.cache.CacheTesting.assertSegmentConsistent;
import static com.google.common.cache.CacheTesting.assertSegmentTotalWeight;
import static com.google.common.cache.CacheTesting.awaitSegmentLocked;
import static com.google.common.cache.CacheTesting.awaitWaiting;
import static com.google.common.cache.CacheTesting.createRefreshableWeightedCache;
import static com.google.common.cache.CacheTesting.expireEntryWhileKeepingHeadLive;
import static com.google.common.cache.CacheTesting.singleSegment;
import static com.google.common.cache.TestingRemovalListeners.queuingRemovalListener;
import static com.google.common.cache.TestingWeighers.constantWeigher;
import static com.google.common.cache.TestingWeighers.countingWeigher;
import static com.google.common.cache.TestingWeighers.negativeOrWeightedWeigher;
import static com.google.common.cache.TestingWeighers.throwingOrMappedWeigher;
import static com.google.common.cache.TestingWeighers.throwingOrWeightedWeigher;
import static com.google.common.collect.Lists.cartesianProduct;
import static com.google.common.collect.Lists.transform;
import static com.google.common.collect.Maps.immutableEntry;
import static com.google.common.testing.GcFinalization.awaitClear;
import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;
import static java.util.Collections.nCopies;
import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.MINUTES;
import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.base.Joiner;
import com.google.common.cache.LocalCache.LoadingValueReference;
import com.google.common.cache.LocalCache.LocalManualCache;
import com.google.common.cache.LocalCache.Segment;
import com.google.common.cache.TestingRemovalListeners.QueuingRemovalListener;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.testing.FakeTicker;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.SettableFuture;
import com.google.common.util.concurrent.UncheckedExecutionException;
import com.google.common.util.concurrent.Uninterruptibles;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.IntConsumer;
import java.util.stream.IntStream;
import junit.framework.TestCase;
import org.jspecify.annotations.NullUnmarked;

/** Test Java8 map.compute in concurrent cache context. */
@GwtIncompatible
@J2ktIncompatible
@NullUnmarked
public class LocalCacheMapComputeTest extends TestCase {
  final int count = 10000;
  final String delimiter = "-";
  final String key = "key";
  Cache<String, String> cache;

  // helper
  private static void doParallelCacheOp(int count, IntConsumer consumer) {
    IntStream.range(0, count).parallel().forEach(consumer);
  }

  @Override
  protected void setUp() throws Exception {
    super.setUp();
    this.cache =
        CacheBuilder.newBuilder()
            .expireAfterAccess(500000, MILLISECONDS)
            .maximumSize(count)
            .build();
  }

  public void testComputeIfAbsent() {
    // simultaneous insertion for same key, expect 1 winner
    doParallelCacheOp(count, n -> cache.asMap().computeIfAbsent(key, k -> "value" + n));
    assertThat(cache.size()).isEqualTo(1);
  }

  public void testComputeIfAbsentDoesNotRefreshWriteTime() {
    // https://github.com/google/guava/issues/3700
    FakeTicker ticker = new FakeTicker();
    Cache<String, String> cache =
        CacheBuilder.newBuilder().expireAfterWrite(10, MINUTES).ticker(ticker).build();
    cache.put("key", "value");
    ticker.advance(9, MINUTES);
    AtomicBoolean functionCalled = new AtomicBoolean();
    assertThat(
            cache
                .asMap()
                .computeIfAbsent(
                    "key",
                    k -> {
                      functionCalled.set(true);
                      return "new value";
                    }))
        .isEqualTo("value");
    assertThat(functionCalled.get()).isFalse();
    // 11 minutes after the write, but only 2 minutes after the computeIfAbsent call: the entry
    // must expire based on its write time, not on the computeIfAbsent call.
    ticker.advance(2, MINUTES);
    cache.cleanUp();
    assertThat(cache.getIfPresent("key")).isNull();
  }

  public void testComputeIfAbsentStillRefreshesAccessTime() {
    FakeTicker ticker = new FakeTicker();
    Cache<String, String> cache =
        CacheBuilder.newBuilder().expireAfterAccess(10, MINUTES).ticker(ticker).build();
    cache.put("key", "value");
    ticker.advance(9, MINUTES);
    cache.asMap().computeIfAbsent("key", k -> "new value");
    // 9 minutes after the access, the entry must still be present.
    ticker.advance(9, MINUTES);
    cache.cleanUp();
    assertThat(cache.size()).isEqualTo(1);
    // 11 minutes after the access, it must be gone.
    ticker.advance(2, MINUTES);
    cache.cleanUp();
    assertThat(cache.size()).isEqualTo(0);
  }

  public void testComputeIfAbsentPreservesWriteQueueOrder() {
    // https://github.com/google/guava/issues/3700
    FakeTicker ticker = new FakeTicker();
    Cache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterWrite(10, MINUTES)
            .ticker(ticker)
            .build();
    cache.put("A", "a");
    ticker.advance(5, MINUTES);
    cache.put("B", "b");
    ticker.advance(1, MINUTES);
    assertThat(cache.asMap().computeIfAbsent("A", k -> "new a")).isEqualTo("a");
    // 11 minutes after A was written, but only 6 minutes after B was written: A is expired and
    // cleanUp must evict it. If computeIfAbsent had moved A to the tail of the write queue,
    // cleanUp would see the unexpired B at the head, stop, and leave the expired A counted in
    // size().
    ticker.advance(5, MINUTES);
    cache.cleanUp();
    assertThat(cache.size()).isEqualTo(1);
    assertThat(cache.getIfPresent("A")).isNull();
    assertThat(cache.getIfPresent("B")).isEqualTo("b");
  }

  public void testComputeUnchangedValueExpiredDuringReentrantRead() {
    // The remapping function advances time past B's expiration and reads another expired key,
    // which runs cleanup while B is still in the write queue. B must expire with the others
    // instead of being put back with a fresh write time when the function returns it unchanged.
    FakeTicker ticker = new FakeTicker();
    Cache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterWrite(10, MINUTES)
            .ticker(ticker)
            .build();
    cache.put("A", "a");
    ticker.advance(1, MINUTES);
    cache.put("B", "b");
    ticker.advance(1, MINUTES);
    cache.put("C", "c");
    ticker.advance(1, MINUTES);
    cache.put("D", "d");
    assertThat(
            cache
                .asMap()
                .compute(
                    "B",
                    (k, v) -> {
                      ticker.advance(9, MINUTES);
                      assertThat(cache.getIfPresent("A")).isNull();
                      return v;
                    }))
        .isEqualTo("b");
    cache.cleanUp();
    assertThat(cache.size()).isEqualTo(1);
    assertThat(cache.getIfPresent("B")).isNull();
    assertThat(cache.getIfPresent("D")).isEqualTo("d");
  }

  public void testComputeIfAbsentEviction() {
    // b/80241237

    Cache<String, String> c = CacheBuilder.newBuilder().maximumSize(1).build();

    assertThat(c.asMap().computeIfAbsent("hash-1", k -> "")).isEqualTo("");
    assertThat(c.asMap().computeIfAbsent("hash-1", k -> "")).isEqualTo("");
    assertThat(c.asMap().computeIfAbsent("hash-1", k -> "")).isEqualTo("");
    assertThat(c.size()).isEqualTo(1);
    assertThat(c.asMap().computeIfAbsent("hash-2", k -> "")).isEqualTo("");
  }

  public void testComputeEviction() {
    // b/80241237

    Cache<String, String> c = CacheBuilder.newBuilder().maximumSize(1).build();

    assertThat(c.asMap().compute("hash-1", (k, v) -> "a")).isEqualTo("a");
    assertThat(c.asMap().compute("hash-1", (k, v) -> "b")).isEqualTo("b");
    assertThat(c.asMap().compute("hash-1", (k, v) -> "c")).isEqualTo("c");
    assertThat(c.size()).isEqualTo(1);
    assertThat(c.asMap().computeIfAbsent("hash-2", k -> "")).isEqualTo("");
  }

  public void testComputeIfPresent() {
    cache.put(key, "1");
    // simultaneous update for same key, expect count successful updates
    doParallelCacheOp(count, n -> cache.asMap().computeIfPresent(key, (k, v) -> v + delimiter + n));
    assertThat(cache.size()).isEqualTo(1);
    assertThat(cache.getIfPresent(key).split(delimiter)).hasLength(count + 1);
  }

  public void testComputeIfPresentRemove() {
    List<RemovalNotification<Integer, Integer>> notifications = new ArrayList<>();
    Cache<Integer, Integer> cache =
        CacheBuilder.newBuilder()
            .removalListener((RemovalNotification<Integer, Integer> n) -> notifications.add(n))
            .build();
    cache.put(1, 2);

    // explicitly remove the existing value
    cache.asMap().computeIfPresent(1, (key, value) -> null);
    assertThat(notifications).hasSize(1);
    CacheTesting.checkEmpty(cache);

    // ensure no zombie entry remains
    cache.asMap().computeIfPresent(1, (key, value) -> null);
    assertThat(notifications).hasSize(1);
    CacheTesting.checkEmpty(cache);
  }

  public void testComputeIfPresent_error() {
    Cache<String, String> cache = CacheBuilder.newBuilder().build();
    cache.put(key, "1");
    assertThrows(
        Error.class,
        () ->
            cache
                .asMap()
                .computeIfPresent(
                    key,
                    (k, v) -> {
                      throw new Error();
                    }));
    assertThat(cache.getIfPresent(key)).isEqualTo("1");
    assertThat(cache.asMap().computeIfPresent(key, (k, v) -> "2")).isEqualTo("2");
  }

  public void testUpdates() {
    cache.put(key, "1");
    // simultaneous update for same key, some null, some non-null
    doParallelCacheOp(
        count, n -> cache.asMap().compute(key, (k, v) -> n % 2 == 0 ? v + delimiter + n : null));
    assertThat(cache.size()).isAtMost(1);
  }

  public void testCompute() {
    cache.put(key, "1");
    // simultaneous deletion
    doParallelCacheOp(count, n -> cache.asMap().compute(key, (k, v) -> null));
    assertThat(cache.size()).isEqualTo(0);
  }

  public void testComputeWithLoad() {
    Queue<RemovalNotification<String, String>> notifications = new ConcurrentLinkedQueue<>();
    cache =
        CacheBuilder.newBuilder()
            .removalListener(notifications::add)
            .expireAfterAccess(500000, MILLISECONDS)
            .maximumSize(count)
            .build();

    cache.put(key, "1");
    // simultaneous load and deletion
    doParallelCacheOp(
        count,
        n -> {
          try {
            String unused = cache.get(key, () -> key);
            cache.asMap().compute(key, (k, v) -> null);
          } catch (ExecutionException e) {
            throw new UncheckedExecutionException(e);
          }
        });

    CacheTesting.checkEmpty(cache);
    for (RemovalNotification<String, String> entry : notifications) {
      assertThat(entry.getKey()).isNotNull();
      assertThat(entry.getValue()).isNotNull();
    }
  }

  public void testComputeExceptionally() {
    assertThrows(
        RuntimeException.class,
        () ->
            doParallelCacheOp(
                count,
                n ->
                    cache
                        .asMap()
                        .compute(
                            key,
                            (k, v) -> {
                              throw new RuntimeException();
                            })));
  }

  public void testRefreshFailedFutureDoesNotDeadlockWithComputeRemove() throws Exception {
    Queue<RemovalNotification<String, String>> notifications = new ConcurrentLinkedQueue<>();
    SettableFuture<String> reloadFuture = SettableFuture.create();
    CountDownLatch reloadStarted = new CountDownLatch(1);
    LoadingCache<String, String> loadingCache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumSize(10)
            .removalListener(notifications::add)
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String k) {
                    return "initial";
                  }

                  @Override
                  public ListenableFuture<String> reload(String k, String oldValue) {
                    reloadStarted.countDown();
                    return reloadFuture;
                  }
                });
    loadingCache.put(key, "old");

    Segment<String, String> segment = singleSegment(loadingCache);
    loadingCache.refresh(key);
    assertThat(reloadStarted.await(5, SECONDS)).isTrue();

    AtomicReference<String> observedOld = new AtomicReference<>();
    AtomicReference<String> computeResult = new AtomicReference<>("unset");
    AtomicReference<Throwable> computeError = new AtomicReference<>();
    CountDownLatch computeDone = new CountDownLatch(1);
    Thread computeThread =
        new Thread(() -> {
          try {
            computeResult.set(
                loadingCache
                    .asMap()
                    .compute(
                        key,
                        (k, old) -> {
                          observedOld.set(old);
                          return null;
                        }));
          } catch (Throwable t) {
            computeError.set(t);
          } finally {
            computeDone.countDown();
          }
        });
    computeThread.start();
    awaitSegmentLocked(segment);

    // Failing the reload future while compute holds the segment lock previously deadlocked.
    reloadFuture.setException(new IOException("reload failed"));

    assertThat(computeDone.await(5, SECONDS)).isTrue();
    assertThat(computeError.get()).isNull();
    assertThat(observedOld.get()).isEqualTo("old");
    assertThat(computeResult.get()).isNull();
    assertThat(loadingCache.getIfPresent(key)).isNull();
    CacheTesting.checkEmpty(loadingCache);
    assertSegmentConsistent(loadingCache);
    assertThat(notifications).hasSize(1);
    RemovalNotification<String, String> notification = notifications.poll();
    assertThat(notification.getKey()).isEqualTo(key);
    assertThat(notification.getValue()).isEqualTo("old");
    assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPLICIT);
  }

  public void testRefreshFailedFutureDoesNotDeadlockWithComputeKeepOldValue() throws Exception {
    Queue<RemovalNotification<String, String>> notifications = new ConcurrentLinkedQueue<>();
    SettableFuture<String> reloadFuture = SettableFuture.create();
    LoadingCache<String, String> loadingCache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumSize(10)
            .removalListener(notifications::add)
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String k) {
                    return "initial";
                  }

                  @Override
                  public ListenableFuture<String> reload(String k, String oldValue) {
                    return reloadFuture;
                  }
                });
    loadingCache.put(key, "old");

    Segment<String, String> segment = singleSegment(loadingCache);
    loadingCache.refresh(key);

    AtomicReference<String> computeResult = new AtomicReference<>();
    AtomicReference<Throwable> computeError = new AtomicReference<>();
    CountDownLatch computeDone = new CountDownLatch(1);
    Thread computeThread =
        new Thread(() -> {
          try {
            computeResult.set(loadingCache.asMap().compute(key, (k, old) -> old));
          } catch (Throwable t) {
            computeError.set(t);
          } finally {
            computeDone.countDown();
          }
        });
    computeThread.start();
    awaitSegmentLocked(segment);

    reloadFuture.setException(new IOException("reload failed"));

    assertThat(computeDone.await(5, SECONDS)).isTrue();
    assertThat(computeError.get()).isNull();
    assertThat(computeResult.get()).isEqualTo("old");
    assertThat(loadingCache.getIfPresent(key)).isEqualTo("old");
    assertThat(notifications).isEmpty();
    assertSegmentConsistent(loadingCache);
  }

  public void testRefreshReturningNullDoesNotDeadlockWithCompute() throws Exception {
    CountDownLatch reloadStarted = new CountDownLatch(1);
    CountDownLatch allowReloadReturn = new CountDownLatch(1);
    LoadingCache<String, String> loadingCache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumSize(10)
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String k) {
                    return "initial";
                  }

                  @Override
                  @SuppressWarnings("CacheLoaderNull") // Intentionally testing null reload future.
                  public ListenableFuture<String> reload(String k, String oldValue)
                      throws InterruptedException {
                    reloadStarted.countDown();
                    allowReloadReturn.await();
                    return null;
                  }
                });
    loadingCache.put(key, "old");

    Segment<String, String> segment = singleSegment(loadingCache);
    AtomicReference<Throwable> workerError = new AtomicReference<>();
    CountDownLatch refreshDone = new CountDownLatch(1);
    Thread refreshThread =
        new Thread(() -> {
          try {
            loadingCache.refresh(key);
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            refreshDone.countDown();
          }
        });
    refreshThread.start();
    assertThat(reloadStarted.await(5, SECONDS)).isTrue();

    AtomicReference<String> observedOld = new AtomicReference<>();
    AtomicReference<String> computeResult = new AtomicReference<>("unset");
    CountDownLatch computeDone = new CountDownLatch(1);
    Thread computeThread =
        new Thread(() -> {
          try {
            computeResult.set(
                loadingCache
                    .asMap()
                    .compute(
                        key,
                        (k, old) -> {
                          observedOld.set(old);
                          return null;
                        }));
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            computeDone.countDown();
          }
        });
    computeThread.start();
    awaitSegmentLocked(segment);

    allowReloadReturn.countDown();
    assertThat(computeDone.await(5, SECONDS)).isTrue();
    assertThat(refreshDone.await(5, SECONDS)).isTrue();
    assertThat(workerError.get()).isNull();
    assertThat(observedOld.get()).isEqualTo("old");
    assertThat(computeResult.get()).isNull();
    CacheTesting.checkEmpty(loadingCache);
    assertSegmentConsistent(loadingCache);
  }

  public void testRefreshCancelledFutureDoesNotDeadlockWithCompute() throws Exception {
    SettableFuture<String> reloadFuture = SettableFuture.create();
    LoadingCache<String, String> loadingCache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumSize(10)
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String k) {
                    return "initial";
                  }

                  @Override
                  public ListenableFuture<String> reload(String k, String oldValue) {
                    return reloadFuture;
                  }
                });
    loadingCache.put(key, "old");

    Segment<String, String> segment = singleSegment(loadingCache);
    loadingCache.refresh(key);

    AtomicReference<String> observedOld = new AtomicReference<>();
    AtomicReference<Throwable> workerError = new AtomicReference<>();
    CountDownLatch computeDone = new CountDownLatch(1);
    Thread computeThread =
        new Thread(() -> {
          try {
            loadingCache
                .asMap()
                .compute(
                    key,
                    (k, old) -> {
                      observedOld.set(old);
                      return "updated";
                    });
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            computeDone.countDown();
          }
        });
    computeThread.start();
    awaitSegmentLocked(segment);

    reloadFuture.cancel(false);

    assertThat(computeDone.await(5, SECONDS)).isTrue();
    assertThat(workerError.get()).isNull();
    assertThat(observedOld.get()).isEqualTo("old");
    assertThat(loadingCache.getIfPresent(key)).isEqualTo("updated");
    assertSegmentConsistent(loadingCache);
  }

  public void testComputeReturningNullDuringInitialLoadDoesNotResurrect() throws Exception {
    Queue<RemovalNotification<String, String>> notifications = new ConcurrentLinkedQueue<>();
    Cache<String, String> localCache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumSize(10)
            .removalListener(notifications::add)
            .build();
    Segment<String, String> segment = singleSegment(localCache);

    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadReturn = new CountDownLatch(1);
    AtomicReference<String> loadedResult = new AtomicReference<>();
    AtomicReference<Throwable> workerError = new AtomicReference<>();
    CountDownLatch loadDone = new CountDownLatch(1);
    Thread loadThread =
        new Thread(() -> {
          try {
            loadedResult.set(
                localCache.get(
                    key,
                    () -> {
                      loadStarted.countDown();
                      allowLoadReturn.await();
                      return "v1";
                    }));
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            loadDone.countDown();
          }
        });
    loadThread.start();
    assertThat(loadStarted.await(5, SECONDS)).isTrue();

    AtomicReference<String> mergeResult = new AtomicReference<>("unset");
    CountDownLatch mergeDone = new CountDownLatch(1);
    Thread mergeThread =
        new Thread(() -> {
          try {
            mergeResult.set(
                localCache.asMap().merge(key, "v1", (oldVal, v) -> oldVal.equals(v) ? null : v));
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            mergeDone.countDown();
          }
        });
    mergeThread.start();
    awaitSegmentLocked(segment);

    allowLoadReturn.countDown();
    assertThat(mergeDone.await(5, SECONDS)).isTrue();
    assertThat(loadDone.await(5, SECONDS)).isTrue();

    assertThat(workerError.get()).isNull();
    assertThat(loadedResult.get()).isEqualTo("v1");
    assertThat(mergeResult.get()).isNull();
    assertThat(localCache.getIfPresent(key)).isNull();
    CacheTesting.checkEmpty(localCache);
    assertSegmentConsistent(localCache);
    assertThat(notifications).hasSize(1);
    RemovalNotification<String, String> notification = notifications.poll();
    assertThat(notification.getKey()).isEqualTo(key);
    assertThat(notification.getValue()).isEqualTo("v1");
    assertThat(notification.getCause()).isEqualTo(RemovalCause.EXPLICIT);
  }

  public void testComputeReturningNullDuringRefreshRemovesEntry() throws Exception {
    Queue<RemovalNotification<String, String>> notifications = new ConcurrentLinkedQueue<>();
    CountDownLatch reloadStarted = new CountDownLatch(1);
    CountDownLatch allowReloadReturn = new CountDownLatch(1);
    LoadingCache<String, String> loadingCache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumSize(10)
            .removalListener(notifications::add)
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String k) {
                    return "initial";
                  }

                  @Override
                  public ListenableFuture<String> reload(String k, String oldValue)
                      throws InterruptedException {
                    reloadStarted.countDown();
                    allowReloadReturn.await();
                    return Futures.immediateFuture("v1");
                  }
                });
    loadingCache.put(key, "v0");
    Segment<String, String> segment = singleSegment(loadingCache);

    AtomicReference<Throwable> workerError = new AtomicReference<>();
    CountDownLatch refreshDone = new CountDownLatch(1);
    Thread refreshThread =
        new Thread(() -> {
          try {
            loadingCache.refresh(key);
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            refreshDone.countDown();
          }
        });
    refreshThread.start();
    assertThat(reloadStarted.await(5, SECONDS)).isTrue();

    AtomicReference<String> observedOld = new AtomicReference<>();
    AtomicReference<String> computeResult = new AtomicReference<>("unset");
    CountDownLatch computeDone = new CountDownLatch(1);
    Thread computeThread =
        new Thread(() -> {
          try {
            computeResult.set(
                loadingCache
                    .asMap()
                    .compute(
                        key,
                        (k, old) -> {
                          observedOld.set(old);
                          return null;
                        }));
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            computeDone.countDown();
          }
        });
    computeThread.start();
    awaitSegmentLocked(segment);

    allowReloadReturn.countDown();
    assertThat(computeDone.await(5, SECONDS)).isTrue();
    assertThat(refreshDone.await(5, SECONDS)).isTrue();

    assertThat(workerError.get()).isNull();
    assertThat(observedOld.get()).isEqualTo("v1");
    assertThat(computeResult.get()).isNull();
    assertThat(loadingCache.getIfPresent(key)).isNull();
    CacheTesting.checkEmpty(loadingCache);
    assertSegmentConsistent(loadingCache);
    // Both the compute thread and the refresh thread's postWriteCleanup() can drain
    // removalNotificationQueue concurrently, so listener delivery order is unspecified.
    List<Map.Entry<String, RemovalCause>> received = new ArrayList<>();
    for (RemovalNotification<String, String> notification : notifications) {
      assertThat(notification.getKey()).isEqualTo(key);
      received.add(immutableEntry(notification.getValue(), notification.getCause()));
    }
    assertThat(received)
        .containsExactly(
            immutableEntry("v0", RemovalCause.REPLACED),
            immutableEntry("v1", RemovalCause.EXPLICIT));
  }

  public void testComputeReturningNewValueDuringInitialLoadReplacesLoadedValue() throws Exception {
    Queue<RemovalNotification<String, String>> notifications = new ConcurrentLinkedQueue<>();
    Cache<String, String> localCache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumSize(10)
            .recordStats()
            .removalListener(notifications::add)
            .build();
    Segment<String, String> segment = singleSegment(localCache);

    // Case 1: compute replaces the concurrently loaded value with a new value.
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadReturn = new CountDownLatch(1);
    AtomicReference<String> loadedResult = new AtomicReference<>();
    AtomicReference<Throwable> workerError = new AtomicReference<>();
    CountDownLatch loadDone = new CountDownLatch(1);
    Thread loadThread =
        new Thread(() -> {
          try {
            loadedResult.set(
                localCache.get(
                    key,
                    () -> {
                      loadStarted.countDown();
                      allowLoadReturn.await();
                      return "v1";
                    }));
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            loadDone.countDown();
          }
        });
    loadThread.start();
    assertThat(loadStarted.await(5, SECONDS)).isTrue();

    AtomicReference<String> observedOld = new AtomicReference<>();
    AtomicReference<String> computeResult = new AtomicReference<>();
    CountDownLatch computeDone = new CountDownLatch(1);
    Thread computeThread =
        new Thread(() -> {
          try {
            computeResult.set(
                localCache
                    .asMap()
                    .compute(
                        key,
                        (k, old) -> {
                          observedOld.set(old);
                          return old + "-updated";
                        }));
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            computeDone.countDown();
          }
        });
    computeThread.start();
    awaitSegmentLocked(segment);

    allowLoadReturn.countDown();
    assertThat(computeDone.await(5, SECONDS)).isTrue();
    assertThat(loadDone.await(5, SECONDS)).isTrue();

    assertThat(workerError.get()).isNull();
    assertThat(loadedResult.get()).isEqualTo("v1");
    assertThat(observedOld.get()).isEqualTo("v1");
    assertThat(computeResult.get()).isEqualTo("v1-updated");
    assertThat(localCache.getIfPresent(key)).isEqualTo("v1-updated");
    assertThat(localCache.size()).isEqualTo(1);
    assertSegmentTotalWeight(segment, 1);
    assertSegmentConsistent(localCache);
    assertThat(localCache.stats().loadSuccessCount()).isEqualTo(2);
    assertThat(notifications).hasSize(1);
    RemovalNotification<String, String> notification = notifications.poll();
    assertThat(notification.getKey()).isEqualTo(key);
    assertThat(notification.getValue()).isEqualTo("v1");
    assertThat(notification.getCause()).isEqualTo(RemovalCause.REPLACED);

    // Case 2: computeIfAbsent keeps the concurrently loaded value without duplicate notification
    // or double-counting loadSuccessCount.
    notifications.clear();
    String key2 = "key2";
    CountDownLatch load2Started = new CountDownLatch(1);
    CountDownLatch allowLoad2Return = new CountDownLatch(1);
    CountDownLatch load2Done = new CountDownLatch(1);
    Thread load2Thread =
        new Thread(() -> {
          try {
            localCache.get(
                key2,
                () -> {
                  load2Started.countDown();
                  allowLoad2Return.await();
                  return "v2";
                });
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            load2Done.countDown();
          }
        });
    load2Thread.start();
    assertThat(load2Started.await(5, SECONDS)).isTrue();

    AtomicReference<String> computeIfAbsentResult = new AtomicReference<>();
    CountDownLatch compute2Done = new CountDownLatch(1);
    Thread compute2Thread =
        new Thread(() -> {
          try {
            computeIfAbsentResult.set(localCache.asMap().computeIfAbsent(key2, k -> "unused"));
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            compute2Done.countDown();
          }
        });
    compute2Thread.start();
    awaitSegmentLocked(segment);

    allowLoad2Return.countDown();
    assertThat(compute2Done.await(5, SECONDS)).isTrue();
    assertThat(load2Done.await(5, SECONDS)).isTrue();

    assertThat(workerError.get()).isNull();
    assertThat(computeIfAbsentResult.get()).isEqualTo("v2");
    assertThat(localCache.getIfPresent(key2)).isEqualTo("v2");
    assertThat(localCache.size()).isEqualTo(2);
    assertSegmentTotalWeight(segment, 2);
    assertSegmentConsistent(localCache);
    assertThat(notifications).isEmpty();
    assertThat(localCache.stats().loadSuccessCount()).isEqualTo(3);
  }

  public void testComputeUpdatingAndThrowingDuringSucceedingRefresh() throws Exception {
    Queue<RemovalNotification<String, String>> notifications = new ConcurrentLinkedQueue<>();
    AtomicReference<SettableFuture<String>> nextReloadFuture = new AtomicReference<>();
    LoadingCache<String, String> loadingCache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumSize(10)
            .recordStats()
            .removalListener(notifications::add)
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String k) {
                    return "initial";
                  }

                  @Override
                  public ListenableFuture<String> reload(String k, String oldValue) {
                    return nextReloadFuture.get();
                  }
                });
    Segment<String, String> segment = singleSegment(loadingCache);

    // Case 1: compute replaces the refreshed value.
    loadingCache.put("k1", "v0");
    SettableFuture<String> reload1 = SettableFuture.create();
    nextReloadFuture.set(reload1);
    loadingCache.refresh("k1");

    AtomicReference<String> observedOld = new AtomicReference<>();
    AtomicReference<String> computeResult = new AtomicReference<>();
    AtomicReference<Throwable> workerError = new AtomicReference<>();
    CountDownLatch compute1Done = new CountDownLatch(1);
    new Thread(() -> {
          try {
            computeResult.set(
                loadingCache
                    .asMap()
                    .compute(
                        "k1",
                        (k, old) -> {
                          observedOld.set(old);
                          return "v2";
                        }));
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            compute1Done.countDown();
          }
        })
        .start();
    awaitSegmentLocked(segment);
    reload1.set("v1");
    assertThat(compute1Done.await(5, SECONDS)).isTrue();
    assertThat(workerError.get()).isNull();
    assertThat(observedOld.get()).isEqualTo("v1");
    assertThat(computeResult.get()).isEqualTo("v2");
    assertThat(loadingCache.getIfPresent("k1")).isEqualTo("v2");
    assertSegmentConsistent(loadingCache);
    assertThat(loadingCache.stats().loadSuccessCount()).isEqualTo(2);
    List<Map.Entry<String, RemovalCause>> received = new ArrayList<>();
    for (RemovalNotification<String, String> n : notifications) {
      received.add(immutableEntry(n.getValue(), n.getCause()));
    }
    assertThat(received)
        .containsExactly(
            immutableEntry("v0", RemovalCause.REPLACED),
            immutableEntry("v1", RemovalCause.REPLACED));

    // Case 2: compute throws during a succeeding refresh; superseded is NOT set, so refresh stores.
    notifications.clear();
    SettableFuture<String> reload2 = SettableFuture.create();
    nextReloadFuture.set(reload2);
    loadingCache.refresh("k1");

    AtomicReference<Throwable> expectedThrow = new AtomicReference<>();
    CountDownLatch compute2Done = new CountDownLatch(1);
    new Thread(() -> {
          try {
            loadingCache
                .asMap()
                .compute(
                    "k1",
                    (k, old) -> {
                      throw new IllegalStateException("boom");
                    });
          } catch (Throwable t) {
            expectedThrow.set(t);
          } finally {
            compute2Done.countDown();
          }
        })
        .start();
    awaitSegmentLocked(segment);
    reload2.set("v3");
    assertThat(compute2Done.await(5, SECONDS)).isTrue();
    assertThat(expectedThrow.get()).isInstanceOf(IllegalStateException.class);
    assertThat(loadingCache.getIfPresent("k1")).isEqualTo("v3");
    assertSegmentConsistent(loadingCache);
  }

  public void testComputeReentrantPutIfAbsentTriggeringExpandWithoutModCount() {
    Cache<String, String> localCache =
        CacheBuilder.newBuilder().concurrencyLevel(1).initialCapacity(4).maximumSize(10).build();
    LocalCache<String, String> backingMap =
        ((LocalManualCache<String, String>) localCache).localCache;
    Segment<String, String> segment = singleSegment(localCache);

    int initialLen = segment.table.length();
    int initialMask = initialLen - 1;
    int expandedMask = (initialLen << 1) - 1;

    // Find two keys that collide in the initial table but split on expand(), so putting tailKey
    // first and targetKey second forces expand() to clone targetKey via copyEntry().
    String tailKey = "k0";
    int tailHash = backingMap.hash(tailKey);
    String targetKey = null;
    for (int i = 1; i < 10_000; i++) {
      String candidate = "k" + i;
      int h = backingMap.hash(candidate);
      if ((h & initialMask) == (tailHash & initialMask)
          && (h & expandedMask) != (tailHash & expandedMask)) {
        targetKey = candidate;
        break;
      }
    }
    assertThat(targetKey).isNotNull();

    localCache.put(tailKey, "tail");
    localCache.put(targetKey, "target");
    // Fill up to segment.threshold so the next putIfAbsent triggers expand() without bumping
    // modCount when tailKey is already present.
    int filler = 0;
    while (segment.count < segment.threshold) {
      localCache.put("filler-" + filler++, "f");
    }
    int tableLenBefore = segment.table.length();

    // Update targetKey while function triggers a no-modCount expand() via putIfAbsent(tailKey).
    String updated =
        localCache
            .asMap()
            .compute(
                targetKey,
                (k, old) -> {
                  assertThat(localCache.asMap().putIfAbsent(tailKey, "ignored")).isEqualTo("tail");
                  return "updated";
                });
    assertThat(segment.table.length()).isGreaterThan(tableLenBefore);
    assertThat(updated).isEqualTo("updated");
    assertThat(localCache.getIfPresent(targetKey)).isEqualTo("updated");
    assertSegmentConsistent(localCache);

    // Repeat the same no-modCount expand() scenario with compute returning null (removal).
    int len2 = segment.table.length();
    int mask2 = len2 - 1;
    int expandedMask2 = (len2 << 1) - 1;
    String tailKey2 = "r0";
    int tailHash2 = backingMap.hash(tailKey2);
    String targetKey2 = null;
    for (int i = 1; i < 10_000; i++) {
      String candidate = "r" + i;
      int h = backingMap.hash(candidate);
      if ((h & mask2) == (tailHash2 & mask2)
          && (h & expandedMask2) != (tailHash2 & expandedMask2)) {
        targetKey2 = candidate;
        break;
      }
    }
    assertThat(targetKey2).isNotNull();
    localCache.put(tailKey2, "tail2");
    localCache.put(targetKey2, "target2");
    while (segment.count < segment.threshold) {
      localCache.put("filler-" + filler++, "f");
    }
    int tableLenBefore2 = segment.table.length();

    String removed =
        localCache
            .asMap()
            .compute(
                targetKey2,
                (k, old) -> {
                  assertThat(localCache.asMap().putIfAbsent(tailKey2, "ignored"))
                      .isEqualTo("tail2");
                  return null;
                });
    assertThat(segment.table.length()).isGreaterThan(tableLenBefore2);
    assertThat(removed).isNull();
    assertThat(localCache.getIfPresent(targetKey2)).isNull();
    assertSegmentConsistent(localCache);
  }

  public void testComputeOnMissedExpiredActiveRefreshEntry() throws Exception {
    FakeTicker ticker = new FakeTicker();
    Queue<RemovalNotification<String, String>> notifications = new ConcurrentLinkedQueue<>();
    AtomicReference<SettableFuture<String>> nextReloadFuture = new AtomicReference<>();
    LoadingCache<String, String> loadingCache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(10)
            .weigher((String k, String v) -> 3)
            .expireAfterAccess(Duration.ofNanos(2))
            .ticker(ticker)
            .removalListener(notifications::add)
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String k) {
                    return "initial";
                  }

                  @Override
                  public ListenableFuture<String> reload(String k, String oldValue) {
                    return nextReloadFuture.get();
                  }
                });
    LocalCache<String, String> backingMap =
        ((LocalManualCache<String, String>) loadingCache).localCache;
    Segment<String, String> segment = singleSegment(loadingCache);

    ticker.advance(1, NANOSECONDS);
    loadingCache.put("k2", "v2"); // head of accessQueue at t=1
    loadingCache.put("k1", "v1"); // behind k2 at t=1

    // Case 1: k1 expires (missed by preWriteCleanup) while refresh is active, and reload fails.
    SettableFuture<String> failReload = SettableFuture.create();
    nextReloadFuture.set(failReload);
    loadingCache.refresh("k1");
    backingMap.getEntry("k1").setAccessTime(0);
    ticker.advance(1, NANOSECONDS); // now = 2; k1 expired, k2 live

    AtomicReference<String> observedOld = new AtomicReference<>("unset");
    AtomicReference<Throwable> workerError = new AtomicReference<>();
    CountDownLatch compute1Done = new CountDownLatch(1);
    new Thread(() -> {
          try {
            loadingCache
                .asMap()
                .compute(
                    "k1",
                    (k, old) -> {
                      observedOld.set(old);
                      return null;
                    });
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            compute1Done.countDown();
          }
        })
        .start();
    awaitSegmentLocked(segment);
    failReload.setException(new IOException("reload failed"));
    assertThat(compute1Done.await(5, SECONDS)).isTrue();
    assertThat(workerError.get()).isNull();
    assertThat(observedOld.get()).isNull();
    assertThat(loadingCache.getIfPresent("k1")).isNull();
    assertSegmentTotalWeight(segment, 3);
    assertSegmentConsistent(loadingCache);
    assertThat(notifications).hasSize(1);
    assertThat(notifications.poll().getCause()).isEqualTo(RemovalCause.EXPIRED);

    // Case 2: k1 expires (missed by preWriteCleanup) while refresh is active, and reload succeeds.
    notifications.clear();
    loadingCache.put("k1", "v1");
    SettableFuture<String> succeedReload = SettableFuture.create();
    nextReloadFuture.set(succeedReload);
    loadingCache.refresh("k1");
    backingMap.getEntry("k1").setAccessTime(0);

    observedOld.set("unset");
    CountDownLatch compute2Done = new CountDownLatch(1);
    new Thread(() -> {
          try {
            loadingCache
                .asMap()
                .compute(
                    "k1",
                    (k, old) -> {
                      observedOld.set(old);
                      return "v1-computed";
                    });
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            compute2Done.countDown();
          }
        })
        .start();
    awaitSegmentLocked(segment);
    succeedReload.set("v1-reloaded");
    assertThat(compute2Done.await(5, SECONDS)).isTrue();
    assertThat(workerError.get()).isNull();
    assertThat(observedOld.get()).isEqualTo("v1-reloaded");
    assertThat(loadingCache.getIfPresent("k1")).isEqualTo("v1-computed");
    assertSegmentTotalWeight(segment, 6);
    assertSegmentConsistent(loadingCache);
    List<Map.Entry<String, RemovalCause>> received = new ArrayList<>();
    for (RemovalNotification<String, String> n : notifications) {
      received.add(immutableEntry(n.getValue(), n.getCause()));
    }
    assertThat(received)
        .containsExactly(
            immutableEntry("v1", RemovalCause.EXPIRED),
            immutableEntry("v1-reloaded", RemovalCause.REPLACED));
  }

  public void testComputeThrowingLeavesEntryInQueuesAndEvictable() {
    FakeTicker ticker = new FakeTicker();
    Cache<String, String> localCache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumSize(2)
            .expireAfterWrite(Duration.ofSeconds(10))
            .expireAfterAccess(Duration.ofSeconds(10))
            .ticker(ticker)
            .build();
    ConcurrentMap<String, String> map = localCache.asMap();
    BiFunction<String, String, String> throwingFunction =
        (k, v) -> {
          throw new IllegalStateException("boom");
        };
    localCache.put("k1", "v1");

    assertThrows(IllegalStateException.class, () -> map.compute("k1", throwingFunction));

    assertThat(localCache.getIfPresent("k1")).isEqualTo("v1");
    assertSegmentConsistent(localCache);

    // Eviction must still find and evict k1 without throwing AssertionError.
    localCache.put("k2", "v2");
    localCache.put("k3", "v3");
    assertThat(localCache.size()).isEqualTo(2);
    assertThat(localCache.getIfPresent("k1")).isNull();
    assertSegmentConsistent(localCache);

    // Expiration must also still expire entries after a throwing compute.
    assertThrows(IllegalStateException.class, () -> map.compute("k2", throwingFunction));
    assertSegmentConsistent(localCache);
    ticker.advance(11, SECONDS);
    localCache.cleanUp();
    CacheTesting.checkEmpty(localCache);
    assertSegmentConsistent(localCache);
  }

  public void testComputeOnMissedExpiredEntryTreatsAsAbsentAndPreservesWeight() {
    FakeTicker ticker = new FakeTicker();
    List<RemovalNotification<String, String>> notifications = new ArrayList<>();
    Cache<String, String> localCache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(10)
            .weigher((String k, String v) -> 3)
            .expireAfterAccess(Duration.ofNanos(2))
            .ticker(ticker)
            .removalListener(notifications::add)
            .build();
    LocalCache<String, String> backingMap =
        ((LocalManualCache<String, String>) localCache).localCache;
    Segment<String, String> segment = singleSegment(localCache);

    // Case 1: compute replaces a missed expired entry with a new value.
    ticker.advance(1, NANOSECONDS);
    localCache.put("k2", "v2"); // accessTime = 1 (head of accessQueue)
    localCache.put("k1", "v1"); // accessTime = 1 (behind k2 in accessQueue)
    // Simulate out-of-order accessTime where k1 is already expired at t=2 while head k2 is not.
    backingMap.getEntry("k1").setAccessTime(0);
    ticker.advance(1, NANOSECONDS); // now = 2; k1 expired (2 - 0 >= 2), k2 live (2 - 1 < 2)

    AtomicReference<String> observedOld = new AtomicReference<>("unset");
    String replaced =
        localCache
            .asMap()
            .compute(
                "k1",
                (k, old) -> {
                  observedOld.set(old);
                  return "v1-new";
                });
    assertThat(observedOld.get()).isNull();
    assertThat(replaced).isEqualTo("v1-new");
    assertThat(notifications).hasSize(1);
    assertThat(notifications.get(0).getKey()).isEqualTo("k1");
    assertThat(notifications.get(0).getValue()).isEqualTo("v1");
    assertThat(notifications.get(0).getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertSegmentTotalWeight(segment, 6);
    assertSegmentConsistent(localCache);

    // Case 2: compute returns null for a missed expired entry.
    notifications.clear();
    backingMap.getEntry("k1").setAccessTime(0);
    observedOld.set("unset");
    String removed =
        localCache
            .asMap()
            .compute(
                "k1",
                (k, old) -> {
                  observedOld.set(old);
                  return null;
                });
    assertThat(observedOld.get()).isNull();
    assertThat(removed).isNull();
    assertThat(notifications).hasSize(1);
    assertThat(notifications.get(0).getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertSegmentTotalWeight(segment, 3);
    assertSegmentConsistent(localCache);

    // Case 3: compute throws on a missed expired entry; expired entry is still cleanly purged.
    notifications.clear();
    localCache.put("k1", "v1");
    backingMap.getEntry("k1").setAccessTime(0);
    observedOld.set("unset");
    ConcurrentMap<String, String> map = localCache.asMap();
    BiFunction<String, String, String> throwingFunction =
        (k, old) -> {
          observedOld.set(old);
          throw new IllegalStateException("boom");
        };
    assertThrows(IllegalStateException.class, () -> map.compute("k1", throwingFunction));
    assertThat(observedOld.get()).isNull();
    assertThat(notifications).hasSize(1);
    assertThat(notifications.get(0).getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertSegmentTotalWeight(segment, 3);
    assertSegmentConsistent(localCache);
  }

  public void testConcurrentGetWaiterUnblocksAfterComputeSupersedesLoad() throws Exception {
    Cache<String, String> localCache = CacheBuilder.newBuilder().concurrencyLevel(1).build();
    verifyConcurrentGetWaiterAfterComputeSupersedesLoad(localCache, "k1", "v1", "v2");
    verifyConcurrentGetWaiterAfterComputeSupersedesLoad(localCache, "k2", "v1", null);
    assertThat(localCache.asMap()).containsExactly("k1", "v2");
    assertSegmentConsistent(localCache);
  }

  private static void verifyConcurrentGetWaiterAfterComputeSupersedesLoad(
      Cache<String, String> localCache, String k, String loadedValue, String computedValue)
      throws Exception {
    Segment<String, String> segment = singleSegment(localCache);
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadReturn = new CountDownLatch(1);
    AtomicReference<Throwable> workerError = new AtomicReference<>();

    Thread loadThread =
        new Thread(() -> {
          try {
            assertThat(
                    localCache.get(
                        k,
                        () -> {
                          loadStarted.countDown();
                          allowLoadReturn.await();
                          return loadedValue;
                        }))
                .isEqualTo(loadedValue);
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          }
        });

    AtomicBoolean waiterRanLoader = new AtomicBoolean();
    AtomicReference<String> waiterValue = new AtomicReference<>();
    AtomicReference<String> waiterIfPresent = new AtomicReference<>("unset");
    CountDownLatch waiterDone = new CountDownLatch(1);
    Thread waiterThread =
        new Thread(() -> {
          try {
            waiterValue.set(
                localCache.get(
                    k,
                    () -> {
                      waiterRanLoader.set(true);
                      return "unexpected";
                    }));
            waiterIfPresent.set(localCache.getIfPresent(k));
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            waiterDone.countDown();
          }
        });

    AtomicReference<String> computeResult = new AtomicReference<>("unset");
    CountDownLatch computeDone = new CountDownLatch(1);
    Thread computeThread =
        new Thread(() -> {
          try {
            computeResult.set(localCache.asMap().compute(k, (ignored, old) -> computedValue));
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            computeDone.countDown();
          }
        });

    try {
      loadThread.start();
      assertThat(loadStarted.await(5, SECONDS)).isTrue();

      waiterThread.start();
      awaitWaiting(waiterThread);

      computeThread.start();
      awaitSegmentLocked(segment);

      allowLoadReturn.countDown();
      assertThat(computeDone.await(5, SECONDS)).isTrue();
      assertThat(waiterDone.await(5, SECONDS)).isTrue();
      loadThread.join(5000);
    } finally {
      allowLoadReturn.countDown();
      loadThread.join(5000);
      waiterThread.join(5000);
      computeThread.join(5000);
    }

    assertThat(workerError.get()).isNull();
    assertThat(waiterRanLoader.get()).isFalse();
    assertThat(waiterValue.get()).isEqualTo(loadedValue);
    assertThat(waiterIfPresent.get()).isEqualTo(computedValue);
    assertThat(computeResult.get()).isEqualTo(computedValue);
    assertThat(localCache.getIfPresent(k)).isEqualTo(computedValue);
  }

  public void testComputeReadingConcurrentlyLoadingKeyInSameSegmentDoesNotDeadlock()
      throws Exception {
    Cache<String, String> localCache = CacheBuilder.newBuilder().concurrencyLevel(1).build();

    // Case 1: succeeding concurrent load read by compute on another key in the same segment.
    CountDownLatch k2LoadStarted = new CountDownLatch(1);
    CountDownLatch allowK2LoadReturn = new CountDownLatch(1);
    AtomicReference<Throwable> workerError = new AtomicReference<>();
    CountDownLatch k2Done = new CountDownLatch(1);
    Thread loadK2Thread =
        new Thread(() -> {
          try {
            assertThat(
                    localCache.get(
                        "k2",
                        () -> {
                          k2LoadStarted.countDown();
                          allowK2LoadReturn.await();
                          return "v2";
                        }))
                .isEqualTo("v2");
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            k2Done.countDown();
          }
        });

    CountDownLatch inCompute1 = new CountDownLatch(1);
    AtomicReference<String> compute1Result = new AtomicReference<>();
    CountDownLatch compute1Done = new CountDownLatch(1);
    Thread compute1Thread =
        new Thread(() -> {
          try {
            compute1Result.set(
                localCache
                    .asMap()
                    .compute(
                        "k1",
                        (k, v) -> {
                          inCompute1.countDown();
                          try {
                            return localCache.get("k2", () -> "unexpected");
                          } catch (ExecutionException e) {
                            throw new RuntimeException(e);
                          }
                        }));
          } catch (Throwable t) {
            workerError.compareAndSet(null, t);
          } finally {
            compute1Done.countDown();
          }
        });

    // Case 2: failing concurrent load read by compute on another key in the same segment.
    CountDownLatch k3LoadStarted = new CountDownLatch(1);
    CountDownLatch allowK3LoadFail = new CountDownLatch(1);
    AtomicReference<Throwable> k3Error = new AtomicReference<>();
    CountDownLatch k3Done = new CountDownLatch(1);
    Thread loadK3Thread =
        new Thread(() -> {
          try {
            localCache.get(
                "k3",
                () -> {
                  k3LoadStarted.countDown();
                  allowK3LoadFail.await();
                  throw new IllegalStateException("k3 boom");
                });
          } catch (Throwable t) {
            k3Error.set(t);
          } finally {
            k3Done.countDown();
          }
        });

    CountDownLatch inCompute2 = new CountDownLatch(1);
    AtomicReference<Throwable> compute2Error = new AtomicReference<>();
    CountDownLatch compute2Done = new CountDownLatch(1);
    Thread compute2Thread =
        new Thread(() -> {
          try {
            localCache
                .asMap()
                .compute(
                    "k4",
                    (k, v) -> {
                      inCompute2.countDown();
                      try {
                        return localCache.get("k3", () -> "unexpected");
                      } catch (ExecutionException e) {
                        throw new UncheckedExecutionException(e.getCause());
                      }
                    });
          } catch (Throwable t) {
            compute2Error.set(t);
          } finally {
            compute2Done.countDown();
          }
        });

    try {
      loadK2Thread.start();
      assertThat(k2LoadStarted.await(5, SECONDS)).isTrue();
      compute1Thread.start();
      assertThat(inCompute1.await(5, SECONDS)).isTrue();
      awaitWaiting(compute1Thread);
      allowK2LoadReturn.countDown();
      assertThat(compute1Done.await(5, SECONDS)).isTrue();
      assertThat(k2Done.await(5, SECONDS)).isTrue();

      loadK3Thread.start();
      assertThat(k3LoadStarted.await(5, SECONDS)).isTrue();
      compute2Thread.start();
      assertThat(inCompute2.await(5, SECONDS)).isTrue();
      awaitWaiting(compute2Thread);
      allowK3LoadFail.countDown();
      assertThat(compute2Done.await(5, SECONDS)).isTrue();
      assertThat(k3Done.await(5, SECONDS)).isTrue();
    } finally {
      allowK2LoadReturn.countDown();
      allowK3LoadFail.countDown();
      loadK2Thread.join(5000);
      compute1Thread.join(5000);
      loadK3Thread.join(5000);
      compute2Thread.join(5000);
    }

    assertThat(workerError.get()).isNull();
    assertThat(compute1Result.get()).isEqualTo("v2");
    assertThat(k3Error.get()).isInstanceOf(UncheckedExecutionException.class);
    assertThat(k3Error.get()).hasCauseThat().isInstanceOf(IllegalStateException.class);
    assertThat(compute2Error.get()).isInstanceOf(UncheckedExecutionException.class);
    assertThat(compute2Error.get()).hasCauseThat().isInstanceOf(IllegalStateException.class);
    assertThat(localCache.asMap()).containsExactly("k1", "v2", "k2", "v2");
    assertSegmentConsistent(localCache);
  }

  public void testCompute_liveReplacement_weigherThrows_preservesStateAndWeight() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> localCache =
        createWeightedCache(throwingOrWeightedWeigher("bad", 5), listener);
    Segment<String, String> segment = singleSegment(localCache);

    localCache.put("k", "v1");
    int modCountBefore = segment.modCount;
    long loadSuccessBefore = localCache.stats().loadSuccessCount();

    ConcurrentMap<String, String> map = localCache.asMap();
    IllegalArgumentException thrown =
        assertThrows(IllegalArgumentException.class, () -> map.compute("k", (k, old) -> "bad"));
    assertThat(thrown).hasMessageThat().isEqualTo("weigh failed");

    assertThat(localCache.getIfPresent("k")).isEqualTo("v1");
    assertThat(segment.count).isEqualTo(1);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    assertThat(localCache.stats().loadSuccessCount()).isEqualTo(loadSuccessBefore);
    assertSegmentTotalWeight(segment, 5);
    assertThat(listener).isEmpty();
    assertSegmentConsistent(localCache);
    CacheTesting.checkValidState(localCache);
  }

  public void testCompute_liveReplacement_negativeWeight_preservesStateAndWeight() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> localCache =
        createWeightedCache(negativeOrWeightedWeigher("neg", 5), listener);
    Segment<String, String> segment = singleSegment(localCache);

    localCache.put("k", "v1");
    int modCountBefore = segment.modCount;
    long loadSuccessBefore = localCache.stats().loadSuccessCount();

    ConcurrentMap<String, String> map = localCache.asMap();
    IllegalStateException thrown =
        assertThrows(IllegalStateException.class, () -> map.compute("k", (k, old) -> "neg"));
    assertThat(thrown).hasMessageThat().contains("non-negative");

    assertThat(localCache.getIfPresent("k")).isEqualTo("v1");
    assertThat(segment.count).isEqualTo(1);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    assertThat(localCache.stats().loadSuccessCount()).isEqualTo(loadSuccessBefore);
    assertSegmentTotalWeight(segment, 5);
    assertThat(listener).isEmpty();
    assertSegmentConsistent(localCache);
    CacheTesting.checkValidState(localCache);
  }

  public void testComputeIfPresent_liveReplacement_weigherThrows_preservesStateAndWeight() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> localCache =
        createWeightedCache(throwingOrWeightedWeigher("bad", 5), listener);
    Segment<String, String> segment = singleSegment(localCache);

    localCache.put("k", "v1");
    int modCountBefore = segment.modCount;
    long loadSuccessBefore = localCache.stats().loadSuccessCount();

    ConcurrentMap<String, String> map = localCache.asMap();
    IllegalArgumentException thrown =
        assertThrows(
            IllegalArgumentException.class, () -> map.computeIfPresent("k", (k, old) -> "bad"));
    assertThat(thrown).hasMessageThat().isEqualTo("weigh failed");

    assertThat(localCache.getIfPresent("k")).isEqualTo("v1");
    assertThat(segment.count).isEqualTo(1);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    assertThat(localCache.stats().loadSuccessCount()).isEqualTo(loadSuccessBefore);
    assertSegmentTotalWeight(segment, 5);
    assertThat(listener).isEmpty();
    assertSegmentConsistent(localCache);
    CacheTesting.checkValidState(localCache);
  }

  public void testMerge_liveReplacement_weigherThrows_preservesStateAndWeight() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> localCache =
        createWeightedCache(throwingOrWeightedWeigher("bad", 5), listener);
    Segment<String, String> segment = singleSegment(localCache);

    localCache.put("k", "v1");
    int modCountBefore = segment.modCount;
    long loadSuccessBefore = localCache.stats().loadSuccessCount();

    ConcurrentMap<String, String> map = localCache.asMap();
    IllegalArgumentException thrown =
        assertThrows(
            IllegalArgumentException.class, () -> map.merge("k", "v2", (oldVal, newVal) -> "bad"));
    assertThat(thrown).hasMessageThat().isEqualTo("weigh failed");

    assertThat(localCache.getIfPresent("k")).isEqualTo("v1");
    assertThat(segment.count).isEqualTo(1);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    assertThat(localCache.stats().loadSuccessCount()).isEqualTo(loadSuccessBefore);
    assertSegmentTotalWeight(segment, 5);
    assertThat(listener).isEmpty();
    assertSegmentConsistent(localCache);
    CacheTesting.checkValidState(localCache);
  }

  public void testCompute_absentKey_weigherThrows_leavesCacheEmpty() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> localCache =
        createWeightedCache(throwingOrWeightedWeigher("bad", 5), listener);
    Segment<String, String> segment = singleSegment(localCache);
    int modCountBefore = segment.modCount;

    ConcurrentMap<String, String> map = localCache.asMap();
    IllegalArgumentException thrown =
        assertThrows(IllegalArgumentException.class, () -> map.compute("k", (k, old) -> "bad"));
    assertThat(thrown).hasMessageThat().isEqualTo("weigh failed");

    assertThat(localCache.getIfPresent("k")).isNull();
    assertThat(segment.count).isEqualTo(0);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    assertThat(localCache.stats().loadSuccessCount()).isEqualTo(0);
    assertSegmentTotalWeight(segment, 0);
    assertThat(listener).isEmpty();
    assertSegmentConsistent(localCache);
    CacheTesting.checkValidState(localCache);
  }

  public void testCompute_absentKey_negativeWeight_leavesCacheEmpty() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> localCache =
        createWeightedCache(negativeOrWeightedWeigher("neg", 5), listener);
    Segment<String, String> segment = singleSegment(localCache);
    int modCountBefore = segment.modCount;

    ConcurrentMap<String, String> map = localCache.asMap();
    IllegalStateException thrown =
        assertThrows(IllegalStateException.class, () -> map.compute("k", (k, old) -> "neg"));
    assertThat(thrown).hasMessageThat().contains("non-negative");

    assertThat(localCache.getIfPresent("k")).isNull();
    assertThat(segment.count).isEqualTo(0);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    assertThat(localCache.stats().loadSuccessCount()).isEqualTo(0);
    assertSegmentTotalWeight(segment, 0);
    assertThat(listener).isEmpty();
    assertSegmentConsistent(localCache);
    CacheTesting.checkValidState(localCache);
  }

  public void testCompute_absentKeyAtExpandThreshold_weigherThrows_doesNotExpandOrMutate() {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> localCache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .initialCapacity(4)
            .maximumWeight(100)
            .recordStats()
            .weigher(throwingOrWeightedWeigher("bad", 2))
            .removalListener(listener)
            .build();
    Segment<String, String> segment = singleSegment(localCache);

    int filler = 0;
    while (segment.count < segment.threshold) {
      localCache.put("filler-" + filler++, "v");
    }
    int tableLenBefore = segment.table.length();
    int modCountBefore = segment.modCount;
    long expectedWeight = 2L * filler;

    ConcurrentMap<String, String> map = localCache.asMap();
    IllegalArgumentException thrown =
        assertThrows(
            IllegalArgumentException.class, () -> map.compute("trigger-expand", (k, old) -> "bad"));
    assertThat(thrown).hasMessageThat().isEqualTo("weigh failed");

    assertThat(segment.table.length()).isEqualTo(tableLenBefore);
    assertThat(segment.count).isEqualTo(filler);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    assertThat(localCache.stats().loadSuccessCount()).isEqualTo(0);
    assertSegmentTotalWeight(segment, expectedWeight);
    assertThat(listener).isEmpty();
    assertSegmentConsistent(localCache);
    CacheTesting.checkValidState(localCache);
  }

  public void testCompute_unchangedIdentityValue_doesNotInvokeWeigher() {
    AtomicInteger weighCalls = new AtomicInteger();
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> localCache =
        createWeightedCache(countingWeigher(weighCalls, 5), listener);
    Segment<String, String> segment = singleSegment(localCache);

    localCache.put("k", "v1");
    weighCalls.set(0);
    int modCountBefore = segment.modCount;

    assertThat(localCache.asMap().compute("k", (k, old) -> old)).isEqualTo("v1");
    assertThat(weighCalls.get()).isEqualTo(0);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    assertSegmentTotalWeight(segment, 5);
    assertThat(listener).isEmpty();
    assertSegmentConsistent(localCache);
  }

  public void testComputeIfAbsent_liveEntryHit_doesNotInvokeWeigher() {
    AtomicInteger weighCalls = new AtomicInteger();
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> localCache =
        createWeightedCache(countingWeigher(weighCalls, 5), listener);
    Segment<String, String> segment = singleSegment(localCache);

    localCache.put("k", "v1");
    weighCalls.set(0);
    int modCountBefore = segment.modCount;

    assertThat(localCache.asMap().computeIfAbsent("k", k -> "v2")).isEqualTo("v1");
    assertThat(weighCalls.get()).isEqualTo(0);
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    assertSegmentTotalWeight(segment, 5);
    assertThat(listener).isEmpty();
    assertSegmentConsistent(localCache);
  }

  public void testCompute_returningNullRemovesEntry_doesNotInvokeWeigher() {
    AtomicInteger weighCalls = new AtomicInteger();
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> localCache =
        createWeightedCache(countingWeigher(weighCalls, 5), listener);
    Segment<String, String> segment = singleSegment(localCache);

    localCache.put("k", "v1");
    weighCalls.set(0);

    assertThat(localCache.asMap().compute("k", (k, old) -> null)).isNull();
    assertThat(weighCalls.get()).isEqualTo(0);
    assertSegmentTotalWeight(segment, 0);
    RemovalNotification<String, String> removed = listener.poll();
    assertThat(removed.getKey()).isEqualTo("k");
    assertThat(removed.getValue()).isEqualTo("v1");
    assertThat(removed.getCause()).isEqualTo(RemovalCause.EXPLICIT);
    assertThat(listener).isEmpty();
    assertSegmentConsistent(localCache);
  }

  public void
      testCompute_duringInitialLoadSucceeds_weigherThrowsForComputed_loaderStoresAndWaiterUnblocks()
          throws Exception {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> localCache =
        createWeightedCache(throwingOrWeightedWeigher("bad", 4), listener);
    Segment<String, String> segment = singleSegment(localCache);

    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadReturn = new CountDownLatch(1);
    AsyncCall<String> loadCall =
        AsyncCall.create(
            "load",
            () ->
                localCache.get(
                    "k",
                    () -> {
                      loadStarted.countDown();
                      allowLoadReturn.await();
                      return "v1";
                    }));
    AsyncCall<String> waiterCall =
        AsyncCall.create("waiter", () -> localCache.get("k", () -> "unexpected"));
    AsyncCall<String> computeCall =
        AsyncCall.create("compute", () -> localCache.asMap().compute("k", (k, old) -> "bad"));

    try {
      loadCall.start();
      assertWithMessage("timed out waiting for load to start")
          .that(loadStarted.await(5, SECONDS))
          .isTrue();

      waiterCall.start();
      awaitWaiting(waiterCall.thread);

      computeCall.start();
      awaitSegmentLocked(segment);

      allowLoadReturn.countDown();
      computeCall.awaitDone();
      loadCall.awaitDone();
      waiterCall.awaitDone();
    } finally {
      allowLoadReturn.countDown();
      loadCall.joinUninterruptibly();
      waiterCall.joinUninterruptibly();
      computeCall.joinUninterruptibly();
    }

    assertThat(loadCall.error.get()).isNull();
    assertThat(waiterCall.error.get()).isNull();
    assertThat(computeCall.error.get()).isInstanceOf(IllegalArgumentException.class);
    assertThat(computeCall.error.get()).hasMessageThat().isEqualTo("weigh failed");
    assertThat(loadCall.result.get()).isEqualTo("v1");
    assertThat(waiterCall.result.get()).isEqualTo("v1");
    assertThat(localCache.getIfPresent("k")).isEqualTo("v1");
    assertThat(listener).isEmpty();
    assertSegmentTotalWeight(segment, 4);
    assertSegmentConsistent(localCache);
    CacheTesting.checkValidState(localCache);
  }

  public void
      testCompute_duringInitialLoadSucceeds_negativeWeightForComputed_loaderStoresAndWaiterUnblocks()
          throws Exception {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> localCache =
        createWeightedCache(negativeOrWeightedWeigher("neg", 4), listener);
    Segment<String, String> segment = singleSegment(localCache);

    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadReturn = new CountDownLatch(1);
    AsyncCall<String> loadCall =
        AsyncCall.create(
            "load",
            () ->
                localCache.get(
                    "k",
                    () -> {
                      loadStarted.countDown();
                      allowLoadReturn.await();
                      return "v1";
                    }));
    AsyncCall<String> waiterCall =
        AsyncCall.create("waiter", () -> localCache.get("k", () -> "unexpected"));
    AsyncCall<String> computeCall =
        AsyncCall.create("compute", () -> localCache.asMap().compute("k", (k, old) -> "neg"));

    try {
      loadCall.start();
      assertWithMessage("timed out waiting for load to start")
          .that(loadStarted.await(5, SECONDS))
          .isTrue();

      waiterCall.start();
      awaitWaiting(waiterCall.thread);

      computeCall.start();
      awaitSegmentLocked(segment);

      allowLoadReturn.countDown();
      computeCall.awaitDone();
      loadCall.awaitDone();
      waiterCall.awaitDone();
    } finally {
      allowLoadReturn.countDown();
      loadCall.joinUninterruptibly();
      waiterCall.joinUninterruptibly();
      computeCall.joinUninterruptibly();
    }

    assertThat(loadCall.error.get()).isNull();
    assertThat(waiterCall.error.get()).isNull();
    assertThat(computeCall.error.get()).isInstanceOf(IllegalStateException.class);
    assertThat(computeCall.error.get()).hasMessageThat().contains("non-negative");
    assertThat(loadCall.result.get()).isEqualTo("v1");
    assertThat(waiterCall.result.get()).isEqualTo("v1");
    assertThat(localCache.getIfPresent("k")).isEqualTo("v1");
    assertThat(listener).isEmpty();
    assertSegmentTotalWeight(segment, 4);
    assertSegmentConsistent(localCache);
    CacheTesting.checkValidState(localCache);
  }

  public void
      testCompute_duringInitialLoadSucceeds_weigherThrowsForBoth_loaderCleansUpAndWaiterFails()
          throws Exception {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> localCache =
        createWeightedCache(
            (String k, String v) -> {
              throw new IllegalArgumentException("weigh failed for " + v);
            },
            listener);
    Segment<String, String> segment = singleSegment(localCache);
    int modCountBefore = segment.modCount;

    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadReturn = new CountDownLatch(1);
    AsyncCall<String> loadCall =
        AsyncCall.create(
            "load",
            () ->
                localCache.get(
                    "k",
                    () -> {
                      loadStarted.countDown();
                      allowLoadReturn.await();
                      return "v1";
                    }));
    AsyncCall<String> waiterCall =
        AsyncCall.create("waiter", () -> localCache.get("k", () -> "unexpected"));
    AsyncCall<String> computeCall =
        AsyncCall.create("compute", () -> localCache.asMap().compute("k", (k, old) -> "v2"));

    try {
      loadCall.start();
      assertWithMessage("timed out waiting for load to start")
          .that(loadStarted.await(5, SECONDS))
          .isTrue();

      waiterCall.start();
      awaitWaiting(waiterCall.thread);

      computeCall.start();
      awaitSegmentLocked(segment);

      allowLoadReturn.countDown();
      computeCall.awaitDone();
      loadCall.awaitDone();
      waiterCall.awaitDone();
    } finally {
      allowLoadReturn.countDown();
      loadCall.joinUninterruptibly();
      waiterCall.joinUninterruptibly();
      computeCall.joinUninterruptibly();
    }

    assertThat(computeCall.error.get()).isInstanceOf(IllegalArgumentException.class);
    assertThat(computeCall.error.get()).hasMessageThat().isEqualTo("weigh failed for v2");
    assertThat(loadCall.error.get()).isInstanceOf(IllegalArgumentException.class);
    assertThat(loadCall.error.get()).hasMessageThat().isEqualTo("weigh failed for v1");
    assertThat(waiterCall.error.get()).isInstanceOf(UncheckedExecutionException.class);
    assertThat(waiterCall.error.get()).hasCauseThat().isInstanceOf(IllegalArgumentException.class);
    assertThat(localCache.getIfPresent("k")).isNull();
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    assertThat(listener).isEmpty();
    assertSegmentTotalWeight(segment, 0);
    assertSegmentConsistent(localCache);
    CacheTesting.checkValidState(localCache);
  }

  public void testCompute_duringInitialLoadFails_weigherThrowsForComputed_loaderCleansUp()
      throws Exception {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> localCache =
        createWeightedCache(throwingOrWeightedWeigher("bad", 4), listener);
    Segment<String, String> segment = singleSegment(localCache);
    int modCountBefore = segment.modCount;

    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadFail = new CountDownLatch(1);
    AsyncCall<String> loadCall =
        AsyncCall.create(
            "load",
            () ->
                localCache.get(
                    "k",
                    () -> {
                      loadStarted.countDown();
                      allowLoadFail.await();
                      throw new IOException("load failed");
                    }));
    AsyncCall<String> waiterCall =
        AsyncCall.create("waiter", () -> localCache.get("k", () -> "unexpected"));
    AtomicReference<String> observedOld = new AtomicReference<>("unset");
    AsyncCall<String> computeCall =
        AsyncCall.create(
            "compute",
            () ->
                localCache
                    .asMap()
                    .compute(
                        "k",
                        (k, old) -> {
                          observedOld.set(old);
                          return "bad";
                        }));

    try {
      loadCall.start();
      assertWithMessage("timed out waiting for load to start")
          .that(loadStarted.await(5, SECONDS))
          .isTrue();

      waiterCall.start();
      awaitWaiting(waiterCall.thread);

      computeCall.start();
      awaitSegmentLocked(segment);

      allowLoadFail.countDown();
      computeCall.awaitDone();
      loadCall.awaitDone();
      waiterCall.awaitDone();
    } finally {
      allowLoadFail.countDown();
      loadCall.joinUninterruptibly();
      waiterCall.joinUninterruptibly();
      computeCall.joinUninterruptibly();
    }

    assertThat(observedOld.get()).isNull();
    assertThat(computeCall.error.get()).isInstanceOf(IllegalArgumentException.class);
    assertThat(computeCall.error.get()).hasMessageThat().isEqualTo("weigh failed");
    assertThat(loadCall.error.get()).isInstanceOf(ExecutionException.class);
    assertThat(loadCall.error.get()).hasCauseThat().isInstanceOf(IOException.class);
    assertThat(waiterCall.error.get()).isInstanceOf(ExecutionException.class);
    assertThat(waiterCall.error.get()).hasCauseThat().isInstanceOf(IOException.class);
    assertThat(localCache.getIfPresent("k")).isNull();
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    assertThat(listener).isEmpty();
    assertSegmentTotalWeight(segment, 0);
    assertSegmentConsistent(localCache);
    CacheTesting.checkValidState(localCache);
  }

  public void
      testCompute_duringActiveRefreshSucceeds_weigherThrowsForComputed_refreshStoresReloadedValue()
          throws Exception {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    SettableFuture<String> reloadFuture = SettableFuture.create();
    LoadingCache<String, String> loadingCache =
        createRefreshableWeightedCache(
            listener,
            reloadFuture,
            throwingOrMappedWeigher("bad", ImmutableMap.of("v0", 3, "v1", 7), 1));
    Segment<String, String> segment = singleSegment(loadingCache);

    loadingCache.put("k", "v0");
    loadingCache.refresh("k");

    AsyncCall<String> computeCall =
        AsyncCall.create("compute", () -> loadingCache.asMap().compute("k", (k, old) -> "bad"));
    try {
      computeCall.start();
      awaitSegmentLocked(segment);
      reloadFuture.set("v1");
      computeCall.awaitDone();
    } finally {
      reloadFuture.set("v1");
      computeCall.joinUninterruptibly();
    }

    assertThat(computeCall.error.get()).isInstanceOf(IllegalArgumentException.class);
    assertThat(computeCall.error.get()).hasMessageThat().isEqualTo("weigh failed");
    assertThat(loadingCache.getIfPresent("k")).isEqualTo("v1");
    assertSegmentTotalWeight(segment, 7);
    RemovalNotification<String, String> replaced = listener.poll();
    assertThat(replaced.getKey()).isEqualTo("k");
    assertThat(replaced.getValue()).isEqualTo("v0");
    assertThat(replaced.getCause()).isEqualTo(RemovalCause.REPLACED);
    assertThat(listener).isEmpty();
    assertSegmentConsistent(loadingCache);
    CacheTesting.checkValidState(loadingCache);
  }

  public void
      testCompute_duringActiveRefreshSucceeds_negativeWeightForComputed_refreshStoresReloadedValue()
          throws Exception {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    SettableFuture<String> reloadFuture = SettableFuture.create();
    LoadingCache<String, String> loadingCache =
        createRefreshableWeightedCache(
            listener,
            reloadFuture,
            (String k, String v) -> {
              if (v.equals("neg")) {
                return -1;
              } else if (v.equals("v0")) {
                return 3;
              } else if (v.equals("v1")) {
                return 7;
              } else {
                return 1;
              }
            });
    Segment<String, String> segment = singleSegment(loadingCache);

    loadingCache.put("k", "v0");
    loadingCache.refresh("k");

    AsyncCall<String> computeCall =
        AsyncCall.create("compute", () -> loadingCache.asMap().compute("k", (k, old) -> "neg"));
    try {
      computeCall.start();
      awaitSegmentLocked(segment);
      reloadFuture.set("v1");
      computeCall.awaitDone();
    } finally {
      reloadFuture.set("v1");
      computeCall.joinUninterruptibly();
    }

    assertThat(computeCall.error.get()).isInstanceOf(IllegalStateException.class);
    assertThat(computeCall.error.get()).hasMessageThat().contains("non-negative");
    assertThat(loadingCache.getIfPresent("k")).isEqualTo("v1");
    assertSegmentTotalWeight(segment, 7);
    RemovalNotification<String, String> replaced = listener.poll();
    assertThat(replaced.getKey()).isEqualTo("k");
    assertThat(replaced.getValue()).isEqualTo("v0");
    assertThat(replaced.getCause()).isEqualTo(RemovalCause.REPLACED);
    assertThat(listener).isEmpty();
    assertSegmentConsistent(loadingCache);
    CacheTesting.checkValidState(loadingCache);
  }

  public void testCompute_duringActiveRefreshSucceeds_weigherThrowsForBoth_refreshUnwrapsOldValue()
      throws Exception {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    SettableFuture<String> reloadFuture = SettableFuture.create();
    LoadingCache<String, String> loadingCache =
        createRefreshableWeightedCache(
            listener,
            reloadFuture,
            (String k, String v) -> {
              if (v.equals("v0")) {
                return 3;
              } else {
                throw new IllegalArgumentException("weigh failed for " + v);
              }
            });
    Segment<String, String> segment = singleSegment(loadingCache);

    loadingCache.put("k", "v0");
    loadingCache.refresh("k");
    int modCountBefore = segment.modCount;

    AsyncCall<String> computeCall =
        AsyncCall.create("compute", () -> loadingCache.asMap().compute("k", (k, old) -> "v2"));
    try {
      computeCall.start();
      awaitSegmentLocked(segment);
      reloadFuture.set("v1");
      computeCall.awaitDone();
    } finally {
      reloadFuture.set("v1");
      computeCall.joinUninterruptibly();
    }

    assertThat(computeCall.error.get()).isInstanceOf(IllegalArgumentException.class);
    assertThat(computeCall.error.get()).hasMessageThat().isEqualTo("weigh failed for v2");
    assertThat(loadingCache.getIfPresent("k")).isEqualTo("v0");
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    assertThat(listener).isEmpty();
    assertSegmentTotalWeight(segment, 3);
    assertSegmentConsistent(loadingCache);
    CacheTesting.checkValidState(loadingCache);
  }

  public void testCompute_duringActiveRefreshFails_weigherThrowsForComputed_refreshUnwrapsOldValue()
      throws Exception {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    SettableFuture<String> reloadFuture = SettableFuture.create();
    LoadingCache<String, String> loadingCache =
        createRefreshableWeightedCache(listener, reloadFuture, throwingOrWeightedWeigher("bad", 3));
    Segment<String, String> segment = singleSegment(loadingCache);

    loadingCache.put("k", "v0");
    loadingCache.refresh("k");
    int modCountBefore = segment.modCount;

    AtomicReference<String> observedOld = new AtomicReference<>();
    AsyncCall<String> computeCall =
        AsyncCall.create(
            "compute",
            () ->
                loadingCache
                    .asMap()
                    .compute(
                        "k",
                        (k, old) -> {
                          observedOld.set(old);
                          return "bad";
                        }));
    try {
      computeCall.start();
      awaitSegmentLocked(segment);
      reloadFuture.setException(new IOException("reload failed"));
      computeCall.awaitDone();
    } finally {
      reloadFuture.setException(new IOException("cleanup"));
      computeCall.joinUninterruptibly();
    }

    assertThat(observedOld.get()).isEqualTo("v0");
    assertThat(computeCall.error.get()).isInstanceOf(IllegalArgumentException.class);
    assertThat(computeCall.error.get()).hasMessageThat().isEqualTo("weigh failed");
    assertThat(loadingCache.getIfPresent("k")).isEqualTo("v0");
    assertThat(segment.modCount).isEqualTo(modCountBefore);
    assertThat(listener).isEmpty();
    assertSegmentTotalWeight(segment, 3);
    assertSegmentConsistent(loadingCache);
    CacheTesting.checkValidState(loadingCache);
  }

  public void testCompute_duringActiveRefreshFails_identityUnwrap_supersedesAndPreservesOldValue()
      throws Exception {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    SettableFuture<String> reloadFuture = SettableFuture.create();
    AtomicInteger weighCalls = new AtomicInteger();
    LoadingCache<String, String> loadingCache =
        createRefreshableWeightedCache(listener, reloadFuture, countingWeigher(weighCalls, 3));
    Segment<String, String> segment = singleSegment(loadingCache);

    loadingCache.put("k", "v0");
    loadingCache.refresh("k");
    LoadingValueReference<String, String> loadingRef =
        (LoadingValueReference<String, String>)
            CacheTesting.getReferenceEntry(loadingCache, "k").getValueReference();
    weighCalls.set(0);

    AsyncCall<String> computeCall =
        AsyncCall.create("compute", () -> loadingCache.asMap().compute("k", (k, old) -> old));
    try {
      computeCall.start();
      awaitSegmentLocked(segment);
      reloadFuture.setException(new IOException("reload failed"));
      computeCall.awaitDone();
    } finally {
      reloadFuture.setException(new IOException("cleanup"));
      computeCall.joinUninterruptibly();
    }

    assertThat(computeCall.error.get()).isNull();
    assertThat(computeCall.result.get()).isEqualTo("v0");
    assertThat(loadingRef.isSuperseded()).isTrue();
    assertThat(weighCalls.get()).isEqualTo(0);
    assertThat(loadingCache.getIfPresent("k")).isEqualTo("v0");
    assertThat(listener).isEmpty();
    assertSegmentTotalWeight(segment, 3);
    assertSegmentConsistent(loadingCache);
    CacheTesting.checkValidState(loadingCache);
  }

  public void
      testCompute_duringMissedExpiredActiveRefreshSucceeds_weigherThrows_refreshStoresReloadedValue()
          throws Exception {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    SettableFuture<String> reloadFuture = SettableFuture.create();
    LoadingCache<String, String> loadingCache =
        createExpiringRefreshableWeightedCache(
            ticker,
            listener,
            reloadFuture,
            throwingOrMappedWeigher("bad", ImmutableMap.of("v1", 3, "v1-reloaded", 5), 1));
    Segment<String, String> segment = singleSegment(loadingCache);

    ticker.advance(1, NANOSECONDS);
    loadingCache.put("k2", "v2"); // default weight 1
    loadingCache.put("k1", "v1"); // weight 3
    loadingCache.refresh("k1");
    expireEntryWhileKeepingHeadLive(loadingCache, ticker, "k1");
    LoadingValueReference<String, String> loadingRef =
        (LoadingValueReference<String, String>)
            CacheTesting.getReferenceEntry(loadingCache, "k1").getValueReference();

    AsyncCall<String> computeCall =
        AsyncCall.create("compute", () -> loadingCache.asMap().compute("k1", (k, old) -> "bad"));
    try {
      computeCall.start();
      awaitSegmentLocked(segment);
      reloadFuture.set("v1-reloaded");
      computeCall.awaitDone();
    } finally {
      reloadFuture.set("v1-reloaded");
      computeCall.joinUninterruptibly();
    }

    assertThat(computeCall.error.get()).isInstanceOf(IllegalArgumentException.class);
    assertThat(computeCall.error.get()).hasMessageThat().isEqualTo("weigh failed");
    assertThat(loadingRef.isSuperseded()).isFalse();
    assertThat(loadingCache.getIfPresent("k1")).isEqualTo("v1-reloaded");
    assertThat(loadingCache.getIfPresent("k2")).isEqualTo("v2");
    assertSegmentTotalWeight(segment, 6); // k2 (weight 1) + k1-reloaded (weight 5)
    RemovalNotification<String, String> expired = listener.poll();
    assertThat(expired.getKey()).isEqualTo("k1");
    assertThat(expired.getValue()).isEqualTo("v1");
    assertThat(expired.getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertThat(listener).isEmpty();
    assertSegmentConsistent(loadingCache);
    CacheTesting.checkValidState(loadingCache);
  }

  public void testCompute_duringMissedExpiredActiveRefreshFails_weigherThrows_refreshUnlinksEntry()
      throws Exception {
    FakeTicker ticker = new FakeTicker();
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    SettableFuture<String> reloadFuture = SettableFuture.create();
    LoadingCache<String, String> loadingCache =
        createExpiringRefreshableWeightedCache(
            ticker, listener, reloadFuture, throwingOrWeightedWeigher("bad", 3));
    Segment<String, String> segment = singleSegment(loadingCache);

    ticker.advance(1, NANOSECONDS);
    loadingCache.put("k2", "v2");
    loadingCache.put("k1", "v1");
    loadingCache.refresh("k1");
    expireEntryWhileKeepingHeadLive(loadingCache, ticker, "k1");
    LoadingValueReference<String, String> loadingRef =
        (LoadingValueReference<String, String>)
            CacheTesting.getReferenceEntry(loadingCache, "k1").getValueReference();

    AtomicReference<String> observedOld = new AtomicReference<>("unset");
    AsyncCall<String> computeCall =
        AsyncCall.create(
            "compute",
            () ->
                loadingCache
                    .asMap()
                    .compute(
                        "k1",
                        (k, old) -> {
                          observedOld.set(old);
                          return "bad";
                        }));
    try {
      computeCall.start();
      awaitSegmentLocked(segment);
      reloadFuture.setException(new IOException("reload failed"));
      computeCall.awaitDone();
    } finally {
      reloadFuture.setException(new IOException("cleanup"));
      computeCall.joinUninterruptibly();
    }

    assertThat(observedOld.get()).isNull();
    assertThat(computeCall.error.get()).isInstanceOf(IllegalArgumentException.class);
    assertThat(computeCall.error.get()).hasMessageThat().isEqualTo("weigh failed");
    assertThat(loadingRef.isSuperseded()).isFalse();
    assertThat(loadingCache.getIfPresent("k1")).isNull();
    assertThat(loadingCache.getIfPresent("k2")).isEqualTo("v2");
    assertSegmentTotalWeight(segment, 3);
    RemovalNotification<String, String> expired = listener.poll();
    assertThat(expired.getKey()).isEqualTo("k1");
    assertThat(expired.getValue()).isEqualTo("v1");
    assertThat(expired.getCause()).isEqualTo(RemovalCause.EXPIRED);
    assertThat(listener).isEmpty();
    assertSegmentConsistent(loadingCache);
    CacheTesting.checkValidState(loadingCache);
  }

  public void
      testCompute_duringInitialLoad_entryDisappearsDuringFunctionReturningNull_supersedesAndDoesNotResurrect()
          throws Exception {
    QueuingRemovalListener<String, String> listener = queuingRemovalListener();
    Cache<String, String> localCache = createWeightedCache(constantWeigher(3), listener);
    Segment<String, String> segment = singleSegment(localCache);

    // Populate an unrelated entry so invalidateAll() inside function.apply sees count != 0 and
    // clears all table buckets (including "k"'s LoadingValueReference), forcing e == null on
    // re-fetch in computeLocked.
    localCache.put("other", "o");

    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadReturn = new CountDownLatch(1);
    AsyncCall<String> loadCall =
        AsyncCall.create(
            "load",
            () ->
                localCache.get(
                    "k",
                    () -> {
                      loadStarted.countDown();
                      allowLoadReturn.await();
                      return "v1";
                    }));
    AsyncCall<String> computeCall =
        AsyncCall.create(
            "compute",
            () ->
                localCache
                    .asMap()
                    .compute(
                        "k",
                        (k, old) -> {
                          localCache.invalidateAll();
                          return null;
                        }));

    LoadingValueReference<String, String> loadingRef;
    try {
      loadCall.start();
      assertWithMessage("timed out waiting for load to start")
          .that(loadStarted.await(5, SECONDS))
          .isTrue();
      loadingRef =
          (LoadingValueReference<String, String>)
              CacheTesting.getReferenceEntry(localCache, "k").getValueReference();

      computeCall.start();
      awaitSegmentLocked(segment);

      allowLoadReturn.countDown();
      computeCall.awaitDone();
      loadCall.awaitDone();
    } finally {
      allowLoadReturn.countDown();
      loadCall.joinUninterruptibly();
      computeCall.joinUninterruptibly();
    }

    assertThat(loadCall.error.get()).isNull();
    assertThat(computeCall.error.get()).isNull();
    assertThat(loadCall.result.get()).isEqualTo("v1");
    assertThat(computeCall.result.get()).isNull();
    assertThat(loadingRef.isSuperseded()).isTrue();
    assertThat(localCache.getIfPresent("k")).isNull();
    assertThat(localCache.getIfPresent("other")).isNull();
    assertSegmentTotalWeight(segment, 0);
    assertSegmentConsistent(localCache);
    CacheTesting.checkValidState(localCache);
  }

  private static Cache<String, String> createWeightedCache(
      Weigher<? super String, ? super String> weigher,
      QueuingRemovalListener<String, String> listener) {
    return CacheBuilder.newBuilder()
        .concurrencyLevel(1)
        .maximumWeight(100)
        .recordStats()
        .weigher(weigher)
        .removalListener(listener)
        .build();
  }

  private static LoadingCache<String, String> createExpiringRefreshableWeightedCache(
      FakeTicker ticker,
      QueuingRemovalListener<String, String> listener,
      SettableFuture<String> reloadFuture,
      Weigher<? super String, ? super String> weigher) {
    return CacheBuilder.newBuilder()
        .concurrencyLevel(1)
        .maximumWeight(100)
        .weigher(weigher)
        .expireAfterAccess(Duration.ofNanos(2))
        .ticker(ticker)
        .removalListener(listener)
        .build(
            new CacheLoader<String, String>() {
              @Override
              public String load(String k) {
                return "initial";
              }

              @Override
              public ListenableFuture<String> reload(String k, String oldValue) {
                return reloadFuture;
              }
            });
  }

  public void testComputeReentrantPutTriggeringFloodMigration_updatesEntry() {
    Cache<String, String> cache = CacheBuilder.newBuilder().concurrencyLevel(1).build();
    Segment<String, String> segment = singleSegment(cache);
    List<String> colliding =
        new ArrayList<>(
            transform(
                cartesianProduct(nCopies(4, ImmutableList.of("Aa", "BB"))),
                strs -> Joiner.on("").join(strs)));
    String target = colliding.get(0);
    cache.put(target, "initial");

    String updated =
        cache
            .asMap()
            .compute(
                target,
                (k, old) -> {
                  for (int i = 1; i < colliding.size(); i++) {
                    cache.put(colliding.get(i), "flood-" + i);
                  }
                  return "updated";
                });
    assertThat(updated).isEqualTo("updated");
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.getIfPresent(target)).isEqualTo("updated");
    assertThat(cache.size()).isEqualTo(colliding.size());
    assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testComputeReentrantPutTriggeringFloodMigration_removesEntry() {
    Cache<String, String> cache = CacheBuilder.newBuilder().concurrencyLevel(1).build();
    Segment<String, String> segment = singleSegment(cache);
    List<String> colliding =
        new ArrayList<>(
            transform(
                cartesianProduct(nCopies(4, ImmutableList.of("Aa", "BB"))),
                strs -> Joiner.on("").join(strs)));
    String target = colliding.get(0);
    cache.put(target, "initial");

    String removed =
        cache
            .asMap()
            .compute(
                target,
                (k, old) -> {
                  for (int i = 1; i < colliding.size(); i++) {
                    cache.put(colliding.get(i), "flood-" + i);
                  }
                  return null;
                });
    assertThat(removed).isNull();
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.getIfPresent(target)).isNull();
    assertThat(cache.size()).isEqualTo(colliding.size() - 1);
    assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testCompute_insertAndUpdateOnFloodedSegment() {
    Cache<String, String> cache = CacheBuilder.newBuilder().concurrencyLevel(1).build();
    Segment<String, String> segment = singleSegment(cache);
    List<String> colliding =
        new ArrayList<>(
            transform(
                cartesianProduct(nCopies(10, ImmutableList.of("Aa", "BB"))),
                strs -> Joiner.on("").join(strs)));

    for (String key : colliding) {
      String value = cache.asMap().computeIfAbsent(key, k -> "val-" + k);
      assertThat(value).isEqualTo("val-" + key);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();
    assertThat(cache.size()).isEqualTo(colliding.size());
    for (int i = 0; i < 20; i++) {
      String key = colliding.get(i);
      String updated = cache.asMap().compute(key, (k, v) -> v + "!");
      assertThat(updated).isEqualTo("val-" + key + "!");
    }
    assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testPreMigrationRefreshingEntry_detachesWhenComputeKeepsOldValueAfterFailedReload()
      throws Exception {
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
    Segment<Object, Object> segment = singleSegment(cache);

    AtomicReference<Object> tailKeyBox = new AtomicReference<>();
    List<Object> retainedKeys = new ArrayList<>();
    List<Object> retainedValues = new ArrayList<>();
    ImmutableList<WeakReference<Object>> tailRefs =
        populateCollidingPartialBucket(cache, 8, tailKeyBox, retainedKeys, retainedValues);
    Object headKey = collidingString(8);
    Object initialValue = new Object();
    cache.put(headKey, initialValue);

    cache.refresh(headKey);
    cache.put(collidingString(9), "flood-9");
    assertThat(segment.isFloodedForTesting()).isTrue();

    AsyncCall<Object> computeThread =
        AsyncCall.create("compute-keep-old", () -> cache.asMap().compute(headKey, (k, old) -> old));
    computeThread.start();
    awaitWaiting(computeThread.thread);

    reloadFuture.setException(new IllegalStateException("reload failed"));
    computeThread.awaitDone();
    computeThread.joinUninterruptibly();
    assertThat(computeThread.error.get()).isNull();
    assertThat(computeThread.result.get()).isSameInstanceAs(initialValue);

    invalidateBoxedKey(cache, tailKeyBox);
    awaitClear(tailRefs.get(0));
    awaitClear(tailRefs.get(1));
    assertThat(cache.getIfPresent(headKey)).isSameInstanceAs(initialValue);
    CacheTesting.checkValidState(cache);
  }

  public void testPreMigrationInitialLoad_detachesWhenComputeReplacesAfterLoad() throws Exception {
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch releaseLoad = new CountDownLatch(1);
    Object loadingKey = collidingString(8);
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
                    return "loaded-8";
                  }
                });
    Segment<Object, Object> segment = singleSegment(cache);

    AtomicReference<Object> tailKeyBox = new AtomicReference<>();
    List<Object> retainedKeys = new ArrayList<>();
    List<Object> retainedValues = new ArrayList<>();
    ImmutableList<WeakReference<Object>> tailRefs =
        populateCollidingPartialBucket(cache, 8, tailKeyBox, retainedKeys, retainedValues);

    AsyncCall<Object> loaderThread = AsyncCall.create("loader", () -> cache.get(loadingKey));
    loaderThread.start();
    assertWithMessage("timed out waiting for load to start")
        .that(loadStarted.await(5, SECONDS))
        .isTrue();

    cache.put(collidingString(9), "flood-9");
    assertThat(segment.isFloodedForTesting()).isTrue();

    Object computedValue = new Object();
    AsyncCall<Object> computeThread =
        AsyncCall.create(
            "compute-replace", () -> cache.asMap().compute(loadingKey, (k, old) -> computedValue));
    computeThread.start();
    awaitWaiting(computeThread.thread);

    releaseLoad.countDown();
    loaderThread.awaitDone();
    loaderThread.joinUninterruptibly();
    computeThread.awaitDone();
    computeThread.joinUninterruptibly();
    assertThat(loaderThread.error.get()).isNull();
    assertThat(computeThread.error.get()).isNull();
    assertThat(computeThread.result.get()).isSameInstanceAs(computedValue);

    invalidateBoxedKey(cache, tailKeyBox);
    awaitClear(tailRefs.get(0));
    awaitClear(tailRefs.get(1));
    assertThat(cache.getIfPresent(loadingKey)).isSameInstanceAs(computedValue);
    CacheTesting.checkValidState(cache);
  }

  public void testComputeReturningNull_afterWaitingOnLoadingEntryInFloodedSegment()
      throws Exception {
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch releaseLoad = new CountDownLatch(1);
    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String key) throws InterruptedException {
                    loadStarted.countDown();
                    assertWithMessage("timed out waiting to release load")
                        .that(releaseLoad.await(5, SECONDS))
                        .isTrue();
                    return "loaded-15";
                  }
                });
    Segment<String, String> segment = singleSegment(cache);
    for (int i = 0; i < 15; i++) {
      cache.put(collidingString(i), "v" + i);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();

    String targetKey = collidingString(15);
    AsyncCall<String> loaderThread = AsyncCall.create("loader", () -> cache.get(targetKey));
    loaderThread.start();
    assertWithMessage("timed out waiting for load to start")
        .that(loadStarted.await(5, SECONDS))
        .isTrue();

    AtomicReference<String> seenPrevious = new AtomicReference<>();
    AsyncCall<String> computeThread =
        AsyncCall.create(
            "compute-null",
            () ->
                cache
                    .asMap()
                    .compute(
                        targetKey,
                        (k, old) -> {
                          seenPrevious.set(old);
                          return null;
                        }));
    computeThread.start();
    awaitWaiting(computeThread.thread);

    releaseLoad.countDown();
    loaderThread.awaitDone();
    loaderThread.joinUninterruptibly();
    computeThread.awaitDone();
    computeThread.joinUninterruptibly();

    assertThat(loaderThread.error.get()).isNull();
    assertThat(computeThread.error.get()).isNull();
    assertThat(seenPrevious.get()).isEqualTo("loaded-15");
    assertThat(computeThread.result.get()).isNull();
    assertThat(cache.getIfPresent(targetKey)).isNull();
    assertThat(cache.size()).isEqualTo(15);
    assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  public void testComputeReturningNull_afterWaitingOnRefreshingEntryInFloodedSegment()
      throws Exception {
    SettableFuture<String> reloadFuture = SettableFuture.create();
    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String key) {
                    return "unused";
                  }

                  @Override
                  public ListenableFuture<String> reload(String key, String oldValue) {
                    return reloadFuture;
                  }
                });
    Segment<String, String> segment = singleSegment(cache);
    for (int i = 0; i < 16; i++) {
      cache.put(collidingString(i), "v" + i);
    }
    assertThat(segment.isFloodedForTesting()).isTrue();

    String targetKey = collidingString(15);
    cache.refresh(targetKey);

    AtomicReference<String> seenPrevious = new AtomicReference<>();
    AsyncCall<String> computeThread =
        AsyncCall.create(
            "compute-null-refresh",
            () ->
                cache
                    .asMap()
                    .compute(
                        targetKey,
                        (k, old) -> {
                          seenPrevious.set(old);
                          return null;
                        }));
    computeThread.start();
    awaitWaiting(computeThread.thread);

    reloadFuture.set("refreshed-15");
    computeThread.awaitDone();
    computeThread.joinUninterruptibly();

    assertThat(computeThread.error.get()).isNull();
    assertThat(seenPrevious.get()).isEqualTo("refreshed-15");
    assertThat(computeThread.result.get()).isNull();
    assertThat(cache.getIfPresent(targetKey)).isNull();
    assertThat(cache.size()).isEqualTo(15);
    assertSegmentConsistent(cache);
    CacheTesting.checkValidState(cache);
  }

  private static String collidingString(int index) {
    StringBuilder sb = new StringBuilder(10);
    for (int bit = 4; bit >= 0; bit--) {
      sb.append(((index >> bit) & 1) == 0 ? "Aa" : "BB");
    }
    return sb.toString();
  }

  private static ImmutableList<WeakReference<Object>> populateCollidingPartialBucket(
      Cache<Object, Object> cache,
      int count,
      AtomicReference<Object> tailKeyBox,
      List<Object> retainedKeys,
      List<Object> retainedValues) {
    Object tailKey = collidingString(0);
    Object tailValue = new Object();
    tailKeyBox.set(tailKey);
    cache.put(tailKey, tailValue);
    for (int i = 1; i < count; i++) {
      Object key = collidingString(i);
      Object value = new Object();
      retainedKeys.add(key);
      retainedValues.add(value);
      cache.put(key, value);
    }
    return ImmutableList.of(new WeakReference<>(tailKey), new WeakReference<>(tailValue));
  }

  private static void invalidateBoxedKey(
      Cache<Object, Object> cache, AtomicReference<Object> keyBox) {
    Object key = keyBox.getAndSet(null);
    if (key != null) {
      cache.invalidate(key);
    }
  }

  private static final class AsyncCall<T> {
    final AtomicReference<T> result = new AtomicReference<>();
    final AtomicReference<Throwable> error = new AtomicReference<>();
    final CountDownLatch done = new CountDownLatch(1);
    final Thread thread;

    private AsyncCall(String name, Callable<T> action) {
      this.thread =
          new Thread(
              () -> {
                try {
                  result.set(action.call());
                } catch (Throwable t) {
                  error.set(t);
                } finally {
                  done.countDown();
                }
              },
              name);
    }

    static <T> AsyncCall<T> create(String name, Callable<T> action) {
      return new AsyncCall<>(name, action);
    }

    void start() {
      thread.start();
    }

    void awaitDone() throws InterruptedException {
      assertWithMessage("timed out waiting for %s thread", thread.getName())
          .that(done.await(5, SECONDS))
          .isTrue();
    }

    void joinUninterruptibly() {
      Uninterruptibles.joinUninterruptibly(thread, 5, SECONDS);
    }
  }
}
