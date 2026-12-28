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

import com.google.common.annotations.GwtIncompatible;

/**
 * Shared sizing and hash-flooding helpers for Tier-1 linear-probing {@code byte[]} hash tables
 * ({@code n <= 255}) used by immutable hash-based collections ({@link RegularImmutableMap} and
 * {@link RegularImmutableSet} / {@link ImmutableSet.Builder}).
 *
 * <p>Tier-1 tables are power-of-two {@code byte[]} arrays ({@code 2..512} slots) at {@code <= 50%}
 * max load factor, storing {@code 0} for empty slots and 1-based entry indices ({@code 1..255}) for
 * occupied slots.
 */
@GwtIncompatible // unnecessary
final class LinearTables {
  private LinearTables() {}

  /**
   * Maximum collection size backed by a Tier-1 {@code byte[]} linear-probing table (1-based entry
   * indices {@code 1..255}, reserving {@code 0} for empty slots). Larger collections use an
   * interleaved SWAR {@code long[]} table from {@link SwarTables}.
   */
  static final int MAX_SIZE = 255;

  private static final int MIN_MAX_PROBES = 17;

  /**
   * Chooses the smallest power-of-2 {@code byte[]} table size {@code >= 2} keeping load factor
   * {@code <= 50%} for {@code 1 <= size <= 255}.
   */
  static int chooseTableSize(int size) {
    // Equivalent to IntMath.ceilingPowerOfTwo(2 * size) for 1 <= size <= 255, compiling to a
    // single lzcnt/bsr + shift intrinsic without IntMath's non-inlined bounds check.
    return 1 << (32 - Integer.numberOfLeadingZeros(2 * size - 1));
  }

  /**
   * Returns the maximum number of slots probed per insertion in a Tier-1 {@code byte[]} table of
   * size {@code tableSize}; reaching that many consecutive occupied slots triggers hash-flooding
   * fallback.
   *
   * <p>Calibrated for {@code <= 50%} load factor so random keys trigger a false positive with
   * probability {@code << 0.001}, while adversarial hash collisions abort quickly rather than
   * degrading to quadratic construction time.
   */
  static int maxProbes(int tableSize) {
    if (tableSize <= 32) {
      return MIN_MAX_PROBES;
    } else if (tableSize <= 64) {
      return 21;
    } else if (tableSize <= 128) {
      return 27;
    } else if (tableSize <= 256) {
      return 33;
    } else {
      return 39;
    }
  }

  /**
   * Returns {@code true} if the given number of probes of occupied slots has reached {@link
   * #maxProbes maxProbes(tableSize)} (meaning probing another slot would exceed the limit),
   * checking {@link #MIN_MAX_PROBES} first so normal short probes avoid the table-size branches.
   */
  static boolean reachedProbeLimit(int probes, int tableSize) {
    return probes >= MIN_MAX_PROBES && probes >= maxProbes(tableSize);
  }

  /**
   * Returns the maximum circular contiguous run of occupied slots allowed in a Tier-1 {@code
   * byte[]} table of size {@code tableSize} at {@code <= 50%} load factor ({@code FPP <= 0.0001} on
   * random hashes). Tables of size {@code <= 32} hold at most 16 entries, below the returned
   * threshold of 24.
   */
  static int maxRunLength(int tableSize) {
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
   * {@link #maxRunLength}, catching adversarial ascending smeared-hash placement that lands each
   * insertion at its home slot with zero probes.
   */
  static boolean hashFloodingDetected(byte[] hashTable) {
    int tableSize = hashTable.length;
    if (tableSize <= 32) {
      return false;
    }
    int maxRun = maxRunLength(tableSize);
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
      // Wrap around to the leading run at index 0; since tableSize > maxRun for all tableSize > 32,
      // at least one 0 slot exists (or the first loop already returned true), so this always
      // terminates.
      for (int i = 0; hashTable[i] != 0; i++) {
        if (++run > maxRun) {
          return true;
        }
      }
    }
    return false;
  }
}
