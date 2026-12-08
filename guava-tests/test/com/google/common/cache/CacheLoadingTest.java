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

import static com.google.common.cache.TestingCacheLoaders.bulkLoader;
import static com.google.common.cache.TestingCacheLoaders.constantLoader;
import static com.google.common.cache.TestingCacheLoaders.errorLoader;
import static com.google.common.cache.TestingCacheLoaders.exceptionLoader;
import static com.google.common.cache.TestingCacheLoaders.identityLoader;
import static com.google.common.cache.TestingRemovalListeners.countingRemovalListener;
import static com.google.common.collect.Lists.newArrayListWithExpectedSize;
import static com.google.common.testing.GcFinalization.awaitClear;
import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;
import static com.google.common.util.concurrent.Futures.immediateFailedFuture;
import static com.google.common.util.concurrent.Futures.immediateFuture;
import static java.util.Arrays.asList;
import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.cache.AbstractCache.SimpleStatsCounter;
import com.google.common.cache.AbstractCache.StatsCounter;
import com.google.common.cache.CacheLoader.InvalidCacheLoadException;
import com.google.common.cache.LocalCache.Segment;
import com.google.common.cache.TestingCacheLoaders.CountingLoader;
import com.google.common.cache.TestingCacheLoaders.IdentityLoader;
import com.google.common.cache.TestingRemovalListeners.CountingRemovalListener;
import com.google.common.collect.ImmutableList;
import com.google.common.testing.FakeTicker;
import com.google.common.testing.TestLogHandler;
import com.google.common.util.concurrent.Callables;
import com.google.common.util.concurrent.ExecutionError;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.SettableFuture;
import com.google.common.util.concurrent.UncheckedExecutionException;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.logging.LogRecord;
import junit.framework.TestCase;
import org.jspecify.annotations.NullUnmarked;
import org.jspecify.annotations.Nullable;

/**
 * Tests relating to cache loading: concurrent loading, exceptions during loading, etc.
 *
 * @author mike nonemacher
 */
@GwtIncompatible
@J2ktIncompatible
@NullUnmarked
public class CacheLoadingTest extends TestCase {
  TestLogHandler logHandler;

  @Override
  protected void setUp() throws Exception {
    super.setUp();
    logHandler = new TestLogHandler();
    LocalCache.logger.addHandler(logHandler);
  }

  @Override
  protected void tearDown() throws Exception {
    super.tearDown();
    /*
     * TODO(cpovirk): Run tests in another thread instead of messing with main thread's interrupted
     * status.
     */
    Thread.interrupted();
    LocalCache.logger.removeHandler(logHandler);
  }

  private Throwable popLoggedThrowable() {
    List<LogRecord> logRecords = logHandler.getStoredLogRecords();
    assertThat(logRecords).hasSize(1);
    LogRecord logRecord = logRecords.get(0);
    logHandler.clear();
    return logRecord.getThrown();
  }

  private void checkNothingLogged() {
    assertThat(logHandler.getStoredLogRecords()).isEmpty();
  }

  private void checkLoggedCause(Throwable t) {
    assertThat(popLoggedThrowable()).hasCauseThat().isEqualTo(t);
  }

  private void checkLoggedInvalidLoad() {
    assertThat(popLoggedThrowable()).isInstanceOf(InvalidCacheLoadException.class);
  }

  public void testLoad() throws ExecutionException {
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder().recordStats().build(identityLoader());
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    Object key = new Object();
    assertThat(cache.get(key)).isSameInstanceAs(key);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    key = new Object();
    assertThat(cache.getUnchecked(key)).isSameInstanceAs(key);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(2);
    assertThat(stats.loadSuccessCount()).isEqualTo(2);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    key = new Object();
    cache.refresh(key);
    checkNothingLogged();
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(2);
    assertThat(stats.loadSuccessCount()).isEqualTo(3);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.get(key)).isSameInstanceAs(key);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(2);
    assertThat(stats.loadSuccessCount()).isEqualTo(3);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(1);

    Object value = new Object();
    // callable is not called
    assertThat(cache.get(key, throwing(new Exception()))).isSameInstanceAs(key);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(2);
    assertThat(stats.loadSuccessCount()).isEqualTo(3);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(2);

    key = new Object();
    assertThat(cache.get(key, Callables.returning(value))).isSameInstanceAs(value);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(3);
    assertThat(stats.loadSuccessCount()).isEqualTo(4);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(2);
  }

  public void testReload() {
    Object one = new Object();
    Object two = new Object();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            return one;
          }

          @Override
          public ListenableFuture<Object> reload(Object key, Object oldValue) {
            return immediateFuture(two);
          }
        };

    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().recordStats().build(loader);
    Object key = new Object();
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    cache.refresh(key);
    checkNothingLogged();
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(2);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(two);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(2);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(1);
  }

  public void testRefresh() {
    Object one = new Object();
    Object two = new Object();
    FakeTicker ticker = new FakeTicker();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            return one;
          }

          @Override
          public ListenableFuture<Object> reload(Object key, Object oldValue) {
            return immediateFuture(two);
          }
        };

    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .recordStats()
            .ticker(ticker)
            .refreshAfterWrite(1, MILLISECONDS)
            .build(loader);
    Object key = new Object();
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(1);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getUnchecked(key)).isSameInstanceAs(two);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(2);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(2);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getUnchecked(key)).isSameInstanceAs(two);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(2);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(3);
  }

  public void testRefresh_getIfPresent() {
    Object one = new Object();
    Object two = new Object();
    FakeTicker ticker = new FakeTicker();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            return one;
          }

          @Override
          public ListenableFuture<Object> reload(Object key, Object oldValue) {
            return immediateFuture(two);
          }
        };

    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .recordStats()
            .ticker(ticker)
            .refreshAfterWrite(1, MILLISECONDS)
            .build(loader);
    Object key = new Object();
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getIfPresent(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(1);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getIfPresent(key)).isSameInstanceAs(two);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(2);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(2);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getIfPresent(key)).isSameInstanceAs(two);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(2);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(3);
  }

  public void testBulkLoad_default() throws ExecutionException {
    LoadingCache<Integer, Integer> cache =
        CacheBuilder.newBuilder().recordStats().build(TestingCacheLoaders.identityLoader());
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getAll(ImmutableList.of())).isEmpty();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getAll(asList(1))).containsExactly(1, 1);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getAll(asList(1, 2, 3, 4))).containsExactly(1, 1, 2, 2, 3, 3, 4, 4);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(4);
    assertThat(stats.loadSuccessCount()).isEqualTo(4);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(1);

    assertThat(cache.getAll(asList(2, 3))).containsExactly(2, 2, 3, 3);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(4);
    assertThat(stats.loadSuccessCount()).isEqualTo(4);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(3);

    // duplicate keys are ignored, and don't impact stats
    assertThat(cache.getAll(asList(4, 5))).containsExactly(4, 4, 5, 5);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(5);
    assertThat(stats.loadSuccessCount()).isEqualTo(5);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(4);
  }

  public void testBulkLoad_loadAll() throws ExecutionException {
    IdentityLoader<Integer> backingLoader = identityLoader();
    CacheLoader<Integer, Integer> loader = bulkLoader(backingLoader);
    LoadingCache<Integer, Integer> cache = CacheBuilder.newBuilder().recordStats().build(loader);
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getAll(ImmutableList.of())).containsExactly();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getAll(asList(1))).containsExactly(1, 1);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getAll(asList(1, 2, 3, 4))).containsExactly(1, 1, 2, 2, 3, 3, 4, 4);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(4);
    assertThat(stats.loadSuccessCount()).isEqualTo(2);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(1);

    assertThat(cache.getAll(asList(2, 3))).containsExactly(2, 2, 3, 3);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(4);
    assertThat(stats.loadSuccessCount()).isEqualTo(2);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(3);

    // duplicate keys are ignored, and don't impact stats
    assertThat(cache.getAll(asList(4, 5))).containsExactly(4, 4, 5, 5);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(5);
    assertThat(stats.loadSuccessCount()).isEqualTo(3);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(4);
  }

  public void testBulkLoad_extra() throws ExecutionException {
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            return new Object();
          }

          @Override
          public Map<Object, Object> loadAll(Iterable<?> keys) {
            Map<Object, Object> result = new HashMap<>();
            for (Object key : keys) {
              Object value = new Object();
              result.put(key, value);
              // add extra entries
              result.put(value, key);
            }
            return result;
          }
        };
    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().build(loader);

    Object[] lookupKeys = new Object[] {new Object(), new Object(), new Object()};
    Map<Object, Object> result = cache.getAll(asList(lookupKeys));
    assertThat(result.keySet()).containsExactlyElementsIn(asList(lookupKeys));
    for (Entry<Object, Object> entry : result.entrySet()) {
      Object key = entry.getKey();
      Object value = entry.getValue();
      assertThat(result.get(key)).isSameInstanceAs(value);
      assertThat(result.get(value)).isNull();
      assertThat(cache.asMap().get(key)).isSameInstanceAs(value);
      assertThat(cache.asMap().get(value)).isSameInstanceAs(key);
    }
  }

  public void testBulkLoad_clobber() throws ExecutionException {
    Object extraKey = new Object();
    Object extraValue = new Object();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            throw new AssertionError();
          }

          @Override
          public Map<Object, Object> loadAll(Iterable<?> keys) {
            Map<Object, Object> result = new HashMap<>();
            for (Object key : keys) {
              Object value = new Object();
              result.put(key, value);
            }
            result.put(extraKey, extraValue);
            return result;
          }
        };
    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().build(loader);
    cache.asMap().put(extraKey, extraKey);
    assertThat(cache.asMap().get(extraKey)).isSameInstanceAs(extraKey);

    Object[] lookupKeys = new Object[] {new Object(), new Object(), new Object()};
    Map<Object, Object> result = cache.getAll(asList(lookupKeys));
    assertThat(result.keySet()).containsExactlyElementsIn(asList(lookupKeys));
    for (Entry<Object, Object> entry : result.entrySet()) {
      Object key = entry.getKey();
      Object value = entry.getValue();
      assertThat(result.get(key)).isSameInstanceAs(value);
      assertThat(cache.asMap().get(key)).isSameInstanceAs(value);
    }
    assertThat(result.get(extraKey)).isNull();
    assertThat(cache.asMap().get(extraKey)).isSameInstanceAs(extraValue);
  }

  public void testBulkLoad_clobberNullValue() {
    Object extraKey = new Object();
    Object extraValue = new Object();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            throw new AssertionError();
          }

          @Override
          public Map<Object, Object> loadAll(Iterable<?> keys) {
            Map<Object, Object> result = new HashMap<>();
            for (Object key : keys) {
              Object value = new Object();
              result.put(key, value);
            }
            result.put(extraKey, extraValue);
            result.put(extraValue, null);
            return result;
          }
        };
    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().build(loader);
    cache.asMap().put(extraKey, extraKey);
    assertThat(cache.asMap().get(extraKey)).isSameInstanceAs(extraKey);

    Object[] lookupKeys = new Object[] {new Object(), new Object(), new Object()};
    assertThrows(InvalidCacheLoadException.class, () -> cache.getAll(asList(lookupKeys)));

    for (Object key : lookupKeys) {
      assertThat(cache.asMap().containsKey(key)).isTrue();
    }
    assertThat(cache.asMap().get(extraKey)).isSameInstanceAs(extraValue);
    assertThat(cache.asMap().containsKey(extraValue)).isFalse();
  }

  public void testBulkLoad_clobberNullKey() {
    Object extraKey = new Object();
    Object extraValue = new Object();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            throw new AssertionError();
          }

          @Override
          public Map<Object, Object> loadAll(Iterable<?> keys) {
            Map<Object, Object> result = new HashMap<>();
            for (Object key : keys) {
              Object value = new Object();
              result.put(key, value);
            }
            result.put(extraKey, extraValue);
            result.put(null, extraKey);
            return result;
          }
        };
    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().build(loader);
    cache.asMap().put(extraKey, extraKey);
    assertThat(cache.asMap().get(extraKey)).isSameInstanceAs(extraKey);

    Object[] lookupKeys = new Object[] {new Object(), new Object(), new Object()};
    assertThrows(InvalidCacheLoadException.class, () -> cache.getAll(asList(lookupKeys)));

    for (Object key : lookupKeys) {
      assertThat(cache.asMap().containsKey(key)).isTrue();
    }
    assertThat(cache.asMap().get(extraKey)).isSameInstanceAs(extraValue);
    assertThat(cache.asMap().containsValue(extraKey)).isFalse();
  }

  public void testBulkLoad_partial() {
    Object extraKey = new Object();
    Object extraValue = new Object();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            throw new AssertionError();
          }

          @Override
          public Map<Object, Object> loadAll(Iterable<?> keys) {
            Map<Object, Object> result = new HashMap<>();
            // ignore request keys
            result.put(extraKey, extraValue);
            return result;
          }
        };
    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().build(loader);

    Object[] lookupKeys = new Object[] {new Object(), new Object(), new Object()};
    assertThrows(InvalidCacheLoadException.class, () -> cache.getAll(asList(lookupKeys)));
    assertThat(cache.asMap().get(extraKey)).isSameInstanceAs(extraValue);
  }

  public void testLoadNull() {
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder().recordStats().build(constantLoader(null));
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThrows(InvalidCacheLoadException.class, () -> cache.get(new Object()));
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThrows(InvalidCacheLoadException.class, () -> cache.getUnchecked(new Object()));
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(2);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(2);
    assertThat(stats.hitCount()).isEqualTo(0);

    cache.refresh(new Object());
    checkLoggedInvalidLoad();
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(2);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(3);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThrows(
        InvalidCacheLoadException.class, () -> cache.get(new Object(), Callables.returning(null)));
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(3);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(4);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThrows(InvalidCacheLoadException.class, () -> cache.getAll(asList(new Object())));
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(4);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(5);
    assertThat(stats.hitCount()).isEqualTo(0);
  }

  public void testReloadNull() {
    Object one = new Object();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            return one;
          }

          @SuppressWarnings("CacheLoaderNull") // test of broken user implementation
          @Override
          public @Nullable ListenableFuture<Object> reload(Object key, Object oldValue) {
            return null;
          }
        };

    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().recordStats().build(loader);
    Object key = new Object();
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    cache.refresh(key);
    checkLoggedInvalidLoad();
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(1);
  }

  public void testReloadNullFuture() {
    Object one = new Object();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            return one;
          }

          @Override
          public ListenableFuture<Object> reload(Object key, Object oldValue) {
            return immediateFuture(null);
          }
        };

    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().recordStats().build(loader);
    Object key = new Object();
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    cache.refresh(key);
    checkLoggedInvalidLoad();
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(1);
  }

  public void testRefreshNull() {
    Object one = new Object();
    FakeTicker ticker = new FakeTicker();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            return one;
          }

          @Override
          public ListenableFuture<Object> reload(Object key, Object oldValue) {
            return immediateFuture(null);
          }
        };

    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .recordStats()
            .ticker(ticker)
            .refreshAfterWrite(1, MILLISECONDS)
            .build(loader);
    Object key = new Object();
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(1);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    // refreshed
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(2);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(2);
    assertThat(stats.hitCount()).isEqualTo(3);
  }

  public void testBulkLoadNull() {
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder().recordStats().build(bulkLoader(constantLoader(null)));
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThrows(InvalidCacheLoadException.class, () -> cache.getAll(asList(new Object())));
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);
  }

  public void testBulkLoadNullMap() {
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .recordStats()
            .build(
                new CacheLoader<Object, Object>() {
                  @Override
                  public Object load(Object key) {
                    throw new AssertionError();
                  }

                  @SuppressWarnings("CacheLoaderNull") // test of broken user implementation
                  @Override
                  public @Nullable Map<Object, Object> loadAll(Iterable<?> keys) {
                    return null;
                  }
                });

    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThrows(InvalidCacheLoadException.class, () -> cache.getAll(asList(new Object())));
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);
  }

  public void testLoadError() {
    Error e = new Error();
    CacheLoader<Object, Object> loader = errorLoader(e);
    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().recordStats().build(loader);
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    ExecutionError expected = assertThrows(ExecutionError.class, () -> cache.get(new Object()));
    assertThat(expected).hasCauseThat().isEqualTo(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);

    expected = assertThrows(ExecutionError.class, () -> cache.getUnchecked(new Object()));
    assertThat(expected).hasCauseThat().isEqualTo(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(2);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(2);
    assertThat(stats.hitCount()).isEqualTo(0);

    cache.refresh(new Object());
    checkLoggedCause(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(2);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(3);
    assertThat(stats.hitCount()).isEqualTo(0);

    Error callableError = new Error();
    expected =
        assertThrows(
            ExecutionError.class,
            () ->
                cache.get(
                    new Object(),
                    () -> {
                      throw callableError;
                    }));
    assertThat(expected).hasCauseThat().isEqualTo(callableError);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(3);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(4);
    assertThat(stats.hitCount()).isEqualTo(0);

    expected = assertThrows(ExecutionError.class, () -> cache.getAll(asList(new Object())));
    assertThat(expected).hasCauseThat().isEqualTo(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(4);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(5);
    assertThat(stats.hitCount()).isEqualTo(0);
  }

  public void testReloadError() {
    Object one = new Object();
    Error e = new Error();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            return one;
          }

          @Override
          public ListenableFuture<Object> reload(Object key, Object oldValue) {
            throw e;
          }
        };

    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().recordStats().build(loader);
    Object key = new Object();
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    cache.refresh(key);
    checkLoggedCause(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(1);
  }

  public void testReloadFutureError() {
    Object one = new Object();
    Error e = new Error();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            return one;
          }

          @Override
          public ListenableFuture<Object> reload(Object key, Object oldValue) {
            return immediateFailedFuture(e);
          }
        };

    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().recordStats().build(loader);
    Object key = new Object();
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    cache.refresh(key);
    checkLoggedCause(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(1);
  }

  public void testRefreshError() {
    Object one = new Object();
    Error e = new Error();
    FakeTicker ticker = new FakeTicker();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            return one;
          }

          @Override
          public ListenableFuture<Object> reload(Object key, Object oldValue) {
            return immediateFailedFuture(e);
          }
        };

    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .recordStats()
            .ticker(ticker)
            .refreshAfterWrite(1, MILLISECONDS)
            .build(loader);
    Object key = new Object();
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(1);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    // refreshed
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(2);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(2);
    assertThat(stats.hitCount()).isEqualTo(3);
  }

  public void testBulkLoadError() {
    Error e = new Error();
    CacheLoader<Object, Object> loader = errorLoader(e);
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder().recordStats().build(bulkLoader(loader));
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    ExecutionError expected =
        assertThrows(ExecutionError.class, () -> cache.getAll(asList(new Object())));
    assertThat(expected).hasCauseThat().isEqualTo(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);
  }

  public void testLoadCheckedException() {
    Exception e = new Exception();
    CacheLoader<Object, Object> loader = exceptionLoader(e);
    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().recordStats().build(loader);
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    Exception expected = assertThrows(ExecutionException.class, () -> cache.get(new Object()));
    assertThat(expected).hasCauseThat().isEqualTo(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);

    expected =
        assertThrows(UncheckedExecutionException.class, () -> cache.getUnchecked(new Object()));
    assertThat(expected).hasCauseThat().isEqualTo(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(2);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(2);
    assertThat(stats.hitCount()).isEqualTo(0);

    cache.refresh(new Object());
    checkLoggedCause(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(2);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(3);
    assertThat(stats.hitCount()).isEqualTo(0);

    Exception callableException = new Exception();
    expected =
        assertThrows(
            ExecutionException.class, () -> cache.get(new Object(), throwing(callableException)));
    assertThat(expected).hasCauseThat().isEqualTo(callableException);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(3);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(4);
    assertThat(stats.hitCount()).isEqualTo(0);

    expected = assertThrows(ExecutionException.class, () -> cache.getAll(asList(new Object())));
    assertThat(expected).hasCauseThat().isEqualTo(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(4);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(5);
    assertThat(stats.hitCount()).isEqualTo(0);
  }

  public void testLoadInterruptedException() {
    Exception e = new InterruptedException();
    CacheLoader<Object, Object> loader = exceptionLoader(e);
    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().recordStats().build(loader);
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    // Sanity check:
    assertThat(Thread.interrupted()).isFalse();

    Exception expected = assertThrows(ExecutionException.class, () -> cache.get(new Object()));
    assertThat(expected).hasCauseThat().isEqualTo(e);
    assertThat(Thread.interrupted()).isTrue();
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);

    expected =
        assertThrows(UncheckedExecutionException.class, () -> cache.getUnchecked(new Object()));
    assertThat(expected).hasCauseThat().isEqualTo(e);
    assertThat(Thread.interrupted()).isTrue();
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(2);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(2);
    assertThat(stats.hitCount()).isEqualTo(0);

    cache.refresh(new Object());
    assertThat(Thread.interrupted()).isTrue();
    checkLoggedCause(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(2);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(3);
    assertThat(stats.hitCount()).isEqualTo(0);

    Exception callableException = new InterruptedException();
    expected =
        assertThrows(
            ExecutionException.class, () -> cache.get(new Object(), throwing(callableException)));
    assertThat(expected).hasCauseThat().isEqualTo(callableException);
    assertThat(Thread.interrupted()).isTrue();
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(3);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(4);
    assertThat(stats.hitCount()).isEqualTo(0);

    expected = assertThrows(ExecutionException.class, () -> cache.getAll(asList(new Object())));
    assertThat(expected).hasCauseThat().isEqualTo(e);
    assertThat(Thread.interrupted()).isTrue();
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(4);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(5);
    assertThat(stats.hitCount()).isEqualTo(0);
  }

  public void testReloadCheckedException() {
    Object one = new Object();
    Exception e = new Exception();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            return one;
          }

          @Override
          public ListenableFuture<Object> reload(Object key, Object oldValue) throws Exception {
            throw e;
          }
        };

    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().recordStats().build(loader);
    Object key = new Object();
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    cache.refresh(key);
    checkLoggedCause(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(1);
  }

  public void testReloadFutureCheckedException() {
    Object one = new Object();
    Exception e = new Exception();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            return one;
          }

          @Override
          public ListenableFuture<Object> reload(Object key, Object oldValue) {
            return immediateFailedFuture(e);
          }
        };

    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().recordStats().build(loader);
    Object key = new Object();
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    cache.refresh(key);
    checkLoggedCause(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(1);
  }

  public void testRefreshCheckedException() {
    Object one = new Object();
    Exception e = new Exception();
    FakeTicker ticker = new FakeTicker();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            return one;
          }

          @Override
          public ListenableFuture<Object> reload(Object key, Object oldValue) {
            return immediateFailedFuture(e);
          }
        };

    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .recordStats()
            .ticker(ticker)
            .refreshAfterWrite(1, MILLISECONDS)
            .build(loader);
    Object key = new Object();
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(1);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    // refreshed
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(2);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(2);
    assertThat(stats.hitCount()).isEqualTo(3);
  }

  public void testBulkLoadCheckedException() {
    Exception e = new Exception();
    CacheLoader<Object, Object> loader = exceptionLoader(e);
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder().recordStats().build(bulkLoader(loader));
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    ExecutionException expected =
        assertThrows(ExecutionException.class, () -> cache.getAll(asList(new Object())));
    assertThat(expected).hasCauseThat().isEqualTo(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);
  }

  public void testBulkLoadInterruptedException() {
    Exception e = new InterruptedException();
    CacheLoader<Object, Object> loader = exceptionLoader(e);
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder().recordStats().build(bulkLoader(loader));
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    ExecutionException expected =
        assertThrows(ExecutionException.class, () -> cache.getAll(asList(new Object())));
    assertThat(expected).hasCauseThat().isEqualTo(e);
    assertThat(Thread.interrupted()).isTrue();
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);
  }

  public void testLoadUncheckedException() {
    Exception e = new RuntimeException();
    CacheLoader<Object, Object> loader = exceptionLoader(e);
    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().recordStats().build(loader);
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    UncheckedExecutionException expected =
        assertThrows(UncheckedExecutionException.class, () -> cache.get(new Object()));
    assertThat(expected).hasCauseThat().isEqualTo(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);

    expected =
        assertThrows(UncheckedExecutionException.class, () -> cache.getUnchecked(new Object()));
    assertThat(expected).hasCauseThat().isEqualTo(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(2);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(2);
    assertThat(stats.hitCount()).isEqualTo(0);

    cache.refresh(new Object());
    checkLoggedCause(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(2);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(3);
    assertThat(stats.hitCount()).isEqualTo(0);

    Exception callableException = new RuntimeException();
    expected =
        assertThrows(
            UncheckedExecutionException.class,
            () -> cache.get(new Object(), throwing(callableException)));
    assertThat(expected).hasCauseThat().isEqualTo(callableException);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(3);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(4);
    assertThat(stats.hitCount()).isEqualTo(0);

    expected =
        assertThrows(UncheckedExecutionException.class, () -> cache.getAll(asList(new Object())));
    assertThat(expected).hasCauseThat().isEqualTo(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(4);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(5);
    assertThat(stats.hitCount()).isEqualTo(0);
  }

  public void testReloadUncheckedException() {
    Object one = new Object();
    Exception e = new RuntimeException();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            return one;
          }

          @Override
          public ListenableFuture<Object> reload(Object key, Object oldValue) throws Exception {
            throw e;
          }
        };

    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().recordStats().build(loader);
    Object key = new Object();
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    cache.refresh(key);
    checkLoggedCause(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(1);
  }

  public void testReloadFutureUncheckedException() {
    Object one = new Object();
    Exception e = new RuntimeException();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            return one;
          }

          @Override
          public ListenableFuture<Object> reload(Object key, Object oldValue) {
            return immediateFailedFuture(e);
          }
        };

    LoadingCache<Object, Object> cache = CacheBuilder.newBuilder().recordStats().build(loader);
    Object key = new Object();
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    cache.refresh(key);
    checkLoggedCause(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(1);
  }

  public void testRefreshUncheckedException() {
    Object one = new Object();
    Exception e = new RuntimeException();
    FakeTicker ticker = new FakeTicker();
    CacheLoader<Object, Object> loader =
        new CacheLoader<Object, Object>() {
          @Override
          public Object load(Object key) {
            return one;
          }

          @Override
          public ListenableFuture<Object> reload(Object key, Object oldValue) {
            return immediateFailedFuture(e);
          }
        };

    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder()
            .recordStats()
            .ticker(ticker)
            .refreshAfterWrite(1, MILLISECONDS)
            .build(loader);
    Object key = new Object();
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(1);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    // refreshed
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(2);

    ticker.advance(1, MILLISECONDS);
    assertThat(cache.getUnchecked(key)).isSameInstanceAs(one);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(1);
    assertThat(stats.loadExceptionCount()).isEqualTo(2);
    assertThat(stats.hitCount()).isEqualTo(3);
  }

  public void testBulkLoadUncheckedException() {
    Exception e = new RuntimeException();
    CacheLoader<Object, Object> loader = exceptionLoader(e);
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder().recordStats().build(bulkLoader(loader));
    CacheStats stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(0);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(0);
    assertThat(stats.hitCount()).isEqualTo(0);

    UncheckedExecutionException expected =
        assertThrows(UncheckedExecutionException.class, () -> cache.getAll(asList(new Object())));
    assertThat(expected).hasCauseThat().isEqualTo(e);
    stats = cache.stats();
    assertThat(stats.missCount()).isEqualTo(1);
    assertThat(stats.loadSuccessCount()).isEqualTo(0);
    assertThat(stats.loadExceptionCount()).isEqualTo(1);
    assertThat(stats.hitCount()).isEqualTo(0);
  }

  public void testReloadAfterFailure() {
    AtomicInteger count = new AtomicInteger();
    Exception e = new IllegalStateException("exception to trigger failure on first load()");
    CacheLoader<Integer, String> failOnceFunction =
        new CacheLoader<Integer, String>() {

          @Override
          public String load(Integer key) throws Exception {
            if (count.getAndIncrement() == 0) {
              throw e;
            }
            return key.toString();
          }
        };
    CountingRemovalListener<Integer, String> removalListener = countingRemovalListener();
    LoadingCache<Integer, String> cache =
        CacheBuilder.newBuilder().removalListener(removalListener).build(failOnceFunction);

    UncheckedExecutionException ue =
        assertThrows(UncheckedExecutionException.class, () -> cache.getUnchecked(1));
    assertThat(ue).hasCauseThat().isEqualTo(e);

    assertThat(cache.getUnchecked(1)).isEqualTo("1");
    assertThat(removalListener.getCount()).isEqualTo(0);

    count.set(0);
    cache.refresh(2);
    checkLoggedCause(e);

    assertThat(cache.getUnchecked(2)).isEqualTo("2");
    assertThat(removalListener.getCount()).isEqualTo(0);
  }


  public void testReloadAfterValueReclamation() {
    CountingLoader countingLoader = new CountingLoader();
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder().weakValues().build(countingLoader);
    ConcurrentMap<Object, Object> map = cache.asMap();

    int iterations = 10;
    for (int i = 0; i < iterations; i++) {
      // The entry should get garbage collected and recomputed.
      WeakReference<Object> ref = getUncheckedAsWeakReference(cache, 1);
      awaitClear(ref);
    }
    assertThat(countingLoader.getCount()).isEqualTo(iterations);

    for (int i = 0; i < iterations; i++) {
      // The entry should get garbage collected and recomputed.
      cache.refresh(1);
      checkNothingLogged();
      WeakReference<Object> ref = getAsWeakReference(map, 1);
      awaitClear(ref);
    }
    assertThat(countingLoader.getCount()).isEqualTo(iterations * 2);
  }

  private static WeakReference<Object> getUncheckedAsWeakReference(
      LoadingCache<Object, Object> cache, Object key) {
    return new WeakReference<>(cache.getUnchecked(key));
  }

  private static WeakReference<Object> getAsWeakReference(Map<Object, Object> map, Object key) {
    return new WeakReference<>(map.get(key));
  }

  public void testReloadAfterSimulatedValueReclamation() {
    CountingLoader countingLoader = new CountingLoader();
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder().concurrencyLevel(1).weakValues().build(countingLoader);

    Object key = new Object();
    assertThat(cache.getUnchecked(key)).isNotNull();

    CacheTesting.simulateValueReclamation(cache, key);

    // this blocks if computation can't deal with partially-collected values
    assertThat(cache.getUnchecked(key)).isNotNull();
    assertThat(cache.size()).isEqualTo(1);
    assertThat(countingLoader.getCount()).isEqualTo(2);

    CacheTesting.simulateValueReclamation(cache, key);
    cache.refresh(key);
    checkNothingLogged();
    assertThat(cache.size()).isEqualTo(1);
    assertThat(countingLoader.getCount()).isEqualTo(3);
  }

  public void testReloadAfterSimulatedKeyReclamation() {
    CountingLoader countingLoader = new CountingLoader();
    LoadingCache<Object, Object> cache =
        CacheBuilder.newBuilder().concurrencyLevel(1).weakKeys().build(countingLoader);

    Object key = new Object();
    assertThat(cache.getUnchecked(key)).isNotNull();
    assertThat(cache.size()).isEqualTo(1);

    CacheTesting.simulateKeyReclamation(cache, key);

    // this blocks if computation can't deal with partially-collected values
    assertThat(cache.getUnchecked(key)).isNotNull();
    assertThat(countingLoader.getCount()).isEqualTo(2);

    CacheTesting.simulateKeyReclamation(cache, key);
    cache.refresh(key);
    checkNothingLogged();
    assertThat(countingLoader.getCount()).isEqualTo(3);
  }

  /**
   * Make sure LoadingCache correctly wraps ExecutionExceptions and UncheckedExecutionExceptions.
   */
  public void testLoadingExceptionWithCause() {
    Exception cause = new Exception();
    UncheckedExecutionException uee = new UncheckedExecutionException(cause);
    ExecutionException ee = new ExecutionException(cause);

    LoadingCache<Object, Object> cacheUnchecked =
        CacheBuilder.newBuilder().build(exceptionLoader(uee));
    LoadingCache<Object, Object> cacheChecked =
        CacheBuilder.newBuilder().build(exceptionLoader(ee));

    UncheckedExecutionException caughtUee =
        assertThrows(UncheckedExecutionException.class, () -> cacheUnchecked.get(new Object()));
    assertThat(caughtUee).hasCauseThat().isEqualTo(uee);

    caughtUee =
        assertThrows(
            UncheckedExecutionException.class, () -> cacheUnchecked.getUnchecked(new Object()));
    assertThat(caughtUee).hasCauseThat().isEqualTo(uee);

    cacheUnchecked.refresh(new Object());
    checkLoggedCause(uee);

    caughtUee =
        assertThrows(
            UncheckedExecutionException.class, () -> cacheUnchecked.getAll(asList(new Object())));
    assertThat(caughtUee).hasCauseThat().isEqualTo(uee);

    ExecutionException caughtEe =
        assertThrows(ExecutionException.class, () -> cacheChecked.get(new Object()));
    assertThat(caughtEe).hasCauseThat().isEqualTo(ee);

    caughtUee =
        assertThrows(
            UncheckedExecutionException.class, () -> cacheChecked.getUnchecked(new Object()));
    assertThat(caughtUee).hasCauseThat().isEqualTo(ee);

    cacheChecked.refresh(new Object());
    checkLoggedCause(ee);

    caughtEe =
        assertThrows(ExecutionException.class, () -> cacheChecked.getAll(asList(new Object())));
    assertThat(caughtEe).hasCauseThat().isEqualTo(ee);
  }

  public void testBulkLoadingExceptionWithCause() {
    Exception cause = new Exception();
    UncheckedExecutionException uee = new UncheckedExecutionException(cause);
    ExecutionException ee = new ExecutionException(cause);

    LoadingCache<Object, Object> cacheUnchecked =
        CacheBuilder.newBuilder().build(bulkLoader(exceptionLoader(uee)));
    LoadingCache<Object, Object> cacheChecked =
        CacheBuilder.newBuilder().build(bulkLoader(exceptionLoader(ee)));

    UncheckedExecutionException caughtUee =
        assertThrows(
            UncheckedExecutionException.class, () -> cacheUnchecked.getAll(asList(new Object())));
    assertThat(caughtUee).hasCauseThat().isEqualTo(uee);

    ExecutionException caughtEe =
        assertThrows(ExecutionException.class, () -> cacheChecked.getAll(asList(new Object())));
    assertThat(caughtEe).hasCauseThat().isEqualTo(ee);
  }

  public void testConcurrentLoading() throws InterruptedException {
    testConcurrentLoading(CacheBuilder.newBuilder());
  }

  private static void testConcurrentLoading(CacheBuilder<Object, Object> builder)
      throws InterruptedException {
    testConcurrentLoadingDefault(builder);
    testConcurrentLoadingNull(builder);
    testConcurrentLoadingUncheckedException(builder);
    testConcurrentLoadingCheckedException(builder);
  }

  public void testConcurrentExpirationLoading() throws InterruptedException {
    testConcurrentLoading(CacheBuilder.newBuilder().expireAfterWrite(10, SECONDS));
  }

  /**
   * On a successful concurrent computation, only one thread does the work, but all the threads get
   * the same result.
   */
  private static void testConcurrentLoadingDefault(CacheBuilder<Object, Object> builder)
      throws InterruptedException {

    int count = 10;
    AtomicInteger callCount = new AtomicInteger();
    CountDownLatch startSignal = new CountDownLatch(count + 1);
    Object result = new Object();

    LoadingCache<String, Object> cache =
        builder.build(
            new CacheLoader<String, Object>() {
              @Override
              public Object load(String key) throws InterruptedException {
                callCount.incrementAndGet();
                startSignal.await();
                return result;
              }
            });

    List<Object> resultArray = doConcurrentGet(cache, "bar", count, startSignal);

    assertThat(callCount.get()).isEqualTo(1);
    for (int i = 0; i < count; i++) {
      assertWithMessage("result(%s) didn't match expected", i)
          .that(resultArray.get(i))
          .isSameInstanceAs(result);
    }
  }

  /**
   * On a concurrent computation that returns null, all threads should get an
   * InvalidCacheLoadException, with the loader only called once. The result should not be cached (a
   * later request should call the loader again).
   */
  private static void testConcurrentLoadingNull(CacheBuilder<Object, Object> builder)
      throws InterruptedException {

    int count = 10;
    AtomicInteger callCount = new AtomicInteger();
    CountDownLatch startSignal = new CountDownLatch(count + 1);

    LoadingCache<String, String> cache =
        builder.build(
            new CacheLoader<String, String>() {
              @Override
              @SuppressWarnings("CacheLoaderNull") // test of broken user implementation
              public @Nullable String load(String key) throws InterruptedException {
                callCount.incrementAndGet();
                startSignal.await();
                return null;
              }
            });

    List<Object> result = doConcurrentGet(cache, "bar", count, startSignal);

    assertThat(callCount.get()).isEqualTo(1);
    for (int i = 0; i < count; i++) {
      assertThat(result.get(i)).isInstanceOf(InvalidCacheLoadException.class);
    }

    // subsequent calls should call the loader again, not get the old exception
    assertThrows(InvalidCacheLoadException.class, () -> cache.getUnchecked("bar"));
    assertThat(callCount.get()).isEqualTo(2);
  }

  /**
   * On a concurrent computation that throws an unchecked exception, all threads should get the
   * (wrapped) exception, with the loader called only once. The result should not be cached (a later
   * request should call the loader again).
   */
  private static void testConcurrentLoadingUncheckedException(CacheBuilder<Object, Object> builder)
      throws InterruptedException {

    int count = 10;
    AtomicInteger callCount = new AtomicInteger();
    CountDownLatch startSignal = new CountDownLatch(count + 1);
    RuntimeException e = new RuntimeException();

    LoadingCache<String, String> cache =
        builder.build(
            new CacheLoader<String, String>() {
              @Override
              public String load(String key) throws InterruptedException {
                callCount.incrementAndGet();
                startSignal.await();
                throw e;
              }
            });

    List<Object> result = doConcurrentGet(cache, "bar", count, startSignal);

    assertThat(callCount.get()).isEqualTo(1);
    for (int i = 0; i < count; i++) {
      // doConcurrentGet alternates between calling getUnchecked and calling get, but an unchecked
      // exception thrown by the loader is always wrapped as an UncheckedExecutionException.
      assertThat(result.get(i)).isInstanceOf(UncheckedExecutionException.class);
      assertThat((UncheckedExecutionException) result.get(i)).hasCauseThat().isEqualTo(e);
    }

    // subsequent calls should call the loader again, not get the old exception
    assertThrows(UncheckedExecutionException.class, () -> cache.getUnchecked("bar"));
    assertThat(callCount.get()).isEqualTo(2);
  }

  /**
   * On a concurrent computation that throws a checked exception, all threads should get the
   * (wrapped) exception, with the loader called only once. The result should not be cached (a later
   * request should call the loader again).
   */
  private static void testConcurrentLoadingCheckedException(CacheBuilder<Object, Object> builder)
      throws InterruptedException {

    int count = 10;
    AtomicInteger callCount = new AtomicInteger();
    CountDownLatch startSignal = new CountDownLatch(count + 1);
    IOException e = new IOException();

    LoadingCache<String, String> cache =
        builder.build(
            new CacheLoader<String, String>() {
              @Override
              public String load(String key) throws IOException, InterruptedException {
                callCount.incrementAndGet();
                startSignal.await();
                throw e;
              }
            });

    List<Object> result = doConcurrentGet(cache, "bar", count, startSignal);

    assertThat(callCount.get()).isEqualTo(1);
    for (int i = 0; i < count; i++) {
      // doConcurrentGet alternates between calling getUnchecked and calling get. If we call get(),
      // we should get an ExecutionException; if we call getUnchecked(), we should get an
      // UncheckedExecutionException.
      int mod = i % 3;
      if (mod == 0 || mod == 2) {
        assertThat(result.get(i)).isInstanceOf(ExecutionException.class);
        assertThat((ExecutionException) result.get(i)).hasCauseThat().isEqualTo(e);
      } else {
        assertThat(result.get(i)).isInstanceOf(UncheckedExecutionException.class);
        assertThat((UncheckedExecutionException) result.get(i)).hasCauseThat().isEqualTo(e);
      }
    }

    // subsequent calls should call the loader again, not get the old exception
    assertThrows(UncheckedExecutionException.class, () -> cache.getUnchecked("bar"));
    assertThat(callCount.get()).isEqualTo(2);
  }

  /**
   * Test-helper method that performs {@code nThreads} concurrent calls to {@code cache.get(key)} or
   * {@code cache.getUnchecked(key)}, and returns a List containing each of the results. The result
   * for any given call to {@code cache.get} or {@code cache.getUnchecked} is the value returned, or
   * the exception thrown.
   *
   * <p>As we iterate from {@code 0} to {@code nThreads}, threads with an even index will call
   * {@code getUnchecked}, and threads with an odd index will call {@code get}. If the cache throws
   * exceptions, this difference may be visible in the returned List.
   */
  @SuppressWarnings("ThreadPriorityCheck") // TODO(b/175898629): Consider onSpinWait.
  private static <K> List<Object> doConcurrentGet(
      LoadingCache<K, ?> cache, K key, int nThreads, CountDownLatch gettersStartedSignal)
      throws InterruptedException {

    AtomicReferenceArray<Object> result = new AtomicReferenceArray<>(nThreads);
    CountDownLatch gettersComplete = new CountDownLatch(nThreads);
    for (int i = 0; i < nThreads; i++) {
      int index = i;
      Thread thread =
          new Thread(() -> {
            gettersStartedSignal.countDown();
            Object value = null;
            try {
              int mod = index % 3;
              if (mod == 0) {
                value = cache.get(key);
              } else if (mod == 1) {
                value = cache.getUnchecked(key);
              } else {
                cache.refresh(key);
                value = cache.get(key);
              }
              result.set(index, value);
            } catch (Throwable t) {
              result.set(index, t);
            }
            gettersComplete.countDown();
          });
      thread.start();
      // we want to wait until each thread is WAITING - one thread waiting inside CacheLoader.load
      // (in startSignal.await()), and the others waiting for that thread's result.
      while (thread.isAlive() && thread.getState() != Thread.State.WAITING) {
        Thread.yield();
      }
    }
    gettersStartedSignal.countDown();
    gettersComplete.await();

    List<Object> resultList = newArrayListWithExpectedSize(nThreads);
    for (int i = 0; i < nThreads; i++) {
      resultList.add(result.get(i));
    }
    return resultList;
  }

  public void testAsMapDuringLoading() throws InterruptedException {
    CountDownLatch getStartedSignal = new CountDownLatch(2);
    CountDownLatch letGetFinishSignal = new CountDownLatch(1);
    CountDownLatch getFinishedSignal = new CountDownLatch(2);
    String getKey = "get";
    String refreshKey = "refresh";
    String suffix = "Suffix";

    CacheLoader<String, String> computeFunction =
        new CacheLoader<String, String>() {
          @Override
          public String load(String key) throws InterruptedException {
            getStartedSignal.countDown();
            letGetFinishSignal.await();
            return key + suffix;
          }
        };

    LoadingCache<String, String> cache = CacheBuilder.newBuilder().build(computeFunction);
    ConcurrentMap<String, String> map = cache.asMap();
    map.put(refreshKey, refreshKey);
    assertThat(map).hasSize(1);
    assertThat(map.containsKey(getKey)).isFalse();
    assertThat(map.get(refreshKey)).isSameInstanceAs(refreshKey);

    new Thread() {
      @Override
      public void run() {
        cache.getUnchecked(getKey);
        getFinishedSignal.countDown();
      }
    }.start();
    new Thread() {
      @Override
      public void run() {
        cache.refresh(refreshKey);
        getFinishedSignal.countDown();
      }
    }.start();

    getStartedSignal.await();

    // computation is in progress; asMap shouldn't have changed
    assertThat(map).hasSize(1);
    assertThat(map.containsKey(getKey)).isFalse();
    assertThat(map.get(refreshKey)).isSameInstanceAs(refreshKey);

    // let computation complete
    letGetFinishSignal.countDown();
    getFinishedSignal.await();
    checkNothingLogged();

    // asMap view should have been updated
    assertThat(cache.size()).isEqualTo(2);
    assertThat(map.get(getKey)).isEqualTo(getKey + suffix);
    assertThat(map.get(refreshKey)).isEqualTo(refreshKey + suffix);
  }

  public void testInvalidateDuringLoading() throws InterruptedException {
    // computation starts; invalidate() is called on the key being computed, computation finishes
    CountDownLatch computationStarted = new CountDownLatch(2);
    CountDownLatch letGetFinishSignal = new CountDownLatch(1);
    CountDownLatch getFinishedSignal = new CountDownLatch(2);
    String getKey = "get";
    String refreshKey = "refresh";
    String suffix = "Suffix";

    CacheLoader<String, String> computeFunction =
        new CacheLoader<String, String>() {
          @Override
          public String load(String key) throws InterruptedException {
            computationStarted.countDown();
            letGetFinishSignal.await();
            return key + suffix;
          }
        };

    LoadingCache<String, String> cache = CacheBuilder.newBuilder().build(computeFunction);
    ConcurrentMap<String, String> map = cache.asMap();
    map.put(refreshKey, refreshKey);

    new Thread() {
      @Override
      public void run() {
        cache.getUnchecked(getKey);
        getFinishedSignal.countDown();
      }
    }.start();
    new Thread() {
      @Override
      public void run() {
        cache.refresh(refreshKey);
        getFinishedSignal.countDown();
      }
    }.start();

    computationStarted.await();
    cache.invalidate(getKey);
    cache.invalidate(refreshKey);
    assertThat(map.containsKey(getKey)).isFalse();
    assertThat(map.containsKey(refreshKey)).isFalse();

    // let computation complete
    letGetFinishSignal.countDown();
    getFinishedSignal.await();
    checkNothingLogged();

    // results should be visible
    assertThat(cache.size()).isEqualTo(2);
    assertThat(map.get(getKey)).isEqualTo(getKey + suffix);
    assertThat(map.get(refreshKey)).isEqualTo(refreshKey + suffix);
    assertThat(cache.size()).isEqualTo(2);
  }

  public void testInvalidateAndReloadDuringLoading() throws InterruptedException {
    // computation starts; clear() is called, computation finishes
    CountDownLatch computationStarted = new CountDownLatch(2);
    CountDownLatch letGetFinishSignal = new CountDownLatch(1);
    CountDownLatch getFinishedSignal = new CountDownLatch(4);
    String getKey = "get";
    String refreshKey = "refresh";
    String suffix = "Suffix";

    CacheLoader<String, String> computeFunction =
        new CacheLoader<String, String>() {
          @Override
          public String load(String key) throws InterruptedException {
            computationStarted.countDown();
            letGetFinishSignal.await();
            return key + suffix;
          }
        };

    LoadingCache<String, String> cache = CacheBuilder.newBuilder().build(computeFunction);
    ConcurrentMap<String, String> map = cache.asMap();
    map.put(refreshKey, refreshKey);

    new Thread() {
      @Override
      public void run() {
        cache.getUnchecked(getKey);
        getFinishedSignal.countDown();
      }
    }.start();
    new Thread() {
      @Override
      public void run() {
        cache.refresh(refreshKey);
        getFinishedSignal.countDown();
      }
    }.start();

    computationStarted.await();
    cache.invalidate(getKey);
    cache.invalidate(refreshKey);
    assertThat(map.containsKey(getKey)).isFalse();
    assertThat(map.containsKey(refreshKey)).isFalse();

    // start new computations
    new Thread() {
      @Override
      public void run() {
        cache.getUnchecked(getKey);
        getFinishedSignal.countDown();
      }
    }.start();
    new Thread() {
      @Override
      public void run() {
        cache.refresh(refreshKey);
        getFinishedSignal.countDown();
      }
    }.start();

    // let computation complete
    letGetFinishSignal.countDown();
    getFinishedSignal.await();
    checkNothingLogged();

    // results should be visible
    assertThat(cache.size()).isEqualTo(2);
    assertThat(map.get(getKey)).isEqualTo(getKey + suffix);
    assertThat(map.get(refreshKey)).isEqualTo(refreshKey + suffix);
  }

  @SuppressWarnings("ThreadPriorityCheck") // doing our best to test for races
  public void testExpandDuringLoading() throws InterruptedException {
    int count = 3;
    AtomicInteger callCount = new AtomicInteger();
    // tells the computing thread when to start computing
    CountDownLatch computeSignal = new CountDownLatch(1);
    // tells the main thread when computation is pending
    CountDownLatch secondSignal = new CountDownLatch(1);
    // tells the main thread when the second get has started
    CountDownLatch thirdSignal = new CountDownLatch(1);
    // tells the main thread when the third get has started
    CountDownLatch fourthSignal = new CountDownLatch(1);
    // tells the test when all gets have returned
    CountDownLatch doneSignal = new CountDownLatch(count);

    CacheLoader<String, String> computeFunction =
        new CacheLoader<String, String>() {
          @Override
          public String load(String key) throws InterruptedException {
            callCount.incrementAndGet();
            secondSignal.countDown();
            computeSignal.await();
            return key + "foo";
          }
        };

    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder().weakKeys().build(computeFunction);

    AtomicReferenceArray<String> result = new AtomicReferenceArray<>(count);

    String key = "bar";

    // start computing thread
    new Thread() {
      @Override
      public void run() {
        result.set(0, cache.getUnchecked(key));
        doneSignal.countDown();
      }
    }.start();

    // wait for computation to start
    secondSignal.await();

    // start waiting thread
    new Thread() {
      @Override
      public void run() {
        thirdSignal.countDown();
        result.set(1, cache.getUnchecked(key));
        doneSignal.countDown();
      }
    }.start();

    // give the second get a chance to run; it is okay for this to be racy
    // as the end result should be the same either way
    thirdSignal.await();
    Thread.yield();

    // Expand!
    CacheTesting.forceExpandSegment(cache, key);

    // start another waiting thread
    new Thread() {
      @Override
      public void run() {
        fourthSignal.countDown();
        result.set(2, cache.getUnchecked(key));
        doneSignal.countDown();
      }
    }.start();

    // give the third get a chance to run; it is okay for this to be racy
    // as the end result should be the same either way
    fourthSignal.await();
    Thread.yield();

    // let computation finish
    computeSignal.countDown();
    doneSignal.await();

    assertThat(callCount.get()).isEqualTo(1);
    assertThat(result.get(0)).isEqualTo("barfoo");
    assertThat(result.get(1)).isEqualTo("barfoo");
    assertThat(result.get(2)).isEqualTo("barfoo");
    assertThat(cache.getUnchecked(key)).isEqualTo("barfoo");
  }

  // Test ignored because it is extremely flaky in CI builds
  @SuppressWarnings("ThreadPriorityCheck") // doing our best to test for races
  public void
      ignoreTestExpandDuringRefresh()
      throws InterruptedException {
    AtomicInteger callCount = new AtomicInteger();
    // tells the computing thread when to start computing
    CountDownLatch computeSignal = new CountDownLatch(1);
    // tells the main thread when computation is pending
    CountDownLatch secondSignal = new CountDownLatch(1);
    // tells the main thread when the second get has started
    CountDownLatch thirdSignal = new CountDownLatch(1);
    // tells the main thread when the third get has started
    CountDownLatch fourthSignal = new CountDownLatch(1);
    // tells the test when all gets have returned
    CountDownLatch doneSignal = new CountDownLatch(3);
    String suffix = "Suffix";

    CacheLoader<String, String> computeFunction =
        new CacheLoader<String, String>() {
          @Override
          public String load(String key) throws InterruptedException {
            callCount.incrementAndGet();
            secondSignal.countDown();
            computeSignal.await();
            return key + suffix;
          }
        };

    AtomicReferenceArray<String> result = new AtomicReferenceArray<>(2);

    LoadingCache<String, String> cache = CacheBuilder.newBuilder().build(computeFunction);
    String key = "bar";
    cache.asMap().put(key, key);

    // start computing thread
    new Thread() {
      @Override
      public void run() {
        cache.refresh(key);
        doneSignal.countDown();
      }
    }.start();

    // wait for computation to start
    secondSignal.await();
    checkNothingLogged();

    // start waiting thread
    new Thread() {
      @Override
      public void run() {
        thirdSignal.countDown();
        result.set(0, cache.getUnchecked(key));
        doneSignal.countDown();
      }
    }.start();

    // give the second get a chance to run; it is okay for this to be racy
    // as the end result should be the same either way
    thirdSignal.await();
    Thread.yield();

    // Expand!
    CacheTesting.forceExpandSegment(cache, key);

    // start another waiting thread
    new Thread() {
      @Override
      public void run() {
        fourthSignal.countDown();
        result.set(1, cache.getUnchecked(key));
        doneSignal.countDown();
      }
    }.start();

    // give the third get a chance to run; it is okay for this to be racy
    // as the end result should be the same either way
    fourthSignal.await();
    Thread.yield();

    // let computation finish
    computeSignal.countDown();
    doneSignal.await();

    assertThat(callCount.get()).isEqualTo(1);
    assertThat(result.get(0)).isEqualTo(key);
    assertThat(result.get(1)).isEqualTo(key);
    assertThat(cache.getUnchecked(key)).isEqualTo(key + suffix);
  }

  public void testWaitForLoadingValueDoesNotReturnBeforeStoreLoadedValuePublishes()
      throws Exception {
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadFinish = new CountDownLatch(1);
    CountDownLatch inWeigher = new CountDownLatch(1);
    CountDownLatch allowStoreFinish = new CountDownLatch(1);
    AtomicInteger loadCount = new AtomicInteger();

    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(100)
            .recordStats()
            .weigher((String key, String value) -> {
              inWeigher.countDown();
              try {
                assertThat(allowStoreFinish.await(5, SECONDS)).isTrue();
              } catch (InterruptedException e) {
                throw new AssertionError(e);
              }
              return 1;
            })
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String key) throws InterruptedException {
                    loadCount.incrementAndGet();
                    loadStarted.countDown();
                    assertThat(allowLoadFinish.await(5, SECONDS)).isTrue();
                    return "v1";
                  }
                });

    AtomicReference<Throwable> t1Error = new AtomicReference<>();
    CountDownLatch t1Done = new CountDownLatch(1);
    Thread t1 =
        new Thread(() -> {
          try {
            assertThat(cache.get("k")).isEqualTo("v1");
          } catch (Throwable t) {
            t1Error.set(t);
          } finally {
            t1Done.countDown();
          }
        });

    AtomicReference<String> t2Value = new AtomicReference<>();
    AtomicReference<String> t2ImmediateGetIfPresent = new AtomicReference<>();
    AtomicInteger t2ImmediateSize = new AtomicInteger(-1);
    AtomicReference<Throwable> t2Error = new AtomicReference<>();
    CountDownLatch t2Done = new CountDownLatch(1);
    Thread t2 =
        new Thread(() -> {
          try {
            t2Value.set(cache.get("k"));
            t2ImmediateGetIfPresent.set(cache.getIfPresent("k"));
            t2ImmediateSize.set((int) cache.size());
          } catch (Throwable t) {
            t2Error.set(t);
          } finally {
            t2Done.countDown();
          }
        });

    try {
      t1.start();
      assertThat(loadStarted.await(5, SECONDS)).isTrue();

      t2.start();
      awaitWaiting(t2);

      allowLoadFinish.countDown();
      assertThat(inWeigher.await(5, SECONDS)).isTrue();

      // storeLoadedValue has not yet updated table/count; waitForLoadingValue must still block.
      assertThat(t2Done.await(50, MILLISECONDS)).isFalse();
      assertThat(cache.asMap().containsKey("k")).isFalse();

      allowStoreFinish.countDown();
      assertThat(t1Done.await(5, SECONDS)).isTrue();
      assertThat(t2Done.await(5, SECONDS)).isTrue();
    } finally {
      allowLoadFinish.countDown();
      allowStoreFinish.countDown();
      t1.join(5000);
      t2.join(5000);
    }

    assertThat(t1Error.get()).isNull();
    assertThat(t2Error.get()).isNull();
    assertThat(loadCount.get()).isEqualTo(1);
    assertThat(t2Value.get()).isEqualTo("v1");
    assertThat(t2ImmediateGetIfPresent.get()).isEqualTo("v1");
    assertThat(t2ImmediateSize.get()).isEqualTo(1);
    assertThat(cache.stats().loadSuccessCount()).isEqualTo(1);
    assertThat(cache.stats().missCount()).isEqualTo(2);
  }

  public void testWaitForLoadingValueReturnsBeforeRemovalListenerRuns() throws Exception {
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadFinish = new CountDownLatch(1);
    CountDownLatch inRemovalListener = new CountDownLatch(1);
    CountDownLatch allowRemovalListenerFinish = new CountDownLatch(1);

    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumSize(1)
            .removalListener((RemovalNotification<String, String> notification) -> {
              if (Objects.equals(notification.getKey(), "k1")) {
                inRemovalListener.countDown();
                try {
                  assertThat(allowRemovalListenerFinish.await(5, SECONDS)).isTrue();
                } catch (InterruptedException e) {
                  throw new AssertionError(e);
                }
              }
            })
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String key) throws InterruptedException {
                    if (key.equals("k2")) {
                      loadStarted.countDown();
                      assertThat(allowLoadFinish.await(5, SECONDS)).isTrue();
                      return "v2";
                    }
                    return "v1";
                  }
                });

    assertThat(cache.get("k1")).isEqualTo("v1");

    AtomicReference<Throwable> t1Error = new AtomicReference<>();
    CountDownLatch t1Done = new CountDownLatch(1);
    Thread t1 =
        new Thread(() -> {
          try {
            assertThat(cache.get("k2")).isEqualTo("v2");
          } catch (Throwable t) {
            t1Error.set(t);
          } finally {
            t1Done.countDown();
          }
        });

    AtomicReference<String> t2Value = new AtomicReference<>();
    AtomicReference<String> t2ImmediateGetIfPresent = new AtomicReference<>();
    AtomicInteger t2ImmediateSize = new AtomicInteger(-1);
    AtomicReference<Throwable> t2Error = new AtomicReference<>();
    CountDownLatch t2Done = new CountDownLatch(1);
    Thread t2 =
        new Thread(() -> {
          try {
            t2Value.set(cache.get("k2"));
            t2ImmediateGetIfPresent.set(cache.getIfPresent("k2"));
            t2ImmediateSize.set((int) cache.size());
          } catch (Throwable t) {
            t2Error.set(t);
          } finally {
            t2Done.countDown();
          }
        });

    try {
      t1.start();
      assertThat(loadStarted.await(5, SECONDS)).isTrue();

      t2.start();
      awaitWaiting(t2);

      allowLoadFinish.countDown();
      assertThat(inRemovalListener.await(5, SECONDS)).isTrue();

      // Waiter must unblock after table/count publication without stalling behind RemovalListener.
      assertThat(t2Done.await(5, SECONDS)).isTrue();
      assertThat(t2Error.get()).isNull();
      assertThat(t2Value.get()).isEqualTo("v2");
      assertThat(t2ImmediateGetIfPresent.get()).isEqualTo("v2");
      assertThat(t2ImmediateSize.get()).isEqualTo(1);

      allowRemovalListenerFinish.countDown();
      assertThat(t1Done.await(5, SECONDS)).isTrue();
      assertThat(t1Error.get()).isNull();
    } finally {
      allowLoadFinish.countDown();
      allowRemovalListenerFinish.countDown();
      t1.join(5000);
      t2.join(5000);
    }
  }

  public void testWaitForLoadingValueDoesNotWakeBeforeFailedLoadRemoved() throws Exception {
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadFail = new CountDownLatch(1);
    AtomicInteger attempts = new AtomicInteger();
    RuntimeException failure = new RuntimeException("boom");

    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .recordStats()
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String key) throws InterruptedException {
                    if (attempts.incrementAndGet() == 1) {
                      loadStarted.countDown();
                      assertThat(allowLoadFail.await(5, SECONDS)).isTrue();
                      throw failure;
                    }
                    return "recovered";
                  }
                });

    // Seed segment so count != 0 and retry exercises the lock-free Segment.get lookup path.
    cache.put("seed", "seedVal");
    Segment<String, String> segment = CacheTesting.toLocalCache(cache).segments[0];

    AtomicReference<Throwable> t1Caught = new AtomicReference<>();
    CountDownLatch t1Done = new CountDownLatch(1);
    Thread t1 =
        new Thread(() -> {
          try {
            cache.get("k");
          } catch (Throwable t) {
            t1Caught.set(t);
          } finally {
            t1Done.countDown();
          }
        });

    AtomicReference<Throwable> t2Caught = new AtomicReference<>();
    AtomicReference<String> t2RetryValue = new AtomicReference<>();
    AtomicReference<Throwable> t2Unexpected = new AtomicReference<>();
    CountDownLatch t2Done = new CountDownLatch(1);
    Thread t2 =
        new Thread(() -> {
          try {
            cache.get("k");
          } catch (Throwable t) {
            t2Caught.set(t);
          }
          try {
            t2RetryValue.set(cache.get("k"));
          } catch (Throwable t) {
            t2Unexpected.set(t);
          } finally {
            t2Done.countDown();
          }
        });

    try {
      t1.start();
      assertThat(loadStarted.await(5, SECONDS)).isTrue();

      t2.start();
      awaitWaiting(t2);

      segment.lock();
      try {
        allowLoadFail.countDown();

        // removeLoadingValue cannot acquire segment lock yet; t2 must not wake early and retry.
        assertThat(t2Done.await(50, MILLISECONDS)).isFalse();
      } finally {
        segment.unlock();
      }

      assertThat(t1Done.await(5, SECONDS)).isTrue();
      assertThat(t2Done.await(5, SECONDS)).isTrue();
    } finally {
      allowLoadFail.countDown();
      t1.join(5000);
      t2.join(5000);
    }

    assertThat(t2Unexpected.get()).isNull();
    assertThat(t1Caught.get()).isInstanceOf(UncheckedExecutionException.class);
    assertThat(t1Caught.get()).hasCauseThat().isSameInstanceAs(failure);
    assertThat(t2Caught.get()).isInstanceOf(UncheckedExecutionException.class);
    assertThat(t2Caught.get()).hasCauseThat().isSameInstanceAs(failure);
    assertThat(t2RetryValue.get()).isEqualTo("recovered");
    assertThat(attempts.get()).isEqualTo(2);
    assertThat(cache.stats().loadExceptionCount()).isEqualTo(1);
    assertThat(cache.stats().loadSuccessCount()).isEqualTo(1);
    assertThat(cache.stats().missCount()).isEqualTo(3);
  }

  public void testWaitForLoadingValueDoesNotWakeBeforeNullLoadRemoved() throws Exception {
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadFinish = new CountDownLatch(1);
    AtomicInteger attempts = new AtomicInteger();

    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .recordStats()
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  @SuppressWarnings("CacheLoaderNull") // test of broken user implementation
                  public @Nullable String load(String key) throws InterruptedException {
                    if (attempts.incrementAndGet() == 1) {
                      loadStarted.countDown();
                      assertThat(allowLoadFinish.await(5, SECONDS)).isTrue();
                      return null;
                    }
                    return "recovered";
                  }
                });

    cache.put("seed", "seedVal");
    Segment<String, String> segment = CacheTesting.toLocalCache(cache).segments[0];

    AtomicReference<Throwable> t1Caught = new AtomicReference<>();
    CountDownLatch t1Done = new CountDownLatch(1);
    Thread t1 =
        new Thread(() -> {
          try {
            cache.get("k");
          } catch (Throwable t) {
            t1Caught.set(t);
          } finally {
            t1Done.countDown();
          }
        });

    AtomicReference<Throwable> t2Caught = new AtomicReference<>();
    AtomicReference<String> t2RetryValue = new AtomicReference<>();
    AtomicReference<Throwable> t2Unexpected = new AtomicReference<>();
    CountDownLatch t2Done = new CountDownLatch(1);
    Thread t2 =
        new Thread(() -> {
          try {
            cache.get("k");
          } catch (Throwable t) {
            t2Caught.set(t);
          }
          try {
            t2RetryValue.set(cache.get("k"));
          } catch (Throwable t) {
            t2Unexpected.set(t);
          } finally {
            t2Done.countDown();
          }
        });

    try {
      t1.start();
      assertThat(loadStarted.await(5, SECONDS)).isTrue();

      t2.start();
      awaitWaiting(t2);

      segment.lock();
      try {
        allowLoadFinish.countDown();

        assertThat(t2Done.await(50, MILLISECONDS)).isFalse();
      } finally {
        segment.unlock();
      }

      assertThat(t1Done.await(5, SECONDS)).isTrue();
      assertThat(t2Done.await(5, SECONDS)).isTrue();
    } finally {
      allowLoadFinish.countDown();
      t1.join(5000);
      t2.join(5000);
    }

    assertThat(t2Unexpected.get()).isNull();
    assertThat(t1Caught.get()).isInstanceOf(InvalidCacheLoadException.class);
    assertThat(t2Caught.get()).isInstanceOf(InvalidCacheLoadException.class);
    assertThat(t2RetryValue.get()).isEqualTo("recovered");
    assertThat(attempts.get()).isEqualTo(2);
    assertThat(cache.stats().loadExceptionCount()).isEqualTo(1);
    assertThat(cache.stats().loadSuccessCount()).isEqualTo(1);
  }

  public void testWaitForLoadingValueWhenStoreLoadedValueThrowsFromWeigher() throws Exception {
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadFinish = new CountDownLatch(1);
    AtomicInteger loadAttempts = new AtomicInteger();
    RuntimeException weigherFailure = new RuntimeException("weigher boom");

    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(10)
            .weigher((String key, String value) -> {
              if (value.equals("v1")) {
                throw weigherFailure;
              }
              return 1;
            })
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String key) throws InterruptedException {
                    if (loadAttempts.incrementAndGet() == 1) {
                      loadStarted.countDown();
                      assertThat(allowLoadFinish.await(5, SECONDS)).isTrue();
                      return "v1";
                    }
                    return "v2";
                  }
                });

    cache.put("seed", "seedVal");

    AtomicReference<Throwable> t1Caught = new AtomicReference<>();
    CountDownLatch t1Done = new CountDownLatch(1);
    Thread t1 =
        new Thread(() -> {
          try {
            cache.get("k");
          } catch (Throwable t) {
            t1Caught.set(t);
          } finally {
            t1Done.countDown();
          }
        });

    AtomicReference<Throwable> t2Caught = new AtomicReference<>();
    AtomicReference<String> t2RetryValue = new AtomicReference<>();
    AtomicReference<Throwable> t2Unexpected = new AtomicReference<>();
    CountDownLatch t2Done = new CountDownLatch(1);
    Thread t2 =
        new Thread(() -> {
          try {
            cache.get("k");
          } catch (Throwable t) {
            t2Caught.set(t);
          }
          try {
            t2RetryValue.set(cache.get("k"));
          } catch (Throwable t) {
            t2Unexpected.set(t);
          } finally {
            t2Done.countDown();
          }
        });

    try {
      t1.start();
      assertThat(loadStarted.await(5, SECONDS)).isTrue();

      t2.start();
      awaitWaiting(t2);

      allowLoadFinish.countDown();
      assertThat(t1Done.await(5, SECONDS)).isTrue();
      assertThat(t2Done.await(5, SECONDS)).isTrue();
    } finally {
      allowLoadFinish.countDown();
      t1.join(5000);
      t2.join(5000);
    }

    assertThat(t2Unexpected.get()).isNull();
    assertThat(t1Caught.get()).isSameInstanceAs(weigherFailure);
    assertThat(t2Caught.get()).isInstanceOf(UncheckedExecutionException.class);
    assertThat(t2Caught.get()).hasCauseThat().isSameInstanceAs(weigherFailure);
    assertThat(t2RetryValue.get()).isEqualTo("v2");
    assertThat(cache.getIfPresent("k")).isEqualTo("v2");
    assertThat(loadAttempts.get()).isEqualTo(2);
  }

  public void testWaitForLoadingValueRacingWithPutOnEmptySegmentPublishesCount() throws Exception {
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadFinish = new CountDownLatch(1);

    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String key) throws InterruptedException {
                    loadStarted.countDown();
                    assertThat(allowLoadFinish.await(5, SECONDS)).isTrue();
                    return "fromLoad";
                  }
                });

    AtomicReference<Throwable> t1Error = new AtomicReference<>();
    CountDownLatch t1Done = new CountDownLatch(1);
    Thread t1 =
        new Thread(() -> {
          try {
            assertThat(cache.get("k")).isEqualTo("fromLoad");
          } catch (Throwable t) {
            t1Error.set(t);
          } finally {
            t1Done.countDown();
          }
        });

    AtomicReference<String> t2Value = new AtomicReference<>();
    AtomicReference<String> t2ImmediateGetIfPresent = new AtomicReference<>();
    AtomicInteger t2ImmediateSize = new AtomicInteger(-1);
    AtomicReference<Throwable> t2Error = new AtomicReference<>();
    CountDownLatch t2Done = new CountDownLatch(1);
    Thread t2 =
        new Thread(() -> {
          try {
            t2Value.set(cache.get("k"));
            t2ImmediateGetIfPresent.set(cache.getIfPresent("k"));
            t2ImmediateSize.set((int) cache.size());
          } catch (Throwable t) {
            t2Error.set(t);
          } finally {
            t2Done.countDown();
          }
        });

    try {
      t1.start();
      assertThat(loadStarted.await(5, SECONDS)).isTrue();

      t2.start();
      awaitWaiting(t2);

      // Segment count is 0 while loading; putIfAbsent must increment count before unblocking t2.
      assertThat(cache.asMap().putIfAbsent("k", "fromPut")).isNull();
      assertThat(t2Done.await(5, SECONDS)).isTrue();

      allowLoadFinish.countDown();
      assertThat(t1Done.await(5, SECONDS)).isTrue();
    } finally {
      allowLoadFinish.countDown();
      t1.join(5000);
      t2.join(5000);
    }

    assertThat(t1Error.get()).isNull();
    assertThat(t2Error.get()).isNull();
    assertThat(t2Value.get()).isEqualTo("fromPut");
    assertThat(t2ImmediateGetIfPresent.get()).isEqualTo("fromPut");
    assertThat(t2ImmediateSize.get()).isEqualTo(1);
    checkNothingLogged();
  }

  public void testWaitForLoadingValueRacingWithPutReturnsBeforeRemovalListener() throws Exception {
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadFinish = new CountDownLatch(1);
    CountDownLatch inRemovalListener = new CountDownLatch(1);
    CountDownLatch allowRemovalListenerFinish = new CountDownLatch(1);

    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumSize(1)
            .removalListener((RemovalNotification<String, String> notification) -> {
              if (Objects.equals(notification.getKey(), "other")) {
                inRemovalListener.countDown();
                try {
                  assertThat(allowRemovalListenerFinish.await(5, SECONDS)).isTrue();
                } catch (InterruptedException e) {
                  throw new AssertionError(e);
                }
              }
            })
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String key) throws InterruptedException {
                    loadStarted.countDown();
                    assertThat(allowLoadFinish.await(5, SECONDS)).isTrue();
                    return "fromLoad";
                  }
                });

    AtomicReference<Throwable> t1Error = new AtomicReference<>();
    CountDownLatch t1Done = new CountDownLatch(1);
    Thread t1 =
        new Thread(() -> {
          try {
            assertThat(cache.get("k")).isEqualTo("fromLoad");
          } catch (Throwable t) {
            t1Error.set(t);
          } finally {
            t1Done.countDown();
          }
        });

    AtomicReference<String> t2Value = new AtomicReference<>();
    AtomicReference<String> t2ImmediateGetIfPresent = new AtomicReference<>();
    AtomicInteger t2ImmediateSize = new AtomicInteger(-1);
    AtomicReference<Throwable> t2Error = new AtomicReference<>();
    CountDownLatch t2Done = new CountDownLatch(1);
    Thread t2 =
        new Thread(() -> {
          try {
            t2Value.set(cache.get("k"));
            t2ImmediateGetIfPresent.set(cache.getIfPresent("k"));
            t2ImmediateSize.set((int) cache.size());
          } catch (Throwable t) {
            t2Error.set(t);
          } finally {
            t2Done.countDown();
          }
        });

    try {
      t1.start();
      assertThat(loadStarted.await(5, SECONDS)).isTrue();

      t2.start();
      awaitWaiting(t2);

      assertThat(cache.asMap().put("other", "otherVal")).isNull();

      AtomicReference<Throwable> putError = new AtomicReference<>();
      CountDownLatch putDone = new CountDownLatch(1);
      Thread putThread =
          new Thread(() -> {
            try {
              assertThat(cache.asMap().put("k", "fromPut")).isNull();
            } catch (Throwable t) {
              putError.set(t);
            } finally {
              putDone.countDown();
            }
          });
      putThread.start();
      try {
        assertThat(inRemovalListener.await(5, SECONDS)).isTrue();

        // Waiter unblocks after count/table publication even while RemovalListener is blocked.
        assertThat(t2Done.await(5, SECONDS)).isTrue();
        assertThat(t2Error.get()).isNull();
        assertThat(t2Value.get()).isEqualTo("fromPut");
        assertThat(t2ImmediateGetIfPresent.get()).isEqualTo("fromPut");
        assertThat(t2ImmediateSize.get()).isEqualTo(1);

        allowRemovalListenerFinish.countDown();
        assertThat(putDone.await(5, SECONDS)).isTrue();
        assertThat(putError.get()).isNull();

        allowLoadFinish.countDown();
        assertThat(t1Done.await(5, SECONDS)).isTrue();
        assertThat(t1Error.get()).isNull();
      } finally {
        allowRemovalListenerFinish.countDown();
        putThread.join(5000);
      }
    } finally {
      allowLoadFinish.countDown();
      allowRemovalListenerFinish.countDown();
      t1.join(5000);
      t2.join(5000);
    }
    checkNothingLogged();
  }

  public void testWeigherThrowingInPutDoesNotUnblockWaiterPrematurely() throws Exception {
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadFinish = new CountDownLatch(1);
    IllegalStateException weigherFailure = new IllegalStateException("bad weight");

    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(10)
            .weigher((String key, String value) -> {
              if (value.equals("badWeight")) {
                throw weigherFailure;
              }
              return 1;
            })
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String key) throws InterruptedException {
                    loadStarted.countDown();
                    assertThat(allowLoadFinish.await(5, SECONDS)).isTrue();
                    return "fromLoad";
                  }
                });

    AtomicReference<Throwable> t1Error = new AtomicReference<>();
    CountDownLatch t1Done = new CountDownLatch(1);
    Thread t1 =
        new Thread(() -> {
          try {
            assertThat(cache.get("k")).isEqualTo("fromLoad");
          } catch (Throwable t) {
            t1Error.set(t);
          } finally {
            t1Done.countDown();
          }
        });

    AtomicReference<String> t2Value = new AtomicReference<>();
    AtomicReference<Throwable> t2Error = new AtomicReference<>();
    CountDownLatch t2Done = new CountDownLatch(1);
    Thread t2 =
        new Thread(() -> {
          try {
            t2Value.set(cache.get("k"));
          } catch (Throwable t) {
            t2Error.set(t);
          } finally {
            t2Done.countDown();
          }
        });

    try {
      t1.start();
      assertThat(loadStarted.await(5, SECONDS)).isTrue();

      t2.start();
      awaitWaiting(t2);

      ConcurrentMap<String, String> map = cache.asMap();
      IllegalStateException thrown =
          assertThrows(IllegalStateException.class, () -> map.put("k", "badWeight"));
      assertThat(thrown).isSameInstanceAs(weigherFailure);
      assertThat(t2Done.await(50, MILLISECONDS)).isFalse();

      allowLoadFinish.countDown();
      assertThat(t1Done.await(5, SECONDS)).isTrue();
      assertThat(t2Done.await(5, SECONDS)).isTrue();
    } finally {
      allowLoadFinish.countDown();
      t1.join(5000);
      t2.join(5000);
    }

    assertThat(t1Error.get()).isNull();
    assertThat(t2Error.get()).isNull();
    assertThat(t2Value.get()).isEqualTo("fromLoad");
    assertThat(cache.getIfPresent("k")).isEqualTo("fromLoad");
  }

  public void testWaitForLoadingValueRacingWithReplaceReturnsBeforeRemovalListener()
      throws Exception {
    verifyReplaceUnblocksWaiterBeforeRemovalListener(/* conditional= */ true);
    verifyReplaceUnblocksWaiterBeforeRemovalListener(/* conditional= */ false);
  }

  private void verifyReplaceUnblocksWaiterBeforeRemovalListener(boolean conditional)
      throws Exception {
    SettableFuture<String> reloadFuture = SettableFuture.create();
    CountDownLatch inRemovalListener = new CountDownLatch(1);
    CountDownLatch allowRemovalListenerFinish = new CountDownLatch(1);

    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .removalListener((RemovalNotification<String, String> notification) -> {
              if (notification.getCause() == RemovalCause.REPLACED
                  && Objects.equals(notification.getValue(), "v0")) {
                inRemovalListener.countDown();
                try {
                  assertThat(allowRemovalListenerFinish.await(5, SECONDS)).isTrue();
                } catch (InterruptedException e) {
                  throw new AssertionError(e);
                }
              }
            })
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String key) {
                    return "v0";
                  }

                  @Override
                  public ListenableFuture<String> reload(String key, String oldValue) {
                    return reloadFuture;
                  }
                });

    assertThat(cache.get("k")).isEqualTo("v0");
    cache.refresh("k");

    LocalCache<String, String> localCache = CacheTesting.toLocalCache(cache);
    Segment<String, String> segment = localCache.segments[0];
    ReferenceEntry<String, String> entry = localCache.getEntry("k");
    LocalCache.ValueReference<String, String> loadingRef = entry.getValueReference();
    assertThat(loadingRef.isLoading()).isTrue();

    AtomicReference<String> t2Value = new AtomicReference<>();
    AtomicReference<String> t2ImmediateGetIfPresent = new AtomicReference<>();
    AtomicReference<Throwable> t2Error = new AtomicReference<>();
    CountDownLatch t2Done = new CountDownLatch(1);
    Thread t2 =
        new Thread(() -> {
          try {
            t2Value.set(segment.waitForLoadingValue(entry, "k", loadingRef));
            t2ImmediateGetIfPresent.set(cache.getIfPresent("k"));
          } catch (Throwable t) {
            t2Error.set(t);
          } finally {
            t2Done.countDown();
          }
        });

    AtomicReference<Throwable> replaceError = new AtomicReference<>();
    CountDownLatch replaceDone = new CountDownLatch(1);
    Thread replaceThread =
        new Thread(() -> {
          try {
            if (conditional) {
              assertThat(cache.asMap().replace("k", "v0", "v1")).isTrue();
            } else {
              assertThat(cache.asMap().replace("k", "v1")).isEqualTo("v0");
            }
          } catch (Throwable t) {
            replaceError.set(t);
          } finally {
            replaceDone.countDown();
          }
        });

    try {
      t2.start();
      awaitWaiting(t2);

      replaceThread.start();
      assertThat(inRemovalListener.await(5, SECONDS)).isTrue();

      assertThat(t2Done.await(5, SECONDS)).isTrue();
      assertThat(t2Error.get()).isNull();
      assertThat(t2Value.get()).isEqualTo("v1");
      assertThat(t2ImmediateGetIfPresent.get()).isEqualTo("v1");

      allowRemovalListenerFinish.countDown();
      assertThat(replaceDone.await(5, SECONDS)).isTrue();
      assertThat(replaceError.get()).isNull();

      reloadFuture.set("ignored");
      assertThat(cache.getIfPresent("k")).isEqualTo("v1");
    } finally {
      allowRemovalListenerFinish.countDown();
      if (!reloadFuture.isDone()) {
        reloadFuture.set("ignored");
      }
      t2.join(5000);
      replaceThread.join(5000);
    }
    checkNothingLogged();
  }

  public void testWaitForLoadingValueOnFailingRefreshWaitsForRemoval() throws Exception {
    FakeTicker ticker = new FakeTicker();
    SettableFuture<String> reloadFuture = SettableFuture.create();
    IOException reloadFailure = new IOException("reload boom");
    AtomicInteger loadCount = new AtomicInteger();

    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .expireAfterWrite(Duration.ofMillis(10))
            .ticker(ticker)
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String key) {
                    if (loadCount.incrementAndGet() == 1) {
                      return "v0";
                    }
                    return "reloaded";
                  }

                  @Override
                  public ListenableFuture<String> reload(String key, String oldValue) {
                    return reloadFuture;
                  }
                });

    assertThat(cache.get("k")).isEqualTo("v0");
    cache.refresh("k");

    // Advance past expiration so get("k") skips the stale oldValue and enters waitForLoadingValue,
    // and seed another live entry so count remains non-zero across refresh failure cleanup.
    ticker.advance(20, MILLISECONDS);
    cache.put("seed", "seedVal");
    Segment<String, String> segment = CacheTesting.toLocalCache(cache).segments[0];

    AtomicReference<Throwable> t2Caught = new AtomicReference<>();
    AtomicReference<String> t2RetryValue = new AtomicReference<>();
    AtomicReference<Throwable> t2Unexpected = new AtomicReference<>();
    CountDownLatch t2Done = new CountDownLatch(1);
    Thread t2 =
        new Thread(() -> {
          try {
            cache.get("k");
          } catch (Throwable t) {
            t2Caught.set(t);
          }
          try {
            t2RetryValue.set(cache.get("k"));
          } catch (Throwable t) {
            t2Unexpected.set(t);
          } finally {
            t2Done.countDown();
          }
        });

    Thread completeThread = new Thread(() -> reloadFuture.setException(reloadFailure));
    try {
      t2.start();
      awaitWaiting(t2);

      segment.lock();
      try {
        completeThread.start();
        awaitWaiting(completeThread);

        assertThat(t2Caught.get()).isNull();
        assertThat(t2Done.await(50, MILLISECONDS)).isFalse();
      } finally {
        segment.unlock();
      }

      completeThread.join(5000);
      assertThat(t2Done.await(5, SECONDS)).isTrue();
    } finally {
      if (!reloadFuture.isDone()) {
        reloadFuture.setException(reloadFailure);
      }
      completeThread.join(5000);
      t2.join(5000);
    }

    checkLoggedCause(reloadFailure);
    assertThat(t2Unexpected.get()).isNull();
    assertThat(t2Caught.get()).isInstanceOf(ExecutionException.class);
    assertThat(t2Caught.get()).hasCauseThat().isSameInstanceAs(reloadFailure);
    assertThat(t2RetryValue.get()).isEqualTo("reloaded");
    assertThat(cache.getIfPresent("k")).isEqualTo("reloaded");
    assertThat(loadCount.get()).isEqualTo(2);
  }

  public void testStoreLoadedValueClobberingConcurrentLoadUnblocksNewWaiter() throws Exception {
    CountDownLatch l1Started = new CountDownLatch(1);
    SettableFuture<String> releaseL1 = SettableFuture.create();
    CountDownLatch l2Started = new CountDownLatch(1);
    SettableFuture<String> releaseL2 = SettableFuture.create();
    AtomicInteger calls = new AtomicInteger();

    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String key) throws Exception {
                    int call = calls.incrementAndGet();
                    if (call == 1) {
                      l1Started.countDown();
                      return releaseL1.get();
                    }
                    l2Started.countDown();
                    return releaseL2.get();
                  }
                });

    AtomicReference<String> t1Result = new AtomicReference<>();
    AtomicReference<Throwable> t1Error = new AtomicReference<>();
    Thread t1 =
        new Thread(() -> {
          try {
            t1Result.set(cache.get("k"));
          } catch (Throwable t) {
            t1Error.set(t);
          }
        });
    AtomicReference<String> t3Result = new AtomicReference<>();
    AtomicReference<Throwable> t3Error = new AtomicReference<>();
    Thread t3 =
        new Thread(() -> {
          try {
            t3Result.set(cache.get("k"));
          } catch (Throwable t) {
            t3Error.set(t);
          }
        });
    AtomicReference<String> t4Result = new AtomicReference<>();
    AtomicReference<String> t4IfPresent = new AtomicReference<>();
    AtomicReference<Throwable> t4Error = new AtomicReference<>();
    CountDownLatch t4Done = new CountDownLatch(1);
    Thread t4 =
        new Thread(() -> {
          try {
            t4Result.set(cache.get("k"));
            t4IfPresent.set(cache.getIfPresent("k"));
          } catch (Throwable t) {
            t4Error.set(t);
          } finally {
            t4Done.countDown();
          }
        });

    try {
      // Populate another key in the single segment so count != 0 and invalidateAll() clears the
      // table while L1 is still loading.
      cache.put("dummy", "x");
      t1.start();
      assertThat(l1Started.await(5, SECONDS)).isTrue();

      // Clear the table so a second concurrent initial load L2 inserts a new LoadingValueReference.
      cache.invalidateAll();

      t3.start();
      assertThat(l2Started.await(5, SECONDS)).isTrue();

      t4.start();
      awaitWaiting(t4);

      // L1 finishes first while L2 is still blocked; storeLoadedValue replaces L2 and must publish
      // both L1 and L2 so t4 wakes up immediately before L2 finishes.
      releaseL1.set("v1");
      assertThat(t4Done.await(5, SECONDS)).isTrue();

      releaseL2.set("v2");
      t1.join(5000);
      t3.join(5000);
      t4.join(5000);
    } finally {
      if (!releaseL1.isDone()) {
        releaseL1.set("v1");
      }
      if (!releaseL2.isDone()) {
        releaseL2.set("v2");
      }
      t1.join(5000);
      t3.join(5000);
      t4.join(5000);
    }

    assertThat(t1Error.get()).isNull();
    assertThat(t3Error.get()).isNull();
    assertThat(t4Error.get()).isNull();
    assertThat(t1Result.get()).isEqualTo("v1");
    assertThat(t4Result.get()).isEqualTo("v1");
    assertThat(t4IfPresent.get()).isEqualTo("v1");
    assertThat(t3Result.get()).isEqualTo("v2");
    assertThat(cache.getIfPresent("k")).isEqualTo("v1");
  }

  public void testActiveRefreshClobberingConcurrentLoadAfterInvalidateAll() throws Exception {
    SettableFuture<String> reloadFuture = SettableFuture.create();
    CountDownLatch l2Started = new CountDownLatch(1);
    SettableFuture<String> releaseL2 = SettableFuture.create();
    AtomicInteger loadCalls = new AtomicInteger();

    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(2)
            .weigher((String k, String v) -> 1)
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String key) throws Exception {
                    if (loadCalls.incrementAndGet() == 1) {
                      return "v0";
                    }
                    l2Started.countDown();
                    return releaseL2.get();
                  }

                  @Override
                  public ListenableFuture<String> reload(String key, String oldValue) {
                    return reloadFuture;
                  }
                });

    assertThat(cache.get("k")).isEqualTo("v0");
    cache.refresh("k");
    // clear() removes "k" from table and subtracts its weight without unsetting L1's oldValue.
    cache.invalidateAll();

    AtomicReference<String> t3Result = new AtomicReference<>();
    AtomicReference<Throwable> t3Error = new AtomicReference<>();
    Thread t3 =
        new Thread(() -> {
          try {
            t3Result.set(cache.get("k"));
          } catch (Throwable t) {
            t3Error.set(t);
          }
        });

    AtomicReference<String> t4Result = new AtomicReference<>();
    AtomicReference<String> t4IfPresent = new AtomicReference<>();
    AtomicReference<Throwable> t4Error = new AtomicReference<>();
    CountDownLatch t4Done = new CountDownLatch(1);
    Thread t4 =
        new Thread(() -> {
          try {
            t4Result.set(cache.get("k"));
            t4IfPresent.set(cache.getIfPresent("k"));
          } catch (Throwable t) {
            t4Error.set(t);
          } finally {
            t4Done.countDown();
          }
        });

    try {
      t3.start();
      assertThat(l2Started.await(5, SECONDS)).isTrue();

      t4.start();
      awaitWaiting(t4);

      // L1 (an active refresh) finishes first and clobbers inactive L2; count and totalWeight must
      // reflect L2 (0 -> 1) rather than double-counting L1's already-cleared weight.
      reloadFuture.set("v1");
      assertThat(t4Done.await(5, SECONDS)).isTrue();

      releaseL2.set("v2");
      t3.join(5000);
      t4.join(5000);
    } finally {
      if (!reloadFuture.isDone()) {
        reloadFuture.set("v1");
      }
      if (!releaseL2.isDone()) {
        releaseL2.set("v2");
      }
      t3.join(5000);
      t4.join(5000);
    }

    checkNothingLogged();
    assertThat(t3Error.get()).isNull();
    assertThat(t4Error.get()).isNull();
    assertThat(t4Result.get()).isEqualTo("v1");
    assertThat(t4IfPresent.get()).isEqualTo("v1");
    assertThat(t3Result.get()).isEqualTo("v2");
    assertThat(cache.size()).isEqualTo(1);
    assertThat(cache.getIfPresent("k")).isEqualTo("v1");

    // Adding two weight-1 entries (with maximumWeight 2) must evict "k" rather than skipping
    // eviction due to negative totalWeight.
    cache.put("a", "1");
    cache.put("b", "2");
    assertThat(cache.asMap()).containsExactly("a", "1", "b", "2");
  }

  public void testStoreLoadedValueClobberingConcurrentLoadUnblocksWaiterWhenEvictThrows()
      throws Exception {
    CountDownLatch l1Started = new CountDownLatch(1);
    SettableFuture<String> releaseL1 = SettableFuture.create();
    CountDownLatch l2Started = new CountDownLatch(1);
    SettableFuture<String> releaseL2 = SettableFuture.create();
    AtomicInteger calls = new AtomicInteger();
    AtomicInteger evictCalls = new AtomicInteger();
    SimpleStatsCounter delegate = new SimpleStatsCounter();
    StatsCounter throwingStats =
        new StatsCounter() {
          @Override
          public void recordHits(int count) {
            delegate.recordHits(count);
          }

          @Override
          public void recordMisses(int count) {
            delegate.recordMisses(count);
          }

          @Override
          public void recordLoadSuccess(long loadTime) {
            delegate.recordLoadSuccess(loadTime);
          }

          @Override
          public void recordLoadException(long loadTime) {
            delegate.recordLoadException(loadTime);
          }

          @Override
          public void recordEviction() {
            delegate.recordEviction();
            if (evictCalls.incrementAndGet() == 1) {
              throw new IllegalStateException("evict boom");
            }
          }

          @Override
          public CacheStats snapshot() {
            return delegate.snapshot();
          }
        };

    CacheBuilder<Object, Object> builder =
        CacheBuilder.newBuilder().concurrencyLevel(1).maximumSize(1);
    builder.statsCounterSupplier = () -> throwingStats;
    LoadingCache<String, String> cache =
        builder.build(
            new CacheLoader<String, String>() {
              @Override
              public String load(String key) throws Exception {
                int call = calls.incrementAndGet();
                if (call == 1) {
                  l1Started.countDown();
                  return releaseL1.get();
                }
                l2Started.countDown();
                return releaseL2.get();
              }
            });

    AtomicReference<Throwable> t1Error = new AtomicReference<>();
    Thread t1 =
        new Thread(() -> {
          try {
            cache.get("k");
          } catch (Throwable t) {
            t1Error.set(t);
          }
        });
    AtomicReference<String> t1WaiterResult = new AtomicReference<>();
    AtomicReference<Throwable> t1WaiterError = new AtomicReference<>();
    CountDownLatch t1WaiterDone = new CountDownLatch(1);
    Thread t1Waiter =
        new Thread(() -> {
          try {
            t1WaiterResult.set(cache.get("k"));
          } catch (Throwable t) {
            t1WaiterError.set(t);
          } finally {
            t1WaiterDone.countDown();
          }
        });
    AtomicReference<String> t3Result = new AtomicReference<>();
    AtomicReference<Throwable> t3Error = new AtomicReference<>();
    Thread t3 =
        new Thread(() -> {
          try {
            t3Result.set(cache.get("k"));
          } catch (Throwable t) {
            t3Error.set(t);
          }
        });
    AtomicReference<String> t4Result = new AtomicReference<>();
    AtomicReference<String> t4IfPresent = new AtomicReference<>();
    AtomicReference<Throwable> t4Error = new AtomicReference<>();
    CountDownLatch t4Done = new CountDownLatch(1);
    Thread t4 =
        new Thread(() -> {
          try {
            t4Result.set(cache.get("k"));
            t4IfPresent.set(cache.getIfPresent("k"));
          } catch (Throwable t) {
            t4Error.set(t);
          } finally {
            t4Done.countDown();
          }
        });

    try {
      cache.put("dummy", "x");
      t1.start();
      assertThat(l1Started.await(5, SECONDS)).isTrue();

      t1Waiter.start();
      awaitWaiting(t1Waiter);

      cache.invalidateAll();

      t3.start();
      assertThat(l2Started.await(5, SECONDS)).isTrue();

      t4.start();
      awaitWaiting(t4);

      // Populate another entry so L1's storeLoadedValue triggers evictEntries and recordEviction().
      cache.put("other", "y");
      releaseL1.set("v1");
      assertThat(t1WaiterDone.await(5, SECONDS)).isTrue();
      assertThat(t4Done.await(5, SECONDS)).isTrue();

      releaseL2.set("v2");
      t1.join(5000);
      t1Waiter.join(5000);
      t3.join(5000);
      t4.join(5000);
    } finally {
      if (!releaseL1.isDone()) {
        releaseL1.set("v1");
      }
      if (!releaseL2.isDone()) {
        releaseL2.set("v2");
      }
      t1.join(5000);
      t1Waiter.join(5000);
      t3.join(5000);
      t4.join(5000);
    }

    assertThat(t1Error.get()).isInstanceOf(IllegalStateException.class);
    assertThat(t1WaiterError.get()).isNull();
    assertThat(t1WaiterResult.get()).isEqualTo("v1");
    assertThat(t3Error.get()).isNull();
    assertThat(t4Error.get()).isNull();
    assertThat(t4Result.get()).isEqualTo("v1");
    assertThat(t4IfPresent.get()).isEqualTo("v1");
    assertThat(t3Result.get()).isEqualTo("v2");
    assertThat(cache.getIfPresent("k")).isEqualTo("v1");
  }

  public void testWeigherReadingConcurrentlyLoadingKeyInSameSegmentDoesNotDeadlock()
      throws Exception {
    CountDownLatch k2Started = new CountDownLatch(1);
    SettableFuture<String> allowK2Finish = SettableFuture.create();
    CountDownLatch inWeigher = new CountDownLatch(1);
    AtomicReference<LoadingCache<String, String>> cacheRef = new AtomicReference<>();
    AtomicReference<Throwable> weigherError = new AtomicReference<>();
    AtomicReference<String> weigherReadK2 = new AtomicReference<>();

    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(100)
            .weigher((String key, String value) -> {
              if (key.equals("k1")) {
                inWeigher.countDown();
                try {
                  weigherReadK2.set(cacheRef.get().get("k2"));
                } catch (Throwable t) {
                  weigherError.set(t);
                }
              }
              return 1;
            })
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String key) throws Exception {
                    if (key.equals("k2")) {
                      k2Started.countDown();
                      return allowK2Finish.get();
                    }
                    return "v1";
                  }
                });
    cacheRef.set(cache);

    AtomicReference<String> t1Result = new AtomicReference<>();
    AtomicReference<Throwable> t1Error = new AtomicReference<>();
    CountDownLatch t1Done = new CountDownLatch(1);
    Thread t1 =
        new Thread(() -> {
          try {
            t1Result.set(cache.get("k2"));
          } catch (Throwable t) {
            t1Error.set(t);
          } finally {
            t1Done.countDown();
          }
        });

    AtomicReference<Throwable> t2Error = new AtomicReference<>();
    CountDownLatch t2Done = new CountDownLatch(1);
    Thread t2 =
        new Thread(() -> {
          try {
            cache.put("k1", "v1");
          } catch (Throwable t) {
            t2Error.set(t);
          } finally {
            t2Done.countDown();
          }
        });

    try {
      t1.start();
      assertThat(k2Started.await(5, SECONDS)).isTrue();

      t2.start();
      assertThat(inWeigher.await(5, SECONDS)).isTrue();
      awaitWaiting(t2);

      allowK2Finish.set("v2");
      assertThat(t2Done.await(5, SECONDS)).isTrue();
      assertThat(t1Done.await(5, SECONDS)).isTrue();
    } finally {
      if (!allowK2Finish.isDone()) {
        allowK2Finish.set("v2");
      }
      t1.join(5000);
      t2.join(5000);
    }

    assertThat(t1Error.get()).isNull();
    assertThat(t2Error.get()).isNull();
    assertThat(weigherError.get()).isNull();
    assertThat(t1Result.get()).isEqualTo("v2");
    assertThat(weigherReadK2.get()).isEqualTo("v2");
    assertThat(cache.asMap()).containsExactly("k1", "v1", "k2", "v2");
  }

  public void testWeigherThrowingDuringRefreshRollsBackWithoutRemovalNotification()
      throws Exception {
    IllegalStateException weigherFailure = new IllegalStateException("bad weight");
    CountingRemovalListener<String, String> removalListener = countingRemovalListener();
    AtomicReference<String> nextReload = new AtomicReference<>("badWeight");

    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(10)
            .weigher((String key, String value) -> {
              if (value.equals("badWeight")) {
                throw weigherFailure;
              }
              return 1;
            })
            .removalListener(removalListener)
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String key) {
                    return "initial";
                  }

                  @Override
                  public ListenableFuture<String> reload(String key, String oldValue) {
                    return immediateFuture(nextReload.get());
                  }
                });

    assertThat(cache.get("k")).isEqualTo("initial");
    cache.refresh("k");
    assertThat(popLoggedThrowable()).isSameInstanceAs(weigherFailure);
    assertThat(removalListener.getCount()).isEqualTo(0);
    assertThat(cache.getIfPresent("k")).isEqualTo("initial");
    assertThat(cache.size()).isEqualTo(1);

    nextReload.set("refreshed");
    cache.refresh("k");
    checkNothingLogged();
    assertThat(removalListener.getCount()).isEqualTo(1);
    assertThat(cache.getIfPresent("k")).isEqualTo("refreshed");
  }

  public void testWeigherThrowingDuringInitialLoadUnblocksWaiterAndRemovesEntry() throws Exception {
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadFinish = new CountDownLatch(1);
    IllegalStateException weigherFailure = new IllegalStateException("bad weight");
    AtomicReference<String> nextLoad = new AtomicReference<>("badWeight");

    LoadingCache<String, String> cache =
        CacheBuilder.newBuilder()
            .concurrencyLevel(1)
            .maximumWeight(10)
            .weigher((String key, String value) -> {
              if (value.equals("badWeight")) {
                throw weigherFailure;
              }
              return 1;
            })
            .build(
                new CacheLoader<String, String>() {
                  @Override
                  public String load(String key) throws InterruptedException {
                    String loaded = nextLoad.getAndSet("good");
                    if (loaded.equals("badWeight")) {
                      loadStarted.countDown();
                      assertThat(allowLoadFinish.await(5, SECONDS)).isTrue();
                    }
                    return loaded;
                  }
                });

    AtomicReference<Throwable> t1Error = new AtomicReference<>();
    CountDownLatch t1Done = new CountDownLatch(1);
    Thread t1 =
        new Thread(() -> {
          try {
            cache.get("k");
          } catch (Throwable t) {
            t1Error.set(t);
          } finally {
            t1Done.countDown();
          }
        });

    AtomicReference<Throwable> t2Error = new AtomicReference<>();
    CountDownLatch t2Done = new CountDownLatch(1);
    Thread t2 =
        new Thread(() -> {
          try {
            cache.get("k");
          } catch (Throwable t) {
            t2Error.set(t);
          } finally {
            t2Done.countDown();
          }
        });

    try {
      t1.start();
      assertThat(loadStarted.await(5, SECONDS)).isTrue();

      t2.start();
      awaitWaiting(t2);

      allowLoadFinish.countDown();
      assertThat(t1Done.await(5, SECONDS)).isTrue();
      assertThat(t2Done.await(5, SECONDS)).isTrue();
    } finally {
      allowLoadFinish.countDown();
      t1.join(5000);
      t2.join(5000);
    }

    assertThat(t1Error.get()).isSameInstanceAs(weigherFailure);
    assertThat(t2Error.get()).isInstanceOf(UncheckedExecutionException.class);
    assertThat(t2Error.get()).hasCauseThat().isSameInstanceAs(weigherFailure);
    assertThat(cache.getIfPresent("k")).isNull();
    assertThat(cache.get("k")).isEqualTo("good");
    checkNothingLogged();
  }

  public void testRecordLoadSuccessThrowingUnblocksWaiterAndRemovesEntry() throws Exception {
    CountDownLatch loadStarted = new CountDownLatch(1);
    CountDownLatch allowLoadFinish = new CountDownLatch(1);
    IllegalStateException statsFailure = new IllegalStateException("load stats boom");
    AtomicInteger loadSuccessCalls = new AtomicInteger();
    AtomicReference<String> nextLoad = new AtomicReference<>("first");
    SimpleStatsCounter delegate = new SimpleStatsCounter();
    StatsCounter throwingStats =
        new StatsCounter() {
          @Override
          public void recordHits(int count) {
            delegate.recordHits(count);
          }

          @Override
          public void recordMisses(int count) {
            delegate.recordMisses(count);
          }

          @Override
          public void recordLoadSuccess(long loadTime) {
            delegate.recordLoadSuccess(loadTime);
            if (loadSuccessCalls.incrementAndGet() == 1) {
              throw statsFailure;
            }
          }

          @Override
          public void recordLoadException(long loadTime) {
            delegate.recordLoadException(loadTime);
          }

          @Override
          public void recordEviction() {
            delegate.recordEviction();
          }

          @Override
          public CacheStats snapshot() {
            return delegate.snapshot();
          }
        };

    CacheBuilder<Object, Object> builder = CacheBuilder.newBuilder().concurrencyLevel(1);
    builder.statsCounterSupplier = () -> throwingStats;
    LoadingCache<String, String> cache =
        builder.build(
            new CacheLoader<String, String>() {
              @Override
              public String load(String key) throws InterruptedException {
                String loaded = nextLoad.getAndSet("second");
                if (loaded.equals("first")) {
                  loadStarted.countDown();
                  assertThat(allowLoadFinish.await(5, SECONDS)).isTrue();
                }
                return loaded;
              }
            });

    AtomicReference<Throwable> t1Error = new AtomicReference<>();
    CountDownLatch t1Done = new CountDownLatch(1);
    Thread t1 =
        new Thread(() -> {
          try {
            cache.get("k");
          } catch (Throwable t) {
            t1Error.set(t);
          } finally {
            t1Done.countDown();
          }
        });

    AtomicReference<Throwable> t2Error = new AtomicReference<>();
    CountDownLatch t2Done = new CountDownLatch(1);
    Thread t2 =
        new Thread(() -> {
          try {
            cache.get("k");
          } catch (Throwable t) {
            t2Error.set(t);
          } finally {
            t2Done.countDown();
          }
        });

    try {
      t1.start();
      assertThat(loadStarted.await(5, SECONDS)).isTrue();

      t2.start();
      awaitWaiting(t2);

      allowLoadFinish.countDown();
      assertThat(t1Done.await(5, SECONDS)).isTrue();
      assertThat(t2Done.await(5, SECONDS)).isTrue();
    } finally {
      allowLoadFinish.countDown();
      t1.join(5000);
      t2.join(5000);
    }

    assertThat(t1Error.get()).isSameInstanceAs(statsFailure);
    assertThat(t2Error.get()).isInstanceOf(UncheckedExecutionException.class);
    assertThat(t2Error.get()).hasCauseThat().isSameInstanceAs(statsFailure);
    assertThat(delegate.snapshot().loadExceptionCount()).isEqualTo(0);
    assertThat(cache.getIfPresent("k")).isNull();
    assertThat(cache.get("k")).isEqualTo("second");
    checkNothingLogged();
  }

  @SuppressWarnings("ThreadPriorityCheck")
  private static void awaitWaiting(Thread thread) throws InterruptedException {
    long deadlineNanos = System.nanoTime() + SECONDS.toNanos(5);
    while (thread.getState() != Thread.State.WAITING) {
      assertThat(thread.isAlive()).isTrue();
      assertThat(System.nanoTime() - deadlineNanos).isLessThan(0L);
      Thread.yield();
    }
  }

  static <T> Callable<T> throwing(Exception exception) {
    return () -> {
      throw exception;
    };
  }
}
