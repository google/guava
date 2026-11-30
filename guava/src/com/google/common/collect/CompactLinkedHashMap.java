/*
 * Copyright (C) 2012 The Guava Authors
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

import static java.util.Objects.requireNonNull;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.annotations.VisibleForTesting;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.Spliterator;
import java.util.Spliterators;
import org.jspecify.annotations.Nullable;

/**
 * CompactLinkedHashMap is an implementation of a Map with insertion or LRU iteration order,
 * maintained with a doubly linked list through the entries. All optional operations (put and
 * remove) are supported. Null keys and values are supported.
 *
 * <p>{@code containsKey(k)}, {@code put(k, v)} and {@code remove(k)} are all (expected and
 * amortized) constant time operations. Expected in the hashtable sense (depends on the hash
 * function doing a good job of distributing the elements to the buckets to a distribution not far
 * from uniform), and amortized since some operations can trigger a hash table resize.
 *
 * <p>As compared with {@link LinkedHashMap}, this structure places significantly reduced load on
 * the garbage collector by only using a constant number of internal objects.
 *
 * <p>This class should not be assumed to be universally superior to {@code
 * java.util.LinkedHashMap}. Generally speaking, this class reduces object allocation and memory
 * consumption at the price of moderately increased constant factors of CPU. Only use this class
 * when there is a specific reason to prioritize memory over CPU.
 *
 * @author Louis Wasserman
 */
@J2ktIncompatible // no support for access-order mode in LinkedHashMap delegate
@GwtIncompatible // not worth using in GWT for now
final class CompactLinkedHashMap<K extends @Nullable Object, V extends @Nullable Object>
    extends CompactHashMap<K, V> {
  // TODO(lowasser): implement removeEldestEntry so this can be used as a drop-in replacement

  /** Creates an empty {@code CompactLinkedHashMap} instance. */
  public static <K extends @Nullable Object, V extends @Nullable Object>
      CompactLinkedHashMap<K, V> create() {
    return new CompactLinkedHashMap<>();
  }

  /**
   * Creates a {@code CompactLinkedHashMap} instance, with a high enough "initial capacity" that it
   * <i>should</i> hold {@code expectedSize} elements without rebuilding internal data structures.
   *
   * @param expectedSize the number of elements you expect to add to the returned set
   * @return a new, empty {@code CompactLinkedHashMap} with enough capacity to hold {@code
   *     expectedSize} elements without resizing
   * @throws IllegalArgumentException if {@code expectedSize} is negative
   */
  public static <K extends @Nullable Object, V extends @Nullable Object>
      CompactLinkedHashMap<K, V> createWithExpectedSize(int expectedSize) {
    return new CompactLinkedHashMap<>(expectedSize);
  }

  private static final int ENDPOINT = -2;
  private static final long SUCC_MASK = 0xFFFF_FFFFL;

  /**
   * Contains the link pointers corresponding with the entries, in the range of [0, size()), or
   * {@code null} when arrays have not been allocated, when delegating for hash-flooding resistance,
   * or when entries in {@code [0, size())} are still strictly in iteration order (no non-tail
   * removals and no out-of-order accesses in access-order mode since allocation or reset). The high
   * 32 bits of each long store {@code pred + 1} and the low 32 bits store {@code succ + 1}, so that
   * {@code 0} ({@code UNSET}) represents an empty slot and entries in {@code [size(),
   * links.length)} are all {@code 0}.
   *
   * <p>A node with predecessor equal to {@code ENDPOINT} is the first node in the linked list, and
   * a node with successor equal to {@code ENDPOINT} is the last node.
   */
  @VisibleForTesting transient long @Nullable [] links;

  /**
   * Pointer to the first node in the linked list, or {@code ENDPOINT} if there are no entries
   * (valid when {@link #links} is non-null).
   */
  private transient int firstEntry;

  /**
   * Pointer to the last node in the linked list, or {@code ENDPOINT} if there are no entries (valid
   * when {@link #links} is non-null).
   */
  private transient int lastEntry;

  private final boolean accessOrder;

  CompactLinkedHashMap() {
    this(CompactHashing.DEFAULT_SIZE);
  }

  CompactLinkedHashMap(int expectedSize) {
    this(expectedSize, false);
  }

  CompactLinkedHashMap(int expectedSize, boolean accessOrder) {
    super(expectedSize);
    this.accessOrder = accessOrder;
  }

  @Override
  void init(int expectedSize) {
    super.init(expectedSize);
    resetLinks();
  }

  @Override
  Map<K, V> createHashFloodingResistantDelegate(int tableSize) {
    return new LinkedHashMap<>(tableSize, 1.0f, accessOrder);
  }

  @Override
  @CanIgnoreReturnValue
  Map<K, V> convertToHashFloodingResistantImplementation() {
    Map<K, V> result = super.convertToHashFloodingResistantImplementation();
    resetLinks();
    return result;
  }

  private static long packLink(int pred, int succ) {
    return ((long) (pred + 1) << 32) | ((succ + 1) & SUCC_MASK);
  }

  /*
   * For discussion of the safety of the following methods for operating on predecessors and
   * successors, see the comments near the end of CompactHashMap and requireLinks() at the end of
   * this file. All methods below except getSuccessor() require links != null. Note that
   * getSuccessor() returns -1 at the end of iteration when links == null (via CompactHashMap) and
   * ENDPOINT (-2) when links != null; callers passing getSuccessor() to setSucceeds() must
   * guarantee links != null first.
   */

  private int getPredecessor(int entry) {
    return ((int) (link(entry) >>> 32)) - 1;
  }

  @Override
  int getSuccessor(int entry) {
    long[] links = this.links;
    return (links == null) ? super.getSuccessor(entry) : ((int) links[entry]) - 1;
  }

  private void setSuccessor(int entry, int succ) {
    setLink(entry, (link(entry) & ~SUCC_MASK) | ((succ + 1) & SUCC_MASK));
  }

  private void setPredecessor(int entry, int pred) {
    setLink(entry, (link(entry) & SUCC_MASK) | ((long) (pred + 1) << 32));
  }

  private void setSucceeds(int pred, int succ) {
    if (pred == ENDPOINT) {
      firstEntry = succ;
    } else {
      setSuccessor(pred, succ);
    }

    if (succ == ENDPOINT) {
      lastEntry = pred;
    } else {
      setPredecessor(succ, pred);
    }
  }

  @Override
  void insertEntry(
      int entryIndex, @ParametricNullness K key, @ParametricNullness V value, int hash, int mask) {
    super.insertEntry(entryIndex, key, value, hash, mask);
    if (links != null) {
      setSucceeds(lastEntry, entryIndex);
      setSucceeds(entryIndex, ENDPOINT);
    }
  }

  @Override
  void accessEntry(int index) {
    if (!accessOrder) {
      return;
    }
    int last = (links == null) ? size() - 1 : lastEntry;
    if (index != last) {
      if (links == null) {
        initLinks(last + 1);
      }
      // delete from previous position...
      setSucceeds(getPredecessor(index), getSuccessor(index));
      // ...and insert at the end.
      setSucceeds(lastEntry, index);
      setSucceeds(index, ENDPOINT);
    }
    incrementModCount();
  }

  @Override
  void moveLastEntry(int dstIndex, int mask) {
    int srcIndex = size() - 1;
    super.moveLastEntry(dstIndex, mask);

    if (links == null) {
      if (dstIndex == srcIndex) {
        return;
      }
      // CompactHashMap decrements size after moveLastEntry, so materialize pre-removal dense links.
      initLinks(srcIndex + 1);
    }
    setSucceeds(getPredecessor(dstIndex), getSuccessor(dstIndex));
    if (dstIndex < srcIndex) {
      setSucceeds(getPredecessor(srcIndex), dstIndex);
      setSucceeds(dstIndex, getSuccessor(srcIndex));
    }
    setLink(srcIndex, 0);
  }

  /**
   * Allocates and initializes {@link #links} for dense insertion-order entries in {@code [0,
   * currentSize)}. Must only be called when {@code currentSize > 0} and arrays are allocated and
   * not delegating.
   */
  private void initLinks(int currentSize) {
    long[] links = new long[entriesCapacity()];
    for (int i = 0; i < currentSize; i++) {
      int pred = (i == 0) ? ENDPOINT : (i - 1);
      int succ = (i + 1 < currentSize) ? (i + 1) : ENDPOINT;
      links[i] = packLink(pred, succ);
    }
    this.links = links;
    this.firstEntry = 0;
    this.lastEntry = currentSize - 1;
  }

  private void resetLinks() {
    this.links = null;
    this.firstEntry = ENDPOINT;
    this.lastEntry = ENDPOINT;
  }

  @Override
  void resizeEntries(int newCapacity) {
    super.resizeEntries(newCapacity);
    long[] links = this.links;
    if (links != null) {
      if (newCapacity == 0) {
        resetLinks();
      } else {
        this.links = Arrays.copyOf(links, newCapacity);
      }
    }
  }

  @Override
  int firstEntryIndex() {
    return (links == null) ? super.firstEntryIndex() : firstEntry;
  }

  @Override
  int adjustAfterRemove(int indexBeforeRemove, int indexRemoved) {
    return (indexBeforeRemove >= size()) ? indexRemoved : indexBeforeRemove;
  }

  /*
   * Unlike toArray(), the view spliterator() overrides below intentionally do not delegate to
   * super.spliterator() when links == null: CompactHashMap's array/indexed spliterators bind
   * eagerly to the current array and size instead of remaining late-binding and fail-fast across
   * subsequent mutations or lazy links allocation.
   */

  @Override
  public Set<Entry<K, V>> entrySet() {
    final class EntrySetImpl extends EntrySetView {
      @Override
      public Spliterator<Entry<K, V>> spliterator() {
        return Spliterators.spliterator(this, Spliterator.ORDERED | Spliterator.DISTINCT);
      }
    }
    return new EntrySetImpl();
  }

  @Override
  public Set<K> keySet() {
    final class KeySetImpl extends KeySetView {
      @Override
      public @Nullable Object[] toArray() {
        return (links == null) ? super.toArray() : ObjectArrays.toArrayImpl(this);
      }

      @Override
      @SuppressWarnings("nullness") // b/192354773 in our checker affects toArray declarations
      public <T extends @Nullable Object> T[] toArray(T[] a) {
        return (links == null) ? super.toArray(a) : ObjectArrays.toArrayImpl(this, a);
      }

      @Override
      public Spliterator<K> spliterator() {
        return Spliterators.spliterator(this, Spliterator.ORDERED | Spliterator.DISTINCT);
      }
    }
    return new KeySetImpl();
  }

  @Override
  public Collection<V> values() {
    final class ValuesImpl extends ValuesView {
      @Override
      public @Nullable Object[] toArray() {
        return (links == null) ? super.toArray() : ObjectArrays.toArrayImpl(this);
      }

      @Override
      @SuppressWarnings("nullness") // b/192354773 in our checker affects toArray declarations
      public <T extends @Nullable Object> T[] toArray(T[] a) {
        return (links == null) ? super.toArray(a) : ObjectArrays.toArrayImpl(this, a);
      }

      @Override
      public Spliterator<V> spliterator() {
        return Spliterators.spliterator(this, Spliterator.ORDERED);
      }
    }
    return new ValuesImpl();
  }

  @Override
  public void clear() {
    if (needsAllocArrays()) {
      return;
    }
    resetLinks();
    super.clear();
  }

  /*
   * For discussion of the safety of the following methods, see the comments near the end of
   * CompactHashMap. In addition to those conditions (arrays allocated and not delegating), these
   * methods require links != null (lazily allocated via initLinks() and not yet reset).
   */

  private long[] requireLinks() {
    return requireNonNull(links);
  }

  private long link(int i) {
    return requireLinks()[i];
  }

  private void setLink(int i, long value) {
    requireLinks()[i] = value;
  }

  /*
   * We don't define getPredecessor+getSuccessor and setPredecessor+setSuccessor here because
   * they're defined above -- including logic to add and subtract 1 to map between the values stored
   * in the links array and the indexes in the entry arrays that they identify.
   */

  private static final long serialVersionUID = 2360971274758481122L;
}
