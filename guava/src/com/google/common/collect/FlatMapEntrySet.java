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

package com.google.common.collect;

import static com.google.common.base.Preconditions.checkElementIndex;
import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.Collection;
import java.util.Map;
import java.util.Map.Entry;
import java.util.NoSuchElementException;
import java.util.Spliterator;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/**
 * Entry-set view backed directly by a flat alternating key/value array ({@code [k0, v0, k1, v1,
 * ...]}) of exact length {@code 2 * map.size()} with all non-null elements.
 *
 * <p>Each {@link Entry} is materialized on demand as a {@link SimpleImmutableEntry}; in
 * non-escaping loops, HotSpot C2 may scalar-replace these short-lived wrappers. Also hosts
 * allocation-free flat map equality ({@link #equalsForward}).
 */
@GwtCompatible
final class FlatMapEntrySet<K, V> extends ImmutableMapEntrySet<K, V> {
  private final transient ImmutableMap<K, V> map;
  private final transient Object[] alternatingKeysAndValues;

  /**
   * Creates an entry-set view of {@code map} ({@code alternatingKeysAndValues} must have exact
   * length {@code 2 * map.size()} with keys at even indices and values at odd indices).
   */
  static <K, V> FlatMapEntrySet<K, V> forForward(
      ImmutableMap<K, V> map, Object[] alternatingKeysAndValues) {
    return new FlatMapEntrySet<>(map, alternatingKeysAndValues);
  }

  private FlatMapEntrySet(ImmutableMap<K, V> map, Object[] alternatingKeysAndValues) {
    this.map = map;
    this.alternatingKeysAndValues = alternatingKeysAndValues;
  }

  /**
   * Compares a flat map ({@code alternatingKeysAndValues} of exact length {@code 2 * self.size()}
   * storing keys at even indices and non-null values at odd indices) against {@code object}
   * according to the {@link Map#equals} contract, without materializing {@link Entry} views.
   */
  @SuppressWarnings("ReferenceEquality") // intentional identity fast paths before .equals()
  static boolean equalsForward(
      Map<?, ?> self, Object[] alternatingKeysAndValues, @Nullable Object object) {
    if (self == object) {
      return true;
    }
    if (!(object instanceof Map)) {
      return false;
    }
    Map<?, ?> other = (Map<?, ?>) object;
    if ((alternatingKeysAndValues.length >>> 1) != other.size()) {
      return false;
    }
    try {
      for (int i = 0; i < alternatingKeysAndValues.length; i += 2) {
        Object otherValue = other.get(alternatingKeysAndValues[i]);
        Object expectedValue = alternatingKeysAndValues[i + 1];
        if (otherValue == null
            || (expectedValue != otherValue && !expectedValue.equals(otherValue))) {
          return false;
        }
      }
    } catch (ClassCastException | NullPointerException unused) {
      // Matches Sets.equalsImpl: maps that reject our keys are not equal to this map.
      return false;
    }
    return true;
  }

  private static <K, V> Entry<K, V> entryAt(Object[] alternatingKeysAndValues, int keyIndex) {
    @SuppressWarnings("unchecked") // keys are stored at even indices
    K key = (K) alternatingKeysAndValues[keyIndex];
    @SuppressWarnings("unchecked") // values are stored at odd indices
    V value = (V) alternatingKeysAndValues[keyIndex + 1];
    return new SimpleImmutableEntry<>(key, value);
  }

  @Override
  ImmutableMap<K, V> map() {
    return map;
  }

  @Override
  public UnmodifiableIterator<Entry<K, V>> iterator() {
    Object[] alternatingKeysAndValues = this.alternatingKeysAndValues;
    return new UnmodifiableIterator<Entry<K, V>>() {
      private int index = 0;

      @Override
      public boolean hasNext() {
        return index < alternatingKeysAndValues.length;
      }

      @Override
      public Entry<K, V> next() {
        int i = index;
        if (i >= alternatingKeysAndValues.length) {
          throw new NoSuchElementException();
        }
        index = i + 2;
        return entryAt(alternatingKeysAndValues, i);
      }
    };
  }

  @Override
  @GwtIncompatible // Spliterator
  public Spliterator<Entry<K, V>> spliterator() {
    Object[] alternatingKeysAndValues = this.alternatingKeysAndValues;
    return CollectSpliterators.indexed(
        alternatingKeysAndValues.length >>> 1,
        SPLITERATOR_CHARACTERISTICS,
        i -> entryAt(alternatingKeysAndValues, 2 * i));
  }

  @Override
  public void forEach(Consumer<? super Entry<K, V>> action) {
    checkNotNull(action);
    Object[] alternatingKeysAndValues = this.alternatingKeysAndValues;
    for (int i = 0; i < alternatingKeysAndValues.length; i += 2) {
      action.accept(entryAt(alternatingKeysAndValues, i));
    }
  }

  @Override
  @GwtIncompatible // not used in GWT
  int copyIntoArray(@Nullable Object[] dst, int offset) {
    Object[] alternatingKeysAndValues = this.alternatingKeysAndValues;
    for (int i = 0; i < alternatingKeysAndValues.length; i += 2) {
      dst[offset++] = entryAt(alternatingKeysAndValues, i);
    }
    return offset;
  }

  /**
   * When {@code collection} is another {@link FlatMapEntrySet}, scans its flat {@code [k, v, ...]}
   * array directly against {@link #map} without allocating an {@link java.util.Iterator} or
   * temporary {@link Entry} wrappers.
   */
  @Override
  @SuppressWarnings("ReferenceEquality") // intentional identity shortcuts before .equals()
  public boolean containsAll(Collection<?> collection) {
    if (!(collection instanceof FlatMapEntrySet)) {
      return super.containsAll(collection);
    }
    Object[] alternatingKeysAndValues = this.alternatingKeysAndValues;
    Object[] otherAlternatingKeysAndValues =
        ((FlatMapEntrySet<?, ?>) collection).alternatingKeysAndValues;
    if (otherAlternatingKeysAndValues == alternatingKeysAndValues) {
      return true;
    }
    // The other set's entries have pairwise-distinct keys, so it cannot be contained in a
    // smaller map. (This does not hold for arbitrary Sets, such as identity-based sets.)
    if (otherAlternatingKeysAndValues.length > alternatingKeysAndValues.length) {
      return false;
    }
    ImmutableMap<K, V> map = this.map;
    for (int i = 0; i < otherAlternatingKeysAndValues.length; i += 2) {
      V value = map.get(otherAlternatingKeysAndValues[i]);
      Object expectedValue = otherAlternatingKeysAndValues[i + 1];
      if (value == null || (value != expectedValue && !value.equals(expectedValue))) {
        return false;
      }
    }
    return true;
  }

  @Override
  ImmutableList<Entry<K, V>> createAsList() {
    return new ImmutableAsList<Entry<K, V>>() {
      @Override
      public Entry<K, V> get(int index) {
        // Bounds-check before doubling so that 2 * index cannot overflow into a valid index,
        // and to report index rather than 2 * index on failure.
        checkElementIndex(index, alternatingKeysAndValues.length >>> 1);
        return entryAt(alternatingKeysAndValues, 2 * index);
      }

      @Override
      ImmutableSet<Entry<K, V>> delegateCollection() {
        return FlatMapEntrySet.this;
      }

      // redeclare to help optimizers with b/310253115
      @SuppressWarnings("RedundantOverride")
      @Override
      @J2ktIncompatible
      @GwtIncompatible
            Object writeReplace() {
        return super.writeReplace();
      }
    };
  }

  // redeclare to help optimizers with b/310253115
  @SuppressWarnings("RedundantOverride")
  @Override
  @J2ktIncompatible
  @GwtIncompatible
    Object writeReplace() {
    return super.writeReplace();
  }
}
