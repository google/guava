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
import static com.google.common.collect.testing.Helpers.testComparator;
import static com.google.common.primitives.Ints.max;
import static com.google.common.primitives.Ints.min;
import static com.google.common.testing.SerializableTester.reserialize;
import static com.google.common.testing.SerializableTester.reserializeAndAssert;
import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.base.Converter;
import com.google.common.testing.NullPointerTester;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import junit.framework.TestCase;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Unit test for {@link Ints}.
 *
 * @author Kevin Bourrillion
 */
@GwtCompatible
@NullMarked
@SuppressWarnings("cast") // redundant casts are intentional and harmless
public class IntsTest extends TestCase {
  private static final int[] EMPTY = {};
  private static final int[] ARRAY1 = {(int) 1};
  private static final int[] ARRAY234 = {(int) 2, (int) 3, (int) 4};

  private static final int LEAST = Integer.MIN_VALUE;
  private static final int GREATEST = Integer.MAX_VALUE;

  private static final int[] VALUES = {LEAST, (int) -1, (int) 0, (int) 1, GREATEST};

  // We need to test that our method behaves like the JDK method.
  @SuppressWarnings("InlineMeInliner")
  public void testHashCode() {
    for (int value : VALUES) {
      assertThat(Ints.hashCode(value)).isEqualTo(Integer.hashCode(value));
    }
  }

  public void testCheckedCast() {
    for (int value : VALUES) {
      assertThat(Ints.checkedCast((long) value)).isEqualTo(value);
    }
    assertCastFails(GREATEST + 1L);
    assertCastFails(LEAST - 1L);
    assertCastFails(Long.MAX_VALUE);
    assertCastFails(Long.MIN_VALUE);
  }

  public void testSaturatedCast() {
    for (int value : VALUES) {
      assertThat(Ints.saturatedCast((long) value)).isEqualTo(value);
    }
    assertThat(Ints.saturatedCast(GREATEST + 1L)).isEqualTo(GREATEST);
    assertThat(Ints.saturatedCast(LEAST - 1L)).isEqualTo(LEAST);
    assertThat(Ints.saturatedCast(Long.MAX_VALUE)).isEqualTo(GREATEST);
    assertThat(Ints.saturatedCast(Long.MIN_VALUE)).isEqualTo(LEAST);
  }

  private static void assertCastFails(long value) {
    IllegalArgumentException ex =
        assertThrows(IllegalArgumentException.class, () -> Ints.checkedCast(value));
    assertThat(ex).hasMessageThat().contains(String.valueOf(value));
  }

  // We need to test that our method behaves like the JDK method.
  @SuppressWarnings("InlineMeInliner")
  public void testCompare() {
    for (int x : VALUES) {
      for (int y : VALUES) {
        // note: spec requires only that the sign is the same
        assertWithMessage("%s, %s", x, y).that(Ints.compare(x, y)).isEqualTo(Integer.compare(x, y));
      }
    }
  }

  public void testContains() {
    assertThat(Ints.contains(EMPTY, (int) 1)).isFalse();
    assertThat(Ints.contains(ARRAY1, (int) 2)).isFalse();
    assertThat(Ints.contains(ARRAY234, (int) 1)).isFalse();
    assertThat(Ints.contains(new int[] {(int) -1}, (int) -1)).isTrue();
    assertThat(Ints.contains(ARRAY234, (int) 2)).isTrue();
    assertThat(Ints.contains(ARRAY234, (int) 3)).isTrue();
    assertThat(Ints.contains(ARRAY234, (int) 4)).isTrue();
  }

  public void testIndexOf() {
    assertThat(Ints.indexOf(EMPTY, (int) 1)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY1, (int) 2)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY234, (int) 1)).isEqualTo(-1);
    assertThat(Ints.indexOf(new int[] {(int) -1}, (int) -1)).isEqualTo(0);
    assertThat(Ints.indexOf(ARRAY234, (int) 2)).isEqualTo(0);
    assertThat(Ints.indexOf(ARRAY234, (int) 3)).isEqualTo(1);
    assertThat(Ints.indexOf(ARRAY234, (int) 4)).isEqualTo(2);
    assertThat(Ints.indexOf(new int[] {(int) 2, (int) 3, (int) 2, (int) 3}, (int) 3)).isEqualTo(1);
  }

  public void testIndexOfIndexed() {
    assertThat(Ints.indexOf(EMPTY, (int) 1, 0, 0)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY1, (int) 2, 0, 1)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY234, (int) 1, 0, 3)).isEqualTo(-1);
    assertThat(Ints.indexOf(new int[] {(int) -1}, (int) -1, 0, 1)).isEqualTo(0);
    assertThat(Ints.indexOf(ARRAY234, (int) 2, 0, 3)).isEqualTo(0);
    assertThat(Ints.indexOf(ARRAY234, (int) 2, 0, 0)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY234, (int) 2, 1, 3)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY234, (int) 3, 1, 2)).isEqualTo(1);
    assertThat(Ints.indexOf(ARRAY234, (int) 3, 0, 1)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY234, (int) 4, 2, 3)).isEqualTo(2);
    assertThat(Ints.indexOf(ARRAY234, (int) 4, 0, 2)).isEqualTo(-1);
    assertThat(Ints.indexOf(new int[] {(int) 2, (int) 3, (int) 2, (int) 3}, (int) 3, 2, 4))
        .isEqualTo(3);
    assertThat(Ints.indexOf(new int[] {(int) 3, (int) 3, (int) 3, (int) 3}, (int) 3, 1, 3))
        .isEqualTo(1);

    assertThrows(IndexOutOfBoundsException.class, () -> Ints.indexOf(ARRAY234, (int) 2, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Ints.indexOf(ARRAY234, (int) 2, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Ints.indexOf(ARRAY234, (int) 2, 2, 1));
  }

  public void testIndexOf_arrayTarget() {
    assertThat(Ints.indexOf(EMPTY, EMPTY)).isEqualTo(0);
    assertThat(Ints.indexOf(ARRAY234, EMPTY)).isEqualTo(0);
    assertThat(Ints.indexOf(EMPTY, ARRAY234)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY234, ARRAY1)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY1, ARRAY234)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY1, ARRAY1)).isEqualTo(0);
    assertThat(Ints.indexOf(ARRAY234, ARRAY234)).isEqualTo(0);
    assertThat(Ints.indexOf(ARRAY234, new int[] {(int) 2, (int) 3})).isEqualTo(0);
    assertThat(Ints.indexOf(ARRAY234, new int[] {(int) 3, (int) 4})).isEqualTo(1);
    assertThat(Ints.indexOf(ARRAY234, new int[] {(int) 3})).isEqualTo(1);
    assertThat(Ints.indexOf(ARRAY234, new int[] {(int) 4})).isEqualTo(2);
    assertThat(
            Ints.indexOf(
                new int[] {(int) 2, (int) 3, (int) 3, (int) 3, (int) 3}, new int[] {(int) 3}))
        .isEqualTo(1);
    assertThat(
            Ints.indexOf(
                new int[] {(int) 2, (int) 3, (int) 2, (int) 3, (int) 4, (int) 2, (int) 3},
                new int[] {(int) 2, (int) 3, (int) 4}))
        .isEqualTo(2);
    assertThat(
            Ints.indexOf(
                new int[] {(int) 2, (int) 2, (int) 3, (int) 4, (int) 2, (int) 3, (int) 4},
                new int[] {(int) 2, (int) 3, (int) 4}))
        .isEqualTo(1);
    assertThat(
            Ints.indexOf(
                new int[] {(int) 4, (int) 3, (int) 2}, new int[] {(int) 2, (int) 3, (int) 4}))
        .isEqualTo(-1);
  }

  public void testIndexOf_arrayTargetIndexed() {
    assertThat(Ints.indexOf(EMPTY, EMPTY, 0, 0)).isEqualTo(0);
    assertThat(Ints.indexOf(ARRAY234, EMPTY, 0, 3)).isEqualTo(0);
    assertThat(Ints.indexOf(ARRAY234, EMPTY, 1, 3)).isEqualTo(1);
    assertThat(Ints.indexOf(ARRAY234, EMPTY, 2, 2)).isEqualTo(2);
    assertThat(Ints.indexOf(ARRAY234, EMPTY, 3, 3)).isEqualTo(3);
    assertThat(Ints.indexOf(EMPTY, ARRAY234, 0, 0)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY234, ARRAY1, 0, 3)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY1, ARRAY234, 0, 1)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY1, ARRAY1, 0, 1)).isEqualTo(0);
    assertThat(Ints.indexOf(ARRAY1, ARRAY1, 0, 0)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY1, ARRAY1, 1, 1)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY234, ARRAY234, 0, 3)).isEqualTo(0);
    assertThat(Ints.indexOf(ARRAY234, ARRAY234, 0, 2)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY234, ARRAY234, 1, 3)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY234, new int[] {(int) 2, (int) 3}, 0, 3)).isEqualTo(0);
    assertThat(Ints.indexOf(ARRAY234, new int[] {(int) 2, (int) 3}, 0, 2)).isEqualTo(0);
    assertThat(Ints.indexOf(ARRAY234, new int[] {(int) 2, (int) 3}, 0, 1)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY234, new int[] {(int) 2, (int) 3}, 1, 3)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY234, new int[] {(int) 3, (int) 4}, 0, 3)).isEqualTo(1);
    assertThat(Ints.indexOf(ARRAY234, new int[] {(int) 3, (int) 4}, 1, 3)).isEqualTo(1);
    assertThat(Ints.indexOf(ARRAY234, new int[] {(int) 3, (int) 4}, 1, 2)).isEqualTo(-1);
    assertThat(Ints.indexOf(ARRAY234, new int[] {(int) 3}, 1, 2)).isEqualTo(1);
    assertThat(Ints.indexOf(ARRAY234, new int[] {(int) 4}, 2, 3)).isEqualTo(2);
    assertThat(
            Ints.indexOf(
                new int[] {(int) 2, (int) 3, (int) 3, (int) 3, (int) 3}, new int[] {(int) 3}, 2, 5))
        .isEqualTo(2);
    assertThat(
            Ints.indexOf(
                new int[] {(int) 2, (int) 3, (int) 2, (int) 3, (int) 4, (int) 2, (int) 3},
                new int[] {(int) 2, (int) 3, (int) 4},
                0,
                7))
        .isEqualTo(2);
    assertThat(
            Ints.indexOf(
                new int[] {(int) 2, (int) 3, (int) 2, (int) 3, (int) 4, (int) 2, (int) 3},
                new int[] {(int) 2, (int) 3, (int) 4},
                2,
                5))
        .isEqualTo(2);
    assertThat(
            Ints.indexOf(
                new int[] {(int) 2, (int) 3, (int) 2, (int) 3, (int) 4, (int) 2, (int) 3},
                new int[] {(int) 2, (int) 3, (int) 4},
                2,
                4))
        .isEqualTo(-1);
    assertThat(
            Ints.indexOf(
                new int[] {(int) 2, (int) 2, (int) 3, (int) 4, (int) 2, (int) 3, (int) 4},
                new int[] {(int) 2, (int) 3, (int) 4},
                2,
                7))
        .isEqualTo(4);
    assertThat(
            Ints.indexOf(
                new int[] {(int) 4, (int) 3, (int) 2}, new int[] {(int) 2, (int) 3, (int) 4}, 0, 3))
        .isEqualTo(-1);

    assertThrows(IndexOutOfBoundsException.class, () -> Ints.indexOf(ARRAY234, ARRAY1, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Ints.indexOf(ARRAY234, ARRAY1, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Ints.indexOf(ARRAY234, ARRAY1, 2, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Ints.indexOf(ARRAY234, EMPTY, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Ints.indexOf(ARRAY234, EMPTY, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Ints.indexOf(ARRAY234, EMPTY, 2, 1));
  }

  public void testIndexOf_arrayTarget_emptyTargetReturnsFromIndex() {
    int[] array = {2, 3, 4, 5, 6};
    assertThat(Ints.indexOf(array, EMPTY)).isEqualTo(0);
    assertThat(Ints.indexOf(array, EMPTY, 2, 5)).isEqualTo(2);
    assertThat(Ints.indexOf(array, EMPTY, 2, 2)).isEqualTo(2);
    assertThat(Ints.indexOf(array, EMPTY, 5, 5)).isEqualTo(5);
  }

  public void testIndexOf_arrayTarget_shorterRangeThanTargetReturnsMinusOne() {
    int[] target = filledIntArray(300, 7);
    int[] array = filledIntArray(350, 7);
    assertThat(Ints.indexOf(array, target, 1, 300)).isEqualTo(-1);
    assertThat(Ints.indexOf(array, target, 0, 299)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_singleElementTargetMatchesInSubrange() {
    int[] array = {9, 1, 2, 9, 3};
    assertThat(Ints.indexOf(array, new int[] {9})).isEqualTo(0);
    assertThat(Ints.indexOf(array, new int[] {9}, 1, 4)).isEqualTo(3);
    assertThat(Ints.indexOf(array, new int[] {9}, 1, 3)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_subrangeExcludesBoundaryMatches() {
    int[] array = {1, 2, 3, 4, 5, 1, 2, 3};
    int[] target = {2, 3, 4, 5};
    assertThat(Ints.indexOf(array, target, 2, 8)).isEqualTo(-1);
    assertThat(Ints.indexOf(array, target, 1, 4)).isEqualTo(-1);
    assertThat(Ints.indexOf(array, target, 1, 5)).isEqualTo(1);
  }

  public void testIndexOf_arrayTarget_selfAliasMatchesAtZeroAndMissesWhenShifted() {
    int[] array = steppedIntArray(300);
    assertThat(Ints.indexOf(array, array)).isEqualTo(0);
    assertThat(Ints.indexOf(array, array, 0, array.length)).isEqualTo(0);
    assertThat(Ints.indexOf(array, array, 1, array.length)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_equalLengthSingleElementMismatchReturnsMinusOne() {
    int[] array = steppedIntArray(300);

    int[] diffStart = Arrays.copyOf(array, array.length);
    diffStart[0] ^= 1;
    assertThat(Ints.indexOf(array, diffStart)).isEqualTo(-1);

    int[] diffMid = Arrays.copyOf(array, array.length);
    diffMid[150] ^= 1;
    assertThat(Ints.indexOf(array, diffMid)).isEqualTo(-1);

    int[] diffEnd = Arrays.copyOf(array, array.length);
    diffEnd[299] ^= 1;
    assertThat(Ints.indexOf(array, diffEnd)).isEqualTo(-1);
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_arrayTarget_nullArrayThrowsNullPointerException() {
    assertThrows(NullPointerException.class, () -> Ints.indexOf((int[]) null, EMPTY));
    assertThrows(NullPointerException.class, () -> Ints.indexOf((int[]) null, EMPTY, 0, 0));
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_arrayTarget_nullTargetThrowsNullPointerException() {
    assertThrows(NullPointerException.class, () -> Ints.indexOf(EMPTY, (int[]) null));
    assertThrows(NullPointerException.class, () -> Ints.indexOf(EMPTY, (int[]) null, 0, 0));
  }

  public void testIndexOf_arrayTarget_twoWayAllConstantNeedle() {
    int[] target = filledIntArray(300, 0);
    int[] array = filledIntArray(1500, 0);
    for (int p = 250; p <= 1000; p += 250) {
      array[p] = 1;
    }
    assertThat(Ints.indexOf(array, target, 0, 1300)).isEqualTo(-1);
    assertThat(Ints.indexOf(array, target)).isEqualTo(1001);
  }

  public void testIndexOf_arrayTarget_twoWayDescendingHeadSplit() {
    int[] target = filledIntArray(300, Integer.MIN_VALUE);
    target[0] = Integer.MAX_VALUE; // c == 1, p == 1, non-periodic

    int[] array = filledIntArray(1500, Integer.MIN_VALUE);
    for (int p = 300; p <= 1350; p += 150) {
      array[p] = Integer.MAX_VALUE;
    }
    assertThat(Ints.indexOf(array, target)).isEqualTo(-1);

    Arrays.fill(array, 1050, array.length, Integer.MIN_VALUE);
    System.arraycopy(target, 0, array, 1100, target.length);
    assertThat(Ints.indexOf(array, target)).isEqualTo(1100);
  }

  public void testIndexOf_arrayTarget_twoWayAscendingTailRejectsLastElementMismatch() {
    int[] target = filledIntArray(300, -1);
    target[target.length - 1] = Integer.MAX_VALUE; // c == m - 1, guards i < m right-half bound

    int[] array = filledIntArray(1000, -1);
    assertThat(Ints.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 700, target.length);
    assertThat(Ints.indexOf(array, target, 0, 999)).isEqualTo(-1);
    assertThat(Ints.indexOf(array, target)).isEqualTo(700);
  }

  public void testIndexOf_arrayTarget_twoWayMidpointSplitWithInteriorMismatches() {
    int[] target = filledIntArray(300, 0);
    target[14] = Integer.MIN_VALUE;
    target[149] = Integer.MIN_VALUE;
    target[285] = -1; // c == 150 (m / 2), p == 136, non-periodic

    int[] array = filledIntArray(1500, 0);
    // Left-half interior mismatch at index 75 with matching right half [150, 300).
    array[14] = Integer.MIN_VALUE;
    array[75] = 5;
    array[149] = Integer.MIN_VALUE;
    array[285] = -1;
    // Right-half interior mismatch at offset 284 before expected target[285] = -1.
    array[414] = Integer.MIN_VALUE;
    array[549] = Integer.MIN_VALUE;
    array[684] = 5;
    assertThat(Ints.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 1100, target.length);
    assertThat(Ints.indexOf(array, target)).isEqualTo(1100);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicMemoryEqualsCriticalSplit() {
    int[] target = filledIntArray(299, 0);
    target[149] = 1; // c == 149, p == 150, periodic == true, memory == 149 == c

    int[] array = filledIntArray(450, 0);
    array[0] = 2; // Left-half mismatch at j = 0 -> j = 150, memory = 149 == c
    array[149] = 1;
    array[299] = 1;
    assertThat(Ints.indexOf(array, target, 0, 448)).isEqualTo(-1);
    assertThat(Ints.indexOf(array, target)).isEqualTo(150);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicMemoryGreaterThanCriticalSplit() {
    int[] pattern = {1, 2, 3};
    int[] target = repeatingIntPattern(pattern, 302); // c == 2, p == 3, memory == 299 > c
    int[] array = repeatingIntPattern(pattern, 400);
    array[1] = 9;
    array[67] = 9;

    assertThat(Ints.indexOf(array, target, 0, 69 + target.length - 1)).isEqualTo(-1);
    assertThat(Ints.indexOf(array, target)).isEqualTo(69);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicRightHalfMismatchResetsMemory() {
    int[] pattern = {1, 2, 3};
    int[] target = repeatingIntPattern(pattern, 302); // c == 2, p == 3, memory == 299
    int[] array = new int[1002];
    for (int i = 0; i < 368; i++) {
      array[i] = pattern[i % 3];
    }
    array[1] = 9;
    array[67] = 9;
    // j = 69 (memory = 299) matches array[368] = 3, then fails right half at array[369] = 9
    // -> shifts to j = 368 and resets memory = 0. Without reset, j = 368 would skip [368, 370).
    array[368] = 3;
    array[369] = 9;
    System.arraycopy(target, 2, array, 370, target.length - 2);

    assertThat(Ints.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 700, target.length);
    assertThat(Ints.indexOf(array, target)).isEqualTo(700);
  }

  public void testIndexOf_arrayTarget_twoWayNonPeriodicLeftHalfMismatchFullShift() {
    int[] target = filledIntArray(300, 0);
    target[50] = 1;
    target[100] = 1;
    target[101] = 1; // c == 102, p == 1, periodic == false, twShift == 199

    int[] array = filledIntArray(700, 0);
    array[100] = 1;
    array[101] = 1;
    array[299] = 1;
    array[300] = 1;
    System.arraycopy(target, 0, array, 398, target.length);

    assertThat(Ints.indexOf(array, target, 0, 697)).isEqualTo(-1);
    assertThat(Ints.indexOf(array, target)).isEqualTo(398);
  }

  public void testIndexOf_arrayTarget_extremeSignedValuesWithoutOverflow() {
    int[] target = {
      Integer.MIN_VALUE, Integer.MAX_VALUE, -1, 0, 1, Integer.MIN_VALUE, Integer.MAX_VALUE, -2
    };
    int[] array = new int[400];
    for (int i = 0; i < array.length; i++) {
      array[i] = VALUES[i % VALUES.length];
    }
    assertThat(Ints.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 250, target.length);
    assertThat(Ints.indexOf(array, target)).isEqualTo(250);
  }

  public void testIndexOf_arrayTarget_randomizedDifferential() {
    Random rng = new Random(0x1234_5678L);
    int[][] alphabets = {
      {0, 1}, {0, 1, 2}, VALUES,
    };
    int[] haystackLengths = {0, 1, 2, 3, 15, 64, 65, 255, 256, 400};
    int[] needleLengths = {0, 1, 2, 3, 4, 7, 16, 47, 48, 64, 128, 255, 256, 300};
    for (int alphabetIndex = 0; alphabetIndex < alphabets.length; alphabetIndex++) {
      int[] alphabet = alphabets[alphabetIndex];
      for (int trial = 0; trial < 80; trial++) {
        int n = haystackLengths[rng.nextInt(haystackLengths.length)];
        int m = needleLengths[rng.nextInt(needleLengths.length)];
        int[] array = new int[n];
        for (int i = 0; i < n; i++) {
          array[i] = alphabet[rng.nextInt(alphabet.length)];
        }
        int[] target = new int[m];
        for (int i = 0; i < m; i++) {
          target[i] = alphabet[rng.nextInt(alphabet.length)];
        }
        if (m > 0 && m <= n && rng.nextBoolean()) {
          int plant = rng.nextInt(n - m + 1);
          System.arraycopy(target, 0, array, plant, m);
        }
        int from = n == 0 ? 0 : rng.nextInt(n + 1);
        int to = from + rng.nextInt(n - from + 1);
        int expected = naiveIndexOf(array, target, from, to);
        assertWithMessage(
                "alphabet=%s, trial=%s, n=%s, m=%s, from=%s, to=%s",
                alphabetIndex, trial, n, m, from, to)
            .that(Ints.indexOf(array, target, from, to))
            .isEqualTo(expected);
      }
    }
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialPrefixMismatch() {
    int n = 1_000_000;
    int m = 250_000;
    int[] allA = filledIntArray(n, 'a');
    int[] prefixNeedle = filledIntArray(m, 'a');
    prefixNeedle[m - 1] = 'b';
    assertThat(Ints.indexOf(allA, prefixNeedle)).isEqualTo(-1);
    allA[n - 1] = 'b';
    assertThat(Ints.indexOf(allA, prefixNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialMidMismatch() {
    int n = 1_000_000;
    int m = 250_000;
    int[] allA = filledIntArray(n, 'a');
    int[] midNeedle = filledIntArray(m, 'a');
    midNeedle[m / 2 - 1] = 'b';
    assertThat(Ints.indexOf(allA, midNeedle)).isEqualTo(-1);
    allA[n - m + (m / 2 - 1)] = 'b';
    assertThat(Ints.indexOf(allA, midNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialNonPeriodicTwoWay() {
    int n = 1_000_000;
    int m = 250_000;
    int[] abHaystack = new int[n];
    for (int i = 0; i < n; i++) {
      abHaystack[i] = (i & 1) == 0 ? 'a' : 'b';
    }
    int[] abNeedle = new int[m];
    for (int i = 0; i < m; i++) {
      abNeedle[i] = (i & 1) == 0 ? 'a' : 'b';
    }
    abNeedle[m / 2 - 2] = 'c';
    abNeedle[m / 2 - 1] = 'd';
    assertThat(Ints.indexOf(abHaystack, abNeedle)).isEqualTo(-1);
    System.arraycopy(abNeedle, 0, abHaystack, n - m, m);
    assertThat(Ints.indexOf(abHaystack, abNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialPeriodicTwoWay() {
    int n = 1_000_004;
    int m = 250_000;
    int[] pattern = {'d', 'c', 'a', 'b'};
    int[] needle = repeatingIntPattern(pattern, m);
    int[] haystack = repeatingIntPattern(pattern, n);
    haystack[1] = 'x';
    haystack[250_001] = 'x';
    haystack[500_001] = 'x';
    haystack[750_001] = 'x';
    assertThat(Ints.indexOf(haystack, needle, 0, 1_000_000)).isEqualTo(-1);
    assertThat(Ints.indexOf(haystack, needle)).isEqualTo(750_004);
  }

  public void testLastIndexOf() {
    assertThat(Ints.lastIndexOf(EMPTY, (int) 1)).isEqualTo(-1);
    assertThat(Ints.lastIndexOf(ARRAY1, (int) 2)).isEqualTo(-1);
    assertThat(Ints.lastIndexOf(ARRAY234, (int) 1)).isEqualTo(-1);
    assertThat(Ints.lastIndexOf(new int[] {(int) -1}, (int) -1)).isEqualTo(0);
    assertThat(Ints.lastIndexOf(ARRAY234, (int) 2)).isEqualTo(0);
    assertThat(Ints.lastIndexOf(ARRAY234, (int) 3)).isEqualTo(1);
    assertThat(Ints.lastIndexOf(ARRAY234, (int) 4)).isEqualTo(2);
    assertThat(Ints.lastIndexOf(new int[] {(int) 2, (int) 3, (int) 2, (int) 3}, (int) 3))
        .isEqualTo(3);
  }

  public void testLastIndexOfIndexed() {
    assertThat(Ints.lastIndexOf(EMPTY, (int) 1, 0, 0)).isEqualTo(-1);
    assertThat(Ints.lastIndexOf(ARRAY1, (int) 2, 0, 1)).isEqualTo(-1);
    assertThat(Ints.lastIndexOf(ARRAY234, (int) 1, 0, 3)).isEqualTo(-1);
    assertThat(Ints.lastIndexOf(new int[] {(int) -1}, (int) -1, 0, 1)).isEqualTo(0);
    assertThat(Ints.lastIndexOf(ARRAY234, (int) 2, 0, 3)).isEqualTo(0);
    assertThat(Ints.lastIndexOf(ARRAY234, (int) 2, 0, 0)).isEqualTo(-1);
    assertThat(Ints.lastIndexOf(ARRAY234, (int) 2, 1, 3)).isEqualTo(-1);
    assertThat(Ints.lastIndexOf(ARRAY234, (int) 3, 1, 2)).isEqualTo(1);
    assertThat(Ints.lastIndexOf(ARRAY234, (int) 3, 0, 1)).isEqualTo(-1);
    assertThat(Ints.lastIndexOf(ARRAY234, (int) 4, 2, 3)).isEqualTo(2);
    assertThat(Ints.lastIndexOf(ARRAY234, (int) 4, 0, 2)).isEqualTo(-1);
    assertThat(Ints.lastIndexOf(new int[] {(int) 2, (int) 3, (int) 2, (int) 3}, (int) 3, 0, 3))
        .isEqualTo(1);
    assertThat(Ints.lastIndexOf(new int[] {(int) 3, (int) 3, (int) 3, (int) 3}, (int) 3, 1, 3))
        .isEqualTo(2);

    assertThrows(IndexOutOfBoundsException.class, () -> Ints.lastIndexOf(ARRAY234, (int) 2, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Ints.lastIndexOf(ARRAY234, (int) 2, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Ints.lastIndexOf(ARRAY234, (int) 2, 2, 1));
  }

  @GwtIncompatible
  public void testMax_noArgs() {
    assertThrows(IllegalArgumentException.class, () -> max());
  }

  public void testMax() {
    assertThat(max(LEAST)).isEqualTo(LEAST);
    assertThat(max(GREATEST)).isEqualTo(GREATEST);
    assertThat(max((int) 8, (int) 6, (int) 7, (int) 5, (int) 3, (int) 0, (int) 9))
        .isEqualTo((int) 9);
  }

  @GwtIncompatible
  public void testMin_noArgs() {
    assertThrows(IllegalArgumentException.class, () -> min());
  }

  public void testMin() {
    assertThat(min(LEAST)).isEqualTo(LEAST);
    assertThat(min(GREATEST)).isEqualTo(GREATEST);
    assertThat(min((int) 8, (int) 6, (int) 7, (int) 5, (int) 3, (int) 0, (int) 9))
        .isEqualTo((int) 0);
  }

  public void testConstrainToRange() {
    assertThat(Ints.constrainToRange((int) 1, (int) 0, (int) 5)).isEqualTo((int) 1);
    assertThat(Ints.constrainToRange((int) 1, (int) 1, (int) 5)).isEqualTo((int) 1);
    assertThat(Ints.constrainToRange((int) 1, (int) 3, (int) 5)).isEqualTo((int) 3);
    assertThat(Ints.constrainToRange((int) 0, (int) -5, (int) -1)).isEqualTo((int) -1);
    assertThat(Ints.constrainToRange((int) 5, (int) 2, (int) 2)).isEqualTo((int) 2);
    assertThrows(
        IllegalArgumentException.class, () -> Ints.constrainToRange((int) 1, (int) 3, (int) 2));
  }

  public void testConcat() {
    assertThat(Ints.concat()).isEqualTo(EMPTY);
    assertThat(Ints.concat(EMPTY)).isEqualTo(EMPTY);
    assertThat(Ints.concat(EMPTY, EMPTY, EMPTY)).isEqualTo(EMPTY);
    assertThat(Ints.concat(ARRAY1)).isEqualTo(ARRAY1);
    assertThat(Ints.concat(ARRAY1)).isNotSameInstanceAs(ARRAY1);
    assertThat(Ints.concat(EMPTY, ARRAY1, EMPTY)).isEqualTo(ARRAY1);
    assertThat(Ints.concat(ARRAY1, ARRAY1, ARRAY1))
        .isEqualTo(new int[] {(int) 1, (int) 1, (int) 1});
    assertThat(Ints.concat(ARRAY1, ARRAY234))
        .isEqualTo(new int[] {(int) 1, (int) 2, (int) 3, (int) 4});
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

    int[][] arrays = new int[arraysDim1][];
    // it's shared to avoid using too much memory in tests
    int[] sharedArray = new int[arraysDim2];
    Arrays.fill(arrays, sharedArray);

    assertThrows(IllegalArgumentException.class, () -> Ints.concat(arrays));
  }

  public void testToByteArray() {
    assertThat(Ints.toByteArray(0x12131415)).isEqualTo(new byte[] {0x12, 0x13, 0x14, 0x15});
    assertThat(Ints.toByteArray(0xFFEEDDCC))
        .isEqualTo(new byte[] {(byte) 0xFF, (byte) 0xEE, (byte) 0xDD, (byte) 0xCC});
  }

  public void testFromByteArray() {
    assertThat(Ints.fromByteArray(new byte[] {0x12, 0x13, 0x14, 0x15, 0x33})).isEqualTo(0x12131415);
    assertThat(Ints.fromByteArray(new byte[] {(byte) 0xFF, (byte) 0xEE, (byte) 0xDD, (byte) 0xCC}))
        .isEqualTo(0xFFEEDDCC);
  }

  public void testFromByteArrayFails() {
    assertThrows(
        IllegalArgumentException.class, () -> Ints.fromByteArray(new byte[Ints.BYTES - 1]));
  }

  public void testFromBytes() {
    assertThat(Ints.fromBytes((byte) 0x12, (byte) 0x13, (byte) 0x14, (byte) 0x15))
        .isEqualTo(0x12131415);
    assertThat(Ints.fromBytes((byte) 0xFF, (byte) 0xEE, (byte) 0xDD, (byte) 0xCC))
        .isEqualTo(0xFFEEDDCC);
  }

  public void testByteArrayRoundTrips() {
    Random r = new Random(5);
    byte[] b = new byte[Ints.BYTES];

    // total overkill, but, it takes 0.1 sec so why not...
    for (int i = 0; i < 10000; i++) {
      int num = r.nextInt();
      assertThat(Ints.fromByteArray(Ints.toByteArray(num))).isEqualTo(num);

      r.nextBytes(b);
      assertThat(Ints.toByteArray(Ints.fromByteArray(b))).isEqualTo(b);
    }
  }

  public void testEnsureCapacity() {
    assertThat(Ints.ensureCapacity(EMPTY, 0, 1)).isSameInstanceAs(EMPTY);
    assertThat(Ints.ensureCapacity(ARRAY1, 0, 1)).isSameInstanceAs(ARRAY1);
    assertThat(Ints.ensureCapacity(ARRAY1, 1, 1)).isSameInstanceAs(ARRAY1);
    assertThat(Ints.ensureCapacity(ARRAY1, 2, 1)).isEqualTo(new int[] {(int) 1, (int) 0, (int) 0});
  }

  public void testEnsureCapacity_fail() {
    assertThrows(IllegalArgumentException.class, () -> Ints.ensureCapacity(ARRAY1, -1, 1));
    assertThrows(IllegalArgumentException.class, () -> Ints.ensureCapacity(ARRAY1, 1, -1));
  }

  public void testJoin() {
    assertThat(Ints.join(",", EMPTY)).isEmpty();
    assertThat(Ints.join(",", ARRAY1)).isEqualTo("1");
    assertThat(Ints.join(",", (int) 1, (int) 2)).isEqualTo("1,2");
    assertThat(Ints.join("", (int) 1, (int) 2, (int) 3)).isEqualTo("123");
  }

  public void testLexicographicalComparator() {
    List<int[]> ordered =
        asList(
            new int[] {},
            new int[] {LEAST},
            new int[] {LEAST, LEAST},
            new int[] {LEAST, (int) 1},
            new int[] {(int) 1},
            new int[] {(int) 1, LEAST},
            new int[] {GREATEST, GREATEST - (int) 1},
            new int[] {GREATEST, GREATEST},
            new int[] {GREATEST, GREATEST, GREATEST});

    Comparator<int[]> comparator = Ints.lexicographicalComparator();
    testComparator(comparator, ordered);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testLexicographicalComparatorSerializable() {
    Comparator<int[]> comparator = Ints.lexicographicalComparator();
    assertThat(reserialize(comparator)).isSameInstanceAs(comparator);
  }

  public void testReverse() {
    testReverse(new int[] {}, new int[] {});
    testReverse(new int[] {1}, new int[] {1});
    testReverse(new int[] {1, 2}, new int[] {2, 1});
    testReverse(new int[] {3, 1, 1}, new int[] {1, 1, 3});
    testReverse(new int[] {-1, 1, -2, 2}, new int[] {2, -2, 1, -1});
  }

  private static void testReverse(int[] input, int[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Ints.reverse(input);
    assertThat(input).isEqualTo(expectedOutput);
  }

  private static void testReverse(int[] input, int fromIndex, int toIndex, int[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Ints.reverse(input, fromIndex, toIndex);
    assertThat(input).isEqualTo(expectedOutput);
  }

  public void testReverseIndexed() {
    testReverse(new int[] {}, 0, 0, new int[] {});
    testReverse(new int[] {1}, 0, 1, new int[] {1});
    testReverse(new int[] {1, 2}, 0, 2, new int[] {2, 1});
    testReverse(new int[] {3, 1, 1}, 0, 2, new int[] {1, 3, 1});
    testReverse(new int[] {3, 1, 1}, 0, 1, new int[] {3, 1, 1});
    testReverse(new int[] {-1, 1, -2, 2}, 1, 3, new int[] {-1, -2, 1, 2});
  }

  private static void testRotate(int[] input, int distance, int[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Ints.rotate(input, distance);
    assertThat(input).isEqualTo(expectedOutput);
  }

  private static void testRotate(
      int[] input, int distance, int fromIndex, int toIndex, int[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Ints.rotate(input, distance, fromIndex, toIndex);
    assertThat(input).isEqualTo(expectedOutput);
  }

  public void testRotate_emptyArray() {
    int[] empty = {};
    int[] expected = {};
    testRotate(empty, -1, expected);
    testRotate(empty, 0, expected);
    testRotate(empty, 1, expected);
  }

  public void testRotate_singleElementArray() {
    int[] single = {1};
    int[] expected = {1};
    testRotate(single, -2, expected);
    testRotate(single, -1, expected);
    testRotate(single, 0, expected);
    testRotate(single, 1, expected);
    testRotate(single, 2, expected);
  }

  public void testRotate_multiElementArray() {
    testRotate(new int[] {1, 2}, -3, new int[] {2, 1});
    testRotate(new int[] {1, 2}, -1, new int[] {2, 1});
    testRotate(new int[] {1, 2}, -2, new int[] {1, 2});
    testRotate(new int[] {1, 2}, 0, new int[] {1, 2});
    testRotate(new int[] {1, 2}, 1, new int[] {2, 1});
    testRotate(new int[] {1, 2}, 2, new int[] {1, 2});
    testRotate(new int[] {1, 2}, 3, new int[] {2, 1});

    testRotate(new int[] {1, 2, 3}, -5, new int[] {3, 1, 2});
    testRotate(new int[] {1, 2, 3}, -4, new int[] {2, 3, 1});
    testRotate(new int[] {1, 2, 3}, -3, new int[] {1, 2, 3});
    testRotate(new int[] {1, 2, 3}, -2, new int[] {3, 1, 2});
    testRotate(new int[] {1, 2, 3}, -1, new int[] {2, 3, 1});
    testRotate(new int[] {1, 2, 3}, 0, new int[] {1, 2, 3});
    testRotate(new int[] {1, 2, 3}, 1, new int[] {3, 1, 2});
    testRotate(new int[] {1, 2, 3}, 2, new int[] {2, 3, 1});
    testRotate(new int[] {1, 2, 3}, 3, new int[] {1, 2, 3});
    testRotate(new int[] {1, 2, 3}, 4, new int[] {3, 1, 2});
    testRotate(new int[] {1, 2, 3}, 5, new int[] {2, 3, 1});

    testRotate(new int[] {1, 2, 3, 4}, -9, new int[] {2, 3, 4, 1});
    testRotate(new int[] {1, 2, 3, 4}, -5, new int[] {2, 3, 4, 1});
    testRotate(new int[] {1, 2, 3, 4}, -1, new int[] {2, 3, 4, 1});
    testRotate(new int[] {1, 2, 3, 4}, 0, new int[] {1, 2, 3, 4});
    testRotate(new int[] {1, 2, 3, 4}, 1, new int[] {4, 1, 2, 3});
    testRotate(new int[] {1, 2, 3, 4}, 5, new int[] {4, 1, 2, 3});
    testRotate(new int[] {1, 2, 3, 4}, 9, new int[] {4, 1, 2, 3});

    testRotate(new int[] {1, 2, 3, 4, 5}, -6, new int[] {2, 3, 4, 5, 1});
    testRotate(new int[] {1, 2, 3, 4, 5}, -4, new int[] {5, 1, 2, 3, 4});
    testRotate(new int[] {1, 2, 3, 4, 5}, -3, new int[] {4, 5, 1, 2, 3});
    testRotate(new int[] {1, 2, 3, 4, 5}, -1, new int[] {2, 3, 4, 5, 1});
    testRotate(new int[] {1, 2, 3, 4, 5}, 0, new int[] {1, 2, 3, 4, 5});
    testRotate(new int[] {1, 2, 3, 4, 5}, 1, new int[] {5, 1, 2, 3, 4});
    testRotate(new int[] {1, 2, 3, 4, 5}, 3, new int[] {3, 4, 5, 1, 2});
    testRotate(new int[] {1, 2, 3, 4, 5}, 4, new int[] {2, 3, 4, 5, 1});
    testRotate(new int[] {1, 2, 3, 4, 5}, 6, new int[] {5, 1, 2, 3, 4});
  }

  public void testRotate_minValueDistance() {
    testRotate(new int[] {1, 2, 3}, Integer.MIN_VALUE, new int[] {3, 1, 2});
    testRotate(new int[] {0, 1, 2, 3, 4}, Integer.MIN_VALUE, 1, 4, new int[] {0, 3, 1, 2, 4});
  }

  public void testRotateIndexed_emptyRange() {
    int[] empty = {};
    int[] expectedEmpty = {};
    testRotate(empty, 0, 0, 0, expectedEmpty);

    int[] single = {1};
    int[] expectedSingle = {1};
    testRotate(single, 1, 1, 1, expectedSingle);

    int[] array = {0, 1, 2};
    int[] expectedArray = {0, 1, 2};
    testRotate(array, 1, 1, 1, expectedArray);
    testRotate(array, -1, 2, 2, expectedArray);
  }

  public void testRotateIndexed_singleElementRange() {
    int[] single = {1};
    int[] expectedSingle = {1};
    testRotate(single, 0, 0, 1, expectedSingle);
    testRotate(single, 1, 0, 1, expectedSingle);

    int[] array = {0, 1, 2};
    int[] expectedArray = {0, 1, 2};
    testRotate(array, 1, 1, 2, expectedArray);
    testRotate(array, -1, 2, 3, expectedArray);
  }

  public void testRotateIndexed_multiElementRange() {
    // Rotate the central 5 elements, leaving the ends as-is
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, -6, 1, 6, new int[] {0, 2, 3, 4, 5, 1, 6});
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, -1, 1, 6, new int[] {0, 2, 3, 4, 5, 1, 6});
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, 0, 1, 6, new int[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, 5, 1, 6, new int[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, 14, 1, 6, new int[] {0, 2, 3, 4, 5, 1, 6});

    // Rotate the first three elements
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, -2, 0, 3, new int[] {2, 0, 1, 3, 4, 5, 6});
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, -1, 0, 3, new int[] {1, 2, 0, 3, 4, 5, 6});
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, 0, 0, 3, new int[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, 1, 0, 3, new int[] {2, 0, 1, 3, 4, 5, 6});
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, 2, 0, 3, new int[] {1, 2, 0, 3, 4, 5, 6});

    // Rotate the last four elements
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, -6, 3, 7, new int[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, -5, 3, 7, new int[] {0, 1, 2, 4, 5, 6, 3});
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, -4, 3, 7, new int[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, -3, 3, 7, new int[] {0, 1, 2, 6, 3, 4, 5});
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, -2, 3, 7, new int[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, -1, 3, 7, new int[] {0, 1, 2, 4, 5, 6, 3});
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, 0, 3, 7, new int[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, 1, 3, 7, new int[] {0, 1, 2, 6, 3, 4, 5});
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, 2, 3, 7, new int[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new int[] {0, 1, 2, 3, 4, 5, 6}, 3, 3, 7, new int[] {0, 1, 2, 4, 5, 6, 3});
  }

  public void testSortDescending() {
    testSortDescending(new int[] {}, new int[] {});
    testSortDescending(new int[] {1}, new int[] {1});
    testSortDescending(new int[] {1, 2}, new int[] {2, 1});
    testSortDescending(new int[] {1, 3, 1}, new int[] {3, 1, 1});
    testSortDescending(new int[] {-1, 1, -2, 2}, new int[] {2, 1, -1, -2});
  }

  private static void testSortDescending(int[] input, int[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Ints.sortDescending(input);
    assertThat(input).isEqualTo(expectedOutput);
  }

  private static void testSortDescending(
      int[] input, int fromIndex, int toIndex, int[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Ints.sortDescending(input, fromIndex, toIndex);
    assertThat(input).isEqualTo(expectedOutput);
  }

  public void testSortDescendingIndexed() {
    testSortDescending(new int[] {}, 0, 0, new int[] {});
    testSortDescending(new int[] {1}, 0, 1, new int[] {1});
    testSortDescending(new int[] {1, 2}, 0, 2, new int[] {2, 1});
    testSortDescending(new int[] {1, 3, 1}, 0, 2, new int[] {3, 1, 1});
    testSortDescending(new int[] {1, 3, 1}, 0, 1, new int[] {1, 3, 1});
    testSortDescending(new int[] {-1, -2, 1, 2}, 1, 3, new int[] {-1, 1, -2, 2});
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testStringConverterSerialization() {
    reserializeAndAssert(Ints.stringConverter());
  }

  public void testToArray() {
    // need explicit type parameter to avoid javac warning!?
    List<Integer> none = Arrays.asList();
    assertThat(Ints.toArray(none)).isEqualTo(EMPTY);

    List<Integer> one = asList((int) 1);
    assertThat(Ints.toArray(one)).isEqualTo(ARRAY1);

    int[] array = {(int) 0, (int) 1, (int) 0xdeadbeef};

    List<Integer> three = asList((int) 0, (int) 1, (int) 0xdeadbeef);
    assertThat(Ints.toArray(three)).isEqualTo(array);

    assertThat(Ints.toArray(Ints.asList(array))).isEqualTo(array);
  }

  public void testToArray_threadSafe() {
    for (int delta : new int[] {+1, 0, -1}) {
      for (int i = 0; i < VALUES.length; i++) {
        List<Integer> list = Ints.asList(VALUES).subList(0, i);
        Collection<Integer> misleadingSize = misleadingSizeCollection(delta);
        misleadingSize.addAll(list);
        int[] arr = Ints.toArray(misleadingSize);
        assertThat(arr).hasLength(i);
        for (int j = 0; j < i; j++) {
          assertThat(arr[j]).isEqualTo(VALUES[j]);
        }
      }
    }
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testToArray_withNull() {
    List<@Nullable Integer> list = asList((int) 0, (int) 1, null);
    assertThrows(NullPointerException.class, () -> Ints.toArray(list));
  }

  public void testToArray_withConversion() {
    int[] array = {0, 1, 2};

    List<Byte> bytes = asList((byte) 0, (byte) 1, (byte) 2);
    List<Short> shorts = asList((short) 0, (short) 1, (short) 2);
    List<Integer> ints = asList(0, 1, 2);
    List<Float> floats = asList(0.0f, 1.0f, 2.0f);
    List<Long> longs = asList(0L, 1L, 2L);
    List<Double> doubles = asList(0.0, 1.0, 2.0);

    assertThat(Ints.toArray(bytes)).isEqualTo(array);
    assertThat(Ints.toArray(shorts)).isEqualTo(array);
    assertThat(Ints.toArray(ints)).isEqualTo(array);
    assertThat(Ints.toArray(floats)).isEqualTo(array);
    assertThat(Ints.toArray(longs)).isEqualTo(array);
    assertThat(Ints.toArray(doubles)).isEqualTo(array);
  }

  @J2ktIncompatible // b/239034072: Kotlin varargs copy parameter arrays.
  public void testAsList_isAView() {
    int[] array = {(int) 0, (int) 1};
    List<Integer> list = Ints.asList(array);
    list.set(0, (int) 2);
    assertThat(array).isEqualTo(new int[] {(int) 2, (int) 1});
    array[1] = (int) 3;
    assertThat(list).containsExactly((int) 2, (int) 3).inOrder();
  }

  public void testAsList_toArray_roundTrip() {
    int[] array = {(int) 0, (int) 1, (int) 2};
    List<Integer> list = Ints.asList(array);
    int[] newArray = Ints.toArray(list);

    // Make sure it returned a copy
    list.set(0, (int) 4);
    assertThat(newArray).isEqualTo(new int[] {(int) 0, (int) 1, (int) 2});
    newArray[1] = (int) 5;
    assertThat((int) list.get(1)).isEqualTo((int) 1);
  }

  // This test stems from a real bug found by andrewk
  public void testAsList_subList_toArray_roundTrip() {
    int[] array = {(int) 0, (int) 1, (int) 2, (int) 3};
    List<Integer> list = Ints.asList(array);
    assertThat(Ints.toArray(list.subList(1, 3))).isEqualTo(new int[] {(int) 1, (int) 2});
    assertThat(Ints.toArray(list.subList(2, 2))).isEqualTo(new int[] {});
  }

  // `primitives` can't depend on `collect`, so this is what the prod code has to return.
  @SuppressWarnings("EmptyList")
  public void testAsListEmpty() {
    assertThat(Ints.asList(EMPTY)).isSameInstanceAs(emptyList());
  }

  @J2ktIncompatible
  @GwtIncompatible // NullPointerTester
  public void testNulls() {
    new NullPointerTester().testAllPublicStaticMethods(Ints.class);
  }

  public void testStringConverter_convert() {
    Converter<String, Integer> converter = Ints.stringConverter();
    assertThat(converter.convert("1")).isEqualTo(1);
    assertThat(converter.convert("0")).isEqualTo(0);
    assertThat(converter.convert("-1")).isEqualTo(-1);
    assertThat(converter.convert("0xff")).isEqualTo(255);
    assertThat(converter.convert("0xFF")).isEqualTo(255);
    assertThat(converter.convert("-0xFF")).isEqualTo(-255);
    assertThat(converter.convert("#0000FF")).isEqualTo(255);
    assertThat(converter.convert("0666")).isEqualTo(438);
  }

  public void testStringConverter_convertError() {
    assertThrows(NumberFormatException.class, () -> Ints.stringConverter().convert("notanumber"));
  }

  public void testStringConverter_nullConversions() {
    assertThat(Ints.stringConverter().convert(null)).isNull();
    assertThat(Ints.stringConverter().reverse().convert(null)).isNull();
  }

  public void testStringConverter_reverse() {
    Converter<String, Integer> converter = Ints.stringConverter();
    assertThat(converter.reverse().convert(1)).isEqualTo("1");
    assertThat(converter.reverse().convert(0)).isEqualTo("0");
    assertThat(converter.reverse().convert(-1)).isEqualTo("-1");
    assertThat(converter.reverse().convert(0xff)).isEqualTo("255");
    assertThat(converter.reverse().convert(0xFF)).isEqualTo("255");
    assertThat(converter.reverse().convert(-0xFF)).isEqualTo("-255");
    assertThat(converter.reverse().convert(0666)).isEqualTo("438");
  }

  @J2ktIncompatible
  @GwtIncompatible // NullPointerTester
  public void testStringConverter_nullPointerTester() {
    NullPointerTester tester = new NullPointerTester();
    tester.testAllPublicInstanceMethods(Ints.stringConverter());
  }

  public void testTryParse() {
    tryParseAndAssertEquals(0, "0");
    tryParseAndAssertEquals(0, "-0");
    tryParseAndAssertEquals(1, "1");
    tryParseAndAssertEquals(-1, "-1");
    tryParseAndAssertEquals(8900, "8900");
    tryParseAndAssertEquals(-8900, "-8900");
    tryParseAndAssertEquals(GREATEST, Integer.toString(GREATEST));
    tryParseAndAssertEquals(LEAST, Integer.toString(LEAST));
    assertThat(Ints.tryParse("")).isNull();
    assertThat(Ints.tryParse("-")).isNull();
    assertThat(Ints.tryParse("+1")).isNull();
    assertThat(Ints.tryParse("9999999999999999")).isNull();
    assertWithMessage("Max integer + 1")
        .that(Ints.tryParse(Long.toString(((long) GREATEST) + 1)))
        .isNull();
    assertWithMessage("Max integer * 10")
        .that(Ints.tryParse(Long.toString(((long) GREATEST) * 10)))
        .isNull();
    assertWithMessage("Min integer - 1")
        .that(Ints.tryParse(Long.toString(((long) LEAST) - 1)))
        .isNull();
    assertWithMessage("Min integer * 10")
        .that(Ints.tryParse(Long.toString(((long) LEAST) * 10)))
        .isNull();
    assertWithMessage("Max long").that(Ints.tryParse(Long.toString(Long.MAX_VALUE))).isNull();
    assertWithMessage("Min long").that(Ints.tryParse(Long.toString(Long.MIN_VALUE))).isNull();
    assertThat(Ints.tryParse("\u0662\u06f3")).isNull();
  }

  /**
   * Applies {@link Ints#tryParse(String)} to the given string and asserts that the result is as
   * expected.
   */
  private static void tryParseAndAssertEquals(Integer expected, String value) {
    assertThat(Ints.tryParse(value)).isEqualTo(expected);
  }

  public void testTryParse_radix() {
    for (int radix = Character.MIN_RADIX; radix <= Character.MAX_RADIX; radix++) {
      radixEncodeParseAndAssertEquals(0, radix);
      radixEncodeParseAndAssertEquals(8000, radix);
      radixEncodeParseAndAssertEquals(-8000, radix);
      radixEncodeParseAndAssertEquals(GREATEST, radix);
      radixEncodeParseAndAssertEquals(LEAST, radix);
      assertWithMessage("Radix: %s", radix).that(Ints.tryParse("9999999999999999", radix)).isNull();
      assertWithMessage("Radix: %s", radix)
          .that(Ints.tryParse(Long.toString((long) GREATEST + 1, radix), radix))
          .isNull();
      assertWithMessage("Radix: %s", radix)
          .that(Ints.tryParse(Long.toString((long) LEAST - 1, radix), radix))
          .isNull();
    }
    assertWithMessage("Hex string and dec parm").that(Ints.tryParse("FFFF", 10)).isNull();
    assertWithMessage("Mixed hex case").that(Ints.tryParse("ffFF", 16)).isEqualTo(65535);
  }

  /**
   * Encodes an integer as a string with given radix, then uses {@link Ints#tryParse(String, int)}
   * to parse the result. Asserts the result is the same as what we started with.
   */
  private static void radixEncodeParseAndAssertEquals(Integer value, int radix) {
    assertWithMessage("Radix: %s", radix)
        .that(Ints.tryParse(Integer.toString(value, radix), radix))
        .isEqualTo(value);
  }

  public void testTryParse_radixTooBig() {
    assertThrows(IllegalArgumentException.class, () -> Ints.tryParse("0", Character.MAX_RADIX + 1));
  }

  public void testTryParse_radixTooSmall() {
    assertThrows(IllegalArgumentException.class, () -> Ints.tryParse("0", Character.MIN_RADIX - 1));
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testTryParse_withNullGwt() {
    assertThat(Ints.tryParse("null")).isNull();
    assertThrows(NullPointerException.class, () -> Ints.tryParse(null));
  }

  private static int[] steppedIntArray(int length) {
    int[] array = new int[length];
    for (int i = 0; i < array.length; i++) {
      array[i] = i * 31;
    }
    return array;
  }

  private static int[] filledIntArray(int length, int value) {
    int[] array = new int[length];
    Arrays.fill(array, value);
    return array;
  }

  private static int[] repeatingIntPattern(int[] pattern, int length) {
    int[] result = new int[length];
    for (int i = 0; i < length; i++) {
      result[i] = pattern[i % pattern.length];
    }
    return result;
  }

  private static int naiveIndexOf(int[] array, int[] target, int fromIndex, int toIndex) {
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
}
