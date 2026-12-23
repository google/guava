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
import static com.google.common.primitives.Shorts.max;
import static com.google.common.primitives.Shorts.min;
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
 * Unit test for {@link Shorts}.
 *
 * @author Kevin Bourrillion
 */
@NullMarked
@GwtCompatible
public class ShortsTest extends TestCase {
  private static final short[] EMPTY = {};
  private static final short[] ARRAY1 = {(short) 1};
  private static final short[] ARRAY234 = {(short) 2, (short) 3, (short) 4};

  private static final short LEAST = Short.MIN_VALUE;
  private static final short GREATEST = Short.MAX_VALUE;

  private static final short[] VALUES = {LEAST, (short) -1, (short) 0, (short) 1, GREATEST};

  // We need to test that our method behaves like the JDK method.
  @SuppressWarnings("InlineMeInliner")
  public void testHashCode() {
    for (short value : VALUES) {
      assertThat(Shorts.hashCode(value)).isEqualTo(Short.hashCode(value));
    }
  }

  public void testCheckedCast() {
    for (short value : VALUES) {
      assertThat(Shorts.checkedCast((long) value)).isEqualTo(value);
    }
    assertCastFails(GREATEST + 1L);
    assertCastFails(LEAST - 1L);
    assertCastFails(Long.MAX_VALUE);
    assertCastFails(Long.MIN_VALUE);
  }

  public void testSaturatedCast() {
    for (short value : VALUES) {
      assertThat(Shorts.saturatedCast((long) value)).isEqualTo(value);
    }
    assertThat(Shorts.saturatedCast(GREATEST + 1L)).isEqualTo(GREATEST);
    assertThat(Shorts.saturatedCast(LEAST - 1L)).isEqualTo(LEAST);
    assertThat(Shorts.saturatedCast(Long.MAX_VALUE)).isEqualTo(GREATEST);
    assertThat(Shorts.saturatedCast(Long.MIN_VALUE)).isEqualTo(LEAST);
  }

  private static void assertCastFails(long value) {
    IllegalArgumentException ex =
        assertThrows(IllegalArgumentException.class, () -> Shorts.checkedCast(value));
    assertThat(ex).hasMessageThat().contains(String.valueOf(value));
  }

  // We need to test that our method behaves like the JDK method.
  @SuppressWarnings("InlineMeInliner")
  public void testCompare() {
    for (short x : VALUES) {
      for (short y : VALUES) {
        // Only compare the sign of the result of compare().
        int expected = Short.compare(x, y);
        int actual = Shorts.compare(x, y);
        if (expected == 0) {
          assertWithMessage("%s, %s", x, y).that(actual).isEqualTo(expected);
        } else if (expected < 0) {
          assertWithMessage("%s, %s (expected: %s, actual%s)", x, y, expected, actual)
              .that(actual < 0)
              .isTrue();
        } else {
          assertWithMessage("%s, %s (expected: %s, actual%s)", x, y, expected, actual)
              .that(actual > 0)
              .isTrue();
        }
      }
    }
  }

  public void testContains() {
    assertThat(Shorts.contains(EMPTY, (short) 1)).isFalse();
    assertThat(Shorts.contains(ARRAY1, (short) 2)).isFalse();
    assertThat(Shorts.contains(ARRAY234, (short) 1)).isFalse();
    assertThat(Shorts.contains(new short[] {(short) -1}, (short) -1)).isTrue();
    assertThat(Shorts.contains(ARRAY234, (short) 2)).isTrue();
    assertThat(Shorts.contains(ARRAY234, (short) 3)).isTrue();
    assertThat(Shorts.contains(ARRAY234, (short) 4)).isTrue();
  }

  public void testIndexOf() {
    assertThat(Shorts.indexOf(EMPTY, (short) 1)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY1, (short) 2)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY234, (short) 1)).isEqualTo(-1);
    assertThat(Shorts.indexOf(new short[] {(short) -1}, (short) -1)).isEqualTo(0);
    assertThat(Shorts.indexOf(ARRAY234, (short) 2)).isEqualTo(0);
    assertThat(Shorts.indexOf(ARRAY234, (short) 3)).isEqualTo(1);
    assertThat(Shorts.indexOf(ARRAY234, (short) 4)).isEqualTo(2);
    assertThat(Shorts.indexOf(new short[] {(short) 2, (short) 3, (short) 2, (short) 3}, (short) 3))
        .isEqualTo(1);
  }

  public void testIndexOfIndexed() {
    assertThat(Shorts.indexOf(EMPTY, (short) 1, 0, 0)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY1, (short) 2, 0, 1)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY234, (short) 1, 0, 3)).isEqualTo(-1);
    assertThat(Shorts.indexOf(new short[] {(short) -1}, (short) -1, 0, 1)).isEqualTo(0);
    assertThat(Shorts.indexOf(ARRAY234, (short) 2, 0, 3)).isEqualTo(0);
    assertThat(Shorts.indexOf(ARRAY234, (short) 2, 0, 0)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY234, (short) 2, 1, 3)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY234, (short) 3, 1, 2)).isEqualTo(1);
    assertThat(Shorts.indexOf(ARRAY234, (short) 3, 0, 1)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY234, (short) 4, 2, 3)).isEqualTo(2);
    assertThat(Shorts.indexOf(ARRAY234, (short) 4, 0, 2)).isEqualTo(-1);
    assertThat(
            Shorts.indexOf(
                new short[] {(short) 2, (short) 3, (short) 2, (short) 3}, (short) 3, 2, 4))
        .isEqualTo(3);
    assertThat(
            Shorts.indexOf(
                new short[] {(short) 3, (short) 3, (short) 3, (short) 3}, (short) 3, 1, 3))
        .isEqualTo(1);

    assertThrows(IndexOutOfBoundsException.class, () -> Shorts.indexOf(ARRAY234, (short) 2, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Shorts.indexOf(ARRAY234, (short) 2, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Shorts.indexOf(ARRAY234, (short) 2, 2, 1));
  }

  public void testIndexOf_arrayTarget() {
    assertThat(Shorts.indexOf(EMPTY, EMPTY)).isEqualTo(0);
    assertThat(Shorts.indexOf(ARRAY234, EMPTY)).isEqualTo(0);
    assertThat(Shorts.indexOf(EMPTY, ARRAY234)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY234, ARRAY1)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY1, ARRAY234)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY1, ARRAY1)).isEqualTo(0);
    assertThat(Shorts.indexOf(ARRAY234, ARRAY234)).isEqualTo(0);
    assertThat(Shorts.indexOf(ARRAY234, new short[] {(short) 2, (short) 3})).isEqualTo(0);
    assertThat(Shorts.indexOf(ARRAY234, new short[] {(short) 3, (short) 4})).isEqualTo(1);
    assertThat(Shorts.indexOf(ARRAY234, new short[] {(short) 3})).isEqualTo(1);
    assertThat(Shorts.indexOf(ARRAY234, new short[] {(short) 4})).isEqualTo(2);
    assertThat(
            Shorts.indexOf(
                new short[] {(short) 2, (short) 3, (short) 3, (short) 3, (short) 3},
                new short[] {(short) 3}))
        .isEqualTo(1);
    assertThat(
            Shorts.indexOf(
                new short[] {
                  (short) 2, (short) 3, (short) 2, (short) 3, (short) 4, (short) 2, (short) 3
                },
                new short[] {(short) 2, (short) 3, (short) 4}))
        .isEqualTo(2);
    assertThat(
            Shorts.indexOf(
                new short[] {
                  (short) 2, (short) 2, (short) 3, (short) 4, (short) 2, (short) 3, (short) 4
                },
                new short[] {(short) 2, (short) 3, (short) 4}))
        .isEqualTo(1);
    assertThat(
            Shorts.indexOf(
                new short[] {(short) 4, (short) 3, (short) 2},
                new short[] {(short) 2, (short) 3, (short) 4}))
        .isEqualTo(-1);
  }

  public void testIndexOf_arrayTargetIndexed() {
    assertThat(Shorts.indexOf(EMPTY, EMPTY, 0, 0)).isEqualTo(0);
    assertThat(Shorts.indexOf(ARRAY234, EMPTY, 0, 3)).isEqualTo(0);
    assertThat(Shorts.indexOf(ARRAY234, EMPTY, 1, 3)).isEqualTo(1);
    assertThat(Shorts.indexOf(ARRAY234, EMPTY, 2, 2)).isEqualTo(2);
    assertThat(Shorts.indexOf(ARRAY234, EMPTY, 3, 3)).isEqualTo(3);
    assertThat(Shorts.indexOf(EMPTY, ARRAY234, 0, 0)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY234, ARRAY1, 0, 3)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY1, ARRAY234, 0, 1)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY1, ARRAY1, 0, 1)).isEqualTo(0);
    assertThat(Shorts.indexOf(ARRAY1, ARRAY1, 0, 0)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY1, ARRAY1, 1, 1)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY234, ARRAY234, 0, 3)).isEqualTo(0);
    assertThat(Shorts.indexOf(ARRAY234, ARRAY234, 0, 2)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY234, ARRAY234, 1, 3)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY234, new short[] {(short) 2, (short) 3}, 0, 3)).isEqualTo(0);
    assertThat(Shorts.indexOf(ARRAY234, new short[] {(short) 2, (short) 3}, 0, 2)).isEqualTo(0);
    assertThat(Shorts.indexOf(ARRAY234, new short[] {(short) 2, (short) 3}, 0, 1)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY234, new short[] {(short) 2, (short) 3}, 1, 3)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY234, new short[] {(short) 3, (short) 4}, 0, 3)).isEqualTo(1);
    assertThat(Shorts.indexOf(ARRAY234, new short[] {(short) 3, (short) 4}, 1, 3)).isEqualTo(1);
    assertThat(Shorts.indexOf(ARRAY234, new short[] {(short) 3, (short) 4}, 1, 2)).isEqualTo(-1);
    assertThat(Shorts.indexOf(ARRAY234, new short[] {(short) 3}, 1, 2)).isEqualTo(1);
    assertThat(Shorts.indexOf(ARRAY234, new short[] {(short) 4}, 2, 3)).isEqualTo(2);
    assertThat(
            Shorts.indexOf(
                new short[] {(short) 2, (short) 3, (short) 3, (short) 3, (short) 3},
                new short[] {(short) 3},
                2,
                5))
        .isEqualTo(2);
    assertThat(
            Shorts.indexOf(
                new short[] {
                  (short) 2, (short) 3, (short) 2, (short) 3, (short) 4, (short) 2, (short) 3
                },
                new short[] {(short) 2, (short) 3, (short) 4},
                0,
                7))
        .isEqualTo(2);
    assertThat(
            Shorts.indexOf(
                new short[] {
                  (short) 2, (short) 3, (short) 2, (short) 3, (short) 4, (short) 2, (short) 3
                },
                new short[] {(short) 2, (short) 3, (short) 4},
                2,
                5))
        .isEqualTo(2);
    assertThat(
            Shorts.indexOf(
                new short[] {
                  (short) 2, (short) 3, (short) 2, (short) 3, (short) 4, (short) 2, (short) 3
                },
                new short[] {(short) 2, (short) 3, (short) 4},
                2,
                4))
        .isEqualTo(-1);
    assertThat(
            Shorts.indexOf(
                new short[] {
                  (short) 2, (short) 2, (short) 3, (short) 4, (short) 2, (short) 3, (short) 4
                },
                new short[] {(short) 2, (short) 3, (short) 4},
                2,
                7))
        .isEqualTo(4);
    assertThat(
            Shorts.indexOf(
                new short[] {(short) 4, (short) 3, (short) 2},
                new short[] {(short) 2, (short) 3, (short) 4},
                0,
                3))
        .isEqualTo(-1);

    assertThrows(IndexOutOfBoundsException.class, () -> Shorts.indexOf(ARRAY234, ARRAY1, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Shorts.indexOf(ARRAY234, ARRAY1, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Shorts.indexOf(ARRAY234, ARRAY1, 2, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Shorts.indexOf(ARRAY234, EMPTY, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Shorts.indexOf(ARRAY234, EMPTY, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Shorts.indexOf(ARRAY234, EMPTY, 2, 1));
  }

  public void testIndexOf_arrayTarget_emptyTargetReturnsFromIndex() {
    short[] array = {(short) 2, (short) 3, (short) 4, (short) 5, (short) 6};
    assertThat(Shorts.indexOf(array, EMPTY)).isEqualTo(0);
    assertThat(Shorts.indexOf(array, EMPTY, 2, 5)).isEqualTo(2);
    assertThat(Shorts.indexOf(array, EMPTY, 2, 2)).isEqualTo(2);
    assertThat(Shorts.indexOf(array, EMPTY, 5, 5)).isEqualTo(5);
  }

  public void testIndexOf_arrayTarget_shorterRangeThanTargetReturnsMinusOne() {
    short[] target = filledShortArray(300, (short) 7);
    short[] array = filledShortArray(350, (short) 7);
    assertThat(Shorts.indexOf(array, target, 1, 300)).isEqualTo(-1);
    assertThat(Shorts.indexOf(array, target, 0, 299)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_singleElementTargetMatchesInSubrange() {
    short[] array = {(short) 9, (short) 1, (short) 2, (short) 9, (short) 3};
    assertThat(Shorts.indexOf(array, new short[] {(short) 9})).isEqualTo(0);
    assertThat(Shorts.indexOf(array, new short[] {(short) 9}, 1, 4)).isEqualTo(3);
    assertThat(Shorts.indexOf(array, new short[] {(short) 9}, 1, 3)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_subrangeExcludesBoundaryMatches() {
    short[] array = {
      (short) 1, (short) 2, (short) 3, (short) 4, (short) 5, (short) 1, (short) 2, (short) 3
    };
    short[] target = {(short) 2, (short) 3, (short) 4, (short) 5};
    assertThat(Shorts.indexOf(array, target, 2, 8)).isEqualTo(-1);
    assertThat(Shorts.indexOf(array, target, 1, 4)).isEqualTo(-1);
    assertThat(Shorts.indexOf(array, target, 1, 5)).isEqualTo(1);
  }

  public void testIndexOf_arrayTarget_selfAliasMatchesAtZeroAndMissesWhenShifted() {
    short[] array = steppedShortArray(300);
    assertThat(Shorts.indexOf(array, array)).isEqualTo(0);
    assertThat(Shorts.indexOf(array, array, 0, array.length)).isEqualTo(0);
    assertThat(Shorts.indexOf(array, array, 1, array.length)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_equalLengthSingleElementMismatchReturnsMinusOne() {
    short[] array = steppedShortArray(300);

    short[] diffStart = Arrays.copyOf(array, array.length);
    diffStart[0] ^= 1;
    assertThat(Shorts.indexOf(array, diffStart)).isEqualTo(-1);

    short[] diffMid = Arrays.copyOf(array, array.length);
    diffMid[150] ^= 1;
    assertThat(Shorts.indexOf(array, diffMid)).isEqualTo(-1);

    short[] diffEnd = Arrays.copyOf(array, array.length);
    diffEnd[299] ^= 1;
    assertThat(Shorts.indexOf(array, diffEnd)).isEqualTo(-1);
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_arrayTarget_nullArrayThrowsNullPointerException() {
    assertThrows(NullPointerException.class, () -> Shorts.indexOf((short[]) null, EMPTY));
    assertThrows(NullPointerException.class, () -> Shorts.indexOf((short[]) null, EMPTY, 0, 0));
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_arrayTarget_nullTargetThrowsNullPointerException() {
    assertThrows(NullPointerException.class, () -> Shorts.indexOf(EMPTY, (short[]) null));
    assertThrows(NullPointerException.class, () -> Shorts.indexOf(EMPTY, (short[]) null, 0, 0));
  }

  public void testIndexOf_arrayTarget_twoWayAllConstantNeedle() {
    short[] target = filledShortArray(300, (short) 0);
    short[] array = filledShortArray(1500, (short) 0);
    for (int p = 250; p <= 1000; p += 250) {
      array[p] = (short) 1;
    }
    assertThat(Shorts.indexOf(array, target, 0, 1300)).isEqualTo(-1);
    assertThat(Shorts.indexOf(array, target)).isEqualTo(1001);
  }

  public void testIndexOf_arrayTarget_twoWayDescendingHeadSplit() {
    short[] target = filledShortArray(300, Short.MIN_VALUE);
    target[0] = Short.MAX_VALUE; // c == 1, p == 1, non-periodic

    short[] array = filledShortArray(1500, Short.MIN_VALUE);
    for (int p = 300; p <= 1350; p += 150) {
      array[p] = Short.MAX_VALUE;
    }
    assertThat(Shorts.indexOf(array, target)).isEqualTo(-1);

    Arrays.fill(array, 1050, array.length, Short.MIN_VALUE);
    System.arraycopy(target, 0, array, 1100, target.length);
    assertThat(Shorts.indexOf(array, target)).isEqualTo(1100);
  }

  public void testIndexOf_arrayTarget_twoWayAscendingTailRejectsLastElementMismatch() {
    short[] target = filledShortArray(300, (short) -1);
    target[target.length - 1] = Short.MAX_VALUE; // c == m - 1, guards i < m right-half upper bound

    short[] array = filledShortArray(1000, (short) -1);
    assertThat(Shorts.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 700, target.length);
    assertThat(Shorts.indexOf(array, target, 0, 999)).isEqualTo(-1);
    assertThat(Shorts.indexOf(array, target)).isEqualTo(700);
  }

  public void testIndexOf_arrayTarget_twoWayMidpointSplitWithInteriorMismatches() {
    short[] target = filledShortArray(300, (short) 0);
    target[14] = Short.MIN_VALUE;
    target[149] = Short.MIN_VALUE;
    target[285] = (short) -1; // c == 150 (m / 2), p == 136, non-periodic

    short[] array = filledShortArray(1500, (short) 0);
    // Left-half interior mismatch at index 75 with matching right half [150, 300).
    array[14] = Short.MIN_VALUE;
    array[75] = (short) 5;
    array[149] = Short.MIN_VALUE;
    array[285] = (short) -1;
    // Right-half interior mismatch at offset 284 before expected target[285] = -1.
    array[414] = Short.MIN_VALUE;
    array[549] = Short.MIN_VALUE;
    array[684] = (short) 5;
    assertThat(Shorts.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 1100, target.length);
    assertThat(Shorts.indexOf(array, target)).isEqualTo(1100);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicMemoryEqualsCriticalSplit() {
    short[] target = filledShortArray(299, (short) 0);
    target[149] = (short) 1; // c == 149, p == 150, periodic == true, memory == 149 == c

    short[] array = filledShortArray(450, (short) 0);
    array[0] = (short) 2; // Left-half mismatch at j = 0 -> j = 150, memory = 149 == c
    array[149] = (short) 1;
    array[299] = (short) 1;
    assertThat(Shorts.indexOf(array, target, 0, 448)).isEqualTo(-1);
    assertThat(Shorts.indexOf(array, target)).isEqualTo(150);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicMemoryGreaterThanCriticalSplit() {
    short[] pattern = {(short) 1, (short) 2, (short) 3};
    short[] target = repeatingShortPattern(pattern, 302); // c == 2, p == 3, memory == 299 > c
    short[] array = repeatingShortPattern(pattern, 400);
    array[1] = (short) 9;
    array[67] = (short) 9;

    assertThat(Shorts.indexOf(array, target, 0, 69 + target.length - 1)).isEqualTo(-1);
    assertThat(Shorts.indexOf(array, target)).isEqualTo(69);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicRightHalfMismatchResetsMemory() {
    short[] pattern = {(short) 1, (short) 2, (short) 3};
    short[] target = repeatingShortPattern(pattern, 302); // c == 2, p == 3, memory == 299
    short[] array = new short[1002];
    for (int i = 0; i < 368; i++) {
      array[i] = pattern[i % 3];
    }
    array[1] = (short) 9;
    array[67] = (short) 9;
    // j = 69 (memory = 299) matches array[368] = 3, then fails right half at array[369] = 9
    // -> shifts to j = 368 and resets memory = 0. Without reset, j = 368 would skip [368, 370).
    array[368] = (short) 3;
    array[369] = (short) 9;
    System.arraycopy(target, 2, array, 370, target.length - 2);

    assertThat(Shorts.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 700, target.length);
    assertThat(Shorts.indexOf(array, target)).isEqualTo(700);
  }

  public void testIndexOf_arrayTarget_twoWayNonPeriodicLeftHalfMismatchFullShift() {
    short[] target = filledShortArray(300, (short) 0);
    target[50] = (short) 1;
    target[100] = (short) 1;
    target[101] = (short) 1; // c == 102, p == 1, periodic == false, twShift == 199

    short[] array = filledShortArray(700, (short) 0);
    array[100] = (short) 1;
    array[101] = (short) 1;
    array[299] = (short) 1;
    array[300] = (short) 1;
    System.arraycopy(target, 0, array, 398, target.length);

    assertThat(Shorts.indexOf(array, target, 0, 697)).isEqualTo(-1);
    assertThat(Shorts.indexOf(array, target)).isEqualTo(398);
  }

  public void testIndexOf_arrayTarget_extremeSignedValuesWithoutOverflow() {
    short[] target = {
      Short.MIN_VALUE,
      Short.MAX_VALUE,
      (short) -1,
      (short) 0,
      (short) 1,
      Short.MIN_VALUE,
      Short.MAX_VALUE,
      (short) -2
    };
    short[] array = new short[400];
    for (int i = 0; i < array.length; i++) {
      array[i] = VALUES[i % VALUES.length];
    }
    assertThat(Shorts.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 250, target.length);
    assertThat(Shorts.indexOf(array, target)).isEqualTo(250);
  }

  public void testIndexOf_arrayTarget_randomizedDifferential() {
    Random rng = new Random(0x1234_5678L);
    short[][] alphabets = {
      {(short) 0, (short) 1}, {(short) 0, (short) 1, (short) 2}, VALUES,
    };
    int[] haystackLengths = {0, 1, 2, 3, 15, 64, 65, 255, 256, 400};
    int[] needleLengths = {0, 1, 2, 3, 4, 7, 16, 47, 48, 64, 128, 255, 256, 300};
    for (int alphabetIndex = 0; alphabetIndex < alphabets.length; alphabetIndex++) {
      short[] alphabet = alphabets[alphabetIndex];
      for (int trial = 0; trial < 80; trial++) {
        int n = haystackLengths[rng.nextInt(haystackLengths.length)];
        int m = needleLengths[rng.nextInt(needleLengths.length)];
        short[] array = new short[n];
        for (int i = 0; i < n; i++) {
          array[i] = alphabet[rng.nextInt(alphabet.length)];
        }
        short[] target = new short[m];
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
            .that(Shorts.indexOf(array, target, from, to))
            .isEqualTo(expected);
      }
    }
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialPrefixMismatch() {
    int n = 1_000_000;
    int m = 250_000;
    short[] allA = filledShortArray(n, (short) 'a');
    short[] prefixNeedle = filledShortArray(m, (short) 'a');
    prefixNeedle[m - 1] = (short) 'b';
    assertThat(Shorts.indexOf(allA, prefixNeedle)).isEqualTo(-1);
    allA[n - 1] = (short) 'b';
    assertThat(Shorts.indexOf(allA, prefixNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialMidMismatch() {
    int n = 1_000_000;
    int m = 250_000;
    short[] allA = filledShortArray(n, (short) 'a');
    short[] midNeedle = filledShortArray(m, (short) 'a');
    midNeedle[m / 2 - 1] = (short) 'b';
    assertThat(Shorts.indexOf(allA, midNeedle)).isEqualTo(-1);
    allA[n - m + (m / 2 - 1)] = (short) 'b';
    assertThat(Shorts.indexOf(allA, midNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialNonPeriodicTwoWay() {
    int n = 1_000_000;
    int m = 250_000;
    short[] abHaystack = new short[n];
    for (int i = 0; i < n; i++) {
      abHaystack[i] = (short) ((i & 1) == 0 ? 'a' : 'b');
    }
    short[] abNeedle = new short[m];
    for (int i = 0; i < m; i++) {
      abNeedle[i] = (short) ((i & 1) == 0 ? 'a' : 'b');
    }
    abNeedle[m / 2 - 2] = (short) 'c';
    abNeedle[m / 2 - 1] = (short) 'd';
    assertThat(Shorts.indexOf(abHaystack, abNeedle)).isEqualTo(-1);
    System.arraycopy(abNeedle, 0, abHaystack, n - m, m);
    assertThat(Shorts.indexOf(abHaystack, abNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialPeriodicTwoWay() {
    int n = 1_000_004;
    int m = 250_000;
    short[] pattern = {(short) 'd', (short) 'c', (short) 'a', (short) 'b'};
    short[] needle = repeatingShortPattern(pattern, m);
    short[] haystack = repeatingShortPattern(pattern, n);
    haystack[1] = (short) 'x';
    haystack[250_001] = (short) 'x';
    haystack[500_001] = (short) 'x';
    haystack[750_001] = (short) 'x';
    assertThat(Shorts.indexOf(haystack, needle, 0, 1_000_000)).isEqualTo(-1);
    assertThat(Shorts.indexOf(haystack, needle)).isEqualTo(750_004);
  }

  public void testLastIndexOf() {
    assertThat(Shorts.lastIndexOf(EMPTY, (short) 1)).isEqualTo(-1);
    assertThat(Shorts.lastIndexOf(ARRAY1, (short) 2)).isEqualTo(-1);
    assertThat(Shorts.lastIndexOf(ARRAY234, (short) 1)).isEqualTo(-1);
    assertThat(Shorts.lastIndexOf(new short[] {(short) -1}, (short) -1)).isEqualTo(0);
    assertThat(Shorts.lastIndexOf(ARRAY234, (short) 2)).isEqualTo(0);
    assertThat(Shorts.lastIndexOf(ARRAY234, (short) 3)).isEqualTo(1);
    assertThat(Shorts.lastIndexOf(ARRAY234, (short) 4)).isEqualTo(2);
    assertThat(
            Shorts.lastIndexOf(new short[] {(short) 2, (short) 3, (short) 2, (short) 3}, (short) 3))
        .isEqualTo(3);
  }

  public void testLastIndexOfIndexed() {
    assertThat(Shorts.lastIndexOf(EMPTY, (short) 1, 0, 0)).isEqualTo(-1);
    assertThat(Shorts.lastIndexOf(ARRAY1, (short) 2, 0, 1)).isEqualTo(-1);
    assertThat(Shorts.lastIndexOf(ARRAY234, (short) 1, 0, 3)).isEqualTo(-1);
    assertThat(Shorts.lastIndexOf(new short[] {(short) -1}, (short) -1, 0, 1)).isEqualTo(0);
    assertThat(Shorts.lastIndexOf(ARRAY234, (short) 2, 0, 3)).isEqualTo(0);
    assertThat(Shorts.lastIndexOf(ARRAY234, (short) 2, 0, 0)).isEqualTo(-1);
    assertThat(Shorts.lastIndexOf(ARRAY234, (short) 2, 1, 3)).isEqualTo(-1);
    assertThat(Shorts.lastIndexOf(ARRAY234, (short) 3, 1, 2)).isEqualTo(1);
    assertThat(Shorts.lastIndexOf(ARRAY234, (short) 3, 0, 1)).isEqualTo(-1);
    assertThat(Shorts.lastIndexOf(ARRAY234, (short) 4, 2, 3)).isEqualTo(2);
    assertThat(Shorts.lastIndexOf(ARRAY234, (short) 4, 0, 2)).isEqualTo(-1);
    assertThat(
            Shorts.lastIndexOf(
                new short[] {(short) 2, (short) 3, (short) 2, (short) 3}, (short) 3, 0, 3))
        .isEqualTo(1);
    assertThat(
            Shorts.lastIndexOf(
                new short[] {(short) 3, (short) 3, (short) 3, (short) 3}, (short) 3, 1, 3))
        .isEqualTo(2);

    assertThrows(
        IndexOutOfBoundsException.class, () -> Shorts.lastIndexOf(ARRAY234, (short) 2, -1, 1));
    assertThrows(
        IndexOutOfBoundsException.class, () -> Shorts.lastIndexOf(ARRAY234, (short) 2, 0, 4));
    assertThrows(
        IndexOutOfBoundsException.class, () -> Shorts.lastIndexOf(ARRAY234, (short) 2, 2, 1));
  }

  @GwtIncompatible
  public void testMax_noArgs() {
    assertThrows(IllegalArgumentException.class, () -> max());
  }

  public void testMax() {
    assertThat(max(LEAST)).isEqualTo(LEAST);
    assertThat(max(GREATEST)).isEqualTo(GREATEST);
    assertThat(max((short) 8, (short) 6, (short) 7, (short) 5, (short) 3, (short) 0, (short) 9))
        .isEqualTo((short) 9);
  }

  @GwtIncompatible
  public void testMin_noArgs() {
    assertThrows(IllegalArgumentException.class, () -> min());
  }

  public void testMin() {
    assertThat(min(LEAST)).isEqualTo(LEAST);
    assertThat(min(GREATEST)).isEqualTo(GREATEST);
    assertThat(min((short) 8, (short) 6, (short) 7, (short) 5, (short) 3, (short) 0, (short) 9))
        .isEqualTo((short) 0);
  }

  public void testConstrainToRange() {
    assertThat(Shorts.constrainToRange((short) 1, (short) 0, (short) 5)).isEqualTo((short) 1);
    assertThat(Shorts.constrainToRange((short) 1, (short) 1, (short) 5)).isEqualTo((short) 1);
    assertThat(Shorts.constrainToRange((short) 1, (short) 3, (short) 5)).isEqualTo((short) 3);
    assertThat(Shorts.constrainToRange((short) 0, (short) -5, (short) -1)).isEqualTo((short) -1);
    assertThat(Shorts.constrainToRange((short) 5, (short) 2, (short) 2)).isEqualTo((short) 2);
    assertThrows(
        IllegalArgumentException.class,
        () -> Shorts.constrainToRange((short) 1, (short) 3, (short) 2));
  }

  public void testConcat() {
    assertThat(Shorts.concat()).isEqualTo(EMPTY);
    assertThat(Shorts.concat(EMPTY)).isEqualTo(EMPTY);
    assertThat(Shorts.concat(EMPTY, EMPTY, EMPTY)).isEqualTo(EMPTY);
    assertThat(Shorts.concat(ARRAY1)).isEqualTo(ARRAY1);
    assertThat(Shorts.concat(ARRAY1)).isNotSameInstanceAs(ARRAY1);
    assertThat(Shorts.concat(EMPTY, ARRAY1, EMPTY)).isEqualTo(ARRAY1);
    assertThat(Shorts.concat(ARRAY1, ARRAY1, ARRAY1))
        .isEqualTo(new short[] {(short) 1, (short) 1, (short) 1});
    assertThat(Shorts.concat(ARRAY1, ARRAY234))
        .isEqualTo(new short[] {(short) 1, (short) 2, (short) 3, (short) 4});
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

    short[][] arrays = new short[arraysDim1][];
    // it's shared to avoid using too much memory in tests
    short[] sharedArray = new short[arraysDim2];
    Arrays.fill(arrays, sharedArray);

    assertThrows(IllegalArgumentException.class, () -> Shorts.concat(arrays));
  }

  @GwtIncompatible // Shorts.toByteArray
  public void testToByteArray() {
    assertThat(Shorts.toByteArray((short) 0x2345)).isEqualTo(new byte[] {0x23, 0x45});
    assertThat(Shorts.toByteArray((short) 0xFEDC)).isEqualTo(new byte[] {(byte) 0xFE, (byte) 0xDC});
  }

  @GwtIncompatible // Shorts.fromByteArray
  public void testFromByteArray() {
    assertThat(Shorts.fromByteArray(new byte[] {0x23, 0x45})).isEqualTo((short) 0x2345);
    assertThat(Shorts.fromByteArray(new byte[] {(byte) 0xFE, (byte) 0xDC}))
        .isEqualTo((short) 0xFEDC);
  }

  @GwtIncompatible // Shorts.fromByteArray
  public void testFromByteArrayFails() {
    assertThrows(IllegalArgumentException.class, () -> Shorts.fromByteArray(new byte[] {0x01}));
  }

  @GwtIncompatible // Shorts.fromBytes
  public void testFromBytes() {
    assertThat(Shorts.fromBytes((byte) 0x23, (byte) 0x45)).isEqualTo((short) 0x2345);
    assertThat(Shorts.fromBytes((byte) 0xFE, (byte) 0xDC)).isEqualTo((short) 0xFEDC);
  }

  @GwtIncompatible // Shorts.fromByteArray, Shorts.toByteArray
  public void testByteArrayRoundTrips() {
    Random r = new Random(5);
    byte[] b = new byte[Shorts.BYTES];

    // total overkill, but, it takes 0.1 sec so why not...
    for (int i = 0; i < 10000; i++) {
      short num = (short) r.nextInt();
      assertThat(Shorts.fromByteArray(Shorts.toByteArray(num))).isEqualTo(num);

      r.nextBytes(b);
      assertThat(Shorts.toByteArray(Shorts.fromByteArray(b))).isEqualTo(b);
    }
  }

  public void testEnsureCapacity() {
    assertThat(Shorts.ensureCapacity(EMPTY, 0, 1)).isSameInstanceAs(EMPTY);
    assertThat(Shorts.ensureCapacity(ARRAY1, 0, 1)).isSameInstanceAs(ARRAY1);
    assertThat(Shorts.ensureCapacity(ARRAY1, 1, 1)).isSameInstanceAs(ARRAY1);
    assertThat(Shorts.ensureCapacity(ARRAY1, 2, 1))
        .isEqualTo(new short[] {(short) 1, (short) 0, (short) 0});
  }

  public void testEnsureCapacity_fail() {
    assertThrows(IllegalArgumentException.class, () -> Shorts.ensureCapacity(ARRAY1, -1, 1));
    assertThrows(IllegalArgumentException.class, () -> Shorts.ensureCapacity(ARRAY1, 1, -1));
  }

  public void testJoin() {
    assertThat(Shorts.join(",", EMPTY)).isEmpty();
    assertThat(Shorts.join(",", ARRAY1)).isEqualTo("1");
    assertThat(Shorts.join(",", (short) 1, (short) 2)).isEqualTo("1,2");
    assertThat(Shorts.join("", (short) 1, (short) 2, (short) 3)).isEqualTo("123");
  }

  public void testLexicographicalComparator() {
    List<short[]> ordered =
        asList(
            new short[] {},
            new short[] {LEAST},
            new short[] {LEAST, LEAST},
            new short[] {LEAST, (short) 1},
            new short[] {(short) 1},
            new short[] {(short) 1, LEAST},
            new short[] {GREATEST, GREATEST - (short) 1},
            new short[] {GREATEST, GREATEST},
            new short[] {GREATEST, GREATEST, GREATEST});

    Comparator<short[]> comparator = Shorts.lexicographicalComparator();
    testComparator(comparator, ordered);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testLexicographicalComparatorSerializable() {
    Comparator<short[]> comparator = Shorts.lexicographicalComparator();
    assertThat(reserialize(comparator)).isSameInstanceAs(comparator);
  }

  public void testReverse() {
    testReverse(new short[] {}, new short[] {});
    testReverse(new short[] {1}, new short[] {1});
    testReverse(new short[] {1, 2}, new short[] {2, 1});
    testReverse(new short[] {3, 1, 1}, new short[] {1, 1, 3});
    testReverse(new short[] {-1, 1, -2, 2}, new short[] {2, -2, 1, -1});
  }

  private static void testReverse(short[] input, short[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Shorts.reverse(input);
    assertThat(input).isEqualTo(expectedOutput);
  }

  private static void testReverse(
      short[] input, int fromIndex, int toIndex, short[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Shorts.reverse(input, fromIndex, toIndex);
    assertThat(input).isEqualTo(expectedOutput);
  }

  public void testReverseIndexed() {
    testReverse(new short[] {}, 0, 0, new short[] {});
    testReverse(new short[] {1}, 0, 1, new short[] {1});
    testReverse(new short[] {1, 2}, 0, 2, new short[] {2, 1});
    testReverse(new short[] {3, 1, 1}, 0, 2, new short[] {1, 3, 1});
    testReverse(new short[] {3, 1, 1}, 0, 1, new short[] {3, 1, 1});
    testReverse(new short[] {-1, 1, -2, 2}, 1, 3, new short[] {-1, -2, 1, 2});
  }

  private static void testRotate(short[] input, int distance, short[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Shorts.rotate(input, distance);
    assertThat(input).isEqualTo(expectedOutput);
  }

  private static void testRotate(
      short[] input, int distance, int fromIndex, int toIndex, short[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Shorts.rotate(input, distance, fromIndex, toIndex);
    assertThat(input).isEqualTo(expectedOutput);
  }

  public void testRotate_emptyArray() {
    short[] empty = {};
    short[] expected = {};
    testRotate(empty, -1, expected);
    testRotate(empty, 0, expected);
    testRotate(empty, 1, expected);
  }

  public void testRotate_singleElementArray() {
    short[] single = {1};
    short[] expected = {1};
    testRotate(single, -2, expected);
    testRotate(single, -1, expected);
    testRotate(single, 0, expected);
    testRotate(single, 1, expected);
    testRotate(single, 2, expected);
  }

  public void testRotate_multiElementArray() {
    testRotate(new short[] {1, 2}, -3, new short[] {2, 1});
    testRotate(new short[] {1, 2}, -1, new short[] {2, 1});
    testRotate(new short[] {1, 2}, -2, new short[] {1, 2});
    testRotate(new short[] {1, 2}, 0, new short[] {1, 2});
    testRotate(new short[] {1, 2}, 1, new short[] {2, 1});
    testRotate(new short[] {1, 2}, 2, new short[] {1, 2});
    testRotate(new short[] {1, 2}, 3, new short[] {2, 1});

    testRotate(new short[] {1, 2, 3}, -5, new short[] {3, 1, 2});
    testRotate(new short[] {1, 2, 3}, -4, new short[] {2, 3, 1});
    testRotate(new short[] {1, 2, 3}, -3, new short[] {1, 2, 3});
    testRotate(new short[] {1, 2, 3}, -2, new short[] {3, 1, 2});
    testRotate(new short[] {1, 2, 3}, -1, new short[] {2, 3, 1});
    testRotate(new short[] {1, 2, 3}, 0, new short[] {1, 2, 3});
    testRotate(new short[] {1, 2, 3}, 1, new short[] {3, 1, 2});
    testRotate(new short[] {1, 2, 3}, 2, new short[] {2, 3, 1});
    testRotate(new short[] {1, 2, 3}, 3, new short[] {1, 2, 3});
    testRotate(new short[] {1, 2, 3}, 4, new short[] {3, 1, 2});
    testRotate(new short[] {1, 2, 3}, 5, new short[] {2, 3, 1});

    testRotate(new short[] {1, 2, 3, 4}, -9, new short[] {2, 3, 4, 1});
    testRotate(new short[] {1, 2, 3, 4}, -5, new short[] {2, 3, 4, 1});
    testRotate(new short[] {1, 2, 3, 4}, -1, new short[] {2, 3, 4, 1});
    testRotate(new short[] {1, 2, 3, 4}, 0, new short[] {1, 2, 3, 4});
    testRotate(new short[] {1, 2, 3, 4}, 1, new short[] {4, 1, 2, 3});
    testRotate(new short[] {1, 2, 3, 4}, 5, new short[] {4, 1, 2, 3});
    testRotate(new short[] {1, 2, 3, 4}, 9, new short[] {4, 1, 2, 3});

    testRotate(new short[] {1, 2, 3, 4, 5}, -6, new short[] {2, 3, 4, 5, 1});
    testRotate(new short[] {1, 2, 3, 4, 5}, -4, new short[] {5, 1, 2, 3, 4});
    testRotate(new short[] {1, 2, 3, 4, 5}, -3, new short[] {4, 5, 1, 2, 3});
    testRotate(new short[] {1, 2, 3, 4, 5}, -1, new short[] {2, 3, 4, 5, 1});
    testRotate(new short[] {1, 2, 3, 4, 5}, 0, new short[] {1, 2, 3, 4, 5});
    testRotate(new short[] {1, 2, 3, 4, 5}, 1, new short[] {5, 1, 2, 3, 4});
    testRotate(new short[] {1, 2, 3, 4, 5}, 3, new short[] {3, 4, 5, 1, 2});
    testRotate(new short[] {1, 2, 3, 4, 5}, 4, new short[] {2, 3, 4, 5, 1});
    testRotate(new short[] {1, 2, 3, 4, 5}, 6, new short[] {5, 1, 2, 3, 4});
  }

  public void testRotate_minValueDistance() {
    testRotate(new short[] {1, 2, 3}, Integer.MIN_VALUE, new short[] {3, 1, 2});
    testRotate(new short[] {0, 1, 2, 3, 4}, Integer.MIN_VALUE, 1, 4, new short[] {0, 3, 1, 2, 4});
  }

  public void testRotateIndexed_emptyRange() {
    short[] empty = {};
    short[] expectedEmpty = {};
    testRotate(empty, 0, 0, 0, expectedEmpty);

    short[] single = {1};
    short[] expectedSingle = {1};
    testRotate(single, 1, 1, 1, expectedSingle);

    short[] array = {0, 1, 2};
    short[] expectedArray = {0, 1, 2};
    testRotate(array, 1, 1, 1, expectedArray);
    testRotate(array, -1, 2, 2, expectedArray);
  }

  public void testRotateIndexed_singleElementRange() {
    short[] single = {1};
    short[] expectedSingle = {1};
    testRotate(single, 0, 0, 1, expectedSingle);
    testRotate(single, 1, 0, 1, expectedSingle);

    short[] array = {0, 1, 2};
    short[] expectedArray = {0, 1, 2};
    testRotate(array, 1, 1, 2, expectedArray);
    testRotate(array, -1, 2, 3, expectedArray);
  }

  public void testRotateIndexed_multiElementRange() {
    // Rotate the central 5 elements, leaving the ends as-is
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, -6, 1, 6, new short[] {0, 2, 3, 4, 5, 1, 6});
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, -1, 1, 6, new short[] {0, 2, 3, 4, 5, 1, 6});
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, 0, 1, 6, new short[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, 5, 1, 6, new short[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, 14, 1, 6, new short[] {0, 2, 3, 4, 5, 1, 6});

    // Rotate the first three elements
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, -2, 0, 3, new short[] {2, 0, 1, 3, 4, 5, 6});
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, -1, 0, 3, new short[] {1, 2, 0, 3, 4, 5, 6});
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, 0, 0, 3, new short[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, 1, 0, 3, new short[] {2, 0, 1, 3, 4, 5, 6});
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, 2, 0, 3, new short[] {1, 2, 0, 3, 4, 5, 6});

    // Rotate the last four elements
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, -6, 3, 7, new short[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, -5, 3, 7, new short[] {0, 1, 2, 4, 5, 6, 3});
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, -4, 3, 7, new short[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, -3, 3, 7, new short[] {0, 1, 2, 6, 3, 4, 5});
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, -2, 3, 7, new short[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, -1, 3, 7, new short[] {0, 1, 2, 4, 5, 6, 3});
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, 0, 3, 7, new short[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, 1, 3, 7, new short[] {0, 1, 2, 6, 3, 4, 5});
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, 2, 3, 7, new short[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new short[] {0, 1, 2, 3, 4, 5, 6}, 3, 3, 7, new short[] {0, 1, 2, 4, 5, 6, 3});
  }

  public void testSortDescending() {
    testSortDescending(new short[] {}, new short[] {});
    testSortDescending(new short[] {1}, new short[] {1});
    testSortDescending(new short[] {1, 2}, new short[] {2, 1});
    testSortDescending(new short[] {1, 3, 1}, new short[] {3, 1, 1});
    testSortDescending(new short[] {-1, 1, -2, 2}, new short[] {2, 1, -1, -2});
  }

  private static void testSortDescending(short[] input, short[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Shorts.sortDescending(input);
    assertThat(input).isEqualTo(expectedOutput);
  }

  private static void testSortDescending(
      short[] input, int fromIndex, int toIndex, short[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Shorts.sortDescending(input, fromIndex, toIndex);
    assertThat(input).isEqualTo(expectedOutput);
  }

  public void testSortDescendingIndexed() {
    testSortDescending(new short[] {}, 0, 0, new short[] {});
    testSortDescending(new short[] {1}, 0, 1, new short[] {1});
    testSortDescending(new short[] {1, 2}, 0, 2, new short[] {2, 1});
    testSortDescending(new short[] {1, 3, 1}, 0, 2, new short[] {3, 1, 1});
    testSortDescending(new short[] {1, 3, 1}, 0, 1, new short[] {1, 3, 1});
    testSortDescending(new short[] {-1, -2, 1, 2}, 1, 3, new short[] {-1, 1, -2, 2});
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testStringConverterSerialization() {
    reserializeAndAssert(Shorts.stringConverter());
  }

  public void testToArray() {
    // need explicit type parameter to avoid javac warning!?
    List<Short> none = Arrays.asList();
    assertThat(Shorts.toArray(none)).isEqualTo(EMPTY);

    List<Short> one = asList((short) 1);
    assertThat(Shorts.toArray(one)).isEqualTo(ARRAY1);

    short[] array = {(short) 0, (short) 1, (short) 3};

    List<Short> three = asList((short) 0, (short) 1, (short) 3);
    assertThat(Shorts.toArray(three)).isEqualTo(array);

    assertThat(Shorts.toArray(Shorts.asList(array))).isEqualTo(array);
  }

  public void testToArray_threadSafe() {
    for (int delta : new int[] {+1, 0, -1}) {
      for (int i = 0; i < VALUES.length; i++) {
        List<Short> list = Shorts.asList(VALUES).subList(0, i);
        Collection<Short> misleadingSize = misleadingSizeCollection(delta);
        misleadingSize.addAll(list);
        short[] arr = Shorts.toArray(misleadingSize);
        assertThat(arr).hasLength(i);
        for (int j = 0; j < i; j++) {
          assertThat(arr[j]).isEqualTo(VALUES[j]);
        }
      }
    }
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testToArray_withNull() {
    List<@Nullable Short> list = asList((short) 0, (short) 1, null);
    assertThrows(NullPointerException.class, () -> Shorts.toArray(list));
  }

  public void testToArray_withConversion() {
    short[] array = {(short) 0, (short) 1, (short) 2};

    List<Byte> bytes = asList((byte) 0, (byte) 1, (byte) 2);
    List<Short> shorts = asList((short) 0, (short) 1, (short) 2);
    List<Integer> ints = asList(0, 1, 2);
    List<Float> floats = asList(0.0f, 1.0f, 2.0f);
    List<Long> longs = asList(0L, 1L, 2L);
    List<Double> doubles = asList(0.0, 1.0, 2.0);

    assertThat(Shorts.toArray(bytes)).isEqualTo(array);
    assertThat(Shorts.toArray(shorts)).isEqualTo(array);
    assertThat(Shorts.toArray(ints)).isEqualTo(array);
    assertThat(Shorts.toArray(floats)).isEqualTo(array);
    assertThat(Shorts.toArray(longs)).isEqualTo(array);
    assertThat(Shorts.toArray(doubles)).isEqualTo(array);
  }

  @J2ktIncompatible // b/239034072: Kotlin varargs copy parameter arrays.
  public void testAsList_isAView() {
    short[] array = {(short) 0, (short) 1};
    List<Short> list = Shorts.asList(array);
    list.set(0, (short) 2);
    assertThat(array).isEqualTo(new short[] {(short) 2, (short) 1});
    array[1] = (short) 3;
    assertThat(list).containsExactly((short) 2, (short) 3).inOrder();
  }

  public void testAsList_toArray_roundTrip() {
    short[] array = {(short) 0, (short) 1, (short) 2};
    List<Short> list = Shorts.asList(array);
    short[] newArray = Shorts.toArray(list);

    // Make sure it returned a copy
    list.set(0, (short) 4);
    assertThat(newArray).isEqualTo(new short[] {(short) 0, (short) 1, (short) 2});
    newArray[1] = (short) 5;
    assertThat((short) list.get(1)).isEqualTo((short) 1);
  }

  // This test stems from a real bug found by andrewk
  public void testAsList_subList_toArray_roundTrip() {
    short[] array = {(short) 0, (short) 1, (short) 2, (short) 3};
    List<Short> list = Shorts.asList(array);
    assertThat(Shorts.toArray(list.subList(1, 3))).isEqualTo(new short[] {(short) 1, (short) 2});
    assertThat(Shorts.toArray(list.subList(2, 2))).isEqualTo(new short[] {});
  }

  // `primitives` can't depend on `collect`, so this is what the prod code has to return.
  @SuppressWarnings("EmptyList")
  public void testAsListEmpty() {
    assertThat(Shorts.asList(EMPTY)).isSameInstanceAs(emptyList());
  }

  @J2ktIncompatible
  @GwtIncompatible // NullPointerTester
  public void testNulls() {
    new NullPointerTester().testAllPublicStaticMethods(Shorts.class);
  }

  public void testStringConverter_convert() {
    Converter<String, Short> converter = Shorts.stringConverter();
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
    assertThrows(NumberFormatException.class, () -> Shorts.stringConverter().convert("notanumber"));
  }

  public void testStringConverter_nullConversions() {
    assertThat(Shorts.stringConverter().convert(null)).isNull();
    assertThat(Shorts.stringConverter().reverse().convert(null)).isNull();
  }

  public void testStringConverter_reverse() {
    Converter<String, Short> converter = Shorts.stringConverter();
    assertThat(converter.reverse().convert((short) 1)).isEqualTo("1");
    assertThat(converter.reverse().convert((short) 0)).isEqualTo("0");
    assertThat(converter.reverse().convert((short) -1)).isEqualTo("-1");
    assertThat(converter.reverse().convert((short) 0xff)).isEqualTo("255");
    assertThat(converter.reverse().convert((short) 0xFF)).isEqualTo("255");
    assertThat(converter.reverse().convert((short) -0xFF)).isEqualTo("-255");
    assertThat(converter.reverse().convert((short) 0666)).isEqualTo("438");
  }

  @J2ktIncompatible
  @GwtIncompatible // NullPointerTester
  public void testStringConverter_nullPointerTester() {
    NullPointerTester tester = new NullPointerTester();
    tester.testAllPublicInstanceMethods(Shorts.stringConverter());
  }

  private static short[] steppedShortArray(int length) {
    short[] array = new short[length];
    for (int i = 0; i < array.length; i++) {
      array[i] = (short) (i * 31);
    }
    return array;
  }

  private static short[] filledShortArray(int length, short value) {
    short[] array = new short[length];
    Arrays.fill(array, value);
    return array;
  }

  private static short[] repeatingShortPattern(short[] pattern, int length) {
    short[] result = new short[length];
    for (int i = 0; i < length; i++) {
      result[i] = pattern[i % pattern.length];
    }
    return result;
  }

  private static int naiveIndexOf(short[] array, short[] target, int fromIndex, int toIndex) {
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
