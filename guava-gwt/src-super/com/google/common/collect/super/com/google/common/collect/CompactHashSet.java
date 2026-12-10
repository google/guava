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

import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.io.Serializable;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/**
 * GWT/J2CL/J2Wasm emulation of {@link CompactHashSet}.
 *
 * <p>Delegates via {@link ForwardingSet} to {@link LinkedHashSet} rather than compiling {@code
 * CompactHashSet}'s parallel array tables in JS/Wasm: J2CL's {@code LinkedHashSet} already uses
 * native JS maps with smaller code size, and {@code LinkedHashSet} preserves both {@code
 * CompactHashSet}'s no-removal insertion-order contract and {@link CompactLinkedHashSet}'s
 * insertion-order contract.
 *
 * <p>Mainline package-private internals ({@code elements}, {@code delegateOrNull()}, {@code
 * HASH_FLOODING_FPP}, etc.) are intentionally absent here and must not be referenced by
 * {@code @GwtCompatible} callers.
 */
@SuppressWarnings("serial") // Java serialization is not used in GWT/J2CL/J2Wasm.
class CompactHashSet<E extends @Nullable Object> extends ForwardingSet<E> implements Serializable {

  /** Creates an empty {@code CompactHashSet} instance. */
  public static <E extends @Nullable Object> CompactHashSet<E> create() {
    return new CompactHashSet<>();
  }

  /**
   * Creates a <i>mutable</i> {@code CompactHashSet} instance containing the elements of the given
   * collection in unspecified order.
   *
   * @param collection the elements that the set should contain
   * @return a new {@code CompactHashSet} containing those elements (minus duplicates)
   */
  public static <E extends @Nullable Object> CompactHashSet<E> create(
      Collection<? extends E> collection) {
    CompactHashSet<E> set = createWithExpectedSize(collection.size());
    set.addAll(collection);
    return set;
  }

  /**
   * Creates a <i>mutable</i> {@code CompactHashSet} instance containing the given elements in
   * unspecified order.
   *
   * @param elements the elements that the set should contain
   * @return a new {@code CompactHashSet} containing those elements (minus duplicates)
   */
  @SafeVarargs
  public static <E extends @Nullable Object> CompactHashSet<E> create(E... elements) {
    CompactHashSet<E> set = createWithExpectedSize(elements.length);
    Collections.addAll(set, elements);
    return set;
  }

  /**
   * Creates a {@code CompactHashSet} instance, with a high enough "initial capacity" that it
   * <i>should</i> hold {@code expectedSize} elements without growth.
   *
   * @param expectedSize the number of elements you expect to add to the returned set
   * @return a new, empty {@code CompactHashSet} with enough capacity to hold {@code expectedSize}
   *     elements without resizing
   * @throws IllegalArgumentException if {@code expectedSize} is negative
   */
  public static <E extends @Nullable Object> CompactHashSet<E> createWithExpectedSize(
      int expectedSize) {
    return new CompactHashSet<>(expectedSize);
  }

  // Uses LinkedHashSet rather than HashSet so insertion order is preserved when no removals occur
  // (matching mainline CompactHashSet's contract) and CompactLinkedHashSet can share this wrapper.
  private final LinkedHashSet<E> delegate;

  CompactHashSet() {
    this.delegate = new LinkedHashSet<>();
  }

  CompactHashSet(int expectedSize) {
    checkArgument(expectedSize >= 0, "Expected size must be >= 0");
    // Pass 0 when expectedSize == 0 so J2Wasm's LinkedHashSet shares EMPTY_TABLE without eager
    // array allocation.
    this.delegate =
        expectedSize == 0
            ? new LinkedHashSet<>(0)
            : new LinkedHashSet<>(Maps.capacity(expectedSize));
  }

  @Override
  protected final Set<E> delegate() {
    return delegate;
  }

  // ForwardingSet does not forward Java 8 default methods.
  @Override
  public final void forEach(Consumer<? super E> action) {
    delegate.forEach(action);
  }

  @CanIgnoreReturnValue
  @Override
  public boolean removeIf(Predicate<? super E> filter) {
    return delegate.removeIf(filter);
  }

  @Override
  public String toString() {
    // Route through Collections2.toStringImpl(this) rather than ForwardingObject.toString() so
    // direct self-references (set.add(set)) match `this`.
    return standardToString();
  }

  /**
   * Ensures that this {@code CompactHashSet} has the smallest representation in memory, given its
   * current size. No-op in web emulation.
   */
  public void trimToSize() {}
}
