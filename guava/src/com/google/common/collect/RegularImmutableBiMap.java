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
import static com.google.common.base.Preconditions.checkPositionIndex;
import static com.google.common.collect.CollectPreconditions.checkEntryNotNull;
import static java.util.Objects.requireNonNull;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.annotations.VisibleForTesting;
import com.google.errorprone.annotations.concurrent.LazyInit;
import com.google.j2objc.annotations.RetainedWith;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.Serializable;
import java.util.Arrays;
import java.util.function.BiConsumer;
import org.jspecify.annotations.Nullable;

/**
 * Bimap with zero or more mappings, backed by a flat alternating key/value array and interleaved
 * 8-slot SWAR Swiss hash tables via {@link SwarTables}.
 *
 * <p>For non-empty maps ({@code n >= 2}), {@link #alternatingKeysAndValues} stores {@code k0, v0,
 * k1, v1, ...} in insertion order, while {@link #tables} stores both the forward key table ({@code
 * [0, half)}) and the inverse value table ({@code [half, 2 * half)}) in a single {@code long[]}
 * array of power-of-two 8-slot groups probed by triangular numbers ({@code g, g+1, g+3, g+6, ...})
 * at {@code <= 7/8 = 87.5%} max load factor (see {@link SwarTables} for group layout and bit
 * operations):
 *
 * <ul>
 *   <li>{@code table[base]}: 64-bit SWAR control word containing 8 one-byte tags ({@code 0x00} for
 *       empty, {@code 0x80 | h2} for occupied, where {@code h2} is the top 7-bit fingerprint from
 *       {@link SwarTables#h2}).
 *   <li>{@code table[base + 1 .. base + stride - 1]}: 8 packed entry indices into {@code
 *       alternatingKeysAndValues}, sized across four tiers via {@link SwarTables#strideForSize}:
 *       {@link SwarTables#STRIDE_8} for {@code n <= 256}, {@link SwarTables#STRIDE_16} for {@code n
 *       <= 65,536}, {@link SwarTables#STRIDE_24} for {@code n <= 16,777,216}, and {@link
 *       SwarTables#STRIDE_32} for {@code n > 16,777,216}.
 * </ul>
 *
 * <p>Because construction must already hash and probe every value to enforce {@code BiMap} value
 * uniqueness and guard against value-table hash flooding, retaining the built inverse table in
 * {@code tables[half .. 2 * half)} avoids both discarding construction-time work and duplicating
 * value hashing or table construction when {@link #inverse()}, {@link #values()}, or {@link
 * #containsValue} is used. Likewise, {@link #hashCode} is accumulated once for both directions, and
 * {@link #inverse()} lazily allocates only a thin {@link Inverse} view wrapper sharing {@link
 * #tables} and {@link #alternatingKeysAndValues}.
 *
 * <p>If insertion exceeds {@link SwarTables#MAX_TAG_MATCHES} non-equal tag comparisons or {@link
 * SwarTables#maxGroupProbes} full groups along triangular probing, or if post-build validation
 * detects a long full-group chain via {@link SwarTables#hasLongFullGroupChain} in either half (when
 * {@link SwarTables#canHaveLongFullGroupChain} holds), construction falls back to {@link
 * JdkBackedImmutableBiMap}.
 *
 * @author Louis Wasserman
 */
@GwtCompatible
@SuppressWarnings("serial") // uses writeReplace(), not default serialization
final class RegularImmutableBiMap<K, V> extends ImmutableBiMap<K, V> {
  private static final Object[] EMPTY_OBJECT_ARRAY = new Object[0];

  static final RegularImmutableBiMap<Object, Object> EMPTY =
      new RegularImmutableBiMap<>(null, EMPTY_OBJECT_ARRAY, 0);

  /**
   * Target max entries per 8-slot group (87.5% max load factor). With power-of-two group counts,
   * mean load across sizes is ~61% (~3 empty lanes/group), while small maps ({@code 2 <= n <= 7})
   * fit in a single 8-slot group per direction (48 bytes total for both tables).
   */
  private static final int MAX_PER_GROUP = 7;

  private static final int KEY_OFFSET = 0;
  private static final int VALUE_OFFSET = 1;

  /**
   * For {@code EMPTY}: {@code null}. Otherwise, a single {@code long[]} holding the forward key
   * SWAR Swiss table in {@code [0, tables.length >>> 1)} and the inverse value SWAR Swiss table in
   * {@code [tables.length >>> 1, tables.length)}.
   */
  private final transient long @Nullable [] tables;

  /** Exact-sized ({@code 2 * size}) flat array storing {@code k0, v0, k1, v1, ...}. */
  @VisibleForTesting final transient Object[] alternatingKeysAndValues;

  private final transient int hashCode;

  // Only the thin Inverse view wrapper is created lazily; `tables` already retains the
  // inverse hash table built at construction time so value-hashing work is not duplicated.
  @LazyInit @RetainedWith private transient @Nullable ImmutableBiMap<V, K> inverse;

  static <K, V> ImmutableBiMap<K, V> fromEntries(Entry<K, V>... entries) {
    int n = entries.length;
    if (n == 0) {
      return ImmutableBiMap.of();
    }
    if (n == 1) {
      Entry<K, V> onlyEntry = requireNonNull(entries[0]);
      return ImmutableBiMap.of(onlyEntry.getKey(), onlyEntry.getValue());
    }
    checkMaxEntryCount(n);
    @Nullable Object[] alternatingKeysAndValues = new @Nullable Object[n * 2];
    for (int i = 0; i < n; i++) {
      Entry<K, V> entry = requireNonNull(entries[i]);
      K key = entry.getKey();
      V value = entry.getValue();
      checkEntryNotNull(key, value);
      alternatingKeysAndValues[i << 1] = key;
      alternatingKeysAndValues[(i << 1) + 1] = value;
    }
    return fromAlternatingKeysAndValues(n, alternatingKeysAndValues);
  }

  static <K, V> ImmutableBiMap<K, V> fromAlternatingKeysAndValues(
      int n, @Nullable Object[] alternatingKeysAndValues) {
    checkMaxEntryCount(n);
    checkPositionIndex(n, alternatingKeysAndValues.length >>> 1);
    if (n == 0) {
      return ImmutableBiMap.of();
    }
    if (n == 1) {
      @SuppressWarnings("unchecked") // even indices store K
      K key = (K) alternatingKeysAndValues[0];
      @SuppressWarnings("unchecked") // odd indices store V
      V value = (V) alternatingKeysAndValues[1];
      checkEntryNotNull(key, value);
      return ImmutableBiMap.of(key, value);
    }
    /*
     * Safe cast: every element in [0, 2 * n) is verified non-null via checkEntryNotNull below
     * before `akv` escapes into the returned RegularImmutableBiMap.
     */
    @SuppressWarnings("nullness")
    Object[] akv =
        (n * 2 == alternatingKeysAndValues.length)
            ? alternatingKeysAndValues
            : Arrays.copyOf(alternatingKeysAndValues, n * 2);

    // Validate all entries non-null up front so duplicate-key checks never mask a null value.
    for (int i = 0; i < n; i++) {
      checkEntryNotNull(akv[i << 1], akv[(i << 1) + 1]);
    }

    int numGroups = SwarTables.chooseNumGroups(n, MAX_PER_GROUP);
    int stride = SwarTables.strideForSize(n);
    long halfLong = (long) numGroups * stride;
    if (halfLong > Integer.MAX_VALUE / 2) {
      return JdkBackedImmutableBiMap.createFromAlternatingKeysAndValues(n, akv);
    }
    int half = (int) halfLong;
    int groupMask = numGroups - 1;
    int maxProbes = SwarTables.maxGroupProbes(numGroups);
    long[] tables = new long[half * 2];
    int hashCode = 0;

    for (int i = 0; i < n; i++) {
      int pos = i << 1;
      Object key = akv[pos];
      Object value = akv[pos + 1];
      int keyHash = key.hashCode();
      int valueHash = value.hashCode();
      int keyInsert =
          SwarTables.insertAlternating(
              tables,
              /* tableStart= */ 0,
              stride,
              groupMask,
              akv,
              KEY_OFFSET,
              key,
              Hashing.smear(keyHash),
              /* entryIndex= */ i,
              maxProbes);
      if (keyInsert == SwarTables.FLOODED) {
        return JdkBackedImmutableBiMap.createFromAlternatingKeysAndValues(n, akv);
      } else if (keyInsert != SwarTables.INSERTED) {
        int existingPos = keyInsert << 1;
        throw conflictException(
            "key", akv[existingPos] + "=" + akv[existingPos + 1], key + "=" + value);
      }
      int valueInsert =
          SwarTables.insertAlternating(
              tables,
              /* tableStart= */ half,
              stride,
              groupMask,
              akv,
              VALUE_OFFSET,
              value,
              Hashing.smear(valueHash),
              /* entryIndex= */ i,
              maxProbes);
      if (valueInsert == SwarTables.FLOODED) {
        return JdkBackedImmutableBiMap.createFromAlternatingKeysAndValues(n, akv);
      } else if (valueInsert != SwarTables.INSERTED) {
        int existingPos = valueInsert << 1;
        throw conflictException(
            "value", akv[existingPos] + "=" + akv[existingPos + 1], key + "=" + value);
      }
      hashCode += keyHash ^ valueHash;
    }
    if (SwarTables.canHaveLongFullGroupChain(numGroups)
        && (SwarTables.hasLongFullGroupChain(
                tables, /* tableStart= */ 0, stride, numGroups, maxProbes)
            || SwarTables.hasLongFullGroupChain(
                tables, /* tableStart= */ half, stride, numGroups, maxProbes))) {
      return JdkBackedImmutableBiMap.createFromAlternatingKeysAndValues(n, akv);
    }
    return new RegularImmutableBiMap<>(tables, akv, hashCode);
  }

  private RegularImmutableBiMap(
      long @Nullable [] tables, Object[] alternatingKeysAndValues, int hashCode) {
    this.tables = tables;
    this.alternatingKeysAndValues = alternatingKeysAndValues;
    this.hashCode = hashCode;
  }

  @SuppressWarnings("unchecked") // forward lookups return V from odd indices
  @Override
  public @Nullable V get(@Nullable Object key) {
    if (key == null || tables == null) {
      return null;
    }
    Object result =
        lookup(
            tables,
            /* tableStart= */ 0,
            /* tableLength= */ tables.length >>> 1,
            alternatingKeysAndValues,
            KEY_OFFSET,
            key);
    /*
     * Avoid casting @Nullable Object directly to @Nullable V due to
     * https://github.com/jspecify/checker-framework/issues/8.
     */
    if (result == null) {
      return null;
    } else {
      return (V) result;
    }
  }

  @Override
  public ImmutableSet<Entry<K, V>> entrySet() {
    return isEmpty()
        ? ImmutableSet.of()
        : ImmutableMapEntrySet.FlatEntrySet.forForward(this, alternatingKeysAndValues);
  }

  @Override
  public ImmutableSet<K> keySet() {
    return isEmpty()
        ? ImmutableSet.of()
        : new FlatKeySet<>(this, alternatingKeysAndValues, KEY_OFFSET);
  }

  @Override
  public void forEach(BiConsumer<? super K, ? super V> action) {
    checkNotNull(action);
    for (int i = 0; i < alternatingKeysAndValues.length; i += 2) {
      @SuppressWarnings("unchecked") // even indices store K
      K key = (K) alternatingKeysAndValues[i];
      @SuppressWarnings("unchecked") // odd indices store V
      V value = (V) alternatingKeysAndValues[i + 1];
      action.accept(key, value);
    }
  }

  @Override
  public boolean equals(@Nullable Object object) {
    return ImmutableMapEntrySet.FlatEntrySet.equalsForward(this, alternatingKeysAndValues, object);
  }

  @Override
  boolean isHashCodeFast() {
    return true;
  }

  @Override
  public int hashCode() {
    return hashCode;
  }

  @Override
  boolean isPartialView() {
    return false;
  }

  @Override
  public int size() {
    return alternatingKeysAndValues.length >>> 1;
  }

  @Override
  public ImmutableBiMap<V, K> inverse() {
    if (isEmpty()) {
      return ImmutableBiMap.of();
    }
    ImmutableBiMap<V, K> result = inverse;
    if (result == null) {
      result = inverse = new Inverse();
    }
    return result;
  }

  // redeclare to help optimizers with b/310253115
  @SuppressWarnings("RedundantOverride")
  @Override
  @J2ktIncompatible
  @GwtIncompatible
    Object writeReplace() {
    return super.writeReplace();
  }

  private static final class FlatKeySet<E> extends IndexedImmutableSet<E> {
    private final transient ImmutableMap<E, ?> map;
    private final transient Object[] alternatingKeysAndValues;
    private final transient int offset;

    FlatKeySet(ImmutableMap<E, ?> map, Object[] alternatingKeysAndValues, int offset) {
      this.map = map;
      this.alternatingKeysAndValues = alternatingKeysAndValues;
      this.offset = offset;
    }

    @Override
    public int size() {
      return alternatingKeysAndValues.length >>> 1;
    }

    @Override
    public boolean contains(@Nullable Object object) {
      return map.containsKey(object);
    }

    @Override
    @SuppressWarnings("unchecked") // offset selects K (0) or V (1) elements of type E
    E get(int index) {
      checkElementIndex(index, size());
      return (E) alternatingKeysAndValues[(index << 1) + offset];
    }

    @Override
    boolean isPartialView() {
      return true;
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

  private final class Inverse extends ImmutableBiMap<V, K> {

    @Override
    public int size() {
      return RegularImmutableBiMap.this.size();
    }

    @Override
    public ImmutableBiMap<K, V> inverse() {
      return RegularImmutableBiMap.this;
    }

    @Override
    public void forEach(BiConsumer<? super V, ? super K> action) {
      checkNotNull(action);
      for (int i = 0; i < alternatingKeysAndValues.length; i += 2) {
        @SuppressWarnings("unchecked") // even indices store K
        K key = (K) alternatingKeysAndValues[i];
        @SuppressWarnings("unchecked") // odd indices store V
        V value = (V) alternatingKeysAndValues[i + 1];
        action.accept(value, key);
      }
    }

    @Override
    public boolean equals(@Nullable Object object) {
      return ImmutableMapEntrySet.FlatEntrySet.equalsInverse(
          this, alternatingKeysAndValues, object);
    }

    @SuppressWarnings("unchecked") // inverse lookups return K from even indices
    @Override
    public @Nullable K get(@Nullable Object value) {
      if (value == null || tables == null) {
        return null;
      }
      int half = tables.length >>> 1;
      Object result =
          lookup(
              tables,
              /* tableStart= */ half,
              /* tableLength= */ half,
              alternatingKeysAndValues,
              VALUE_OFFSET,
              value);
      if (result == null) {
        return null;
      } else {
        return (K) result;
      }
    }

    @Override
    public ImmutableSet<V> keySet() {
      return new FlatKeySet<>(this, alternatingKeysAndValues, VALUE_OFFSET);
    }

    @Override
    public ImmutableSet<Entry<V, K>> entrySet() {
      return ImmutableMapEntrySet.FlatEntrySet.forInverse(this, alternatingKeysAndValues);
    }

    @Override
    boolean isHashCodeFast() {
      return true;
    }

    @Override
    public int hashCode() {
      return hashCode;
    }

    @Override
    boolean isPartialView() {
      return false;
    }

    @Override
    @J2ktIncompatible
    @GwtIncompatible
        Object writeReplace() {
      return new InverseSerializedForm<>(RegularImmutableBiMap.this);
    }

    @J2ktIncompatible // java.io.ObjectInputStream
    private void readObject(ObjectInputStream stream) throws InvalidObjectException {
      throw new InvalidObjectException("Use InverseSerializedForm");
    }
  }

  @J2ktIncompatible // serialization
  private static final class InverseSerializedForm<K, V> implements Serializable {
    private final ImmutableBiMap<K, V> forward;

    InverseSerializedForm(ImmutableBiMap<K, V> forward) {
      this.forward = forward;
    }

    Object readResolve() {
      return forward.inverse();
    }

    @GwtIncompatible private static final long serialVersionUID = 1;
  }

  // -------------------------------------------------------------------------
  // Private SWAR lookup helper
  // -------------------------------------------------------------------------

  /**
   * Searches the sub-table {@code tables[tableStart .. tableStart + tableLength)} for {@code
   * target} (matching against {@code akv[(idx << 1) + keyOffset]} and returning the paired {@code
   * akv[pos ^ 1]}).
   *
   * <p>Dispatches to {@link SwarTables#lookupAlternating8}, {@link SwarTables#lookupAlternating16},
   * and {@link SwarTables#lookupAlternating} so {@link #get}, {@link Inverse#get}, and this helper
   * stay compact (well under HotSpot C2's 325-bytecode {@code FreqInlineSize} limit).
   */
  private static @Nullable Object lookup(
      long[] tables, int tableStart, int tableLength, Object[] akv, int keyOffset, Object target) {
    int smearedHash = Hashing.smear(target.hashCode());
    int n = akv.length >>> 1;
    if (n <= SwarTables.TIER1_MAX_SIZE) {
      return SwarTables.lookupAlternating8(
          tables, tableStart, tableLength, akv, keyOffset, target, smearedHash);
    } else if (n <= SwarTables.TIER2_MAX_SIZE) {
      return SwarTables.lookupAlternating16(
          tables, tableStart, tableLength, akv, keyOffset, target, smearedHash);
    } else {
      return SwarTables.lookupAlternating(
          tables,
          tableStart,
          SwarTables.strideForSize(n),
          tableLength,
          akv,
          keyOffset,
          target,
          smearedHash);
    }
  }
}
