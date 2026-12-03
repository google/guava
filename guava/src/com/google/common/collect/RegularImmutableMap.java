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
import java.io.Serializable;
import java.util.Arrays;
import java.util.function.BiConsumer;
import org.jspecify.annotations.Nullable;

/**
 * Implementation of {@link ImmutableMap} used for 0 entries and for 2+ entries. Additional
 * implementations exist for particular cases, like {@link ImmutableTable} views and hash flooding.
 *
 * <p><strong>Single-class layout:</strong> Every non-singleton, non-flooded map uses this single
 * concrete class with just two instance fields ({@link #alternatingKeysAndValues} and {@link
 * #hashTable}). Keeping a single concrete class (rather than separate subclasses per table tier)
 * keeps call sites that mix {@link SingletonImmutableBiMap} and {@code RegularImmutableMap}
 * bimorphic ({@code TypeProfileWidth == 2}) so HotSpot C2 can inline {@link #get} cleanly, keeps
 * instances compact (16 bytes under Compact Object Headers), and preserves single-type
 * compatibility for field-level serializers.
 *
 * <p><strong>Flat entry storage:</strong> Entries are stored in insertion order in {@link
 * #alternatingKeysAndValues} as {@code [k0, v0, k1, v1, ...]}, trimmed to exact length {@code 2 *
 * size}. This eliminates per-entry {@link ImmutableMapEntry} allocations at construction time;
 * {@link #entrySet} materializes {@link java.util.AbstractMap.SimpleImmutableEntry} instances on
 * demand via {@link ImmutableMapEntrySet.FlatEntrySet} (which HotSpot C2 scalar-replaces in typical
 * iteration loops).
 *
 * <p><strong>Two-tier open-addressed hash table:</strong> {@link #hashTable} adapts to map size
 * {@code n}:
 *
 * <ul>
 *   <li>{@code n == 0}: {@code hashTable == null} and {@code alternatingKeysAndValues ==
 *       EMPTY_KV_ARRAY}.
 *   <li><strong>Tier 1 ({@code 1 <= n <= 255}) — linear-probing {@code byte[]}:</strong> Power-of-2
 *       length ({@code 2..512}) at {@code <= 50%} load factor. Each slot stores a 0-based entry
 *       index ({@code 0..254}, referencing {@code alternatingKeysAndValues[2 * idx]}) or {@link
 *       #ABSENT_BYTE} ({@code -1}, unsigned {@code 0xFF}) for empty slots. Storing 0-based indices
 *       with {@code -1} as the sentinel avoids subtracting 1 on every probe hit and produces
 *       tighter HotSpot C2 code than 1-based indices with a {@code 0} sentinel.
 *   <li><strong>Tier 2 ({@code n >= 256}) — interleaved 8-slot SWAR SwissTable in {@code
 *       long[]}:</strong> Power-of-2 number of 8-slot groups probed by triangular numbers ({@code
 *       g, g+1, g+3, g+6, ...}). Each group places its 8 control bytes in word 0 ({@code 0x00} =
 *       empty, {@code 0x80..0xFF} = full with 7-bit H2 tag) immediately followed by its 8 entry
 *       indices in the same cache line:
 *       <ul>
 *         <li><em>SWAR-16 ({@code 256 <= n <= 65,536}):</em> stride 3 longs/group (1 tag word + 2
 *             words packing four unsigned 16-bit entry indices each) at {@code <= 6/8 = 75%} load
 *             factor.
 *         <li><em>SWAR-32 ({@code n > 65,536}):</em> stride 5 longs/group (1 tag word + 4 words
 *             packing two 32-bit entry indices each) at {@code <= 4/5 = 80%} load factor.
 *       </ul>
 *       The group count is recovered from {@code table.length} inside {@link SwarTables}, avoiding
 *       a mask field on the map object.
 * </ul>
 *
 * <p><strong>Hash-flooding protection:</strong> Construction aborts with {@link
 * BucketOverflowException} and {@link #create} falls back to {@link JdkBackedImmutableMap} if Tier
 * 1 exceeds {@link #maxLinearProbes} per insert or {@link #maxLinearRunLength} contiguous occupied
 * slots (guarding against both identical hashes and ascending smeared-hash attacks), or if Tier 2
 * exceeds {@link SwarTables#maxGroupProbes} full groups along triangular probing (checked both
 * during insertion and post-build via {@link SwarTables#hasLongFullGroupChain}) or {@link
 * SwarTables#MAX_TAG_MATCHES} tag-matching key comparisons per insert.
 *
 * @author Jesse Wilson
 * @author Kevin Bourrillion
 * @author Gregory Kick
 */
@GwtCompatible
final class RegularImmutableMap<K, V> extends ImmutableMap<K, V> {
  private static final Object[] EMPTY_KV_ARRAY = new Object[0];

  // EMPTY contains no entries, so any <K, V> parameterization is safe
  static final ImmutableMap<Object, Object> EMPTY =
      new RegularImmutableMap<>(/* hashTable= */ null, EMPTY_KV_ARRAY);

  /**
   * Maximum allowed false positive probability of detecting a hash flooding attack given random
   * input.
   */
  @VisibleForTesting static final double HASH_FLOODING_FPP = 0.001;

  /**
   * Sentinel stored in empty slots of a Tier-1 {@code byte[]} hash table ({@code 0xFF} unsigned).
   *
   * <p>Using {@code -1} as the absent sentinel allows occupied slots to hold 0-based entry indices
   * {@code 0..254}, avoiding a {@code - 1} adjustment before indexing {@link
   * #alternatingKeysAndValues} on the {@link #get} hot path.
   */
  private static final byte ABSENT_BYTE = -1;

  private static final int BYTE_MASK = 0xFF;

  /**
   * Maximum map size backed by a Tier-1 {@code byte[]} linear-probing table (0-based entry indices
   * {@code 0..254}, reserving {@code 255}/{@code 0xFF} for {@link #ABSENT_BYTE}). Maps of size
   * {@code >= 256} use the Tier-2 interleaved SWAR {@code long[]} table (starting at {@link
   * SwarTables#STRIDE_16}).
   */
  private static final int LINEAR_MAX_SIZE = 255;

  /**
   * Flat alternating keys and values in insertion order ({@code [k0, v0, k1, v1, ...]}), with no
   * {@code null} elements and always trimmed to exact length {@code 2 * size}.
   */
  @VisibleForTesting final transient Object[] alternatingKeysAndValues;

  /**
   * Backing hash table: {@code null} for {@link #EMPTY}, {@code byte[]} for {@code 1 <= n <= 255},
   * or interleaved SWAR {@code long[]} for {@code n >= 256}.
   */
  private final transient @Nullable Object hashTable;

  static <K, V> ImmutableMap<K, V> fromEntries(Entry<K, V>... entries) {
    return fromEntryArray(entries.length, entries, /* throwIfDuplicateKeys= */ true);
  }

  /**
   * Creates an {@link ImmutableMap} from the first {@code n} entries in {@code entryArray}, copying
   * their keys and values into a flat {@code alternatingKeysAndValues} array.
   */
  static <K, V> ImmutableMap<K, V> fromEntryArray(
      int n, @Nullable Entry<K, V>[] entryArray, boolean throwIfDuplicateKeys) {
    checkPositionIndex(n, entryArray.length);
    if (n == 0) {
      @SuppressWarnings("unchecked") // EMPTY contains no entries
      ImmutableMap<K, V> empty = (ImmutableMap<K, V>) EMPTY;
      return empty;
    }
    checkMaxEntryCount(n);
    @Nullable Object[] kv = new @Nullable Object[2 * n];
    for (int i = 0; i < n; i++) {
      Entry<K, V> entry = requireNonNull(entryArray[i]);
      K key = entry.getKey();
      V value = entry.getValue();
      checkEntryNotNull(key, value);
      kv[2 * i] = key;
      kv[2 * i + 1] = value;
    }
    return create(n, kv, throwIfDuplicateKeys, /* builder= */ null);
  }

  /**
   * Creates an {@link ImmutableMap} from the first {@code n} key-value pairs in {@code
   * alternatingKeysAndValues}, throwing on duplicate keys.
   *
   * <p>The array must have length at least {@code 2 * n} with non-null elements in {@code [0, 2 *
   * n)}. Takes ownership of {@code alternatingKeysAndValues} without copying when its length is
   * already {@code 2 * n} and no duplicates are removed.
   */
  static <K, V> ImmutableMap<K, V> create(int n, @Nullable Object[] alternatingKeysAndValues) {
    return create(
        n, alternatingKeysAndValues, /* throwIfDuplicateKeys= */ true, /* builder= */ null);
  }

  /**
   * Creates an {@link ImmutableMap} from the first {@code n} key-value pairs in {@code
   * alternatingKeysAndValues}, falling back to {@link JdkBackedImmutableMap} if hash flooding is
   * detected.
   *
   * <p>When {@code throwIfDuplicateKeys} is {@code false} (for {@link Builder#buildKeepingLast}),
   * duplicate keys retain their first-inserted position with their last-put value. Never mutates
   * {@code alternatingKeysAndValues} in place if it is shared with a {@link Builder}.
   */
  static <K, V> ImmutableMap<K, V> create(
      int n,
      @Nullable Object[] alternatingKeysAndValues,
      boolean throwIfDuplicateKeys,
      @Nullable Builder<K, V> builder) {
    checkPositionIndex(n, alternatingKeysAndValues.length >>> 1);
    if (n == 0) {
      @SuppressWarnings("unchecked") // EMPTY contains no entries
      ImmutableMap<K, V> empty = (ImmutableMap<K, V>) EMPTY;
      return empty;
    }
    try {
      return createCheckingFlooding(n, alternatingKeysAndValues, throwIfDuplicateKeys, builder);
    } catch (BucketOverflowException e) {
      return JdkBackedImmutableMap.createFromAlternating(
          n, alternatingKeysAndValues, throwIfDuplicateKeys, builder);
    }
  }

  private RegularImmutableMap(@Nullable Object hashTable, Object[] alternatingKeysAndValues) {
    this.hashTable = hashTable;
    this.alternatingKeysAndValues = alternatingKeysAndValues;
  }

  /**
   * {@inheritDoc}
   *
   * <p>The {@code byte[]} linear-probing fast path is kept inline here (125 bytecodes total) so
   * HotSpot C2 can inline {@code RegularImmutableMap.get} bimorphically alongside {@link
   * SingletonImmutableBiMap#get}, while the {@code long[]} SWAR path is outlined into {@link
   * #getSwar}.
   */
  @Override
  @SuppressWarnings("unchecked") // alternatingKeysAndValues stores K at even indices and V at odd
  public @Nullable V get(@Nullable Object key) {
    Object hashTableObject = this.hashTable;
    if (key == null || hashTableObject == null) {
      return null;
    }
    Object[] kv = this.alternatingKeysAndValues;
    int smearedHash = Hashing.smear(key.hashCode());
    if (hashTableObject instanceof byte[]) {
      byte[] hashTable = (byte[]) hashTableObject;
      int mask = hashTable.length - 1;
      for (int slot = smearedHash & mask; ; slot = (slot + 1) & mask) {
        int entry = hashTable[slot] & BYTE_MASK;
        if (entry == BYTE_MASK) {
          return null;
        }
        int keyIndex = 2 * entry;
        if (key.equals(kv[keyIndex])) {
          return (V) kv[keyIndex + 1];
        }
      }
    }
    return (V) getSwar((long[]) hashTableObject, kv, key, smearedHash);
  }

  /** Scans {@link #alternatingKeysAndValues} directly without materializing {@link Entry} views. */
  @Override
  @SuppressWarnings("unchecked") // alternatingKeysAndValues stores K at even indices and V at odd
  public void forEach(BiConsumer<? super K, ? super V> action) {
    checkNotNull(action);
    Object[] kv = this.alternatingKeysAndValues;
    for (int i = 0; i < kv.length; i += 2) {
      action.accept((K) kv[i], (V) kv[i + 1]);
    }
  }

  /** Computes the map hash code directly over {@link #alternatingKeysAndValues}. */
  @Override
  public int hashCode() {
    int hash = 0;
    Object[] kv = this.alternatingKeysAndValues;
    for (int i = 0; i < kv.length; i += 2) {
      hash += kv[i].hashCode() ^ kv[i + 1].hashCode();
    }
    return hash;
  }

  /**
   * Compares directly against {@code object} by scanning {@link #alternatingKeysAndValues},
   * avoiding entry-set and entry allocations.
   */
  @Override
  public boolean equals(@Nullable Object object) {
    return ImmutableMapEntrySet.FlatEntrySet.equalsForward(this, alternatingKeysAndValues, object);
  }

  @Override
  public int size() {
    return alternatingKeysAndValues.length >>> 1;
  }

  @Override
  boolean isPartialView() {
    return false;
  }

  @Override
  public ImmutableSet<Entry<K, V>> entrySet() {
    return ImmutableMapEntrySet.FlatEntrySet.forForward(this, alternatingKeysAndValues);
  }

  @Override
  public ImmutableSet<K> keySet() {
    return new KeySet<>(this);
  }

  /** Key-set view reading even indices of {@link RegularImmutableMap#alternatingKeysAndValues}. */
  private static final class KeySet<K> extends IndexedImmutableSet<K> {
    private final RegularImmutableMap<K, ?> map;

    KeySet(RegularImmutableMap<K, ?> map) {
      this.map = map;
    }

    @Override
    @SuppressWarnings("unchecked") // alternatingKeysAndValues stores K at even indices
    K get(int index) {
      // Bounds check before doubling to prevent 2 * index overflow (e.g. 1 << 30).
      checkElementIndex(index, map.size());
      return (K) map.alternatingKeysAndValues[2 * index];
    }

    @Override
    public boolean contains(@Nullable Object object) {
      return map.containsKey(object);
    }

    @Override
    boolean isPartialView() {
      return true;
    }

    @Override
    public int size() {
      return map.size();
    }

    // redeclare to help optimizers with b/310253115
    @SuppressWarnings("RedundantOverride")
    @Override
    @J2ktIncompatible
    @GwtIncompatible
        Object writeReplace() {
      return super.writeReplace();
    }

    // No longer used for new writes, but kept so that old data can still be read.
    @GwtIncompatible
    @J2ktIncompatible
    @SuppressWarnings("unused")
    private static final class SerializedForm<K> implements Serializable {
      final ImmutableMap<K, ?> map;

      SerializedForm(ImmutableMap<K, ?> map) {
        this.map = map;
      }

      Object readResolve() {
        return map.keySet();
      }

      private static final long serialVersionUID = 0;
    }
  }

  /*
   * While we *could* declare a return type of ImmutableList on this package-private implementation
   * type, no user would see it, so all we'd end up with is an extra method in the class file.
   *
   * (Arguably it would have been even better not to have returned an ImmutableList in the first
   * place. It's especially a bit strange given that ImmutableMap.of(k, v).values() (a
   * SingletonImmutableBiMap) returns an ImmutubleSet. Surely users have already come to depend on
   * these implementation details, such as through `equals` calls. Maybe we should have returned a
   * more vanilla ImmutableCollection with a fast asList() method?))
   */
  @SuppressWarnings("PreferredInterfaceType")
  @Override
  public ImmutableCollection<V> values() {
    return new Values<>(this);
  }

  /** Values view reading odd indices of {@link RegularImmutableMap#alternatingKeysAndValues}. */
  private static final class Values<K, V> extends ImmutableList<V> {
    final RegularImmutableMap<K, V> map;

    Values(RegularImmutableMap<K, V> map) {
      this.map = map;
    }

    @Override
    @SuppressWarnings("unchecked") // alternatingKeysAndValues stores V at odd indices
    public V get(int index) {
      // Bounds check before doubling to prevent 2 * index overflow (e.g. 1 << 30).
      checkElementIndex(index, map.size());
      return (V) map.alternatingKeysAndValues[2 * index + 1];
    }

    @Override
    public int size() {
      return map.size();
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

    // No longer used for new writes, but kept so that old data can still be read.
    @GwtIncompatible
    @J2ktIncompatible
    @SuppressWarnings("unused")
    private static final class SerializedForm<V> implements Serializable {
      final ImmutableMap<?, V> map;

      SerializedForm(ImmutableMap<?, V> map) {
        this.map = map;
      }

      Object readResolve() {
        return map.values();
      }

      private static final long serialVersionUID = 0;
    }
  }

  // redeclare to help optimizers with b/310253115
  @SuppressWarnings("RedundantOverride")
  @Override
  @J2ktIncompatible
  @GwtIncompatible
    Object writeReplace() {
    return super.writeReplace();
  }

  // This class is never actually serialized directly, but we have to make the
  // warning go away (and suppressing would suppress for all nested classes too)
  @GwtIncompatible @J2ktIncompatible private static final long serialVersionUID = 0;

  // -------------------------------------------------------------------------
  // Legacy helper retained for JdkBackedImmutableMap.
  // -------------------------------------------------------------------------

  /** Makes an entry usable internally by a new ImmutableMap. */
  static <K, V> ImmutableMapEntry<K, V> makeImmutable(Entry<K, V> entry) {
    return entry instanceof ImmutableMapEntry
        ? (ImmutableMapEntry<K, V>) entry
        : new ImmutableMapEntry<>(entry.getKey(), entry.getValue());
  }

  // -------------------------------------------------------------------------
  // Private construction helpers
  // -------------------------------------------------------------------------

  /**
   * Internal control-flow exception thrown when probe displacement or tag-match count exceeds the
   * hash-flooding threshold, triggering fallback to {@link JdkBackedImmutableMap}.
   */
  private static final class BucketOverflowException extends Exception {}

  /**
   * Trims {@code rawKv} if over-allocated and builds either a Tier-1 {@code byte[]} table ({@code n
   * <= 255}) or a Tier-2 SWAR {@code long[]} table ({@code n >= 256}).
   */
  private static <K, V> ImmutableMap<K, V> createCheckingFlooding(
      int n,
      @Nullable Object[] rawKv,
      boolean throwIfDuplicateKeys,
      @Nullable Builder<K, V> builder)
      throws BucketOverflowException {
    // Always trim to exact length 2 * n so the built map never retains over-allocated builder
    // capacity, and so deduplication knows whether it already owns a private copy of kv.
    boolean ownsKv = rawKv.length != 2 * n;
    @SuppressWarnings("nullness") // first 2 * n elements are verified non-null by callers
    Object[] kv = ownsKv ? Arrays.copyOf(rawKv, 2 * n) : (Object[]) rawKv;

    if (n <= LINEAR_MAX_SIZE) {
      int tableSize = chooseLinearTableSize(n);
      int mask = tableSize - 1;
      int maxProbes = maxLinearProbes(tableSize);
      return createLinearByte(
          kv, n, tableSize, mask, maxProbes, ownsKv, throwIfDuplicateKeys, builder);
    } else {
      return createSwar(
          kv,
          n,
          /* shortIndices= */ n <= SwarTables.TIER2_MAX_SIZE,
          ownsKv,
          throwIfDuplicateKeys,
          builder);
    }
  }

  /**
   * Builds a Tier-1 linear-probing {@code byte[]} map for {@code 1 <= n <= 255}.
   *
   * <p>When {@code throwIfDuplicateKeys} is {@code false}, duplicate keys overwrite the value at
   * their first-inserted slot (cloning {@code kv} first if not already owned) and subsequent unique
   * entries are compacted left in {@code kv} so stored 0-based indices stay contiguous.
   */
  private static <K, V> ImmutableMap<K, V> createLinearByte(
      Object[] kv,
      int n,
      int tableSize,
      int mask,
      int maxProbes,
      boolean ownsKv,
      boolean throwIfDuplicateKeys,
      @Nullable Builder<K, V> builder)
      throws BucketOverflowException {
    byte[] hashTable = new byte[tableSize];
    Arrays.fill(hashTable, ABSENT_BYTE);
    Builder.DuplicateKey firstDuplicate = null;
    int uniqueCount = 0;
    entries:
    for (int i = 0; i < n; i++) {
      int kvIndex = 2 * i;
      Object key = requireNonNull(kv[kvIndex]);
      Object value = requireNonNull(kv[kvIndex + 1]);
      int smearedHash = Hashing.smear(key.hashCode());
      int probes = 0;
      for (int slot = smearedHash & mask; ; slot = (slot + 1) & mask) {
        int existingEntryIndex = hashTable[slot] & BYTE_MASK;
        if (existingEntryIndex == BYTE_MASK) {
          hashTable[slot] = (byte) uniqueCount;
          break;
        }
        int existingKvIndex = 2 * existingEntryIndex;
        if (key.equals(kv[existingKvIndex])) {
          if (throwIfDuplicateKeys) {
            throw conflictException(
                "key", key + "=" + value, kv[existingKvIndex] + "=" + kv[existingKvIndex + 1]);
          }
          if (firstDuplicate == null) {
            firstDuplicate = new Builder.DuplicateKey(key, value, kv[existingKvIndex + 1]);
          }
          if (!ownsKv) {
            kv = kv.clone();
            ownsKv = true;
          }
          kv[existingKvIndex + 1] = value;
          continue entries;
        }
        if (++probes > maxProbes) {
          throw new BucketOverflowException();
        }
      }
      if (uniqueCount < i) {
        int destKvIndex = 2 * uniqueCount;
        kv[destKvIndex] = key;
        kv[destKvIndex + 1] = value;
      }
      uniqueCount++;
    }
    if (linearHashFloodingDetected(hashTable)) {
      throw new BucketOverflowException();
    }
    if (firstDuplicate != null) {
      return finishAfterDeduplication(
          hashTable,
          kv,
          uniqueCount,
          /* needsRehash= */ chooseLinearTableSize(uniqueCount) != tableSize,
          firstDuplicate,
          builder);
    }
    return new RegularImmutableMap<>(hashTable, kv);
  }

  /**
   * Builds a Tier-2 interleaved SWAR SwissTable map for {@code n >= 256}, using either 16-bit entry
   * indices ({@code shortIndices == true}, stride 3) or 32-bit entry indices ({@code shortIndices
   * == false}, stride 5).
   *
   * <p>Groups are probed by triangular numbers ({@code g, g+1, g+3, g+6, ...}), which visit every
   * group in a power-of-2 table without cycling. Newly allocated {@code long[]} arrays are
   * zero-filled by the JVM, which already matches the {@code 0x00} empty-lane tag encoding.
   */
  private static <K, V> ImmutableMap<K, V> createSwar(
      Object[] kv,
      int n,
      boolean shortIndices,
      boolean ownsKv,
      boolean throwIfDuplicateKeys,
      @Nullable Builder<K, V> builder)
      throws BucketOverflowException {
    int numGroups = chooseSwarNumGroups(n);
    int groupMask = numGroups - 1;
    int stride = shortIndices ? SwarTables.STRIDE_16 : SwarTables.STRIDE_32;
    int maxProbes = SwarTables.maxGroupProbes(numGroups);
    long[] table = new long[numGroups * stride];
    Builder.DuplicateKey firstDuplicate = null;
    int uniqueCount = 0;
    for (int i = 0; i < n; i++) {
      int kvIndex = 2 * i;
      Object key = requireNonNull(kv[kvIndex]);
      Object value = requireNonNull(kv[kvIndex + 1]);
      int smearedHash = Hashing.smear(key.hashCode());
      int insertResult =
          SwarTables.insertAlternating(
              table,
              /* tableStart= */ 0,
              stride,
              groupMask,
              kv,
              /* keyOffset= */ 0,
              key,
              smearedHash,
              /* entryIndex= */ uniqueCount,
              maxProbes);
      if (insertResult == SwarTables.FLOODED) {
        throw new BucketOverflowException();
      } else if (insertResult != SwarTables.INSERTED) {
        int existingKvIndex = 2 * insertResult;
        if (throwIfDuplicateKeys) {
          throw conflictException(
              "key", key + "=" + value, kv[existingKvIndex] + "=" + kv[existingKvIndex + 1]);
        }
        if (firstDuplicate == null) {
          firstDuplicate = new Builder.DuplicateKey(key, value, kv[existingKvIndex + 1]);
        }
        if (!ownsKv) {
          kv = kv.clone();
          ownsKv = true;
        }
        kv[existingKvIndex + 1] = value;
        continue;
      }
      if (uniqueCount < i) {
        int destKvIndex = 2 * uniqueCount;
        kv[destKvIndex] = key;
        kv[destKvIndex + 1] = value;
      }
      uniqueCount++;
    }
    if (firstDuplicate != null) {
      int maxLowerTierSize = shortIndices ? LINEAR_MAX_SIZE : SwarTables.TIER2_MAX_SIZE;
      boolean needsRehash =
          uniqueCount <= maxLowerTierSize || chooseSwarNumGroups(uniqueCount) != numGroups;
      if (!needsRehash && SwarTables.hasLongFullGroupChain(table, stride, numGroups, maxProbes)) {
        throw new BucketOverflowException();
      }
      return finishAfterDeduplication(table, kv, uniqueCount, needsRehash, firstDuplicate, builder);
    }
    if (SwarTables.hasLongFullGroupChain(table, stride, numGroups, maxProbes)) {
      throw new BucketOverflowException();
    }
    return new RegularImmutableMap<>(table, kv);
  }

  /**
   * Finalizes map construction after {@link Builder#buildKeepingLast} deduplicated one or more
   * keys.
   *
   * <p>Records {@code firstDuplicate} on {@code builder} so any subsequent {@link
   * Builder#buildOrThrow} fails immediately, trims {@code kv} to exact length {@code 2 *
   * uniqueCount}, and rehashes when {@code needsRehash} is {@code true} so the map neither retains
   * an oversized hash table nor violates tier-dispatch invariants (notably, {@link #getSwar}
   * chooses SWAR-16 vs. SWAR-32 based on {@code kv.length}, so shrinking across {@link
   * SwarTables#TIER2_MAX_SIZE} must rehash into stride-3 groups).
   */
  private static <K, V> ImmutableMap<K, V> finishAfterDeduplication(
      Object hashTable,
      Object[] kv,
      int uniqueCount,
      boolean needsRehash,
      Builder.DuplicateKey firstDuplicate,
      @Nullable Builder<K, V> builder)
      throws BucketOverflowException {
    if (builder != null) {
      builder.duplicateKey = firstDuplicate;
    }
    Object[] trimmedKv = Arrays.copyOf(kv, 2 * uniqueCount);
    if (needsRehash) {
      return createCheckingFlooding(
          uniqueCount, trimmedKv, /* throwIfDuplicateKeys= */ true, /* builder= */ null);
    }
    return new RegularImmutableMap<>(hashTable, trimmedKv);
  }

  /**
   * Chooses the smallest power-of-2 {@code byte[]} table size {@code >= 2} keeping load factor
   * {@code <= 50%}.
   */
  private static int chooseLinearTableSize(int size) {
    return Integer.highestOneBit(2 * size - 1) << 1;
  }

  /**
   * Returns the maximum linear-probe displacement allowed for a Tier-1 {@code byte[]} table of size
   * {@code tableSize} before declaring hash flooding.
   *
   * <p>Calibrated for {@code <= 50%} load factor so random keys trigger a false positive with
   * probability {@code <<} {@link #HASH_FLOODING_FPP} ({@code 0.001}), while adversarial hash
   * collisions abort quickly rather than degrading to quadratic construction time.
   */
  private static int maxLinearProbes(int tableSize) {
    if (tableSize <= 32) {
      return 16;
    } else if (tableSize <= 64) {
      return 20;
    } else if (tableSize <= 128) {
      return 26;
    } else if (tableSize <= 256) {
      return 32;
    } else {
      return 38;
    }
  }

  /**
   * Returns the maximum circular contiguous run of occupied slots allowed in a Tier-1 {@code
   * byte[]} table of size {@code tableSize > 32} at {@code <= 50%} load factor ({@code FPP <=
   * 0.0001} on random hashes).
   */
  private static int maxLinearRunLength(int tableSize) {
    if (tableSize <= 64) {
      return 24;
    } else if (tableSize <= 128) {
      return 34;
    } else if (tableSize <= 256) {
      return 42;
    } else {
      return 46;
    }
  }

  /**
   * Checks whether {@code hashTable} contains a circular contiguous run of occupied slots exceeding
   * {@link #maxLinearRunLength}, catching adversarial ascending smeared-hash placement that lands
   * each insertion at its home slot with zero probes.
   */
  private static boolean linearHashFloodingDetected(byte[] hashTable) {
    int tableSize = hashTable.length;
    if (tableSize <= 32) {
      return false;
    }
    int maxRun = maxLinearRunLength(tableSize);
    int leadingRun = 0;
    while (leadingRun < tableSize && hashTable[leadingRun] != ABSENT_BYTE) {
      leadingRun++;
    }
    int currentRun = 0;
    for (int i = leadingRun; i < tableSize; i++) {
      if (hashTable[i] != ABSENT_BYTE) {
        if (++currentRun > maxRun) {
          return true;
        }
      } else {
        currentRun = 0;
      }
    }
    return currentRun + leadingRun > maxRun;
  }

  /**
   * Chooses the smallest power-of-2 number of 8-slot SWAR groups keeping load factor {@code <= 6/8
   * = 75%} for SWAR-16 ({@code size <= 65,536}) and {@code <= 4/5 = 80%} for giant maps ({@code
   * size > 65,536}).
   *
   * <p>SWAR-16 keeps an average of 2 empty lanes per group so medium-map misses terminate in the
   * first group with high probability; giant maps trade a small miss-probe increase for significant
   * table RAM savings.
   */
  private static int chooseSwarNumGroups(int size) {
    if (size <= SwarTables.TIER2_MAX_SIZE) {
      return SwarTables.chooseNumGroups(size, /* maxPerGroup= */ 6);
    }
    // 80% max load factor for giant maps: ceil(size / 6.4) = ceil(5 * size / 32).
    // For size <= MAX_ENTRIES (Integer.MAX_VALUE / 2), minGroups <= 167,772,160 <= MAX_NUM_GROUPS.
    int minGroups = (int) (((long) size * 5L + 31L) >>> 5);
    return SwarTables.nextPowerOfTwo(minGroups);
  }

  // -------------------------------------------------------------------------
  // Private SWAR lookup helpers
  // -------------------------------------------------------------------------

  /**
   * Probes a Tier-2 interleaved SWAR {@code long[]} hash table for {@code key}, dispatching to
   * SWAR-16 or SWAR-32 based on {@code kv.length}.
   *
   * <p>Outlined from {@link #get} so {@link #get} stays compact enough (125 bytecodes) for HotSpot
   * C2 bimorphic inlining alongside {@link SingletonImmutableBiMap#get}.
   */
  private static @Nullable Object getSwar(long[] table, Object[] kv, Object key, int smearedHash) {
    if (kv.length <= 2 * SwarTables.TIER2_MAX_SIZE) {
      return SwarTables.lookupAlternating16(
          table, /* tableStart= */ 0, table.length, kv, /* keyOffset= */ 0, key, smearedHash);
    } else {
      return SwarTables.lookupAlternating(
          table,
          /* tableStart= */ 0,
          SwarTables.STRIDE_32,
          table.length,
          kv,
          /* keyOffset= */ 0,
          key,
          smearedHash);
    }
  }
}
