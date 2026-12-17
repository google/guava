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

import static com.google.common.base.Preconditions.checkArgument;

import java.io.Serializable;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import org.jspecify.annotations.Nullable;

/**
 * GWT/J2CL/J2Wasm emulation of {@link CompactHashMap}.
 *
 * <p>Delegates via {@link ForwardingMap} to {@link LinkedHashMap} rather than compiling {@code
 * CompactHashMap}'s parallel array tables in JS/Wasm: J2CL's {@code LinkedHashMap} already uses
 * native JS maps with smaller code size, and {@code LinkedHashMap} preserves both {@code
 * CompactHashMap}'s no-removal insertion-order contract and {@link CompactLinkedHashMap}'s
 * insertion/access-order contracts.
 *
 * <p>Note that on J2CL, {@code LinkedHashMap.recordAccess()} relinks entries without incrementing
 * {@code modCount} on access-order {@code get()}, overwriting {@code put()}, and {@code equals()} /
 * {@code entrySet().contains()} (via {@code AbstractMap.containsEntry()}). On J2Wasm, {@code
 * LinkedHashMap.makeTail()} increments {@code modCount}, while {@link #standardEquals} and {@code
 * entrySet().contains()} avoid invoking {@code get()}.
 *
 * <p>Mainline package-private internals ({@code entries}, {@code keysAndValues}, {@code
 * delegateOrNull()}, {@code HASH_FLOODING_FPP}, etc.) are intentionally absent here and must not be
 * referenced by {@code @GwtCompatible} callers.
 */
@SuppressWarnings("serial") // Java serialization is not used in GWT/J2CL/J2Wasm.
class CompactHashMap<K extends @Nullable Object, V extends @Nullable Object>
    extends ForwardingMap<K, V> implements Serializable {

  /** Creates an empty {@code CompactHashMap} instance. */
  public static <K extends @Nullable Object, V extends @Nullable Object>
      CompactHashMap<K, V> create() {
    return new CompactHashMap<>();
  }

  /**
   * Creates a {@code CompactHashMap} instance, with a high enough "initial capacity" that it
   * <i>should</i> hold {@code expectedSize} elements without growth.
   *
   * @param expectedSize the number of elements you expect to add to the returned map
   * @return a new, empty {@code CompactHashMap} with enough capacity to hold {@code expectedSize}
   *     elements without resizing
   * @throws IllegalArgumentException if {@code expectedSize} is negative
   */
  public static <K extends @Nullable Object, V extends @Nullable Object>
      CompactHashMap<K, V> createWithExpectedSize(int expectedSize) {
    return new CompactHashMap<>(expectedSize);
  }

  // Uses LinkedHashMap rather than HashMap so insertion order is preserved when no removals occur
  // (matching mainline CompactHashMap's contract) and CompactLinkedHashMap can share this wrapper.
  private final LinkedHashMap<K, V> delegate;

  CompactHashMap() {
    this.delegate = new LinkedHashMap<>();
  }

  CompactHashMap(int expectedSize) {
    this(expectedSize, false);
  }

  CompactHashMap(int expectedSize, boolean accessOrder) {
    checkArgument(expectedSize >= 0, "Expected size must be >= 0");
    // Pass 0 when expectedSize == 0 so J2Wasm's LinkedHashMap shares EMPTY_TABLE without eager
    // array allocation.
    this.delegate =
        expectedSize == 0
            ? new LinkedHashMap<>(0, 0.75f, accessOrder)
            : new LinkedHashMap<>(Maps.capacity(expectedSize), 0.75f, accessOrder);
  }

  @Override
  protected final Map<K, V> delegate() {
    return delegate;
  }

  @Override
  public Set<Entry<K, V>> entrySet() {
    return new EntrySetView();
  }

  /**
   * Returns an iterator over entries that may reuse a single mutable {@link Entry} instance across
   * calls to {@link Iterator#next()}. Callers must extract key and value before advancing or
   * modifying the iterator and must not retain a reference to a returned entry across steps.
   */
  final Iterator<Entry<K, V>> entryReusingIterator() {
    return delegate.entrySet().iterator();
  }

  // ForwardingMap does not forward Java 8 default methods, which would allocate entrySet()
  // wrappers.
  @Override
  public final void forEach(BiConsumer<? super K, ? super V> action) {
    delegate.forEach(action);
  }

  @Override
  public final void replaceAll(BiFunction<? super K, ? super V, ? extends V> function) {
    delegate.replaceAll(function);
  }

  @Override
  public final boolean equals(@Nullable Object obj) {
    // Use Maps.equalsImpl (via entrySet()) rather than delegate.equals(obj) so J2Wasm's accessOrder
    // LRU order and modCount are not mutated.
    return standardEquals(obj);
  }

  @Override
  public final String toString() {
    // Route through Maps.toStringImpl(this) rather than ForwardingObject.toString() so direct
    // self-references (map.put(map, ...)) match `this`.
    return standardToString();
  }

  /**
   * Ensures that this {@code CompactHashMap} has the smallest representation in memory, given its
   * current size. No-op in web emulation.
   */
  public void trimToSize() {}

  private final class EntrySetView extends ForwardingSet<Entry<K, V>> {
    private final Set<Entry<K, V>> delegateView = delegate.entrySet();

    @Override
    protected Set<Entry<K, V>> delegate() {
      return delegateView;
    }

    @Override
    public boolean contains(@Nullable Object o) {
      if (o instanceof Entry<?, ?>) {
        Entry<?, ?> entry = (Entry<?, ?>) o;
        if (entry.getKey() == null && entry.getValue() == null) {
          // Work around J2Wasm HashMap.containsMapping(null, null) throwing NullPointerException
          // without invoking delegate.get(null), which mutates J2Wasm accessOrder LRU/modCount.
          if (!delegate.containsKey(null) || !delegate.containsValue(null)) {
            return false;
          }
          for (Entry<K, V> candidate : delegateView) {
            if (candidate.getKey() == null && candidate.getValue() == null) {
              return true;
            }
          }
          return false;
        }
      }
      return super.contains(o);
    }

    @Override
    public boolean containsAll(Collection<?> c) {
      return standardContainsAll(c);
    }

    @Override
    public boolean equals(@Nullable Object o) {
      return standardEquals(o);
    }

    @Override
    public String toString() {
      return standardToString();
    }
  }
}
