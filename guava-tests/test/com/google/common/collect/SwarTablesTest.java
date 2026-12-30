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

import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtIncompatible;
import org.junit.Test;

/** Unit tests for {@link SwarTables}. */
@GwtIncompatible
public class SwarTablesTest {
  private static final long ALL_HIGH_BITS = 0x8080_8080_8080_8080L;

  @Test
  public void testH2() {
    assertThat(SwarTables.h2(0)).isEqualTo(0x80);
    assertThat(SwarTables.h2(-1)).isEqualTo(0xFF);
    assertThat(SwarTables.h2(Integer.MIN_VALUE)).isEqualTo(0x80);
    assertThat(SwarTables.h2(Integer.MAX_VALUE)).isEqualTo(0xFF);
    assertThat(SwarTables.h2(0xFFFF_FF80)).isEqualTo(0x80);
    assertThat(SwarTables.h2(0x0000_0001)).isEqualTo(0x81);
    assertThat(SwarTables.h2(0x0000_007F)).isEqualTo(0xFF);

    for (int low7 = 0; low7 < 128; low7++) {
      int hash = 0x1234_5600 | low7;
      int tag = SwarTables.h2(hash);
      assertWithMessage("low7=%s", low7).that(tag).isEqualTo(0x80 | low7);
      assertWithMessage("low7=%s", low7).that(tag & 0x80).isEqualTo(0x80);
      assertWithMessage("low7=%s", low7).that(tag & ~0xFF).isEqualTo(0);
    }
  }

  @Test
  public void testBroadcastTag() {
    assertThat(SwarTables.broadcastTag(0x80)).isEqualTo(0x8080_8080_8080_8080L);
    assertThat(SwarTables.broadcastTag(0x81)).isEqualTo(0x8181_8181_8181_8181L);
    assertThat(SwarTables.broadcastTag(0xAB)).isEqualTo(0xABAB_ABAB_ABAB_ABABL);
    assertThat(SwarTables.broadcastTag(0xFF)).isEqualTo(0xFFFF_FFFF_FFFF_FFFFL);

    assertThat(SwarTables.broadcastTag(SwarTables.h2(0))).isEqualTo(0x8080_8080_8080_8080L);
    assertThat(SwarTables.broadcastTag(SwarTables.h2(-1))).isEqualTo(0xFFFF_FFFF_FFFF_FFFFL);
    assertThat(SwarTables.broadcastTag(SwarTables.h2(0x40))).isEqualTo(0xC0C0_C0C0_C0C0_C0C0L);
  }

  @Test
  public void testMatchTags_singleAndMultipleLanes() {
    long broadcast = SwarTables.broadcastTag(0xA5);

    // Empty control word never matches any occupied tag.
    for (int tag = 0x80; tag <= 0xFF; tag++) {
      assertWithMessage("tag=0x%s", Integer.toHexString(tag))
          .that(SwarTables.matchTags(0L, SwarTables.broadcastTag(tag)))
          .isEqualTo(0L);
    }

    // Single matching lane across all 8 positions.
    for (int lane = 0; lane < 8; lane++) {
      long ctrl = 0xA5L << (lane << 3);
      long mask = SwarTables.matchTags(ctrl, broadcast);
      assertWithMessage("lane=%s", lane).that(mask).isEqualTo(0x80L << (lane << 3));
      assertWithMessage("lane=%s", lane).that(SwarTables.firstLane(mask)).isEqualTo(lane);
    }

    // Multiple matching lanes in one control word.
    long multiCtrl =
        0xA5L
            | (0x90L << 8)
            | (0xA5L << 16)
            | (0x00L << 24)
            | (0xFFL << 32)
            | (0xA5L << 40)
            | (0x80L << 48)
            | (0xA5L << 56);
    long mask = SwarTables.matchTags(multiCtrl, broadcast);
    int[] expectedLanes = {0, 2, 5, 7};
    int count = 0;
    for (; mask != 0L; mask &= mask - 1) {
      assertThat(SwarTables.firstLane(mask)).isEqualTo(expectedLanes[count++]);
    }
    assertThat(count).isEqualTo(expectedLanes.length);

    // All 8 lanes matching (exercises cascading borrows across all lanes).
    assertThat(SwarTables.matchTags(broadcast, broadcast)).isEqualTo(ALL_HIGH_BITS);
  }

  @Test
  public void testMatchTags_borrowSafetyOnEmptyLanes() {
    int[] tags = {0x80, 0x81, 0xA5, 0xFE, 0xFF};
    for (int tag : tags) {
      long broadcast = SwarTables.broadcastTag(tag);
      for (int lane = 0; lane < 7; lane++) {
        // Matching lane directly below an empty (0x00) lane must not cause a false match in the
        // empty lane via Mycroft subtraction borrow.
        long ctrl = ((long) tag) << (lane << 3);
        long mask = SwarTables.matchTags(ctrl, broadcast);
        assertWithMessage("tag=0x%s lane=%s", Integer.toHexString(tag), lane)
            .that(mask)
            .isEqualTo(0x80L << (lane << 3));

        // Even with all lower lanes matching and the lane above empty, no empty lane matches.
        long lowerAllMatch = 0L;
        for (int k = 0; k <= lane; k++) {
          lowerAllMatch |= ((long) tag) << (k << 3);
        }
        long expectedMask = 0L;
        for (int k = 0; k <= lane; k++) {
          expectedMask |= 0x80L << (k << 3);
        }
        assertWithMessage("cascading tag=0x%s lane=%s", Integer.toHexString(tag), lane)
            .that(SwarTables.matchTags(lowerAllMatch, broadcast))
            .isEqualTo(expectedMask);
      }

      // A true match in lane k+1 immediately above a matching lane k (incoming borrow -> 0xFE)
      // must never be missed.
      for (int lane = 0; lane < 7; lane++) {
        long ctrl = (((long) tag) << (lane << 3)) | (((long) tag) << ((lane + 1) << 3));
        long mask = SwarTables.matchTags(ctrl, broadcast);
        assertWithMessage("adjacent tag=0x%s lane=%s", Integer.toHexString(tag), lane)
            .that(mask & (0x80L << (lane << 3)))
            .isNotEqualTo(0L);
        assertWithMessage("adjacent tag=0x%s lane=%s+1", Integer.toHexString(tag), lane)
            .that(mask & (0x80L << ((lane + 1) << 3)))
            .isNotEqualTo(0L);
      }
    }
  }

  @Test
  public void testMatchTags_exhaustiveBorrowSafetyAdjacentPrevByte() {
    for (int lane = 1; lane < 8; lane++) {
      long laneBit = 0x80L << (lane << 3);
      long prevBit = 0x80L << ((lane - 1) << 3);
      for (int h2 = 0x80; h2 <= 0xFF; h2++) {
        long broadcast = SwarTables.broadcastTag(h2);
        long occupiedLane = ((long) h2) << (lane << 3);
        assertWithMessage("occupied lane=%s prevByte=0 h2=%s", lane, h2)
            .that(SwarTables.matchTags(occupiedLane, broadcast))
            .isEqualTo(laneBit);
        for (int prevByte = 0x80; prevByte <= 0xFF; prevByte++) {
          long prevOnly = ((long) prevByte) << ((lane - 1) << 3);
          long expectedPrev = (prevByte == h2) ? prevBit : 0L;
          assertWithMessage("empty lane=%s prevByte=%s h2=%s", lane, prevByte, h2)
              .that(SwarTables.matchTags(prevOnly, broadcast))
              .isEqualTo(expectedPrev);
          assertWithMessage("occupied lane=%s prevByte=%s h2=%s", lane, prevByte, h2)
              .that(SwarTables.matchTags(prevOnly | occupiedLane, broadcast))
              .isEqualTo(expectedPrev | laneBit);
        }
      }
    }
  }

  @Test
  public void testEmptyLanesAndHasEmptyLane() {
    assertThat(SwarTables.emptyLanes(0L)).isEqualTo(ALL_HIGH_BITS);
    assertThat(SwarTables.hasEmptyLane(0L)).isTrue();
    assertThat(SwarTables.firstLane(SwarTables.emptyLanes(0L))).isEqualTo(0);

    assertThat(SwarTables.emptyLanes(ALL_HIGH_BITS)).isEqualTo(0L);
    assertThat(SwarTables.hasEmptyLane(ALL_HIGH_BITS)).isFalse();
    assertThat(SwarTables.emptyLanes(-1L)).isEqualTo(0L);
    assertThat(SwarTables.hasEmptyLane(-1L)).isFalse();

    // Single empty lane at every position 0..7.
    for (int lane = 0; lane < 8; lane++) {
      long fullExceptLane = 0xA5A5_A5A5_A5A5_A5A5L & ~(0xFFL << (lane << 3));
      long empty = SwarTables.emptyLanes(fullExceptLane);
      assertWithMessage("lane=%s", lane).that(empty).isEqualTo(0x80L << (lane << 3));
      assertWithMessage("lane=%s", lane).that(SwarTables.hasEmptyLane(fullExceptLane)).isTrue();
      assertWithMessage("lane=%s", lane).that(SwarTables.firstLane(empty)).isEqualTo(lane);
    }
  }

  @Test
  public void testStrideForSize() {
    assertThat(SwarTables.strideForSize(0)).isEqualTo(SwarTables.STRIDE_16);
    assertThat(SwarTables.strideForSize(1)).isEqualTo(SwarTables.STRIDE_16);
    assertThat(SwarTables.strideForSize(8)).isEqualTo(SwarTables.STRIDE_16);
    assertThat(SwarTables.strideForSize(9)).isEqualTo(SwarTables.STRIDE_16);
    assertThat(SwarTables.strideForSize(255)).isEqualTo(SwarTables.STRIDE_16);
    assertThat(SwarTables.strideForSize(256)).isEqualTo(SwarTables.STRIDE_16);
    assertThat(SwarTables.strideForSize(257)).isEqualTo(SwarTables.STRIDE_16);
    assertThat(SwarTables.strideForSize(65_535)).isEqualTo(SwarTables.STRIDE_16);
    assertThat(SwarTables.strideForSize(65_536)).isEqualTo(SwarTables.STRIDE_16);
    assertThat(SwarTables.strideForSize(65_537)).isEqualTo(SwarTables.STRIDE_24);
    assertThat(SwarTables.strideForSize(16_777_215)).isEqualTo(SwarTables.STRIDE_24);
    assertThat(SwarTables.strideForSize(16_777_216)).isEqualTo(SwarTables.STRIDE_24);
    assertThat(SwarTables.strideForSize(16_777_217)).isEqualTo(SwarTables.STRIDE_32);
    assertThat(SwarTables.strideForSize(Integer.MAX_VALUE)).isEqualTo(SwarTables.STRIDE_32);
  }

  @Test
  public void testMaxItems() {
    assertThat(SwarTables.maxItems(1, SwarTables.STRIDE_16)).isEqualTo(5);
    assertThat(SwarTables.maxItems(2, SwarTables.STRIDE_16)).isEqualTo(11);
    assertThat(SwarTables.maxItems(47, SwarTables.STRIDE_16)).isEqualTo(258);
    assertThat(SwarTables.maxItems(12_000, SwarTables.STRIDE_16)).isEqualTo(65_536);
    assertThat(SwarTables.maxItems(SwarTables.MAX_NUM_GROUPS, SwarTables.STRIDE_16))
        .isEqualTo(SwarTables.SWAR16_MAX_SIZE);

    assertThat(SwarTables.maxItems(10_923, SwarTables.STRIDE_24)).isEqualTo(65_538);
    assertThat(SwarTables.maxItems(3_000_000, SwarTables.STRIDE_24)).isEqualTo(16_777_216);
    assertThat(SwarTables.maxItems(SwarTables.MAX_NUM_GROUPS, SwarTables.STRIDE_24))
        .isEqualTo(SwarTables.SWAR24_MAX_SIZE);

    assertThat(SwarTables.maxItems(2_796_203, SwarTables.STRIDE_32)).isEqualTo(16_777_218);
    assertThat(SwarTables.maxItems(SwarTables.MAX_NUM_GROUPS, SwarTables.STRIDE_32))
        .isEqualTo(SwarTables.MAX_ITEMS_75_PERCENT);
  }

  @Test
  public void testMaxItems_invalidGroupCountThrows() {
    assertThrows(
        IllegalArgumentException.class, () -> SwarTables.maxItems(-1, SwarTables.STRIDE_16));
    assertThrows(
        IllegalArgumentException.class, () -> SwarTables.maxItems(0, SwarTables.STRIDE_16));
    assertThrows(
        IllegalArgumentException.class,
        () -> SwarTables.maxItems(SwarTables.MAX_NUM_GROUPS + 1, SwarTables.STRIDE_32));
  }

  @Test
  public void testReachedProbeLimit() {
    assertThat(SwarTables.reachedProbeLimit(7, 100)).isFalse();
    assertThat(SwarTables.reachedProbeLimit(8, 1)).isTrue();
    assertThat(SwarTables.reachedProbeLimit(27, 128)).isFalse();
    assertThat(SwarTables.reachedProbeLimit(28, 128)).isTrue();
  }

  @Test
  public void testInvalidStrideThrowsAssertionError() {
    long[] table = new long[8];
    int[] invalidStrides = {-1, 0, 1, 2, 6};
    for (int badStride : invalidStrides) {
      assertThrows(AssertionError.class, () -> SwarTables.maxItems(1, badStride));
      assertThrows(AssertionError.class, () -> SwarTables.numGroupsForStride(16, badStride));
      assertThrows(
          AssertionError.class, () -> SwarTables.readIndexForStride(table, 0, badStride, 0));
      assertThrows(
          AssertionError.class, () -> SwarTables.writeSlot(table, 0, badStride, 0L, 0x80, 0, 1));
    }
  }

  @Test
  public void testNumGroupsForStride() {
    int[] groupCounts = {1, 2, 3, 5, 16, 19, 30, 55, 64, 728, 1024, 1 << 20, 1 << 28};
    int[] strides = {SwarTables.STRIDE_16, SwarTables.STRIDE_24, SwarTables.STRIDE_32};
    for (int numGroups : groupCounts) {
      for (int stride : strides) {
        int tableLength = numGroups * stride;
        assertWithMessage("numGroups=%s stride=%s", numGroups, stride)
            .that(SwarTables.numGroupsForStride(tableLength, stride))
            .isEqualTo(numGroups);
      }
    }
  }

  @Test
  public void testFastRange() {
    int[] groupCounts = {1, 2, 3, 5, 16, 19, 30, 55, 64, 728, 1024, 1 << 20, 1 << 28};
    for (int numGroups : groupCounts) {
      for (int h : new int[] {0, 1, -1, Integer.MIN_VALUE, Integer.MAX_VALUE, 0x1234_5678}) {
        int g = SwarTables.fastRange(h, numGroups);
        assertWithMessage("fastRange(%s, %s)", h, numGroups).that(g).isAtLeast(0);
        assertWithMessage("fastRange(%s, %s)", h, numGroups).that(g).isLessThan(numGroups);
      }
    }
  }

  @Test
  public void testRead8BitIndex() {
    int[] values = {0, 1, 42, 127, 128, 200, 254, 255};
    long word = 0L;
    for (int lane = 0; lane < 8; lane++) {
      word |= ((long) values[lane]) << (lane << 3);
    }
    for (int lane = 0; lane < 8; lane++) {
      assertWithMessage("lane=%s", lane)
          .that(SwarTables.read8BitIndex(word, lane))
          .isEqualTo(values[lane]);
    }
  }

  @Test
  public void testReadWrite16BitIndex() {
    int[] values = {0, 1, 0x00FF, 0x0100, 0x7FFF, 0x8000, 0xFFFE, 0xFFFF};
    int[] tags = {0x80, 0x85, 0x99, 0xAA, 0xBB, 0xCC, 0xDD, 0xFF};

    for (boolean useGenericWrite : new boolean[] {false, true}) {
      long[] table = new long[2 * SwarTables.STRIDE_16];
      for (int base : new int[] {0, SwarTables.STRIDE_16}) {
        for (int lane = 0; lane < 8; lane++) {
          if (useGenericWrite) {
            SwarTables.writeSlot(
                table, base, SwarTables.STRIDE_16, table[base], tags[lane], lane, values[lane]);
          } else {
            SwarTables.write16BitSlot(table, base, table[base], tags[lane], lane, values[lane]);
          }
        }
      }
      for (int base : new int[] {0, SwarTables.STRIDE_16}) {
        assertWithMessage("useGenericWrite=%s base=%s", useGenericWrite, base)
            .that(SwarTables.hasEmptyLane(table[base]))
            .isFalse();
        for (int lane = 0; lane < 8; lane++) {
          assertWithMessage("useGenericWrite=%s base=%s lane=%s", useGenericWrite, base, lane)
              .that((int) (table[base] >>> (lane << 3)) & 0xFF)
              .isEqualTo(tags[lane]);
          assertWithMessage("useGenericWrite=%s base=%s lane=%s", useGenericWrite, base, lane)
              .that(SwarTables.read16BitIndex(table, base, lane))
              .isEqualTo(values[lane]);
          assertWithMessage("useGenericWrite=%s base=%s lane=%s", useGenericWrite, base, lane)
              .that(SwarTables.readIndexForStride(table, base, SwarTables.STRIDE_16, lane))
              .isEqualTo(values[lane]);
        }
      }
    }
  }

  @Test
  public void testReadWrite24BitIndex_allLanesAndEdgeValues() {
    int[] edgeValues = {0, 1, 0xFFFF, 0x10000, 0x7FFFFF, 0x800000, 0xABCDEF, 0xFFFFFF};
    int[] tags = {0x80, 0x81, 0x90, 0xA0, 0xB0, 0xC0, 0xFE, 0xFF};

    // Round-trip all 8 distinct edge values in the same group (both direct and via writeSlot),
    // across all 8 rotations so every edge value is exercised in every lane 0..7.
    for (boolean useGenericWrite : new boolean[] {false, true}) {
      for (int rotation = 0; rotation < 8; rotation++) {
        long[] table = new long[2 * SwarTables.STRIDE_24];
        for (int base : new int[] {0, SwarTables.STRIDE_24}) {
          for (int lane = 0; lane < 8; lane++) {
            int value = edgeValues[(lane + rotation) & 7];
            int tag = tags[lane];
            if (useGenericWrite) {
              SwarTables.writeSlot(
                  table, base, SwarTables.STRIDE_24, table[base], tag, lane, value);
            } else {
              SwarTables.write24BitSlot(table, base, table[base], tag, lane, value);
            }
          }
        }
        for (int base : new int[] {0, SwarTables.STRIDE_24}) {
          assertWithMessage(
                  "useGenericWrite=%s rotation=%s base=%s", useGenericWrite, rotation, base)
              .that(SwarTables.hasEmptyLane(table[base]))
              .isFalse();
          for (int lane = 0; lane < 8; lane++) {
            int expected = edgeValues[(lane + rotation) & 7];
            assertWithMessage(
                    "useGenericWrite=%s rotation=%s base=%s lane=%s",
                    useGenericWrite, rotation, base, lane)
                .that((int) (table[base] >>> (lane << 3)) & 0xFF)
                .isEqualTo(tags[lane]);
            assertWithMessage(
                    "useGenericWrite=%s rotation=%s base=%s lane=%s",
                    useGenericWrite, rotation, base, lane)
                .that(SwarTables.read24BitIndex(table, base, lane))
                .isEqualTo(expected);
            assertWithMessage(
                    "useGenericWrite=%s rotation=%s base=%s lane=%s",
                    useGenericWrite, rotation, base, lane)
                .that(SwarTables.readIndexForStride(table, base, SwarTables.STRIDE_24, lane))
                .isEqualTo(expected);
          }
        }
      }
    }

    // Verify writing 0xFFFFFF into a single lane leaves all other 7 lanes at 0.
    for (int targetLane = 0; targetLane < 8; targetLane++) {
      long[] table = new long[SwarTables.STRIDE_24];
      SwarTables.write24BitSlot(table, 0, 0L, 0xFF, targetLane, 0xFFFFFF);
      for (int lane = 0; lane < 8; lane++) {
        assertWithMessage("targetLane=%s lane=%s", targetLane, lane)
            .that(SwarTables.read24BitIndex(table, 0, lane))
            .isEqualTo(lane == targetLane ? 0xFFFFFF : 0);
      }
    }
  }

  @Test
  public void testReadWrite32BitIndex() {
    int[] values = {
      0, 1, 0xFFFF, 0x10000, 0xFFFFFF, 0x1000000, 0x7FFF_FFFE, Integer.MAX_VALUE,
    };
    int[] tags = {0x80, 0x82, 0x94, 0xA6, 0xB8, 0xCA, 0xDC, 0xFF};

    for (boolean useGenericWrite : new boolean[] {false, true}) {
      long[] table = new long[2 * SwarTables.STRIDE_32];
      for (int base : new int[] {0, SwarTables.STRIDE_32}) {
        for (int lane = 0; lane < 8; lane++) {
          if (useGenericWrite) {
            SwarTables.writeSlot(
                table, base, SwarTables.STRIDE_32, table[base], tags[lane], lane, values[lane]);
          } else {
            SwarTables.write32BitSlot(table, base, table[base], tags[lane], lane, values[lane]);
          }
        }
      }
      for (int base : new int[] {0, SwarTables.STRIDE_32}) {
        assertWithMessage("useGenericWrite=%s base=%s", useGenericWrite, base)
            .that(SwarTables.hasEmptyLane(table[base]))
            .isFalse();
        for (int lane = 0; lane < 8; lane++) {
          assertWithMessage("useGenericWrite=%s base=%s lane=%s", useGenericWrite, base, lane)
              .that((int) (table[base] >>> (lane << 3)) & 0xFF)
              .isEqualTo(tags[lane]);
          assertWithMessage("useGenericWrite=%s base=%s lane=%s", useGenericWrite, base, lane)
              .that(SwarTables.read32BitIndex(table, base, lane))
              .isEqualTo(values[lane]);
          assertWithMessage("useGenericWrite=%s base=%s lane=%s", useGenericWrite, base, lane)
              .that(SwarTables.readIndexForStride(table, base, SwarTables.STRIDE_32, lane))
              .isEqualTo(values[lane]);
        }
      }
    }
  }

  @Test
  public void testHasLongFullGroupChain() {
    int numGroups = 30;
    int maxProbes = SwarTables.maxGroupProbes(numGroups);
    int[] strides = {SwarTables.STRIDE_16, SwarTables.STRIDE_24, SwarTables.STRIDE_32};
    for (int stride : strides) {
      int half = numGroups * stride;
      long[] tables = new long[half * 2];
      assertWithMessage("empty stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(tables, /* tableStart= */ 0, stride, numGroups))
          .isFalse();

      // A wrapping chain of (maxGroupProbes - 1) full groups in the second half must not trigger.
      int startGroup = 25;
      for (int step = 0; step < maxProbes - 1; step++) {
        int g = (startGroup + step) % numGroups;
        tables[half + g * stride] = ALL_HIGH_BITS;
      }
      assertWithMessage("len=maxGroupProbes-1 stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(tables, half, stride, numGroups))
          .isFalse();

      // Completing a chain of maxGroupProbes full groups must trigger, isolated to the second half.
      int lastGroup = (startGroup + maxProbes - 1) % numGroups;
      tables[half + lastGroup * stride] = ALL_HIGH_BITS;
      assertWithMessage("len=maxGroupProbes stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(tables, half, stride, numGroups))
          .isTrue();
      assertWithMessage("first half isolated stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(tables, /* tableStart= */ 0, stride, numGroups))
          .isFalse();

      // Opening a single empty lane in one group of the chain breaks it.
      tables[half + startGroup * stride] = ALL_HIGH_BITS & ~0x80L;
      assertWithMessage("broken chain stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(tables, half, stride, numGroups))
          .isFalse();

      // A completely full first half triggers without affecting the second half.
      for (int g = 0; g < numGroups; g++) {
        tables[g * stride] = ALL_HIGH_BITS;
      }
      assertWithMessage("first half full stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(tables, /* tableStart= */ 0, stride, numGroups))
          .isTrue();
      assertWithMessage("second half still broken stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(tables, half, stride, numGroups))
          .isFalse();
    }
  }

  @Test
  public void testHasLongFullGroupChain_skipsTablesOfAtMost20Groups() {
    int[] strides = {SwarTables.STRIDE_16, SwarTables.STRIDE_24, SwarTables.STRIDE_32};
    for (int stride : strides) {
      // maxGroupProbes(numGroups) >= numGroups for numGroups <= 20, so no valid table can contain a
      // chain of maxGroupProbes(numGroups) full groups and the scan is skipped, even on a synthetic
      // all-full table.
      for (int numGroups : new int[] {1, 2, 4, 8, 16, 19, 20}) {
        assertWithMessage("numGroups=%s", numGroups)
            .that(SwarTables.maxGroupProbes(numGroups))
            .isAtLeast(numGroups);
        int half = numGroups * stride;
        long[] tables = new long[half * 2];
        for (int g = 0; g < numGroups; g++) {
          tables[g * stride] = ALL_HIGH_BITS;
          tables[half + g * stride] = ALL_HIGH_BITS;
        }
        assertWithMessage("numGroups=%s stride=%s", numGroups, stride)
            .that(SwarTables.hasLongFullGroupChain(tables, /* tableStart= */ 0, stride, numGroups))
            .isFalse();
        assertWithMessage("offset numGroups=%s stride=%s", numGroups, stride)
            .that(SwarTables.hasLongFullGroupChain(tables, half, stride, numGroups))
            .isFalse();
      }

      // At 21 groups, maxGroupProbes is 20, so the scan runs.
      int numGroups = 21;
      assertThat(SwarTables.maxGroupProbes(numGroups)).isEqualTo(20);
      long[] table = new long[numGroups * stride];
      for (int g = 0; g < numGroups; g++) {
        table[g * stride] = ALL_HIGH_BITS;
      }
      assertWithMessage("all full stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(table, /* tableStart= */ 0, stride, numGroups))
          .isTrue();

      // One group with an empty lane leaves a chain of exactly 20 full groups (1..20).
      table[0] = ALL_HIGH_BITS & ~0x80L;
      assertWithMessage("20 full groups stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(table, /* tableStart= */ 0, stride, numGroups))
          .isTrue();

      // A second group with an empty lane shortens the longest chain to 19 full groups (1..19).
      table[20 * stride] = ALL_HIGH_BITS & ~0x80L;
      assertWithMessage("19 full groups stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(table, /* tableStart= */ 0, stride, numGroups))
          .isFalse();
    }
  }

  @Test
  public void testChooseNumGroups() {
    // Below Tier 2 (< 256) uses <= 6/8 (75%) max load.
    assertThat(SwarTables.chooseNumGroups(0)).isEqualTo(1);
    assertThat(SwarTables.chooseNumGroups(1)).isEqualTo(1);
    assertThat(SwarTables.chooseNumGroups(6)).isEqualTo(1);
    assertThat(SwarTables.chooseNumGroups(7)).isEqualTo(2);
    assertThat(SwarTables.chooseNumGroups(12)).isEqualTo(2);
    assertThat(SwarTables.chooseNumGroups(13)).isEqualTo(3);
    assertThat(SwarTables.chooseNumGroups(255)).isEqualTo(43);
    // Tier 2 (256..65,536) uses <= 11/16 (68.75%) max load.
    assertThat(SwarTables.chooseNumGroups(256)).isEqualTo(47);
    assertThat(SwarTables.chooseNumGroups(257)).isEqualTo(47);
    assertThat(SwarTables.chooseNumGroups(300)).isEqualTo(55);
    assertThat(SwarTables.chooseNumGroups(65_536)).isEqualTo(11_916);
    // Tiers 3-4 (> 65,536) use <= 6/8 (75%) max load, up to MAX_NUM_GROUPS groups.
    assertThat(SwarTables.chooseNumGroups(65_537)).isEqualTo(10_923);
    assertThat(SwarTables.chooseNumGroups(6 * SwarTables.MAX_NUM_GROUPS))
        .isEqualTo(SwarTables.MAX_NUM_GROUPS);
    assertThrows(
        IllegalArgumentException.class,
        () -> SwarTables.chooseNumGroups(6 * SwarTables.MAX_NUM_GROUPS + 1));
    assertThrows(
        IllegalArgumentException.class, () -> SwarTables.chooseNumGroups(Integer.MAX_VALUE));
  }

  @Test
  public void testMaxGroupProbes() {
    assertThat(SwarTables.maxGroupProbes(1)).isEqualTo(8);
    assertThat(SwarTables.maxGroupProbes(2)).isEqualTo(8);
    assertThat(SwarTables.maxGroupProbes(3)).isEqualTo(8);
    assertThat(SwarTables.maxGroupProbes(4)).isEqualTo(8);
    assertThat(SwarTables.maxGroupProbes(8)).isEqualTo(12);
    assertThat(SwarTables.maxGroupProbes(16)).isEqualTo(16);
    assertThat(SwarTables.maxGroupProbes(19)).isEqualTo(20);
    assertThat(SwarTables.maxGroupProbes(32)).isEqualTo(20);
    assertThat(SwarTables.maxGroupProbes(55)).isEqualTo(24);
    assertThat(SwarTables.maxGroupProbes(64)).isEqualTo(24);
    assertThat(SwarTables.maxGroupProbes(1024)).isEqualTo(40);
    assertThat(SwarTables.maxGroupProbes(SwarTables.MAX_NUM_GROUPS)).isEqualTo(112);

    assertThrows(IllegalArgumentException.class, () -> SwarTables.maxGroupProbes(0));
    assertThrows(IllegalArgumentException.class, () -> SwarTables.maxGroupProbes(-1));
  }

  @Test
  public void testInsertAndLookupAlternating_tier2AndTier3() {
    // Tier 2 (STRIDE_16): alternatingKeysAndValues has 22 pairs (<= SWAR16_MAX_SIZE), exercising
    // lookupAlternatingLarge.
    int n16 = 22;
    Object[] alternatingKeysAndValues16 = new Object[n16 * 2];
    for (int i = 0; i < n16; i++) {
      alternatingKeysAndValues16[i << 1] = "key-" + i;
      alternatingKeysAndValues16[(i << 1) + 1] = "val-" + i;
    }
    int numGroups = 5;
    int half16 = numGroups * SwarTables.STRIDE_16;
    long[] tables16 = new long[half16 * 2];
    int maxProbes = SwarTables.maxGroupProbes(numGroups);
    for (int i = 0; i < n16; i++) {
      Object k = alternatingKeysAndValues16[i << 1];
      Object v = alternatingKeysAndValues16[(i << 1) + 1];
      assertThat(
              SwarTables.insertAlternating(
                  tables16,
                  /* tableStart= */ 0,
                  SwarTables.STRIDE_16,
                  numGroups,
                  alternatingKeysAndValues16,
                  /* keyOffset= */ 0,
                  k,
                  Hashing.smear(k.hashCode()),
                  i,
                  maxProbes))
          .isEqualTo(SwarTables.INSERTED);
      assertThat(
              SwarTables.insertAlternating(
                  tables16,
                  /* tableStart= */ half16,
                  SwarTables.STRIDE_16,
                  numGroups,
                  alternatingKeysAndValues16,
                  /* keyOffset= */ 1,
                  v,
                  Hashing.smear(v.hashCode()),
                  i,
                  maxProbes))
          .isEqualTo(SwarTables.INSERTED);
    }
    // Duplicate insertion returns the exact existing entry index for both offsets.
    assertThat(
            SwarTables.insertAlternating(
                tables16,
                /* tableStart= */ 0,
                SwarTables.STRIDE_16,
                numGroups,
                alternatingKeysAndValues16,
                /* keyOffset= */ 0,
                "key-13",
                Hashing.smear("key-13".hashCode()),
                n16,
                maxProbes))
        .isEqualTo(13);
    assertThat(
            SwarTables.insertAlternating(
                tables16,
                /* tableStart= */ half16,
                SwarTables.STRIDE_16,
                numGroups,
                alternatingKeysAndValues16,
                /* keyOffset= */ 1,
                "val-19",
                Hashing.smear("val-19".hashCode()),
                n16,
                maxProbes))
        .isEqualTo(19);

    for (int i = 0; i < n16; i++) {
      Object k = alternatingKeysAndValues16[i << 1];
      Object v = alternatingKeysAndValues16[(i << 1) + 1];
      int hk = Hashing.smear(k.hashCode());
      int hv = Hashing.smear(v.hashCode());
      assertThat(
              SwarTables.lookupAlternatingLarge(
                  tables16, 0, half16, alternatingKeysAndValues16, 0, k, hk))
          .isEqualTo(v);
      assertThat(
              SwarTables.lookupAlternatingLarge(
                  tables16, half16, half16, alternatingKeysAndValues16, 1, v, hv))
          .isEqualTo(k);
    }
    int missingHash = Hashing.smear("missing".hashCode());
    assertThat(
            SwarTables.lookupAlternatingLarge(
                tables16, 0, half16, alternatingKeysAndValues16, 0, "missing", missingHash))
        .isNull();
    assertThat(
            SwarTables.lookupAlternatingLarge(
                tables16, half16, half16, alternatingKeysAndValues16, 1, "missing", missingHash))
        .isNull();

    // Tier 3 (STRIDE_24): sparse array of length 2 * (SWAR16_MAX_SIZE + 1) selects the 24-bit
    // loop in lookupAlternatingLarge, verified at both low and >65,536 entry indices.
    int n24 = SwarTables.SWAR16_MAX_SIZE + 1;
    Object[] alternatingKeysAndValues24 = new Object[n24 * 2];
    int[] sampleIndices = {0, 17, 255, 256, 65_535, 65_536};
    int half24 = numGroups * SwarTables.STRIDE_24;
    long[] tables24 = new long[half24 * 2];
    for (int idx : sampleIndices) {
      String k = "k24-" + idx;
      String v = "v24-" + idx;
      alternatingKeysAndValues24[idx << 1] = k;
      alternatingKeysAndValues24[(idx << 1) + 1] = v;
      assertThat(
              SwarTables.insertAlternating(
                  tables24,
                  /* tableStart= */ 0,
                  SwarTables.STRIDE_24,
                  numGroups,
                  alternatingKeysAndValues24,
                  /* keyOffset= */ 0,
                  k,
                  Hashing.smear(k.hashCode()),
                  idx,
                  maxProbes))
          .isEqualTo(SwarTables.INSERTED);
      assertThat(
              SwarTables.insertAlternating(
                  tables24,
                  /* tableStart= */ half24,
                  SwarTables.STRIDE_24,
                  numGroups,
                  alternatingKeysAndValues24,
                  /* keyOffset= */ 1,
                  v,
                  Hashing.smear(v.hashCode()),
                  idx,
                  maxProbes))
          .isEqualTo(SwarTables.INSERTED);
    }
    for (int idx : sampleIndices) {
      String k = "k24-" + idx;
      String v = "v24-" + idx;
      assertThat(
              SwarTables.lookupAlternatingLarge(
                  tables24,
                  0,
                  half24,
                  alternatingKeysAndValues24,
                  0,
                  k,
                  Hashing.smear(k.hashCode())))
          .isEqualTo(v);
      assertThat(
              SwarTables.lookupAlternatingLarge(
                  tables24,
                  half24,
                  half24,
                  alternatingKeysAndValues24,
                  1,
                  v,
                  Hashing.smear(v.hashCode())))
          .isEqualTo(k);
    }
    assertThat(
            SwarTables.lookupAlternatingLarge(
                tables24, 0, half24, alternatingKeysAndValues24, 0, "missing", missingHash))
        .isNull();
    assertThat(
            SwarTables.lookupAlternatingLarge(
                tables24, half24, half24, alternatingKeysAndValues24, 1, "missing", missingHash))
        .isNull();

    // STRIDE_32 insertion & duplicate checks remain covered at the shared helper layer.
    int half32 = numGroups * SwarTables.STRIDE_32;
    long[] tables32 = new long[half32 * 2];
    for (int i = 0; i < n16; i++) {
      Object k = alternatingKeysAndValues16[i << 1];
      assertThat(
              SwarTables.insertAlternating(
                  tables32,
                  /* tableStart= */ 0,
                  SwarTables.STRIDE_32,
                  numGroups,
                  alternatingKeysAndValues16,
                  /* keyOffset= */ 0,
                  k,
                  Hashing.smear(k.hashCode()),
                  i,
                  maxProbes))
          .isEqualTo(SwarTables.INSERTED);
    }
    assertThat(
            SwarTables.insertAlternating(
                tables32,
                /* tableStart= */ 0,
                SwarTables.STRIDE_32,
                numGroups,
                alternatingKeysAndValues16,
                /* keyOffset= */ 0,
                "key-7",
                Hashing.smear("key-7".hashCode()),
                n16,
                maxProbes))
        .isEqualTo(7);
  }

  @Test
  public void testInsertAndLookupAlternating_singleGroupAndWrapAround() {
    // numGroups = 1 with 7 entries leaves 1 empty lane for miss termination.
    Object[] smallAlternatingKeysAndValues = new Object[14];
    long[] singleGroupTable = new long[SwarTables.STRIDE_16];
    for (int i = 0; i < 7; i++) {
      smallAlternatingKeysAndValues[i << 1] = "k" + i;
      smallAlternatingKeysAndValues[(i << 1) + 1] = "v" + i;
      assertThat(
              SwarTables.insertAlternating(
                  singleGroupTable,
                  /* tableStart= */ 0,
                  SwarTables.STRIDE_16,
                  /* numGroups= */ 1,
                  smallAlternatingKeysAndValues,
                  /* keyOffset= */ 0,
                  smallAlternatingKeysAndValues[i << 1],
                  Hashing.smear(smallAlternatingKeysAndValues[i << 1].hashCode()),
                  i,
                  8))
          .isEqualTo(SwarTables.INSERTED);
    }
    for (int i = 0; i < 7; i++) {
      assertThat(
              SwarTables.lookupAlternatingLarge(
                  singleGroupTable,
                  /* tableStart= */ 0,
                  singleGroupTable.length,
                  smallAlternatingKeysAndValues,
                  /* keyOffset= */ 0,
                  "k" + i,
                  Hashing.smear(("k" + i).hashCode())))
          .isEqualTo("v" + i);
    }
    assertThat(
            SwarTables.lookupAlternatingLarge(
                singleGroupTable,
                /* tableStart= */ 0,
                singleGroupTable.length,
                smallAlternatingKeysAndValues,
                /* keyOffset= */ 0,
                "absent",
                Hashing.smear("absent".hashCode())))
        .isNull();

    // Linear wrap-around across full groups on a non-power-of-two table: force 10 distinct entries
    // into group 2 (of 3) with distinct H2 tags so 8 fill group 2 and 2 spill to group 0.
    int numGroups = 3;
    Object[] wrapAlternatingKeysAndValues = new Object[20];
    int[] hashes = new int[10];
    boolean[] seenH2 = new boolean[128];
    int found = 0;
    for (int h = 0; found < 10; h++) {
      int smeared = Hashing.smear(h);
      int low7 = smeared & 0x7F;
      if (SwarTables.fastRange(smeared, numGroups) == 2 && !seenH2[low7]) {
        seenH2[low7] = true;
        hashes[found] = smeared;
        wrapAlternatingKeysAndValues[found << 1] = "wrap-k-" + found;
        wrapAlternatingKeysAndValues[(found << 1) + 1] = "wrap-v-" + found;
        found++;
      }
    }
    long[] wrapTable = new long[numGroups * SwarTables.STRIDE_16];
    for (int i = 0; i < 10; i++) {
      assertThat(
              SwarTables.insertAlternating(
                  wrapTable,
                  /* tableStart= */ 0,
                  SwarTables.STRIDE_16,
                  numGroups,
                  wrapAlternatingKeysAndValues,
                  /* keyOffset= */ 0,
                  wrapAlternatingKeysAndValues[i << 1],
                  hashes[i],
                  i,
                  8))
          .isEqualTo(SwarTables.INSERTED);
    }
    for (int i = 0; i < 10; i++) {
      assertThat(
              SwarTables.lookupAlternatingLarge(
                  wrapTable,
                  /* tableStart= */ 0,
                  wrapTable.length,
                  wrapAlternatingKeysAndValues,
                  /* keyOffset= */ 0,
                  wrapAlternatingKeysAndValues[i << 1],
                  hashes[i]))
          .isEqualTo("wrap-v-" + i);
    }
    assertThat(
            SwarTables.lookupAlternatingLarge(
                wrapTable,
                /* tableStart= */ 0,
                wrapTable.length,
                wrapAlternatingKeysAndValues,
                /* keyOffset= */ 0,
                "absent",
                hashes[0]))
        .isNull();
  }

  @Test
  public void testInsertAlternating_decoupledTargetAndEntryIndex() {
    // Simulates buildKeepingLast compaction where candidate key lives at a later index in
    // alternatingKeysAndValues
    // while the compacted entryIndex is smaller.
    Object[] alternatingKeysAndValues = {"a", "v0", "b", "v1", "c", "v2"};
    long[] table = new long[2 * SwarTables.STRIDE_16];
    assertThat(
            SwarTables.insertAlternating(
                table,
                0,
                SwarTables.STRIDE_16,
                2,
                alternatingKeysAndValues,
                0,
                "a",
                Hashing.smear("a".hashCode()),
                0,
                8))
        .isEqualTo(SwarTables.INSERTED);
    // Insert "c" (at alternatingKeysAndValues[4]) using compacted entryIndex = 1, then compact
    // alternatingKeysAndValues[2..3] = ("c", "v2").
    assertThat(
            SwarTables.insertAlternating(
                table,
                0,
                SwarTables.STRIDE_16,
                2,
                alternatingKeysAndValues,
                0,
                "c",
                Hashing.smear("c".hashCode()),
                1,
                8))
        .isEqualTo(SwarTables.INSERTED);
    alternatingKeysAndValues[2] = "c";
    alternatingKeysAndValues[3] = "v2";
    assertThat(
            SwarTables.lookupAlternatingLarge(
                table,
                0,
                table.length,
                alternatingKeysAndValues,
                0,
                "c",
                Hashing.smear("c".hashCode())))
        .isEqualTo("v2");
  }

  @Test
  public void testInsertAlternating_identicalHashTagMatchCap() {
    // 12 distinct colliding entries succeed, re-inserting an existing entry on a 12-entry cluster
    // still detects the duplicate, and the 13th distinct colliding entry returns FLOODED.
    int smeared = Hashing.smear(0x1234_5678);
    Object[] collidingAlternatingKeysAndValues = new Object[26];
    for (int i = 0; i < 13; i++) {
      collidingAlternatingKeysAndValues[i << 1] = "col-" + i;
      collidingAlternatingKeysAndValues[(i << 1) + 1] = i;
    }
    long[] tagTable = new long[4 * SwarTables.STRIDE_16];
    for (int i = 0; i < SwarTables.MAX_TAG_MATCHES; i++) {
      assertWithMessage("i=%s", i)
          .that(
              SwarTables.insertAlternating(
                  tagTable,
                  0,
                  SwarTables.STRIDE_16,
                  4,
                  collidingAlternatingKeysAndValues,
                  0,
                  collidingAlternatingKeysAndValues[i << 1],
                  smeared,
                  i,
                  8))
          .isEqualTo(SwarTables.INSERTED);
    }
    // Duplicate of the 12th colliding entry (index 11) must still be found cleanly.
    assertThat(
            SwarTables.insertAlternating(
                tagTable,
                0,
                SwarTables.STRIDE_16,
                4,
                collidingAlternatingKeysAndValues,
                0,
                "col-11",
                smeared,
                12,
                8))
        .isEqualTo(11);
    // 13th distinct colliding entry hits ++tagMatches == MAX_TAG_MATCHES (12) -> FLOODED.
    assertThat(
            SwarTables.insertAlternating(
                tagTable,
                0,
                SwarTables.STRIDE_16,
                4,
                collidingAlternatingKeysAndValues,
                0,
                "col-12",
                smeared,
                12,
                8))
        .isEqualTo(SwarTables.FLOODED);
  }

  @Test
  public void testInsertAlternating_probeStepCap() {
    // When maxProbes = 2 and both group 0 and group 1 are full, inserting into group 0 fails with
    // FLOODED after checking 2 full groups; raising maxProbes to 3 probes linearly (0 -> 1 -> 2)
    // and writes into group 2, where lookupAlternatingLarge finds it in Tier 2 (STRIDE_16).
    Object[] alternatingKeysAndValues = {"unused-key", "unused-val", "probe-key", "probe-val"};
    int group0DistinctH2 = 0x0000_0010; // fastRange(h, 5) == 0, low7 = 0x10 (tag 0x90 != 0x80)
    int[] strides = {SwarTables.STRIDE_16, SwarTables.STRIDE_24, SwarTables.STRIDE_32};
    for (int stride : strides) {
      long[] probeTable = new long[5 * stride];
      probeTable[0] = ALL_HIGH_BITS;
      probeTable[stride] = ALL_HIGH_BITS;
      assertWithMessage("stride=%s maxProbes=2", stride)
          .that(
              SwarTables.insertAlternating(
                  probeTable,
                  /* tableStart= */ 0,
                  stride,
                  /* numGroups= */ 5,
                  alternatingKeysAndValues,
                  /* keyOffset= */ 0,
                  "probe-key",
                  group0DistinctH2,
                  /* entryIndex= */ 1,
                  /* maxProbes= */ 2))
          .isEqualTo(SwarTables.FLOODED);
      assertWithMessage("stride=%s maxProbes=3", stride)
          .that(
              SwarTables.insertAlternating(
                  probeTable,
                  /* tableStart= */ 0,
                  stride,
                  /* numGroups= */ 5,
                  alternatingKeysAndValues,
                  /* keyOffset= */ 0,
                  "probe-key",
                  group0DistinctH2,
                  /* entryIndex= */ 1,
                  /* maxProbes= */ 3))
          .isEqualTo(SwarTables.INSERTED);
      // Linear probing (0 -> 1 -> 2) writes into group 2 and leaves group 3 untouched.
      assertWithMessage("stride=%s group 2 written", stride)
          .that(probeTable[2 * stride])
          .isNotEqualTo(0L);
      assertWithMessage("stride=%s group 3 untouched", stride)
          .that(probeTable[3 * stride])
          .isEqualTo(0L);

      if (stride == SwarTables.STRIDE_16) {
        assertThat(
                SwarTables.lookupAlternatingLarge(
                    probeTable,
                    0,
                    probeTable.length,
                    alternatingKeysAndValues,
                    0,
                    "probe-key",
                    group0DistinctH2))
            .isEqualTo("probe-val");
        assertThat(
                SwarTables.lookupAlternatingLarge(
                    probeTable,
                    0,
                    probeTable.length,
                    alternatingKeysAndValues,
                    0,
                    "probe-absent",
                    group0DistinctH2))
            .isNull();
      }
    }
  }
}
