/*
 * Copyright (C) 2008 The Guava Authors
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
import static com.google.common.collect.ImmutableList.asImmutableList;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.Serializable;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.Map;
import java.util.Map.Entry;
import java.util.NoSuchElementException;
import java.util.Spliterator;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/**
 * {@code entrySet()} implementation for {@link ImmutableMap}.
 *
 * @author Jesse Wilson
 * @author Kevin Bourrillion
 */
@GwtCompatible
abstract class ImmutableMapEntrySet<K, V> extends ImmutableSet.CachingAsList<Entry<K, V>> {
  private static final int SPLITERATOR_CHARACTERISTICS =
      Spliterator.ORDERED | Spliterator.DISTINCT | Spliterator.NONNULL | Spliterator.IMMUTABLE;

  static final class RegularEntrySet<K, V> extends ImmutableMapEntrySet<K, V> {
    private final transient ImmutableMap<K, V> map;
    private final transient ImmutableList<Entry<K, V>> entries;

    RegularEntrySet(ImmutableMap<K, V> map, Entry<K, V>[] entries) {
      this(map, asImmutableList(entries));
    }

    RegularEntrySet(ImmutableMap<K, V> map, ImmutableList<Entry<K, V>> entries) {
      this.map = map;
      this.entries = entries;
    }

    @Override
    ImmutableMap<K, V> map() {
      return map;
    }

    @Override
    @GwtIncompatible // not used in GWT
    int copyIntoArray(@Nullable Object[] dst, int offset) {
      return entries.copyIntoArray(dst, offset);
    }

    @Override
    public UnmodifiableIterator<Entry<K, V>> iterator() {
      return entries.iterator();
    }

    @Override
    @GwtIncompatible // Spliterator
    public Spliterator<Entry<K, V>> spliterator() {
      return entries.spliteratorWithCharacteristics(SPLITERATOR_CHARACTERISTICS);
    }

    @Override
    public void forEach(Consumer<? super Entry<K, V>> action) {
      entries.forEach(action);
    }

    @Override
    ImmutableList<Entry<K, V>> createAsList() {
      return new RegularImmutableAsList<>(this, entries);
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

  /**
   * Entry-set view backed directly by a flat alternating key/value array ({@code [k0, v0, k1, v1,
   * ...]}) of exact length {@code 2 * map.size()} with all non-null elements.
   *
   * <p>Each {@link Entry} is materialized on demand as a {@link SimpleImmutableEntry}; in typical
   * non-escaping loops HotSpot C2 scalar-replaces these short-lived wrappers. Supports both forward
   * views ({@link #forForward}, {@code keyOffset = 0}) and inverse views ({@link #forInverse},
   * {@code keyOffset = 1}), and co-locates allocation-free flat map equality ({@link
   * #equalsForward} / {@link #equalsInverse}).
   */
  static final class FlatEntrySet<K, V> extends ImmutableMapEntrySet<K, V> {
    private final transient ImmutableMap<K, V> map;
    private final transient Object[] alternatingKeysAndValues;
    private final transient int keyOffset;

    /**
     * Creates a forward entry-set view ({@code alternatingKeysAndValues} must have exact length
     * {@code 2 * map.size()} with keys at even indices and values at odd indices).
     */
    static <K, V> FlatEntrySet<K, V> forForward(
        ImmutableMap<K, V> map, Object[] alternatingKeysAndValues) {
      return new FlatEntrySet<>(map, alternatingKeysAndValues, /* keyOffset= */ 0);
    }

    /**
     * Creates an inverse entry-set view ({@code alternatingKeysAndValues} must have exact length
     * {@code 2 * map.size()} with this view's keys at odd indices and values at even indices).
     */
    static <K, V> FlatEntrySet<K, V> forInverse(
        ImmutableMap<K, V> map, Object[] alternatingKeysAndValues) {
      return new FlatEntrySet<>(map, alternatingKeysAndValues, /* keyOffset= */ 1);
    }

    private FlatEntrySet(ImmutableMap<K, V> map, Object[] alternatingKeysAndValues, int keyOffset) {
      this.map = map;
      this.alternatingKeysAndValues = alternatingKeysAndValues;
      this.keyOffset = keyOffset;
    }

    /**
     * Compares a flat forward map ({@code alternatingKeysAndValues} of exact length {@code 2 *
     * self.size()} storing keys at even indices and non-null values at odd indices) against {@code
     * object} without materializing {@link Entry} views.
     */
    static boolean equalsForward(
        Map<?, ?> self, Object[] alternatingKeysAndValues, @Nullable Object object) {
      return equalsFlat(self, alternatingKeysAndValues, /* keyOffset= */ 0, object);
    }

    /**
     * Compares a flat inverse map ({@code alternatingKeysAndValues} of exact length {@code 2 *
     * self.size()} storing this map's keys at odd indices and non-null values at even indices)
     * against {@code object} without materializing {@link Entry} views.
     */
    static boolean equalsInverse(
        Map<?, ?> self, Object[] alternatingKeysAndValues, @Nullable Object object) {
      return equalsFlat(self, alternatingKeysAndValues, /* keyOffset= */ 1, object);
    }

    private static boolean equalsFlat(
        Map<?, ?> self, Object[] kv, int keyOffset, @Nullable Object object) {
      if (self == object) {
        return true;
      }
      if (!(object instanceof Map)) {
        return false;
      }
      Map<?, ?> other = (Map<?, ?>) object;
      if ((kv.length >>> 1) != other.size()) {
        return false;
      }
      int valueOffset = keyOffset ^ 1;
      try {
        for (int i = 0; i < kv.length; i += 2) {
          Object otherValue = other.get(kv[i + keyOffset]);
          if (otherValue == null || !kv[i + valueOffset].equals(otherValue)) {
            return false;
          }
        }
      } catch (ClassCastException | NullPointerException unused) {
        return false;
      }
      return true;
    }

    private static <K, V> Entry<K, V> entryAt(Object[] kv, int evenIndex, int keyOffset) {
      int pos = evenIndex + keyOffset;
      @SuppressWarnings("unchecked") // pos selects K (even for forward, odd for inverse)
      K key = (K) kv[pos];
      @SuppressWarnings("unchecked") // pos ^ 1 selects V (odd for forward, even for inverse)
      V value = (V) kv[pos ^ 1];
      return new SimpleImmutableEntry<>(key, value);
    }

    @Override
    ImmutableMap<K, V> map() {
      return map;
    }

    @Override
    public UnmodifiableIterator<Entry<K, V>> iterator() {
      Object[] kv = this.alternatingKeysAndValues;
      int offset = this.keyOffset;
      return new UnmodifiableIterator<Entry<K, V>>() {
        private int index = 0;

        @Override
        public boolean hasNext() {
          return index < kv.length;
        }

        @Override
        public Entry<K, V> next() {
          int i = index;
          if (i >= kv.length) {
            throw new NoSuchElementException();
          }
          index = i + 2;
          return entryAt(kv, i, offset);
        }
      };
    }

    @Override
    @GwtIncompatible // Spliterator
    public Spliterator<Entry<K, V>> spliterator() {
      Object[] kv = this.alternatingKeysAndValues;
      int offset = this.keyOffset;
      return CollectSpliterators.indexed(
          kv.length >>> 1, SPLITERATOR_CHARACTERISTICS, i -> entryAt(kv, i << 1, offset));
    }

    @Override
    public void forEach(Consumer<? super Entry<K, V>> action) {
      checkNotNull(action);
      Object[] kv = this.alternatingKeysAndValues;
      int offset = this.keyOffset;
      for (int i = 0; i < kv.length; i += 2) {
        action.accept(entryAt(kv, i, offset));
      }
    }

    @Override
    @GwtIncompatible // not used in GWT
    int copyIntoArray(@Nullable Object[] dst, int offset) {
      Object[] kv = this.alternatingKeysAndValues;
      int keyOff = this.keyOffset;
      for (int i = 0; i < kv.length; i += 2) {
        dst[offset++] = entryAt(kv, i, keyOff);
      }
      return offset;
    }

    @Override
    ImmutableList<Entry<K, V>> createAsList() {
      return new ImmutableAsList<Entry<K, V>>() {
        @Override
        public Entry<K, V> get(int index) {
          Object[] kv = alternatingKeysAndValues;
          // Bounds check before doubling to prevent 2 * index overflow (e.g. 1 << 30).
          checkElementIndex(index, kv.length >>> 1);
          return entryAt(kv, index << 1, keyOffset);
        }

        @Override
        ImmutableSet<Entry<K, V>> delegateCollection() {
          return FlatEntrySet.this;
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

  ImmutableMapEntrySet() {}

  abstract ImmutableMap<K, V> map();

  @Override
  public final int size() {
    return map().size();
  }

  @Override
  public final boolean contains(@Nullable Object object) {
    if (object instanceof Entry) {
      Entry<?, ?> entry = (Entry<?, ?>) object;
      V value = map().get(entry.getKey());
      return value != null && value.equals(entry.getValue());
    }
    return false;
  }

  @Override
  final boolean isPartialView() {
    return map().isPartialView();
  }

  @Override
  @GwtIncompatible // not used in GWT
  boolean isHashCodeFast() {
    return map().isHashCodeFast();
  }

  @Override
  public int hashCode() {
    return map().hashCode();
  }

  @GwtIncompatible
  @J2ktIncompatible
    @Override
  Object writeReplace() {
    return new EntrySetSerializedForm<>(map());
  }

  @GwtIncompatible
  @J2ktIncompatible
    private void readObject(ObjectInputStream stream) throws InvalidObjectException {
    throw new InvalidObjectException("Use EntrySetSerializedForm");
  }

  @GwtIncompatible
  @J2ktIncompatible
  private static final class EntrySetSerializedForm<K, V> implements Serializable {
    final ImmutableMap<K, V> map;

    EntrySetSerializedForm(ImmutableMap<K, V> map) {
      this.map = map;
    }

    Object readResolve() {
      return map.entrySet();
    }

    private static final long serialVersionUID = 0;
  }
}
