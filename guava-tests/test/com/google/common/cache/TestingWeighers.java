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

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.NullUnmarked;

/**
 * Utility {@link Weigher} implementations intended for use in testing.
 *
 * @author Charles Fry
 */
@GwtIncompatible
@J2ktIncompatible
@NullUnmarked
public final class TestingWeighers {

  /** Returns a {@link Weigher} that returns the given {@code constant} for every request. */
  static Weigher<Object, Object> constantWeigher(int constant) {
    return new ConstantWeigher(constant);
  }

  /** Returns a {@link Weigher} that uses the integer key as the weight. */
  static Weigher<Integer, Object> intKeyWeigher() {
    return new IntKeyWeigher();
  }

  /** Returns a {@link Weigher} that uses the integer value as the weight. */
  static Weigher<Object, Integer> intValueWeigher() {
    return new IntValueWeigher();
  }

  /**
   * Returns a {@link Weigher} that throws {@link IllegalArgumentException} for {@code failingValue}
   * and returns {@code weight} otherwise.
   */
  static <V> Weigher<Object, V> throwingOrWeightedWeigher(V failingValue, int weight) {
    checkNotNull(failingValue);
    return (Object k, V v) -> {
      if (failingValue.equals(v)) {
        throw new IllegalArgumentException("weigh failed");
      } else {
        return weight;
      }
    };
  }

  /**
   * Returns a {@link Weigher} that returns {@code -1} for {@code negativeValue} and {@code weight}
   * otherwise.
   */
  static <V> Weigher<Object, V> negativeOrWeightedWeigher(V negativeValue, int weight) {
    checkNotNull(negativeValue);
    return (Object k, V v) -> negativeValue.equals(v) ? -1 : weight;
  }

  /**
   * Returns a {@link Weigher} that throws {@link IllegalArgumentException} for {@code failingValue}
   * and looks up other values in {@code weightsByValue}, falling back to {@code defaultWeight}.
   */
  static <V> Weigher<Object, V> throwingOrMappedWeigher(
      V failingValue, Map<V, Integer> weightsByValue, int defaultWeight) {
    checkNotNull(failingValue);
    checkNotNull(weightsByValue);
    return (Object k, V v) -> {
      if (failingValue.equals(v)) {
        throw new IllegalArgumentException("weigh failed");
      } else {
        Integer weight = weightsByValue.get(v);
        return (weight != null) ? weight : defaultWeight;
      }
    };
  }

  /**
   * Returns a {@link Weigher} that increments {@code calls} on each invocation and returns {@code
   * weight}.
   */
  static Weigher<Object, Object> countingWeigher(AtomicInteger calls, int weight) {
    checkNotNull(calls);
    return (Object k, Object v) -> {
      calls.incrementAndGet();
      return weight;
    };
  }

  static final class ConstantWeigher implements Weigher<Object, Object> {
    private final int constant;

    ConstantWeigher(int constant) {
      this.constant = constant;
    }

    @Override
    public int weigh(Object key, Object value) {
      return constant;
    }
  }

  static final class IntKeyWeigher implements Weigher<Integer, Object> {
    @Override
    public int weigh(Integer key, Object value) {
      return key;
    }
  }

  static final class IntValueWeigher implements Weigher<Object, Integer> {
    @Override
    public int weigh(Object key, Integer value) {
      return value;
    }
  }

  private TestingWeighers() {}
}
