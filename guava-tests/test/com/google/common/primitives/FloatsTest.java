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
import static com.google.common.primitives.Floats.max;
import static com.google.common.primitives.Floats.min;
import static com.google.common.testing.SerializableTester.reserialize;
import static com.google.common.testing.SerializableTester.reserializeAndAssert;
import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;
import static java.lang.Float.NaN;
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
import junit.framework.TestCase;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Unit test for {@link Floats}.
 *
 * @author Kevin Bourrillion
 */
@NullMarked
@GwtCompatible
public class FloatsTest extends TestCase {
  private static final float[] EMPTY = {};
  private static final float[] ARRAY1 = {1.0f};
  private static final float[] ARRAY234 = {2.0f, 3.0f, 4.0f};

  private static final float LEAST = Float.NEGATIVE_INFINITY;
  private static final float GREATEST = Float.POSITIVE_INFINITY;

  private static final float[] NUMBERS = {
    LEAST,
    -Float.MAX_VALUE,
    -1f,
    -0f,
    0f,
    1f,
    Float.MAX_VALUE,
    GREATEST,
    Float.MIN_NORMAL,
    -Float.MIN_NORMAL,
    Floats.MIN_POSITIVE_VALUE,
    -Floats.MIN_POSITIVE_VALUE,
    Integer.MIN_VALUE,
    Integer.MAX_VALUE,
    Long.MIN_VALUE,
    Long.MAX_VALUE
  };

  private static final float[] VALUES = Floats.concat(NUMBERS, new float[] {NaN});

  @GwtIncompatible
  // We want to test that we've defined the constant with the correct value.
  @SuppressWarnings("TruthConstantAsserts")
  public void testMinPositive() {
    assertThat(Floats.MIN_POSITIVE_VALUE).isEqualTo(Math.nextUp(0.0f));
  }

  // We need to test that our method behaves like the JDK method.
  @SuppressWarnings("InlineMeInliner")
  public void testHashCode() {
    for (float value : VALUES) {
      assertThat(Floats.hashCode(value)).isEqualTo(Float.hashCode(value));
    }
  }

  @SuppressWarnings("InlineMeInliner") // We need to test our method.
  public void testIsFinite() {
    for (float value : NUMBERS) {
      assertThat(Floats.isFinite(value)).isEqualTo(Float.isFinite(value));
    }
  }

  // We need to test that our method behaves like the JDK method.
  @SuppressWarnings("InlineMeInliner")
  public void testCompare() {
    for (float x : VALUES) {
      for (float y : VALUES) {
        // note: spec requires only that the sign is the same
        assertWithMessage("%s, %s", x, y).that(Floats.compare(x, y)).isEqualTo(Float.compare(x, y));
      }
    }
  }

  public void testContains() {
    assertThat(Floats.contains(EMPTY, 1.0f)).isFalse();
    assertThat(Floats.contains(ARRAY1, 2.0f)).isFalse();
    assertThat(Floats.contains(ARRAY234, 1.0f)).isFalse();
    assertThat(Floats.contains(new float[] {-1.0f}, -1.0f)).isTrue();
    assertThat(Floats.contains(ARRAY234, 2.0f)).isTrue();
    assertThat(Floats.contains(ARRAY234, 3.0f)).isTrue();
    assertThat(Floats.contains(ARRAY234, 4.0f)).isTrue();

    for (float value : NUMBERS) {
      assertWithMessage("%s", value).that(Floats.contains(new float[] {5f, value}, value)).isTrue();
    }
    assertThat(Floats.contains(new float[] {5f, NaN}, NaN)).isFalse();
  }

  public void testIndexOf() {
    assertThat(Floats.indexOf(EMPTY, 1.0f)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY1, 2.0f)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY234, 1.0f)).isEqualTo(-1);
    assertThat(Floats.indexOf(new float[] {-1.0f}, -1.0f)).isEqualTo(0);
    assertThat(Floats.indexOf(ARRAY234, 2.0f)).isEqualTo(0);
    assertThat(Floats.indexOf(ARRAY234, 3.0f)).isEqualTo(1);
    assertThat(Floats.indexOf(ARRAY234, 4.0f)).isEqualTo(2);
    assertThat(Floats.indexOf(new float[] {2.0f, 3.0f, 2.0f, 3.0f}, 3.0f)).isEqualTo(1);

    for (float value : NUMBERS) {
      assertWithMessage("%s", value)
          .that(Floats.indexOf(new float[] {5f, value}, value))
          .isEqualTo(1);
    }
    assertThat(Floats.indexOf(new float[] {5f, NaN}, NaN)).isEqualTo(-1);
  }

  public void testIndexOfIndexed() {
    assertThat(Floats.indexOf(EMPTY, 1.0f, 0, 0)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY1, 2.0f, 0, 1)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY234, 1.0f, 0, 3)).isEqualTo(-1);
    assertThat(Floats.indexOf(new float[] {-1.0f}, -1.0f, 0, 1)).isEqualTo(0);
    assertThat(Floats.indexOf(ARRAY234, 2.0f, 0, 3)).isEqualTo(0);
    assertThat(Floats.indexOf(ARRAY234, 2.0f, 0, 0)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY234, 2.0f, 1, 3)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY234, 3.0f, 1, 2)).isEqualTo(1);
    assertThat(Floats.indexOf(ARRAY234, 3.0f, 0, 1)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY234, 4.0f, 2, 3)).isEqualTo(2);
    assertThat(Floats.indexOf(ARRAY234, 4.0f, 0, 2)).isEqualTo(-1);
    assertThat(Floats.indexOf(new float[] {2.0f, 3.0f, 2.0f, 3.0f}, 3.0f, 2, 4)).isEqualTo(3);
    assertThat(Floats.indexOf(new float[] {3.0f, 3.0f, 3.0f, 3.0f}, 3.0f, 1, 3)).isEqualTo(1);

    for (float value : NUMBERS) {
      assertWithMessage("%s", value)
          .that(Floats.indexOf(new float[] {5f, value}, value, 1, 2))
          .isEqualTo(1);
    }
    assertThat(Floats.indexOf(new float[] {5f, NaN}, NaN, 0, 2)).isEqualTo(-1);

    assertThrows(IndexOutOfBoundsException.class, () -> Floats.indexOf(ARRAY234, 2.0f, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Floats.indexOf(ARRAY234, 2.0f, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Floats.indexOf(ARRAY234, 2.0f, 2, 1));
  }

  public void testIndexOf_arrayTarget() {
    assertThat(Floats.indexOf(EMPTY, EMPTY)).isEqualTo(0);
    assertThat(Floats.indexOf(ARRAY234, EMPTY)).isEqualTo(0);
    assertThat(Floats.indexOf(EMPTY, ARRAY234)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY234, ARRAY1)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY1, ARRAY234)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY1, ARRAY1)).isEqualTo(0);
    assertThat(Floats.indexOf(ARRAY234, ARRAY234)).isEqualTo(0);
    assertThat(Floats.indexOf(ARRAY234, new float[] {2.0f, 3.0f})).isEqualTo(0);
    assertThat(Floats.indexOf(ARRAY234, new float[] {3.0f, 4.0f})).isEqualTo(1);
    assertThat(Floats.indexOf(ARRAY234, new float[] {3.0f})).isEqualTo(1);
    assertThat(Floats.indexOf(ARRAY234, new float[] {4.0f})).isEqualTo(2);
    assertThat(Floats.indexOf(new float[] {2.0f, 3.0f, 3.0f, 3.0f, 3.0f}, new float[] {3.0f}))
        .isEqualTo(1);
    assertThat(
            Floats.indexOf(
                new float[] {2.0f, 3.0f, 2.0f, 3.0f, 4.0f, 2.0f, 3.0f},
                new float[] {2.0f, 3.0f, 4.0f}))
        .isEqualTo(2);
    assertThat(
            Floats.indexOf(
                new float[] {2.0f, 2.0f, 3.0f, 4.0f, 2.0f, 3.0f, 4.0f},
                new float[] {2.0f, 3.0f, 4.0f}))
        .isEqualTo(1);
    assertThat(Floats.indexOf(new float[] {4.0f, 3.0f, 2.0f}, new float[] {2.0f, 3.0f, 4.0f}))
        .isEqualTo(-1);

    for (float value : NUMBERS) {
      assertWithMessage("%s", value)
          .that(Floats.indexOf(new float[] {5f, value, value, 5f}, new float[] {value, value}))
          .isEqualTo(1);
    }
    assertThat(Floats.indexOf(new float[] {5f, NaN, NaN, 5f}, new float[] {NaN, NaN}))
        .isEqualTo(-1);
  }

  public void testIndexOf_arrayTargetIndexed() {
    assertThat(Floats.indexOf(EMPTY, EMPTY, 0, 0)).isEqualTo(0);
    assertThat(Floats.indexOf(ARRAY234, EMPTY, 0, 3)).isEqualTo(0);
    assertThat(Floats.indexOf(ARRAY234, EMPTY, 1, 3)).isEqualTo(1);
    assertThat(Floats.indexOf(ARRAY234, EMPTY, 2, 2)).isEqualTo(2);
    assertThat(Floats.indexOf(ARRAY234, EMPTY, 3, 3)).isEqualTo(3);
    assertThat(Floats.indexOf(EMPTY, ARRAY234, 0, 0)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY234, ARRAY1, 0, 3)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY1, ARRAY234, 0, 1)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY1, ARRAY1, 0, 1)).isEqualTo(0);
    assertThat(Floats.indexOf(ARRAY1, ARRAY1, 0, 0)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY1, ARRAY1, 1, 1)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY234, ARRAY234, 0, 3)).isEqualTo(0);
    assertThat(Floats.indexOf(ARRAY234, ARRAY234, 0, 2)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY234, ARRAY234, 1, 3)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY234, new float[] {2.0f, 3.0f}, 0, 3)).isEqualTo(0);
    assertThat(Floats.indexOf(ARRAY234, new float[] {2.0f, 3.0f}, 0, 2)).isEqualTo(0);
    assertThat(Floats.indexOf(ARRAY234, new float[] {2.0f, 3.0f}, 0, 1)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY234, new float[] {2.0f, 3.0f}, 1, 3)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY234, new float[] {3.0f, 4.0f}, 0, 3)).isEqualTo(1);
    assertThat(Floats.indexOf(ARRAY234, new float[] {3.0f, 4.0f}, 1, 3)).isEqualTo(1);
    assertThat(Floats.indexOf(ARRAY234, new float[] {3.0f, 4.0f}, 1, 2)).isEqualTo(-1);
    assertThat(Floats.indexOf(ARRAY234, new float[] {3.0f}, 1, 2)).isEqualTo(1);
    assertThat(Floats.indexOf(ARRAY234, new float[] {4.0f}, 2, 3)).isEqualTo(2);
    assertThat(Floats.indexOf(new float[] {2.0f, 3.0f, 3.0f, 3.0f, 3.0f}, new float[] {3.0f}, 2, 5))
        .isEqualTo(2);
    assertThat(
            Floats.indexOf(
                new float[] {2.0f, 3.0f, 2.0f, 3.0f, 4.0f, 2.0f, 3.0f},
                new float[] {2.0f, 3.0f, 4.0f},
                0,
                7))
        .isEqualTo(2);
    assertThat(
            Floats.indexOf(
                new float[] {2.0f, 3.0f, 2.0f, 3.0f, 4.0f, 2.0f, 3.0f},
                new float[] {2.0f, 3.0f, 4.0f},
                2,
                5))
        .isEqualTo(2);
    assertThat(
            Floats.indexOf(
                new float[] {2.0f, 3.0f, 2.0f, 3.0f, 4.0f, 2.0f, 3.0f},
                new float[] {2.0f, 3.0f, 4.0f},
                2,
                4))
        .isEqualTo(-1);
    assertThat(
            Floats.indexOf(
                new float[] {2.0f, 2.0f, 3.0f, 4.0f, 2.0f, 3.0f, 4.0f},
                new float[] {2.0f, 3.0f, 4.0f},
                2,
                7))
        .isEqualTo(4);
    assertThat(Floats.indexOf(new float[] {4.0f, 3.0f, 2.0f}, new float[] {2.0f, 3.0f, 4.0f}, 0, 3))
        .isEqualTo(-1);

    for (float value : NUMBERS) {
      assertWithMessage("%s", value)
          .that(
              Floats.indexOf(new float[] {5f, value, value, 5f}, new float[] {value, value}, 1, 3))
          .isEqualTo(1);
    }
    assertThat(Floats.indexOf(new float[] {5f, NaN, NaN, 5f}, new float[] {NaN, NaN}, 0, 4))
        .isEqualTo(-1);

    assertThrows(IndexOutOfBoundsException.class, () -> Floats.indexOf(ARRAY234, ARRAY1, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Floats.indexOf(ARRAY234, ARRAY1, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Floats.indexOf(ARRAY234, ARRAY1, 2, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Floats.indexOf(ARRAY234, EMPTY, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Floats.indexOf(ARRAY234, EMPTY, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Floats.indexOf(ARRAY234, EMPTY, 2, 1));
  }

  public void testIndexOf_arrayTarget_emptyTargetReturnsFromIndex() {
    float[] array = {2.0f, 3.0f, 4.0f, 5.0f, 6.0f};
    assertThat(Floats.indexOf(array, EMPTY)).isEqualTo(0);
    assertThat(Floats.indexOf(array, EMPTY, 2, 5)).isEqualTo(2);
    assertThat(Floats.indexOf(array, EMPTY, 2, 2)).isEqualTo(2);
    assertThat(Floats.indexOf(array, EMPTY, 5, 5)).isEqualTo(5);
  }

  public void testIndexOf_arrayTarget_shorterRangeThanTargetReturnsMinusOne() {
    float[] target = filledFloatArray(300, 7.0f);
    float[] array = filledFloatArray(350, 7.0f);
    assertThat(Floats.indexOf(array, target, 1, 300)).isEqualTo(-1);
    assertThat(Floats.indexOf(array, target, 0, 299)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_singleElementTargetMatchesInSubrange() {
    float[] array = {9.0f, 1.0f, 2.0f, 9.0f, 3.0f};
    assertThat(Floats.indexOf(array, new float[] {9.0f})).isEqualTo(0);
    assertThat(Floats.indexOf(array, new float[] {9.0f}, 1, 4)).isEqualTo(3);
    assertThat(Floats.indexOf(array, new float[] {9.0f}, 1, 3)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_subrangeExcludesBoundaryMatches() {
    float[] array = {1.0f, 2.0f, 3.0f, 4.0f, 5.0f, 1.0f, 2.0f, 3.0f};
    float[] target = {2.0f, 3.0f, 4.0f, 5.0f};
    assertThat(Floats.indexOf(array, target, 2, 8)).isEqualTo(-1);
    assertThat(Floats.indexOf(array, target, 1, 4)).isEqualTo(-1);
    assertThat(Floats.indexOf(array, target, 1, 5)).isEqualTo(1);
  }

  public void testIndexOf_arrayTarget_selfAliasMatchesAtZeroAndMissesWhenShifted() {
    float[] array = steppedFloatArray(300);
    assertThat(Floats.indexOf(array, array)).isEqualTo(0);
    assertThat(Floats.indexOf(array, array, 0, array.length)).isEqualTo(0);
    assertThat(Floats.indexOf(array, array, 1, array.length)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_equalLengthSingleElementMismatchReturnsMinusOne() {
    float[] array = steppedFloatArray(300);

    float[] diffStart = Arrays.copyOf(array, array.length);
    diffStart[0] += 1.0f;
    assertThat(Floats.indexOf(array, diffStart)).isEqualTo(-1);

    float[] diffMid = Arrays.copyOf(array, array.length);
    diffMid[150] += 1.0f;
    assertThat(Floats.indexOf(array, diffMid)).isEqualTo(-1);

    float[] diffEnd = Arrays.copyOf(array, array.length);
    diffEnd[299] += 1.0f;
    assertThat(Floats.indexOf(array, diffEnd)).isEqualTo(-1);
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_arrayTarget_nullArrayThrowsNullPointerException() {
    assertThrows(NullPointerException.class, () -> Floats.indexOf((float[]) null, EMPTY));
    assertThrows(NullPointerException.class, () -> Floats.indexOf((float[]) null, EMPTY, 0, 0));
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_arrayTarget_nullTargetThrowsNullPointerException() {
    assertThrows(NullPointerException.class, () -> Floats.indexOf(EMPTY, (float[]) null));
    assertThrows(NullPointerException.class, () -> Floats.indexOf(EMPTY, (float[]) null, 0, 0));
  }

  public void testIndexOf_arrayTarget_twoWayAllConstantNeedle() {
    float[] target = filledFloatArray(300, 0.0f);
    float[] array = filledFloatArray(1500, 0.0f);
    for (int p = 250; p <= 1000; p += 250) {
      array[p] = 1.0f;
    }
    assertThat(Floats.indexOf(array, target, 0, 1300)).isEqualTo(-1);
    assertThat(Floats.indexOf(array, target)).isEqualTo(1001);
  }

  public void testIndexOf_arrayTarget_twoWayDescendingHeadSplit() {
    float[] target = filledFloatArray(300, -Float.MAX_VALUE);
    target[0] = Float.MAX_VALUE; // c == 1, p == 1, non-periodic

    float[] array = filledFloatArray(1500, -Float.MAX_VALUE);
    for (int p = 300; p <= 1350; p += 150) {
      array[p] = Float.MAX_VALUE;
    }
    assertThat(Floats.indexOf(array, target)).isEqualTo(-1);

    Arrays.fill(array, 1050, array.length, -Float.MAX_VALUE);
    System.arraycopy(target, 0, array, 1100, target.length);
    assertThat(Floats.indexOf(array, target)).isEqualTo(1100);
  }

  public void testIndexOf_arrayTarget_twoWayAscendingTailRejectsLastElementMismatch() {
    float[] target = filledFloatArray(300, -1.0f);
    target[target.length - 1] = Float.MAX_VALUE; // c == m - 1, guards i < m right-half bound

    float[] array = filledFloatArray(1000, -1.0f);
    assertThat(Floats.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 700, target.length);
    assertThat(Floats.indexOf(array, target, 0, 999)).isEqualTo(-1);
    assertThat(Floats.indexOf(array, target)).isEqualTo(700);
  }

  public void testIndexOf_arrayTarget_twoWayMidpointSplitWithInteriorMismatches() {
    float[] target = filledFloatArray(300, 0.0f);
    target[14] = -10.0f;
    target[149] = -10.0f;
    target[285] = -1.0f; // c == 150 (m / 2), p == 136, non-periodic

    float[] array = filledFloatArray(1500, 0.0f);
    // Left-half interior mismatch at index 75 with matching right half [150, 300).
    array[14] = -10.0f;
    array[75] = 5.0f;
    array[149] = -10.0f;
    array[285] = -1.0f;
    // Right-half interior mismatch at offset 284 before expected target[285] = -1.0f.
    array[414] = -10.0f;
    array[549] = -10.0f;
    array[684] = 5.0f;
    assertThat(Floats.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 1100, target.length);
    assertThat(Floats.indexOf(array, target)).isEqualTo(1100);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicMemoryEqualsCriticalSplit() {
    float[] target = filledFloatArray(299, 0.0f);
    target[149] = 1.0f; // c == 149, p == 150, periodic == true, memory == 149 == c

    float[] array = filledFloatArray(450, 0.0f);
    array[0] = 2.0f; // Left-half mismatch at j = 0 -> j = 150, memory = 149 == c
    array[149] = 1.0f;
    array[299] = 1.0f;
    assertThat(Floats.indexOf(array, target, 0, 448)).isEqualTo(-1);
    assertThat(Floats.indexOf(array, target)).isEqualTo(150);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicMemoryGreaterThanCriticalSplit() {
    float[] pattern = {1.0f, 2.0f, 3.0f};
    float[] target = repeatingFloatPattern(pattern, 302); // c == 2, p == 3, memory == 299 > c
    float[] array = repeatingFloatPattern(pattern, 400);
    array[1] = 9.0f;
    array[67] = 9.0f;

    assertThat(Floats.indexOf(array, target, 0, 69 + target.length - 1)).isEqualTo(-1);
    assertThat(Floats.indexOf(array, target)).isEqualTo(69);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicRightHalfMismatchResetsMemory() {
    float[] pattern = {1.0f, 2.0f, 3.0f};
    float[] target = repeatingFloatPattern(pattern, 302); // c == 2, p == 3, memory == 299
    float[] array = new float[1002];
    for (int i = 0; i < 368; i++) {
      array[i] = pattern[i % 3];
    }
    array[1] = 9.0f;
    array[67] = 9.0f;
    // j = 69 (memory = 299) matches array[368] = 3.0f, then fails right half at array[369] = 9.0f
    // -> shifts to j = 368 and resets memory = 0. Without reset, j = 368 would skip [368, 370).
    array[368] = 3.0f;
    array[369] = 9.0f;
    System.arraycopy(target, 2, array, 370, target.length - 2);

    assertThat(Floats.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 700, target.length);
    assertThat(Floats.indexOf(array, target)).isEqualTo(700);
  }

  public void testIndexOf_arrayTarget_twoWayNonPeriodicLeftHalfMismatchFullShift() {
    float[] target = filledFloatArray(300, 0.0f);
    target[50] = 1.0f;
    target[100] = 1.0f;
    target[101] = 1.0f; // c == 102, p == 1, periodic == false, twShift == 199

    float[] array = filledFloatArray(700, 0.0f);
    array[100] = 1.0f;
    array[101] = 1.0f;
    array[299] = 1.0f;
    array[300] = 1.0f;
    System.arraycopy(target, 0, array, 398, target.length);

    assertThat(Floats.indexOf(array, target, 0, 697)).isEqualTo(-1);
    assertThat(Floats.indexOf(array, target)).isEqualTo(398);
  }

  public void testIndexOf_arrayTarget_negativeAndPositiveZeroCrossMatch() {
    assertThat(
            Floats.indexOf(
                new float[] {0.0f, 1.0f, +0.0f, -0.0f}, new float[] {1.0f, +0.0f, -0.0f}))
        .isEqualTo(1);
    assertThat(
            Floats.indexOf(
                new float[] {-0.0f, 1.0f, -0.0f, +0.0f}, new float[] {1.0f, -0.0f, +0.0f}))
        .isEqualTo(1);
    assertThat(
            Floats.indexOf(
                new float[] {-0.0f, +0.0f, -0.0f, +0.0f, -0.0f},
                new float[] {+0.0f, -0.0f, +0.0f, -0.0f}))
        .isEqualTo(0);
    assertThat(
            Floats.indexOf(
                new float[] {-0.0f, +0.0f, -0.0f, +0.0f, -0.0f},
                new float[] {+0.0f, -0.0f, +0.0f, -0.0f},
                1,
                5))
        .isEqualTo(1);

    float[] target = repeatingFloatPattern(new float[] {+0.0f, -0.0f, 1.0f}, 302);
    float[] array = repeatingFloatPattern(new float[] {-0.0f, +0.0f, 1.0f}, 400);
    array[1] = 9.0f;
    array[67] = 9.0f;
    assertThat(Floats.indexOf(array, target)).isEqualTo(69);
  }

  public void testIndexOf_arrayTarget_signedZeroInPeriodicTargetMatchesPositiveZeros() {
    // Guards against replacing compareNonNaN with Float.compare, which orders -0.0f < +0.0f and
    // causes Two-Way to skip past index 1.
    assertThat(
            Floats.indexOf(
                new float[] {9.0f, +0.0f, +0.0f, +0.0f}, new float[] {+0.0f, -0.0f, +0.0f}))
        .isEqualTo(1);
  }

  public void testIndexOf_arrayTarget_nanInTargetAlwaysReturnsMinusOne() {
    float otherNan = Float.intBitsToFloat(0x7fc00001);
    assertThat(Floats.indexOf(new float[] {1.0f, NaN, 2.0f}, new float[] {NaN})).isEqualTo(-1);
    assertThat(Floats.indexOf(new float[] {1.0f, NaN, 2.0f, 3.0f}, new float[] {NaN, 2.0f, 3.0f}))
        .isEqualTo(-1);
    assertThat(Floats.indexOf(new float[] {1.0f, NaN, 2.0f}, new float[] {1.0f, NaN, 2.0f}))
        .isEqualTo(-1);
    assertThat(Floats.indexOf(new float[] {1.0f, 2.0f, NaN}, new float[] {1.0f, 2.0f, NaN}))
        .isEqualTo(-1);
    assertThat(Floats.indexOf(new float[] {1.0f, otherNan, 2.0f}, new float[] {1.0f, NaN, 2.0f}))
        .isEqualTo(-1);

    float[] longWithNan = filledFloatArray(300, 1.0f);
    longWithNan[150] = NaN;
    assertThat(Floats.indexOf(longWithNan, longWithNan)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_nanInTargetDoesNotFalseMatchNonNanArray() {
    // Without upfront NaN rejection, NaN non-transitivity can miscompute a periodic Two-Way
    // factorization and skip the left-half check on a non-NaN haystack.
    assertThat(Floats.indexOf(new float[] {9.0f, 9.0f, 1.0f, 1.0f}, new float[] {2.0f, NaN, 1.0f}))
        .isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_nanInHaystackDoesNotPreventLaterMatch() {
    float[] pattern = {0.0f, 0.0f, 1.0f};
    float[] target = repeatingFloatPattern(pattern, 302); // c == 2, p == 3, memory == 299
    float[] array = new float[1050];
    for (int i = 0; i < 368; i++) {
      array[i] = pattern[i % 3];
    }
    array[1] = 9.0f;
    array[67] = NaN; // Exercises NaN in right half (j = 0) and left-half rangeEquals (j = 66).
    array[368] = 1.0f;
    array[369] = NaN; // Exercises NaN in memorized right half (j = 69), resetting memory = 0.
    System.arraycopy(target, 2, array, 370, target.length - 2);

    assertThat(Floats.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 700, target.length);
    assertThat(Floats.indexOf(array, target)).isEqualTo(700);
  }

  public void testIndexOf_arrayTarget_infinitiesSubnormalsAndMaxValueTwoWay() {
    float[] extremes = {
      Float.NEGATIVE_INFINITY,
      -Float.MAX_VALUE,
      -Float.MIN_NORMAL,
      -Floats.MIN_POSITIVE_VALUE,
      Floats.MIN_POSITIVE_VALUE,
      Float.MIN_NORMAL,
      Float.MAX_VALUE,
      Float.POSITIVE_INFINITY,
    };
    float[] target = {
      Float.NEGATIVE_INFINITY,
      Float.POSITIVE_INFINITY,
      Float.MAX_VALUE,
      -Float.MAX_VALUE,
      Float.MIN_NORMAL,
      -Float.MIN_NORMAL,
      Floats.MIN_POSITIVE_VALUE,
      -Floats.MIN_POSITIVE_VALUE,
    };
    float[] array = new float[400];
    for (int i = 0; i < array.length; i++) {
      array[i] = extremes[i % extremes.length];
    }
    assertThat(Floats.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 250, target.length);
    assertThat(Floats.indexOf(array, target)).isEqualTo(250);
  }

  public void testIndexOf_arrayTarget_randomizedDifferential() {
    Random rng = new Random(0x1234_5678L);
    float[][] alphabets = {
      {0.0f, 1.0f}, {0.0f, 1.0f, 2.0f}, {-0.0f, 0.0f, 1.0f, NaN}, VALUES,
    };
    int[] haystackLengths = {0, 1, 2, 3, 15, 64, 65, 255, 256, 400};
    int[] needleLengths = {0, 1, 2, 3, 4, 7, 16, 47, 48, 64, 128, 255, 256, 300};
    for (int alphabetIndex = 0; alphabetIndex < alphabets.length; alphabetIndex++) {
      float[] alphabet = alphabets[alphabetIndex];
      for (int trial = 0; trial < 80; trial++) {
        int n = haystackLengths[rng.nextInt(haystackLengths.length)];
        int m = needleLengths[rng.nextInt(needleLengths.length)];
        float[] array = new float[n];
        for (int i = 0; i < n; i++) {
          array[i] = alphabet[rng.nextInt(alphabet.length)];
        }
        float[] target = new float[m];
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
            .that(Floats.indexOf(array, target, from, to))
            .isEqualTo(expected);
      }
    }
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialPrefixMismatch() {
    int n = 1_000_000;
    int m = 250_000;
    float[] allA = filledFloatArray(n, 1.0f);
    float[] prefixNeedle = filledFloatArray(m, 1.0f);
    prefixNeedle[m - 1] = 2.0f;
    assertThat(Floats.indexOf(allA, prefixNeedle)).isEqualTo(-1);
    allA[n - 1] = 2.0f;
    assertThat(Floats.indexOf(allA, prefixNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialMidMismatch() {
    int n = 1_000_000;
    int m = 250_000;
    float[] allA = filledFloatArray(n, 1.0f);
    float[] midNeedle = filledFloatArray(m, 1.0f);
    midNeedle[m / 2 - 1] = 2.0f;
    assertThat(Floats.indexOf(allA, midNeedle)).isEqualTo(-1);
    allA[n - m + (m / 2 - 1)] = 2.0f;
    assertThat(Floats.indexOf(allA, midNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialNonPeriodicTwoWay() {
    int n = 1_000_000;
    int m = 250_000;
    float[] abHaystack = new float[n];
    for (int i = 0; i < n; i++) {
      abHaystack[i] = (i & 1) == 0 ? 1.0f : 2.0f;
    }
    float[] abNeedle = new float[m];
    for (int i = 0; i < m; i++) {
      abNeedle[i] = (i & 1) == 0 ? 1.0f : 2.0f;
    }
    abNeedle[m / 2 - 2] = 3.0f;
    abNeedle[m / 2 - 1] = 4.0f;
    assertThat(Floats.indexOf(abHaystack, abNeedle)).isEqualTo(-1);
    System.arraycopy(abNeedle, 0, abHaystack, n - m, m);
    assertThat(Floats.indexOf(abHaystack, abNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialPeriodicTwoWay() {
    int n = 1_000_004;
    int m = 250_000;
    float[] pattern = {4.0f, 3.0f, 1.0f, 2.0f};
    float[] needle = repeatingFloatPattern(pattern, m);
    float[] haystack = repeatingFloatPattern(pattern, n);
    haystack[1] = 9.0f;
    haystack[250_001] = 9.0f;
    haystack[500_001] = 9.0f;
    haystack[750_001] = 9.0f;
    assertThat(Floats.indexOf(haystack, needle, 0, 1_000_000)).isEqualTo(-1);
    assertThat(Floats.indexOf(haystack, needle)).isEqualTo(750_004);
  }

  public void testLastIndexOf() {
    assertThat(Floats.lastIndexOf(EMPTY, 1.0f)).isEqualTo(-1);
    assertThat(Floats.lastIndexOf(ARRAY1, 2.0f)).isEqualTo(-1);
    assertThat(Floats.lastIndexOf(ARRAY234, 1.0f)).isEqualTo(-1);
    assertThat(Floats.lastIndexOf(new float[] {-1.0f}, -1.0f)).isEqualTo(0);
    assertThat(Floats.lastIndexOf(ARRAY234, 2.0f)).isEqualTo(0);
    assertThat(Floats.lastIndexOf(ARRAY234, 3.0f)).isEqualTo(1);
    assertThat(Floats.lastIndexOf(ARRAY234, 4.0f)).isEqualTo(2);
    assertThat(Floats.lastIndexOf(new float[] {2.0f, 3.0f, 2.0f, 3.0f}, 3.0f)).isEqualTo(3);

    for (float value : NUMBERS) {
      assertWithMessage("%s", value)
          .that(Floats.lastIndexOf(new float[] {value, 5f}, value))
          .isEqualTo(0);
    }
    assertThat(Floats.lastIndexOf(new float[] {NaN, 5f}, NaN)).isEqualTo(-1);
  }

  public void testLastIndexOfIndexed() {
    assertThat(Floats.lastIndexOf(EMPTY, 1.0f, 0, 0)).isEqualTo(-1);
    assertThat(Floats.lastIndexOf(ARRAY1, 2.0f, 0, 1)).isEqualTo(-1);
    assertThat(Floats.lastIndexOf(ARRAY234, 1.0f, 0, 3)).isEqualTo(-1);
    assertThat(Floats.lastIndexOf(new float[] {-1.0f}, -1.0f, 0, 1)).isEqualTo(0);
    assertThat(Floats.lastIndexOf(ARRAY234, 2.0f, 0, 3)).isEqualTo(0);
    assertThat(Floats.lastIndexOf(ARRAY234, 2.0f, 0, 0)).isEqualTo(-1);
    assertThat(Floats.lastIndexOf(ARRAY234, 2.0f, 1, 3)).isEqualTo(-1);
    assertThat(Floats.lastIndexOf(ARRAY234, 3.0f, 1, 2)).isEqualTo(1);
    assertThat(Floats.lastIndexOf(ARRAY234, 3.0f, 0, 1)).isEqualTo(-1);
    assertThat(Floats.lastIndexOf(ARRAY234, 4.0f, 2, 3)).isEqualTo(2);
    assertThat(Floats.lastIndexOf(ARRAY234, 4.0f, 0, 2)).isEqualTo(-1);
    assertThat(Floats.lastIndexOf(new float[] {2.0f, 3.0f, 2.0f, 3.0f}, 3.0f, 0, 3)).isEqualTo(1);
    assertThat(Floats.lastIndexOf(new float[] {3.0f, 3.0f, 3.0f, 3.0f}, 3.0f, 1, 3)).isEqualTo(2);

    for (float value : NUMBERS) {
      assertWithMessage("%s", value)
          .that(Floats.lastIndexOf(new float[] {value, 5f}, value, 0, 1))
          .isEqualTo(0);
    }
    assertThat(Floats.lastIndexOf(new float[] {NaN, 5f}, NaN, 0, 2)).isEqualTo(-1);

    assertThrows(IndexOutOfBoundsException.class, () -> Floats.lastIndexOf(ARRAY234, 2.0f, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Floats.lastIndexOf(ARRAY234, 2.0f, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Floats.lastIndexOf(ARRAY234, 2.0f, 2, 1));
  }

  @GwtIncompatible
  public void testMax_noArgs() {
    assertThrows(IllegalArgumentException.class, () -> max());
  }

  public void testMax() {
    assertThat(max(GREATEST)).isEqualTo(GREATEST);
    assertThat(max(LEAST)).isEqualTo(LEAST);
    assertThat(max(8.0f, 6.0f, 7.0f, 5.0f, 3.0f, 0.0f, 9.0f)).isEqualTo(9.0f);

    assertThat(max(-0f, 0f)).isEqualTo(0f);
    assertThat(max(0f, -0f)).isEqualTo(0f);
    assertThat(max(NUMBERS)).isEqualTo(GREATEST);
    assertThat(Float.isNaN(max(VALUES))).isTrue();
  }

  @GwtIncompatible
  public void testMin_noArgs() {
    assertThrows(IllegalArgumentException.class, () -> min());
  }

  public void testMin() {
    assertThat(min(LEAST)).isEqualTo(LEAST);
    assertThat(min(GREATEST)).isEqualTo(GREATEST);
    assertThat(min(8.0f, 6.0f, 7.0f, 5.0f, 3.0f, 0.0f, 9.0f)).isEqualTo(0.0f);

    assertThat(min(-0f, 0f)).isEqualTo(-0f);
    assertThat(min(0f, -0f)).isEqualTo(-0f);
    assertThat(min(NUMBERS)).isEqualTo(LEAST);
    assertThat(Float.isNaN(min(VALUES))).isTrue();
  }

  public void testConstrainToRange() {
    assertThat(Floats.constrainToRange(1.0f, 0.0f, 5.0f)).isEqualTo(1.0f);
    assertThat(Floats.constrainToRange(1.0f, 1.0f, 5.0f)).isEqualTo(1.0f);
    assertThat(Floats.constrainToRange(1.0f, 3.0f, 5.0f)).isEqualTo(3.0f);
    assertThat(Floats.constrainToRange(0.0f, -5.0f, -1.0f)).isEqualTo(-1.0f);
    assertThat(Floats.constrainToRange(5.0f, 2.0f, 2.0f)).isEqualTo(2.0f);
    assertThrows(IllegalArgumentException.class, () -> Floats.constrainToRange(1.0f, 3.0f, 2.0f));
  }

  public void testConcat() {
    assertThat(Floats.concat()).isEqualTo(EMPTY);
    assertThat(Floats.concat(EMPTY)).isEqualTo(EMPTY);
    assertThat(Floats.concat(EMPTY, EMPTY, EMPTY)).isEqualTo(EMPTY);
    assertThat(Floats.concat(ARRAY1)).isEqualTo(ARRAY1);
    assertThat(Floats.concat(ARRAY1)).isNotSameInstanceAs(ARRAY1);
    assertThat(Floats.concat(EMPTY, ARRAY1, EMPTY)).isEqualTo(ARRAY1);
    assertThat(Floats.concat(ARRAY1, ARRAY1, ARRAY1)).isEqualTo(new float[] {1.0f, 1.0f, 1.0f});
    assertThat(Floats.concat(ARRAY1, ARRAY234)).isEqualTo(new float[] {1.0f, 2.0f, 3.0f, 4.0f});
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

    float[][] arrays = new float[arraysDim1][];
    // it's shared to avoid using too much memory in tests
    float[] sharedArray = new float[arraysDim2];
    Arrays.fill(arrays, sharedArray);

    assertThrows(IllegalArgumentException.class, () -> Floats.concat(arrays));
  }

  public void testEnsureCapacity() {
    assertThat(Floats.ensureCapacity(EMPTY, 0, 1)).isSameInstanceAs(EMPTY);
    assertThat(Floats.ensureCapacity(ARRAY1, 0, 1)).isSameInstanceAs(ARRAY1);
    assertThat(Floats.ensureCapacity(ARRAY1, 1, 1)).isSameInstanceAs(ARRAY1);
    assertThat(Arrays.equals(new float[] {1.0f, 0.0f, 0.0f}, Floats.ensureCapacity(ARRAY1, 2, 1)))
        .isTrue();
  }

  public void testEnsureCapacity_fail() {
    assertThrows(IllegalArgumentException.class, () -> Floats.ensureCapacity(ARRAY1, -1, 1));
    assertThrows(IllegalArgumentException.class, () -> Floats.ensureCapacity(ARRAY1, 1, -1));
  }

  @GwtIncompatible // Float.toString returns different value in GWT.
  public void testJoin() {
    assertThat(Floats.join(",", EMPTY)).isEmpty();
    assertThat(Floats.join(",", ARRAY1)).isEqualTo("1.0");
    assertThat(Floats.join(",", 1.0f, 2.0f)).isEqualTo("1.0,2.0");
    assertThat(Floats.join("", 1.0f, 2.0f, 3.0f)).isEqualTo("1.02.03.0");
  }

  public void testLexicographicalComparator() {
    List<float[]> ordered =
        asList(
            new float[] {},
            new float[] {LEAST},
            new float[] {LEAST, LEAST},
            new float[] {LEAST, 1.0f},
            new float[] {1.0f},
            new float[] {1.0f, LEAST},
            new float[] {GREATEST, Float.MAX_VALUE},
            new float[] {GREATEST, GREATEST},
            new float[] {GREATEST, GREATEST, GREATEST});

    Comparator<float[]> comparator = Floats.lexicographicalComparator();
    testComparator(comparator, ordered);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testLexicographicalComparatorSerializable() {
    Comparator<float[]> comparator = Floats.lexicographicalComparator();
    assertThat(reserialize(comparator)).isSameInstanceAs(comparator);
  }

  public void testReverse() {
    testReverse(new float[] {}, new float[] {});
    testReverse(new float[] {1}, new float[] {1});
    testReverse(new float[] {1, 2}, new float[] {2, 1});
    testReverse(new float[] {3, 1, 1}, new float[] {1, 1, 3});
    testReverse(new float[] {-1, 1, -2, 2}, new float[] {2, -2, 1, -1});
  }

  private static void testReverse(float[] input, float[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Floats.reverse(input);
    assertThat(input).isEqualTo(expectedOutput);
  }

  private static void testReverse(
      float[] input, int fromIndex, int toIndex, float[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Floats.reverse(input, fromIndex, toIndex);
    assertThat(input).isEqualTo(expectedOutput);
  }

  public void testReverseIndexed() {
    testReverse(new float[] {}, 0, 0, new float[] {});
    testReverse(new float[] {1}, 0, 1, new float[] {1});
    testReverse(new float[] {1, 2}, 0, 2, new float[] {2, 1});
    testReverse(new float[] {3, 1, 1}, 0, 2, new float[] {1, 3, 1});
    testReverse(new float[] {3, 1, 1}, 0, 1, new float[] {3, 1, 1});
    testReverse(new float[] {-1, 1, -2, 2}, 1, 3, new float[] {-1, -2, 1, 2});
  }

  private static void testRotate(float[] input, int distance, float[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Floats.rotate(input, distance);
    assertThat(input).isEqualTo(expectedOutput);
  }

  private static void testRotate(
      float[] input, int distance, int fromIndex, int toIndex, float[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Floats.rotate(input, distance, fromIndex, toIndex);
    assertThat(input).isEqualTo(expectedOutput);
  }

  public void testRotate_emptyArray() {
    float[] empty = {};
    float[] expected = {};
    testRotate(empty, -1, expected);
    testRotate(empty, 0, expected);
    testRotate(empty, 1, expected);
  }

  public void testRotate_singleElementArray() {
    float[] single = {1};
    float[] expected = {1};
    testRotate(single, -2, expected);
    testRotate(single, -1, expected);
    testRotate(single, 0, expected);
    testRotate(single, 1, expected);
    testRotate(single, 2, expected);
  }

  public void testRotate_multiElementArray() {
    testRotate(new float[] {1, 2}, -3, new float[] {2, 1});
    testRotate(new float[] {1, 2}, -1, new float[] {2, 1});
    testRotate(new float[] {1, 2}, -2, new float[] {1, 2});
    testRotate(new float[] {1, 2}, 0, new float[] {1, 2});
    testRotate(new float[] {1, 2}, 1, new float[] {2, 1});
    testRotate(new float[] {1, 2}, 2, new float[] {1, 2});
    testRotate(new float[] {1, 2}, 3, new float[] {2, 1});

    testRotate(new float[] {1, 2, 3}, -5, new float[] {3, 1, 2});
    testRotate(new float[] {1, 2, 3}, -4, new float[] {2, 3, 1});
    testRotate(new float[] {1, 2, 3}, -3, new float[] {1, 2, 3});
    testRotate(new float[] {1, 2, 3}, -2, new float[] {3, 1, 2});
    testRotate(new float[] {1, 2, 3}, -1, new float[] {2, 3, 1});
    testRotate(new float[] {1, 2, 3}, 0, new float[] {1, 2, 3});
    testRotate(new float[] {1, 2, 3}, 1, new float[] {3, 1, 2});
    testRotate(new float[] {1, 2, 3}, 2, new float[] {2, 3, 1});
    testRotate(new float[] {1, 2, 3}, 3, new float[] {1, 2, 3});
    testRotate(new float[] {1, 2, 3}, 4, new float[] {3, 1, 2});
    testRotate(new float[] {1, 2, 3}, 5, new float[] {2, 3, 1});

    testRotate(new float[] {1, 2, 3, 4}, -9, new float[] {2, 3, 4, 1});
    testRotate(new float[] {1, 2, 3, 4}, -5, new float[] {2, 3, 4, 1});
    testRotate(new float[] {1, 2, 3, 4}, -1, new float[] {2, 3, 4, 1});
    testRotate(new float[] {1, 2, 3, 4}, 0, new float[] {1, 2, 3, 4});
    testRotate(new float[] {1, 2, 3, 4}, 1, new float[] {4, 1, 2, 3});
    testRotate(new float[] {1, 2, 3, 4}, 5, new float[] {4, 1, 2, 3});
    testRotate(new float[] {1, 2, 3, 4}, 9, new float[] {4, 1, 2, 3});

    testRotate(new float[] {1, 2, 3, 4, 5}, -6, new float[] {2, 3, 4, 5, 1});
    testRotate(new float[] {1, 2, 3, 4, 5}, -4, new float[] {5, 1, 2, 3, 4});
    testRotate(new float[] {1, 2, 3, 4, 5}, -3, new float[] {4, 5, 1, 2, 3});
    testRotate(new float[] {1, 2, 3, 4, 5}, -1, new float[] {2, 3, 4, 5, 1});
    testRotate(new float[] {1, 2, 3, 4, 5}, 0, new float[] {1, 2, 3, 4, 5});
    testRotate(new float[] {1, 2, 3, 4, 5}, 1, new float[] {5, 1, 2, 3, 4});
    testRotate(new float[] {1, 2, 3, 4, 5}, 3, new float[] {3, 4, 5, 1, 2});
    testRotate(new float[] {1, 2, 3, 4, 5}, 4, new float[] {2, 3, 4, 5, 1});
    testRotate(new float[] {1, 2, 3, 4, 5}, 6, new float[] {5, 1, 2, 3, 4});
  }

  public void testRotate_minValueDistance() {
    testRotate(new float[] {1, 2, 3}, Integer.MIN_VALUE, new float[] {3, 1, 2});
    testRotate(new float[] {0, 1, 2, 3, 4}, Integer.MIN_VALUE, 1, 4, new float[] {0, 3, 1, 2, 4});
  }

  public void testRotateIndexed_emptyRange() {
    float[] empty = {};
    float[] expectedEmpty = {};
    testRotate(empty, 0, 0, 0, expectedEmpty);

    float[] single = {1};
    float[] expectedSingle = {1};
    testRotate(single, 1, 1, 1, expectedSingle);

    float[] array = {0, 1, 2};
    float[] expectedArray = {0, 1, 2};
    testRotate(array, 1, 1, 1, expectedArray);
    testRotate(array, -1, 2, 2, expectedArray);
  }

  public void testRotateIndexed_singleElementRange() {
    float[] single = {1};
    float[] expectedSingle = {1};
    testRotate(single, 0, 0, 1, expectedSingle);
    testRotate(single, 1, 0, 1, expectedSingle);

    float[] array = {0, 1, 2};
    float[] expectedArray = {0, 1, 2};
    testRotate(array, 1, 1, 2, expectedArray);
    testRotate(array, -1, 2, 3, expectedArray);
  }

  public void testRotateIndexed_multiElementRange() {
    // Rotate the central 5 elements, leaving the ends as-is
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, -6, 1, 6, new float[] {0, 2, 3, 4, 5, 1, 6});
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, -1, 1, 6, new float[] {0, 2, 3, 4, 5, 1, 6});
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, 0, 1, 6, new float[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, 5, 1, 6, new float[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, 14, 1, 6, new float[] {0, 2, 3, 4, 5, 1, 6});

    // Rotate the first three elements
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, -2, 0, 3, new float[] {2, 0, 1, 3, 4, 5, 6});
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, -1, 0, 3, new float[] {1, 2, 0, 3, 4, 5, 6});
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, 0, 0, 3, new float[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, 1, 0, 3, new float[] {2, 0, 1, 3, 4, 5, 6});
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, 2, 0, 3, new float[] {1, 2, 0, 3, 4, 5, 6});

    // Rotate the last four elements
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, -6, 3, 7, new float[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, -5, 3, 7, new float[] {0, 1, 2, 4, 5, 6, 3});
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, -4, 3, 7, new float[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, -3, 3, 7, new float[] {0, 1, 2, 6, 3, 4, 5});
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, -2, 3, 7, new float[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, -1, 3, 7, new float[] {0, 1, 2, 4, 5, 6, 3});
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, 0, 3, 7, new float[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, 1, 3, 7, new float[] {0, 1, 2, 6, 3, 4, 5});
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, 2, 3, 7, new float[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new float[] {0, 1, 2, 3, 4, 5, 6}, 3, 3, 7, new float[] {0, 1, 2, 4, 5, 6, 3});
  }

  public void testSortDescending() {
    testSortDescending(new float[] {}, new float[] {});
    testSortDescending(new float[] {1}, new float[] {1});
    testSortDescending(new float[] {1, 2}, new float[] {2, 1});
    testSortDescending(new float[] {1, 3, 1}, new float[] {3, 1, 1});
    testSortDescending(new float[] {-1, 1, -2, 2}, new float[] {2, 1, -1, -2});
    testSortDescending(
        new float[] {-1, 1, Float.NaN, -2, -0f, 0, 2},
        new float[] {Float.NaN, 2, 1, 0, -0f, -1, -2});
  }

  private static void testSortDescending(float[] input, float[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Floats.sortDescending(input);
    for (int i = 0; i < input.length; i++) {
      assertThat(input[i]).isEqualTo(expectedOutput[i]);
    }
  }

  private static void testSortDescending(
      float[] input, int fromIndex, int toIndex, float[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Floats.sortDescending(input, fromIndex, toIndex);
    for (int i = 0; i < input.length; i++) {
      assertThat(input[i]).isEqualTo(expectedOutput[i]);
    }
  }

  public void testSortDescendingIndexed() {
    testSortDescending(new float[] {}, 0, 0, new float[] {});
    testSortDescending(new float[] {1}, 0, 1, new float[] {1});
    testSortDescending(new float[] {1, 2}, 0, 2, new float[] {2, 1});
    testSortDescending(new float[] {1, 3, 1}, 0, 2, new float[] {3, 1, 1});
    testSortDescending(new float[] {1, 3, 1}, 0, 1, new float[] {1, 3, 1});
    testSortDescending(new float[] {-1, -2, 1, 2}, 1, 3, new float[] {-1, 1, -2, 2});
    testSortDescending(
        new float[] {-1, 1, Float.NaN, -2, 2}, 1, 4, new float[] {-1, Float.NaN, 1, -2, 2});
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testStringConverterSerialization() {
    reserializeAndAssert(Floats.stringConverter());
  }

  public void testToArray() {
    // need explicit type parameter to avoid javac warning!?
    List<Float> none = Arrays.asList();
    assertThat(Floats.toArray(none)).isEqualTo(EMPTY);

    List<Float> one = asList(1.0f);
    assertThat(Floats.toArray(one)).isEqualTo(ARRAY1);

    float[] array = {0.0f, 1.0f, 3.0f};

    List<Float> three = asList(0.0f, 1.0f, 3.0f);
    assertThat(Floats.toArray(three)).isEqualTo(array);

    assertThat(Floats.toArray(Floats.asList(array))).isEqualTo(array);
  }

  public void testToArray_threadSafe() {
    for (int delta : new int[] {+1, 0, -1}) {
      for (int i = 0; i < VALUES.length; i++) {
        List<Float> list = Floats.asList(VALUES).subList(0, i);
        Collection<Float> misleadingSize = misleadingSizeCollection(delta);
        misleadingSize.addAll(list);
        float[] arr = Floats.toArray(misleadingSize);
        assertThat(arr.length).isEqualTo(i);
        for (int j = 0; j < i; j++) {
          assertThat(arr[j]).isEqualTo(VALUES[j]);
        }
      }
    }
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testToArray_withNull() {
    List<@Nullable Float> list = asList(0.0f, 1.0f, null);
    assertThrows(NullPointerException.class, () -> Floats.toArray(list));
  }

  public void testToArray_withConversion() {
    float[] array = {0.0f, 1.0f, 2.0f};

    List<Byte> bytes = asList((byte) 0, (byte) 1, (byte) 2);
    List<Short> shorts = asList((short) 0, (short) 1, (short) 2);
    List<Integer> ints = asList(0, 1, 2);
    List<Float> floats = asList(0.0f, 1.0f, 2.0f);
    List<Long> longs = asList(0L, 1L, 2L);
    List<Double> doubles = asList(0.0, 1.0, 2.0);

    assertThat(Floats.toArray(bytes)).isEqualTo(array);
    assertThat(Floats.toArray(shorts)).isEqualTo(array);
    assertThat(Floats.toArray(ints)).isEqualTo(array);
    assertThat(Floats.toArray(floats)).isEqualTo(array);
    assertThat(Floats.toArray(longs)).isEqualTo(array);
    assertThat(Floats.toArray(doubles)).isEqualTo(array);
  }

  @J2ktIncompatible // b/239034072: Kotlin varargs copy parameter arrays.
  public void testAsList_isAView() {
    float[] array = {0.0f, 1.0f};
    List<Float> list = Floats.asList(array);
    list.set(0, 2.0f);
    assertThat(array).isEqualTo(new float[] {2.0f, 1.0f});
    array[1] = 3.0f;
    assertThat(list).containsExactly(2.0f, 3.0f).inOrder();
  }

  public void testAsList_toArray_roundTrip() {
    float[] array = {0.0f, 1.0f, 2.0f};
    List<Float> list = Floats.asList(array);
    float[] newArray = Floats.toArray(list);

    // Make sure it returned a copy
    list.set(0, 4.0f);
    assertThat(newArray).isEqualTo(new float[] {0.0f, 1.0f, 2.0f});
    newArray[1] = 5.0f;
    assertThat((float) list.get(1)).isEqualTo(1.0f);
  }

  // This test stems from a real bug found by andrewk
  public void testAsList_subList_toArray_roundTrip() {
    float[] array = {0.0f, 1.0f, 2.0f, 3.0f};
    List<Float> list = Floats.asList(array);
    assertThat(Floats.toArray(list.subList(1, 3))).isEqualTo(new float[] {1.0f, 2.0f});
    assertThat(Floats.toArray(list.subList(2, 2))).isEmpty();
  }

  // `primitives` can't depend on `collect`, so this is what the prod code has to return.
  @SuppressWarnings("EmptyList")
  public void testAsListEmpty() {
    assertThat(Floats.asList(EMPTY)).isSameInstanceAs(emptyList());
  }

  /**
   * A reference implementation for {@code tryParse} that just catches the exception from {@link
   * Float#valueOf}.
   */
  private static @Nullable Float referenceTryParse(String input) {
    if (input.trim().length() < input.length()) {
      return null;
    }
    try {
      return Float.valueOf(input);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  @GwtIncompatible // Floats.tryParse
  private static void checkTryParse(String input) {
    assertThat(Floats.tryParse(input)).isEqualTo(referenceTryParse(input));
  }

  @GwtIncompatible // Floats.tryParse
  private static void checkTryParse(float expected, String input) {
    assertThat(Floats.tryParse(input)).isEqualTo(Float.valueOf(expected));
  }

  @GwtIncompatible // Floats.tryParse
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
  @GwtIncompatible // Floats.tryParse
  public void testTryParseAllCodePoints() {
    // Exercise non-ASCII digit test cases and the like.
    char[] tmp = new char[2];
    for (int i = Character.MIN_CODE_POINT; i < Character.MAX_CODE_POINT; i++) {
      Character.toChars(i, tmp, 0);
      checkTryParse(String.copyValueOf(tmp, 0, Character.charCount(i)));
    }
  }

  @GwtIncompatible // Floats.tryParse
  public void testTryParseOfToStringIsOriginal() {
    for (float f : NUMBERS) {
      checkTryParse(f, Float.toString(f));
    }
  }

  @J2ktIncompatible // hexadecimal floats
  @GwtIncompatible // Floats.tryParse
  public void testTryParseOfToHexStringIsOriginal() {
    for (float f : NUMBERS) {
      checkTryParse(f, Float.toHexString(f));
    }
  }

  @GwtIncompatible // Floats.tryParse
  public void testTryParseNaN() {
    checkTryParse("NaN");
    checkTryParse("+NaN");
    checkTryParse("-NaN");
  }

  @GwtIncompatible // Floats.tryParse
  public void testTryParseInfinity() {
    checkTryParse(Float.POSITIVE_INFINITY, "Infinity");
    checkTryParse(Float.POSITIVE_INFINITY, "+Infinity");
    checkTryParse(Float.NEGATIVE_INFINITY, "-Infinity");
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

  @GwtIncompatible // Floats.tryParse
  public void testTryParseFailures() {
    for (String badInput : BAD_TRY_PARSE_INPUTS) {
      assertThat(Floats.tryParse(badInput)).isEqualTo(referenceTryParse(badInput));
      assertThat(Floats.tryParse(badInput)).isNull();
    }
  }

  @J2ktIncompatible
  @GwtIncompatible // NullPointerTester
  public void testNulls() {
    new NullPointerTester().testAllPublicStaticMethods(Floats.class);
  }

  @GwtIncompatible // Float.toString returns different value in GWT.
  public void testStringConverter_convert() {
    Converter<String, Float> converter = Floats.stringConverter();
    assertThat(converter.convert("1.0")).isEqualTo(1.0f);
    assertThat(converter.convert("0.0")).isEqualTo(0.0f);
    assertThat(converter.convert("-1.0")).isEqualTo(-1.0f);
    assertThat(converter.convert("1")).isEqualTo(1.0f);
    assertThat(converter.convert("0")).isEqualTo(0.0f);
    assertThat(converter.convert("-1")).isEqualTo(-1.0f);
    assertThat(converter.convert("1e6")).isEqualTo(1e6f);
    assertThat(converter.convert("1e-6")).isEqualTo(1e-6f);
  }

  public void testStringConverter_convertError() {
    assertThrows(NumberFormatException.class, () -> Floats.stringConverter().convert("notanumber"));
  }

  public void testStringConverter_nullConversions() {
    assertThat(Floats.stringConverter().convert(null)).isNull();
    assertThat(Floats.stringConverter().reverse().convert(null)).isNull();
  }

  @J2ktIncompatible
  @GwtIncompatible // Float.toString returns different value in GWT.
  public void testStringConverter_reverse() {
    Converter<String, Float> converter = Floats.stringConverter();
    assertThat(converter.reverse().convert(1.0f)).isEqualTo("1.0");
    assertThat(converter.reverse().convert(0.0f)).isEqualTo("0.0");
    assertThat(converter.reverse().convert(-1.0f)).isEqualTo("-1.0");
    assertThat(converter.reverse().convert(1e6f)).isEqualTo("1000000.0");
    assertThat(converter.reverse().convert(1e-6f)).isEqualTo("1.0E-6");
  }

  @J2ktIncompatible
  @GwtIncompatible // NullPointerTester
  public void testStringConverter_nullPointerTester() {
    NullPointerTester tester = new NullPointerTester();
    tester.testAllPublicInstanceMethods(Floats.stringConverter());
  }

  @GwtIncompatible
  public void testTryParse_withNullNoGwt() {
    assertThat(Floats.tryParse("null")).isNull();
    assertThrows(NullPointerException.class, () -> Floats.tryParse(null));
  }

  private static float[] steppedFloatArray(int length) {
    float[] array = new float[length];
    for (int i = 0; i < array.length; i++) {
      array[i] = i * 31.0f;
    }
    return array;
  }

  private static float[] filledFloatArray(int length, float value) {
    float[] array = new float[length];
    Arrays.fill(array, value);
    return array;
  }

  private static float[] repeatingFloatPattern(float[] pattern, int length) {
    float[] result = new float[length];
    for (int i = 0; i < length; i++) {
      result[i] = pattern[i % pattern.length];
    }
    return result;
  }

  private static int naiveIndexOf(float[] array, float[] target, int fromIndex, int toIndex) {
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
