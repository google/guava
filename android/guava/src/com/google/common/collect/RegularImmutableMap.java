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
import static com.google.common.base.Preconditions.checkPositionIndex;
import static java.util.Objects.requireNonNull;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.annotations.VisibleForTesting;
import java.util.AbstractMap;
import java.util.Arrays;
import java.util.Map.Entry;
import org.jspecify.annotations.Nullable;

/**
 * A hash-based implementation of {@link ImmutableMap}.
 *
 * @author Louis Wasserman
 */
@GwtCompatible
final class RegularImmutableMap<K, V> extends ImmutableMap<K, V> {
  private static final int ABSENT = 0;

  // Hash table stores 1-based entry indices (1..n), with 0 representing an absent slot.
  private static final int BYTE_MAX_ENTRIES = (1 << Byte.SIZE) - 1; // 2^8 - 1 = 255
  private static final int SHORT_MAX_ENTRIES = (1 << Short.SIZE) - 1; // 2^16 - 1 = 65_535

  private static final int BYTE_MASK = BYTE_MAX_ENTRIES;
  private static final int SHORT_MASK = SHORT_MAX_ENTRIES;

  static final ImmutableMap<Object, Object> EMPTY =
      new RegularImmutableMap<>(null, new Object[0], 0);

  /*
   * This is an implementation of ImmutableMap optimized especially for Android, which does not like
   * objects per entry.  Instead we use an open-addressed hash table.  This design is basically
   * equivalent to RegularImmutableSet, save that instead of having a hash table containing the
   * elements directly and null for empty positions, we store 1-based entry indices (1..n) in the
   * hash table, and 0 (ABSENT) for empty positions, avoiding Arrays.fill on table creation. We then
   * decode entryIndex to ((entryIndex - 1) << 1) + keyOffset to look up keys in
   * alternatingKeysAndValues.
   *
   * Storing entry indices rather than doubled alternating-array indices allows byte[] tables up to
   * 255 entries and short[] tables up to 65_535 entries.
   *
   * The basic data structure is described in https://en.wikipedia.org/wiki/Open_addressing.
   * The pointer to a key is stored in hashTable[Hashing.smear(key.hashCode()) % table.length],
   * save that if that location is already full, we try the next index, and the next, until we
   * find an empty table position.  Since the table has a power-of-two size, we use
   * & (table.length - 1) instead of % table.length, though.
   */

  @VisibleForTesting final transient @Nullable Object hashTable;
  @VisibleForTesting final transient @Nullable Object[] alternatingKeysAndValues;
  private final transient int size;

  /*
   * We have some considerable complexity in these create methods because of
   * Builder.buildKeepingLast(). The same Builder might be called with buildKeepingLast() and then
   * buildOrThrow(), or vice versa. So in particular, if we modify alternatingKeysAndValues to
   * eliminate duplicate keys (for buildKeepingLast()) then we have to ensure that a later call to
   * buildOrThrow() will still throw as if the duplicates had not been eliminated. And the exception
   * message must mention two values that were associated with the duplicate key in two different
   * calls to Builder.put (though we don't really care *which* two values if there were more than
   * two). These considerations lead us to have a field of type DuplicateKey in the Builder, which
   * will remember the first duplicate key we encountered. All later calls to buildOrThrow() can
   * mention that key with its values. Further duplicates might be added in the meantime but since
   * builders only ever accumulate entries it will always be valid to throw from buildOrThrow() with
   * the first duplicate.
   */

  // This entry point is for callers other than ImmutableMap.Builder.
  static <K, V> RegularImmutableMap<K, V> create(
      int n, @Nullable Object[] alternatingKeysAndValues) {
    return create(n, alternatingKeysAndValues, /* builder= */ null);
  }

  // This entry point is used by the other create method but also directly by
  // ImmutableMap.Builder, so that it can remember any DuplicateKey encountered and produce an
  // exception for a later buildOrThrow(). If builder is null that means that a duplicate
  // key will lead to an immediate exception. If it is not null then a duplicate key will instead be
  // stored in the builder, which may use it to throw an exception later.
  // Callers must have already verified that keys and values in [0, 2 * n) are non-null.
  static <K, V> RegularImmutableMap<K, V> create(
      int n, @Nullable Object[] alternatingKeysAndValues, @Nullable Builder<K, V> builder) {
    if (n == 0) {
      @SuppressWarnings("unchecked")
      RegularImmutableMap<K, V> empty = (RegularImmutableMap<K, V>) EMPTY;
      return empty;
    } else if (n == 1) {
      return new RegularImmutableMap<K, V>(null, alternatingKeysAndValues, 1);
    }
    checkPositionIndex(n, alternatingKeysAndValues.length >> 1);
    int tableSize = ImmutableSet.chooseTableSize(n);
    // If there are no duplicate keys, hashTablePlus is the final hashTable value. If there *are*
    // duplicate keys and builder != null, hashTablePlus consists of 3 elements: [0] the hashTable;
    // [1] the number of entries in alternatingKeysAndValues that are still valid after rewriting
    // to remove duplicates; [2] a Builder.DuplicateKey that records a duplicate key we encountered
    // for possible later use in exceptions.
    Object hashTablePlus =
        createHashTable(
            alternatingKeysAndValues, n, tableSize, 0, /* throwIfDuplicateKeys= */ builder == null);
    Object hashTable;
    if (hashTablePlus instanceof Object[]) {
      Object[] hashTableAndSizeAndDuplicate = (Object[]) hashTablePlus;
      Builder.DuplicateKey duplicateKey = (Builder.DuplicateKey) hashTableAndSizeAndDuplicate[2];
      requireNonNull(builder).duplicateKey = duplicateKey;
      n = (Integer) hashTableAndSizeAndDuplicate[1];
      alternatingKeysAndValues = Arrays.copyOf(alternatingKeysAndValues, n * 2);
      if (n == 1) {
        hashTable = null;
      } else {
        int shrunkTableSize = ImmutableSet.chooseTableSize(n);
        hashTable =
            (shrunkTableSize < tableSize)
                ? createHashTable(
                    alternatingKeysAndValues,
                    n,
                    shrunkTableSize,
                    0,
                    /* throwIfDuplicateKeys= */ true)
                : hashTableAndSizeAndDuplicate[0];
      }
    } else {
      hashTable = hashTablePlus;
    }
    return new RegularImmutableMap<K, V>(hashTable, alternatingKeysAndValues, n);
  }

  /**
   * Returns a hash table for the specified keys and values. Callers must ensure that neither keys
   * nor values in {@code [0, 2 * n)} are null. If {@code throwIfDuplicateKeys} is true, throws
   * immediately on the first duplicate key without modifying {@code alternatingKeysAndValues}.
   * Otherwise, updates {@code alternatingKeysAndValues} in place to retain the last value for each
   * key and returns an {@code Object[]} with [0] the hash table, [1] the deduplicated entry count,
   * and [2] a {@link Builder.DuplicateKey}.
   *
   * @param keyOffset 1 if this is the reverse direction of a BiMap, 0 otherwise. <<<<<<< dest:
   *     3ccb8a37705b - groupagent-gecx-autofix: [AutoFix] D...
   * @return an {@code Object} that is a {@code byte[]}, {@code short[]}, or {@code int[]}, the
   *     smallest possible to fit 1-based entry indices up to {@code n}; or an {@code Object[]}
   *     where [0] is one of these; [1] indicates how many element pairs in {@code
   *     alternatingKeysAndValues} are valid; and [2] is a {@link Builder.DuplicateKey} for the
   *     first duplicate key encountered. ||||||| parent of source: 8a937850de7d - weirenmurray: Add
   *     Evalin evaluation ...
   * @return an {@code Object} that is a {@code byte[]}, {@code short[]}, or {@code int[]}, the
   *     smallest possible to fit {@code tableSize}; or an {@code Object[]} where [0] is one of
   *     these; [1] indicates how many element pairs in {@code alternatingKeysAndValues} are valid;
   *     and [2] is a {@link Builder.DuplicateKey} for the first duplicate key encountered. =======
   *     >>>>>>> source: a1e565648c1f - corpagent-eng-lowasser: Optimize Imm...
   */
  private static @Nullable Object createHashTable(
      @Nullable Object[] alternatingKeysAndValues,
      int n,
      int tableSize,
      int keyOffset,
      boolean throwIfDuplicateKeys) {
    if (n == 1) {
      return null;
    }
    int mask = tableSize - 1;
    Builder.DuplicateKey duplicateKey = null;
    if (n <= BYTE_MAX_ENTRIES) {
      /*
       * Use 8 bits per slot storing 1-based entry indices (1..255), with 0 = ABSENT.
       */
      byte[] hashTable = new byte[tableSize];

      int outI = 0;
      entries:
      for (int i = 0; i < n; i++) {
        int keyIndex = 2 * i + keyOffset;
        int outKeyIndex = 2 * outI + keyOffset;
        // requireNonNull is safe because the first `2*n` elements have been filled in.
        Object key = requireNonNull(alternatingKeysAndValues[keyIndex]);
        for (int h = Hashing.smear(key.hashCode()); ; h++) {
          h &= mask;
          int previousEntryIndex = hashTable[h] & BYTE_MASK; // unsigned read
          if (previousEntryIndex == ABSENT) {
            hashTable[h] = (byte) (outI + 1);
            break;
          }
          int previousKeyIndex = ((previousEntryIndex - 1) << 1) + keyOffset;
          if (key.equals(alternatingKeysAndValues[previousKeyIndex])) {
            Object value = requireNonNull(alternatingKeysAndValues[keyIndex ^ 1]);
            duplicateKey =
                new Builder.DuplicateKey(
                    key, value, requireNonNull(alternatingKeysAndValues[previousKeyIndex ^ 1]));
            if (throwIfDuplicateKeys) {
              throw duplicateKey.exception();
            }
            alternatingKeysAndValues[previousKeyIndex ^ 1] = value;
            continue entries;
          }
        }
        if (outI < i) { // if outI == i don't bother writing the values back where they came from
          alternatingKeysAndValues[outKeyIndex] = key;
          alternatingKeysAndValues[outKeyIndex ^ 1] =
              requireNonNull(alternatingKeysAndValues[keyIndex ^ 1]);
        }
        outI++;
      }
      return outI == n ? hashTable : new Object[] {hashTable, outI, duplicateKey};
    } else if (n <= SHORT_MAX_ENTRIES) {
      /*
       * Use 16 bits per slot storing 1-based entry indices (1..65_535), with 0 = ABSENT.
       */
      short[] hashTable = new short[tableSize];

      int outI = 0;
      entries:
      for (int i = 0; i < n; i++) {
        int keyIndex = 2 * i + keyOffset;
        int outKeyIndex = 2 * outI + keyOffset;
        // requireNonNull is safe because the first `2*n` elements have been filled in.
        Object key = requireNonNull(alternatingKeysAndValues[keyIndex]);
        for (int h = Hashing.smear(key.hashCode()); ; h++) {
          h &= mask;
          int previousEntryIndex = hashTable[h] & SHORT_MASK; // unsigned read
          if (previousEntryIndex == ABSENT) {
            hashTable[h] = (short) (outI + 1);
            break;
          }
          int previousKeyIndex = ((previousEntryIndex - 1) << 1) + keyOffset;
          if (key.equals(alternatingKeysAndValues[previousKeyIndex])) {
            Object value = requireNonNull(alternatingKeysAndValues[keyIndex ^ 1]);
            duplicateKey =
                new Builder.DuplicateKey(
                    key, value, requireNonNull(alternatingKeysAndValues[previousKeyIndex ^ 1]));
            if (throwIfDuplicateKeys) {
              throw duplicateKey.exception();
            }
            alternatingKeysAndValues[previousKeyIndex ^ 1] = value;
            continue entries;
          }
        }
        if (outI < i) { // if outI == i don't bother writing the values back where they came from
          alternatingKeysAndValues[outKeyIndex] = key;
          alternatingKeysAndValues[outKeyIndex ^ 1] =
              requireNonNull(alternatingKeysAndValues[keyIndex ^ 1]);
        }
        outI++;
      }
      return outI == n ? hashTable : new Object[] {hashTable, outI, duplicateKey};
    } else {
      /*
       * Use 32 bits per slot storing 1-based entry indices, with 0 = ABSENT.
       */
      int[] hashTable = new int[tableSize];

      int outI = 0;
      entries:
      for (int i = 0; i < n; i++) {
        int keyIndex = 2 * i + keyOffset;
        int outKeyIndex = 2 * outI + keyOffset;
        // requireNonNull is safe because the first `2*n` elements have been filled in.
        Object key = requireNonNull(alternatingKeysAndValues[keyIndex]);
        for (int h = Hashing.smear(key.hashCode()); ; h++) {
          h &= mask;
          int previousEntryIndex = hashTable[h];
          if (previousEntryIndex == ABSENT) {
            hashTable[h] = outI + 1;
            break;
          }
          int previousKeyIndex = ((previousEntryIndex - 1) << 1) + keyOffset;
          if (key.equals(alternatingKeysAndValues[previousKeyIndex])) {
            Object value = requireNonNull(alternatingKeysAndValues[keyIndex ^ 1]);
            duplicateKey =
                new Builder.DuplicateKey(
                    key, value, requireNonNull(alternatingKeysAndValues[previousKeyIndex ^ 1]));
            if (throwIfDuplicateKeys) {
              throw duplicateKey.exception();
            }
            alternatingKeysAndValues[previousKeyIndex ^ 1] = value;
            continue entries;
          }
        }
        if (outI < i) { // if outI == i don't bother writing the values back where they came from
          alternatingKeysAndValues[outKeyIndex] = key;
          alternatingKeysAndValues[outKeyIndex ^ 1] =
              requireNonNull(alternatingKeysAndValues[keyIndex ^ 1]);
        }
        outI++;
      }
      return outI == n ? hashTable : new Object[] {hashTable, outI, duplicateKey};
    }
  }

  static @Nullable Object createHashTableOrThrow(
      @Nullable Object[] alternatingKeysAndValues, int n, int tableSize, int keyOffset) {
    return createHashTable(
        alternatingKeysAndValues, n, tableSize, keyOffset, /* throwIfDuplicateKeys= */ true);
  }

  private RegularImmutableMap(
      @Nullable Object hashTable, @Nullable Object[] alternatingKeysAndValues, int size) {
    this.hashTable = hashTable;
    this.alternatingKeysAndValues = alternatingKeysAndValues;
    this.size = size;
  }

  @Override
  public int size() {
    return size;
  }

  @SuppressWarnings("unchecked")
  @Override
  public @Nullable V get(@Nullable Object key) {
    Object result = get(hashTable, alternatingKeysAndValues, size, 0, key);
    /*
     * We can't simply cast the result of `RegularImmutableMap.get` to V because of a bug in our
     * nullness checker (resulting from https://github.com/jspecify/checker-framework/issues/8).
     */
    if (result == null) {
      return null;
    } else {
      return (V) result;
    }
  }

  static @Nullable Object get(
      @Nullable Object hashTableObject,
      @Nullable Object[] alternatingKeysAndValues,
      int size,
      int keyOffset,
      @Nullable Object key) {
    if (key == null) {
      return null;
    } else if (size == 1) {
      // requireNonNull is safe because the first 2 elements have been filled in.
      return requireNonNull(alternatingKeysAndValues[keyOffset]).equals(key)
          ? requireNonNull(alternatingKeysAndValues[keyOffset ^ 1])
          : null;
    } else if (hashTableObject == null) {
      return null;
    }
    if (hashTableObject instanceof byte[]) {
      byte[] hashTable = (byte[]) hashTableObject;
      int mask = hashTable.length - 1;
      for (int h = Hashing.smear(key.hashCode()); ; h++) {
        h &= mask;
        int entryIndex = hashTable[h] & BYTE_MASK; // unsigned read
        if (entryIndex == ABSENT) {
          return null;
        }
        int keyIndex = ((entryIndex - 1) << 1) + keyOffset;
        if (key.equals(alternatingKeysAndValues[keyIndex])) {
          return alternatingKeysAndValues[keyIndex ^ 1];
        }
      }
    } else if (hashTableObject instanceof short[]) {
      short[] hashTable = (short[]) hashTableObject;
      int mask = hashTable.length - 1;
      for (int h = Hashing.smear(key.hashCode()); ; h++) {
        h &= mask;
        int entryIndex = hashTable[h] & SHORT_MASK; // unsigned read
        if (entryIndex == ABSENT) {
          return null;
        }
        int keyIndex = ((entryIndex - 1) << 1) + keyOffset;
        if (key.equals(alternatingKeysAndValues[keyIndex])) {
          return alternatingKeysAndValues[keyIndex ^ 1];
        }
      }
    } else {
      int[] hashTable = (int[]) hashTableObject;
      int mask = hashTable.length - 1;
      for (int h = Hashing.smear(key.hashCode()); ; h++) {
        h &= mask;
        int entryIndex = hashTable[h];
        if (entryIndex == ABSENT) {
          return null;
        }
        int keyIndex = ((entryIndex - 1) << 1) + keyOffset;
        if (key.equals(alternatingKeysAndValues[keyIndex])) {
          return alternatingKeysAndValues[keyIndex ^ 1];
        }
      }
    }
  }

  @Override
  public ImmutableSet<Entry<K, V>> entrySet() {
    return new EntrySet<>(this, alternatingKeysAndValues, 0, size);
  }

  static final class EntrySet<K, V> extends ImmutableSet<Entry<K, V>> {
    private final transient ImmutableMap<K, V> map;
    private final transient @Nullable Object[] alternatingKeysAndValues;
    private final transient int keyOffset;
    private final transient int size;

    EntrySet(
        ImmutableMap<K, V> map,
        @Nullable Object[] alternatingKeysAndValues,
        int keyOffset,
        int size) {
      this.map = map;
      this.alternatingKeysAndValues = alternatingKeysAndValues;
      this.keyOffset = keyOffset;
      this.size = size;
    }

    @Override
    public UnmodifiableIterator<Entry<K, V>> iterator() {
      return asList().iterator();
    }

    @Override
    int copyIntoArray(@Nullable Object[] dst, int offset) {
      return asList().copyIntoArray(dst, offset);
    }

    @Override
    ImmutableList<Entry<K, V>> createAsList() {
      return new ImmutableList<Entry<K, V>>() {
        @Override
        public Entry<K, V> get(int index) {
          checkElementIndex(index, size);
          /*
           * requireNonNull is safe because the first `2*(size+keyOffset)` elements have been filled
           * in.
           */
          @SuppressWarnings("unchecked")
          K key = (K) requireNonNull(alternatingKeysAndValues[2 * index + keyOffset]);
          @SuppressWarnings("unchecked")
          V value = (V) requireNonNull(alternatingKeysAndValues[2 * index + (keyOffset ^ 1)]);
          return new AbstractMap.SimpleImmutableEntry<K, V>(key, value);
        }

        @Override
        public int size() {
          return size;
        }

        @Override
        public boolean isPartialView() {
          return true;
        }

        // redeclare to help optimizers with b/310253115
        @SuppressWarnings("RedundantOverride")
        @Override
        @J2ktIncompatible // serialization
        Object writeReplace() {
          return super.writeReplace();
        }
      };
    }

    @Override
    public boolean contains(@Nullable Object object) {
      if (object instanceof Entry) {
        Entry<?, ?> entry = (Entry<?, ?>) object;
        Object k = entry.getKey();
        Object v = entry.getValue();
        return v != null && v.equals(map.get(k));
      }
      return false;
    }

    @Override
    boolean isPartialView() {
      return true;
    }

    @Override
    public int size() {
      return size;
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

  @Override
  public ImmutableSet<K> keySet() {
    @SuppressWarnings("unchecked")
    ImmutableList<K> keyList =
        (ImmutableList<K>) new KeysOrValuesAsList(alternatingKeysAndValues, 0, size);
    return new KeySet<K>(this, keyList);
  }

  static final class KeysOrValuesAsList extends ImmutableList<Object> {
    private final transient @Nullable Object[] alternatingKeysAndValues;
    private final transient int offset;
    private final transient int size;

    KeysOrValuesAsList(@Nullable Object[] alternatingKeysAndValues, int offset, int size) {
      this.alternatingKeysAndValues = alternatingKeysAndValues;
      this.offset = offset;
      this.size = size;
    }

    @Override
    public Object get(int index) {
      checkElementIndex(index, size);
      // requireNonNull is safe because the first `2*(size+offset)` elements have been filled in.
      return requireNonNull(alternatingKeysAndValues[2 * index + offset]);
    }

    @Override
    boolean isPartialView() {
      return true;
    }

    @Override
    public int size() {
      return size;
    }

    // redeclare to help optimizers with b/310253115
    @SuppressWarnings("RedundantOverride")
    @Override
    Object writeReplace() {
      return super.writeReplace();
    }
  }

  static final class KeySet<K> extends ImmutableSet<K> {
    private final transient ImmutableMap<K, ?> map;
    private final transient ImmutableList<K> list;

    KeySet(ImmutableMap<K, ?> map, ImmutableList<K> list) {
      this.map = map;
      this.list = list;
    }

    @Override
    public UnmodifiableIterator<K> iterator() {
      return asList().iterator();
    }

    @Override
    int copyIntoArray(@Nullable Object[] dst, int offset) {
      return asList().copyIntoArray(dst, offset);
    }

    @Override
    public ImmutableList<K> asList() {
      return list;
    }

    @Override
    public boolean contains(@Nullable Object object) {
      return map.get(object) != null;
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
  }

  @SuppressWarnings({
    "unchecked",
    /*
     * While we *could* declare a return type of ImmutableList on this package-private
     * implementation type, no user would see it, so all we'd end up with is an extra method in the
     * class file.
     *
     * (Arguably it would have been even better not to have returned an ImmutableList in the first
     * place. It's especially a bit strange given that ImmutableMap.of(k, v).values() (a
     * SingletonImmutableBiMap) returns an ImmutubleSet. Surely users have already come to depend on
     * these implementation details, such as through `equals` calls. Maybe we should have returned a
     * more vanilla ImmutableCollection with a fast asList() method?))
     */
    "PreferredInterfaceType",
  })
  @Override
  public ImmutableCollection<V> values() {
    return (ImmutableList<V>) new KeysOrValuesAsList(alternatingKeysAndValues, 1, size);
  }

  @Override
  boolean isPartialView() {
    return false;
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
}
