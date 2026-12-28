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

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.math.IntMath;
import java.math.RoundingMode;
import org.jspecify.annotations.Nullable;

/**
 * Shared 64-bit SWAR (SIMD Within A Register) SwissTable sizing, control-word, packed-index,
 * hash-flooding, and alternating key-value probing helpers for immutable hash-based collections.
 *
 * <p>Each 8-slot SWAR group (used for Tiers 2–4, {@code n >= 256}; Tier 1 {@code n <= 255} uses
 * compact linear-probing {@code byte[]} tables via {@link LinearTables}) occupies {@code stride}
 * consecutive {@code long}s in a backing {@code long[]} table:
 *
 * <ul>
 *   <li>{@code table[base]}: 64-bit control word containing 8 one-byte tags ({@code 0x00} for
 *       empty, {@code 0x80 | h2} for occupied with a 7-bit fingerprint).
 *   <li>{@code table[base + 1 .. base + stride - 1]}: 8 packed entry indices, sized by collection
 *       cardinality:
 *       <ul>
 *         <li>Tier 2 ({@code 256 <= n <= 65,536}, {@code stride = 3}): 2 words of 8 × 16-bit
 *             indices at {@code <= 11/16 = 68.75%} max load factor.
 *         <li>Tier 3 ({@code 65,537 <= n <= 16,777,216}, {@code stride = 4}): branchless
 *             split-plane 24-bit indices (1 word of 8 high bytes in {@code table[base + 1]} + 2
 *             words of 8 low 16-bit halves in {@code table[base + 2..3]}) at {@code <= 6/8 = 75%}
 *             max load factor:
 *             <pre>{@code
 * word 1: [ hi0 ][ hi1 ][ hi2 ][ hi3 ][ hi4 ][ hi5 ][ hi6 ][ hi7 ] (8 × 8b)
 * word 2: [     lo0    ][     lo1    ][     lo2    ][     lo3    ] (4 × 16b)
 * word 3: [     lo4    ][     lo5    ][     lo6    ][     lo7    ] (4 × 16b)
 * }</pre>
 *         <li>Tier 4 ({@code n > 16,777,216}, {@code stride = 5}): 4 words of 8 × 32-bit indices at
 *             {@code <= 6/8 = 75%} max load factor.
 *       </ul>
 * </ul>
 *
 * <p><strong>HotSpot C2 inlining tiers:</strong> Single-word control-word and index-read primitives
 * stay at or below 35 bytecodes ({@code MaxInlineSize}) so HotSpot C2 inlines them unconditionally.
 * Multi-word writers ({@link #write16BitSlot}, {@link #write24BitSlot}, {@link #write32BitSlot})
 * and stride-dispatching switches ({@link #numGroupsForStride}, {@link #readIndexForStride}, {@link
 * #writeSlot}) stay below 325 bytecodes ({@code FreqInlineSize}) so they inline cleanly at call
 * sites, while {@link #lookupAlternatingLarge} exceeds {@code FreqInlineSize} so it stays outlined
 * and does not consume the C2 inlining budget of its callers' lookup methods.
 *
 * <p><strong>Canonical parameter ordering:</strong> Offset-aware helpers follow the uniform prefix
 * {@code (long[] table, int tableStart, [int stride,] int numGroups/tableLength, ...)} where {@code
 * tableLength} is always the length of the single sub-table ({@code numGroups * stride}), {@code
 * keyOffset} selects keys ({@code 0}) or values ({@code 1}) in an alternating key-value array, and
 * every hash parameter is already smeared by the caller ({@link Hashing#smear}).
 */
@GwtIncompatible // unnecessary
final class SwarTables {
  private SwarTables() {}

  /**
   * Bit 0 of every byte lane in a 64-bit SWAR word, used both to broadcast a tag byte across all 8
   * lanes ({@code tag * REPEAT_ONE}) and as the subtrahend in Mycroft's zero-byte detector.
   */
  private static final long REPEAT_ONE = 0x0101_0101_0101_0101L;

  /**
   * Bit 7 of every byte lane in a 64-bit SWAR control word. Set in every occupied lane ({@code
   * 0x80..0xFF}) and clear in every empty lane ({@code 0x00}).
   */
  private static final long HIGH_BITS = 0x8080_8080_8080_8080L;

  /** Smallest size (inclusive) that uses Tier-2 {@link #STRIDE_16} sizing at 68.75% max load. */
  private static final int TIER2_MIN_SIZE = 256;

  static final int SWAR16_MAX_SIZE = 65_536;
  static final int SWAR24_MAX_SIZE = 16_777_216;

  /** Maximum items per 8-slot group at {@code 6/8 = 75%} max load factor. */
  private static final int MAX_PER_GROUP_75_PERCENT = 6;

  static final int STRIDE_16 = 3;
  static final int STRIDE_24 = 4;
  static final int STRIDE_32 = 5;

  /**
   * Maximum group count representable in a single {@code long[]} table across all strides (at
   * {@link #STRIDE_32}, {@code MAX_NUM_GROUPS * 5 = 1,342,177,280 <= Integer.MAX_VALUE}).
   */
  @VisibleForTesting static final int MAX_NUM_GROUPS = 1 << 28;

  /**
   * Maximum number of items representable at 75% max load factor ({@code 6} items per 8-slot group)
   * within {@link #MAX_NUM_GROUPS} groups ({@code 1,610,612,736}).
   */
  static final int MAX_ITEMS_75_PERCENT = MAX_NUM_GROUPS * MAX_PER_GROUP_75_PERCENT;

  private static final int MIN_MAX_GROUP_PROBES = 8;

  /**
   * Exclusive upper bound on non-equal tag-matching {@link Object#equals} comparisons per insertion
   * ({@code ++tagMatches >= MAX_TAG_MATCHES}) before declaring hash flooding. Caps identical-hash
   * clusters (which share both group index and H2 tag) at 12 entries (triggering fallback on the
   * 13th distinct colliding entry while allowing duplicates of the 12th entry to match cleanly)
   * with negligible random false-positive probability: even an insertion that examined 200 occupied
   * lanes (25 full groups), each matching the 7-bit tag with probability {@code 1/128}, would see
   * at least 12 matches with probability {@code P(Bin(200, 1/128) >= 12) < 1e-7}.
   */
  static final int MAX_TAG_MATCHES = 12;

  /**
   * Return code from {@link #insertAlternating} indicating the entry was placed in an empty lane.
   */
  static final int INSERTED = -1;

  /**
   * Return code from {@link #insertAlternating} indicating probe-group or tag-match flooding limits
   * were reached.
   */
  static final int FLOODED = -2;

  // -------------------------------------------------------------------------
  // Sizing, stride, and probe-limit helpers
  // -------------------------------------------------------------------------

  /**
   * Returns the smallest number of 8-slot groups ({@code >= 1}, not restricted to powers of two)
   * that holds {@code size} items: at {@code <= 11/16} (68.75%) max load factor in Tier 2 ({@code
   * 256..65,536}), which keeps linear group probe lengths short, and at {@code <= 6/8} (75%)
   * otherwise.
   *
   * @throws IllegalArgumentException if more than {@link #MAX_NUM_GROUPS} groups are required
   */
  static int chooseNumGroups(int size) {
    int numGroups =
        (size >= TIER2_MIN_SIZE && size <= SWAR16_MAX_SIZE)
            ? IntMath.divide(2 * size, 11, RoundingMode.CEILING)
            : IntMath.divide(size, MAX_PER_GROUP_75_PERCENT, RoundingMode.CEILING);
    checkArgument(numGroups <= MAX_NUM_GROUPS, "collection too large");
    return Math.max(numGroups, 1);
  }

  /**
   * Returns the maximum number of items that fit in {@code numGroups} 8-slot groups at {@code
   * stride} without changing index width ({@code <= 11/16} load in {@link #STRIDE_16}, {@code <=
   * 6/8} load in {@link #STRIDE_24} and {@link #STRIDE_32}, capped at the stride's maximum
   * representable size).
   *
   * @throws IllegalArgumentException if {@code numGroups <= 0 || numGroups > MAX_NUM_GROUPS}
   * @throws AssertionError if {@code stride} is not a valid stride
   */
  static int maxItems(int numGroups, int stride) {
    checkArgument(numGroups > 0 && numGroups <= MAX_NUM_GROUPS, "invalid numGroups");
    switch (stride) {
      case STRIDE_16:
        return (int) Math.min(((long) numGroups * 11L) >>> 1, SWAR16_MAX_SIZE);
      case STRIDE_24:
        return Math.min(numGroups * MAX_PER_GROUP_75_PERCENT, SWAR24_MAX_SIZE);
      case STRIDE_32:
        return numGroups * MAX_PER_GROUP_75_PERCENT;
      default:
        throw new AssertionError(stride);
    }
  }

  /**
   * Maps {@code smearedHash} uniformly into {@code [0, numGroups)} via Lemire's multiply-high
   * fast-range reduction using the high avalanche bits of {@code smearedHash}, leaving the low 7
   * bits disjoint for {@link #h2} up to {@code 1 << 25} groups (over 200M entries).
   */
  @VisibleForTesting
  static int fastRange(int smearedHash, int numGroups) {
    return (int) (((smearedHash & 0xFFFF_FFFFL) * numGroups) >>> 32);
  }

  /**
   * Returns the maximum number of 8-slot groups probed per insertion ({@code max(8, 4 *
   * ceil(log2(numGroups)))}); reaching that many consecutive full groups triggers hash-flooding
   * fallback.
   *
   * @throws IllegalArgumentException if {@code numGroups <= 0}
   */
  static int maxGroupProbes(int numGroups) {
    checkArgument(numGroups > 0, "numGroups must be positive");
    return Math.max(MIN_MAX_GROUP_PROBES, 4 * IntMath.log2(numGroups, RoundingMode.CEILING));
  }

  /**
   * Returns {@code true} if the given number of probes of full groups has reached {@link
   * #maxGroupProbes maxGroupProbes(numGroups)} (meaning probing another group would exceed the
   * limit), fast-pathing below {@link #MIN_MAX_GROUP_PROBES} to avoid bit-scan work in hot loops.
   */
  static boolean reachedProbeLimit(int probes, int numGroups) {
    return probes >= MIN_MAX_GROUP_PROBES && probes >= maxGroupProbes(numGroups);
  }

  // -------------------------------------------------------------------------
  // Single-word control-word & index primitives (<= 35 bytecodes for C2 MaxInlineSize)
  // and stride-dispatch / multi-word slot helpers (<= 325 bytecodes for C2 FreqInlineSize)
  // -------------------------------------------------------------------------

  /**
   * Computes the 8-bit control tag ({@code 0x80..0xFF}) from the low 7 bits of {@code smearedHash}.
   *
   * <p>The low 7 bits are disjoint from the high bits used by {@link #fastRange} to select the
   * initial group for all tables up to {@code 1 << 25} groups (over 200M entries), and bit 7 is
   * always set so every occupied lane is distinct from an empty lane ({@code 0x00}).
   */
  @VisibleForTesting
  static int h2(int smearedHash) {
    return (smearedHash & 0x7F) | 0x80;
  }

  /** Replicates a single control byte {@code h2} across all 8 byte lanes of a {@code long}. */
  @VisibleForTesting
  static long broadcastTag(int h2) {
    return h2 * REPEAT_ONE;
  }

  /**
   * Returns a bitmask with bit 7 ({@code 0x80}) set in every byte lane of {@code groupTags} whose
   * tag matches the byte replicated in {@code broadcastTag}, and all other bits cleared.
   *
   * <p>Applies Mycroft's zero-byte detector to {@code diff = groupTags ^ broadcastTag}: for an
   * isolated byte {@code b}, {@code ((b - 1) & ~b & 0x80) != 0} if and only if {@code b == 0}.
   *
   * <p><strong>Cross-lane borrow safety:</strong> Because every lane in {@code broadcastTag} has
   * bit 7 set ({@code 0x80..0xFF}):
   *
   * <ul>
   *   <li>An empty lane ({@code 0x00}) XORs to {@code 0x80..0xFF}, so {@code ~diff & 0x80 == 0} and
   *       an empty lane can never false-match even if the lane below borrows.
   *   <li>A matching lane XORs to {@code 0x00} and borrows 1 from the next higher lane. If that
   *       upper lane XORed to {@code 0x01} (its tag was {@code tag ^ 1}), the borrow turns {@code
   *       0x01 - 0x01 - 1 = 0xFF} with {@code ~0x01 & 0x80 != 0}, producing a harmless
   *       false-positive tag match that is immediately filtered by {@link Object#equals}.
   *   <li>No true match can ever be missed: a matching lane XORs to {@code 0x00}, which has bit 7
   *       clear in {@code diff} and bit 7 set after subtracting 1 (or 2 with an incoming borrow,
   *       yielding {@code 0xFF} or {@code 0xFE}).
   * </ul>
   */
  @VisibleForTesting
  static long matchTags(long groupTags, long broadcastTag) {
    long diff = groupTags ^ broadcastTag;
    return (diff - REPEAT_ONE) & ~diff & HIGH_BITS;
  }

  /**
   * Returns a bitmask with bit 7 set in every empty ({@code 0x00}) byte lane of {@code groupTags},
   * and all other bits cleared. Relies on occupied lanes always having bit 7 set ({@code
   * 0x80..0xFF}).
   */
  @VisibleForTesting
  static long emptyLanes(long groupTags) {
    return ~groupTags & HIGH_BITS;
  }

  /** Returns {@code true} if {@code groupTags} contains at least one empty ({@code 0x00}) lane. */
  @VisibleForTesting
  static boolean hasEmptyLane(long groupTags) {
    // Inlined directly rather than calling emptyLanes(groupTags) so C2 does not leave an
    // out-of-line call inside hit-heavy probe loops when hasEmptyLane has low call-site frequency.
    return (~groupTags & HIGH_BITS) != 0L;
  }

  /**
   * Returns the lane index ({@code 0..7}) of the lowest set bit in a non-zero lane mask returned by
   * {@link #matchTags} or {@link #emptyLanes}.
   *
   * <p>Lane {@code i}'s marker bit is at bit position {@code 8 * i + 7}, so dividing {@link
   * Long#numberOfTrailingZeros} by 8 ({@code >>> 3}) yields {@code i}.
   */
  @VisibleForTesting
  static int firstLane(long mask) {
    return Long.numberOfTrailingZeros(mask) >>> 3;
  }

  /** Returns the group stride in {@code long}s ({@code 3..5}) required for {@code size} items. */
  static int strideForSize(int size) {
    if (size <= SWAR16_MAX_SIZE) {
      return STRIDE_16;
    } else if (size <= SWAR24_MAX_SIZE) {
      return STRIDE_24;
    } else {
      return STRIDE_32;
    }
  }

  /**
   * Recovers {@code numGroups} from {@code tableLength = stride * numGroups} for any valid stride
   * ({@code 3..5}) without storing a separate field on the collection.
   *
   * <p>Switching on the three constant strides lets HotSpot C2 strength-reduce the division into a
   * right shift ({@code >>> 2} for {@link #STRIDE_24}) or reciprocal multiply-high instructions
   * ({@link #STRIDE_16} and {@link #STRIDE_32}) instead of a hardware integer divide ({@code
   * idiv}).
   */
  @VisibleForTesting
  static int numGroupsForStride(int tableLength, int stride) {
    switch (stride) {
      case STRIDE_16:
        return tableLength / STRIDE_16;
      case STRIDE_24:
        return tableLength / STRIDE_24;
      case STRIDE_32:
        return tableLength / STRIDE_32;
      default:
        throw new AssertionError(stride);
    }
  }

  /**
   * Reads an unsigned 8-bit index ({@code 0..255}) from a packed high-byte word (used by {@link
   * #read24BitIndex}).
   */
  @VisibleForTesting
  static int read8BitIndex(long word, int lane) {
    return (int) (word >>> (lane << 3)) & 0xFF;
  }

  /**
   * Reads an unsigned 16-bit index ({@code 0..65,535}) for {@code lane} ({@code 0..7}) from a group
   * starting at {@code base}. Lanes {@code 0..3} live in {@code table[base + 1]} and lanes {@code
   * 4..7} live in {@code table[base + 2]}.
   */
  @VisibleForTesting
  static int read16BitIndex(long[] table, int base, int lane) {
    int indexWord = base + 1 + (lane >>> 2); // 4 lanes per word
    int indexShift = (lane & 3) << 4; // 16 bits per lane
    return (int) (table[indexWord] >>> indexShift) & 0xFFFF;
  }

  /**
   * Reads an unsigned 24-bit index ({@code 0..16,777,215}) from a branchless split-plane group
   * starting at {@code base}, where {@code table[base + 1]} holds the 8 high bytes in 8-bit format
   * and {@code table[base + 2..3]} hold the 8 low 16-bit halves in 16-bit format.
   */
  @VisibleForTesting
  static int read24BitIndex(long[] table, int base, int lane) {
    return (read8BitIndex(table[base + 1], lane) << 16) | read16BitIndex(table, base + 1, lane);
  }

  /**
   * Reads a 32-bit index for {@code lane} ({@code 0..7}) from a group starting at {@code base}.
   * Lanes {@code (2*w, 2*w+1)} live in {@code table[base + 1 + w]}.
   */
  @VisibleForTesting
  static int read32BitIndex(long[] table, int base, int lane) {
    int indexWord = base + 1 + (lane >>> 1); // 2 lanes per word
    int indexShift = (lane & 1) << 5; // 32 bits per lane
    return (int) (table[indexWord] >>> indexShift);
  }

  /** Reads a packed index for {@code stride} ({@code 3..5}) at {@code lane} ({@code 0..7}). */
  @VisibleForTesting
  static int readIndexForStride(long[] table, int base, int stride, int lane) {
    switch (stride) {
      case STRIDE_16:
        return read16BitIndex(table, base, lane);
      case STRIDE_24:
        return read24BitIndex(table, base, lane);
      case STRIDE_32:
        return read32BitIndex(table, base, lane);
      default:
        throw new AssertionError(stride);
    }
  }

  /**
   * Writes the 8-bit control tag {@code h2} and unsigned 16-bit {@code index} ({@code 0..65,535})
   * into {@code lane} (which must be empty) of a Tier-2 ({@link #STRIDE_16}) group at {@code base}.
   */
  @VisibleForTesting
  static void write16BitSlot(long[] table, int base, long groupTags, int h2, int lane, int index) {
    int tagShift = lane << 3; // 8 bits per tag
    long tag = (long) h2 << tagShift;
    int indexWord = base + 1 + (lane >>> 2); // 4 lanes per word
    int indexShift = (lane & 3) << 4; // 16 bits per lane
    long packedIndex = (index & 0xFFFFL) << indexShift;
    table[base] = groupTags | tag;
    table[indexWord] |= packedIndex;
  }

  /**
   * Writes the 8-bit control tag {@code h2} and split-plane 24-bit {@code index} ({@code
   * 0..16,777,215}) into {@code lane} (which must be empty) of a Tier-3 ({@link #STRIDE_24}) group
   * at {@code base}.
   */
  @VisibleForTesting
  static void write24BitSlot(long[] table, int base, long groupTags, int h2, int lane, int index) {
    // Tags and high index bytes share the same 8-bits-per-lane layout.
    int byteShift = lane << 3;
    long tag = (long) h2 << byteShift;
    long highByte = ((index >>> 16) & 0xFFL) << byteShift;
    int low16Word = base + 2 + (lane >>> 2); // 4 lanes per word
    int low16Shift = (lane & 3) << 4; // 16 bits per lane
    long low16Bits = (index & 0xFFFFL) << low16Shift;
    table[base] = groupTags | tag;
    table[base + 1] |= highByte;
    table[low16Word] |= low16Bits;
  }

  /**
   * Writes the 8-bit control tag {@code h2} and 32-bit {@code index} into {@code lane} (which must
   * be empty) of a Tier-4 ({@link #STRIDE_32}) group at {@code base}.
   */
  @VisibleForTesting
  static void write32BitSlot(long[] table, int base, long groupTags, int h2, int lane, int index) {
    int tagShift = lane << 3; // 8 bits per tag
    long tag = (long) h2 << tagShift;
    int indexWord = base + 1 + (lane >>> 1); // 2 lanes per word
    int indexShift = (lane & 1) << 5; // 32 bits per lane
    long packedIndex = (index & 0xFFFF_FFFFL) << indexShift;
    table[base] = groupTags | tag;
    table[indexWord] |= packedIndex;
  }

  /**
   * Writes both the 8-bit control tag {@code h2} and the packed {@code index} into {@code lane}
   * ({@code 0..7}, which must be empty) of a group at {@code base} with the given {@code stride}
   * ({@code 3..5}).
   */
  @VisibleForTesting
  static void writeSlot(
      long[] table, int base, int stride, long groupTags, int h2, int lane, int index) {
    switch (stride) {
      case STRIDE_16:
        write16BitSlot(table, base, groupTags, h2, lane, index);
        break;
      case STRIDE_24:
        write24BitSlot(table, base, groupTags, h2, lane, index);
        break;
      case STRIDE_32:
        write32BitSlot(table, base, groupTags, h2, lane, index);
        break;
      default:
        throw new AssertionError(stride);
    }
  }

  // -------------------------------------------------------------------------
  // Hash-flooding detection
  // -------------------------------------------------------------------------

  /**
   * Returns {@code true} if the sub-table {@code table[tableStart .. tableStart + numGroups *
   * stride)} (a valid table with at least one empty lane) contains any circular contiguous run of
   * {@link #maxGroupProbes maxGroupProbes(numGroups)} full groups along linear group probing.
   *
   * <p>Catches hash distributions crafted to fill groups independently while creating an
   * adversarially long lookup chain along linear probing. Skips the scan entirely when {@code
   * maxGroupProbes(numGroups) >= numGroups} (which holds when {@code numGroups <= 20}), where no
   * such chain can exist in a valid table.
   */
  static boolean hasLongFullGroupChain(long[] table, int tableStart, int stride, int numGroups) {
    int maxProbes = maxGroupProbes(numGroups);
    if (maxProbes >= numGroups) {
      return false;
    }
    int tableEnd = tableStart + numGroups * stride;
    int leadingRun = 0;
    int pos = tableStart;
    while (pos < tableEnd && !hasEmptyLane(table[pos])) {
      leadingRun++;
      pos += stride;
    }
    if (leadingRun >= maxProbes) {
      return true;
    }
    int currentRun = 0;
    for (; pos < tableEnd; pos += stride) {
      if (!hasEmptyLane(table[pos])) {
        if (++currentRun >= maxProbes) {
          return true;
        }
      } else {
        currentRun = 0;
      }
    }
    return currentRun + leadingRun >= maxProbes;
  }

  // -------------------------------------------------------------------------
  // Alternating key-value ([k0, v0, k1, v1, ...]) insertion and lookup helpers
  // -------------------------------------------------------------------------

  /**
   * Inserts {@code entryIndex} for {@code target} (with pre-smeared {@code smearedHash}) into the
   * SWAR sub-table {@code table[tableStart .. tableStart + numGroups * stride)} backed by
   * alternating key-value array {@code alternatingKeysAndValues} ({@code keyOffset = 0} for keys at
   * even indices, {@code 1} for values at odd indices), returning {@link #INSERTED}, {@link
   * #FLOODED}, or the existing entry index ({@code >= 0}) on duplicate.
   */
  static int insertAlternating(
      long[] table,
      int tableStart,
      int stride,
      int numGroups,
      Object[] alternatingKeysAndValues,
      int keyOffset,
      Object target,
      int smearedHash,
      int entryIndex,
      int maxProbes) {
    int h2 = h2(smearedHash);
    long broadcastTag = broadcastTag(h2);
    int groupBase = tableStart + fastRange(smearedHash, numGroups) * stride;
    long groupTags = table[groupBase];
    if (matchTags(groupTags, broadcastTag) == 0L) {
      long emptyMask = emptyLanes(groupTags);
      if (emptyMask != 0L) {
        writeSlot(table, groupBase, stride, groupTags, h2, firstLane(emptyMask), entryIndex);
        return INSERTED;
      }
    }
    return insertAlternatingSlow(
        table,
        tableStart,
        stride,
        numGroups,
        alternatingKeysAndValues,
        keyOffset,
        target,
        entryIndex,
        maxProbes,
        h2,
        broadcastTag,
        groupBase);
  }

  /**
   * Slow path for {@link #insertAlternating} when the initial group has a matching H2 tag or is
   * already full. Outlined so the common-case group-0 empty-lane fast path stays well below HotSpot
   * C2's 1,000-byte {@code InlineSmallCode} limit under {@code -XX:-TieredCompilation}.
   */
  private static int insertAlternatingSlow(
      long[] table,
      int tableStart,
      int stride,
      int numGroups,
      Object[] alternatingKeysAndValues,
      int keyOffset,
      Object target,
      int entryIndex,
      int maxProbes,
      int h2,
      long broadcastTag,
      int groupBase) {
    int tableEnd = tableStart + numGroups * stride;
    int probeStep = 0;
    int tagMatches = 0;
    while (true) {
      long groupTags = table[groupBase];
      for (long matchMask = matchTags(groupTags, broadcastTag);
          matchMask != 0L;
          matchMask &= matchMask - 1) {
        int lane = firstLane(matchMask);
        int existingEntryIndex = readIndexForStride(table, groupBase, stride, lane);
        int existingPos = 2 * existingEntryIndex + keyOffset;
        if (target.equals(alternatingKeysAndValues[existingPos])) {
          return existingEntryIndex;
        }
        if (++tagMatches >= MAX_TAG_MATCHES) {
          return FLOODED;
        }
      }
      long emptyMask = emptyLanes(groupTags);
      if (emptyMask != 0L) {
        writeSlot(table, groupBase, stride, groupTags, h2, firstLane(emptyMask), entryIndex);
        return INSERTED;
      }
      if (++probeStep >= maxProbes) {
        return FLOODED;
      }
      groupBase += stride;
      if (groupBase == tableEnd) {
        groupBase = tableStart;
      }
    }
  }

  /**
   * Probes a Tier-2/3/4 ({@code n >= 256}) alternating key-value SWAR sub-table {@code
   * table[tableStart .. tableStart + tableLength)} with dedicated switch-free loops for {@link
   * #STRIDE_16}, {@link #STRIDE_24}, and {@link #STRIDE_32}.
   *
   * <p>The probe loop is selected from {@code alternatingKeysAndValues.length}, so the array must
   * hold exactly {@code size} entries ({@code length == 2 * size}, with no trailing slack) and the
   * table must have been built with {@link #strideForSize strideForSize(size)}; otherwise lookups
   * silently read the table with the wrong index layout.
   *
   * <p>Keeping all three large-table loops in one shared helper (above HotSpot C2's 325-bytecode
   * {@code FreqInlineSize}) prevents C2 from inlining rare {@code n >= 256} SWAR loops into Tier-1
   * {@code byte[]} lookup methods. That keeps those lookup methods below {@code InlineSmallCode},
   * even under {@code -XX:-TieredCompilation}, where {@code InlineSmallCode = 1,000 B}.
   */
  static @Nullable Object lookupAlternatingLarge(
      long[] table,
      int tableStart,
      int tableLength,
      Object[] alternatingKeysAndValues,
      int keyOffset,
      Object target,
      int smearedHash) {
    int n = alternatingKeysAndValues.length >>> 1;
    long broadcastTag = broadcastTag(h2(smearedHash));
    int tableEnd = tableStart + tableLength;
    if (n <= SWAR16_MAX_SIZE) {
      int numGroups = tableLength / STRIDE_16;
      int groupBase = tableStart + fastRange(smearedHash, numGroups) * STRIDE_16;
      while (true) {
        long groupTags = table[groupBase];
        for (long matchMask = matchTags(groupTags, broadcastTag);
            matchMask != 0L;
            matchMask &= matchMask - 1) {
          int lane = firstLane(matchMask);
          int entryIndex = read16BitIndex(table, groupBase, lane);
          int pos = 2 * entryIndex + keyOffset;
          if (target.equals(alternatingKeysAndValues[pos])) {
            return alternatingKeysAndValues[pos ^ 1];
          }
        }
        if (hasEmptyLane(groupTags)) {
          return null;
        }
        groupBase += STRIDE_16;
        if (groupBase == tableEnd) {
          groupBase = tableStart;
        }
      }
    } else if (n <= SWAR24_MAX_SIZE) {
      int numGroups = tableLength / STRIDE_24;
      int groupBase = tableStart + fastRange(smearedHash, numGroups) * STRIDE_24;
      while (true) {
        long groupTags = table[groupBase];
        for (long matchMask = matchTags(groupTags, broadcastTag);
            matchMask != 0L;
            matchMask &= matchMask - 1) {
          int lane = firstLane(matchMask);
          int entryIndex = read24BitIndex(table, groupBase, lane);
          int pos = 2 * entryIndex + keyOffset;
          if (target.equals(alternatingKeysAndValues[pos])) {
            return alternatingKeysAndValues[pos ^ 1];
          }
        }
        if (hasEmptyLane(groupTags)) {
          return null;
        }
        groupBase += STRIDE_24;
        if (groupBase == tableEnd) {
          groupBase = tableStart;
        }
      }
    } else {
      int numGroups = tableLength / STRIDE_32;
      int groupBase = tableStart + fastRange(smearedHash, numGroups) * STRIDE_32;
      while (true) {
        long groupTags = table[groupBase];
        for (long matchMask = matchTags(groupTags, broadcastTag);
            matchMask != 0L;
            matchMask &= matchMask - 1) {
          int lane = firstLane(matchMask);
          int entryIndex = read32BitIndex(table, groupBase, lane);
          int pos = 2 * entryIndex + keyOffset;
          if (target.equals(alternatingKeysAndValues[pos])) {
            return alternatingKeysAndValues[pos ^ 1];
          }
        }
        if (hasEmptyLane(groupTags)) {
          return null;
        }
        groupBase += STRIDE_32;
        if (groupBase == tableEnd) {
          groupBase = tableStart;
        }
      }
    }
  }

  /**
   * Internal control-flow exception thrown when hash-table probe displacement, tag-match count, or
   * contiguous run/chain length exceeds the hash-flooding threshold, triggering fallback to a
   * {@code java.util.HashMap}-backed implementation.
   */
  static final class HashFloodingException extends Exception {}
}
