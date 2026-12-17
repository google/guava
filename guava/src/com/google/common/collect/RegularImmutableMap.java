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
import static java.util.Objects.requireNonNull;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.SwarTables.HashFloodingException;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.io.Serializable;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/**
 * Implementation of {@link ImmutableMap} used for 0 entries and 2+ entries. Additional
 * implementations exist for particular cases, like 1 entry ({@link SingletonImmutableBiMap}),
 * {@link ImmutableTable} views, and hash flooding. (This doc discusses {@link ImmutableMap}
 * subclasses only for the JRE flavor; the Android flavor differs.)
 *
 * <p><strong>Single-class layout:</strong> Every map with zero or two or more entries built by the
 * {@link ImmutableMap} factory methods, {@code copyOf}, or {@link Builder} (except for the
 * hash-flooding fallback) uses this single concrete class with just two instance fields ({@link
 * #alternatingKeysAndValues} and {@link #hashTable}). Keeping a single concrete class (rather than
 * separate subclasses per table tier) keeps call sites that mix {@link SingletonImmutableBiMap} and
 * {@code RegularImmutableMap} bimorphic ({@code TypeProfileWidth == 2}) so HotSpot C2 can inline
 * {@link #get} cleanly, and keeps instances compact (16 bytes under Compact Object Headers).
 *
 * <p><strong>Flat entry storage:</strong> Entries are stored in insertion order in {@link
 * #alternatingKeysAndValues} as {@code [k0, v0, k1, v1, ...]}, trimmed to exact length {@code 2 *
 * size}. This eliminates per-entry {@link Entry} allocations at construction time; {@link
 * #entrySet} (a {@link FlatMapEntrySet}) materializes {@link SimpleImmutableEntry} instances on
 * demand, which HotSpot C2 may scalar-replace in non-escaping iteration loops.
 *
 * <p><strong>Open-addressed hash table:</strong> {@link #hashTable} adapts to map size {@code n}:
 *
 * <ul>
 *   <li>{@code n == 0}: {@code hashTable == null} and {@code alternatingKeysAndValues ==
 *       EMPTY_ARRAY}.
 *   <li><strong>Tier 1 ({@code 2 <= n <= 255}), linear-probing {@code byte[]}:</strong> Power-of-2
 *       length ({@code 4..512}) at {@code <= 50%} load factor. Each slot stores a 1-based entry
 *       index ({@code 1..255}, referencing {@code alternatingKeysAndValues[2 * (idx - 1)]}) or
 *       {@code 0} for empty slots, avoiding {@code Arrays.fill} at construction. For {@code n ==
 *       2}, all maps share 16 preallocated 4-byte tables ({@link #twoEntryTables}).
 *   <li><strong>Tiers 2–4 ({@code n >= 256})</strong> — SWAR SwissTable in {@code long[]}, managed
 *       by {@link SwarTables}, recovering the group count from {@code table.length} to avoid an
 *       extra field on the map object.
 * </ul>
 *
 * <p><strong>Hash-flooding protection:</strong> Construction aborts with {@link
 * HashFloodingException} and {@link #create} falls back to {@link JdkBackedImmutableMap} if Tier 1
 * exceeds {@link #maxLinearProbes} per insert or {@link #maxLinearRunLength} contiguous occupied
 * slots (guarding against both identical hashes and ascending smeared-hash attacks), or if Tiers
 * 2–4 exceed {@link SwarTables#maxGroupProbes} full groups along linear group probing (checked both
 * during insertion and post-build via {@link SwarTables#hasLongFullGroupChain}) or {@link
 * SwarTables#MAX_TAG_MATCHES} tag-matching key comparisons per insert.
 *
 * <p><strong>HotSpot inlining:</strong> Hot paths ({@link #get}, {@link Builder#put}, and the
 * small-map factories) keep rare work, such as Tier-2 probing, deduplication, and exception
 * formatting, in separate methods. That keeps them small enough for HotSpot C2 to inline into
 * callers and to scalar-replace a non-escaping {@link Builder}.
 *
 * @author Jesse Wilson
 * @author Kevin Bourrillion
 * @author Gregory Kick
 */
@GwtCompatible
final class RegularImmutableMap<K, V> extends ImmutableMap<K, V> {
  private static final Object[] EMPTY_ARRAY = new Object[0];

  // EMPTY contains no entries, so any <K, V> parameterization is safe
  static final ImmutableMap<Object, Object> EMPTY =
      new RegularImmutableMap<>(/* hashTable= */ null, EMPTY_ARRAY);

  /**
   * Maximum allowed false positive probability of detecting a hash flooding attack given random
   * input.
   */
  @VisibleForTesting static final double HASH_FLOODING_FPP = 0.001;

  /**
   * Maximum allowed length of a hash table bucket before falling back to a {@code
   * java.util.HashMap}-based implementation. Still used by {@link RegularImmutableBiMap}.
   */
  static final int MAX_HASH_BUCKET_LENGTH = 8;

  private static final int BYTE_MASK = 0xFF;

  /**
   * Maximum map size backed by a Tier-1 {@code byte[]} linear-probing table (1-based entry indices
   * {@code 1..255}, reserving {@code 0} for absent). Maps of size {@code >= 256} use an interleaved
   * SWAR {@code long[]} table.
   */
  private static final int LINEAR_MAX_SIZE = 255;

  /**
   * Flat alternating keys and values in insertion order ({@code [k0, v0, k1, v1, ...]}), with no
   * {@code null} elements and always trimmed to exact length {@code 2 * size}.
   */
  @VisibleForTesting final transient Object[] alternatingKeysAndValues;

  /**
   * Backing hash table: {@code null} for {@link #EMPTY}, {@code byte[]} for {@code 2 <= n <= 255},
   * or interleaved SWAR {@code long[]} for {@code n >= 256}.
   */
  private final transient @Nullable Object hashTable;

  /**
   * Creates an {@link ImmutableMap} from the first {@code n} key-value pairs in {@code
   * alternatingKeysAndValues}, falling back to {@link JdkBackedImmutableMap} if hash flooding is
   * detected.
   *
   * <p>The array must have non-null elements in {@code [0, 2 * n)}, and it may be longer. It is
   * adopted without copying when its length is exactly {@code 2 * n} and no duplicates are removed,
   * but it is never modified, so callers may keep using it.
   *
   * <p>When {@code throwIfDuplicateKeys} is {@code false} (for {@link Builder#buildKeepingLast}),
   * each duplicated key keeps its first position with its last value.
   */
  static <K, V> ImmutableMap<K, V> create(
      int n, @Nullable Object[] alternatingKeysAndValues, boolean throwIfDuplicateKeys) {
    checkPositionIndex(n, alternatingKeysAndValues.length >>> 1);
    if (n == 0) {
      @SuppressWarnings("unchecked") // EMPTY contains no entries
      ImmutableMap<K, V> empty = (ImmutableMap<K, V>) EMPTY;
      return empty;
    } else if (n == 1) {
      @SuppressWarnings("unchecked") // callers store K at even indices and V at odd indices
      K key = (K) requireNonNull(alternatingKeysAndValues[0]);
      @SuppressWarnings("unchecked") // callers store K at even indices and V at odd indices
      V value = (V) requireNonNull(alternatingKeysAndValues[1]);
      return of(key, value);
    } else {
      try {
        return createCheckingFlooding(n, alternatingKeysAndValues, throwIfDuplicateKeys);
      } catch (HashFloodingException e) {
        return JdkBackedImmutableMap.createFromAlternating(
            n, alternatingKeysAndValues, throwIfDuplicateKeys);
      }
    }
  }

  /**
   * 16 preallocated 4-byte Tier-1 hash tables indexed by {@code (slot1 << 2) | slot2}. All 2-entry
   * {@code RegularImmutableMap} tables are read-only and never mutated after construction, so
   * sharing these avoids a 16–24 B {@code byte[4]} allocation per live 2-entry map. Empty slots
   * hold {@code 0}; occupied slots hold 1-based entry indices {@code 1} and {@code 2}. Diagonal
   * entries ({@code slot1 == slot2}) store {@code 2} at {@code (slot1 + 1) & 3}.
   */
  private static final byte[][] twoEntryTables = createTwoEntryTables();

  private static byte[][] createTwoEntryTables() {
    byte[][] tables = new byte[16][4];
    for (int slot1 = 0; slot1 < 4; slot1++) {
      for (int slot2 = 0; slot2 < 4; slot2++) {
        byte[] table = tables[(slot1 << 2) | slot2];
        table[slot1] = 1;
        // Linear probing: if key2 collides with slot1, place entry 2 in the next slot mod 4.
        int effectiveSlot2 = (slot1 == slot2) ? ((slot1 + 1) & 3) : slot2;
        table[effectiveSlot2] = 2;
      }
    }
    return tables;
  }

  /**
   * Creates a 2-entry map from an exact-length array of non-null keys and values, using one of the
   * shared {@link #twoEntryTables} and throwing on duplicate keys.
   */
  static <K, V> ImmutableMap<K, V> create2(Object[] alternatingKeysAndValues) {
    Object key1 = alternatingKeysAndValues[0];
    Object key2 = alternatingKeysAndValues[2];
    int slot1 = Hashing.smear(key1.hashCode()) & 3;
    int slot2 = Hashing.smear(key2.hashCode()) & 3;
    if (slot1 == slot2 && key2.equals(key1)) {
      throw duplicateKeyException(
          alternatingKeysAndValues, /* laterIndex= */ 1, /* earlierIndex= */ 0);
    }
    return new RegularImmutableMap<>(
        twoEntryTables[(slot1 << 2) | slot2], alternatingKeysAndValues);
  }

  /**
   * Creates a 2-entry map (or 1-entry map if the keys are equal, keeping the first key and last
   * value) from an exact-length array of non-null keys and values, using one of the shared {@link
   * #twoEntryTables}.
   */
  private static <K, V> ImmutableMap<K, V> create2KeepingLast(Object[] alternatingKeysAndValues) {
    Object key1 = alternatingKeysAndValues[0];
    Object key2 = alternatingKeysAndValues[2];
    int slot1 = Hashing.smear(key1.hashCode()) & 3;
    int slot2 = Hashing.smear(key2.hashCode()) & 3;
    if (slot1 == slot2 && key2.equals(key1)) {
      @SuppressWarnings("unchecked") // callers store K at even indices and V at odd indices
      K key = (K) key1;
      @SuppressWarnings("unchecked") // callers store K at even indices and V at odd indices
      V value = (V) alternatingKeysAndValues[3];
      return of(key, value);
    }
    return new RegularImmutableMap<>(
        twoEntryTables[(slot1 << 2) | slot2], alternatingKeysAndValues);
  }

  /**
   * Creates a small map ({@code 3 <= n <= 16}) from an exact-length array of non-null keys and
   * values, throwing on duplicate keys.
   *
   * <p>A table of at most 32 slots can never exceed {@link #maxLinearProbes} or contain a run that
   * {@link #linearHashFloodingDetected} rejects, so this skips the flooding checks and the {@link
   * JdkBackedImmutableMap} fallback of {@link #create}.
   */
  static <K, V> ImmutableMap<K, V> createSmall(int n, Object[] alternatingKeysAndValues) {
    int tableSize = chooseLinearTableSize(n);
    int mask = tableSize - 1;
    byte[] hashTable = new byte[tableSize];
    for (int i = 0; i < n; i++) {
      Object key = alternatingKeysAndValues[2 * i];
      for (int slot = Hashing.smear(key.hashCode()) & mask; ; slot = (slot + 1) & mask) {
        int existingEntryIndex = (hashTable[slot] & BYTE_MASK) - 1;
        if (existingEntryIndex < 0) {
          hashTable[slot] = (byte) (i + 1);
          break;
        } else if (key.equals(alternatingKeysAndValues[2 * existingEntryIndex])) {
          throw duplicateKeyException(alternatingKeysAndValues, n, i, existingEntryIndex);
        }
      }
    }
    return new RegularImmutableMap<>(hashTable, alternatingKeysAndValues);
  }

  /**
   * Trims {@code rawAlternatingKeysAndValues} if over-allocated and dispatches construction to
   * {@link #create2} / {@link #create2KeepingLast} ({@code n == 2}), {@link #createSmall} ({@code
   * throwIfDuplicateKeys && 3 <= n <= 16}), the Tier-1 {@code byte[]} builder ({@code 3 <= n <=
   * 255}), or the Tiers 2–4 SWAR {@code long[]} builder ({@code n >= 256}).
   */
  private static <K, V> ImmutableMap<K, V> createCheckingFlooding(
      int n, @Nullable Object[] rawAlternatingKeysAndValues, boolean throwIfDuplicateKeys)
      throws HashFloodingException {
    @SuppressWarnings("nullness") // first 2 * n elements are verified non-null by callers
    Object[] alternatingKeysAndValues =
        rawAlternatingKeysAndValues.length == 2 * n
            ? rawAlternatingKeysAndValues
            : Arrays.copyOf(rawAlternatingKeysAndValues, 2 * n, Object[].class);
    boolean canWriteToArray = alternatingKeysAndValues != rawAlternatingKeysAndValues;
    if (n == 2) {
      return throwIfDuplicateKeys
          ? create2(alternatingKeysAndValues)
          : create2KeepingLast(alternatingKeysAndValues);
    } else if (throwIfDuplicateKeys && n <= 16) {
      return createSmall(n, alternatingKeysAndValues);
    } else if (n <= LINEAR_MAX_SIZE) {
      return createLinearByte(n, alternatingKeysAndValues, canWriteToArray, throwIfDuplicateKeys);
    } else {
      return createSwar(n, alternatingKeysAndValues, canWriteToArray, throwIfDuplicateKeys);
    }
  }

  /** Builds a Tier-1 linear-probing {@code byte[]} map for {@code 3 <= n <= 255}. */
  private static <K, V> ImmutableMap<K, V> createLinearByte(
      int n,
      Object[] alternatingKeysAndValues,
      boolean canWriteToArray,
      boolean throwIfDuplicateKeys)
      throws HashFloodingException {
    int tableSize = chooseLinearTableSize(n);
    int mask = tableSize - 1;
    int maxProbes = maxLinearProbes(tableSize);
    byte[] hashTable = new byte[tableSize];
    int uniqueCount = 0;
    entries:
    for (int i = 0; i < n; i++) {
      int keyIndex = 2 * i;
      Object key = alternatingKeysAndValues[keyIndex];
      int slot = Hashing.smear(key.hashCode()) & mask;
      for (int probes = 0; probes <= maxProbes; probes++, slot = (slot + 1) & mask) {
        int existingEntryIndex = (hashTable[slot] & BYTE_MASK) - 1;
        if (existingEntryIndex < 0) {
          hashTable[slot] = (byte) (uniqueCount + 1);
          if (uniqueCount < i) {
            // An earlier iteration found a duplicate key and ensured canWriteToArray is true.
            int destKeyIndex = 2 * uniqueCount;
            alternatingKeysAndValues[destKeyIndex] = key;
            alternatingKeysAndValues[destKeyIndex + 1] = alternatingKeysAndValues[keyIndex + 1];
          }
          uniqueCount++;
          continue entries;
        } else if (key.equals(alternatingKeysAndValues[2 * existingEntryIndex])) {
          if (throwIfDuplicateKeys) {
            throw duplicateKeyException(alternatingKeysAndValues, n, i, existingEntryIndex);
          } else {
            if (!canWriteToArray) {
              alternatingKeysAndValues = alternatingKeysAndValues.clone();
              canWriteToArray = true;
            }
            alternatingKeysAndValues[2 * existingEntryIndex + 1] =
                alternatingKeysAndValues[keyIndex + 1];
            continue entries;
          }
        }
      }
      throw new HashFloodingException();
    }
    if (uniqueCount < n) {
      if (chooseLinearTableSize(uniqueCount) != tableSize) {
        return create(uniqueCount, alternatingKeysAndValues, /* throwIfDuplicateKeys= */ true);
      }
      alternatingKeysAndValues =
          Arrays.copyOf(alternatingKeysAndValues, 2 * uniqueCount, Object[].class);
    }
    if (uniqueCount > maxLinearRunLength(tableSize) && linearHashFloodingDetected(hashTable)) {
      throw new HashFloodingException();
    }
    return new RegularImmutableMap<>(hashTable, alternatingKeysAndValues);
  }

  /** Builds a Tiers 2–4 SWAR SwissTable map for {@code n >= 256}. */
  private static <K, V> ImmutableMap<K, V> createSwar(
      int n,
      Object[] alternatingKeysAndValues,
      boolean canWriteToArray,
      boolean throwIfDuplicateKeys)
      throws HashFloodingException {
    int stride = SwarTables.strideForSize(n);
    int numGroups = SwarTables.chooseNumGroups(n);
    int maxProbes = SwarTables.maxGroupProbes(numGroups);
    long[] table = new long[numGroups * stride];
    int uniqueCount = 0;
    for (int i = 0; i < n; i++) {
      int keyIndex = 2 * i;
      Object key = alternatingKeysAndValues[keyIndex];
      int smearedHash = Hashing.smear(key.hashCode());
      int insertResult =
          SwarTables.insertAlternating(
              table,
              /* tableStart= */ 0,
              stride,
              numGroups,
              alternatingKeysAndValues,
              /* keyOffset= */ 0,
              key,
              smearedHash,
              /* entryIndex= */ uniqueCount,
              maxProbes);
      if (insertResult == SwarTables.INSERTED) {
        if (uniqueCount < i) {
          // An earlier iteration found a duplicate key and ensured canWriteToArray is true.
          int destKeyIndex = 2 * uniqueCount;
          alternatingKeysAndValues[destKeyIndex] = key;
          alternatingKeysAndValues[destKeyIndex + 1] = alternatingKeysAndValues[keyIndex + 1];
        }
        uniqueCount++;
      } else if (insertResult == SwarTables.FLOODED) {
        throw new HashFloodingException();
      } else if (throwIfDuplicateKeys) {
        throw duplicateKeyException(alternatingKeysAndValues, n, i, insertResult);
      } else {
        if (!canWriteToArray) {
          alternatingKeysAndValues = alternatingKeysAndValues.clone();
          canWriteToArray = true;
        }
        alternatingKeysAndValues[2 * insertResult + 1] = alternatingKeysAndValues[keyIndex + 1];
      }
    }
    if (uniqueCount < n) {
      if (uniqueCount <= LINEAR_MAX_SIZE
          || SwarTables.strideForSize(uniqueCount) != stride
          || SwarTables.chooseNumGroups(uniqueCount) != numGroups) {
        // Rebuild so we don't keep an oversized table or break tier invariants.
        // (lookupAlternatingLarge chooses its index width from alternatingKeysAndValues.length.)
        return create(uniqueCount, alternatingKeysAndValues, /* throwIfDuplicateKeys= */ true);
      }
      alternatingKeysAndValues =
          Arrays.copyOf(alternatingKeysAndValues, 2 * uniqueCount, Object[].class);
    }
    if (SwarTables.hasLongFullGroupChain(table, /* tableStart= */ 0, stride, numGroups)) {
      throw new HashFloodingException();
    }
    return new RegularImmutableMap<>(table, alternatingKeysAndValues);
  }

  /**
   * Returns the exception for duplicate keys among the first {@code n} entries of {@code
   * alternatingKeysAndValues}.
   *
   * <p>This reports the same pair of entries as the previous implementation, which inserted entries
   * in reverse order: the last occurrence of the key whose second-to-last occurrence comes latest,
   * followed by that second-to-last occurrence. If keys have inconsistent {@code hashCode()} or
   * non-symmetric {@code equals()}, falls back to the duplicate pair detected during insertion.
   */
  private static IllegalArgumentException duplicateKeyException(
      Object[] alternatingKeysAndValues, int n, int detectedLaterIndex, int detectedEarlierIndex) {
    Map<Object, Integer> laterIndexByKey = new HashMap<>();
    for (int i = n - 1; i >= 0; i--) {
      Integer laterIndex = laterIndexByKey.putIfAbsent(alternatingKeysAndValues[2 * i], i);
      if (laterIndex != null) {
        return duplicateKeyException(alternatingKeysAndValues, laterIndex, i);
      }
    }
    return duplicateKeyException(
        alternatingKeysAndValues, detectedLaterIndex, detectedEarlierIndex);
  }

  private static IllegalArgumentException duplicateKeyException(
      Object[] alternatingKeysAndValues, int laterIndex, int earlierIndex) {
    return conflictException(
        "key",
        alternatingKeysAndValues[2 * laterIndex]
            + "="
            + alternatingKeysAndValues[2 * laterIndex + 1],
        alternatingKeysAndValues[2 * earlierIndex]
            + "="
            + alternatingKeysAndValues[2 * earlierIndex + 1]);
  }

  /**
   * Chooses the smallest power-of-2 {@code byte[]} table size {@code >= 2} keeping load factor
   * {@code <= 50%}.
   */
  private static int chooseLinearTableSize(int size) {
    // Equivalent to IntMath.ceilingPowerOfTwo(2 * size) for 1 <= size <= LINEAR_MAX_SIZE (255),
    // compiling to a single lzcnt/bsr + shift intrinsic without IntMath's non-inlined bounds check.
    return 1 << (32 - Integer.numberOfLeadingZeros(2 * size - 1));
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
   * byte[]} table of size {@code tableSize} at {@code <= 50%} load factor ({@code FPP <= 0.0001} on
   * random hashes). Tables of size {@code <= 32} hold at most 16 entries, below the returned
   * threshold of 24.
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
  @VisibleForTesting
  static boolean linearHashFloodingDetected(byte[] hashTable) {
    int tableSize = hashTable.length;
    if (tableSize <= 32) {
      return false;
    }
    int maxRun = maxLinearRunLength(tableSize);
    int run = 0;
    for (int i = 0; i < tableSize; i++) {
      if (hashTable[i] != 0) {
        if (++run > maxRun) {
          return true;
        }
      } else {
        run = 0;
      }
    }
    if (run > 0) {
      // Wrap around to the leading run at index 0; since tableSize >= 64 > maxRun, at least one 0
      // slot exists (or the first loop already returned true), so this always terminates.
      for (int i = 0; hashTable[i] != 0; i++) {
        if (++run > maxRun) {
          return true;
        }
      }
    }
    return false;
  }

  private RegularImmutableMap(@Nullable Object hashTable, Object[] alternatingKeysAndValues) {
    this.hashTable = hashTable;
    this.alternatingKeysAndValues = alternatingKeysAndValues;
  }

  @Override
  @SuppressWarnings("unchecked") // alternatingKeysAndValues stores K at even indices and V at odd
  public @Nullable V get(@Nullable Object key) {
    // Probe the byte[] table inline and delegate the rare long[] SWAR table to SwarTables.
    Object hashTableObject = this.hashTable;
    if (key == null || hashTableObject == null) {
      return null;
    }
    int smearedHash = Hashing.smear(key.hashCode());
    if (hashTableObject instanceof byte[]) {
      Object[] alternatingKeysAndValues = this.alternatingKeysAndValues;
      byte[] hashTable = (byte[]) hashTableObject;
      int mask = hashTable.length - 1;
      for (int slot = smearedHash & mask; ; slot = (slot + 1) & mask) {
        int entryIndex = (hashTable[slot] & BYTE_MASK) - 1;
        if (entryIndex < 0) {
          return null;
        }
        int keyIndex = 2 * entryIndex;
        if (key.equals(alternatingKeysAndValues[keyIndex])) {
          return (V) alternatingKeysAndValues[keyIndex + 1];
        }
      }
    } else {
      long[] table = (long[]) hashTableObject;
      return (V)
          SwarTables.lookupAlternatingLarge(
              table,
              /* tableStart= */ 0,
              table.length,
              alternatingKeysAndValues,
              /* keyOffset= */ 0,
              key,
              smearedHash);
    }
  }

  /**
   * Legacy chained-bucket lookup retained for {@link RegularImmutableBiMap} until it is migrated to
   * open addressing.
   */
  static <V> @Nullable V get(
      @Nullable Object key, @Nullable ImmutableMapEntry<?, V> @Nullable [] keyTable, int mask) {
    if (key == null || keyTable == null) {
      return null;
    }
    int index = Hashing.smear(key.hashCode()) & mask;
    for (ImmutableMapEntry<?, V> entry = keyTable[index];
        entry != null;
        entry = entry.getNextInKeyBucket()) {
      Object candidateKey = entry.getKey();
      if (key.equals(candidateKey)) {
        return entry.getValue();
      }
    }
    return null;
  }

  @Override
  @SuppressWarnings("unchecked") // alternatingKeysAndValues stores K at even indices and V at odd
  public void forEach(BiConsumer<? super K, ? super V> action) {
    checkNotNull(action);
    Object[] alternatingKeysAndValues = this.alternatingKeysAndValues;
    for (int i = 0; i < alternatingKeysAndValues.length; i += 2) {
      action.accept((K) alternatingKeysAndValues[i], (V) alternatingKeysAndValues[i + 1]);
    }
  }

  @Override
  public int hashCode() {
    int hash = 0;
    Object[] alternatingKeysAndValues = this.alternatingKeysAndValues;
    for (int i = 0; i < alternatingKeysAndValues.length; i += 2) {
      hash += alternatingKeysAndValues[i].hashCode() ^ alternatingKeysAndValues[i + 1].hashCode();
    }
    return hash;
  }

  @Override
  public boolean equals(@Nullable Object object) {
    return FlatMapEntrySet.equalsForward(this, alternatingKeysAndValues, object);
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
    return FlatMapEntrySet.forForward(this, alternatingKeysAndValues);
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
      // Bounds check before doubling to prevent 2 * index overflow and report index in the message.
      checkElementIndex(index, map.size());
      return (K) map.alternatingKeysAndValues[2 * index];
    }

    @Override
    @SuppressWarnings("unchecked") // alternatingKeysAndValues stores K at even indices
    public void forEach(Consumer<? super K> action) {
      checkNotNull(action);
      Object[] alternatingKeysAndValues = map.alternatingKeysAndValues;
      for (int i = 0; i < alternatingKeysAndValues.length; i += 2) {
        action.accept((K) alternatingKeysAndValues[i]);
      }
    }

    @Override
    @GwtIncompatible // not used in GWT
    int copyIntoArray(@Nullable Object[] dst, int offset) {
      Object[] alternatingKeysAndValues = map.alternatingKeysAndValues;
      for (int i = 0; i < alternatingKeysAndValues.length; i += 2) {
        dst[offset++] = alternatingKeysAndValues[i];
      }
      return offset;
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
      // Bounds check before doubling to prevent 2 * index overflow and report index in the message.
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

    @Override
    @SuppressWarnings("unchecked") // alternatingKeysAndValues stores V at odd indices
    public void forEach(Consumer<? super V> action) {
      checkNotNull(action);
      Object[] alternatingKeysAndValues = map.alternatingKeysAndValues;
      for (int i = 1; i < alternatingKeysAndValues.length; i += 2) {
        action.accept((V) alternatingKeysAndValues[i]);
      }
    }

    @Override
    @GwtIncompatible // not used in GWT
    int copyIntoArray(@Nullable Object[] dst, int offset) {
      Object[] alternatingKeysAndValues = map.alternatingKeysAndValues;
      for (int i = 1; i < alternatingKeysAndValues.length; i += 2) {
        dst[offset++] = alternatingKeysAndValues[i];
      }
      return offset;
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
  // Legacy helpers retained for RegularImmutableBiMap and JdkBackedImmutableBiMap
  // (until RegularImmutableBiMap is migrated).
  // -------------------------------------------------------------------------

  /** Makes an entry usable internally by a new ImmutableMap without rereading its contents. */
  static <K, V> ImmutableMapEntry<K, V> makeImmutable(Entry<K, V> entry, K key, V value) {
    boolean reusable =
        entry instanceof ImmutableMapEntry && ((ImmutableMapEntry<K, V>) entry).isReusable();
    return reusable ? (ImmutableMapEntry<K, V>) entry : new ImmutableMapEntry<K, V>(key, value);
  }

  /** Makes an entry usable internally by a new ImmutableMap. */
  static <K, V> ImmutableMapEntry<K, V> makeImmutable(Entry<K, V> entry) {
    return makeImmutable(entry, entry.getKey(), entry.getValue());
  }

  /**
   * Checks a chained key bucket for duplicate keys or hash flooding ({@link
   * #MAX_HASH_BUCKET_LENGTH}); retained for {@link RegularImmutableBiMap}.
   */
  @CanIgnoreReturnValue
  static <K, V> @Nullable ImmutableMapEntry<K, V> checkNoConflictInKeyBucket(
      Object key,
      Object newValue,
      @Nullable ImmutableMapEntry<K, V> keyBucketHead,
      boolean throwIfDuplicateKeys)
      throws BucketOverflowException {
    int bucketSize = 0;
    for (; keyBucketHead != null; keyBucketHead = keyBucketHead.getNextInKeyBucket()) {
      if (keyBucketHead.getKey().equals(key)) {
        if (throwIfDuplicateKeys) {
          checkNoConflict(/* safe= */ false, "key", keyBucketHead, key + "=" + newValue);
        } else {
          return keyBucketHead;
        }
      }
      if (++bucketSize > MAX_HASH_BUCKET_LENGTH) {
        throw new BucketOverflowException();
      }
    }
    return null;
  }

  /**
   * Legacy control-flow exception retained for {@link #checkNoConflictInKeyBucket} until {@link
   * RegularImmutableBiMap} migrates off chained buckets.
   */
  static final class BucketOverflowException extends Exception {}
}
