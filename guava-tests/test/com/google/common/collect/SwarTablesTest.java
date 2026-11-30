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
import junit.framework.TestCase;
import org.jspecify.annotations.NullMarked;

/** Unit tests for {@link SwarTables}. */
@GwtIncompatible
@NullMarked
public class SwarTablesTest extends TestCase {
  private static final long ALL_HIGH_BITS = 0x8080_8080_8080_8080L;

  public void testH2() {
    assertThat(SwarTables.h2(0)).isEqualTo(0x80);
    assertThat(SwarTables.h2(-1)).isEqualTo(0xFF);
    assertThat(SwarTables.h2(Integer.MIN_VALUE)).isEqualTo(0xC0);
    assertThat(SwarTables.h2(Integer.MAX_VALUE)).isEqualTo(0xBF);
    assertThat(SwarTables.h2(0x01FF_FFFF)).isEqualTo(0x80);
    assertThat(SwarTables.h2(0x0200_0000)).isEqualTo(0x81);
    assertThat(SwarTables.h2(0xFE00_0000)).isEqualTo(0xFF);

    for (int top7 = 0; top7 < 128; top7++) {
      int hash = (top7 << 25) | 0x0123_4567;
      int tag = SwarTables.h2(hash);
      assertWithMessage("top7=%s", top7).that(tag).isEqualTo(0x80 | top7);
      assertWithMessage("top7=%s", top7).that(tag & 0x80).isEqualTo(0x80);
      assertWithMessage("top7=%s", top7).that(tag & ~0xFF).isEqualTo(0);
    }
  }

  public void testBroadcastTagAndBroadcastH2() {
    assertThat(SwarTables.broadcastTag(0x80)).isEqualTo(0x8080_8080_8080_8080L);
    assertThat(SwarTables.broadcastTag(0x81)).isEqualTo(0x8181_8181_8181_8181L);
    assertThat(SwarTables.broadcastTag(0xAB)).isEqualTo(0xABAB_ABAB_ABAB_ABABL);
    assertThat(SwarTables.broadcastTag(0xFF)).isEqualTo(0xFFFF_FFFF_FFFF_FFFFL);

    assertThat(SwarTables.broadcastH2(0)).isEqualTo(0x8080_8080_8080_8080L);
    assertThat(SwarTables.broadcastH2(-1)).isEqualTo(0xFFFF_FFFF_FFFF_FFFFL);
    assertThat(SwarTables.broadcastH2(Integer.MIN_VALUE)).isEqualTo(0xC0C0_C0C0_C0C0_C0C0L);
  }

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
        (0xA5L)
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

  public void testStrideForSize() {
    assertThat(SwarTables.strideForSize(0)).isEqualTo(SwarTables.STRIDE_8);
    assertThat(SwarTables.strideForSize(1)).isEqualTo(SwarTables.STRIDE_8);
    assertThat(SwarTables.strideForSize(8)).isEqualTo(SwarTables.STRIDE_8);
    assertThat(SwarTables.strideForSize(9)).isEqualTo(SwarTables.STRIDE_8);
    assertThat(SwarTables.strideForSize(255)).isEqualTo(SwarTables.STRIDE_8);
    assertThat(SwarTables.strideForSize(256)).isEqualTo(SwarTables.STRIDE_8);
    assertThat(SwarTables.strideForSize(257)).isEqualTo(SwarTables.STRIDE_16);
    assertThat(SwarTables.strideForSize(65_535)).isEqualTo(SwarTables.STRIDE_16);
    assertThat(SwarTables.strideForSize(65_536)).isEqualTo(SwarTables.STRIDE_16);
    assertThat(SwarTables.strideForSize(65_537)).isEqualTo(SwarTables.STRIDE_24);
    assertThat(SwarTables.strideForSize(16_777_215)).isEqualTo(SwarTables.STRIDE_24);
    assertThat(SwarTables.strideForSize(16_777_216)).isEqualTo(SwarTables.STRIDE_24);
    assertThat(SwarTables.strideForSize(16_777_217)).isEqualTo(SwarTables.STRIDE_32);
    assertThat(SwarTables.strideForSize(Integer.MAX_VALUE)).isEqualTo(SwarTables.STRIDE_32);
  }

  public void testMaxSizeForStride() {
    assertThat(SwarTables.maxSizeForStride(SwarTables.STRIDE_8)).isEqualTo(256);
    assertThat(SwarTables.maxSizeForStride(SwarTables.STRIDE_16)).isEqualTo(65_536);
    assertThat(SwarTables.maxSizeForStride(SwarTables.STRIDE_24)).isEqualTo(16_777_216);
    assertThat(SwarTables.maxSizeForStride(SwarTables.STRIDE_32)).isEqualTo(Integer.MAX_VALUE);
  }

  public void testInvalidStrideThrowsAssertionError() {
    long[] table = new long[8];
    int[] invalidStrides = {-1, 0, 1, 6};
    for (int badStride : invalidStrides) {
      assertThrows(AssertionError.class, () -> SwarTables.maxSizeForStride(badStride));
      assertThrows(AssertionError.class, () -> SwarTables.groupMaskForStride(16, badStride));
      assertThrows(
          AssertionError.class, () -> SwarTables.readIndexForStride(table, 0, badStride, 0));
      assertThrows(
          AssertionError.class, () -> SwarTables.writeSlot(table, 0, badStride, 0L, 0x80, 0, 1));
    }
  }

  public void testGroupMaskForStrideAndOddStrideGroupMask() {
    int[] groupCounts = {1, 2, 4, 8, 16, 64, 1024, 1 << 20, 1 << 28};
    int[] strides = {
      SwarTables.STRIDE_8, SwarTables.STRIDE_16, SwarTables.STRIDE_24, SwarTables.STRIDE_32
    };
    for (int numGroups : groupCounts) {
      int expectedMask = numGroups - 1;
      for (int stride : strides) {
        int tableLength = numGroups * stride;
        assertWithMessage("numGroups=%s stride=%s", numGroups, stride)
            .that(SwarTables.groupMaskForStride(tableLength, stride))
            .isEqualTo(expectedMask);
        if ((stride & 1) == 1) {
          assertWithMessage("oddStride numGroups=%s stride=%s", numGroups, stride)
              .that(SwarTables.oddStrideGroupMask(tableLength))
              .isEqualTo(expectedMask);
        }
      }
    }
    // numGroups = 1 << 29 fits in signed 32-bit int for strides 2 and 3.
    assertThat(SwarTables.groupMaskForStride((1 << 29) * SwarTables.STRIDE_8, SwarTables.STRIDE_8))
        .isEqualTo((1 << 29) - 1);
    assertThat(SwarTables.oddStrideGroupMask((1 << 29) * SwarTables.STRIDE_16))
        .isEqualTo((1 << 29) - 1);
  }

  public void testReadWrite8BitIndex() {
    int[] values = {0, 1, 42, 127, 128, 200, 254, 255};
    int[] tags = {0x80, 0x81, 0x92, 0xA3, 0xB4, 0xC5, 0xFE, 0xFF};

    for (boolean useGenericWrite : new boolean[] {false, true}) {
      long[] table = new long[2 * SwarTables.STRIDE_8];
      for (int base : new int[] {0, SwarTables.STRIDE_8}) {
        for (int lane = 0; lane < 8; lane++) {
          if (useGenericWrite) {
            SwarTables.writeSlot(
                table, base, SwarTables.STRIDE_8, table[base], tags[lane], lane, values[lane]);
          } else {
            SwarTables.write8BitSlot(table, base, table[base], tags[lane], lane, values[lane]);
          }
        }
      }
      for (int base : new int[] {0, SwarTables.STRIDE_8}) {
        assertWithMessage("useGenericWrite=%s base=%s", useGenericWrite, base)
            .that(SwarTables.hasEmptyLane(table[base]))
            .isFalse();
        for (int lane = 0; lane < 8; lane++) {
          assertWithMessage("useGenericWrite=%s base=%s lane=%s", useGenericWrite, base, lane)
              .that((int) (table[base] >>> (lane << 3)) & 0xFF)
              .isEqualTo(tags[lane]);
          assertWithMessage("useGenericWrite=%s base=%s lane=%s", useGenericWrite, base, lane)
              .that(SwarTables.read8BitIndex(table[base + 1], lane))
              .isEqualTo(values[lane]);
          assertWithMessage("useGenericWrite=%s base=%s lane=%s", useGenericWrite, base, lane)
              .that(SwarTables.readIndexForStride(table, base, SwarTables.STRIDE_8, lane))
              .isEqualTo(values[lane]);
        }
      }
    }
  }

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

  public void testHasLongFullGroupChain() {
    int numGroups = 32;
    int groupMask = numGroups - 1;
    int maxProbes = 8;

    int[] strides = {
      SwarTables.STRIDE_8, SwarTables.STRIDE_16, SwarTables.STRIDE_24, SwarTables.STRIDE_32
    };
    for (int stride : strides) {
      // Empty table has no full-group chain.
      long[] table = new long[numGroups * stride];
      assertWithMessage("empty stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(table, stride, numGroups, maxProbes))
          .isFalse();

      // Craft a triangular chain of (maxProbes - 1) full groups starting at wrapping group 29:
      // must NOT trigger.
      int startGroup = 29;
      int cur = startGroup;
      table[cur * stride] = ALL_HIGH_BITS;
      for (int step = 1; step < maxProbes - 1; step++) {
        cur = (cur + step) & groupMask;
        table[cur * stride] = ALL_HIGH_BITS;
      }
      assertWithMessage("length maxProbes-1 stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(table, stride, numGroups, maxProbes))
          .isFalse();

      // Filling the maxProbes-th group along the triangular chain completes a chain of length
      // maxProbes and MUST trigger.
      int lastGroup = (cur + (maxProbes - 1)) & groupMask;
      table[lastGroup * stride] = ALL_HIGH_BITS;
      assertWithMessage("length maxProbes stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(table, stride, numGroups, maxProbes))
          .isTrue();

      // Opening a single empty lane in one group of the chain breaks it.
      table[startGroup * stride] = ALL_HIGH_BITS & ~0x80L;
      assertWithMessage("broken chain stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(table, stride, numGroups, maxProbes))
          .isFalse();
    }
  }

  public void testNextPowerOfTwo() {
    assertThat(SwarTables.nextPowerOfTwo(Integer.MIN_VALUE)).isEqualTo(1);
    assertThat(SwarTables.nextPowerOfTwo(-1)).isEqualTo(1);
    assertThat(SwarTables.nextPowerOfTwo(0)).isEqualTo(1);
    assertThat(SwarTables.nextPowerOfTwo(1)).isEqualTo(1);
    assertThat(SwarTables.nextPowerOfTwo(2)).isEqualTo(2);
    assertThat(SwarTables.nextPowerOfTwo(3)).isEqualTo(4);
    assertThat(SwarTables.nextPowerOfTwo(4)).isEqualTo(4);
    assertThat(SwarTables.nextPowerOfTwo(5)).isEqualTo(8);
    assertThat(SwarTables.nextPowerOfTwo(1 << 28)).isEqualTo(1 << 28);
    assertThat(SwarTables.nextPowerOfTwo((1 << 29) + 1)).isEqualTo(1 << 30);
    assertThat(SwarTables.nextPowerOfTwo(1 << 30)).isEqualTo(1 << 30);

    assertThrows(IllegalArgumentException.class, () -> SwarTables.nextPowerOfTwo((1 << 30) + 1));
    assertThrows(
        IllegalArgumentException.class, () -> SwarTables.nextPowerOfTwo(Integer.MAX_VALUE));
  }

  public void testChooseNumGroups() {
    // 7/8 max load (maxPerGroup = 7).
    assertThat(SwarTables.chooseNumGroups(0, 7)).isEqualTo(1);
    assertThat(SwarTables.chooseNumGroups(1, 7)).isEqualTo(1);
    assertThat(SwarTables.chooseNumGroups(2, 7)).isEqualTo(1);
    assertThat(SwarTables.chooseNumGroups(7, 7)).isEqualTo(1);
    assertThat(SwarTables.chooseNumGroups(8, 7)).isEqualTo(2);
    assertThat(SwarTables.chooseNumGroups(14, 7)).isEqualTo(2);
    assertThat(SwarTables.chooseNumGroups(15, 7)).isEqualTo(4);
    assertThat(SwarTables.chooseNumGroups(256, 7)).isEqualTo(64);
    assertThat(SwarTables.chooseNumGroups(448, 7)).isEqualTo(64);
    assertThat(SwarTables.chooseNumGroups(449, 7)).isEqualTo(128);
    assertThat(SwarTables.chooseNumGroups(65_536, 7)).isEqualTo(16_384);
    assertThat(SwarTables.chooseNumGroups(16_777_216, 7)).isEqualTo(4_194_304);
    assertThat(SwarTables.chooseNumGroups(Integer.MAX_VALUE / 2, 7)).isEqualTo(1 << 28);
    assertThat(SwarTables.chooseNumGroups(7 * SwarTables.MAX_NUM_GROUPS, 7))
        .isEqualTo(SwarTables.MAX_NUM_GROUPS);

    // 6/8 max load (maxPerGroup = 6).
    assertThat(SwarTables.chooseNumGroups(0, 6)).isEqualTo(1);
    assertThat(SwarTables.chooseNumGroups(6, 6)).isEqualTo(1);
    assertThat(SwarTables.chooseNumGroups(7, 6)).isEqualTo(2);
    assertThat(SwarTables.chooseNumGroups(12, 6)).isEqualTo(2);
    assertThat(SwarTables.chooseNumGroups(13, 6)).isEqualTo(4);
    assertThat(SwarTables.chooseNumGroups(256, 6)).isEqualTo(64);
    assertThat(SwarTables.chooseNumGroups(384, 6)).isEqualTo(64);
    assertThat(SwarTables.chooseNumGroups(385, 6)).isEqualTo(128);
    assertThat(SwarTables.chooseNumGroups(65_536, 6)).isEqualTo(16_384);
    assertThat(SwarTables.chooseNumGroups(6 * SwarTables.MAX_NUM_GROUPS, 6))
        .isEqualTo(SwarTables.MAX_NUM_GROUPS);

    // Overflow beyond MAX_NUM_GROUPS and invalid maxPerGroup values.
    assertThrows(
        IllegalArgumentException.class,
        () -> SwarTables.chooseNumGroups(7 * SwarTables.MAX_NUM_GROUPS + 1, 7));
    assertThrows(
        IllegalArgumentException.class,
        () -> SwarTables.chooseNumGroups(6 * SwarTables.MAX_NUM_GROUPS + 1, 6));
    assertThrows(
        IllegalArgumentException.class, () -> SwarTables.chooseNumGroups(Integer.MAX_VALUE, 7));
    assertThrows(IllegalArgumentException.class, () -> SwarTables.chooseNumGroups(10, 0));
    assertThrows(IllegalArgumentException.class, () -> SwarTables.chooseNumGroups(10, -1));
    assertThrows(IllegalArgumentException.class, () -> SwarTables.chooseNumGroups(10, 8));
    assertThrows(IllegalArgumentException.class, () -> SwarTables.chooseNumGroups(10, 9));
  }

  public void testMaxGroupProbes() {
    assertThat(SwarTables.maxGroupProbes(1)).isEqualTo(8);
    assertThat(SwarTables.maxGroupProbes(2)).isEqualTo(8);
    assertThat(SwarTables.maxGroupProbes(4)).isEqualTo(8);
    assertThat(SwarTables.maxGroupProbes(8)).isEqualTo(12);
    assertThat(SwarTables.maxGroupProbes(16)).isEqualTo(16);
    assertThat(SwarTables.maxGroupProbes(32)).isEqualTo(20);
    assertThat(SwarTables.maxGroupProbes(64)).isEqualTo(24);
    assertThat(SwarTables.maxGroupProbes(1024)).isEqualTo(40);
    assertThat(SwarTables.maxGroupProbes(SwarTables.MAX_NUM_GROUPS)).isEqualTo(112);
  }

  public void testExceededProbeLimit() {
    for (int numGroups : new int[] {1, 2, 4, 8, 16, 32, 64, 1024, SwarTables.MAX_NUM_GROUPS}) {
      int limit = SwarTables.maxGroupProbes(numGroups);
      int groupMask = numGroups - 1;
      assertWithMessage("numGroups=%s step=0", numGroups)
          .that(SwarTables.exceededProbeLimit(0, groupMask))
          .isFalse();
      assertWithMessage("numGroups=%s step=%s", numGroups, limit - 1)
          .that(SwarTables.exceededProbeLimit(limit - 1, groupMask))
          .isFalse();
      assertWithMessage("numGroups=%s step=%s", numGroups, limit)
          .that(SwarTables.exceededProbeLimit(limit, groupMask))
          .isTrue();
    }
  }

  public void testCanHaveLongFullGroupChain() {
    assertThat(SwarTables.canHaveLongFullGroupChain(1)).isFalse();
    assertThat(SwarTables.canHaveLongFullGroupChain(2)).isFalse();
    assertThat(SwarTables.canHaveLongFullGroupChain(4)).isFalse();
    assertThat(SwarTables.canHaveLongFullGroupChain(8)).isFalse();
    assertThat(SwarTables.canHaveLongFullGroupChain(16)).isFalse();
    assertThat(SwarTables.canHaveLongFullGroupChain(32)).isTrue();
    assertThat(SwarTables.canHaveLongFullGroupChain(64)).isTrue();
    assertThat(SwarTables.canHaveLongFullGroupChain(SwarTables.MAX_NUM_GROUPS)).isTrue();
  }

  public void testHasLongFullGroupChain_withOffsetAndIsolation() {
    int numGroups = 16;
    int groupMask = numGroups - 1;
    int maxProbes = 8;

    int[] strides = {
      SwarTables.STRIDE_8, SwarTables.STRIDE_16, SwarTables.STRIDE_24, SwarTables.STRIDE_32
    };
    for (int stride : strides) {
      int half = numGroups * stride;
      long[] tables = new long[half * 2];

      // Fill the entire first half; second half must remain completely isolated and report false.
      for (int g = 0; g < numGroups; g++) {
        tables[g * stride] = ALL_HIGH_BITS;
      }
      assertWithMessage("first half full stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(tables, 0, stride, numGroups, maxProbes))
          .isTrue();
      assertWithMessage("second half isolated stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(tables, half, stride, numGroups, maxProbes))
          .isFalse();

      // Craft a wrapping triangular chain in the second half: (maxProbes - 1) full groups must not
      // trigger, while adding the maxProbes-th full group must trigger.
      int startGroup = 14;
      int cur = startGroup;
      tables[half + cur * stride] = ALL_HIGH_BITS;
      for (int step = 1; step < maxProbes - 1; step++) {
        cur = (cur + step) & groupMask;
        tables[half + cur * stride] = ALL_HIGH_BITS;
      }
      assertWithMessage("second half len=maxProbes-1 stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(tables, half, stride, numGroups, maxProbes))
          .isFalse();

      int lastGroup = (cur + (maxProbes - 1)) & groupMask;
      tables[half + lastGroup * stride] = ALL_HIGH_BITS;
      assertWithMessage("second half len=maxProbes stride=%s", stride)
          .that(SwarTables.hasLongFullGroupChain(tables, half, stride, numGroups, maxProbes))
          .isTrue();
    }

    // Small synthetic table with zero empty lanes terminates cleanly and reports true.
    long[] allFull = new long[4 * SwarTables.STRIDE_8];
    for (int g = 0; g < 4; g++) {
      allFull[g * SwarTables.STRIDE_8] = ALL_HIGH_BITS;
    }
    assertThat(SwarTables.hasLongFullGroupChain(allFull, 0, SwarTables.STRIDE_8, 4, 8)).isTrue();
  }

  public void testInsertAndLookupAlternating_allStridesAndBothOffsets() {
    int[] strides = {
      SwarTables.STRIDE_8, SwarTables.STRIDE_16, SwarTables.STRIDE_24, SwarTables.STRIDE_32
    };
    int n = 22;
    Object[] akv = new Object[n * 2];
    for (int i = 0; i < n; i++) {
      akv[i << 1] = "key-" + i;
      akv[(i << 1) + 1] = "val-" + i;
    }

    for (int stride : strides) {
      int numGroups = 4;
      int groupMask = numGroups - 1;
      int half = numGroups * stride;
      long[] tables = new long[half * 2];
      int maxProbes = SwarTables.maxGroupProbes(numGroups);

      for (int i = 0; i < n; i++) {
        Object k = akv[i << 1];
        Object v = akv[(i << 1) + 1];
        assertThat(
                SwarTables.insertAlternating(
                    tables,
                    /* tableStart= */ 0,
                    stride,
                    groupMask,
                    akv,
                    /* keyOffset= */ 0,
                    k,
                    Hashing.smear(k.hashCode()),
                    i,
                    maxProbes))
            .isEqualTo(SwarTables.INSERTED);
        assertThat(
                SwarTables.insertAlternating(
                    tables,
                    /* tableStart= */ half,
                    stride,
                    groupMask,
                    akv,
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
                  tables,
                  /* tableStart= */ 0,
                  stride,
                  groupMask,
                  akv,
                  /* keyOffset= */ 0,
                  "key-13",
                  Hashing.smear("key-13".hashCode()),
                  n,
                  maxProbes))
          .isEqualTo(13);
      assertThat(
              SwarTables.insertAlternating(
                  tables,
                  /* tableStart= */ half,
                  stride,
                  groupMask,
                  akv,
                  /* keyOffset= */ 1,
                  "val-19",
                  Hashing.smear("val-19".hashCode()),
                  n,
                  maxProbes))
          .isEqualTo(19);

      // Verify both dedicated (stride 2/3) and explicit-stride lookupAlternating.
      for (int i = 0; i < n; i++) {
        Object k = akv[i << 1];
        Object v = akv[(i << 1) + 1];
        int hk = Hashing.smear(k.hashCode());
        int hv = Hashing.smear(v.hashCode());
        assertWithMessage("stride forward stride=%s i=%s", stride, i)
            .that(SwarTables.lookupAlternating(tables, 0, stride, half, akv, 0, k, hk))
            .isEqualTo(v);
        assertWithMessage("stride inverse stride=%s i=%s", stride, i)
            .that(SwarTables.lookupAlternating(tables, half, stride, half, akv, 1, v, hv))
            .isEqualTo(k);
        if (stride == SwarTables.STRIDE_8) {
          assertThat(SwarTables.lookupAlternating8(tables, 0, half, akv, 0, k, hk)).isEqualTo(v);
          assertThat(SwarTables.lookupAlternating8(tables, half, half, akv, 1, v, hv)).isEqualTo(k);
        } else if (stride == SwarTables.STRIDE_16) {
          assertThat(SwarTables.lookupAlternating16(tables, 0, half, akv, 0, k, hk)).isEqualTo(v);
          assertThat(SwarTables.lookupAlternating16(tables, half, half, akv, 1, v, hv))
              .isEqualTo(k);
        }
      }

      // Absent keys return null cleanly.
      int missingHash = Hashing.smear("missing".hashCode());
      assertThat(
              SwarTables.lookupAlternating(tables, 0, stride, half, akv, 0, "missing", missingHash))
          .isNull();
      assertThat(
              SwarTables.lookupAlternating(
                  tables, half, stride, half, akv, 1, "missing", missingHash))
          .isNull();
    }
  }

  public void testInsertAndLookupAlternating_singleGroupAndWrapAround() {
    // numGroups = 1 (groupMask = 0) with 7 entries leaves 1 empty lane for miss termination.
    Object[] smallKv = new Object[14];
    long[] singleGroupTable = new long[SwarTables.STRIDE_8];
    for (int i = 0; i < 7; i++) {
      smallKv[i << 1] = "k" + i;
      smallKv[(i << 1) + 1] = "v" + i;
      assertThat(
              SwarTables.insertAlternating(
                  singleGroupTable,
                  /* tableStart= */ 0,
                  SwarTables.STRIDE_8,
                  /* groupMask= */ 0,
                  smallKv,
                  /* keyOffset= */ 0,
                  smallKv[i << 1],
                  Hashing.smear(smallKv[i << 1].hashCode()),
                  i,
                  8))
          .isEqualTo(SwarTables.INSERTED);
    }
    for (int i = 0; i < 7; i++) {
      assertThat(
              SwarTables.lookupAlternating8(
                  singleGroupTable,
                  /* tableStart= */ 0,
                  singleGroupTable.length,
                  smallKv,
                  /* keyOffset= */ 0,
                  "k" + i,
                  Hashing.smear(("k" + i).hashCode())))
          .isEqualTo("v" + i);
    }
    assertThat(
            SwarTables.lookupAlternating8(
                singleGroupTable,
                /* tableStart= */ 0,
                singleGroupTable.length,
                smallKv,
                /* keyOffset= */ 0,
                "absent",
                Hashing.smear("absent".hashCode())))
        .isNull();

    // Triangular wrap-around across full groups: force 10 distinct entries into group 3 (of 4)
    // with distinct top-7-bit H2 tags so 8 fill group 3 and 2 spill to group (3 + 1) & 3 = 0.
    int numGroups = 4;
    int groupMask = numGroups - 1;
    Object[] wrapKv = new Object[20];
    int[] hashes = new int[10];
    boolean[] seenH2 = new boolean[128];
    int found = 0;
    for (int h = 0; found < 10; h++) {
      int smeared = Hashing.smear(h);
      int top7 = smeared >>> 25;
      if ((smeared & groupMask) == 3 && !seenH2[top7]) {
        seenH2[top7] = true;
        hashes[found] = smeared;
        wrapKv[found << 1] = "wrap-k-" + found;
        wrapKv[(found << 1) + 1] = "wrap-v-" + found;
        found++;
      }
    }
    long[] wrapTable = new long[numGroups * SwarTables.STRIDE_32];
    for (int i = 0; i < 10; i++) {
      assertThat(
              SwarTables.insertAlternating(
                  wrapTable,
                  /* tableStart= */ 0,
                  SwarTables.STRIDE_32,
                  groupMask,
                  wrapKv,
                  /* keyOffset= */ 0,
                  wrapKv[i << 1],
                  hashes[i],
                  i,
                  8))
          .isEqualTo(SwarTables.INSERTED);
    }
    for (int i = 0; i < 10; i++) {
      assertThat(
              SwarTables.lookupAlternating(
                  wrapTable,
                  /* tableStart= */ 0,
                  SwarTables.STRIDE_32,
                  wrapTable.length,
                  wrapKv,
                  /* keyOffset= */ 0,
                  wrapKv[i << 1],
                  hashes[i]))
          .isEqualTo("wrap-v-" + i);
    }
    assertThat(
            SwarTables.lookupAlternating(
                wrapTable,
                /* tableStart= */ 0,
                SwarTables.STRIDE_32,
                wrapTable.length,
                wrapKv,
                /* keyOffset= */ 0,
                "absent",
                hashes[0]))
        .isNull();
  }

  public void testInsertAlternating_decoupledTargetAndEntryIndex() {
    // Simulates buildKeepingLast compaction where candidate key lives at a later index in akv
    // while the compacted entryIndex is smaller.
    Object[] kv = new Object[] {"a", "v0", "b", "v1", "c", "v2"};
    long[] table = new long[2 * SwarTables.STRIDE_16];
    assertThat(
            SwarTables.insertAlternating(
                table, 0, SwarTables.STRIDE_16, 1, kv, 0, "a", Hashing.smear("a".hashCode()), 0, 8))
        .isEqualTo(SwarTables.INSERTED);
    // Insert "c" (at kv[4]) using compacted entryIndex = 1, then compact kv[2..3] = ("c", "v2").
    assertThat(
            SwarTables.insertAlternating(
                table, 0, SwarTables.STRIDE_16, 1, kv, 0, "c", Hashing.smear("c".hashCode()), 1, 8))
        .isEqualTo(SwarTables.INSERTED);
    kv[2] = "c";
    kv[3] = "v2";
    assertThat(
            SwarTables.lookupAlternating16(
                table, 0, table.length, kv, 0, "c", Hashing.smear("c".hashCode())))
        .isEqualTo("v2");
  }

  public void testInsertAlternating_identicalHashTagMatchCap() {
    // 12 distinct colliding entries succeed, re-inserting an existing entry on a 12-entry cluster
    // still detects the duplicate, and the 13th distinct colliding entry returns FLOODED.
    int smeared = Hashing.smear(0x1234_5678);
    Object[] collideKv = new Object[26];
    for (int i = 0; i < 13; i++) {
      collideKv[i << 1] = "col-" + i;
      collideKv[(i << 1) + 1] = i;
    }
    long[] tagTable = new long[4 * SwarTables.STRIDE_16];
    for (int i = 0; i < SwarTables.MAX_TAG_MATCHES; i++) {
      assertWithMessage("i=%s", i)
          .that(
              SwarTables.insertAlternating(
                  tagTable,
                  0,
                  SwarTables.STRIDE_16,
                  3,
                  collideKv,
                  0,
                  collideKv[i << 1],
                  smeared,
                  i,
                  8))
          .isEqualTo(SwarTables.INSERTED);
    }
    // Duplicate of the 12th colliding entry (index 11) must still be found cleanly.
    assertThat(
            SwarTables.insertAlternating(
                tagTable, 0, SwarTables.STRIDE_16, 3, collideKv, 0, "col-11", smeared, 12, 8))
        .isEqualTo(11);
    // 13th distinct colliding entry hits ++tagMatches == MAX_TAG_MATCHES (12) -> FLOODED.
    assertThat(
            SwarTables.insertAlternating(
                tagTable, 0, SwarTables.STRIDE_16, 3, collideKv, 0, "col-12", smeared, 12, 8))
        .isEqualTo(SwarTables.FLOODED);
  }

  public void testInsertAlternating_probeStepCap() {
    // When maxProbes = 2 and both group 0 and group 1 are full, inserting into group 0 fails with
    // FLOODED after checking 2 full groups; raising maxProbes to 3 spills to group 3 cleanly.
    Object[] kv = new Object[] {"probe-key", 0};
    long[] probeTable = new long[4 * SwarTables.STRIDE_16];
    probeTable[0] = ALL_HIGH_BITS;
    probeTable[SwarTables.STRIDE_16] = ALL_HIGH_BITS;
    int group0DistinctH2 = 0x2000_0000; // top7 = 0x10 (tag 0x90 != 0x80), low bits = 0
    assertThat(
            SwarTables.insertAlternating(
                probeTable,
                /* tableStart= */ 0,
                SwarTables.STRIDE_16,
                /* groupMask= */ 3,
                kv,
                /* keyOffset= */ 0,
                "probe-fail",
                group0DistinctH2,
                0,
                /* maxProbes= */ 2))
        .isEqualTo(SwarTables.FLOODED);
    assertThat(
            SwarTables.insertAlternating(
                probeTable,
                /* tableStart= */ 0,
                SwarTables.STRIDE_16,
                /* groupMask= */ 3,
                kv,
                /* keyOffset= */ 0,
                "probe-ok",
                group0DistinctH2,
                0,
                /* maxProbes= */ 3))
        .isEqualTo(SwarTables.INSERTED);
  }
}
