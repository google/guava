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
import static com.google.common.primitives.Doubles.max;
import static com.google.common.primitives.Doubles.min;
import static com.google.common.testing.SerializableTester.reserialize;
import static com.google.common.testing.SerializableTester.reserializeAndAssert;
import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;
import static java.lang.Double.NaN;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.base.Converter;
import com.google.common.collect.ImmutableList;
import com.google.common.testing.NullPointerTester;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.regex.Pattern;
import junit.framework.TestCase;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Unit test for {@link Doubles}.
 *
 * @author Kevin Bourrillion
 */
@NullMarked
@GwtCompatible
public class DoublesTest extends TestCase {
  private static final double[] EMPTY = {};
  private static final double[] ARRAY1 = {1.0};
  private static final double[] ARRAY234 = {2.0, 3.0, 4.0};

  private static final double LEAST = Double.NEGATIVE_INFINITY;
  private static final double GREATEST = Double.POSITIVE_INFINITY;

  private static final double[] NUMBERS = {
    LEAST,
    -Double.MAX_VALUE,
    -1.0,
    -0.5,
    -0.1,
    -0.0,
    0.0,
    0.1,
    0.5,
    1.0,
    Double.MAX_VALUE,
    GREATEST,
    Double.MIN_NORMAL,
    -Double.MIN_NORMAL,
    Doubles.MIN_POSITIVE_VALUE,
    -Doubles.MIN_POSITIVE_VALUE,
    Integer.MIN_VALUE,
    Integer.MAX_VALUE,
    Long.MIN_VALUE,
    Long.MAX_VALUE
  };

  private static final double[] VALUES = Doubles.concat(NUMBERS, new double[] {NaN});

  @GwtIncompatible
  // We want to test that we've defined the constant with the correct value.
  @SuppressWarnings("TruthConstantAsserts")
  public void testMinPositive() {
    assertThat(Doubles.MIN_POSITIVE_VALUE).isEqualTo(Math.nextUp(0.0));
  }

  // We need to test that our method behaves like the JDK method.
  @SuppressWarnings("InlineMeInliner")
  public void testHashCode() {
    for (double value : VALUES) {
      assertThat(Doubles.hashCode(value)).isEqualTo(Double.hashCode(value));
    }
  }

  @SuppressWarnings("InlineMeInliner") // We need to test our method.
  public void testIsFinite() {
    for (double value : NUMBERS) {
      assertThat(Doubles.isFinite(value)).isEqualTo(Double.isFinite(value));
    }
  }

  // We need to test that our method behaves like the JDK method.
  @SuppressWarnings("InlineMeInliner")
  public void testCompare() {
    for (double x : VALUES) {
      for (double y : VALUES) {
        // note: spec requires only that the sign is the same
        assertWithMessage("%s, %s", x, y)
            .that(Doubles.compare(x, y))
            .isEqualTo(Double.compare(x, y));
      }
    }
  }

  public void testContains() {
    assertThat(Doubles.contains(EMPTY, 1.0)).isFalse();
    assertThat(Doubles.contains(ARRAY1, 2.0)).isFalse();
    assertThat(Doubles.contains(ARRAY234, 1.0)).isFalse();
    assertThat(Doubles.contains(new double[] {-1.0}, -1.0)).isTrue();
    assertThat(Doubles.contains(ARRAY234, 2.0)).isTrue();
    assertThat(Doubles.contains(ARRAY234, 3.0)).isTrue();
    assertThat(Doubles.contains(ARRAY234, 4.0)).isTrue();

    for (double value : NUMBERS) {
      assertWithMessage("%s", value)
          .that(Doubles.contains(new double[] {5.0, value}, value))
          .isTrue();
    }
    assertThat(Doubles.contains(new double[] {5.0, NaN}, NaN)).isFalse();
  }

  public void testIndexOf() {
    assertThat(Doubles.indexOf(EMPTY, 1.0)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY1, 2.0)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY234, 1.0)).isEqualTo(-1);
    assertThat(Doubles.indexOf(new double[] {-1.0}, -1.0)).isEqualTo(0);
    assertThat(Doubles.indexOf(ARRAY234, 2.0)).isEqualTo(0);
    assertThat(Doubles.indexOf(ARRAY234, 3.0)).isEqualTo(1);
    assertThat(Doubles.indexOf(ARRAY234, 4.0)).isEqualTo(2);
    assertThat(Doubles.indexOf(new double[] {2.0, 3.0, 2.0, 3.0}, 3.0)).isEqualTo(1);

    for (double value : NUMBERS) {
      assertWithMessage("%s", value)
          .that(Doubles.indexOf(new double[] {5.0, value}, value))
          .isEqualTo(1);
    }
    assertThat(Doubles.indexOf(new double[] {5.0, NaN}, NaN)).isEqualTo(-1);
  }

  public void testIndexOfIndexed() {
    assertThat(Doubles.indexOf(EMPTY, 1.0, 0, 0)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY1, 2.0, 0, 1)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY234, 1.0, 0, 3)).isEqualTo(-1);
    assertThat(Doubles.indexOf(new double[] {-1.0}, -1.0, 0, 1)).isEqualTo(0);
    assertThat(Doubles.indexOf(ARRAY234, 2.0, 0, 3)).isEqualTo(0);
    assertThat(Doubles.indexOf(ARRAY234, 2.0, 0, 0)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY234, 2.0, 1, 3)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY234, 3.0, 1, 2)).isEqualTo(1);
    assertThat(Doubles.indexOf(ARRAY234, 3.0, 0, 1)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY234, 4.0, 2, 3)).isEqualTo(2);
    assertThat(Doubles.indexOf(ARRAY234, 4.0, 0, 2)).isEqualTo(-1);
    assertThat(Doubles.indexOf(new double[] {2.0, 3.0, 2.0, 3.0}, 3.0, 2, 4)).isEqualTo(3);
    assertThat(Doubles.indexOf(new double[] {3.0, 3.0, 3.0, 3.0}, 3.0, 1, 3)).isEqualTo(1);

    for (double value : NUMBERS) {
      assertWithMessage("%s", value)
          .that(Doubles.indexOf(new double[] {5.0, value}, value, 1, 2))
          .isEqualTo(1);
    }
    assertThat(Doubles.indexOf(new double[] {5.0, NaN}, NaN, 0, 2)).isEqualTo(-1);

    assertThrows(IndexOutOfBoundsException.class, () -> Doubles.indexOf(ARRAY234, 2.0, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Doubles.indexOf(ARRAY234, 2.0, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Doubles.indexOf(ARRAY234, 2.0, 2, 1));
  }

  public void testIndexOf_arrayTarget() {
    assertThat(Doubles.indexOf(EMPTY, EMPTY)).isEqualTo(0);
    assertThat(Doubles.indexOf(ARRAY234, EMPTY)).isEqualTo(0);
    assertThat(Doubles.indexOf(EMPTY, ARRAY234)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY234, ARRAY1)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY1, ARRAY234)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY1, ARRAY1)).isEqualTo(0);
    assertThat(Doubles.indexOf(ARRAY234, ARRAY234)).isEqualTo(0);
    assertThat(Doubles.indexOf(ARRAY234, new double[] {2.0, 3.0})).isEqualTo(0);
    assertThat(Doubles.indexOf(ARRAY234, new double[] {3.0, 4.0})).isEqualTo(1);
    assertThat(Doubles.indexOf(ARRAY234, new double[] {3.0})).isEqualTo(1);
    assertThat(Doubles.indexOf(ARRAY234, new double[] {4.0})).isEqualTo(2);
    assertThat(Doubles.indexOf(new double[] {2.0, 3.0, 3.0, 3.0, 3.0}, new double[] {3.0}))
        .isEqualTo(1);
    assertThat(
            Doubles.indexOf(
                new double[] {2.0, 3.0, 2.0, 3.0, 4.0, 2.0, 3.0}, new double[] {2.0, 3.0, 4.0}))
        .isEqualTo(2);
    assertThat(
            Doubles.indexOf(
                new double[] {2.0, 2.0, 3.0, 4.0, 2.0, 3.0, 4.0}, new double[] {2.0, 3.0, 4.0}))
        .isEqualTo(1);
    assertThat(Doubles.indexOf(new double[] {4.0, 3.0, 2.0}, new double[] {2.0, 3.0, 4.0}))
        .isEqualTo(-1);

    for (double value : NUMBERS) {
      assertWithMessage("%s", value)
          .that(Doubles.indexOf(new double[] {5.0, value, value, 5.0}, new double[] {value, value}))
          .isEqualTo(1);
    }
    assertThat(Doubles.indexOf(new double[] {5.0, NaN, NaN, 5.0}, new double[] {NaN, NaN}))
        .isEqualTo(-1);
  }

  public void testIndexOf_arrayTargetIndexed() {
    assertThat(Doubles.indexOf(EMPTY, EMPTY, 0, 0)).isEqualTo(0);
    assertThat(Doubles.indexOf(ARRAY234, EMPTY, 0, 3)).isEqualTo(0);
    assertThat(Doubles.indexOf(ARRAY234, EMPTY, 1, 3)).isEqualTo(1);
    assertThat(Doubles.indexOf(ARRAY234, EMPTY, 2, 2)).isEqualTo(2);
    assertThat(Doubles.indexOf(ARRAY234, EMPTY, 3, 3)).isEqualTo(3);
    assertThat(Doubles.indexOf(EMPTY, ARRAY234, 0, 0)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY234, ARRAY1, 0, 3)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY1, ARRAY234, 0, 1)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY1, ARRAY1, 0, 1)).isEqualTo(0);
    assertThat(Doubles.indexOf(ARRAY1, ARRAY1, 0, 0)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY1, ARRAY1, 1, 1)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY234, ARRAY234, 0, 3)).isEqualTo(0);
    assertThat(Doubles.indexOf(ARRAY234, ARRAY234, 0, 2)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY234, ARRAY234, 1, 3)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY234, new double[] {2.0, 3.0}, 0, 3)).isEqualTo(0);
    assertThat(Doubles.indexOf(ARRAY234, new double[] {2.0, 3.0}, 0, 2)).isEqualTo(0);
    assertThat(Doubles.indexOf(ARRAY234, new double[] {2.0, 3.0}, 0, 1)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY234, new double[] {2.0, 3.0}, 1, 3)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY234, new double[] {3.0, 4.0}, 0, 3)).isEqualTo(1);
    assertThat(Doubles.indexOf(ARRAY234, new double[] {3.0, 4.0}, 1, 3)).isEqualTo(1);
    assertThat(Doubles.indexOf(ARRAY234, new double[] {3.0, 4.0}, 1, 2)).isEqualTo(-1);
    assertThat(Doubles.indexOf(ARRAY234, new double[] {3.0}, 1, 2)).isEqualTo(1);
    assertThat(Doubles.indexOf(ARRAY234, new double[] {4.0}, 2, 3)).isEqualTo(2);
    assertThat(Doubles.indexOf(new double[] {2.0, 3.0, 3.0, 3.0, 3.0}, new double[] {3.0}, 2, 5))
        .isEqualTo(2);
    assertThat(
            Doubles.indexOf(
                new double[] {2.0, 3.0, 2.0, 3.0, 4.0, 2.0, 3.0},
                new double[] {2.0, 3.0, 4.0},
                0,
                7))
        .isEqualTo(2);
    assertThat(
            Doubles.indexOf(
                new double[] {2.0, 3.0, 2.0, 3.0, 4.0, 2.0, 3.0},
                new double[] {2.0, 3.0, 4.0},
                2,
                5))
        .isEqualTo(2);
    assertThat(
            Doubles.indexOf(
                new double[] {2.0, 3.0, 2.0, 3.0, 4.0, 2.0, 3.0},
                new double[] {2.0, 3.0, 4.0},
                2,
                4))
        .isEqualTo(-1);
    assertThat(
            Doubles.indexOf(
                new double[] {2.0, 2.0, 3.0, 4.0, 2.0, 3.0, 4.0},
                new double[] {2.0, 3.0, 4.0},
                2,
                7))
        .isEqualTo(4);
    assertThat(Doubles.indexOf(new double[] {4.0, 3.0, 2.0}, new double[] {2.0, 3.0, 4.0}, 0, 3))
        .isEqualTo(-1);

    for (double value : NUMBERS) {
      assertWithMessage("%s", value)
          .that(
              Doubles.indexOf(
                  new double[] {5.0, value, value, 5.0}, new double[] {value, value}, 1, 3))
          .isEqualTo(1);
    }
    assertThat(Doubles.indexOf(new double[] {5.0, NaN, NaN, 5.0}, new double[] {NaN, NaN}, 0, 4))
        .isEqualTo(-1);

    assertThrows(IndexOutOfBoundsException.class, () -> Doubles.indexOf(ARRAY234, ARRAY1, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Doubles.indexOf(ARRAY234, ARRAY1, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Doubles.indexOf(ARRAY234, ARRAY1, 2, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Doubles.indexOf(ARRAY234, EMPTY, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Doubles.indexOf(ARRAY234, EMPTY, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Doubles.indexOf(ARRAY234, EMPTY, 2, 1));
  }

  public void testIndexOf_arrayTarget_emptyTargetReturnsFromIndex() {
    double[] array = {2.0, 3.0, 4.0, 5.0, 6.0};
    assertThat(Doubles.indexOf(array, EMPTY)).isEqualTo(0);
    assertThat(Doubles.indexOf(array, EMPTY, 2, 5)).isEqualTo(2);
    assertThat(Doubles.indexOf(array, EMPTY, 2, 2)).isEqualTo(2);
    assertThat(Doubles.indexOf(array, EMPTY, 5, 5)).isEqualTo(5);
  }

  public void testIndexOf_arrayTarget_shorterRangeThanTargetReturnsMinusOne() {
    double[] target = filledDoubleArray(300, 7.0);
    double[] array = filledDoubleArray(350, 7.0);
    assertThat(Doubles.indexOf(array, target, 1, 300)).isEqualTo(-1);
    assertThat(Doubles.indexOf(array, target, 0, 299)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_singleElementTargetMatchesInSubrange() {
    double[] array = {9.0, 1.0, 2.0, 9.0, 3.0};
    assertThat(Doubles.indexOf(array, new double[] {9.0})).isEqualTo(0);
    assertThat(Doubles.indexOf(array, new double[] {9.0}, 1, 4)).isEqualTo(3);
    assertThat(Doubles.indexOf(array, new double[] {9.0}, 1, 3)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_subrangeExcludesBoundaryMatches() {
    double[] array = {1.0, 2.0, 3.0, 4.0, 5.0, 1.0, 2.0, 3.0};
    double[] target = {2.0, 3.0, 4.0, 5.0};
    assertThat(Doubles.indexOf(array, target, 2, 8)).isEqualTo(-1);
    assertThat(Doubles.indexOf(array, target, 1, 4)).isEqualTo(-1);
    assertThat(Doubles.indexOf(array, target, 1, 5)).isEqualTo(1);
  }

  public void testIndexOf_arrayTarget_selfAliasMatchesAtZeroAndMissesWhenShifted() {
    double[] array = steppedDoubleArray(300);
    assertThat(Doubles.indexOf(array, array)).isEqualTo(0);
    assertThat(Doubles.indexOf(array, array, 0, array.length)).isEqualTo(0);
    assertThat(Doubles.indexOf(array, array, 1, array.length)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_equalLengthSingleElementMismatchReturnsMinusOne() {
    double[] array = steppedDoubleArray(300);

    double[] diffStart = Arrays.copyOf(array, array.length);
    diffStart[0] += 1.0;
    assertThat(Doubles.indexOf(array, diffStart)).isEqualTo(-1);

    double[] diffMid = Arrays.copyOf(array, array.length);
    diffMid[150] += 1.0;
    assertThat(Doubles.indexOf(array, diffMid)).isEqualTo(-1);

    double[] diffEnd = Arrays.copyOf(array, array.length);
    diffEnd[299] += 1.0;
    assertThat(Doubles.indexOf(array, diffEnd)).isEqualTo(-1);
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_arrayTarget_nullArrayThrowsNullPointerException() {
    assertThrows(NullPointerException.class, () -> Doubles.indexOf((double[]) null, EMPTY));
    assertThrows(NullPointerException.class, () -> Doubles.indexOf((double[]) null, EMPTY, 0, 0));
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_arrayTarget_nullTargetThrowsNullPointerException() {
    assertThrows(NullPointerException.class, () -> Doubles.indexOf(EMPTY, (double[]) null));
    assertThrows(NullPointerException.class, () -> Doubles.indexOf(EMPTY, (double[]) null, 0, 0));
  }

  public void testIndexOf_arrayTarget_twoWayAllConstantNeedle() {
    double[] target = filledDoubleArray(300, 0.0);
    double[] array = filledDoubleArray(1500, 0.0);
    for (int p = 250; p <= 1000; p += 250) {
      array[p] = 1.0;
    }
    assertThat(Doubles.indexOf(array, target, 0, 1300)).isEqualTo(-1);
    assertThat(Doubles.indexOf(array, target)).isEqualTo(1001);
  }

  public void testIndexOf_arrayTarget_twoWayDescendingHeadSplit() {
    double[] target = filledDoubleArray(300, -Double.MAX_VALUE);
    target[0] = Double.MAX_VALUE; // c == 1, p == 1, non-periodic

    double[] array = filledDoubleArray(1500, -Double.MAX_VALUE);
    for (int p = 300; p <= 1350; p += 150) {
      array[p] = Double.MAX_VALUE;
    }
    assertThat(Doubles.indexOf(array, target)).isEqualTo(-1);

    Arrays.fill(array, 1050, array.length, -Double.MAX_VALUE);
    System.arraycopy(target, 0, array, 1100, target.length);
    assertThat(Doubles.indexOf(array, target)).isEqualTo(1100);
  }

  public void testIndexOf_arrayTarget_twoWayAscendingTailRejectsLastElementMismatch() {
    double[] target = filledDoubleArray(300, -1.0);
    target[target.length - 1] = Double.MAX_VALUE; // c == m - 1, guards i < m right-half bound

    double[] array = filledDoubleArray(1000, -1.0);
    assertThat(Doubles.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 700, target.length);
    assertThat(Doubles.indexOf(array, target, 0, 999)).isEqualTo(-1);
    assertThat(Doubles.indexOf(array, target)).isEqualTo(700);
  }

  public void testIndexOf_arrayTarget_twoWayMidpointSplitWithInteriorMismatches() {
    double[] target = filledDoubleArray(300, 0.0);
    target[14] = -10.0;
    target[149] = -10.0;
    target[285] = -1.0; // c == 150 (m / 2), p == 136, non-periodic

    double[] array = filledDoubleArray(1500, 0.0);
    // Left-half interior mismatch at index 75 with matching right half [150, 300).
    array[14] = -10.0;
    array[75] = 5.0;
    array[149] = -10.0;
    array[285] = -1.0;
    // Right-half interior mismatch at offset 284 before expected target[285] = -1.0.
    array[414] = -10.0;
    array[549] = -10.0;
    array[684] = 5.0;
    assertThat(Doubles.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 1100, target.length);
    assertThat(Doubles.indexOf(array, target)).isEqualTo(1100);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicMemoryEqualsCriticalSplit() {
    double[] target = filledDoubleArray(299, 0.0);
    target[149] = 1.0; // c == 149, p == 150, periodic == true, memory == 149 == c

    double[] array = filledDoubleArray(450, 0.0);
    array[0] = 2.0; // Left-half mismatch at j = 0 -> j = 150, memory = 149 == c
    array[149] = 1.0;
    array[299] = 1.0;
    assertThat(Doubles.indexOf(array, target, 0, 448)).isEqualTo(-1);
    assertThat(Doubles.indexOf(array, target)).isEqualTo(150);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicMemoryGreaterThanCriticalSplit() {
    double[] pattern = {1.0, 2.0, 3.0};
    double[] target = repeatingDoublePattern(pattern, 302); // c == 2, p == 3, memory == 299 > c
    double[] array = repeatingDoublePattern(pattern, 400);
    array[1] = 9.0;
    array[67] = 9.0;

    assertThat(Doubles.indexOf(array, target, 0, 69 + target.length - 1)).isEqualTo(-1);
    assertThat(Doubles.indexOf(array, target)).isEqualTo(69);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicRightHalfMismatchResetsMemory() {
    double[] pattern = {1.0, 2.0, 3.0};
    double[] target = repeatingDoublePattern(pattern, 302); // c == 2, p == 3, memory == 299
    double[] array = new double[1002];
    for (int i = 0; i < 368; i++) {
      array[i] = pattern[i % 3];
    }
    array[1] = 9.0;
    array[67] = 9.0;
    // j = 69 (memory = 299) matches array[368] = 3.0, then fails right half at array[369] = 9.0
    // -> shifts to j = 368 and resets memory = 0. Without reset, j = 368 would skip [368, 370).
    array[368] = 3.0;
    array[369] = 9.0;
    System.arraycopy(target, 2, array, 370, target.length - 2);

    assertThat(Doubles.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 700, target.length);
    assertThat(Doubles.indexOf(array, target)).isEqualTo(700);
  }

  public void testIndexOf_arrayTarget_twoWayNonPeriodicLeftHalfMismatchFullShift() {
    double[] target = filledDoubleArray(300, 0.0);
    target[50] = 1.0;
    target[100] = 1.0;
    target[101] = 1.0; // c == 102, p == 1, periodic == false, twShift == 199

    double[] array = filledDoubleArray(700, 0.0);
    array[100] = 1.0;
    array[101] = 1.0;
    array[299] = 1.0;
    array[300] = 1.0;
    System.arraycopy(target, 0, array, 398, target.length);

    assertThat(Doubles.indexOf(array, target, 0, 697)).isEqualTo(-1);
    assertThat(Doubles.indexOf(array, target)).isEqualTo(398);
  }

  public void testIndexOf_arrayTarget_negativeAndPositiveZeroCrossMatch() {
    assertThat(Doubles.indexOf(new double[] {0.0, 1.0, +0.0, -0.0}, new double[] {1.0, +0.0, -0.0}))
        .isEqualTo(1);
    assertThat(
            Doubles.indexOf(new double[] {-0.0, 1.0, -0.0, +0.0}, new double[] {1.0, -0.0, +0.0}))
        .isEqualTo(1);
    assertThat(
            Doubles.indexOf(
                new double[] {-0.0, +0.0, -0.0, +0.0, -0.0}, new double[] {+0.0, -0.0, +0.0, -0.0}))
        .isEqualTo(0);
    assertThat(
            Doubles.indexOf(
                new double[] {-0.0, +0.0, -0.0, +0.0, -0.0},
                new double[] {+0.0, -0.0, +0.0, -0.0},
                1,
                5))
        .isEqualTo(1);

    double[] target = repeatingDoublePattern(new double[] {+0.0, -0.0, 1.0}, 302);
    double[] array = repeatingDoublePattern(new double[] {-0.0, +0.0, 1.0}, 400);
    array[1] = 9.0;
    array[67] = 9.0;
    assertThat(Doubles.indexOf(array, target)).isEqualTo(69);
  }

  public void testIndexOf_arrayTarget_signedZeroInPeriodicTargetMatchesPositiveZeros() {
    // Guards against replacing compareNonNaN with Double.compare, which orders -0.0 < +0.0 and
    // causes Two-Way to skip past index 1.
    assertThat(
            Doubles.indexOf(new double[] {9.0, +0.0, +0.0, +0.0}, new double[] {+0.0, -0.0, +0.0}))
        .isEqualTo(1);
  }

  public void testIndexOf_arrayTarget_nanInTargetAlwaysReturnsMinusOne() {
    double otherNan = Double.longBitsToDouble(0x7ff8000000000001L);
    assertThat(Doubles.indexOf(new double[] {1.0, NaN, 2.0}, new double[] {NaN})).isEqualTo(-1);
    assertThat(Doubles.indexOf(new double[] {1.0, NaN, 2.0, 3.0}, new double[] {NaN, 2.0, 3.0}))
        .isEqualTo(-1);
    assertThat(Doubles.indexOf(new double[] {1.0, NaN, 2.0}, new double[] {1.0, NaN, 2.0}))
        .isEqualTo(-1);
    assertThat(Doubles.indexOf(new double[] {1.0, 2.0, NaN}, new double[] {1.0, 2.0, NaN}))
        .isEqualTo(-1);
    assertThat(Doubles.indexOf(new double[] {1.0, otherNan, 2.0}, new double[] {1.0, NaN, 2.0}))
        .isEqualTo(-1);

    double[] longWithNan = filledDoubleArray(300, 1.0);
    longWithNan[150] = NaN;
    assertThat(Doubles.indexOf(longWithNan, longWithNan)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_nanInTargetDoesNotFalseMatchNonNanArray() {
    // Without upfront NaN rejection, NaN non-transitivity can miscompute a periodic Two-Way
    // factorization and skip the left-half check on a non-NaN haystack.
    assertThat(Doubles.indexOf(new double[] {9.0, 9.0, 1.0, 1.0}, new double[] {2.0, NaN, 1.0}))
        .isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_nanInHaystackDoesNotPreventLaterMatch() {
    double[] pattern = {0.0, 0.0, 1.0};
    double[] target = repeatingDoublePattern(pattern, 302); // c == 2, p == 3, memory == 299
    double[] array = new double[1050];
    for (int i = 0; i < 368; i++) {
      array[i] = pattern[i % 3];
    }
    array[1] = 9.0;
    array[67] = NaN; // Exercises NaN in right half (j = 0) and left-half rangeEquals (j = 66).
    array[368] = 1.0;
    array[369] = NaN; // Exercises NaN in memorized right half (j = 69), resetting memory = 0.
    System.arraycopy(target, 2, array, 370, target.length - 2);

    assertThat(Doubles.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 700, target.length);
    assertThat(Doubles.indexOf(array, target)).isEqualTo(700);
  }

  public void testIndexOf_arrayTarget_infinitiesSubnormalsAndMaxValueTwoWay() {
    double[] extremes = {
      Double.NEGATIVE_INFINITY,
      -Double.MAX_VALUE,
      -Double.MIN_NORMAL,
      -Doubles.MIN_POSITIVE_VALUE,
      Doubles.MIN_POSITIVE_VALUE,
      Double.MIN_NORMAL,
      Double.MAX_VALUE,
      Double.POSITIVE_INFINITY,
    };
    double[] target = {
      Double.NEGATIVE_INFINITY,
      Double.POSITIVE_INFINITY,
      Double.MAX_VALUE,
      -Double.MAX_VALUE,
      Double.MIN_NORMAL,
      -Double.MIN_NORMAL,
      Doubles.MIN_POSITIVE_VALUE,
      -Doubles.MIN_POSITIVE_VALUE,
    };
    double[] array = new double[400];
    for (int i = 0; i < array.length; i++) {
      array[i] = extremes[i % extremes.length];
    }
    assertThat(Doubles.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 250, target.length);
    assertThat(Doubles.indexOf(array, target)).isEqualTo(250);
  }

  public void testIndexOf_arrayTarget_randomizedDifferential() {
    Random rng = new Random(0x1234_5678L);
    double[][] alphabets = {
      {0.0, 1.0}, {0.0, 1.0, 2.0}, {-0.0, 0.0, 1.0, NaN}, VALUES,
    };
    int[] haystackLengths = {0, 1, 2, 3, 15, 64, 65, 255, 256, 400};
    int[] needleLengths = {0, 1, 2, 3, 4, 7, 16, 47, 48, 64, 128, 255, 256, 300};
    for (int alphabetIndex = 0; alphabetIndex < alphabets.length; alphabetIndex++) {
      double[] alphabet = alphabets[alphabetIndex];
      for (int trial = 0; trial < 80; trial++) {
        int n = haystackLengths[rng.nextInt(haystackLengths.length)];
        int m = needleLengths[rng.nextInt(needleLengths.length)];
        double[] array = new double[n];
        for (int i = 0; i < n; i++) {
          array[i] = alphabet[rng.nextInt(alphabet.length)];
        }
        double[] target = new double[m];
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
            .that(Doubles.indexOf(array, target, from, to))
            .isEqualTo(expected);
      }
    }
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialPrefixMismatch() {
    int n = 1_000_000;
    int m = 250_000;
    double[] allA = filledDoubleArray(n, 1.0);
    double[] prefixNeedle = filledDoubleArray(m, 1.0);
    prefixNeedle[m - 1] = 2.0;
    assertThat(Doubles.indexOf(allA, prefixNeedle)).isEqualTo(-1);
    allA[n - 1] = 2.0;
    assertThat(Doubles.indexOf(allA, prefixNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialMidMismatch() {
    int n = 1_000_000;
    int m = 250_000;
    double[] allA = filledDoubleArray(n, 1.0);
    double[] midNeedle = filledDoubleArray(m, 1.0);
    midNeedle[m / 2 - 1] = 2.0;
    assertThat(Doubles.indexOf(allA, midNeedle)).isEqualTo(-1);
    allA[n - m + (m / 2 - 1)] = 2.0;
    assertThat(Doubles.indexOf(allA, midNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialNonPeriodicTwoWay() {
    int n = 1_000_000;
    int m = 250_000;
    double[] abHaystack = new double[n];
    for (int i = 0; i < n; i++) {
      abHaystack[i] = (i & 1) == 0 ? 1.0 : 2.0;
    }
    double[] abNeedle = new double[m];
    for (int i = 0; i < m; i++) {
      abNeedle[i] = (i & 1) == 0 ? 1.0 : 2.0;
    }
    abNeedle[m / 2 - 2] = 3.0;
    abNeedle[m / 2 - 1] = 4.0;
    assertThat(Doubles.indexOf(abHaystack, abNeedle)).isEqualTo(-1);
    System.arraycopy(abNeedle, 0, abHaystack, n - m, m);
    assertThat(Doubles.indexOf(abHaystack, abNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialPeriodicTwoWay() {
    int n = 1_000_004;
    int m = 250_000;
    double[] pattern = {4.0, 3.0, 1.0, 2.0};
    double[] needle = repeatingDoublePattern(pattern, m);
    double[] haystack = repeatingDoublePattern(pattern, n);
    haystack[1] = 9.0;
    haystack[250_001] = 9.0;
    haystack[500_001] = 9.0;
    haystack[750_001] = 9.0;
    assertThat(Doubles.indexOf(haystack, needle, 0, 1_000_000)).isEqualTo(-1);
    assertThat(Doubles.indexOf(haystack, needle)).isEqualTo(750_004);
  }

  public void testLastIndexOf() {
    assertThat(Doubles.lastIndexOf(EMPTY, 1.0)).isEqualTo(-1);
    assertThat(Doubles.lastIndexOf(ARRAY1, 2.0)).isEqualTo(-1);
    assertThat(Doubles.lastIndexOf(ARRAY234, 1.0)).isEqualTo(-1);
    assertThat(Doubles.lastIndexOf(new double[] {-1.0}, -1.0)).isEqualTo(0);
    assertThat(Doubles.lastIndexOf(ARRAY234, 2.0)).isEqualTo(0);
    assertThat(Doubles.lastIndexOf(ARRAY234, 3.0)).isEqualTo(1);
    assertThat(Doubles.lastIndexOf(ARRAY234, 4.0)).isEqualTo(2);
    assertThat(Doubles.lastIndexOf(new double[] {2.0, 3.0, 2.0, 3.0}, 3.0)).isEqualTo(3);

    for (double value : NUMBERS) {
      assertWithMessage("%s", value)
          .that(Doubles.lastIndexOf(new double[] {value, 5.0}, value))
          .isEqualTo(0);
    }
    assertThat(Doubles.lastIndexOf(new double[] {NaN, 5.0}, NaN)).isEqualTo(-1);
  }

  public void testLastIndexOfIndexed() {
    assertThat(Doubles.lastIndexOf(EMPTY, 1.0, 0, 0)).isEqualTo(-1);
    assertThat(Doubles.lastIndexOf(ARRAY1, 2.0, 0, 1)).isEqualTo(-1);
    assertThat(Doubles.lastIndexOf(ARRAY234, 1.0, 0, 3)).isEqualTo(-1);
    assertThat(Doubles.lastIndexOf(new double[] {-1.0}, -1.0, 0, 1)).isEqualTo(0);
    assertThat(Doubles.lastIndexOf(ARRAY234, 2.0, 0, 3)).isEqualTo(0);
    assertThat(Doubles.lastIndexOf(ARRAY234, 2.0, 0, 0)).isEqualTo(-1);
    assertThat(Doubles.lastIndexOf(ARRAY234, 2.0, 1, 3)).isEqualTo(-1);
    assertThat(Doubles.lastIndexOf(ARRAY234, 3.0, 1, 2)).isEqualTo(1);
    assertThat(Doubles.lastIndexOf(ARRAY234, 3.0, 0, 1)).isEqualTo(-1);
    assertThat(Doubles.lastIndexOf(ARRAY234, 4.0, 2, 3)).isEqualTo(2);
    assertThat(Doubles.lastIndexOf(ARRAY234, 4.0, 0, 2)).isEqualTo(-1);
    assertThat(Doubles.lastIndexOf(new double[] {2.0, 3.0, 2.0, 3.0}, 3.0, 0, 3)).isEqualTo(1);
    assertThat(Doubles.lastIndexOf(new double[] {3.0, 3.0, 3.0, 3.0}, 3.0, 1, 3)).isEqualTo(2);

    for (double value : NUMBERS) {
      assertWithMessage("%s", value)
          .that(Doubles.lastIndexOf(new double[] {value, 5.0}, value, 0, 1))
          .isEqualTo(0);
    }
    assertThat(Doubles.lastIndexOf(new double[] {NaN, 5.0}, NaN, 0, 2)).isEqualTo(-1);

    assertThrows(IndexOutOfBoundsException.class, () -> Doubles.lastIndexOf(ARRAY234, 2.0, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Doubles.lastIndexOf(ARRAY234, 2.0, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Doubles.lastIndexOf(ARRAY234, 2.0, 2, 1));
  }

  @GwtIncompatible
  public void testMax_noArgs() {
    assertThrows(IllegalArgumentException.class, () -> max());
  }

  public void testMax() {
    assertThat(max(LEAST)).isEqualTo(LEAST);
    assertThat(max(GREATEST)).isEqualTo(GREATEST);
    assertThat(max(8.0, 6.0, 7.0, 5.0, 3.0, 0.0, 9.0)).isEqualTo(9.0);

    assertThat(max(-0.0, 0.0)).isEqualTo(0.0);
    assertThat(max(0.0, -0.0)).isEqualTo(0.0);
    assertThat(max(NUMBERS)).isEqualTo(GREATEST);
    assertThat(Double.isNaN(max(VALUES))).isTrue();
  }

  @GwtIncompatible
  public void testMin_noArgs() {
    assertThrows(IllegalArgumentException.class, () -> min());
  }

  public void testMin() {
    assertThat(min(LEAST)).isEqualTo(LEAST);
    assertThat(min(GREATEST)).isEqualTo(GREATEST);
    assertThat(min(8.0, 6.0, 7.0, 5.0, 3.0, 0.0, 9.0)).isEqualTo(0.0);

    assertThat(min(-0.0, 0.0)).isEqualTo(-0.0);
    assertThat(min(0.0, -0.0)).isEqualTo(-0.0);
    assertThat(min(NUMBERS)).isEqualTo(LEAST);
    assertThat(Double.isNaN(min(VALUES))).isTrue();
  }

  public void testConstrainToRange() {
    assertThat(Doubles.constrainToRange(1.0, 0.0, 5.0)).isEqualTo(1.0);
    assertThat(Doubles.constrainToRange(1.0, 1.0, 5.0)).isEqualTo(1.0);
    assertThat(Doubles.constrainToRange(1.0, 3.0, 5.0)).isEqualTo(3.0);
    assertThat(Doubles.constrainToRange(0.0, -5.0, -1.0)).isEqualTo(-1.0);
    assertThat(Doubles.constrainToRange(5.0, 2.0, 2.0)).isEqualTo(2.0);
    assertThrows(IllegalArgumentException.class, () -> Doubles.constrainToRange(1.0, 3.0, 2.0));
  }

  public void testConcat() {
    assertThat(Doubles.concat()).isEqualTo(EMPTY);
    assertThat(Doubles.concat(EMPTY)).isEqualTo(EMPTY);
    assertThat(Doubles.concat(EMPTY, EMPTY, EMPTY)).isEqualTo(EMPTY);
    assertThat(Doubles.concat(ARRAY1)).isEqualTo(ARRAY1);
    assertThat(Doubles.concat(ARRAY1)).isNotSameInstanceAs(ARRAY1);
    assertThat(Doubles.concat(EMPTY, ARRAY1, EMPTY)).isEqualTo(ARRAY1);
    assertThat(Doubles.concat(ARRAY1, ARRAY1, ARRAY1)).isEqualTo(new double[] {1.0, 1.0, 1.0});
    assertThat(Doubles.concat(ARRAY1, ARRAY234)).isEqualTo(new double[] {1.0, 2.0, 3.0, 4.0});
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

    double[][] arrays = new double[arraysDim1][];
    // it's shared to avoid using too much memory in tests
    double[] sharedArray = new double[arraysDim2];
    Arrays.fill(arrays, sharedArray);

    assertThrows(IllegalArgumentException.class, () -> Doubles.concat(arrays));
  }

  public void testEnsureCapacity() {
    assertThat(Doubles.ensureCapacity(EMPTY, 0, 1)).isSameInstanceAs(EMPTY);
    assertThat(Doubles.ensureCapacity(ARRAY1, 0, 1)).isSameInstanceAs(ARRAY1);
    assertThat(Doubles.ensureCapacity(ARRAY1, 1, 1)).isSameInstanceAs(ARRAY1);
    assertThat(Arrays.equals(new double[] {1.0, 0.0, 0.0}, Doubles.ensureCapacity(ARRAY1, 2, 1)))
        .isTrue();
  }

  public void testEnsureCapacity_fail() {
    assertThrows(IllegalArgumentException.class, () -> Doubles.ensureCapacity(ARRAY1, -1, 1));
    assertThrows(IllegalArgumentException.class, () -> Doubles.ensureCapacity(ARRAY1, 1, -1));
  }

  @GwtIncompatible // Double.toString returns different value in GWT.
  public void testJoin() {
    assertThat(Doubles.join(",", EMPTY)).isEmpty();
    assertThat(Doubles.join(",", ARRAY1)).isEqualTo("1.0");
    assertThat(Doubles.join(",", 1.0, 2.0)).isEqualTo("1.0,2.0");
    assertThat(Doubles.join("", 1.0, 2.0, 3.0)).isEqualTo("1.02.03.0");
  }

  public void testJoinNonTrivialDoubles() {
    assertThat(Doubles.join(",", EMPTY)).isEmpty();
    assertThat(Doubles.join(",", 1.2)).isEqualTo("1.2");
    assertThat(Doubles.join(",", 1.3, 2.4)).isEqualTo("1.3,2.4");
    assertThat(Doubles.join("", 1.4, 2.5, 3.6)).isEqualTo("1.42.53.6");
  }

  public void testLexicographicalComparator() {
    List<double[]> ordered =
        asList(
            new double[] {},
            new double[] {LEAST},
            new double[] {LEAST, LEAST},
            new double[] {LEAST, 1.0},
            new double[] {1.0},
            new double[] {1.0, LEAST},
            new double[] {GREATEST, Double.MAX_VALUE},
            new double[] {GREATEST, GREATEST},
            new double[] {GREATEST, GREATEST, GREATEST});

    Comparator<double[]> comparator = Doubles.lexicographicalComparator();
    testComparator(comparator, ordered);
  }

  public void testReverse() {
    testReverse(new double[] {}, new double[] {});
    testReverse(new double[] {1}, new double[] {1});
    testReverse(new double[] {1, 2}, new double[] {2, 1});
    testReverse(new double[] {3, 1, 1}, new double[] {1, 1, 3});
    testReverse(new double[] {-1, 1, -2, 2}, new double[] {2, -2, 1, -1});
  }

  private static void testReverse(double[] input, double[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Doubles.reverse(input);
    assertThat(input).isEqualTo(expectedOutput);
  }

  private static void testReverse(
      double[] input, int fromIndex, int toIndex, double[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Doubles.reverse(input, fromIndex, toIndex);
    assertThat(input).isEqualTo(expectedOutput);
  }

  public void testReverseIndexed() {
    testReverse(new double[] {}, 0, 0, new double[] {});
    testReverse(new double[] {1}, 0, 1, new double[] {1});
    testReverse(new double[] {1, 2}, 0, 2, new double[] {2, 1});
    testReverse(new double[] {3, 1, 1}, 0, 2, new double[] {1, 3, 1});
    testReverse(new double[] {3, 1, 1}, 0, 1, new double[] {3, 1, 1});
    testReverse(new double[] {-1, 1, -2, 2}, 1, 3, new double[] {-1, -2, 1, 2});
  }

  private static void testRotate(double[] input, int distance, double[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Doubles.rotate(input, distance);
    assertThat(input).isEqualTo(expectedOutput);
  }

  private static void testRotate(
      double[] input, int distance, int fromIndex, int toIndex, double[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Doubles.rotate(input, distance, fromIndex, toIndex);
    assertThat(input).isEqualTo(expectedOutput);
  }

  public void testRotate_emptyArray() {
    double[] empty = {};
    double[] expected = {};
    testRotate(empty, -1, expected);
    testRotate(empty, 0, expected);
    testRotate(empty, 1, expected);
  }

  public void testRotate_singleElementArray() {
    double[] single = {1};
    double[] expected = {1};
    testRotate(single, -2, expected);
    testRotate(single, -1, expected);
    testRotate(single, 0, expected);
    testRotate(single, 1, expected);
    testRotate(single, 2, expected);
  }

  public void testRotate_multiElementArray() {
    testRotate(new double[] {1, 2}, -3, new double[] {2, 1});
    testRotate(new double[] {1, 2}, -1, new double[] {2, 1});
    testRotate(new double[] {1, 2}, -2, new double[] {1, 2});
    testRotate(new double[] {1, 2}, 0, new double[] {1, 2});
    testRotate(new double[] {1, 2}, 1, new double[] {2, 1});
    testRotate(new double[] {1, 2}, 2, new double[] {1, 2});
    testRotate(new double[] {1, 2}, 3, new double[] {2, 1});

    testRotate(new double[] {1, 2, 3}, -5, new double[] {3, 1, 2});
    testRotate(new double[] {1, 2, 3}, -4, new double[] {2, 3, 1});
    testRotate(new double[] {1, 2, 3}, -3, new double[] {1, 2, 3});
    testRotate(new double[] {1, 2, 3}, -2, new double[] {3, 1, 2});
    testRotate(new double[] {1, 2, 3}, -1, new double[] {2, 3, 1});
    testRotate(new double[] {1, 2, 3}, 0, new double[] {1, 2, 3});
    testRotate(new double[] {1, 2, 3}, 1, new double[] {3, 1, 2});
    testRotate(new double[] {1, 2, 3}, 2, new double[] {2, 3, 1});
    testRotate(new double[] {1, 2, 3}, 3, new double[] {1, 2, 3});
    testRotate(new double[] {1, 2, 3}, 4, new double[] {3, 1, 2});
    testRotate(new double[] {1, 2, 3}, 5, new double[] {2, 3, 1});

    testRotate(new double[] {1, 2, 3, 4}, -9, new double[] {2, 3, 4, 1});
    testRotate(new double[] {1, 2, 3, 4}, -5, new double[] {2, 3, 4, 1});
    testRotate(new double[] {1, 2, 3, 4}, -1, new double[] {2, 3, 4, 1});
    testRotate(new double[] {1, 2, 3, 4}, 0, new double[] {1, 2, 3, 4});
    testRotate(new double[] {1, 2, 3, 4}, 1, new double[] {4, 1, 2, 3});
    testRotate(new double[] {1, 2, 3, 4}, 5, new double[] {4, 1, 2, 3});
    testRotate(new double[] {1, 2, 3, 4}, 9, new double[] {4, 1, 2, 3});

    testRotate(new double[] {1, 2, 3, 4, 5}, -6, new double[] {2, 3, 4, 5, 1});
    testRotate(new double[] {1, 2, 3, 4, 5}, -4, new double[] {5, 1, 2, 3, 4});
    testRotate(new double[] {1, 2, 3, 4, 5}, -3, new double[] {4, 5, 1, 2, 3});
    testRotate(new double[] {1, 2, 3, 4, 5}, -1, new double[] {2, 3, 4, 5, 1});
    testRotate(new double[] {1, 2, 3, 4, 5}, 0, new double[] {1, 2, 3, 4, 5});
    testRotate(new double[] {1, 2, 3, 4, 5}, 1, new double[] {5, 1, 2, 3, 4});
    testRotate(new double[] {1, 2, 3, 4, 5}, 3, new double[] {3, 4, 5, 1, 2});
    testRotate(new double[] {1, 2, 3, 4, 5}, 4, new double[] {2, 3, 4, 5, 1});
    testRotate(new double[] {1, 2, 3, 4, 5}, 6, new double[] {5, 1, 2, 3, 4});
  }

  public void testRotate_minValueDistance() {
    testRotate(new double[] {1, 2, 3}, Integer.MIN_VALUE, new double[] {3, 1, 2});
    testRotate(new double[] {0, 1, 2, 3, 4}, Integer.MIN_VALUE, 1, 4, new double[] {0, 3, 1, 2, 4});
  }

  public void testRotateIndexed_emptyRange() {
    double[] empty = {};
    double[] expectedEmpty = {};
    testRotate(empty, 0, 0, 0, expectedEmpty);

    double[] single = {1};
    double[] expectedSingle = {1};
    testRotate(single, 1, 1, 1, expectedSingle);

    double[] array = {0, 1, 2};
    double[] expectedArray = {0, 1, 2};
    testRotate(array, 1, 1, 1, expectedArray);
    testRotate(array, -1, 2, 2, expectedArray);
  }

  public void testRotateIndexed_singleElementRange() {
    double[] single = {1};
    double[] expectedSingle = {1};
    testRotate(single, 0, 0, 1, expectedSingle);
    testRotate(single, 1, 0, 1, expectedSingle);

    double[] array = {0, 1, 2};
    double[] expectedArray = {0, 1, 2};
    testRotate(array, 1, 1, 2, expectedArray);
    testRotate(array, -1, 2, 3, expectedArray);
  }

  public void testRotateIndexed_multiElementRange() {
    // Rotate the central 5 elements, leaving the ends as-is
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, -6, 1, 6, new double[] {0, 2, 3, 4, 5, 1, 6});
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, -1, 1, 6, new double[] {0, 2, 3, 4, 5, 1, 6});
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, 0, 1, 6, new double[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, 5, 1, 6, new double[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, 14, 1, 6, new double[] {0, 2, 3, 4, 5, 1, 6});

    // Rotate the first three elements
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, -2, 0, 3, new double[] {2, 0, 1, 3, 4, 5, 6});
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, -1, 0, 3, new double[] {1, 2, 0, 3, 4, 5, 6});
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, 0, 0, 3, new double[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, 1, 0, 3, new double[] {2, 0, 1, 3, 4, 5, 6});
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, 2, 0, 3, new double[] {1, 2, 0, 3, 4, 5, 6});

    // Rotate the last four elements
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, -6, 3, 7, new double[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, -5, 3, 7, new double[] {0, 1, 2, 4, 5, 6, 3});
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, -4, 3, 7, new double[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, -3, 3, 7, new double[] {0, 1, 2, 6, 3, 4, 5});
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, -2, 3, 7, new double[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, -1, 3, 7, new double[] {0, 1, 2, 4, 5, 6, 3});
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, 0, 3, 7, new double[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, 1, 3, 7, new double[] {0, 1, 2, 6, 3, 4, 5});
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, 2, 3, 7, new double[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new double[] {0, 1, 2, 3, 4, 5, 6}, 3, 3, 7, new double[] {0, 1, 2, 4, 5, 6, 3});
  }

  public void testSortDescending() {
    testSortDescending(new double[] {}, new double[] {});
    testSortDescending(new double[] {1}, new double[] {1});
    testSortDescending(new double[] {1, 2}, new double[] {2, 1});
    testSortDescending(new double[] {1, 3, 1}, new double[] {3, 1, 1});
    testSortDescending(new double[] {-1, 1, -2, 2}, new double[] {2, 1, -1, -2});
    testSortDescending(
        new double[] {-1, 1, Double.NaN, -2, -0.0, 0, 2},
        new double[] {Double.NaN, 2, 1, 0, -0.0, -1, -2});
  }

  private static void testSortDescending(double[] input, double[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Doubles.sortDescending(input);
    for (int i = 0; i < input.length; i++) {
      assertThat(input[i]).isEqualTo(expectedOutput[i]);
    }
  }

  private static void testSortDescending(
      double[] input, int fromIndex, int toIndex, double[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Doubles.sortDescending(input, fromIndex, toIndex);
    for (int i = 0; i < input.length; i++) {
      assertThat(input[i]).isEqualTo(expectedOutput[i]);
    }
  }

  public void testSortDescendingIndexed() {
    testSortDescending(new double[] {}, 0, 0, new double[] {});
    testSortDescending(new double[] {1}, 0, 1, new double[] {1});
    testSortDescending(new double[] {1, 2}, 0, 2, new double[] {2, 1});
    testSortDescending(new double[] {1, 3, 1}, 0, 2, new double[] {3, 1, 1});
    testSortDescending(new double[] {1, 3, 1}, 0, 1, new double[] {1, 3, 1});
    testSortDescending(new double[] {-1, -2, 1, 2}, 1, 3, new double[] {-1, 1, -2, 2});
    testSortDescending(
        new double[] {-1, 1, Double.NaN, -2, 2}, 1, 4, new double[] {-1, Double.NaN, 1, -2, 2});
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testLexicographicalComparatorSerializable() {
    Comparator<double[]> comparator = Doubles.lexicographicalComparator();
    assertThat(reserialize(comparator)).isSameInstanceAs(comparator);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testStringConverterSerialization() {
    reserializeAndAssert(Doubles.stringConverter());
  }

  public void testToArray() {
    // need explicit type parameter to avoid javac warning!?
    List<Double> none = Arrays.asList();
    assertThat(Doubles.toArray(none)).isEqualTo(EMPTY);

    List<Double> one = asList(1.0);
    assertThat(Doubles.toArray(one)).isEqualTo(ARRAY1);

    double[] array = {0.0, 1.0, Math.PI};

    List<Double> three = asList(0.0, 1.0, Math.PI);
    assertThat(Doubles.toArray(three)).isEqualTo(array);

    assertThat(Doubles.toArray(Doubles.asList(array))).isEqualTo(array);
  }

  public void testToArray_threadSafe() {
    for (int delta : new int[] {+1, 0, -1}) {
      for (int i = 0; i < VALUES.length; i++) {
        List<Double> list = Doubles.asList(VALUES).subList(0, i);
        Collection<Double> misleadingSize = misleadingSizeCollection(delta);
        misleadingSize.addAll(list);
        double[] arr = Doubles.toArray(misleadingSize);
        assertThat(arr.length).isEqualTo(i);
        for (int j = 0; j < i; j++) {
          assertThat(arr[j]).isEqualTo(VALUES[j]);
        }
      }
    }
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testToArray_withNull() {
    List<@Nullable Double> list = asList(0.0, 1.0, null);
    assertThrows(NullPointerException.class, () -> Doubles.toArray(list));
  }

  public void testToArray_withConversion() {
    double[] array = {0.0, 1.0, 2.0};

    List<Byte> bytes = asList((byte) 0, (byte) 1, (byte) 2);
    List<Short> shorts = asList((short) 0, (short) 1, (short) 2);
    List<Integer> ints = asList(0, 1, 2);
    List<Float> floats = asList(0.0f, 1.0f, 2.0f);
    List<Long> longs = asList(0L, 1L, 2L);
    List<Double> doubles = asList(0.0, 1.0, 2.0);

    assertThat(Doubles.toArray(bytes)).isEqualTo(array);
    assertThat(Doubles.toArray(shorts)).isEqualTo(array);
    assertThat(Doubles.toArray(ints)).isEqualTo(array);
    assertThat(Doubles.toArray(floats)).isEqualTo(array);
    assertThat(Doubles.toArray(longs)).isEqualTo(array);
    assertThat(Doubles.toArray(doubles)).isEqualTo(array);
  }

  @J2ktIncompatible // b/239034072: Kotlin varargs copy parameter arrays.
  public void testAsList_isAView() {
    double[] array = {0.0, 1.0};
    List<Double> list = Doubles.asList(array);
    list.set(0, 2.0);
    assertThat(array).isEqualTo(new double[] {2.0, 1.0});
    array[1] = 3.0;
    assertThat(list).containsExactly(2.0, 3.0).inOrder();
  }

  public void testAsList_toArray_roundTrip() {
    double[] array = {0.0, 1.0, 2.0};
    List<Double> list = Doubles.asList(array);
    double[] newArray = Doubles.toArray(list);

    // Make sure it returned a copy
    list.set(0, 4.0);
    assertThat(newArray).isEqualTo(new double[] {0.0, 1.0, 2.0});
    newArray[1] = 5.0;
    assertThat((double) list.get(1)).isEqualTo(1.0);
  }

  // This test stems from a real bug found by andrewk
  public void testAsList_subList_toArray_roundTrip() {
    double[] array = {0.0, 1.0, 2.0, 3.0};
    List<Double> list = Doubles.asList(array);
    assertThat(Doubles.toArray(list.subList(1, 3))).isEqualTo(new double[] {1.0, 2.0});
    assertThat(Doubles.toArray(list.subList(2, 2))).isEmpty();
  }

  // `primitives` can't depend on `collect`, so this is what the prod code has to return.
  @SuppressWarnings("EmptyList")
  public void testAsListEmpty() {
    assertThat(Doubles.asList(EMPTY)).isSameInstanceAs(emptyList());
  }

  /**
   * A reference implementation for {@code tryParse} that just catches the exception from {@link
   * Double#valueOf}.
   */
  private static @Nullable Double referenceTryParse(String input) {
    if (input.trim().length() < input.length()) {
      return null;
    }
    try {
      return Double.valueOf(input);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  @GwtIncompatible // Doubles.tryParse
  private static void checkTryParse(String input) {
    Double expected = referenceTryParse(input);
    assertThat(Doubles.tryParse(input)).isEqualTo(expected);
    if (expected != null && !Doubles.FLOATING_POINT_PATTERN.matcher(input).matches()) {
      // TODO(cpovirk): Use SourceCodeEscapers if it is added to Guava.
      StringBuilder escapedInput = new StringBuilder();
      for (char c : input.toCharArray()) {
        if (c >= 0x20 && c <= 0x7E) {
          escapedInput.append(c);
        } else {
          escapedInput.append(String.format("\\u%04x", (int) c));
        }
      }
      fail("FLOATING_POINT_PATTERN should have matched valid input <" + escapedInput + ">");
    }
  }

  @GwtIncompatible // Doubles.tryParse
  private static void checkTryParse(double expected, String input) {
    assertThat(Doubles.tryParse(input)).isEqualTo(Double.valueOf(expected));
    assertThat(input)
        .matches(
            Pattern.compile(
                Doubles.FLOATING_POINT_PATTERN.pattern(), Doubles.FLOATING_POINT_PATTERN.flags()));
  }

  @GwtIncompatible // Doubles.tryParse
  public void testTryParseHex() {
    for (String signChar : ImmutableList.of("", "+", "-")) {
      for (String hexPrefix : ImmutableList.of("0x", "0X")) {
        for (String iPart : ImmutableList.of("", "0", "1", "F", "f", "c4", "CE")) {
          for (String fPart : ImmutableList.of("", ".", ".F", ".52", ".a")) {
            for (String expMarker : ImmutableList.of("p", "P")) {
              for (String exponent : ImmutableList.of("0", "-5", "+20", "52")) {
                for (String typePart : ImmutableList.of("", "D", "F", "d", "f")) {
                  checkTryParse(
                      signChar + hexPrefix + iPart + fPart + expMarker + exponent + typePart);
                }
              }
            }
          }
        }
      }
    }
  }

  @AndroidIncompatible // takes ~30s
  @GwtIncompatible // Doubles.tryParse
  public void testTryParseAllCodePoints() {
    // Exercise non-ASCII digit test cases and the like.
    char[] tmp = new char[2];
    for (int i = Character.MIN_CODE_POINT; i < Character.MAX_CODE_POINT; i++) {
      Character.toChars(i, tmp, 0);
      checkTryParse(String.copyValueOf(tmp, 0, Character.charCount(i)));
    }
  }

  @GwtIncompatible // Doubles.tryParse
  public void testTryParseOfToStringIsOriginal() {
    for (double d : NUMBERS) {
      checkTryParse(d, Double.toString(d));
    }
  }

  @J2ktIncompatible // hexadecimal doubles
  @GwtIncompatible // Doubles.tryParse
  public void testTryParseOfToHexStringIsOriginal() {
    for (double d : NUMBERS) {
      checkTryParse(d, Double.toHexString(d));
    }
  }

  @GwtIncompatible // Doubles.tryParse
  public void testTryParseNaN() {
    checkTryParse("NaN");
    checkTryParse("+NaN");
    checkTryParse("-NaN");
  }

  @GwtIncompatible // Doubles.tryParse
  public void testTryParseInfinity() {
    checkTryParse(Double.POSITIVE_INFINITY, "Infinity");
    checkTryParse(Double.POSITIVE_INFINITY, "+Infinity");
    checkTryParse(Double.NEGATIVE_INFINITY, "-Infinity");
  }

  private static final String[] BAD_TRY_PARSE_INPUTS = {
    "",
    "+-",
    "+-0",
    " 5",
    "32 ",
    " 55 ",
    "infinity",
    "POSITIVE_INFINITY",
    "0x9A",
    "0x9A.bE-5",
    ".",
    ".e5",
    "NaNd",
    "InfinityF"
  };

  @GwtIncompatible // Doubles.tryParse
  public void testTryParseFailures() {
    for (String badInput : BAD_TRY_PARSE_INPUTS) {
      assertThat(badInput)
          .doesNotMatch(
              Pattern.compile(
                  Doubles.FLOATING_POINT_PATTERN.pattern(),
                  Doubles.FLOATING_POINT_PATTERN.flags()));
      assertThat(Doubles.tryParse(badInput)).isEqualTo(referenceTryParse(badInput));
      assertThat(Doubles.tryParse(badInput)).isNull();
    }
  }

  @J2ktIncompatible
  @GwtIncompatible // NullPointerTester
  public void testNulls() {
    new NullPointerTester().testAllPublicStaticMethods(Doubles.class);
  }

  public void testStringConverter_convert() {
    Converter<String, Double> converter = Doubles.stringConverter();
    assertThat(converter.convert("1.0")).isEqualTo(1.0);
    assertThat(converter.convert("0.0")).isEqualTo(0.0);
    assertThat(converter.convert("-1.0")).isEqualTo(-1.0);
    assertThat(converter.convert("1")).isEqualTo(1.0);
    assertThat(converter.convert("0")).isEqualTo(0.0);
    assertThat(converter.convert("-1")).isEqualTo(-1.0);
    assertThat(converter.convert("1e6")).isEqualTo(1e6);
    assertThat(converter.convert("1e-6")).isEqualTo(1e-6);
  }

  public void testStringConverter_convertError() {
    assertThrows(
        NumberFormatException.class, () -> Doubles.stringConverter().convert("notanumber"));
  }

  public void testStringConverter_nullConversions() {
    assertThat(Doubles.stringConverter().convert(null)).isNull();
    assertThat(Doubles.stringConverter().reverse().convert(null)).isNull();
  }

  @GwtIncompatible // Double.toString returns different value in GWT.
  public void testStringConverter_reverse() {
    Converter<String, Double> converter = Doubles.stringConverter();
    assertThat(converter.reverse().convert(1.0)).isEqualTo("1.0");
    assertThat(converter.reverse().convert(0.0)).isEqualTo("0.0");
    assertThat(converter.reverse().convert(-1.0)).isEqualTo("-1.0");
    assertThat(converter.reverse().convert(1e6)).isEqualTo("1000000.0");
    assertThat(converter.reverse().convert(1e-6)).isEqualTo("1.0E-6");
  }

  @J2ktIncompatible
  @GwtIncompatible // NullPointerTester
  public void testStringConverter_nullPointerTester() {
    NullPointerTester tester = new NullPointerTester();
    tester.testAllPublicInstanceMethods(Doubles.stringConverter());
  }

  @GwtIncompatible
  public void testTryParse_withNullNoGwt() {
    assertThat(Doubles.tryParse("null")).isNull();
    assertThrows(NullPointerException.class, () -> Doubles.tryParse(null));
  }

  private static double[] steppedDoubleArray(int length) {
    double[] array = new double[length];
    for (int i = 0; i < array.length; i++) {
      array[i] = i * 31.0;
    }
    return array;
  }

  private static double[] filledDoubleArray(int length, double value) {
    double[] array = new double[length];
    Arrays.fill(array, value);
    return array;
  }

  private static double[] repeatingDoublePattern(double[] pattern, int length) {
    double[] result = new double[length];
    for (int i = 0; i < length; i++) {
      result[i] = pattern[i % pattern.length];
    }
    return result;
  }

  private static int naiveIndexOf(double[] array, double[] target, int fromIndex, int toIndex) {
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
