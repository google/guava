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
import org.jspecify.annotations.Nullable;

/**
 * Shared 64-bit SWAR (SIMD Within A Register) SwissTable sizing, control-word, packed-index,
 * hash-flooding, and alternating key-value probing helpers for immutable hash-based collections.
 *
 * <p>Each 8-slot group occupies {@code stride} consecutive {@code long}s in a backing {@code
 * long[]} table:
 *
 * <ul>
 *   <li>{@code table[base]}: 64-bit control word containing 8 one-byte tags ({@code 0x00} for
 *       empty, {@code 0x80 | h2} for occupied with a 7-bit fingerprint).
 *   <li>{@code table[base + 1 .. base + stride - 1]}: 8 packed entry/element indices, sized by
 *       collection cardinality:
 *       <ul>
 *         <li>Tier 1 ({@code n <= 256}, {@code stride = 2}): 1 word of 8 × 8-bit indices.
 *         <li>Tier 2 ({@code n <= 65,536}, {@code stride = 3}): 2 words of 8 × 16-bit indices.
 *         <li>Tier 3 ({@code n <= 16,777,216}, {@code stride = 4}): branchless split-plane 24-bit
 *             indices (1 word of 8 high bytes in {@code table[base + 1]} + 2 words of 8 low 16-bit
 *             halves in {@code table[base + 2..3]}).
 *         <li>Tier 4 ({@code n > 16,777,216}, {@code stride = 5}): 4 words of 8 × 32-bit indices.
 *       </ul>
 * </ul>
 *
 * <p><strong>HotSpot C2 inlining tiers:</strong> Single-word control-word and index-read/8-bit
 * primitives stay at or below 35 bytecodes ({@code MaxInlineSize}) so HotSpot C2 inlines them
 * unconditionally, including inside {@link RegularImmutableSet} and {@link ImmutableSet.Builder}
 * hot loops (which intentionally stay inline in their declaring classes under {@code FreqInlineSize
 * = 325}). Multi-word writers ({@code write16/24/32BitSlot}), stride-dispatching switches ({@code
 * *ForStride}, {@link #writeSlot}), and shared alternating-KV lookup loops ({@link
 * #lookupAlternating8}, {@link #lookupAlternating16}, {@link #lookupAlternating}) stay below 325
 * bytecodes so they inline cleanly at call sites while preserving {@link RegularImmutableMap#get}'s
 * 125-bytecode bimorphic budget.
 *
 * <p><strong>Canonical parameter ordering:</strong> Offset-aware helpers follow the uniform prefix
 * {@code (long[] table, int tableStart, [int stride,] int numGroups/groupMask/tableLength, ...)}
 * where {@code tableLength} is always the length of the single sub-table ({@code numGroups *
 * stride}, never an end index) and every hash parameter is already smeared by the caller ({@link
 * Hashing#smear}).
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

  static final int TIER1_MAX_SIZE = 256;
  static final int TIER2_MAX_SIZE = 65_536;
  private static final int TIER3_MAX_SIZE = 16_777_216;

  @VisibleForTesting static final int STRIDE_8 = 2;
  static final int STRIDE_16 = 3;
  @VisibleForTesting static final int STRIDE_24 = 4;
  static final int STRIDE_32 = 5;

  /**
   * Maximum power-of-two group count representable in a single {@code long[]} table across all
   * strides (at {@link #STRIDE_32}, {@code MAX_NUM_GROUPS * 5 = 1,342,177,280 <=
   * Integer.MAX_VALUE}).
   */
  static final int MAX_NUM_GROUPS = 1 << 28;

  /**
   * Exclusive upper bound on non-equal tag-matching {@link Object#equals} comparisons per insertion
   * ({@code ++tagMatches >= MAX_TAG_MATCHES}) before declaring hash flooding. Caps identical-hash
   * clusters (which share both group index and H2 tag) at 12 entries (triggering fallback on the
   * 13th distinct colliding entry while allowing duplicates of the 12th entry to match cleanly)
   * with negligible random false-positive probability ({@code P(Bin(200, 1/128) >= 12) < 5e-7}).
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

  private static final int MAX_POWER_OF_TWO = 1 << 30;
  private static final int MIN_MAX_GROUP_PROBES = 8;
  private static final int MAX_GROUP_PROBES_MULTIPLIER = 4;

  private static final int BYTE_MASK = 0xFF;
  private static final int SHORT_MASK = 0xFFFF;
  private static final long BYTE_MASK_LONG = 0xFFL;
  private static final long SHORT_MASK_LONG = 0xFFFFL;
  private static final long INT_MASK_LONG = 0xFFFF_FFFFL;

  // -------------------------------------------------------------------------
  // Sizing, stride, group-mask, and probe-limit helpers
  // -------------------------------------------------------------------------

  /** Returns the smallest power of two {@code >= max(1, minValue)}. */
  static int nextPowerOfTwo(int minValue) {
    if (minValue <= 1) {
      return 1;
    }
    checkArgument(minValue <= MAX_POWER_OF_TWO, "collection too large");
    return Integer.highestOneBit(minValue - 1) << 1;
  }

  /**
   * Returns the smallest power-of-two count of 8-slot groups ({@code >= 1}) that holds {@code size}
   * items with at most {@code maxPerGroup} items per group ({@code maxPerGroup / 8} max load
   * factor, where {@code maxPerGroup} must be in {@code 1..7} so at least one empty lane always
   * exists).
   *
   * @throws IllegalArgumentException if {@code maxPerGroup} is not in {@code 1..7} or the required
   *     group count exceeds {@link #MAX_NUM_GROUPS}
   */
  static int chooseNumGroups(int size, int maxPerGroup) {
    checkArgument(maxPerGroup > 0 && maxPerGroup < 8, "maxPerGroup must be in 1..7");
    if (size <= maxPerGroup) {
      return 1;
    }
    long minGroups = ((long) size - 1L) / maxPerGroup + 1L;
    checkArgument(minGroups <= MAX_NUM_GROUPS, "collection too large");
    return nextPowerOfTwo((int) minGroups);
  }

  /**
   * Returns the maximum number of consecutive full 8-slot groups allowed along triangular probing
   * ({@code max(8, 4 * log2(numGroups))}) before declaring probable hash flooding.
   *
   * <p>All probe-limit APIs in this class ({@link #insertAlternating} and {@link
   * #hasLongFullGroupChain}) interpret {@code maxProbes} uniformly as this full-group count:
   * insertion aborts when {@code ++probeStep >= maxProbes} and chain detection triggers when {@code
   * maxProbes} consecutive groups along triangular probing are full.
   */
  static int maxGroupProbes(int numGroups) {
    return Math.max(
        MIN_MAX_GROUP_PROBES,
        MAX_GROUP_PROBES_MULTIPLIER * (31 - Integer.numberOfLeadingZeros(numGroups)));
  }

  /**
   * Returns {@code true} if {@code step} has reached {@link #maxGroupProbes} for {@code groupMask +
   * 1} groups, fast-pathing below {@link #MIN_MAX_GROUP_PROBES} to avoid bit-scan work in hot
   * loops.
   */
  static boolean exceededProbeLimit(int step, int groupMask) {
    return step >= MIN_MAX_GROUP_PROBES && step >= maxGroupProbes(groupMask + 1);
  }

  /**
   * Returns {@code true} if a valid table with power-of-two {@code numGroups} groups (at least one
   * empty lane) can contain a triangular chain of {@link #maxGroupProbes} consecutive full groups.
   *
   * <p>For power-of-two {@code numGroups <= 16}, {@code maxGroupProbes(numGroups) >= numGroups}, so
   * triangular probing visits every group and hits an empty lane before reaching {@code
   * maxGroupProbes}.
   */
  static boolean canHaveLongFullGroupChain(int numGroups) {
    return numGroups > 16;
  }

  // -------------------------------------------------------------------------
  // Single-word control-word & index primitives (<= 35 bytecodes for C2 MaxInlineSize)
  // and stride-dispatch / multi-word slot helpers (<= 325 bytecodes for C2 FreqInlineSize)
  // -------------------------------------------------------------------------

  /**
   * Computes the 8-bit control tag ({@code 0x80..0xFF}) from the top 7 bits of {@code smearedHash}.
   *
   * <p>The top 7 bits are independent of the low bits that select the initial group ({@code
   * smearedHash & groupMask}) for all tables up to {@code 1 << 25} groups (over 200M entries), and
   * bit 7 is always set so every occupied lane is distinct from an empty lane ({@code 0x00}).
   */
  static int h2(int smearedHash) {
    return (smearedHash >>> 25) | 0x80;
  }

  /** Replicates a single control byte {@code h2} across all 8 byte lanes of a {@code long}. */
  static long broadcastTag(int h2) {
    return h2 * REPEAT_ONE;
  }

  /** Broadcasts {@link #h2(int)} across all 8 byte lanes of a {@code long}. */
  static long broadcastH2(int smearedHash) {
    return broadcastTag(h2(smearedHash));
  }

  /**
   * Returns a bitmask with bit 7 ({@code 0x80}) set in every byte lane of {@code ctrl} whose tag
   * matches the byte replicated in {@code broadcastH2}, and all other bits cleared.
   *
   * <p>Applies Mycroft's zero-byte detector to {@code diff = ctrl ^ broadcastH2}: for an isolated
   * byte {@code b}, {@code ((b - 1) & ~b & 0x80) != 0} if and only if {@code b == 0}.
   *
   * <p><strong>Cross-lane borrow safety:</strong> Because every lane in {@code broadcastH2} has bit
   * 7 set ({@code 0x80..0xFF}):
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
  static long matchTags(long ctrl, long broadcastH2) {
    long diff = ctrl ^ broadcastH2;
    return (diff - REPEAT_ONE) & ~diff & HIGH_BITS;
  }

  /**
   * Returns a bitmask with bit 7 set in every empty ({@code 0x00}) byte lane of {@code ctrl}, and
   * all other bits cleared. Relies on occupied lanes always having bit 7 set ({@code 0x80..0xFF}).
   */
  static long emptyLanes(long ctrl) {
    return ~ctrl & HIGH_BITS;
  }

  /** Returns {@code true} if {@code ctrl} contains at least one empty ({@code 0x00}) lane. */
  static boolean hasEmptyLane(long ctrl) {
    return emptyLanes(ctrl) != 0L;
  }

  /**
   * Returns the lane index ({@code 0..7}) of the lowest set bit in a non-zero lane mask returned by
   * {@link #matchTags} or {@link #emptyLanes}.
   *
   * <p>Lane {@code i}'s marker bit is at bit position {@code 8 * i + 7}, so dividing {@link
   * Long#numberOfTrailingZeros} by 8 ({@code >>> 3}) yields {@code i}.
   */
  static int firstLane(long mask) {
    return Long.numberOfTrailingZeros(mask) >>> 3;
  }

  /** Returns the group stride in {@code long}s ({@code 2..5}) required for {@code size} items. */
  static int strideForSize(int size) {
    if (size <= TIER1_MAX_SIZE) {
      return STRIDE_8;
    } else if (size <= TIER2_MAX_SIZE) {
      return STRIDE_16;
    } else if (size <= TIER3_MAX_SIZE) {
      return STRIDE_24;
    } else {
      return STRIDE_32;
    }
  }

  /**
   * Returns the maximum number of elements representable by packed indices at {@code stride}
   * ({@code 2..5}).
   */
  static int maxSizeForStride(int stride) {
    switch (stride) {
      case STRIDE_8:
        return TIER1_MAX_SIZE;
      case STRIDE_16:
        return TIER2_MAX_SIZE;
      case STRIDE_24:
        return TIER3_MAX_SIZE;
      case STRIDE_32:
        return Integer.MAX_VALUE;
      default:
        throw new AssertionError(stride);
    }
  }

  /**
   * Recovers {@code numGroups - 1} from {@code tableLength = stride * numGroups} for an odd stride
   * ({@link #STRIDE_16} = 3 or {@link #STRIDE_32} = 5) and power-of-two {@code numGroups}.
   *
   * <p>Because {@code stride} is odd and {@code numGroups = 2^k}, the lowest set bit of {@code
   * tableLength} is {@code 2^k = numGroups} ({@code tableLength & -tableLength}).
   */
  @VisibleForTesting
  static int oddStrideGroupMask(int tableLength) {
    return (tableLength & -tableLength) - 1;
  }

  /**
   * Recovers {@code numGroups - 1} from {@code tableLength = stride * numGroups} for power-of-two
   * {@code numGroups} and any valid stride ({@code 2..5}) without storing a mask field or dividing.
   */
  static int groupMaskForStride(int tableLength, int stride) {
    switch (stride) {
      case STRIDE_8:
        return (tableLength >>> 1) - 1;
      case STRIDE_24:
        return (tableLength >>> 2) - 1;
      case STRIDE_16:
      case STRIDE_32:
        return oddStrideGroupMask(tableLength);
      default:
        throw new AssertionError(stride);
    }
  }

  /** Reads an unsigned 8-bit index ({@code 0..255}) from a packed Tier-1 index word. */
  static int read8BitIndex(long word, int lane) {
    return (int) (word >>> (lane << 3)) & BYTE_MASK;
  }

  /**
   * Reads an unsigned 16-bit index ({@code 0..65,535}) for {@code lane} ({@code 0..7}) from a group
   * starting at {@code base}. Lanes {@code 0..3} live in {@code table[base + 1]} and lanes {@code
   * 4..7} live in {@code table[base + 2]}.
   */
  @VisibleForTesting
  static int read16BitIndex(long[] table, int base, int lane) {
    return (int) (table[base + 1 + (lane >>> 2)] >>> ((lane & 3) << 4)) & SHORT_MASK;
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
    return (int) (table[base + 1 + (lane >>> 1)] >>> ((lane & 1) << 5));
  }

  /** Reads a packed index for {@code stride} ({@code 2..5}) at {@code lane} ({@code 0..7}). */
  static int readIndexForStride(long[] table, int base, int stride, int lane) {
    switch (stride) {
      case STRIDE_8:
        return read8BitIndex(table[base + 1], lane);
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
   * Writes the 8-bit control tag {@code h2} and 8-bit {@code index} (caller guarantees {@code
   * 0..255}) into an empty {@code lane} of a Tier-1 ({@link #STRIDE_8}) group at {@code base}.
   */
  static void write8BitSlot(long[] table, int base, long ctrl, int h2, int lane, int index) {
    int byteShift = lane << 3;
    table[base] = ctrl | (((long) h2) << byteShift);
    table[base + 1] |= ((long) index) << byteShift;
  }

  /**
   * Writes the 8-bit control tag {@code h2} and unsigned 16-bit {@code index} ({@code 0..65,535})
   * into an empty {@code lane} of a Tier-2 ({@link #STRIDE_16}) group at {@code base}.
   */
  @VisibleForTesting
  static void write16BitSlot(long[] table, int base, long ctrl, int h2, int lane, int index) {
    table[base] = ctrl | (((long) h2) << (lane << 3));
    table[base + 1 + (lane >>> 2)] |= (index & SHORT_MASK_LONG) << ((lane & 3) << 4);
  }

  /**
   * Writes the 8-bit control tag {@code h2} and split-plane 24-bit {@code index} ({@code
   * 0..16,777,215}) into an empty {@code lane} of a Tier-3 ({@link #STRIDE_24}) group at {@code
   * base}.
   */
  @VisibleForTesting
  static void write24BitSlot(long[] table, int base, long ctrl, int h2, int lane, int index) {
    int byteShift = lane << 3;
    table[base] = ctrl | (((long) h2) << byteShift);
    table[base + 1] |= ((index >>> 16) & BYTE_MASK_LONG) << byteShift;
    table[base + 2 + (lane >>> 2)] |= (index & SHORT_MASK_LONG) << ((lane & 3) << 4);
  }

  /**
   * Writes the 8-bit control tag {@code h2} and 32-bit {@code index} into an empty {@code lane} of
   * a Tier-4 ({@link #STRIDE_32}) group at {@code base}.
   */
  @VisibleForTesting
  static void write32BitSlot(long[] table, int base, long ctrl, int h2, int lane, int index) {
    table[base] = ctrl | (((long) h2) << (lane << 3));
    table[base + 1 + (lane >>> 1)] |= (index & INT_MASK_LONG) << ((lane & 1) << 5);
  }

  /**
   * Writes both the 8-bit control tag {@code h2} and the packed {@code index} into an empty {@code
   * lane} ({@code 0..7}) of a group at {@code base} with the given {@code stride} ({@code 2..5}).
   */
  static void writeSlot(
      long[] table, int base, int stride, long ctrl, int h2, int lane, int index) {
    switch (stride) {
      case STRIDE_8:
        write8BitSlot(table, base, ctrl, h2, lane, index);
        break;
      case STRIDE_16:
        write16BitSlot(table, base, ctrl, h2, lane, index);
        break;
      case STRIDE_24:
        write24BitSlot(table, base, ctrl, h2, lane, index);
        break;
      case STRIDE_32:
        write32BitSlot(table, base, ctrl, h2, lane, index);
        break;
      default:
        throw new AssertionError(stride);
    }
  }

  // -------------------------------------------------------------------------
  // Hash-flooding detection
  // -------------------------------------------------------------------------

  /**
   * Returns {@code true} if {@code table} contains any starting group from which {@code maxProbes}
   * consecutive groups along triangular probing ({@code g, g+1, g+3, g+6, ...}) are all full.
   *
   * <p>Catches hash distributions crafted to fill groups independently while creating an
   * adversarially long lookup chain along triangular probing.
   */
  static boolean hasLongFullGroupChain(long[] table, int stride, int numGroups, int maxProbes) {
    return hasLongFullGroupChain(table, /* tableStart= */ 0, stride, numGroups, maxProbes);
  }

  /**
   * Returns {@code true} if the sub-table {@code table[tableStart .. tableStart + numGroups *
   * stride)} contains any starting group from which {@code maxProbes} consecutive groups along
   * triangular probing ({@code g, g+1, g+3, g+6, ...}) are all full.
   *
   * <p>Catches hash distributions crafted to fill groups independently while creating an
   * adversarially long lookup chain along triangular probing.
   */
  static boolean hasLongFullGroupChain(
      long[] table, int tableStart, int stride, int numGroups, int maxProbes) {
    int groupMask = numGroups - 1;
    outer:
    for (int g = 0; g < numGroups; g++) {
      if (hasEmptyLane(table[tableStart + g * stride])) {
        continue;
      }
      int cur = g;
      for (int step = 1; step < maxProbes; step++) {
        cur = (cur + step) & groupMask;
        if (hasEmptyLane(table[tableStart + cur * stride])) {
          continue outer;
        }
      }
      return true;
    }
    return false;
  }

  // -------------------------------------------------------------------------
  // Alternating key-value ([k0, v0, k1, v1, ...]) insertion and lookup helpers
  // -------------------------------------------------------------------------

  /**
   * Inserts {@code entryIndex} for {@code target} (with pre-smeared {@code smearedHash}) into the
   * SWAR sub-table {@code table[tableStart .. tableStart + (groupMask + 1) * stride)} backed by
   * alternating key-value array {@code akv} ({@code keyOffset = 0} for keys at even indices, {@code
   * 1} for values at odd indices).
   *
   * <p>{@code target} is decoupled from {@code entryIndex} so callers that compact {@code akv}
   * during deduplication (such as {@link ImmutableMap.Builder#buildKeepingLast}) can probe an
   * uncompacted key while writing the compacted index.
   *
   * <p>Callers must check for {@link #FLOODED} before treating non-{@link #INSERTED} return values
   * as existing entry indices:
   *
   * <ul>
   *   <li>{@link #INSERTED} ({@code -1}): inserted {@code entryIndex} into an empty lane.
   *   <li>{@link #FLOODED} ({@code -2}): reached {@code maxProbes} full groups or {@link
   *       #MAX_TAG_MATCHES} non-equal tag matches.
   *   <li>{@code >= 0}: an equal entry already exists at the returned entry index.
   * </ul>
   */
  static int insertAlternating(
      long[] table,
      int tableStart,
      int stride,
      int groupMask,
      Object[] akv,
      int keyOffset,
      Object target,
      int smearedHash,
      int entryIndex,
      int maxProbes) {
    int h2 = h2(smearedHash);
    long broadcastTag = broadcastTag(h2);
    int groupIndex = smearedHash & groupMask;
    int probeStep = 0;
    int tagMatches = 0;
    while (true) {
      int groupBase = tableStart + groupIndex * stride;
      long groupTags = table[groupBase];
      for (long matchMask = matchTags(groupTags, broadcastTag);
          matchMask != 0L;
          matchMask &= matchMask - 1) {
        int lane = firstLane(matchMask);
        int existingEntryIndex = readIndexForStride(table, groupBase, stride, lane);
        int existingPos = (existingEntryIndex << 1) + keyOffset;
        if (target.equals(akv[existingPos])) {
          return existingEntryIndex;
        }
        if (++tagMatches >= MAX_TAG_MATCHES) {
          return FLOODED;
        }
      }
      long emptyMask = emptyLanes(groupTags);
      if (emptyMask != 0L) {
        int emptyLane = firstLane(emptyMask);
        writeSlot(table, groupBase, stride, groupTags, h2, emptyLane, entryIndex);
        return INSERTED;
      }
      if (++probeStep >= maxProbes) {
        return FLOODED;
      }
      groupIndex = (groupIndex + probeStep) & groupMask;
    }
  }

  /**
   * Probes a Tier-1 ({@link #STRIDE_8}) alternating-KV sub-table {@code table[tableStart ..
   * tableStart + tableLength)} for {@code target} (with pre-smeared {@code smearedHash}) at {@code
   * keyOffset} ({@code 0} or {@code 1}), returning the paired element {@code akv[pos ^ 1]} or
   * {@code null}.
   *
   * <p><strong>Caller preconditions:</strong> {@code tableLength} is {@code numGroups * STRIDE_8}
   * for a power-of-two {@code numGroups} sized via {@link #chooseNumGroups} with at least one empty
   * lane in the sub-table (guaranteeing termination), and {@link #hasLongFullGroupChain} was
   * enforced at build time whenever {@link #canHaveLongFullGroupChain} holds (bounding miss probe
   * length). Kept below 325 bytecodes ({@code FreqInlineSize}) for HotSpot C2 inlining.
   */
  static @Nullable Object lookupAlternating8(
      long[] table,
      int tableStart,
      int tableLength,
      Object[] akv,
      int keyOffset,
      Object target,
      int smearedHash) {
    long broadcastTag = broadcastH2(smearedHash);
    int groupMask = (tableLength >>> 1) - 1;
    int groupIndex = smearedHash & groupMask;
    int probeStep = 0;
    while (true) {
      int groupBase = tableStart + (groupIndex << 1);
      long groupTags = table[groupBase];
      long matchMask = matchTags(groupTags, broadcastTag);
      if (matchMask != 0L) {
        long indices = table[groupBase + 1];
        do {
          int lane = firstLane(matchMask);
          int entryIndex = read8BitIndex(indices, lane);
          int pos = (entryIndex << 1) + keyOffset;
          if (target.equals(akv[pos])) {
            return akv[pos ^ 1];
          }
          matchMask &= matchMask - 1;
        } while (matchMask != 0L);
      }
      if (hasEmptyLane(groupTags)) {
        return null;
      }
      probeStep++;
      groupIndex = (groupIndex + probeStep) & groupMask;
    }
  }

  /**
   * Probes a Tier-2 ({@link #STRIDE_16}) alternating-KV sub-table {@code table[tableStart ..
   * tableStart + tableLength)} for {@code target} (with pre-smeared {@code smearedHash}) at {@code
   * keyOffset} ({@code 0} or {@code 1}), returning the paired element {@code akv[pos ^ 1]} or
   * {@code null}.
   *
   * <p><strong>Caller preconditions:</strong> {@code tableLength} is {@code numGroups * STRIDE_16}
   * for a power-of-two {@code numGroups} with at least one empty lane (guaranteeing termination),
   * and {@link #hasLongFullGroupChain} was enforced at build time whenever {@link
   * #canHaveLongFullGroupChain} holds. Kept below 325 bytecodes ({@code FreqInlineSize}) for
   * HotSpot C2 inlining.
   */
  static @Nullable Object lookupAlternating16(
      long[] table,
      int tableStart,
      int tableLength,
      Object[] akv,
      int keyOffset,
      Object target,
      int smearedHash) {
    long broadcastTag = broadcastH2(smearedHash);
    int groupMask = oddStrideGroupMask(tableLength);
    int groupIndex = smearedHash & groupMask;
    int probeStep = 0;
    while (true) {
      int groupBase = tableStart + groupIndex * STRIDE_16;
      long groupTags = table[groupBase];
      for (long matchMask = matchTags(groupTags, broadcastTag);
          matchMask != 0L;
          matchMask &= matchMask - 1) {
        int lane = firstLane(matchMask);
        int entryIndex = read16BitIndex(table, groupBase, lane);
        int pos = (entryIndex << 1) + keyOffset;
        if (target.equals(akv[pos])) {
          return akv[pos ^ 1];
        }
      }
      if (hasEmptyLane(groupTags)) {
        return null;
      }
      probeStep++;
      groupIndex = (groupIndex + probeStep) & groupMask;
    }
  }

  /**
   * Probes an alternating-KV sub-table {@code table[tableStart .. tableStart + tableLength)} with
   * explicit {@code stride} ({@code 2..5}) for {@code target} (with pre-smeared {@code
   * smearedHash}) at {@code keyOffset} ({@code 0} or {@code 1}), returning the paired element
   * {@code akv[pos ^ 1]} or {@code null}.
   *
   * <p>{@code stride} is accepted explicitly rather than inferred from {@code akv.length} because
   * callers choose different stride tiers (for example, {@link RegularImmutableMap} uses {@link
   * #STRIDE_32} for {@code n > 65,536} while {@link RegularImmutableBiMap} uses {@link #STRIDE_24}
   * up to {@code 16,777,216}).
   *
   * <p><strong>Caller preconditions:</strong> {@code tableLength} is {@code numGroups * stride} for
   * a power-of-two {@code numGroups} with at least one empty lane (guaranteeing termination), and
   * {@link #hasLongFullGroupChain} was enforced at build time whenever {@link
   * #canHaveLongFullGroupChain} holds. Kept below 325 bytecodes ({@code FreqInlineSize}) for
   * HotSpot C2 inlining.
   */
  static @Nullable Object lookupAlternating(
      long[] table,
      int tableStart,
      int stride,
      int tableLength,
      Object[] akv,
      int keyOffset,
      Object target,
      int smearedHash) {
    long broadcastTag = broadcastH2(smearedHash);
    int groupMask = groupMaskForStride(tableLength, stride);
    int groupIndex = smearedHash & groupMask;
    int probeStep = 0;
    while (true) {
      int groupBase = tableStart + groupIndex * stride;
      long groupTags = table[groupBase];
      for (long matchMask = matchTags(groupTags, broadcastTag);
          matchMask != 0L;
          matchMask &= matchMask - 1) {
        int lane = firstLane(matchMask);
        int entryIndex = readIndexForStride(table, groupBase, stride, lane);
        int pos = (entryIndex << 1) + keyOffset;
        if (target.equals(akv[pos])) {
          return akv[pos ^ 1];
        }
      }
      if (hasEmptyLane(groupTags)) {
        return null;
      }
      probeStep++;
      groupIndex = (groupIndex + probeStep) & groupMask;
    }
  }
}
