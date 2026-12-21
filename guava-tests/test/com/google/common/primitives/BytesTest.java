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

package com.google.common.primitives;

import static com.google.common.collect.testing.Helpers.misleadingSizeCollection;
import static com.google.common.truth.Truth.assertThat;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.testing.NullPointerTester;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Random;
import junit.framework.TestCase;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Unit test for {@link Bytes}.
 *
 * @author Kevin Bourrillion
 */
@NullMarked
@GwtCompatible
public class BytesTest extends TestCase {
  private static final byte[] EMPTY = {};
  private static final byte[] ARRAY1 = {(byte) 1};
  private static final byte[] ARRAY234 = {(byte) 2, (byte) 3, (byte) 4};

  private static final byte[] VALUES = {Byte.MIN_VALUE, -1, 0, 1, Byte.MAX_VALUE};

  // We need to test that our method behaves like the JDK method.
  @SuppressWarnings("InlineMeInliner")
  public void testHashCode() {
    for (byte value : VALUES) {
      assertThat(Bytes.hashCode(value)).isEqualTo(Byte.hashCode(value));
    }
  }

  public void testContains() {
    assertThat(Bytes.contains(EMPTY, (byte) 1)).isFalse();
    assertThat(Bytes.contains(ARRAY1, (byte) 2)).isFalse();
    assertThat(Bytes.contains(ARRAY234, (byte) 1)).isFalse();
    assertThat(Bytes.contains(new byte[] {(byte) -1}, (byte) -1)).isTrue();
    assertThat(Bytes.contains(ARRAY234, (byte) 2)).isTrue();
    assertThat(Bytes.contains(ARRAY234, (byte) 3)).isTrue();
    assertThat(Bytes.contains(ARRAY234, (byte) 4)).isTrue();
  }

  public void testIndexOf() {
    assertThat(Bytes.indexOf(EMPTY, (byte) 1)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY1, (byte) 2)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY234, (byte) 1)).isEqualTo(-1);
    assertThat(Bytes.indexOf(new byte[] {(byte) -1}, (byte) -1)).isEqualTo(0);
    assertThat(Bytes.indexOf(ARRAY234, (byte) 2)).isEqualTo(0);
    assertThat(Bytes.indexOf(ARRAY234, (byte) 3)).isEqualTo(1);
    assertThat(Bytes.indexOf(ARRAY234, (byte) 4)).isEqualTo(2);
    assertThat(Bytes.indexOf(new byte[] {(byte) 2, (byte) 3, (byte) 2, (byte) 3}, (byte) 3))
        .isEqualTo(1);
  }

  public void testIndexOfIndexed() {
    assertThat(Bytes.indexOf(EMPTY, (byte) 1, 0, 0)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY1, (byte) 2, 0, 1)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY234, (byte) 1, 0, 3)).isEqualTo(-1);
    assertThat(Bytes.indexOf(new byte[] {(byte) -1}, (byte) -1, 0, 1)).isEqualTo(0);
    assertThat(Bytes.indexOf(ARRAY234, (byte) 2, 0, 3)).isEqualTo(0);
    assertThat(Bytes.indexOf(ARRAY234, (byte) 2, 0, 0)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY234, (byte) 2, 1, 3)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY234, (byte) 3, 1, 2)).isEqualTo(1);
    assertThat(Bytes.indexOf(ARRAY234, (byte) 3, 0, 1)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY234, (byte) 4, 2, 3)).isEqualTo(2);
    assertThat(Bytes.indexOf(ARRAY234, (byte) 4, 0, 2)).isEqualTo(-1);
    assertThat(Bytes.indexOf(new byte[] {(byte) 2, (byte) 3, (byte) 2, (byte) 3}, (byte) 3, 2, 4))
        .isEqualTo(3);
    assertThat(Bytes.indexOf(new byte[] {(byte) 3, (byte) 3, (byte) 3, (byte) 3}, (byte) 3, 1, 3))
        .isEqualTo(1);

    assertThrows(IndexOutOfBoundsException.class, () -> Bytes.indexOf(ARRAY234, (byte) 2, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Bytes.indexOf(ARRAY234, (byte) 2, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Bytes.indexOf(ARRAY234, (byte) 2, 2, 1));
  }

  public void testIndexOf_arrayTarget() {
    assertThat(Bytes.indexOf(EMPTY, EMPTY)).isEqualTo(0);
    assertThat(Bytes.indexOf(ARRAY234, EMPTY)).isEqualTo(0);
    assertThat(Bytes.indexOf(EMPTY, ARRAY234)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY234, ARRAY1)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY1, ARRAY234)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY1, ARRAY1)).isEqualTo(0);
    assertThat(Bytes.indexOf(ARRAY234, ARRAY234)).isEqualTo(0);
    assertThat(Bytes.indexOf(ARRAY234, new byte[] {(byte) 2, (byte) 3})).isEqualTo(0);
    assertThat(Bytes.indexOf(ARRAY234, new byte[] {(byte) 3, (byte) 4})).isEqualTo(1);
    assertThat(Bytes.indexOf(ARRAY234, new byte[] {(byte) 3})).isEqualTo(1);
    assertThat(Bytes.indexOf(ARRAY234, new byte[] {(byte) 4})).isEqualTo(2);
    assertThat(
            Bytes.indexOf(
                new byte[] {(byte) 2, (byte) 3, (byte) 3, (byte) 3, (byte) 3},
                new byte[] {(byte) 3}))
        .isEqualTo(1);
    assertThat(
            Bytes.indexOf(
                new byte[] {(byte) 2, (byte) 3, (byte) 2, (byte) 3, (byte) 4, (byte) 2, (byte) 3},
                new byte[] {(byte) 2, (byte) 3, (byte) 4}))
        .isEqualTo(2);
    assertThat(
            Bytes.indexOf(
                new byte[] {(byte) 2, (byte) 2, (byte) 3, (byte) 4, (byte) 2, (byte) 3, (byte) 4},
                new byte[] {(byte) 2, (byte) 3, (byte) 4}))
        .isEqualTo(1);
    assertThat(
            Bytes.indexOf(
                new byte[] {(byte) 4, (byte) 3, (byte) 2},
                new byte[] {(byte) 2, (byte) 3, (byte) 4}))
        .isEqualTo(-1);
  }

  public void testIndexOf_arrayTargetIndexed() {
    assertThat(Bytes.indexOf(EMPTY, EMPTY, 0, 0)).isEqualTo(0);
    assertThat(Bytes.indexOf(ARRAY234, EMPTY, 0, 3)).isEqualTo(0);
    assertThat(Bytes.indexOf(ARRAY234, EMPTY, 1, 3)).isEqualTo(1);
    assertThat(Bytes.indexOf(ARRAY234, EMPTY, 2, 2)).isEqualTo(2);
    assertThat(Bytes.indexOf(ARRAY234, EMPTY, 3, 3)).isEqualTo(3);
    assertThat(Bytes.indexOf(EMPTY, ARRAY234, 0, 0)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY234, ARRAY1, 0, 3)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY1, ARRAY234, 0, 1)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY1, ARRAY1, 0, 1)).isEqualTo(0);
    assertThat(Bytes.indexOf(ARRAY1, ARRAY1, 0, 0)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY1, ARRAY1, 1, 1)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY234, ARRAY234, 0, 3)).isEqualTo(0);
    assertThat(Bytes.indexOf(ARRAY234, ARRAY234, 0, 2)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY234, ARRAY234, 1, 3)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY234, new byte[] {(byte) 2, (byte) 3}, 0, 3)).isEqualTo(0);
    assertThat(Bytes.indexOf(ARRAY234, new byte[] {(byte) 2, (byte) 3}, 0, 2)).isEqualTo(0);
    assertThat(Bytes.indexOf(ARRAY234, new byte[] {(byte) 2, (byte) 3}, 0, 1)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY234, new byte[] {(byte) 2, (byte) 3}, 1, 3)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY234, new byte[] {(byte) 3, (byte) 4}, 0, 3)).isEqualTo(1);
    assertThat(Bytes.indexOf(ARRAY234, new byte[] {(byte) 3, (byte) 4}, 1, 3)).isEqualTo(1);
    assertThat(Bytes.indexOf(ARRAY234, new byte[] {(byte) 3, (byte) 4}, 1, 2)).isEqualTo(-1);
    assertThat(Bytes.indexOf(ARRAY234, new byte[] {(byte) 3}, 1, 2)).isEqualTo(1);
    assertThat(Bytes.indexOf(ARRAY234, new byte[] {(byte) 4}, 2, 3)).isEqualTo(2);
    assertThat(
            Bytes.indexOf(
                new byte[] {(byte) 2, (byte) 3, (byte) 3, (byte) 3, (byte) 3},
                new byte[] {(byte) 3},
                2,
                5))
        .isEqualTo(2);
    assertThat(
            Bytes.indexOf(
                new byte[] {(byte) 2, (byte) 3, (byte) 2, (byte) 3, (byte) 4, (byte) 2, (byte) 3},
                new byte[] {(byte) 2, (byte) 3, (byte) 4},
                0,
                7))
        .isEqualTo(2);
    assertThat(
            Bytes.indexOf(
                new byte[] {(byte) 2, (byte) 3, (byte) 2, (byte) 3, (byte) 4, (byte) 2, (byte) 3},
                new byte[] {(byte) 2, (byte) 3, (byte) 4},
                2,
                5))
        .isEqualTo(2);
    assertThat(
            Bytes.indexOf(
                new byte[] {(byte) 2, (byte) 3, (byte) 2, (byte) 3, (byte) 4, (byte) 2, (byte) 3},
                new byte[] {(byte) 2, (byte) 3, (byte) 4},
                2,
                4))
        .isEqualTo(-1);
    assertThat(
            Bytes.indexOf(
                new byte[] {(byte) 2, (byte) 2, (byte) 3, (byte) 4, (byte) 2, (byte) 3, (byte) 4},
                new byte[] {(byte) 2, (byte) 3, (byte) 4},
                2,
                7))
        .isEqualTo(4);
    assertThat(
            Bytes.indexOf(
                new byte[] {(byte) 4, (byte) 3, (byte) 2},
                new byte[] {(byte) 2, (byte) 3, (byte) 4},
                0,
                3))
        .isEqualTo(-1);

    assertThrows(IndexOutOfBoundsException.class, () -> Bytes.indexOf(ARRAY234, ARRAY1, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Bytes.indexOf(ARRAY234, ARRAY1, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Bytes.indexOf(ARRAY234, ARRAY1, 2, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Bytes.indexOf(ARRAY234, EMPTY, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Bytes.indexOf(ARRAY234, EMPTY, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Bytes.indexOf(ARRAY234, EMPTY, 2, 1));
  }

  public void testIndexOfByte_allByteValues() {
    byte[] array = new byte[700];
    int[] positions = {0, 1, 63, 64, 65, 511, 512, 699};
    for (int value = Byte.MIN_VALUE; value <= Byte.MAX_VALUE; value++) {
      byte target = (byte) value;
      byte filler = (byte) ~value;
      Arrays.fill(array, filler);
      assertThat(Bytes.indexOf(array, target)).isEqualTo(-1);
      assertThat(Bytes.contains(array, target)).isFalse();
      int pos = positions[(value - Byte.MIN_VALUE) % positions.length];
      array[pos] = target;
      assertThat(Bytes.indexOf(array, target)).isEqualTo(pos);
      assertThat(Bytes.contains(array, target)).isTrue();
    }
  }

  public void testIndexOf_largeSearchThresholdBoundary() {
    int[] needleLengths = {1, 2, 16, 17};
    int[] maxOffsets = {255, 256, 257};
    for (int m : needleLengths) {
      byte[] target = new byte[m];
      Arrays.fill(target, (byte) 7);
      target[m - 1] = (byte) 9;
      for (int maxOffset : maxOffsets) {
        int n = maxOffset + m;
        byte[] array = new byte[n];
        Arrays.fill(array, (byte) 1);
        assertThat(Bytes.indexOf(array, target)).isEqualTo(-1);

        int[] positions = {0, 63, 64, maxOffset};
        for (int pos : positions) {
          byte[] copy = Arrays.copyOf(array, array.length);
          System.arraycopy(target, 0, copy, pos, m);
          assertThat(Bytes.indexOf(copy, target)).isEqualTo(pos);
        }
      }
    }
  }

  public void testIndexOf_directTwoWayThresholdBoundary() {
    byte[] target = {1, 2, 3, 4, 5, 6, 7, 8};
    int[] maxOffsets = {511, 512, 513};
    for (int maxOffset : maxOffsets) {
      byte[] array = new byte[maxOffset + target.length];
      assertThat(Bytes.indexOf(array, target)).isEqualTo(-1);

      int[] positions = {0, 63, 64, maxOffset};
      for (int pos : positions) {
        byte[] copy = Arrays.copyOf(array, array.length);
        System.arraycopy(target, 0, copy, pos, target.length);
        assertThat(Bytes.indexOf(copy, target)).isEqualTo(pos);
      }
    }
  }

  public void testIndexOfByte_subrangeExcludesMatchesOutsideRange() {
    byte[] array = new byte[1200];
    array[99] = 42;
    array[1000] = 42;
    assertThat(Bytes.indexOf(array, (byte) 42, 100, 1000)).isEqualTo(-1);
    array[100] = 42;
    assertThat(Bytes.indexOf(array, (byte) 42, 100, 1000)).isEqualTo(100);
    array[100] = 0;
    array[999] = 42;
    assertThat(Bytes.indexOf(array, (byte) 42, 100, 1000)).isEqualTo(999);
  }

  public void testIndexOf_twoByteTargetFrequentFirstByteMiss() {
    byte[] array = new byte[1400];
    for (int i = 0; i < array.length; i++) {
      array[i] = (byte) ((i & 1) == 0 ? -128 : 1);
    }
    byte[] target = {(byte) -128, (byte) 127};
    assertThat(Bytes.indexOf(array, target)).isEqualTo(-1);
  }

  public void testIndexOf_twoByteTargetFrequentFirstByteMatches() {
    byte[] array = new byte[1400];
    for (int i = 0; i < array.length; i++) {
      array[i] = (byte) ((i & 1) == 0 ? -128 : 1);
    }
    byte[] target = {(byte) -128, (byte) 127};
    int[] positions = {0, 62, 63, 64, 85, 319, 575, 576, 1087, 1088, 1398};
    for (int pos : positions) {
      byte saved0 = array[pos];
      byte saved1 = array[pos + 1];
      array[pos] = target[0];
      array[pos + 1] = target[1];
      assertThat(Bytes.indexOf(array, target)).isEqualTo(pos);
      assertThat(Bytes.indexOf(array, target, pos, pos + 2)).isEqualTo(pos);
      assertThat(Bytes.indexOf(array, target, pos + 1, array.length)).isEqualTo(-1);
      assertThat(Bytes.indexOf(array, target, 0, pos + 1)).isEqualTo(-1);
      array[pos] = saved0;
      array[pos + 1] = saved1;
    }
  }

  public void testIndexOf_arrayTargetIdenticalEndpointsInteriorMismatch() {
    byte[] array = new byte[1200];
    byte[] target = new byte[24];
    target[12] = 7;
    assertThat(Bytes.indexOf(array, target)).isEqualTo(-1);
    System.arraycopy(target, 0, array, 900, target.length);
    assertThat(Bytes.indexOf(array, target)).isEqualTo(900);

    array = new byte[1200];
    byte[] sameMidTarget = new byte[24];
    sameMidTarget[11] = 9;
    assertThat(Bytes.indexOf(array, sameMidTarget)).isEqualTo(-1);
    System.arraycopy(sameMidTarget, 0, array, 901, sameMidTarget.length);
    assertThat(Bytes.indexOf(array, sameMidTarget)).isEqualTo(901);
  }

  public void testIndexOf_arrayTargetLongNeedleDirectTwoWay() {
    Random rng = new Random(17);
    int[] needleLengths = {32, 48, 64, 255, 256, 300, 600};
    for (int m : needleLengths) {
      byte[] array = new byte[m + 2000];
      for (int i = 0; i < array.length; i++) {
        array[i] = (byte) ('a' + rng.nextInt(25));
      }
      byte[] target = new byte[m];
      for (int i = 0; i < m; i++) {
        target[i] = (byte) ('a' + rng.nextInt(25));
      }
      target[m - 1] = (byte) 'z'; // Absent from haystack.
      assertThat(Bytes.indexOf(array, target)).isEqualTo(-1);

      int[] matchPositions = {0, 63, 64, 512, array.length - m};
      for (int pos : matchPositions) {
        byte[] copy = Arrays.copyOf(array, array.length);
        System.arraycopy(target, 0, copy, pos, m);
        assertThat(Bytes.indexOf(copy, target)).isEqualTo(pos);
        assertThat(Bytes.indexOf(copy, target, pos, pos + m)).isEqualTo(pos);
        if (pos > 0) {
          assertThat(Bytes.indexOf(copy, target, 0, pos + m - 1)).isEqualTo(-1);
        }
      }
    }
  }

  public void testIndexOf_arrayTargetDirectTwoWayMatchAfterInitialMismatch() {
    int m = 256;
    byte[] target = new byte[m];
    Arrays.fill(target, (byte) 'a');
    target[1] = (byte) 'b';

    // m = 256, n = 800 -> limit = 544 >= max(256, 512); direct findTwoWay checks j = 0,
    // mismatches at target[1] ('a' != 'b'), shifts past j = 0, and finds the true match at 1.
    byte[] array = new byte[800];
    Arrays.fill(array, (byte) 'a');
    System.arraycopy(target, 0, array, 1, m);
    assertThat(Bytes.indexOf(array, target)).isEqualTo(1);
  }

  public void testIndexOf_arrayTargetEscalationMatchImmediatelyAfterBudgetHandoff() {
    int m = 300;
    byte[] target = new byte[m];
    Arrays.fill(target, (byte) 'a');
    target[1] = (byte) 'b';

    // m = 300, n = 610 -> limit = 310 < 512; decoy at match = 0 exhausts badWork and hands off at
    // match + 1 = 1, where the true match begins.
    byte[] array = new byte[610];
    Arrays.fill(array, (byte) 'a');
    System.arraycopy(target, 0, array, 1, m);
    assertThat(Bytes.indexOf(array, target)).isEqualTo(1);
  }

  public void testIndexOf_arrayTargetTwoWayBmhWindowBoundary() {
    int[] needleLengths = {255, 256, 257};
    for (int m : needleLengths) {
      byte[] target = new byte[m];
      Arrays.fill(target, (byte) 'a');
      target[m - 255] = (byte) 'x';
      target[m - 1] = (byte) 'z';

      // findTwoWay enters at j = 0 and advances 1 byte per 'a' step to j = 100, probing
      // array[100 + m - 1] == array[354 + (m - 255)] == 'x'. A window shift of 254 lands at
      // matchPos = 354, whereas BMH_MAX_SHIFT - 2 would shift 255 and overshoot.
      byte[] array = new byte[1000];
      Arrays.fill(array, (byte) 'a');
      int matchPos = 354;
      System.arraycopy(target, 0, array, matchPos, m);
      assertThat(Bytes.indexOf(array, target)).isEqualTo(matchPos);
    }
  }

  public void testIndexOf_arrayTargetTwoWayDefaultShiftOutsideWindow() {
    int m = 256;
    byte[] target = new byte[m];
    Arrays.fill(target, (byte) 'a');
    target[0] = (byte) 'w';
    target[m - 1] = (byte) 'z';

    // At j = 99, array[99 + 255] == array[354] == 'w' (outside BMH's 254-byte interior scan),
    // exercising defaultShift = 255 jumping directly to matchPos = 354.
    byte[] array = new byte[1000];
    Arrays.fill(array, (byte) 'a');
    int matchPos = 354;
    System.arraycopy(target, 0, array, matchPos, m);
    assertThat(Bytes.indexOf(array, target)).isEqualTo(matchPos);
  }

  public void testIndexOf_arrayTargetHugeNeedleShortWindowSkipsUpfrontTwoWay() {
    int m = 10_000;
    int limit = 520;
    byte[] target = new byte[m];
    Arrays.fill(target, (byte) 'a');
    target[0] = (byte) 'c';
    target[m - 1] = (byte) 'b';

    // limit = 520 >= 512 but < m, so indexOfArrayLarge stays in the indexOfByte step loop without
    // paying O(m) maximalSuffix setup upfront.
    byte[] array = new byte[m + limit];
    Arrays.fill(array, (byte) 'a');
    assertThat(Bytes.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, limit, m);
    assertThat(Bytes.indexOf(array, target)).isEqualTo(limit);
  }

  public void testIndexOf_arrayTargetBudgetEscalationShortNeedle() {
    int[] needleLengths = {2, 4, 7};
    for (int m : needleLengths) {
      byte[] array = new byte[1024];
      Arrays.fill(array, (byte) 'a');
      byte[] target = new byte[m];
      Arrays.fill(target, (byte) 'a');
      target[1] = (byte) 'b';
      assertThat(Bytes.indexOf(array, target)).isEqualTo(-1);

      int matchPos = array.length - m;
      System.arraycopy(target, 0, array, matchPos, m);
      assertThat(Bytes.indexOf(array, target)).isEqualTo(matchPos);
    }
  }

  public void testIndexOf_arrayTargetBudgetEscalationTightEightByteNeedle() {
    // n = 518, m = 8 -> max offset limit - fromIndex = 510 < 512 (511 candidate positions),
    // forcing budget escalation into findTwoWay.
    byte[] array = new byte[518];
    Arrays.fill(array, (byte) 'a');
    byte[] target = new byte[8];
    Arrays.fill(target, (byte) 'a');
    target[1] = (byte) 'b';
    assertThat(Bytes.indexOf(array, target)).isEqualTo(-1);

    int matchPos = array.length - target.length;
    System.arraycopy(target, 0, array, matchPos, target.length);
    assertThat(Bytes.indexOf(array, target)).isEqualTo(matchPos);
  }

  public void testIndexOf_arrayTargetDirectTwoWayMediumNeedle() {
    int[] needleLengths = {8, 16, 31};
    for (int m : needleLengths) {
      byte[] array = new byte[1024];
      Arrays.fill(array, (byte) 'a');
      byte[] target = new byte[m];
      Arrays.fill(target, (byte) 'a');
      target[1] = (byte) 'b';
      assertThat(Bytes.indexOf(array, target)).isEqualTo(-1);

      int matchPos = array.length - m;
      System.arraycopy(target, 0, array, matchPos, m);
      assertThat(Bytes.indexOf(array, target)).isEqualTo(matchPos);
    }
  }

  public void testIndexOf_arrayTargetBudgetEscalationLengthThree() {
    // Exercises budget escalation into findTwoWay at the m == 3 boundary: every index k % 3 == 0
    // matches target[0] ('a') and target[2] ('c') while failing on target[1] ('b'), exhausting
    // badWork into findTwoWay before the match position.
    byte[] target = {(byte) 'a', (byte) 'b', (byte) 'c'};
    byte[] pattern = {(byte) 'a', (byte) 'x', (byte) 'c'};
    byte[] array = new byte[1024];
    for (int i = 0; i < array.length; i++) {
      array[i] = pattern[i % 3];
    }
    assertThat(Bytes.indexOf(array, target)).isEqualTo(-1);

    int matchPos = array.length - 3;
    System.arraycopy(target, 0, array, matchPos, target.length);
    assertThat(Bytes.indexOf(array, target)).isEqualTo(matchPos);
  }

  public void testIndexOf_arrayTargetTightHaystackLongNeedleEscalation() {
    // limit = 310 < TWO_WAY_DIRECT_MIN_REMAINING (512), so direct Two-Way is skipped and budget
    // exhaustion escalates for both distinct and identical endpoints on miss and match checks.
    int m = 300;
    int n = m + 310;

    byte[] distinctTarget = new byte[m];
    Arrays.fill(distinctTarget, (byte) 'a');
    distinctTarget[m - 1] = (byte) 'b';
    distinctTarget[1] = (byte) 'c';
    byte[] distinctHaystack = new byte[n];
    Arrays.fill(distinctHaystack, (byte) 'a');
    // Decoys at m - 1 and m trigger badWork escalation at match = 0 into findTwoWay (before the
    // match planted at n - m = 310).
    distinctHaystack[m - 1] = (byte) 'b';
    distinctHaystack[m] = (byte) 'b';
    assertThat(Bytes.indexOf(distinctHaystack, distinctTarget)).isEqualTo(-1);
    System.arraycopy(distinctTarget, 0, distinctHaystack, n - m, m);
    assertThat(Bytes.indexOf(distinctHaystack, distinctTarget)).isEqualTo(n - m);

    byte[] sameTarget = new byte[m];
    Arrays.fill(sameTarget, (byte) 'a');
    sameTarget[1] = (byte) 'c';
    byte[] sameHaystack = new byte[n];
    Arrays.fill(sameHaystack, (byte) 'a');
    assertThat(Bytes.indexOf(sameHaystack, sameTarget)).isEqualTo(-1);
    System.arraycopy(sameTarget, 0, sameHaystack, n - m, m);
    assertThat(Bytes.indexOf(sameHaystack, sameTarget)).isEqualTo(n - m);
  }

  public void testIndexOf_arrayTargetTwoWayPeriodicSkipWhileMemorized() {
    // Periodic target "abc"*100 + "ab" (m = 302, c = 2, p = 3, memory = 299).
    // Breaks at index 1 and 67 force indexOfArray -> findTwoWay (at j = 1), where j = 66 matches
    // the right half [68, 367), fails the left half at 67, and sets j = 69, memory = 299. Planting
    // a valid match right at j + memory = 368 puts 'c' at j + 301 = 370 (skip = 2 > 0 while
    // memory = 299 > 0), guarding j += max(skip, memory) against overshoot.
    byte[] target = new byte[302];
    for (int i = 0; i < target.length; i++) {
      target[i] = (byte) ('a' + (i % 3));
    }
    byte[] array = new byte[1000];
    for (int i = 0; i < array.length; i++) {
      array[i] = (byte) ('a' + (i % 3));
    }
    array[1] = (byte) 'x';
    array[67] = (byte) 'x';
    System.arraycopy(target, 0, array, 368, target.length);

    assertThat(Bytes.indexOf(array, target)).isEqualTo(368);
    assertThat(Bytes.indexOf(array, target, 0, 368 + target.length - 1)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTargetTwoWayPeriodicRightHalfMismatchWhileMemorized() {
    // Same periodic target (m = 302, c = 2, p = 3, memory = 299): at j = 69 with memory = 299,
    // array[370] stays 'b' (skip == 0) while array[369] = 'x' triggers a right-half mismatch inside
    // [memory, m - 1).
    byte[] target = new byte[302];
    for (int i = 0; i < target.length; i++) {
      target[i] = (byte) ('a' + (i % 3));
    }
    byte[] array = new byte[1000];
    for (int i = 0; i < array.length; i++) {
      array[i] = (byte) ('a' + (i % 3));
    }
    array[1] = (byte) 'x';
    array[67] = (byte) 'x';
    array[369] = (byte) 'x';
    assertThat(Bytes.indexOf(array, target, 0, 372 + target.length - 1)).isEqualTo(-1);
    assertThat(Bytes.indexOf(array, target)).isEqualTo(372);

    System.arraycopy(target, 0, array, 370, target.length);
    assertThat(Bytes.indexOf(array, target)).isEqualTo(370);
  }

  public void testIndexOf_arrayTargetTwoWayAllConstantNeedle() {
    // All-constant periodic needle has critical split c == 0, p == 1.
    byte[] target = new byte[300];
    byte[] array = new byte[1500];
    for (int p = 250; p < 1100; p += 250) {
      array[p] = (byte) 1;
    }
    assertThat(Bytes.indexOf(array, target, 0, 1299)).isEqualTo(-1);
    assertThat(Bytes.indexOf(array, target)).isEqualTo(1001);
  }

  public void testIndexOf_arrayTargetTwoWayNonPeriodicCriticalSplits() {
    // Construct non-periodic needles whose critical split lands at c = 1, c = m - 1, and c = m / 2,
    // using signed byte extremes (-128, -1, 0, 127) to verify signed ordering in maximalSuffix.
    byte[][] targets = new byte[4][];
    // c = 1 (descending head)
    targets[0] = new byte[300];
    Arrays.fill(targets[0], (byte) -128);
    targets[0][0] = (byte) 127;
    // c = m - 1 (ascending tail; exercises lastOff - start == 0 in findTwoWay)
    targets[1] = new byte[300];
    Arrays.fill(targets[1], (byte) -1);
    targets[1][299] = (byte) 127;
    // c = m / 2, identical endpoints & midpoint
    targets[2] = new byte[300];
    Arrays.fill(targets[2], (byte) 0);
    targets[2][149] = (byte) -128;
    // c = 150 (s1 = (150, 136), s2 = (14, 286)), right half matches 135 zero bytes before
    // mismatching at offset 135 (index 285).
    targets[3] = new byte[300];
    targets[3][14] = (byte) -128;
    targets[3][149] = (byte) -128;
    targets[3][285] = (byte) -1;

    for (int t = 0; t < targets.length; t++) {
      byte[] target = targets[t];
      byte[] array = new byte[1500];
      for (int i = 0; i < array.length; i++) {
        array[i] = target[i % 2];
      }
      if (t == 1) {
        // Seed decoy last-byte hits with interior mismatches so findTwoWay exercises skip == 0 and
        // left-half mismatch at c == m - 1 (lastOff - start == 0).
        array[350] = (byte) 127;
        array[52] = (byte) 0;
        array[650] = (byte) 127;
        array[352] = (byte) 0;
        array[950] = (byte) 127;
        array[652] = (byte) 0;
      }
      assertThat(Bytes.indexOf(array, target)).isEqualTo(-1);

      int matchPos = 1100;
      System.arraycopy(target, 0, array, matchPos, target.length);
      assertThat(Bytes.indexOf(array, target)).isEqualTo(matchPos);
    }
  }

  public void testIndexOf_arrayTargetEqualLengthAndSelfAlias() {
    byte[] array = new byte[700];
    for (int i = 0; i < array.length; i++) {
      array[i] = (byte) (i * 31);
    }
    assertThat(Bytes.indexOf(array, array)).isEqualTo(0);
    assertThat(Bytes.indexOf(array, array, 0, array.length)).isEqualTo(0);
    assertThat(Bytes.indexOf(array, array, 1, array.length)).isEqualTo(-1);

    int[] diffPositions = {0, 1, 31, 32, 128, 300, 698, 699};
    for (int diffPos : diffPositions) {
      byte[] copy = Arrays.copyOf(array, array.length);
      copy[diffPos] ^= 1;
      assertThat(Bytes.indexOf(array, copy)).isEqualTo(-1);
    }
  }

  public void testIndexOf_arrayTargetExhaustiveBinaryPatterns() {
    Random rng = new Random(0xBEEFL);
    byte[] haystack = new byte[20];
    for (int trial = 0; trial < 40; trial++) {
      for (int i = 0; i < haystack.length; i++) {
        haystack[i] = (byte) rng.nextInt(2);
      }
      for (int m = 1; m <= 6; m++) {
        byte[] needle = new byte[m];
        for (int mask = 0; mask < (1 << m); mask++) {
          for (int b = 0; b < m; b++) {
            needle[b] = (byte) ((mask >>> b) & 1);
          }
          int expected = naiveIndexOf(haystack, needle, 0, haystack.length);
          assertThat(Bytes.indexOf(haystack, needle)).isEqualTo(expected);
        }
      }
    }
  }

  public void testIndexOf_arrayTargetRandomizedDifferential() {
    Random rng = new Random(0x1234_5678L);
    byte[][] alphabets = {
      {0, 1},
      {0, 1, 2},
      {Byte.MIN_VALUE, -1, 0, 1, Byte.MAX_VALUE},
    };
    int[] haystackLengths = {0, 1, 2, 3, 15, 64, 65, 255, 256, 400, 900, 1500};
    int[] needleLengths = {0, 1, 2, 3, 4, 7, 16, 47, 48, 64, 128, 255, 256, 300};

    for (byte[] alphabet : alphabets) {
      for (int trial = 0; trial < 80; trial++) {
        int n = haystackLengths[rng.nextInt(haystackLengths.length)];
        int m = needleLengths[rng.nextInt(needleLengths.length)];
        byte[] array = new byte[n];
        for (int i = 0; i < n; i++) {
          array[i] = alphabet[rng.nextInt(alphabet.length)];
        }
        byte[] target = new byte[m];
        for (int i = 0; i < m; i++) {
          target[i] = alphabet[rng.nextInt(alphabet.length)];
        }
        // Optionally plant a match so both hit and miss paths are exercised.
        if (m > 0 && m <= n && rng.nextBoolean()) {
          int plant = rng.nextInt(n - m + 1);
          System.arraycopy(target, 0, array, plant, m);
        }
        int from = n == 0 ? 0 : rng.nextInt(n + 1);
        int to = from + rng.nextInt(n - from + 1);
        int expected = naiveIndexOf(array, target, from, to);
        assertThat(Bytes.indexOf(array, target, from, to)).isEqualTo(expected);
      }
    }
  }

  public void testIndexOf_arrayTargetTwoWaySlowShiftUnitSteps() {
    int m = 256;
    byte[] target = new byte[m];
    Arrays.fill(target, (byte) 'a');
    target[m - 1] = (byte) 'b';

    byte[] array = new byte[4000];
    Arrays.fill(array, (byte) 'a');
    assertThat(Bytes.indexOf(array, target)).isEqualTo(-1);

    // Plant a false-positive last byte (broken by 'c' inside prefix) before a true match,
    // exercising resumption after a candidate mismatch during BMH unit-shift runs.
    array[1500] = (byte) 'c';
    array[1500 + m - 1] = (byte) 'b';
    assertThat(Bytes.indexOf(array, target)).isEqualTo(-1);

    int matchPos = 3200;
    array[matchPos + m - 1] = (byte) 'b';
    assertThat(Bytes.indexOf(array, target)).isEqualTo(matchPos);
    assertThat(Bytes.indexOf(array, target, 0, matchPos + m - 1)).isEqualTo(-1);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTargetLinearTimeAdversarialPrefixMismatch() {
    int n = 1_000_000;
    int m = 250_000;
    byte[] allA = new byte[n];
    Arrays.fill(allA, (byte) 'a');
    byte[] prefixNeedle = new byte[m];
    Arrays.fill(prefixNeedle, (byte) 'a');
    prefixNeedle[m - 1] = (byte) 'b';
    assertThat(Bytes.indexOf(allA, prefixNeedle)).isEqualTo(-1);
    allA[n - 1] = (byte) 'b';
    assertThat(Bytes.indexOf(allA, prefixNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTargetLinearTimeAdversarialMidMismatch() {
    int n = 1_000_000;
    int m = 250_000;
    byte[] allA = new byte[n];
    Arrays.fill(allA, (byte) 'a');
    // Identical endpoints and midpoint with an off-center mismatch, forcing Two-Way verification
    // on a uniform haystack where every position matches the last byte.
    byte[] midNeedle = new byte[m];
    Arrays.fill(midNeedle, (byte) 'a');
    midNeedle[m / 2 - 1] = (byte) 'b';
    assertThat(Bytes.indexOf(allA, midNeedle)).isEqualTo(-1);
    allA[n - m + (m / 2 - 1)] = (byte) 'b';
    assertThat(Bytes.indexOf(allA, midNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTargetLinearTimeAdversarialNonPeriodicTwoWay() {
    int n = 1_000_000;
    int m = 250_000;
    byte[] abHaystack = new byte[n];
    for (int i = 0; i < n; i++) {
      abHaystack[i] = (byte) ((i & 1) == 0 ? 'a' : 'b');
    }
    byte[] abNeedle = new byte[m];
    for (int i = 0; i < m; i++) {
      abNeedle[i] = (byte) ((i & 1) == 0 ? 'a' : 'b');
    }
    abNeedle[m / 2 - 2] = (byte) 'c';
    abNeedle[m / 2 - 1] = (byte) 'd';
    assertThat(Bytes.indexOf(abHaystack, abNeedle)).isEqualTo(-1);
    System.arraycopy(abNeedle, 0, abHaystack, n - m, m);
    assertThat(Bytes.indexOf(abHaystack, abNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTargetLinearTimeAdversarialPeriodicTwoWay() {
    // Truly periodic needle ("dcab" repeated, p = 4) with left-half breaks every m bytes to guard
    // Two-Way memory = m - twShift retention.
    int n = 1_000_004;
    int m = 250_000;
    byte[] pattern = {(byte) 'd', (byte) 'c', (byte) 'a', (byte) 'b'};
    byte[] needle = new byte[m];
    for (int i = 0; i < m; i++) {
      needle[i] = pattern[i & 3];
    }
    byte[] haystack = new byte[n];
    for (int i = 0; i < n; i++) {
      haystack[i] = pattern[i & 3];
    }
    haystack[1] = (byte) 'x';
    haystack[250_001] = (byte) 'x';
    haystack[500_001] = (byte) 'x';
    haystack[750_001] = (byte) 'x';
    assertThat(Bytes.indexOf(haystack, needle, 0, 1_000_000)).isEqualTo(-1);
    assertThat(Bytes.indexOf(haystack, needle)).isEqualTo(750_004);
  }

  public void testIndexOf_arrayTargetMismatchLengthBoundary() {
    // Exercises right-half findMismatch around the Arrays.mismatch threshold (len > 7):
    // with target[0] = 'z' and remaining bytes constant, critical factorization picks c = 1 so
    // right-half length (lastOff - 1) spans 7, 8, and 9 for needle lengths 9, 10, and 11.
    for (int m : new int[] {9, 10, 11}) {
      byte[] target = new byte[m];
      Arrays.fill(target, (byte) 'a');
      target[0] = (byte) 'z';

      int n = 600;
      int[] mismatchOffsets = {1, m / 2, m - 2};
      for (int mismatchOff : mismatchOffsets) {
        byte[] haystack = new byte[n];
        Arrays.fill(haystack, (byte) 'a');
        // findTwoWay starts at j = 0 and advances by twShift = m, landing at 10 * m.
        // Matching target[0] = 'z' ensures the miss check exercises right-half findMismatch on 'x'.
        haystack[10 * m] = (byte) 'z';
        haystack[10 * m + mismatchOff] = (byte) 'x';
        assertThat(Bytes.indexOf(haystack, target)).isEqualTo(-1);

        int matchPos = n - m;
        System.arraycopy(target, 0, haystack, matchPos, m);
        assertThat(Bytes.indexOf(haystack, target)).isEqualTo(matchPos);
      }
    }
  }

  private static int naiveIndexOf(byte[] array, byte[] target, int fromIndex, int toIndex) {
    if (target.length == 0) {
      return fromIndex;
    }
    outer:
    for (int i = fromIndex; i < toIndex - target.length + 1; i++) {
      for (int j = 0; j < target.length; j++) {
        if (array[i + j] != target[j]) {
          continue outer;
        }
      }
      return i;
    }
    return -1;
  }

  public void testLastIndexOf() {
    assertThat(Bytes.lastIndexOf(EMPTY, (byte) 1)).isEqualTo(-1);
    assertThat(Bytes.lastIndexOf(ARRAY1, (byte) 2)).isEqualTo(-1);
    assertThat(Bytes.lastIndexOf(ARRAY234, (byte) 1)).isEqualTo(-1);
    assertThat(Bytes.lastIndexOf(new byte[] {(byte) -1}, (byte) -1)).isEqualTo(0);
    assertThat(Bytes.lastIndexOf(ARRAY234, (byte) 2)).isEqualTo(0);
    assertThat(Bytes.lastIndexOf(ARRAY234, (byte) 3)).isEqualTo(1);
    assertThat(Bytes.lastIndexOf(ARRAY234, (byte) 4)).isEqualTo(2);
    assertThat(Bytes.lastIndexOf(new byte[] {(byte) 2, (byte) 3, (byte) 2, (byte) 3}, (byte) 3))
        .isEqualTo(3);
  }

  public void testLastIndexOfIndexed() {
    assertThat(Bytes.lastIndexOf(EMPTY, (byte) 1, 0, 0)).isEqualTo(-1);
    assertThat(Bytes.lastIndexOf(ARRAY1, (byte) 2, 0, 1)).isEqualTo(-1);
    assertThat(Bytes.lastIndexOf(ARRAY234, (byte) 1, 0, 3)).isEqualTo(-1);
    assertThat(Bytes.lastIndexOf(new byte[] {(byte) -1}, (byte) -1, 0, 1)).isEqualTo(0);
    assertThat(Bytes.lastIndexOf(ARRAY234, (byte) 2, 0, 3)).isEqualTo(0);
    assertThat(Bytes.lastIndexOf(ARRAY234, (byte) 2, 0, 0)).isEqualTo(-1);
    assertThat(Bytes.lastIndexOf(ARRAY234, (byte) 2, 1, 3)).isEqualTo(-1);
    assertThat(Bytes.lastIndexOf(ARRAY234, (byte) 3, 1, 2)).isEqualTo(1);
    assertThat(Bytes.lastIndexOf(ARRAY234, (byte) 3, 0, 1)).isEqualTo(-1);
    assertThat(Bytes.lastIndexOf(ARRAY234, (byte) 4, 2, 3)).isEqualTo(2);
    assertThat(Bytes.lastIndexOf(ARRAY234, (byte) 4, 0, 2)).isEqualTo(-1);
    assertThat(
            Bytes.lastIndexOf(new byte[] {(byte) 2, (byte) 3, (byte) 2, (byte) 3}, (byte) 3, 0, 3))
        .isEqualTo(1);
    assertThat(
            Bytes.lastIndexOf(new byte[] {(byte) 3, (byte) 3, (byte) 3, (byte) 3}, (byte) 3, 1, 3))
        .isEqualTo(2);

    assertThrows(
        IndexOutOfBoundsException.class, () -> Bytes.lastIndexOf(ARRAY234, (byte) 2, -1, 1));
    assertThrows(
        IndexOutOfBoundsException.class, () -> Bytes.lastIndexOf(ARRAY234, (byte) 2, 0, 4));
    assertThrows(
        IndexOutOfBoundsException.class, () -> Bytes.lastIndexOf(ARRAY234, (byte) 2, 2, 1));
  }

  public void testConcat() {
    assertThat(Bytes.concat()).isEqualTo(EMPTY);
    assertThat(Bytes.concat(EMPTY)).isEqualTo(EMPTY);
    assertThat(Bytes.concat(EMPTY, EMPTY, EMPTY)).isEqualTo(EMPTY);
    assertThat(Bytes.concat(ARRAY1)).isEqualTo(ARRAY1);
    assertThat(Bytes.concat(ARRAY1)).isNotSameInstanceAs(ARRAY1);
    assertThat(Bytes.concat(EMPTY, ARRAY1, EMPTY)).isEqualTo(ARRAY1);
    assertThat(Bytes.concat(ARRAY1, ARRAY1, ARRAY1))
        .isEqualTo(new byte[] {(byte) 1, (byte) 1, (byte) 1});
    assertThat(Bytes.concat(ARRAY1, ARRAY234))
        .isEqualTo(new byte[] {(byte) 1, (byte) 2, (byte) 3, (byte) 4});
  }

  @GwtIncompatible // different overflow behavior; could probably be made to work by using ~~
  public void testConcat_overflow_negative() {
    int dim1 = 1 << 16;
    int dim2 = 1 << 15;
    assertThat(dim1 * dim2).isLessThan(0);
    testConcatOverflow(dim1, dim2);
  }

  @GwtIncompatible // different overflow behavior; could probably be made to work by using ~~
  public void testConcat_overflow_nonNegative() {
    int dim1 = 1 << 16;
    int dim2 = 1 << 16;
    assertThat(dim1 * dim2).isAtLeast(0);
    testConcatOverflow(dim1, dim2);
  }

  private static void testConcatOverflow(int arraysDim1, int arraysDim2) {
    assertThat((long) arraysDim1 * arraysDim2).isNotEqualTo((long) (arraysDim1 * arraysDim2));

    byte[][] arrays = new byte[arraysDim1][];
    // it's shared to avoid using too much memory in tests
    byte[] sharedArray = new byte[arraysDim2];
    Arrays.fill(arrays, sharedArray);

    assertThrows(IllegalArgumentException.class, () -> Bytes.concat(arrays));
  }

  public void testEnsureCapacity() {
    assertThat(Bytes.ensureCapacity(EMPTY, 0, 1)).isSameInstanceAs(EMPTY);
    assertThat(Bytes.ensureCapacity(ARRAY1, 0, 1)).isSameInstanceAs(ARRAY1);
    assertThat(Bytes.ensureCapacity(ARRAY1, 1, 1)).isSameInstanceAs(ARRAY1);
    assertThat(Bytes.ensureCapacity(ARRAY1, 2, 1))
        .isEqualTo(new byte[] {(byte) 1, (byte) 0, (byte) 0});
  }

  public void testEnsureCapacity_fail() {
    assertThrows(IllegalArgumentException.class, () -> Bytes.ensureCapacity(ARRAY1, -1, 1));
    assertThrows(IllegalArgumentException.class, () -> Bytes.ensureCapacity(ARRAY1, 1, -1));
  }

  public void testToArray() {
    // need explicit type parameter to avoid javac warning!?
    List<Byte> none = Arrays.asList();
    assertThat(Bytes.toArray(none)).isEqualTo(EMPTY);

    List<Byte> one = asList((byte) 1);
    assertThat(Bytes.toArray(one)).isEqualTo(ARRAY1);

    byte[] array = {(byte) 0, (byte) 1, (byte) 0x55};

    List<Byte> three = asList((byte) 0, (byte) 1, (byte) 0x55);
    assertThat(Bytes.toArray(three)).isEqualTo(array);

    assertThat(Bytes.toArray(Bytes.asList(array))).isEqualTo(array);
  }

  public void testToArray_threadSafe() {
    for (int delta : new int[] {+1, 0, -1}) {
      for (int i = 0; i < VALUES.length; i++) {
        List<Byte> list = Bytes.asList(VALUES).subList(0, i);
        Collection<Byte> misleadingSize = misleadingSizeCollection(delta);
        misleadingSize.addAll(list);
        byte[] arr = Bytes.toArray(misleadingSize);
        assertThat(arr).hasLength(i);
        for (int j = 0; j < i; j++) {
          assertThat(arr[j]).isEqualTo(VALUES[j]);
        }
      }
    }
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testToArray_withNull() {
    List<@Nullable Byte> list = asList((byte) 0, (byte) 1, null);
    assertThrows(NullPointerException.class, () -> Bytes.toArray(list));
  }

  public void testToArray_withConversion() {
    byte[] array = {(byte) 0, (byte) 1, (byte) 2};

    List<Byte> bytes = asList((byte) 0, (byte) 1, (byte) 2);
    List<Short> shorts = asList((short) 0, (short) 1, (short) 2);
    List<Integer> ints = asList(0, 1, 2);
    List<Float> floats = asList(0.0f, 1.0f, 2.0f);
    List<Long> longs = asList(0L, 1L, 2L);
    List<Double> doubles = asList(0.0, 1.0, 2.0);

    assertThat(Bytes.toArray(bytes)).isEqualTo(array);
    assertThat(Bytes.toArray(shorts)).isEqualTo(array);
    assertThat(Bytes.toArray(ints)).isEqualTo(array);
    assertThat(Bytes.toArray(floats)).isEqualTo(array);
    assertThat(Bytes.toArray(longs)).isEqualTo(array);
    assertThat(Bytes.toArray(doubles)).isEqualTo(array);
  }

  @J2ktIncompatible // b/239034072: Kotlin varargs copy parameter arrays.
  public void testAsList_isAView() {
    byte[] array = {(byte) 0, (byte) 1};
    List<Byte> list = Bytes.asList(array);
    list.set(0, (byte) 2);
    assertThat(array).isEqualTo(new byte[] {(byte) 2, (byte) 1});
    array[1] = (byte) 3;
    assertThat(list).containsExactly((byte) 2, (byte) 3).inOrder();
  }

  public void testAsList_toArray_roundTrip() {
    byte[] array = {(byte) 0, (byte) 1, (byte) 2};
    List<Byte> list = Bytes.asList(array);
    byte[] newArray = Bytes.toArray(list);

    // Make sure it returned a copy
    list.set(0, (byte) 4);
    assertThat(newArray).isEqualTo(new byte[] {(byte) 0, (byte) 1, (byte) 2});
    newArray[1] = (byte) 5;
    assertThat((byte) list.get(1)).isEqualTo((byte) 1);
  }

  // This test stems from a real bug found by andrewk
  public void testAsList_subList_toArray_roundTrip() {
    byte[] array = {(byte) 0, (byte) 1, (byte) 2, (byte) 3};
    List<Byte> list = Bytes.asList(array);
    assertThat(Bytes.toArray(list.subList(1, 3))).isEqualTo(new byte[] {(byte) 1, (byte) 2});
    assertThat(Bytes.toArray(list.subList(2, 2))).isEqualTo(new byte[] {});
  }

  // `primitives` can't depend on `collect`, so this is what the prod code has to return.
  @SuppressWarnings("EmptyList")
  public void testAsListEmpty() {
    assertThat(Bytes.asList(EMPTY)).isSameInstanceAs(emptyList());
  }

  public void testReverse() {
    testReverse(new byte[] {}, new byte[] {});
    testReverse(new byte[] {1}, new byte[] {1});
    testReverse(new byte[] {1, 2}, new byte[] {2, 1});
    testReverse(new byte[] {3, 1, 1}, new byte[] {1, 1, 3});
    testReverse(new byte[] {-1, 1, -2, 2}, new byte[] {2, -2, 1, -1});
  }

  private static void testReverse(byte[] input, byte[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Bytes.reverse(input);
    assertThat(input).isEqualTo(expectedOutput);
  }

  private static void testReverse(byte[] input, int fromIndex, int toIndex, byte[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Bytes.reverse(input, fromIndex, toIndex);
    assertThat(input).isEqualTo(expectedOutput);
  }

  public void testReverseIndexed() {
    testReverse(new byte[] {}, 0, 0, new byte[] {});
    testReverse(new byte[] {1}, 0, 1, new byte[] {1});
    testReverse(new byte[] {1, 2}, 0, 2, new byte[] {2, 1});
    testReverse(new byte[] {3, 1, 1}, 0, 2, new byte[] {1, 3, 1});
    testReverse(new byte[] {3, 1, 1}, 0, 1, new byte[] {3, 1, 1});
    testReverse(new byte[] {-1, 1, -2, 2}, 1, 3, new byte[] {-1, -2, 1, 2});
  }

  private static void testRotate(byte[] input, int distance, byte[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Bytes.rotate(input, distance);
    assertThat(input).isEqualTo(expectedOutput);
  }

  private static void testRotate(
      byte[] input, int distance, int fromIndex, int toIndex, byte[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Bytes.rotate(input, distance, fromIndex, toIndex);
    assertThat(input).isEqualTo(expectedOutput);
  }

  public void testRotate_emptyArray() {
    byte[] empty = {};
    byte[] expected = {};
    testRotate(empty, -1, expected);
    testRotate(empty, 0, expected);
    testRotate(empty, 1, expected);
  }

  public void testRotate_singleElementArray() {
    byte[] single = {1};
    byte[] expected = {1};
    testRotate(single, -2, expected);
    testRotate(single, -1, expected);
    testRotate(single, 0, expected);
    testRotate(single, 1, expected);
    testRotate(single, 2, expected);
  }

  public void testRotate_multiElementArray() {
    testRotate(new byte[] {1, 2}, -3, new byte[] {2, 1});
    testRotate(new byte[] {1, 2}, -1, new byte[] {2, 1});
    testRotate(new byte[] {1, 2}, -2, new byte[] {1, 2});
    testRotate(new byte[] {1, 2}, 0, new byte[] {1, 2});
    testRotate(new byte[] {1, 2}, 1, new byte[] {2, 1});
    testRotate(new byte[] {1, 2}, 2, new byte[] {1, 2});
    testRotate(new byte[] {1, 2}, 3, new byte[] {2, 1});

    testRotate(new byte[] {1, 2, 3}, -5, new byte[] {3, 1, 2});
    testRotate(new byte[] {1, 2, 3}, -4, new byte[] {2, 3, 1});
    testRotate(new byte[] {1, 2, 3}, -3, new byte[] {1, 2, 3});
    testRotate(new byte[] {1, 2, 3}, -2, new byte[] {3, 1, 2});
    testRotate(new byte[] {1, 2, 3}, -1, new byte[] {2, 3, 1});
    testRotate(new byte[] {1, 2, 3}, 0, new byte[] {1, 2, 3});
    testRotate(new byte[] {1, 2, 3}, 1, new byte[] {3, 1, 2});
    testRotate(new byte[] {1, 2, 3}, 2, new byte[] {2, 3, 1});
    testRotate(new byte[] {1, 2, 3}, 3, new byte[] {1, 2, 3});
    testRotate(new byte[] {1, 2, 3}, 4, new byte[] {3, 1, 2});
    testRotate(new byte[] {1, 2, 3}, 5, new byte[] {2, 3, 1});

    testRotate(new byte[] {1, 2, 3, 4}, -9, new byte[] {2, 3, 4, 1});
    testRotate(new byte[] {1, 2, 3, 4}, -5, new byte[] {2, 3, 4, 1});
    testRotate(new byte[] {1, 2, 3, 4}, -1, new byte[] {2, 3, 4, 1});
    testRotate(new byte[] {1, 2, 3, 4}, 0, new byte[] {1, 2, 3, 4});
    testRotate(new byte[] {1, 2, 3, 4}, 1, new byte[] {4, 1, 2, 3});
    testRotate(new byte[] {1, 2, 3, 4}, 5, new byte[] {4, 1, 2, 3});
    testRotate(new byte[] {1, 2, 3, 4}, 9, new byte[] {4, 1, 2, 3});

    testRotate(new byte[] {1, 2, 3, 4, 5}, -6, new byte[] {2, 3, 4, 5, 1});
    testRotate(new byte[] {1, 2, 3, 4, 5}, -4, new byte[] {5, 1, 2, 3, 4});
    testRotate(new byte[] {1, 2, 3, 4, 5}, -3, new byte[] {4, 5, 1, 2, 3});
    testRotate(new byte[] {1, 2, 3, 4, 5}, -1, new byte[] {2, 3, 4, 5, 1});
    testRotate(new byte[] {1, 2, 3, 4, 5}, 0, new byte[] {1, 2, 3, 4, 5});
    testRotate(new byte[] {1, 2, 3, 4, 5}, 1, new byte[] {5, 1, 2, 3, 4});
    testRotate(new byte[] {1, 2, 3, 4, 5}, 3, new byte[] {3, 4, 5, 1, 2});
    testRotate(new byte[] {1, 2, 3, 4, 5}, 4, new byte[] {2, 3, 4, 5, 1});
    testRotate(new byte[] {1, 2, 3, 4, 5}, 6, new byte[] {5, 1, 2, 3, 4});
  }

  public void testRotate_minValueDistance() {
    testRotate(new byte[] {1, 2, 3}, Integer.MIN_VALUE, new byte[] {3, 1, 2});
    testRotate(new byte[] {0, 1, 2, 3, 4}, Integer.MIN_VALUE, 1, 4, new byte[] {0, 3, 1, 2, 4});
  }

  public void testRotateIndexed_emptyRange() {
    byte[] empty = {};
    byte[] expectedEmpty = {};
    testRotate(empty, 0, 0, 0, expectedEmpty);

    byte[] single = {1};
    byte[] expectedSingle = {1};
    testRotate(single, 1, 1, 1, expectedSingle);

    byte[] array = {0, 1, 2};
    byte[] expectedArray = {0, 1, 2};
    testRotate(array, 1, 1, 1, expectedArray);
    testRotate(array, -1, 2, 2, expectedArray);
  }

  public void testRotateIndexed_singleElementRange() {
    byte[] single = {1};
    byte[] expectedSingle = {1};
    testRotate(single, 0, 0, 1, expectedSingle);
    testRotate(single, 1, 0, 1, expectedSingle);

    byte[] array = {0, 1, 2};
    byte[] expectedArray = {0, 1, 2};
    testRotate(array, 1, 1, 2, expectedArray);
    testRotate(array, -1, 2, 3, expectedArray);
  }

  public void testRotateIndexed_multiElementRange() {
    // Rotate the central 5 elements, leaving the ends as-is
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, -6, 1, 6, new byte[] {0, 2, 3, 4, 5, 1, 6});
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, -1, 1, 6, new byte[] {0, 2, 3, 4, 5, 1, 6});
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, 0, 1, 6, new byte[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, 5, 1, 6, new byte[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, 14, 1, 6, new byte[] {0, 2, 3, 4, 5, 1, 6});

    // Rotate the first three elements
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, -2, 0, 3, new byte[] {2, 0, 1, 3, 4, 5, 6});
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, -1, 0, 3, new byte[] {1, 2, 0, 3, 4, 5, 6});
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, 0, 0, 3, new byte[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, 1, 0, 3, new byte[] {2, 0, 1, 3, 4, 5, 6});
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, 2, 0, 3, new byte[] {1, 2, 0, 3, 4, 5, 6});

    // Rotate the last four elements
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, -6, 3, 7, new byte[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, -5, 3, 7, new byte[] {0, 1, 2, 4, 5, 6, 3});
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, -4, 3, 7, new byte[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, -3, 3, 7, new byte[] {0, 1, 2, 6, 3, 4, 5});
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, -2, 3, 7, new byte[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, -1, 3, 7, new byte[] {0, 1, 2, 4, 5, 6, 3});
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, 0, 3, 7, new byte[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, 1, 3, 7, new byte[] {0, 1, 2, 6, 3, 4, 5});
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, 2, 3, 7, new byte[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new byte[] {0, 1, 2, 3, 4, 5, 6}, 3, 3, 7, new byte[] {0, 1, 2, 4, 5, 6, 3});
  }

  @J2ktIncompatible
  @GwtIncompatible // NullPointerTester
  public void testNulls() {
    new NullPointerTester().testAllPublicStaticMethods(Bytes.class);
  }
}
