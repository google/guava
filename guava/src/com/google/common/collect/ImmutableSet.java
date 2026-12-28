/*
 * Copyright (C) 2007 The Guava Authors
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
import static com.google.common.base.Preconditions.checkNotNull;
import static com.google.common.collect.CollectPreconditions.checkNonnegative;
import static com.google.common.collect.ImmutableList.asImmutableList;
import static com.google.common.collect.Sets.equalsImpl;
import static com.google.common.collect.Sets.hashCodeImpl;
import static com.google.common.collect.Sets.newHashSetWithExpectedSize;
import static com.google.common.math.IntMath.sqrt;
import static java.lang.Math.max;
import static java.lang.Math.min;
import static java.util.Objects.requireNonNull;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.primitives.Ints;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import com.google.errorprone.annotations.concurrent.LazyInit;
import com.google.j2objc.annotations.RetainedWith;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.Serializable;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.Set;
import java.util.SortedSet;
import java.util.Spliterator;
import java.util.stream.Collector;
import org.jspecify.annotations.Nullable;

/**
 * A {@link Set} whose contents will never change, with many other important properties detailed at
 * {@link ImmutableCollection}.
 *
 * @since 2.0
 */
@GwtCompatible
@SuppressWarnings("serial") // we're overriding default serialization
public abstract class ImmutableSet<E> extends ImmutableCollection<E> implements Set<E> {
  static final int SPLITERATOR_CHARACTERISTICS =
      ImmutableCollection.SPLITERATOR_CHARACTERISTICS | Spliterator.DISTINCT;

  /**
   * Returns a {@code Collector} that accumulates the input elements into a new {@code
   * ImmutableSet}. Elements appear in the resulting set in the encounter order of the stream; if
   * the stream contains duplicates (according to {@link Object#equals(Object)}), only the first
   * duplicate in encounter order will appear in the result.
   *
   * @since 21.0
   */
  public static <E> Collector<E, ?, ImmutableSet<E>> toImmutableSet() {
    return CollectCollectors.toImmutableSet();
  }

  /**
   * Returns the empty immutable set. Preferred over {@link Collections#emptySet} for code
   * consistency, and because the return type conveys the immutability guarantee.
   *
   * <p><b>Performance note:</b> the instance returned is a singleton.
   */
  @SuppressWarnings({"unchecked"}) // fully variant implementation (never actually produces any Es)
  public static <E> ImmutableSet<E> of() {
    return (ImmutableSet<E>) RegularImmutableSet.EMPTY;
  }

  /**
   * Returns an immutable set containing the given element. Preferred over {@link
   * Collections#singleton} for code consistency, {@code null} rejection, and because the return
   * type conveys the immutability guarantee.
   */
  public static <E> ImmutableSet<E> of(E e1) {
    return new SingletonImmutableSet<>(e1);
  }

  /*
   * TODO(b/315526394): Skip the Builder entirely for the of(...) methods, since we don't need to
   * worry that we might trigger the fallback to the JDK-backed implementation? (The varargs one
   * _could_, so we could keep it as it is. Or we could convince ourselves that hash flooding is
   * unlikely in practice there, too.)
   */

  /**
   * Returns an immutable set containing the given elements, minus duplicates, in the order each was
   * first specified. That is, if multiple elements are {@linkplain Object#equals equal}, all except
   * the first are ignored.
   */
  public static <E> ImmutableSet<E> of(E e1, E e2) {
    return new Builder<E>(2).add(e1).add(e2).build();
  }

  /**
   * Returns an immutable set containing the given elements, minus duplicates, in the order each was
   * first specified. That is, if multiple elements are {@linkplain Object#equals equal}, all except
   * the first are ignored.
   */
  public static <E> ImmutableSet<E> of(E e1, E e2, E e3) {
    return new Builder<E>(3).add(e1).add(e2).add(e3).build();
  }

  /**
   * Returns an immutable set containing the given elements, minus duplicates, in the order each was
   * first specified. That is, if multiple elements are {@linkplain Object#equals equal}, all except
   * the first are ignored.
   */
  public static <E> ImmutableSet<E> of(E e1, E e2, E e3, E e4) {
    return new Builder<E>(4).add(e1).add(e2).add(e3).add(e4).build();
  }

  /**
   * Returns an immutable set containing the given elements, minus duplicates, in the order each was
   * first specified. That is, if multiple elements are {@linkplain Object#equals equal}, all except
   * the first are ignored.
   */
  public static <E> ImmutableSet<E> of(E e1, E e2, E e3, E e4, E e5) {
    return new Builder<E>(5).add(e1).add(e2).add(e3).add(e4).add(e5).build();
  }

  /**
   * Returns an immutable set containing the given elements, minus duplicates, in the order each was
   * first specified. That is, if multiple elements are {@linkplain Object#equals equal}, all except
   * the first are ignored.
   *
   * <p>The array {@code others} must not be longer than {@code Integer.MAX_VALUE - 6}.
   *
   * @since 3.0 (source-compatible since 2.0)
   */
  @SafeVarargs // For Eclipse. For internal javac we have disabled this pointless type of warning.
  public static <E> ImmutableSet<E> of(E e1, E e2, E e3, E e4, E e5, E e6, E... others) {
    Builder<E> builder =
        new Builder<E>(6 + others.length).add(e1).add(e2).add(e3).add(e4).add(e5).add(e6);
    for (E element : others) {
      builder.add(element);
    }
    return builder.build();
  }

  /**
   * Returns an immutable set containing each of {@code elements}, minus duplicates, in the order
   * each appears first in the source collection.
   *
   * <p><b>Performance note:</b> This method will sometimes recognize that the actual copy operation
   * is unnecessary; for example, {@code copyOf(copyOf(anArrayList))} will copy the data only once.
   * This reduces the expense of habitually making defensive copies at API boundaries. However, the
   * precise conditions for skipping the copy operation are undefined.
   *
   * @throws NullPointerException if any of {@code elements} is null
   * @since 7.0 (source-compatible since 2.0)
   */
  public static <E> ImmutableSet<E> copyOf(Collection<? extends E> elements) {
    /*
     * TODO(lowasser): consider checking for ImmutableAsList here
     * TODO(lowasser): consider checking for Multiset here
     */
    // Don't refer to ImmutableSortedSet by name so it won't pull in all that code
    if (elements instanceof ImmutableSet && !(elements instanceof SortedSet)) {
      @SuppressWarnings("unchecked") // all supported methods are covariant
      ImmutableSet<E> set = (ImmutableSet<E>) elements;
      if (!set.isPartialView()) {
        return set;
      }
    } else if (elements instanceof EnumSet) {
      EnumSet<?> clone = ((EnumSet<?>) elements).clone();
      ImmutableSet<?> untypedResult = ImmutableEnumSet.asImmutable(clone);
      /*
       * The result has the same type argument we started with. We just couldn't express EnumSet<E>
       * or ImmutableEnumSet<E> along the way because our own <E> isn't <E extends Enum<E>>.
       *
       * We are also performing a safe covariant cast to change <? extends E> to <E>.
       */
      @SuppressWarnings("unchecked")
      ImmutableSet<E> result = (ImmutableSet<E>) untypedResult;
      return result;
    }

    if (elements.isEmpty()) {
      // We avoid allocating anything.
      return of();
    }
    // Collection<E>.toArray() is required to contain only E instances, and all we do is read them.
    // TODO(cpovirk): Consider using Object[] anyway.
    @SuppressWarnings("unchecked")
    E[] array = (E[]) elements.toArray();
    /*
     * For a Set, we guess that it contains no duplicates. That's just a guess for purpose of
     * sizing; if the Set uses different equality semantics, it might contain duplicates according
     * to equals(), and we will deduplicate those properly, albeit at some cost in allocations.
     */
    int expectedSize =
        elements instanceof Set ? array.length : estimatedSizeForUnknownDuplication(array.length);
    return fromArrayWithExpectedSize(array, expectedSize);
  }

  /**
   * Returns an immutable set containing each of {@code elements}, minus duplicates, in the order
   * each appears first in the source iterable. This method iterates over {@code elements} only
   * once.
   *
   * <p><b>Performance note:</b> This method will sometimes recognize that the actual copy operation
   * is unnecessary; for example, {@code copyOf(copyOf(anArrayList))} should copy the data only
   * once. This reduces the expense of habitually making defensive copies at API boundaries.
   * However, the precise conditions for skipping the copy operation are undefined.
   *
   * @throws NullPointerException if any of {@code elements} is null
   */
  public static <E> ImmutableSet<E> copyOf(Iterable<? extends E> elements) {
    return (elements instanceof Collection)
        ? copyOf((Collection<? extends E>) elements)
        : copyOf(elements.iterator());
  }

  /**
   * Returns an immutable set containing each of {@code elements}, minus duplicates, in the order
   * each appears first in the source iterator.
   *
   * @throws NullPointerException if any of {@code elements} is null
   */
  public static <E> ImmutableSet<E> copyOf(Iterator<? extends E> elements) {
    // We special-case for 0 or 1 elements, but anything further is madness.
    if (!elements.hasNext()) {
      return of();
    }
    E first = elements.next();
    if (!elements.hasNext()) {
      return of(first);
    } else {
      return new ImmutableSet.Builder<E>().add(first).addAll(elements).build();
    }
  }

  /**
   * Returns an immutable set containing each of {@code elements}, minus duplicates, in the order
   * each appears first in the source array.
   *
   * @throws NullPointerException if any of {@code elements} is null
   * @since 3.0
   */
  public static <E> ImmutableSet<E> copyOf(E[] elements) {
    return fromArrayWithExpectedSize(elements, estimatedSizeForUnknownDuplication(elements.length));
  }

  private static <E> ImmutableSet<E> fromArrayWithExpectedSize(E[] elements, int expectedSize) {
    switch (elements.length) {
      case 0:
        return of();
      case 1:
        return of(elements[0]);
      default:
        Builder<E> builder = new Builder<>(expectedSize);
        for (int i = 0; i < elements.length; i++) {
          builder.add(elements[i]);
        }
        return builder.build();
    }
  }

  ImmutableSet() {}

  /** Returns {@code true} if the {@code hashCode()} method runs quickly. */
  boolean isHashCodeFast() {
    return false;
  }

  @Override
  public boolean equals(@Nullable Object object) {
    if (object == this) {
      return true;
    }
    if (object instanceof ImmutableSet
        && isHashCodeFast()
        && ((ImmutableSet<?>) object).isHashCodeFast()
        && hashCode() != object.hashCode()) {
      return false;
    }
    return equalsImpl(this, object);
  }

  @Override
  public int hashCode() {
    return hashCodeImpl(this);
  }

  // This declaration is needed to make Set.iterator() and
  // ImmutableCollection.iterator() consistent.
  @Override
  public abstract UnmodifiableIterator<E> iterator();

  abstract static class CachingAsList<E> extends ImmutableSet<E> {
    @LazyInit @RetainedWith private transient @Nullable ImmutableList<E> asList;

    @Override
    public ImmutableList<E> asList() {
      ImmutableList<E> result = asList;
      if (result == null) {
        result = asList = createAsList();
      }
      return result;
    }

    ImmutableList<E> createAsList() {
      return new RegularImmutableAsList<>(this, toArray());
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

  /*
   * This class is used to serialize all ImmutableSet instances, except for
   * ImmutableEnumSet/ImmutableSortedSet, regardless of implementation type. It
   * captures their "logical contents" and they are reconstructed using public
   * static factories. This is necessary to ensure that the existence of a
   * particular implementation type is an implementation detail.
   */
  @J2ktIncompatible // serialization
  private static final class SerializedForm implements Serializable {
    final Object[] elements;

    SerializedForm(Object[] elements) {
      this.elements = elements;
    }

    Object readResolve() {
      return copyOf(elements);
    }

    @GwtIncompatible private static final long serialVersionUID = 0;
  }

  @Override
  @J2ktIncompatible
    Object writeReplace() {
    return new SerializedForm(toArray());
  }

  @J2ktIncompatible
    private void readObject(ObjectInputStream stream) throws InvalidObjectException {
    throw new InvalidObjectException("Use SerializedForm");
  }

  /**
   * Returns a new builder. The generated builder is equivalent to the builder created by the {@link
   * Builder} constructor.
   */
  public static <E> Builder<E> builder() {
    return new Builder<>();
  }

  /**
   * Returns a new builder, expecting the specified number of distinct elements to be added.
   *
   * <p>If {@code expectedSize} is exactly the number of distinct elements added to the builder
   * before {@link Builder#build} is called, the builder is likely to perform better than an unsized
   * {@link #builder()} would have.
   *
   * <p>It is not specified if any performance benefits apply if {@code expectedSize} is close to,
   * but not exactly, the number of distinct elements added to the builder.
   *
   * @since 23.1
   */
  public static <E> Builder<E> builderWithExpectedSize(int expectedSize) {
    checkNonnegative(expectedSize, "expectedSize");
    return new Builder<>(expectedSize);
  }

  /**
   * A builder for creating {@code ImmutableSet} instances. Example:
   *
   * {@snippet :
   * static final ImmutableSet<Color> GOOGLE_COLORS =
   *     ImmutableSet.<Color>builder()
   *         .addAll(WEBSAFE_COLORS)
   *         .add(new Color(0, 191, 255))
   *         .build();
   * }
   *
   * <p>Elements appear in the resulting set in the same order they were first added to the builder.
   *
   * <p>Building does not change the state of the builder, so it is still possible to add more
   * elements and to build again.
   *
   * @since 2.0
   */
  public static class Builder<E> extends ImmutableCollection.Builder<E> {
    /*
     * State progression:
     *   1. Non-JDK-fallback Empty / Singleton (size <= 1, dedupedElements == null, jdkDelegate ==
     *      null): `firstElement` holds the sole element when size == 1 and null when size == 0 (as
     *      well as in the other states below). `expandTableThreshold` (>= 2) remembers the initial
     *      capacity hint.
     *   2. Inline SWAR (2 <= size <= 8, table == null, jdkDelegate == null):
     *      `dedupedElements` holds distinct elements in insertion order, `inlineTags` packs up to 8
     *      occupied h2 control bytes, and `expandTableThreshold` (>= 2) retains the initial
     *      capacity hint.
     *   3. Table-backed (size >= 9, table != null, jdkDelegate == null):
     *      Tier 1 (`9..255`) uses a compact linear-probing `byte[]` table (LinearTables). Tiers
     *      2..4 (`>= 256`) use an interleaved SWAR `long[]` table (SwarTables), with
     *      `expandTableThreshold` preserving
     *      `SwarTables.strideForSize(expandTableThreshold) == stride` without a separate field on
     *      Builder.
     *   4. Hash-flooding fallback (jdkDelegate != null):
     *      `jdkDelegate` deduplicates via j.u.HashSet while `dedupedElements` is guaranteed
     *      non-null and preserves insertion order. Note that `@VisibleForTesting forceJdk()` can
     *      enter this state even when `size <= 1`, in which case `firstElement == null` and
     *      `dedupedElements != null`.
     *
     * Note: ImmutableSortedSet.Builder subclasses this class via `Builder(boolean)` and overrides
     * all public methods, `copy()`, and `combine()`, leaving the private fields unused while
     * sharing `forceCopy` and `copyIfNecessary()` (the `@VisibleForTesting` `forceJdk()` hook
     * applies only to `ImmutableSet.Builder`).
     */
    private static final int MAX_SWAR_CAPACITY = SwarTables.MAX_ITEMS_75_PERCENT;

    private @Nullable E firstElement;

    /**
     * Distinct elements in insertion order. Logically {@code @Nullable Object @Nullable []} because
     * tail slots {@code >= size} are {@code null}, though declared with a non-null element type;
     * indices {@code [0, size)} are guaranteed to hold non-null {@code E} instances.
     */
    private Object @Nullable [] dedupedElements;

    private int size;
    private @Nullable Object table;
    private long inlineTags;

    /**
     * Initial capacity hint (clamped to {@code >= 2}) while {@code table == null && jdkDelegate ==
     * null}, current table growth threshold while {@code table != null}, or {@code 0} once {@code
     * jdkDelegate != null}.
     */
    private int expandTableThreshold;

    /**
     * Running sum of element hash codes. Not updated or read once in JDK-backed mode ({@code
     * jdkDelegate != null}).
     */
    private int hashCode;

    private @Nullable Set<Object> jdkDelegate;
    boolean forceCopy;

    /**
     * Creates a new builder. The returned builder is equivalent to the builder generated by {@link
     * ImmutableSet#builder}.
     */
    public Builder() {
      this(DEFAULT_INITIAL_CAPACITY);
    }

    Builder(int capacity) {
      expandTableThreshold = max(2, capacity);
    }

    Builder(@SuppressWarnings("unused") boolean subclass) {}

    @VisibleForTesting
    void forceJdk() {
      if (jdkDelegate != null) {
        return;
      }
      switchToJdk();
    }

    final void copyIfNecessary() {
      if (forceCopy) {
        copy();
        forceCopy = false;
      }
    }

    void copy() {
      if (dedupedElements != null) {
        dedupedElements = dedupedElements.clone();
      }
      if (table instanceof byte[]) {
        table = ((byte[]) table).clone();
      } else if (table != null) {
        table = ((long[]) table).clone();
      } else if (jdkDelegate != null) {
        Set<Object> copy = newHashSetWithExpectedSize(size);
        copy.addAll(jdkDelegate);
        jdkDelegate = copy;
      }
    }

    @Override
    @CanIgnoreReturnValue
    public Builder<E> add(E element) {
      checkNotNull(element);
      if (size == 0 && jdkDelegate == null) {
        firstElement = element;
        size = 1;
      } else {
        addSlow(element);
      }
      return this;
    }

    @Override
    @CanIgnoreReturnValue
    public Builder<E> add(E... elements) {
      super.add(elements);
      return this;
    }

    /**
     * Adds each element of {@code elements} to the {@code ImmutableSet}, ignoring duplicate
     * elements (only the first duplicate element is added).
     *
     * @param elements the elements to add
     * @return this {@code Builder} object
     * @throws NullPointerException if {@code elements} is null or contains a null element
     */
    @Override
    @CanIgnoreReturnValue
    public Builder<E> addAll(Iterable<? extends E> elements) {
      super.addAll(elements);
      return this;
    }

    @Override
    @CanIgnoreReturnValue
    public Builder<E> addAll(Iterator<? extends E> elements) {
      super.addAll(elements);
      return this;
    }

    @CanIgnoreReturnValue
    @SuppressWarnings("unchecked") // other.dedupedElements[0..otherSize) holds E instances
    Builder<E> combine(Builder<E> other) {
      if (other.firstElement != null) {
        add(other.firstElement);
      } else if (other.size > 0) {
        int otherSize = other.size;
        Object[] otherElements = requireNonNull(other.dedupedElements);
        for (int i = 0; i < otherSize; i++) {
          add((E) requireNonNull(otherElements[i]));
        }
      }
      return this;
    }

    @Override
    public ImmutableSet<E> build() {
      switch (size) {
        case 0:
          return of();
        case 1:
          if (firstElement != null) {
            return of(firstElement);
          } else {
            @SuppressWarnings("unchecked") // only E instances were added
            E single = (E) requireNonNull(dedupedElements)[0];
            return of(single);
          }
        default:
          return buildMulti();
      }
    }

    /**
     * Finalizes a multi-element ({@code size >= 2}) set, shrinking oversized tables and checking
     * for adversarial flooding chains. Split out from {@link #build()} so {@link #build()} stays
     * small enough for HotSpot C2 to inline at callers.
     */
    private ImmutableSet<E> buildMulti() {
      forceCopy = true;
      Object table = this.table;
      if (table != null) {
        if (size <= LinearTables.MAX_SIZE) {
          if (!(table instanceof byte[])
              || LinearTables.chooseTableSize(size) < ((byte[]) table).length) {
            rebuildTableForCapacity(size);
            table = this.table;
          }
          if (table != null) {
            byte[] byteTable = (byte[]) table;
            if (size > LinearTables.maxRunLength(byteTable.length)
                && LinearTables.hashFloodingDetected(byteTable)) {
              switchToJdk();
            }
          }
        } else {
          long[] longTable = (long[]) table;
          int currentStride = SwarTables.strideForSize(expandTableThreshold);
          int currentGroups = SwarTables.numGroupsForStride(longTable.length, currentStride);
          int targetGroups = SwarTables.chooseNumGroups(size);
          int targetStride = SwarTables.strideForSize(size);
          // Stride must match targetStride because RegularImmutableSet derives stride from
          // elements.length. Group count does not need to be exact; tolerating up to 4/3x target
          // groups splits the 2x growth interval in half (capping slack at 25%) to avoid
          // rebuilding on every build().
          if (currentStride > targetStride
              || (long) currentGroups * 3L > (long) targetGroups * 4L) {
            longTable =
                rebuildSwarTable(targetGroups, targetStride, requireNonNull(dedupedElements), size);
            if (longTable == null) {
              switchToJdk();
            } else {
              this.table = longTable;
              expandTableThreshold = SwarTables.maxItems(targetGroups, targetStride);
              currentStride = targetStride;
              currentGroups = targetGroups;
            }
          }
          if (longTable != null
              && SwarTables.hasLongFullGroupChain(
                  longTable, /* tableStart= */ 0, currentStride, currentGroups)) {
            switchToJdk();
          }
        }
      }
      Object[] elements = requireNonNull(dedupedElements);
      if (size < elements.length) {
        elements = Arrays.copyOf(elements, size, Object[].class);
      }
      if (jdkDelegate != null) {
        return new JdkBackedImmutableSet<>(jdkDelegate, asImmutableList(elements));
      } else {
        Object finalTable = this.table;
        return (finalTable == null)
            ? new RegularImmutableSet<>(elements, hashCode, inlineTags)
            : new RegularImmutableSet<>(elements, hashCode, finalTable);
      }
    }

    private void rebuildTableForCapacity(int targetCapacity) {
      Object[] elements = requireNonNull(dedupedElements);
      if (targetCapacity <= LinearTables.MAX_SIZE) {
        int tableSize = LinearTables.chooseTableSize(targetCapacity);
        byte[] newTable = rebuildByteTable(tableSize, elements, size);
        if (newTable == null) {
          switchToJdk();
        } else {
          table = newTable;
          expandTableThreshold = min(tableSize >>> 1, LinearTables.MAX_SIZE);
        }
      } else {
        int numGroups = SwarTables.chooseNumGroups(targetCapacity);
        int stride = SwarTables.strideForSize(targetCapacity);
        long[] newTable = rebuildSwarTable(numGroups, stride, elements, size);
        if (newTable == null) {
          switchToJdk();
        } else {
          table = newTable;
          expandTableThreshold = SwarTables.maxItems(numGroups, stride);
        }
      }
    }

    private void switchToJdk() {
      Set<Object> delegate = newHashSetWithExpectedSize(size);
      if (firstElement != null) {
        delegate.add(firstElement);
        Object[] elements = new Object[expandTableThreshold];
        elements[0] = firstElement;
        dedupedElements = elements;
        firstElement = null;
      } else if (dedupedElements != null) {
        for (int i = 0; i < size; i++) {
          delegate.add(dedupedElements[i]);
        }
      } else {
        dedupedElements = new Object[expandTableThreshold];
      }
      jdkDelegate = delegate;
      table = null;
      inlineTags = 0L;
      expandTableThreshold = 0;
    }

    /**
     * Returns a copy of {@code elements} grown to hold at least {@code elements.length + 1}
     * elements, with {@code e} written at {@code elements.length}.
     */
    private static Object[] growAndAdd(Object[] elements, Object e) {
      checkArgument(
          elements.length < Integer.MAX_VALUE, "cannot store more than Integer.MAX_VALUE elements");
      int doubled = elements.length << 1;
      Object[] grown =
          Arrays.copyOf(elements, (doubled < 0) ? Integer.MAX_VALUE : doubled, Object[].class);
      grown[elements.length] = e;
      return grown;
    }

    private void addDedupedElement(E e) {
      Object[] elements = requireNonNull(dedupedElements);
      int oldSize = size;
      if (oldSize < elements.length) {
        elements[oldSize] = e;
      } else {
        dedupedElements = growAndAdd(elements, e);
      }
      size = oldSize + 1;
    }

    /**
     * Handles a {@link #add(Object)} call other than the non-{@code forceJdk()} empty-to-singleton
     * transition: copy-on-write, Tier-1 {@code byte[]}, Tiers 2–4 SWAR {@code long[]}, JDK-delegate
     * fallback, and inline SWAR {@code 1..8}. This method is split out from {@link #add(Object)} so
     * that that method stays small enough for HotSpot C2 to inline at callers.
     */
    private void addSlow(E e) {
      copyIfNecessary();
      Object table = this.table;
      if (table != null) {
        int eHash = e.hashCode();
        int smearedHash = Hashing.smear(eHash);
        Object[] elements = requireNonNull(dedupedElements);
        if (table instanceof byte[]) {
          byte[] byteTable = (byte[]) table;
          int mask = byteTable.length - 1;
          int probes = 0;
          for (int pos = smearedHash & mask; ; pos = (pos + 1) & mask) {
            int elementIndex = (byteTable[pos] & 0xFF) - 1;
            if (elementIndex < 0) {
              if (size == expandTableThreshold) {
                expandAndInsert(e, eHash);
              } else {
                addDedupedElement(e);
                hashCode += eHash;
                byteTable[pos] = (byte) size;
              }
              return;
            } else if (elements[elementIndex].equals(e)) {
              return;
            } else if (LinearTables.reachedProbeLimit(++probes, byteTable.length)) {
              fallbackToJdk(e);
              return;
            }
          }
        } else {
          long[] longTable = (long[]) table;
          int h2 = SwarTables.h2(smearedHash);
          long broadcastTag = SwarTables.broadcastTag(h2);
          int stride = SwarTables.strideForSize(expandTableThreshold);
          int numGroups = SwarTables.numGroupsForStride(longTable.length, stride);
          int tableEnd = longTable.length;
          int groupBase = SwarTables.fastRange(smearedHash, numGroups) * stride;
          int probes = 0;
          int tagMatches = 0;
          while (true) {
            long groupTags = longTable[groupBase];
            for (long matchMask = SwarTables.matchTags(groupTags, broadcastTag);
                matchMask != 0L;
                matchMask &= matchMask - 1) {
              int lane = SwarTables.firstLane(matchMask);
              int existingIndex = SwarTables.readIndexForStride(longTable, groupBase, stride, lane);
              if (elements[existingIndex].equals(e)) {
                return;
              } else if (++tagMatches >= SwarTables.MAX_TAG_MATCHES) {
                fallbackToJdk(e);
                return;
              }
            }
            long emptyMask = SwarTables.emptyLanes(groupTags);
            if (emptyMask != 0L) {
              if (size == expandTableThreshold) {
                expandAndInsert(e, eHash);
              } else {
                int elementIndex = size;
                addDedupedElement(e);
                hashCode += eHash;
                int lane = SwarTables.firstLane(emptyMask);
                SwarTables.writeSlot(
                    longTable, groupBase, stride, groupTags, h2, lane, elementIndex);
              }
              return;
            }
            if (SwarTables.reachedProbeLimit(++probes, numGroups)) {
              fallbackToJdk(e);
              return;
            }
            groupBase += stride;
            if (groupBase == tableEnd) {
              groupBase = 0;
            }
          }
        }
      } else if (jdkDelegate != null) {
        if (jdkDelegate.add(e)) {
          addDedupedElement(e);
        }
      } else {
        int oldSize = size;
        if (oldSize == 1) {
          E e0 = requireNonNull(firstElement);
          int h0 = e0.hashCode();
          int h1 = e.hashCode();
          if (h0 == h1 && e0.equals(e)) {
            return;
          }
          Object[] elements = new Object[expandTableThreshold];
          elements[0] = e0;
          elements[1] = e;
          dedupedElements = elements;
          firstElement = null;
          size = 2;
          hashCode = h0 + h1;
          inlineTags =
              ((long) SwarTables.h2(Hashing.smear(h0)))
                  | (((long) SwarTables.h2(Hashing.smear(h1))) << 8);
        } else {
          int eHash = e.hashCode();
          int h2 = SwarTables.h2(Hashing.smear(eHash));
          long groupTags = inlineTags;
          Object[] elements = requireNonNull(dedupedElements);
          for (long matchMask = SwarTables.matchTags(groupTags, SwarTables.broadcastTag(h2));
              matchMask != 0L;
              matchMask &= matchMask - 1) {
            if (elements[SwarTables.firstLane(matchMask)].equals(e)) {
              return;
            }
          }
          if (oldSize < 8) {
            addDedupedElement(e);
            inlineTags = groupTags | (((long) h2) << (oldSize << 3));
            hashCode += eHash;
          } else {
            promoteToTable(e, eHash);
          }
        }
      }
    }

    /**
     * Transitions from inline mode ({@code size == 8}) to a Tier-1 {@code byte[]} table (or Tier-2+
     * SWAR {@code long[]} table when {@code expectedSize > 255}) on the 9th item.
     */
    private void promoteToTable(E e, int eHash) {
      addDedupedElement(e);
      hashCode += eHash;
      inlineTags = 0L;
      // expandTableThreshold still holds the caller's expectedSize hint (>= 2).
      rebuildTableForCapacity(Ints.constrainToRange(expandTableThreshold, 9, MAX_SWAR_CAPACITY));
    }

    private void fallbackToJdk(E e) {
      switchToJdk();
      if (requireNonNull(jdkDelegate).add(e)) {
        addDedupedElement(e);
      }
    }

    /**
     * Expands the table's capacity and inserts {@code e} into both {@link #dedupedElements} and
     * (via {@link #rebuildTableForCapacity}) the table.
     *
     * <p>Callers should invoke this only when {@code size == expandTableThreshold}.
     */
    private void expandAndInsert(E e, int eHash) {
      if (size >= MAX_SWAR_CAPACITY) {
        fallbackToJdk(e);
        return;
      }
      addDedupedElement(e);
      hashCode += eHash;
      // Tier-1 byte[] sizing already rounds up to a power of two (doubling automatically on
      // growth), whereas SWAR group counts are exact and must double explicitly for amortized O(1).
      int targetCapacity =
          (size > LinearTables.MAX_SIZE)
              ? (size > MAX_SWAR_CAPACITY / 2 ? MAX_SWAR_CAPACITY : size << 1)
              : size;
      rebuildTableForCapacity(targetCapacity);
    }

    /**
     * Builds a Tier-1 {@code byte[]} hash table of length {@code tableSize} for {@code
     * elements[0..n)}, returning {@code null} if any probe chain reaches {@link
     * LinearTables#maxProbes}. Called by {@link #rebuildTableForCapacity} on table promotion,
     * expansion, or {@link #buildMulti()} shrinking.
     */
    private static byte @Nullable [] rebuildByteTable(int tableSize, Object[] elements, int n) {
      byte[] table = new byte[tableSize];
      int mask = tableSize - 1;
      int maxProbes = LinearTables.maxProbes(tableSize);
      for (int i = 0; i < n; i++) {
        int smearedHash = Hashing.smear(elements[i].hashCode());
        int probes = 0;
        for (int pos = smearedHash & mask; ; pos = (pos + 1) & mask) {
          if (table[pos] == 0) {
            table[pos] = (byte) (i + 1);
            break;
          } else if (++probes >= maxProbes) {
            return null;
          }
        }
      }
      return table;
    }

    /**
     * Builds a new tiered interleaved SWAR table from the first {@code n} distinct objects in
     * {@code elements}, or returns {@code null} if a probe chain reaches {@link
     * SwarTables#maxGroupProbes(int)} or a tag-match cluster reaches {@link
     * SwarTables#MAX_TAG_MATCHES}.
     *
     * <p>Kept co-located with {@link #addSlow} rather than in {@link SwarTables} because {@code
     * ImmutableSet.Builder} is the sole flat-element-array SWAR table builder.
     */
    private static long @Nullable [] rebuildSwarTable(
        int numGroups, int stride, Object[] elements, int n) {
      long[] table = new long[numGroups * stride];
      int tableEnd = table.length;
      int maxProbes = SwarTables.maxGroupProbes(numGroups);
      for (int i = 0; i < n; i++) {
        int smearedHash = Hashing.smear(elements[i].hashCode());
        int h2 = SwarTables.h2(smearedHash);
        long broadcastTag = SwarTables.broadcastTag(h2);
        int groupBase = SwarTables.fastRange(smearedHash, numGroups) * stride;
        int probes = 0;
        int tagMatches = 0;
        while (true) {
          long groupTags = table[groupBase];
          tagMatches += Long.bitCount(SwarTables.matchTags(groupTags, broadcastTag));
          if (tagMatches >= SwarTables.MAX_TAG_MATCHES) {
            return null;
          }
          long emptyMask = SwarTables.emptyLanes(groupTags);
          if (emptyMask != 0L) {
            int lane = SwarTables.firstLane(emptyMask);
            SwarTables.writeSlot(table, groupBase, stride, groupTags, h2, lane, i);
            break;
          }
          if (++probes >= maxProbes) {
            return null;
          }
          groupBase += stride;
          if (groupBase == tableEnd) {
            groupBase = 0;
          }
        }
      }
      return table;
    }
  }

  private static int estimatedSizeForUnknownDuplication(int inputElementsIncludingAnyDuplicates) {
    if (inputElementsIncludingAnyDuplicates
        < ImmutableCollection.Builder.DEFAULT_INITIAL_CAPACITY) {
      return inputElementsIncludingAnyDuplicates;
    }
    // Guess the size is "halfway between" all duplicates and no duplicates, on a log scale.
    return max(
        ImmutableCollection.Builder.DEFAULT_INITIAL_CAPACITY,
        sqrt(inputElementsIncludingAnyDuplicates, RoundingMode.CEILING));
  }

  @GwtIncompatible @J2ktIncompatible   private static final long serialVersionUID = 0xcafebabe;
}
