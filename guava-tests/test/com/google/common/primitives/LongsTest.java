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
import static com.google.common.primitives.Longs.max;
import static com.google.common.primitives.Longs.min;
import static com.google.common.testing.SerializableTester.reserialize;
import static com.google.common.testing.SerializableTester.reserializeAndAssert;
import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;
import static java.lang.Long.MAX_VALUE;
import static java.lang.Long.MIN_VALUE;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.base.Converter;
import com.google.common.testing.NullPointerTester;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import junit.framework.TestCase;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Unit test for {@link Longs}.
 *
 * @author Kevin Bourrillion
 */
@NullMarked
@GwtCompatible
public class LongsTest extends TestCase {
  private static final long[] EMPTY = {};
  private static final long[] ARRAY1 = {1L};
  private static final long[] ARRAY234 = {2L, 3L, 4L};

  private static final long[] VALUES = {MIN_VALUE, -1L, 0L, 1L, MAX_VALUE};

  // We need to test that our method behaves like the JDK method.
  @SuppressWarnings("InlineMeInliner")
  public void testHashCode() {
    for (long value : VALUES) {
      assertWithMessage("hashCode for %s", value)
          .that(Longs.hashCode(value))
          .isEqualTo(Long.hashCode(value));
    }
  }

  // We need to test that our method behaves like the JDK method.
  @SuppressWarnings("InlineMeInliner")
  public void testCompare() {
    for (long x : VALUES) {
      for (long y : VALUES) {
        // note: spec requires only that the sign is the same
        assertWithMessage("%s, %s", x, y).that(Longs.compare(x, y)).isEqualTo(Long.compare(x, y));
      }
    }
  }

  public void testContains() {
    assertThat(Longs.contains(EMPTY, 1L)).isFalse();
    assertThat(Longs.contains(ARRAY1, 2L)).isFalse();
    assertThat(Longs.contains(ARRAY234, 1L)).isFalse();
    assertThat(Longs.contains(new long[] {-1L}, -1L)).isTrue();
    assertThat(Longs.contains(ARRAY234, 2L)).isTrue();
    assertThat(Longs.contains(ARRAY234, 3L)).isTrue();
    assertThat(Longs.contains(ARRAY234, 4L)).isTrue();
  }

  public void testIndexOf() {
    assertThat(Longs.indexOf(EMPTY, 1L)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY1, 2L)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY234, 1L)).isEqualTo(-1);
    assertThat(Longs.indexOf(new long[] {-1L}, -1L)).isEqualTo(0);
    assertThat(Longs.indexOf(ARRAY234, 2L)).isEqualTo(0);
    assertThat(Longs.indexOf(ARRAY234, 3L)).isEqualTo(1);
    assertThat(Longs.indexOf(ARRAY234, 4L)).isEqualTo(2);
    assertThat(Longs.indexOf(new long[] {2L, 3L, 2L, 3L}, 3L)).isEqualTo(1);
  }

  public void testIndexOfIndexed() {
    assertThat(Longs.indexOf(EMPTY, 1L, 0, 0)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY1, 2L, 0, 1)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY234, 1L, 0, 3)).isEqualTo(-1);
    assertThat(Longs.indexOf(new long[] {-1L}, -1L, 0, 1)).isEqualTo(0);
    assertThat(Longs.indexOf(ARRAY234, 2L, 0, 3)).isEqualTo(0);
    assertThat(Longs.indexOf(ARRAY234, 2L, 0, 0)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY234, 2L, 1, 3)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY234, 3L, 1, 2)).isEqualTo(1);
    assertThat(Longs.indexOf(ARRAY234, 3L, 0, 1)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY234, 4L, 2, 3)).isEqualTo(2);
    assertThat(Longs.indexOf(ARRAY234, 4L, 0, 2)).isEqualTo(-1);
    assertThat(Longs.indexOf(new long[] {2L, 3L, 2L, 3L}, 3L, 2, 4)).isEqualTo(3);
    assertThat(Longs.indexOf(new long[] {3L, 3L, 3L, 3L}, 3L, 1, 3)).isEqualTo(1);

    assertThrows(IndexOutOfBoundsException.class, () -> Longs.indexOf(ARRAY234, 2L, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Longs.indexOf(ARRAY234, 2L, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Longs.indexOf(ARRAY234, 2L, 2, 1));
  }

  public void testIndexOf_arrayTarget() {
    assertThat(Longs.indexOf(EMPTY, EMPTY)).isEqualTo(0);
    assertThat(Longs.indexOf(ARRAY234, EMPTY)).isEqualTo(0);
    assertThat(Longs.indexOf(EMPTY, ARRAY234)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY234, ARRAY1)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY1, ARRAY234)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY1, ARRAY1)).isEqualTo(0);
    assertThat(Longs.indexOf(ARRAY234, ARRAY234)).isEqualTo(0);
    assertThat(Longs.indexOf(ARRAY234, new long[] {2L, 3L})).isEqualTo(0);
    assertThat(Longs.indexOf(ARRAY234, new long[] {3L, 4L})).isEqualTo(1);
    assertThat(Longs.indexOf(ARRAY234, new long[] {3L})).isEqualTo(1);
    assertThat(Longs.indexOf(ARRAY234, new long[] {4L})).isEqualTo(2);
    assertThat(Longs.indexOf(new long[] {2L, 3L, 3L, 3L, 3L}, new long[] {3L})).isEqualTo(1);
    assertThat(Longs.indexOf(new long[] {2L, 3L, 2L, 3L, 4L, 2L, 3L}, new long[] {2L, 3L, 4L}))
        .isEqualTo(2);
    assertThat(Longs.indexOf(new long[] {2L, 2L, 3L, 4L, 2L, 3L, 4L}, new long[] {2L, 3L, 4L}))
        .isEqualTo(1);
    assertThat(Longs.indexOf(new long[] {4L, 3L, 2L}, new long[] {2L, 3L, 4L})).isEqualTo(-1);
  }

  public void testIndexOf_arrayTargetIndexed() {
    assertThat(Longs.indexOf(EMPTY, EMPTY, 0, 0)).isEqualTo(0);
    assertThat(Longs.indexOf(ARRAY234, EMPTY, 0, 3)).isEqualTo(0);
    assertThat(Longs.indexOf(ARRAY234, EMPTY, 1, 3)).isEqualTo(1);
    assertThat(Longs.indexOf(ARRAY234, EMPTY, 2, 2)).isEqualTo(2);
    assertThat(Longs.indexOf(ARRAY234, EMPTY, 3, 3)).isEqualTo(3);
    assertThat(Longs.indexOf(EMPTY, ARRAY234, 0, 0)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY234, ARRAY1, 0, 3)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY1, ARRAY234, 0, 1)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY1, ARRAY1, 0, 1)).isEqualTo(0);
    assertThat(Longs.indexOf(ARRAY1, ARRAY1, 0, 0)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY1, ARRAY1, 1, 1)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY234, ARRAY234, 0, 3)).isEqualTo(0);
    assertThat(Longs.indexOf(ARRAY234, ARRAY234, 0, 2)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY234, ARRAY234, 1, 3)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY234, new long[] {2L, 3L}, 0, 3)).isEqualTo(0);
    assertThat(Longs.indexOf(ARRAY234, new long[] {2L, 3L}, 0, 2)).isEqualTo(0);
    assertThat(Longs.indexOf(ARRAY234, new long[] {2L, 3L}, 0, 1)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY234, new long[] {2L, 3L}, 1, 3)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY234, new long[] {3L, 4L}, 0, 3)).isEqualTo(1);
    assertThat(Longs.indexOf(ARRAY234, new long[] {3L, 4L}, 1, 3)).isEqualTo(1);
    assertThat(Longs.indexOf(ARRAY234, new long[] {3L, 4L}, 1, 2)).isEqualTo(-1);
    assertThat(Longs.indexOf(ARRAY234, new long[] {3L}, 1, 2)).isEqualTo(1);
    assertThat(Longs.indexOf(ARRAY234, new long[] {4L}, 2, 3)).isEqualTo(2);
    assertThat(Longs.indexOf(new long[] {2L, 3L, 3L, 3L, 3L}, new long[] {3L}, 2, 5)).isEqualTo(2);
    assertThat(
            Longs.indexOf(new long[] {2L, 3L, 2L, 3L, 4L, 2L, 3L}, new long[] {2L, 3L, 4L}, 0, 7))
        .isEqualTo(2);
    assertThat(
            Longs.indexOf(new long[] {2L, 3L, 2L, 3L, 4L, 2L, 3L}, new long[] {2L, 3L, 4L}, 2, 5))
        .isEqualTo(2);
    assertThat(
            Longs.indexOf(new long[] {2L, 3L, 2L, 3L, 4L, 2L, 3L}, new long[] {2L, 3L, 4L}, 2, 4))
        .isEqualTo(-1);
    assertThat(
            Longs.indexOf(new long[] {2L, 2L, 3L, 4L, 2L, 3L, 4L}, new long[] {2L, 3L, 4L}, 2, 7))
        .isEqualTo(4);
    assertThat(Longs.indexOf(new long[] {4L, 3L, 2L}, new long[] {2L, 3L, 4L}, 0, 3)).isEqualTo(-1);

    assertThrows(IndexOutOfBoundsException.class, () -> Longs.indexOf(ARRAY234, ARRAY1, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Longs.indexOf(ARRAY234, ARRAY1, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Longs.indexOf(ARRAY234, ARRAY1, 2, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Longs.indexOf(ARRAY234, EMPTY, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Longs.indexOf(ARRAY234, EMPTY, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Longs.indexOf(ARRAY234, EMPTY, 2, 1));
  }

  public void testIndexOf_arrayTarget_emptyTargetReturnsFromIndex() {
    long[] array = {2L, 3L, 4L, 5L, 6L};
    assertThat(Longs.indexOf(array, EMPTY)).isEqualTo(0);
    assertThat(Longs.indexOf(array, EMPTY, 2, 5)).isEqualTo(2);
    assertThat(Longs.indexOf(array, EMPTY, 2, 2)).isEqualTo(2);
    assertThat(Longs.indexOf(array, EMPTY, 5, 5)).isEqualTo(5);
  }

  public void testIndexOf_arrayTarget_shorterRangeThanTargetReturnsMinusOne() {
    long[] target = filledLongArray(300, 7L);
    long[] array = filledLongArray(350, 7L);
    assertThat(Longs.indexOf(array, target, 1, 300)).isEqualTo(-1);
    assertThat(Longs.indexOf(array, target, 0, 299)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_singleElementTargetMatchesInSubrange() {
    long[] array = {9L, 1L, 2L, 9L, 3L};
    assertThat(Longs.indexOf(array, new long[] {9L})).isEqualTo(0);
    assertThat(Longs.indexOf(array, new long[] {9L}, 1, 4)).isEqualTo(3);
    assertThat(Longs.indexOf(array, new long[] {9L}, 1, 3)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_subrangeExcludesBoundaryMatches() {
    long[] array = {1L, 2L, 3L, 4L, 5L, 1L, 2L, 3L};
    long[] target = {2L, 3L, 4L, 5L};
    assertThat(Longs.indexOf(array, target, 2, 8)).isEqualTo(-1);
    assertThat(Longs.indexOf(array, target, 1, 4)).isEqualTo(-1);
    assertThat(Longs.indexOf(array, target, 1, 5)).isEqualTo(1);
  }

  public void testIndexOf_arrayTarget_selfAliasMatchesAtZeroAndMissesWhenShifted() {
    long[] array = steppedLongArray(300);
    assertThat(Longs.indexOf(array, array)).isEqualTo(0);
    assertThat(Longs.indexOf(array, array, 0, array.length)).isEqualTo(0);
    assertThat(Longs.indexOf(array, array, 1, array.length)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_equalLengthSingleElementMismatchReturnsMinusOne() {
    long[] array = steppedLongArray(300);

    long[] diffStart = Arrays.copyOf(array, array.length);
    diffStart[0] ^= 1L;
    assertThat(Longs.indexOf(array, diffStart)).isEqualTo(-1);

    long[] diffMid = Arrays.copyOf(array, array.length);
    diffMid[150] ^= 1L;
    assertThat(Longs.indexOf(array, diffMid)).isEqualTo(-1);

    long[] diffEnd = Arrays.copyOf(array, array.length);
    diffEnd[299] ^= 1L;
    assertThat(Longs.indexOf(array, diffEnd)).isEqualTo(-1);
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_arrayTarget_nullArrayThrowsNullPointerException() {
    assertThrows(NullPointerException.class, () -> Longs.indexOf((long[]) null, EMPTY));
    assertThrows(NullPointerException.class, () -> Longs.indexOf((long[]) null, EMPTY, 0, 0));
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_arrayTarget_nullTargetThrowsNullPointerException() {
    assertThrows(NullPointerException.class, () -> Longs.indexOf(EMPTY, (long[]) null));
    assertThrows(NullPointerException.class, () -> Longs.indexOf(EMPTY, (long[]) null, 0, 0));
  }

  public void testIndexOf_arrayTarget_twoWayAllConstantNeedle() {
    long[] target = filledLongArray(300, 0L);
    long[] array = filledLongArray(1500, 0L);
    for (int p = 250; p <= 1000; p += 250) {
      array[p] = 1L;
    }
    assertThat(Longs.indexOf(array, target, 0, 1300)).isEqualTo(-1);
    assertThat(Longs.indexOf(array, target)).isEqualTo(1001);
  }

  public void testIndexOf_arrayTarget_twoWayDescendingHeadSplit() {
    long[] target = filledLongArray(300, MIN_VALUE);
    target[0] = MAX_VALUE; // c == 1, p == 1, non-periodic

    long[] array = filledLongArray(1500, MIN_VALUE);
    for (int p = 300; p <= 1350; p += 150) {
      array[p] = MAX_VALUE;
    }
    assertThat(Longs.indexOf(array, target)).isEqualTo(-1);

    Arrays.fill(array, 1050, array.length, MIN_VALUE);
    System.arraycopy(target, 0, array, 1100, target.length);
    assertThat(Longs.indexOf(array, target)).isEqualTo(1100);
  }

  public void testIndexOf_arrayTarget_twoWayAscendingTailRejectsLastElementMismatch() {
    long[] target = filledLongArray(300, -1L);
    target[target.length - 1] = MAX_VALUE; // c == m - 1, guards i < m right-half upper bound

    long[] array = filledLongArray(1000, -1L);
    assertThat(Longs.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 700, target.length);
    assertThat(Longs.indexOf(array, target, 0, 999)).isEqualTo(-1);
    assertThat(Longs.indexOf(array, target)).isEqualTo(700);
  }

  public void testIndexOf_arrayTarget_twoWayMidpointSplitWithInteriorMismatches() {
    long[] target = filledLongArray(300, 0L);
    target[14] = MIN_VALUE;
    target[149] = MIN_VALUE;
    target[285] = -1L; // c == 150 (m / 2), p == 136, non-periodic

    long[] array = filledLongArray(1500, 0L);
    // Left-half interior mismatch at index 75 with matching right half [150, 300).
    array[14] = MIN_VALUE;
    array[75] = 5L;
    array[149] = MIN_VALUE;
    array[285] = -1L;
    // Right-half interior mismatch at offset 284 before expected target[285] = -1L.
    array[414] = MIN_VALUE;
    array[549] = MIN_VALUE;
    array[684] = 5L;
    assertThat(Longs.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 1100, target.length);
    assertThat(Longs.indexOf(array, target)).isEqualTo(1100);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicMemoryEqualsCriticalSplit() {
    long[] target = filledLongArray(299, 0L);
    target[149] = 1L; // c == 149, p == 150, periodic == true, memory == 149 == c

    long[] array = filledLongArray(450, 0L);
    array[0] = 2L; // Left-half mismatch at j = 0 -> j = 150, memory = 149 == c
    array[149] = 1L;
    array[299] = 1L;
    assertThat(Longs.indexOf(array, target, 0, 448)).isEqualTo(-1);
    assertThat(Longs.indexOf(array, target)).isEqualTo(150);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicMemoryGreaterThanCriticalSplit() {
    long[] pattern = {1L, 2L, 3L};
    long[] target = repeatingLongPattern(pattern, 302); // c == 2, p == 3, memory == 299 > c
    long[] array = repeatingLongPattern(pattern, 400);
    array[1] = 9L;
    array[67] = 9L;

    assertThat(Longs.indexOf(array, target, 0, 69 + target.length - 1)).isEqualTo(-1);
    assertThat(Longs.indexOf(array, target)).isEqualTo(69);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicRightHalfMismatchResetsMemory() {
    long[] pattern = {1L, 2L, 3L};
    long[] target = repeatingLongPattern(pattern, 302); // c == 2, p == 3, memory == 299
    long[] array = new long[1002];
    for (int i = 0; i < 368; i++) {
      array[i] = pattern[i % 3];
    }
    array[1] = 9L;
    array[67] = 9L;
    // j = 69 (memory = 299) matches array[368] = 3L, then fails right half at array[369] = 9L
    // -> shifts to j = 368 and resets memory = 0. Without reset, j = 368 would skip [368, 370).
    array[368] = 3L;
    array[369] = 9L;
    System.arraycopy(target, 2, array, 370, target.length - 2);

    assertThat(Longs.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 700, target.length);
    assertThat(Longs.indexOf(array, target)).isEqualTo(700);
  }

  public void testIndexOf_arrayTarget_twoWayNonPeriodicLeftHalfMismatchFullShift() {
    long[] target = filledLongArray(300, 0L);
    target[50] = 1L;
    target[100] = 1L;
    target[101] = 1L; // c == 102, p == 1, periodic == false, twShift == 199

    long[] array = filledLongArray(700, 0L);
    array[100] = 1L;
    array[101] = 1L;
    array[299] = 1L;
    array[300] = 1L;
    System.arraycopy(target, 0, array, 398, target.length);

    assertThat(Longs.indexOf(array, target, 0, 697)).isEqualTo(-1);
    assertThat(Longs.indexOf(array, target)).isEqualTo(398);
  }

  public void testIndexOf_arrayTarget_extreme64BitValuesWithoutTruncation() {
    long[] extremes = {
      MIN_VALUE,
      (long) Integer.MIN_VALUE - 1L,
      -1L,
      0L,
      0xFFFF_FFFFL,
      1L << 32,
      (long) Integer.MAX_VALUE + 1L,
      MAX_VALUE,
    };
    long[] target = {
      MIN_VALUE,
      MAX_VALUE,
      (long) Integer.MAX_VALUE + 1L,
      (long) Integer.MIN_VALUE - 1L,
      1L << 32,
      0xFFFF_FFFFL,
      0L,
      -1L,
    };
    long[] array = new long[400];
    for (int i = 0; i < array.length; i++) {
      array[i] = extremes[i % extremes.length];
    }
    assertThat(Longs.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 250, target.length);
    assertThat(Longs.indexOf(array, target)).isEqualTo(250);
  }

  public void testIndexOf_arrayTarget_randomizedDifferential() {
    Random rng = new Random(0x1234_5678L);
    long[][] alphabets = {
      {0L, 1L},
      {0L, 1L, 2L},
      {
        MIN_VALUE,
        (long) Integer.MIN_VALUE - 1L,
        -1L,
        0L,
        1L,
        (long) Integer.MAX_VALUE + 1L,
        MAX_VALUE,
      },
    };
    int[] haystackLengths = {0, 1, 2, 3, 15, 64, 65, 255, 256, 400};
    int[] needleLengths = {0, 1, 2, 3, 4, 7, 16, 47, 48, 64, 128, 255, 256, 300};
    for (int alphabetIndex = 0; alphabetIndex < alphabets.length; alphabetIndex++) {
      long[] alphabet = alphabets[alphabetIndex];
      for (int trial = 0; trial < 80; trial++) {
        int n = haystackLengths[rng.nextInt(haystackLengths.length)];
        int m = needleLengths[rng.nextInt(needleLengths.length)];
        long[] array = new long[n];
        for (int i = 0; i < n; i++) {
          array[i] = alphabet[rng.nextInt(alphabet.length)];
        }
        long[] target = new long[m];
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
            .that(Longs.indexOf(array, target, from, to))
            .isEqualTo(expected);
      }
    }
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialPrefixMismatch() {
    int n = 1_000_000;
    int m = 250_000;
    long[] allA = filledLongArray(n, 'a');
    long[] prefixNeedle = filledLongArray(m, 'a');
    prefixNeedle[m - 1] = 'b';
    assertThat(Longs.indexOf(allA, prefixNeedle)).isEqualTo(-1);
    allA[n - 1] = 'b';
    assertThat(Longs.indexOf(allA, prefixNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialMidMismatch() {
    int n = 1_000_000;
    int m = 250_000;
    long[] allA = filledLongArray(n, 'a');
    long[] midNeedle = filledLongArray(m, 'a');
    midNeedle[m / 2 - 1] = 'b';
    assertThat(Longs.indexOf(allA, midNeedle)).isEqualTo(-1);
    allA[n - m + (m / 2 - 1)] = 'b';
    assertThat(Longs.indexOf(allA, midNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialNonPeriodicTwoWay() {
    int n = 1_000_000;
    int m = 250_000;
    long[] abHaystack = new long[n];
    for (int i = 0; i < n; i++) {
      abHaystack[i] = (i & 1) == 0 ? 'a' : 'b';
    }
    long[] abNeedle = new long[m];
    for (int i = 0; i < m; i++) {
      abNeedle[i] = (i & 1) == 0 ? 'a' : 'b';
    }
    abNeedle[m / 2 - 2] = 'c';
    abNeedle[m / 2 - 1] = 'd';
    assertThat(Longs.indexOf(abHaystack, abNeedle)).isEqualTo(-1);
    System.arraycopy(abNeedle, 0, abHaystack, n - m, m);
    assertThat(Longs.indexOf(abHaystack, abNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialPeriodicTwoWay() {
    int n = 1_000_004;
    int m = 250_000;
    long[] pattern = {'d', 'c', 'a', 'b'};
    long[] needle = repeatingLongPattern(pattern, m);
    long[] haystack = repeatingLongPattern(pattern, n);
    haystack[1] = 'x';
    haystack[250_001] = 'x';
    haystack[500_001] = 'x';
    haystack[750_001] = 'x';
    assertThat(Longs.indexOf(haystack, needle, 0, 1_000_000)).isEqualTo(-1);
    assertThat(Longs.indexOf(haystack, needle)).isEqualTo(750_004);
  }

  public void testLastIndexOf() {
    assertThat(Longs.lastIndexOf(EMPTY, 1L)).isEqualTo(-1);
    assertThat(Longs.lastIndexOf(ARRAY1, 2L)).isEqualTo(-1);
    assertThat(Longs.lastIndexOf(ARRAY234, 1L)).isEqualTo(-1);
    assertThat(Longs.lastIndexOf(new long[] {-1L}, -1L)).isEqualTo(0);
    assertThat(Longs.lastIndexOf(ARRAY234, 2L)).isEqualTo(0);
    assertThat(Longs.lastIndexOf(ARRAY234, 3L)).isEqualTo(1);
    assertThat(Longs.lastIndexOf(ARRAY234, 4L)).isEqualTo(2);
    assertThat(Longs.lastIndexOf(new long[] {2L, 3L, 2L, 3L}, 3L)).isEqualTo(3);
  }

  public void testLastIndexOfIndexed() {
    assertThat(Longs.lastIndexOf(EMPTY, 1L, 0, 0)).isEqualTo(-1);
    assertThat(Longs.lastIndexOf(ARRAY1, 2L, 0, 1)).isEqualTo(-1);
    assertThat(Longs.lastIndexOf(ARRAY234, 1L, 0, 3)).isEqualTo(-1);
    assertThat(Longs.lastIndexOf(new long[] {-1L}, -1L, 0, 1)).isEqualTo(0);
    assertThat(Longs.lastIndexOf(ARRAY234, 2L, 0, 3)).isEqualTo(0);
    assertThat(Longs.lastIndexOf(ARRAY234, 2L, 0, 0)).isEqualTo(-1);
    assertThat(Longs.lastIndexOf(ARRAY234, 2L, 1, 3)).isEqualTo(-1);
    assertThat(Longs.lastIndexOf(ARRAY234, 3L, 1, 2)).isEqualTo(1);
    assertThat(Longs.lastIndexOf(ARRAY234, 3L, 0, 1)).isEqualTo(-1);
    assertThat(Longs.lastIndexOf(ARRAY234, 4L, 2, 3)).isEqualTo(2);
    assertThat(Longs.lastIndexOf(ARRAY234, 4L, 0, 2)).isEqualTo(-1);
    assertThat(Longs.lastIndexOf(new long[] {2L, 3L, 2L, 3L}, 3L, 0, 3)).isEqualTo(1);
    assertThat(Longs.lastIndexOf(new long[] {3L, 3L, 3L, 3L}, 3L, 1, 3)).isEqualTo(2);

    assertThrows(IndexOutOfBoundsException.class, () -> Longs.lastIndexOf(ARRAY234, 2L, -1, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> Longs.lastIndexOf(ARRAY234, 2L, 0, 4));
    assertThrows(IndexOutOfBoundsException.class, () -> Longs.lastIndexOf(ARRAY234, 2L, 2, 1));
  }

  public void testMax_noArgs() {
    assertThrows(IllegalArgumentException.class, () -> max());
  }

  public void testMax() {
    assertThat(max(MIN_VALUE)).isEqualTo(MIN_VALUE);
    assertThat(max(MAX_VALUE)).isEqualTo(MAX_VALUE);
    assertThat(max(8L, 6L, 7L, 5L, 3L, 0L, 9L)).isEqualTo(9L);
  }

  public void testMin_noArgs() {
    assertThrows(IllegalArgumentException.class, () -> min());
  }

  public void testMin() {
    assertThat(min(MIN_VALUE)).isEqualTo(MIN_VALUE);
    assertThat(min(MAX_VALUE)).isEqualTo(MAX_VALUE);
    assertThat(min(8L, 6L, 7L, 5L, 3L, 0L, 9L)).isEqualTo(0L);
  }

  public void testConstrainToRange() {
    assertThat(Longs.constrainToRange(1L, 0L, 5L)).isEqualTo(1L);
    assertThat(Longs.constrainToRange(1L, 1L, 5L)).isEqualTo(1L);
    assertThat(Longs.constrainToRange(1L, 3L, 5L)).isEqualTo(3L);
    assertThat(Longs.constrainToRange(0L, -5L, -1L)).isEqualTo(-1L);
    assertThat(Longs.constrainToRange(5L, 2L, 2L)).isEqualTo(2L);
    assertThrows(IllegalArgumentException.class, () -> Longs.constrainToRange(1L, 3L, 2L));
  }

  public void testConcat() {
    assertThat(Longs.concat()).isEqualTo(EMPTY);
    assertThat(Longs.concat(EMPTY)).isEqualTo(EMPTY);
    assertThat(Longs.concat(EMPTY, EMPTY, EMPTY)).isEqualTo(EMPTY);
    assertThat(Longs.concat(ARRAY1)).isEqualTo(ARRAY1);
    assertThat(Longs.concat(ARRAY1)).isNotSameInstanceAs(ARRAY1);
    assertThat(Longs.concat(EMPTY, ARRAY1, EMPTY)).isEqualTo(ARRAY1);
    assertThat(Longs.concat(ARRAY1, ARRAY1, ARRAY1)).isEqualTo(new long[] {1L, 1L, 1L});
    assertThat(Longs.concat(ARRAY1, ARRAY234)).isEqualTo(new long[] {1L, 2L, 3L, 4L});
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

    long[][] arrays = new long[arraysDim1][];
    // it's shared to avoid using too much memory in tests
    long[] sharedArray = new long[arraysDim2];
    Arrays.fill(arrays, sharedArray);

    assertThrows(IllegalArgumentException.class, () -> Longs.concat(arrays));
  }

  private static void assertByteArrayEquals(byte[] expected, byte[] actual) {
    assertWithMessage(
            "Expected: %s, but got: %s", Arrays.toString(expected), Arrays.toString(actual))
        .that(Arrays.equals(expected, actual))
        .isTrue();
  }

  public void testToByteArray() {
    assertByteArrayEquals(
        new byte[] {0x12, 0x13, 0x14, 0x15, 0x16, 0x17, 0x18, 0x19},
        Longs.toByteArray(0x1213141516171819L));
    assertByteArrayEquals(
        new byte[] {
          (byte) 0xFF, (byte) 0xEE, (byte) 0xDD, (byte) 0xCC,
          (byte) 0xBB, (byte) 0xAA, (byte) 0x99, (byte) 0x88
        },
        Longs.toByteArray(0xFFEEDDCCBBAA9988L));
  }

  public void testFromByteArray() {
    assertThat(
            Longs.fromByteArray(new byte[] {0x12, 0x13, 0x14, 0x15, 0x16, 0x17, 0x18, 0x19, 0x33}))
        .isEqualTo(0x1213141516171819L);
    assertThat(
            Longs.fromByteArray(
                new byte[] {
                  (byte) 0xFF, (byte) 0xEE, (byte) 0xDD, (byte) 0xCC,
                  (byte) 0xBB, (byte) 0xAA, (byte) 0x99, (byte) 0x88
                }))
        .isEqualTo(0xFFEEDDCCBBAA9988L);
  }

  public void testFromByteArrayFails() {
    assertThrows(
        IllegalArgumentException.class, () -> Longs.fromByteArray(new byte[Longs.BYTES - 1]));
  }

  public void testFromBytes() {
    assertThat(
            Longs.fromBytes(
                (byte) 0x12,
                (byte) 0x13,
                (byte) 0x14,
                (byte) 0x15,
                (byte) 0x16,
                (byte) 0x17,
                (byte) 0x18,
                (byte) 0x19))
        .isEqualTo(0x1213141516171819L);
    assertThat(
            Longs.fromBytes(
                (byte) 0xFF,
                (byte) 0xEE,
                (byte) 0xDD,
                (byte) 0xCC,
                (byte) 0xBB,
                (byte) 0xAA,
                (byte) 0x99,
                (byte) 0x88))
        .isEqualTo(0xFFEEDDCCBBAA9988L);
  }

  public void testByteArrayRoundTrips() {
    Random r = new Random(5);
    byte[] b = new byte[Longs.BYTES];

    for (int i = 0; i < 1000; i++) {
      long num = r.nextLong();
      assertThat(Longs.fromByteArray(Longs.toByteArray(num))).isEqualTo(num);

      r.nextBytes(b);
      long value = Longs.fromByteArray(b);
      assertWithMessage("%s", value).that(Arrays.equals(b, Longs.toByteArray(value))).isTrue();
    }
  }

  public void testEnsureCapacity() {
    assertThat(Longs.ensureCapacity(EMPTY, 0, 1)).isSameInstanceAs(EMPTY);
    assertThat(Longs.ensureCapacity(ARRAY1, 0, 1)).isSameInstanceAs(ARRAY1);
    assertThat(Longs.ensureCapacity(ARRAY1, 1, 1)).isSameInstanceAs(ARRAY1);
    assertThat(Longs.ensureCapacity(ARRAY1, 2, 1)).isEqualTo(new long[] {1L, 0L, 0L});
  }

  public void testEnsureCapacity_fail() {
    assertThrows(IllegalArgumentException.class, () -> Longs.ensureCapacity(ARRAY1, -1, 1));
    assertThrows(IllegalArgumentException.class, () -> Longs.ensureCapacity(ARRAY1, 1, -1));
  }

  public void testJoin() {
    assertThat(Longs.join(",", EMPTY)).isEmpty();
    assertThat(Longs.join(",", ARRAY1)).isEqualTo("1");
    assertThat(Longs.join(",", 1L, 2L)).isEqualTo("1,2");
    assertThat(Longs.join("", 1L, 2L, 3L)).isEqualTo("123");
  }

  public void testLexicographicalComparator() {
    List<long[]> ordered =
        asList(
            new long[] {},
            new long[] {MIN_VALUE},
            new long[] {MIN_VALUE, MIN_VALUE},
            new long[] {MIN_VALUE, 1L},
            new long[] {1L},
            new long[] {1L, MIN_VALUE},
            new long[] {MAX_VALUE, MAX_VALUE - 1L},
            new long[] {MAX_VALUE, MAX_VALUE},
            new long[] {MAX_VALUE, MAX_VALUE, MAX_VALUE});

    Comparator<long[]> comparator = Longs.lexicographicalComparator();
    testComparator(comparator, ordered);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testLexicographicalComparatorSerializable() {
    Comparator<long[]> comparator = Longs.lexicographicalComparator();
    assertThat(reserialize(comparator)).isSameInstanceAs(comparator);
  }

  public void testReverse() {
    testReverse(new long[] {}, new long[] {});
    testReverse(new long[] {1}, new long[] {1});
    testReverse(new long[] {1, 2}, new long[] {2, 1});
    testReverse(new long[] {3, 1, 1}, new long[] {1, 1, 3});
    testReverse(new long[] {-1, 1, -2, 2}, new long[] {2, -2, 1, -1});
  }

  private static void testReverse(long[] input, long[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Longs.reverse(input);
    assertThat(input).isEqualTo(expectedOutput);
  }

  private static void testReverse(long[] input, int fromIndex, int toIndex, long[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Longs.reverse(input, fromIndex, toIndex);
    assertThat(input).isEqualTo(expectedOutput);
  }

  public void testReverseIndexed() {
    testReverse(new long[] {}, 0, 0, new long[] {});
    testReverse(new long[] {1}, 0, 1, new long[] {1});
    testReverse(new long[] {1, 2}, 0, 2, new long[] {2, 1});
    testReverse(new long[] {3, 1, 1}, 0, 2, new long[] {1, 3, 1});
    testReverse(new long[] {3, 1, 1}, 0, 1, new long[] {3, 1, 1});
    testReverse(new long[] {-1, 1, -2, 2}, 1, 3, new long[] {-1, -2, 1, 2});
  }

  private static void testRotate(long[] input, int distance, long[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Longs.rotate(input, distance);
    assertThat(input).isEqualTo(expectedOutput);
  }

  private static void testRotate(
      long[] input, int distance, int fromIndex, int toIndex, long[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Longs.rotate(input, distance, fromIndex, toIndex);
    assertThat(input).isEqualTo(expectedOutput);
  }

  public void testRotate_emptyArray() {
    long[] empty = {};
    long[] expected = {};
    testRotate(empty, -1, expected);
    testRotate(empty, 0, expected);
    testRotate(empty, 1, expected);
  }

  public void testRotate_singleElementArray() {
    long[] single = {1};
    long[] expected = {1};
    testRotate(single, -2, expected);
    testRotate(single, -1, expected);
    testRotate(single, 0, expected);
    testRotate(single, 1, expected);
    testRotate(single, 2, expected);
  }

  public void testRotate_multiElementArray() {
    testRotate(new long[] {1, 2}, -3, new long[] {2, 1});
    testRotate(new long[] {1, 2}, -1, new long[] {2, 1});
    testRotate(new long[] {1, 2}, -2, new long[] {1, 2});
    testRotate(new long[] {1, 2}, 0, new long[] {1, 2});
    testRotate(new long[] {1, 2}, 1, new long[] {2, 1});
    testRotate(new long[] {1, 2}, 2, new long[] {1, 2});
    testRotate(new long[] {1, 2}, 3, new long[] {2, 1});

    testRotate(new long[] {1, 2, 3}, -5, new long[] {3, 1, 2});
    testRotate(new long[] {1, 2, 3}, -4, new long[] {2, 3, 1});
    testRotate(new long[] {1, 2, 3}, -3, new long[] {1, 2, 3});
    testRotate(new long[] {1, 2, 3}, -2, new long[] {3, 1, 2});
    testRotate(new long[] {1, 2, 3}, -1, new long[] {2, 3, 1});
    testRotate(new long[] {1, 2, 3}, 0, new long[] {1, 2, 3});
    testRotate(new long[] {1, 2, 3}, 1, new long[] {3, 1, 2});
    testRotate(new long[] {1, 2, 3}, 2, new long[] {2, 3, 1});
    testRotate(new long[] {1, 2, 3}, 3, new long[] {1, 2, 3});
    testRotate(new long[] {1, 2, 3}, 4, new long[] {3, 1, 2});
    testRotate(new long[] {1, 2, 3}, 5, new long[] {2, 3, 1});

    testRotate(new long[] {1, 2, 3, 4}, -9, new long[] {2, 3, 4, 1});
    testRotate(new long[] {1, 2, 3, 4}, -5, new long[] {2, 3, 4, 1});
    testRotate(new long[] {1, 2, 3, 4}, -1, new long[] {2, 3, 4, 1});
    testRotate(new long[] {1, 2, 3, 4}, 0, new long[] {1, 2, 3, 4});
    testRotate(new long[] {1, 2, 3, 4}, 1, new long[] {4, 1, 2, 3});
    testRotate(new long[] {1, 2, 3, 4}, 5, new long[] {4, 1, 2, 3});
    testRotate(new long[] {1, 2, 3, 4}, 9, new long[] {4, 1, 2, 3});

    testRotate(new long[] {1, 2, 3, 4, 5}, -6, new long[] {2, 3, 4, 5, 1});
    testRotate(new long[] {1, 2, 3, 4, 5}, -4, new long[] {5, 1, 2, 3, 4});
    testRotate(new long[] {1, 2, 3, 4, 5}, -3, new long[] {4, 5, 1, 2, 3});
    testRotate(new long[] {1, 2, 3, 4, 5}, -1, new long[] {2, 3, 4, 5, 1});
    testRotate(new long[] {1, 2, 3, 4, 5}, 0, new long[] {1, 2, 3, 4, 5});
    testRotate(new long[] {1, 2, 3, 4, 5}, 1, new long[] {5, 1, 2, 3, 4});
    testRotate(new long[] {1, 2, 3, 4, 5}, 3, new long[] {3, 4, 5, 1, 2});
    testRotate(new long[] {1, 2, 3, 4, 5}, 4, new long[] {2, 3, 4, 5, 1});
    testRotate(new long[] {1, 2, 3, 4, 5}, 6, new long[] {5, 1, 2, 3, 4});
  }

  public void testRotate_minValueDistance() {
    testRotate(new long[] {1, 2, 3}, Integer.MIN_VALUE, new long[] {3, 1, 2});
    testRotate(new long[] {0, 1, 2, 3, 4}, Integer.MIN_VALUE, 1, 4, new long[] {0, 3, 1, 2, 4});
  }

  public void testRotateIndexed_emptyRange() {
    long[] empty = {};
    long[] expectedEmpty = {};
    testRotate(empty, 0, 0, 0, expectedEmpty);

    long[] single = {1};
    long[] expectedSingle = {1};
    testRotate(single, 1, 1, 1, expectedSingle);

    long[] array = {0, 1, 2};
    long[] expectedArray = {0, 1, 2};
    testRotate(array, 1, 1, 1, expectedArray);
    testRotate(array, -1, 2, 2, expectedArray);
  }

  public void testRotateIndexed_singleElementRange() {
    long[] single = {1};
    long[] expectedSingle = {1};
    testRotate(single, 0, 0, 1, expectedSingle);
    testRotate(single, 1, 0, 1, expectedSingle);

    long[] array = {0, 1, 2};
    long[] expectedArray = {0, 1, 2};
    testRotate(array, 1, 1, 2, expectedArray);
    testRotate(array, -1, 2, 3, expectedArray);
  }

  public void testRotateIndexed_multiElementRange() {
    // Rotate the central 5 elements, leaving the ends as-is
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, -6, 1, 6, new long[] {0, 2, 3, 4, 5, 1, 6});
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, -1, 1, 6, new long[] {0, 2, 3, 4, 5, 1, 6});
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, 0, 1, 6, new long[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, 5, 1, 6, new long[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, 14, 1, 6, new long[] {0, 2, 3, 4, 5, 1, 6});

    // Rotate the first three elements
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, -2, 0, 3, new long[] {2, 0, 1, 3, 4, 5, 6});
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, -1, 0, 3, new long[] {1, 2, 0, 3, 4, 5, 6});
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, 0, 0, 3, new long[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, 1, 0, 3, new long[] {2, 0, 1, 3, 4, 5, 6});
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, 2, 0, 3, new long[] {1, 2, 0, 3, 4, 5, 6});

    // Rotate the last four elements
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, -6, 3, 7, new long[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, -5, 3, 7, new long[] {0, 1, 2, 4, 5, 6, 3});
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, -4, 3, 7, new long[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, -3, 3, 7, new long[] {0, 1, 2, 6, 3, 4, 5});
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, -2, 3, 7, new long[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, -1, 3, 7, new long[] {0, 1, 2, 4, 5, 6, 3});
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, 0, 3, 7, new long[] {0, 1, 2, 3, 4, 5, 6});
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, 1, 3, 7, new long[] {0, 1, 2, 6, 3, 4, 5});
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, 2, 3, 7, new long[] {0, 1, 2, 5, 6, 3, 4});
    testRotate(new long[] {0, 1, 2, 3, 4, 5, 6}, 3, 3, 7, new long[] {0, 1, 2, 4, 5, 6, 3});
  }

  public void testSortDescending() {
    testSortDescending(new long[] {}, new long[] {});
    testSortDescending(new long[] {1}, new long[] {1});
    testSortDescending(new long[] {1, 2}, new long[] {2, 1});
    testSortDescending(new long[] {1, 3, 1}, new long[] {3, 1, 1});
    testSortDescending(new long[] {-1, 1, -2, 2}, new long[] {2, 1, -1, -2});
  }

  private static void testSortDescending(long[] input, long[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Longs.sortDescending(input);
    assertThat(input).isEqualTo(expectedOutput);
  }

  private static void testSortDescending(
      long[] input, int fromIndex, int toIndex, long[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Longs.sortDescending(input, fromIndex, toIndex);
    assertThat(input).isEqualTo(expectedOutput);
  }

  public void testSortDescendingIndexed() {
    testSortDescending(new long[] {}, 0, 0, new long[] {});
    testSortDescending(new long[] {1}, 0, 1, new long[] {1});
    testSortDescending(new long[] {1, 2}, 0, 2, new long[] {2, 1});
    testSortDescending(new long[] {1, 3, 1}, 0, 2, new long[] {3, 1, 1});
    testSortDescending(new long[] {1, 3, 1}, 0, 1, new long[] {1, 3, 1});
    testSortDescending(new long[] {-1, -2, 1, 2}, 1, 3, new long[] {-1, 1, -2, 2});
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testStringConverterSerialization() {
    reserializeAndAssert(Longs.stringConverter());
  }

  public void testToArray() {
    // need explicit type parameter to avoid javac warning!?
    List<Long> none = Arrays.asList();
    assertThat(Longs.toArray(none)).isEqualTo(EMPTY);

    List<Long> one = asList(1L);
    assertThat(Longs.toArray(one)).isEqualTo(ARRAY1);

    long[] array = {0L, 1L, 0x0FF1C1AL};

    List<Long> three = asList(0L, 1L, 0x0FF1C1AL);
    assertThat(Longs.toArray(three)).isEqualTo(array);

    assertThat(Longs.toArray(Longs.asList(array))).isEqualTo(array);
  }

  public void testToArray_threadSafe() {
    for (int delta : new int[] {+1, 0, -1}) {
      for (int i = 0; i < VALUES.length; i++) {
        List<Long> list = Longs.asList(VALUES).subList(0, i);
        Collection<Long> misleadingSize = misleadingSizeCollection(delta);
        misleadingSize.addAll(list);
        long[] arr = Longs.toArray(misleadingSize);
        assertThat(arr).hasLength(i);
        for (int j = 0; j < i; j++) {
          assertThat(arr[j]).isEqualTo(VALUES[j]);
        }
      }
    }
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testToArray_withNull() {
    List<@Nullable Long> list = asList(0L, 1L, null);
    assertThrows(NullPointerException.class, () -> Longs.toArray(list));
  }

  public void testToArray_withConversion() {
    long[] array = {0L, 1L, 2L};

    List<Byte> bytes = asList((byte) 0, (byte) 1, (byte) 2);
    List<Short> shorts = asList((short) 0, (short) 1, (short) 2);
    List<Integer> ints = asList(0, 1, 2);
    List<Float> floats = asList(0.0f, 1.0f, 2.0f);
    List<Long> longs = asList(0L, 1L, 2L);
    List<Double> doubles = asList(0.0, 1.0, 2.0);

    assertThat(Longs.toArray(bytes)).isEqualTo(array);
    assertThat(Longs.toArray(shorts)).isEqualTo(array);
    assertThat(Longs.toArray(ints)).isEqualTo(array);
    assertThat(Longs.toArray(floats)).isEqualTo(array);
    assertThat(Longs.toArray(longs)).isEqualTo(array);
    assertThat(Longs.toArray(doubles)).isEqualTo(array);
  }

  @J2ktIncompatible // b/239034072: Kotlin varargs copy parameter arrays.
  public void testAsList_isAView() {
    long[] array = {0L, 1L};
    List<Long> list = Longs.asList(array);
    list.set(0, 2L);
    assertThat(array).isEqualTo(new long[] {2L, 1L});
    array[1] = 3L;
    assertThat(list).containsExactly(2L, 3L).inOrder();
  }

  public void testAsList_toArray_roundTrip() {
    long[] array = {0L, 1L, 2L};
    List<Long> list = Longs.asList(array);
    long[] newArray = Longs.toArray(list);

    // Make sure it returned a copy
    list.set(0, 4L);
    assertThat(newArray).isEqualTo(new long[] {0L, 1L, 2L});
    newArray[1] = 5L;
    assertThat((long) list.get(1)).isEqualTo(1L);
  }

  // This test stems from a real bug found by andrewk
  public void testAsList_subList_toArray_roundTrip() {
    long[] array = {0L, 1L, 2L, 3L};
    List<Long> list = Longs.asList(array);
    assertThat(Longs.toArray(list.subList(1, 3))).isEqualTo(new long[] {1L, 2L});
    assertThat(Longs.toArray(list.subList(2, 2))).isEqualTo(new long[] {});
  }

  // `primitives` can't depend on `collect`, so this is what the prod code has to return.
  @SuppressWarnings("EmptyList")
  public void testAsListEmpty() {
    assertThat(Longs.asList(EMPTY)).isSameInstanceAs(emptyList());
  }

  @J2ktIncompatible
  @GwtIncompatible // NullPointerTester
  public void testNulls() {
    new NullPointerTester().testAllPublicStaticMethods(Longs.class);
  }

  public void testStringConverter_convert() {
    Converter<String, Long> converter = Longs.stringConverter();
    assertThat(converter.convert("1")).isEqualTo(1L);
    assertThat(converter.convert("0")).isEqualTo(0L);
    assertThat(converter.convert("-1")).isEqualTo(-1L);
    assertThat(converter.convert("0xff")).isEqualTo(255L);
    assertThat(converter.convert("0xFF")).isEqualTo(255L);
    assertThat(converter.convert("-0xFF")).isEqualTo(-255L);
    assertThat(converter.convert("#0000FF")).isEqualTo(255L);
    assertThat(converter.convert("0666")).isEqualTo(438L);
  }

  public void testStringConverter_convertError() {
    assertThrows(NumberFormatException.class, () -> Longs.stringConverter().convert("notanumber"));
  }

  public void testStringConverter_nullConversions() {
    assertThat(Longs.stringConverter().convert(null)).isNull();
    assertThat(Longs.stringConverter().reverse().convert(null)).isNull();
  }

  public void testStringConverter_reverse() {
    Converter<String, Long> converter = Longs.stringConverter();
    assertThat(converter.reverse().convert(1L)).isEqualTo("1");
    assertThat(converter.reverse().convert(0L)).isEqualTo("0");
    assertThat(converter.reverse().convert(-1L)).isEqualTo("-1");
    assertThat(converter.reverse().convert(0xffL)).isEqualTo("255");
    assertThat(converter.reverse().convert(0xFFL)).isEqualTo("255");
    assertThat(converter.reverse().convert(-0xFFL)).isEqualTo("-255");
    assertThat(converter.reverse().convert(0666L)).isEqualTo("438");
  }

  @J2ktIncompatible
  @GwtIncompatible // NullPointerTester
  public void testStringConverter_nullPointerTester() {
    NullPointerTester tester = new NullPointerTester();
    tester.testAllPublicInstanceMethods(Longs.stringConverter());
  }

  public void testTryParse() {
    tryParseAndAssertEquals(0L, "0");
    tryParseAndAssertEquals(0L, "-0");
    tryParseAndAssertEquals(1L, "1");
    tryParseAndAssertEquals(-1L, "-1");
    tryParseAndAssertEquals(8900L, "8900");
    tryParseAndAssertEquals(-8900L, "-8900");
    tryParseAndAssertEquals(MAX_VALUE, Long.toString(MAX_VALUE));
    tryParseAndAssertEquals(MIN_VALUE, Long.toString(MIN_VALUE));
    assertThat(Longs.tryParse("")).isNull();
    assertThat(Longs.tryParse("-")).isNull();
    assertThat(Longs.tryParse("+1")).isNull();
    assertThat(Longs.tryParse("999999999999999999999999")).isNull();
    assertThat(Longs.tryParse(" ")).isNull();
    assertThat(Longs.tryParse("1 ")).isNull();
    assertThat(Longs.tryParse(" 1")).isNull();
    assertWithMessage("Max long + 1")
        .that(Longs.tryParse(BigInteger.valueOf(MAX_VALUE).add(BigInteger.ONE).toString()))
        .isNull();
    assertWithMessage("Max long * 10")
        .that(Longs.tryParse(BigInteger.valueOf(MAX_VALUE).multiply(BigInteger.TEN).toString()))
        .isNull();
    assertWithMessage("Min long - 1")
        .that(Longs.tryParse(BigInteger.valueOf(MIN_VALUE).subtract(BigInteger.ONE).toString()))
        .isNull();
    assertWithMessage("Min long * 10")
        .that(Longs.tryParse(BigInteger.valueOf(MIN_VALUE).multiply(BigInteger.TEN).toString()))
        .isNull();
    assertThat(Longs.tryParse("\u0662\u06f3")).isNull();
  }

  /**
   * Applies {@link Longs#tryParse(String)} to the given string and asserts that the result is as
   * expected.
   */
  private static void tryParseAndAssertEquals(Long expected, String value) {
    assertThat(Longs.tryParse(value)).isEqualTo(expected);
  }

  public void testTryParse_radix() {
    for (int radix = Character.MIN_RADIX; radix <= Character.MAX_RADIX; radix++) {
      radixEncodeParseAndAssertEquals(0L, radix);
      radixEncodeParseAndAssertEquals(8000L, radix);
      radixEncodeParseAndAssertEquals(-8000L, radix);
      radixEncodeParseAndAssertEquals(MAX_VALUE, radix);
      radixEncodeParseAndAssertEquals(MIN_VALUE, radix);
      assertWithMessage("Radix: %s", radix)
          .that(Longs.tryParse("999999999999999999999999", radix))
          .isNull();
      assertWithMessage("Radix: %s", radix)
          .that(Longs.tryParse(BigInteger.valueOf(MAX_VALUE).add(BigInteger.ONE).toString(), radix))
          .isNull();
      assertWithMessage("Radix: %s", radix)
          .that(
              Longs.tryParse(
                  BigInteger.valueOf(MIN_VALUE).subtract(BigInteger.ONE).toString(), radix))
          .isNull();
    }
    assertWithMessage("Hex string and dec parm").that(Longs.tryParse("FFFF", 10)).isNull();
    assertWithMessage("Mixed hex case").that(Longs.tryParse("ffFF", 16)).isEqualTo(65535);
  }

  /**
   * Encodes the long as a string with given radix, then uses {@link Longs#tryParse(String, int)} to
   * parse the result. Asserts the result is the same as what we started with.
   */
  private static void radixEncodeParseAndAssertEquals(Long value, int radix) {
    assertWithMessage("Radix: %s", radix)
        .that(Longs.tryParse(Long.toString(value, radix), radix))
        .isEqualTo(value);
  }

  public void testTryParse_radixTooBig() {
    assertThrows(
        IllegalArgumentException.class, () -> Longs.tryParse("0", Character.MAX_RADIX + 1));
  }

  public void testTryParse_radixTooSmall() {
    assertThrows(
        IllegalArgumentException.class, () -> Longs.tryParse("0", Character.MIN_RADIX - 1));
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testTryParse_withNullGwt() {
    assertThat(Longs.tryParse("null")).isNull();
    assertThrows(NullPointerException.class, () -> Longs.tryParse(null));
  }

  private static long[] steppedLongArray(int length) {
    long[] array = new long[length];
    for (int i = 0; i < array.length; i++) {
      array[i] = i * 31L;
    }
    return array;
  }

  private static long[] filledLongArray(int length, long value) {
    long[] array = new long[length];
    Arrays.fill(array, value);
    return array;
  }

  private static long[] repeatingLongPattern(long[] pattern, int length) {
    long[] result = new long[length];
    for (int i = 0; i < length; i++) {
      result[i] = pattern[i % pattern.length];
    }
    return result;
  }

  private static int naiveIndexOf(long[] array, long[] target, int fromIndex, int toIndex) {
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
