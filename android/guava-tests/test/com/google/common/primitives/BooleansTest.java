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
import static com.google.common.testing.SerializableTester.reserialize;
import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;
import static java.util.Arrays.asList;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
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
 * Unit test for {@link Booleans}.
 *
 * @author Kevin Bourrillion
 */
@GwtCompatible
@NullMarked
public class BooleansTest extends TestCase {
  private static final boolean[] EMPTY = {};
  private static final boolean[] ARRAY_FALSE = {false};
  private static final boolean[] ARRAY_TRUE = {true};
  private static final boolean[] ARRAY_FALSE_FALSE = {false, false};
  private static final boolean[] ARRAY_FALSE_TRUE = {false, true};

  private static final boolean[] VALUES = {false, true};

  @SuppressWarnings("InlineMeInliner") // We need to test our method.
  public void testHashCode() {
    assertThat(Booleans.hashCode(true)).isEqualTo(Boolean.TRUE.hashCode());
    assertThat(Booleans.hashCode(false)).isEqualTo(Boolean.FALSE.hashCode());
  }

  public void testTrueFirst() {
    assertThat(Booleans.trueFirst().compare(true, true)).isEqualTo(0);
    assertThat(Booleans.trueFirst().compare(false, false)).isEqualTo(0);
    assertThat(Booleans.trueFirst().compare(true, false)).isLessThan(0);
    assertThat(Booleans.trueFirst().compare(false, true)).isGreaterThan(0);
  }

  public void testFalseFirst() {
    assertThat(Booleans.falseFirst().compare(true, true)).isEqualTo(0);
    assertThat(Booleans.falseFirst().compare(false, false)).isEqualTo(0);
    assertThat(Booleans.falseFirst().compare(false, true)).isLessThan(0);
    assertThat(Booleans.falseFirst().compare(true, false)).isGreaterThan(0);
  }

  // We need to test that our method behaves like the JDK method.
  @SuppressWarnings("InlineMeInliner")
  public void testCompare() {
    for (boolean x : VALUES) {
      for (boolean y : VALUES) {
        // note: spec requires only that the sign is the same
        assertWithMessage("%s, %s", x, y)
            .that(Booleans.compare(x, y))
            .isEqualTo(Boolean.valueOf(x).compareTo(y));
      }
    }
  }

  public void testContains() {
    assertThat(Booleans.contains(EMPTY, false)).isFalse();
    assertThat(Booleans.contains(ARRAY_FALSE, true)).isFalse();
    assertThat(Booleans.contains(ARRAY_FALSE, false)).isTrue();
    assertThat(Booleans.contains(ARRAY_FALSE_TRUE, false)).isTrue();
    assertThat(Booleans.contains(ARRAY_FALSE_TRUE, true)).isTrue();
  }

  public void testIndexOf() {
    assertThat(Booleans.indexOf(EMPTY, ARRAY_FALSE)).isEqualTo(-1);
    assertThat(Booleans.indexOf(ARRAY_FALSE, ARRAY_FALSE_TRUE)).isEqualTo(-1);
    assertThat(Booleans.indexOf(ARRAY_FALSE_FALSE, ARRAY_FALSE)).isEqualTo(0);
    assertThat(Booleans.indexOf(ARRAY_FALSE, ARRAY_FALSE)).isEqualTo(0);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, ARRAY_FALSE)).isEqualTo(0);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, ARRAY_TRUE)).isEqualTo(1);
    assertThat(Booleans.indexOf(ARRAY_TRUE, new boolean[0])).isEqualTo(0);
  }

  public void testIndexOf_arrayTargetIndexed() {
    assertThat(Booleans.indexOf(EMPTY, EMPTY, 0, 0)).isEqualTo(0);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, EMPTY, 0, 2)).isEqualTo(0);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, EMPTY, 1, 2)).isEqualTo(1);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, EMPTY, 1, 1)).isEqualTo(1);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, EMPTY, 2, 2)).isEqualTo(2);
    assertThat(Booleans.indexOf(EMPTY, ARRAY_FALSE, 0, 0)).isEqualTo(-1);
    assertThat(Booleans.indexOf(ARRAY_FALSE, ARRAY_FALSE_TRUE, 0, 1)).isEqualTo(-1);
    assertThat(Booleans.indexOf(ARRAY_FALSE_FALSE, ARRAY_FALSE, 0, 2)).isEqualTo(0);
    assertThat(Booleans.indexOf(ARRAY_FALSE_FALSE, ARRAY_FALSE, 1, 2)).isEqualTo(1);
    assertThat(Booleans.indexOf(ARRAY_FALSE_FALSE, ARRAY_FALSE, 1, 1)).isEqualTo(-1);
    assertThat(Booleans.indexOf(ARRAY_FALSE, ARRAY_FALSE, 0, 1)).isEqualTo(0);
    assertThat(Booleans.indexOf(ARRAY_FALSE, ARRAY_FALSE, 0, 0)).isEqualTo(-1);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, ARRAY_FALSE, 0, 2)).isEqualTo(0);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, ARRAY_FALSE, 1, 2)).isEqualTo(-1);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, ARRAY_TRUE, 0, 2)).isEqualTo(1);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, ARRAY_TRUE, 0, 1)).isEqualTo(-1);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, ARRAY_TRUE, 1, 2)).isEqualTo(1);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, ARRAY_FALSE_TRUE, 0, 2)).isEqualTo(0);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, ARRAY_FALSE_TRUE, 0, 1)).isEqualTo(-1);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, ARRAY_FALSE_TRUE, 1, 2)).isEqualTo(-1);
    assertThat(
            Booleans.indexOf(
                new boolean[] {false, true, false, true}, new boolean[] {false, true}, 0, 4))
        .isEqualTo(0);
    assertThat(
            Booleans.indexOf(
                new boolean[] {false, true, false, true}, new boolean[] {false, true}, 1, 4))
        .isEqualTo(2);
    assertThat(
            Booleans.indexOf(
                new boolean[] {false, true, false, true}, new boolean[] {false, true}, 1, 3))
        .isEqualTo(-1);

    assertThrows(
        IndexOutOfBoundsException.class,
        () -> Booleans.indexOf(ARRAY_FALSE_TRUE, ARRAY_FALSE, -1, 1));
    assertThrows(
        IndexOutOfBoundsException.class,
        () -> Booleans.indexOf(ARRAY_FALSE_TRUE, ARRAY_FALSE, 0, 3));
    assertThrows(
        IndexOutOfBoundsException.class,
        () -> Booleans.indexOf(ARRAY_FALSE_TRUE, ARRAY_FALSE, 2, 1));
    assertThrows(
        IndexOutOfBoundsException.class, () -> Booleans.indexOf(ARRAY_FALSE_TRUE, EMPTY, -1, 1));
    assertThrows(
        IndexOutOfBoundsException.class, () -> Booleans.indexOf(ARRAY_FALSE_TRUE, EMPTY, 0, 3));
    assertThrows(
        IndexOutOfBoundsException.class, () -> Booleans.indexOf(ARRAY_FALSE_TRUE, EMPTY, 2, 1));
  }

  public void testIndexOf_arrayTarget_emptyTargetReturnsFromIndex() {
    boolean[] array = {false, true, false, true, false};
    assertThat(Booleans.indexOf(array, EMPTY)).isEqualTo(0);
    assertThat(Booleans.indexOf(array, EMPTY, 2, 5)).isEqualTo(2);
    assertThat(Booleans.indexOf(array, EMPTY, 2, 2)).isEqualTo(2);
    assertThat(Booleans.indexOf(array, EMPTY, 5, 5)).isEqualTo(5);
  }

  public void testIndexOf_arrayTarget_shorterRangeThanTargetReturnsMinusOne() {
    boolean[] target = filledBooleanArray(300, false);
    boolean[] array = filledBooleanArray(350, false);
    assertThat(Booleans.indexOf(array, target, 1, 300)).isEqualTo(-1);
    assertThat(Booleans.indexOf(array, target, 0, 299)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_singleElementTargetMatchesInSubrange() {
    boolean[] array = {true, false, false, true, false};
    assertThat(Booleans.indexOf(array, new boolean[] {true})).isEqualTo(0);
    assertThat(Booleans.indexOf(array, new boolean[] {true}, 1, 4)).isEqualTo(3);
    assertThat(Booleans.indexOf(array, new boolean[] {true}, 1, 3)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_subrangeExcludesBoundaryMatches() {
    boolean[] array = {false, true, false, true, false, false, true, false, true};
    boolean[] target = {true, false, true, false};
    assertThat(Booleans.indexOf(array, target, 2, 9)).isEqualTo(-1);
    assertThat(Booleans.indexOf(array, target, 1, 4)).isEqualTo(-1);
    assertThat(Booleans.indexOf(array, target, 1, 5)).isEqualTo(1);
  }

  public void testIndexOf_arrayTarget_selfAliasMatchesAtZeroAndMissesWhenShifted() {
    boolean[] array = steppedBooleanArray(300);
    assertThat(Booleans.indexOf(array, array)).isEqualTo(0);
    assertThat(Booleans.indexOf(array, array, 0, array.length)).isEqualTo(0);
    assertThat(Booleans.indexOf(array, array, 1, array.length)).isEqualTo(-1);
  }

  public void testIndexOf_arrayTarget_equalLengthSingleElementMismatchReturnsMinusOne() {
    boolean[] array = steppedBooleanArray(300);

    boolean[] diffStart = Arrays.copyOf(array, array.length);
    diffStart[0] = !diffStart[0];
    assertThat(Booleans.indexOf(array, diffStart)).isEqualTo(-1);

    boolean[] diffMid = Arrays.copyOf(array, array.length);
    diffMid[150] = !diffMid[150];
    assertThat(Booleans.indexOf(array, diffMid)).isEqualTo(-1);

    boolean[] diffEnd = Arrays.copyOf(array, array.length);
    diffEnd[299] = !diffEnd[299];
    assertThat(Booleans.indexOf(array, diffEnd)).isEqualTo(-1);
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_arrayTarget_nullArrayThrowsNullPointerException() {
    assertThrows(NullPointerException.class, () -> Booleans.indexOf((boolean[]) null, EMPTY));
    assertThrows(NullPointerException.class, () -> Booleans.indexOf((boolean[]) null, EMPTY, 0, 0));
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_arrayTarget_nullTargetThrowsNullPointerException() {
    assertThrows(NullPointerException.class, () -> Booleans.indexOf(EMPTY, (boolean[]) null));
    assertThrows(NullPointerException.class, () -> Booleans.indexOf(EMPTY, (boolean[]) null, 0, 0));
  }

  public void testIndexOf_arrayTarget_twoWayAllConstantNeedle() {
    boolean[] target = filledBooleanArray(300, false);
    boolean[] array = filledBooleanArray(1500, false);
    for (int p = 250; p <= 1000; p += 250) {
      array[p] = true;
    }
    assertThat(Booleans.indexOf(array, target, 0, 1300)).isEqualTo(-1);
    assertThat(Booleans.indexOf(array, target)).isEqualTo(1001);
  }

  public void testIndexOf_arrayTarget_twoWayDescendingHeadSplit() {
    boolean[] target = filledBooleanArray(300, false);
    target[0] = true; // c == 1, p == 1, non-periodic

    boolean[] array = filledBooleanArray(1500, false);
    for (int p = 300; p <= 1350; p += 150) {
      array[p] = true;
    }
    assertThat(Booleans.indexOf(array, target)).isEqualTo(-1);

    Arrays.fill(array, 1050, array.length, false);
    System.arraycopy(target, 0, array, 1100, target.length);
    assertThat(Booleans.indexOf(array, target)).isEqualTo(1100);
  }

  public void testIndexOf_arrayTarget_twoWayAscendingTailRejectsLastElementMismatch() {
    boolean[] target = filledBooleanArray(300, false);
    target[target.length - 1] = true; // c == m - 1, guards i < m right-half upper bound

    boolean[] array = filledBooleanArray(1000, false);
    assertThat(Booleans.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 700, target.length);
    assertThat(Booleans.indexOf(array, target, 0, 999)).isEqualTo(-1);
    assertThat(Booleans.indexOf(array, target)).isEqualTo(700);
  }

  public void testIndexOf_arrayTarget_twoWayMidpointSplitWithInteriorMismatches() {
    boolean[] target = filledBooleanArray(300, false);
    target[150] = true;
    target[286] = true; // c == 150 (m / 2), p == 136, non-periodic

    boolean[] array = filledBooleanArray(1500, false);
    // Left-half interior mismatch at index 75 with matching right half [150, 300).
    array[75] = true;
    array[150] = true;
    array[286] = true;
    // Right-half interior mismatch at offset 285 after matching [150, 285).
    array[550] = true;
    array[685] = true;
    assertThat(Booleans.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 1100, target.length);
    assertThat(Booleans.indexOf(array, target)).isEqualTo(1100);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicMemoryEqualsCriticalSplit() {
    boolean[] target = filledBooleanArray(299, false);
    target[149] = true; // c == 149, p == 150, periodic == true, memory == 149 == c

    boolean[] array = filledBooleanArray(450, false);
    array[0] = true; // Left-half mismatch at j = 0 -> j = 150, memory = 149 == c
    array[149] = true;
    array[299] = true;
    assertThat(Booleans.indexOf(array, target, 0, 448)).isEqualTo(-1);
    assertThat(Booleans.indexOf(array, target)).isEqualTo(150);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicMemoryGreaterThanCriticalSplit() {
    boolean[] pattern = {false, false, true};
    boolean[] target = repeatingBooleanPattern(pattern, 302); // c == 2, p == 3, memory == 299 > c
    boolean[] array = repeatingBooleanPattern(pattern, 400);
    array[1] = true;
    array[67] = true;

    assertThat(Booleans.indexOf(array, target, 0, 69 + target.length - 1)).isEqualTo(-1);
    assertThat(Booleans.indexOf(array, target)).isEqualTo(69);
  }

  public void testIndexOf_arrayTarget_twoWayPeriodicRightHalfMismatchResetsMemory() {
    boolean[] pattern = {false, false, true};
    boolean[] target = repeatingBooleanPattern(pattern, 302); // c == 2, p == 3, memory == 299
    boolean[] array = new boolean[1002];
    for (int i = 0; i < 368; i++) {
      array[i] = pattern[i % 3];
    }
    array[1] = true;
    array[67] = true;
    // j = 69 (memory = 299) matches array[368] = true, then fails right half at array[369] = true
    // -> shifts to j = 368 and resets memory = 0. Without reset, j = 368 would skip [368, 370).
    array[368] = true;
    array[369] = true;
    System.arraycopy(target, 2, array, 370, target.length - 2);

    assertThat(Booleans.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 700, target.length);
    assertThat(Booleans.indexOf(array, target)).isEqualTo(700);
  }

  public void testIndexOf_arrayTarget_twoWayNonPeriodicLeftHalfMismatchFullShift() {
    boolean[] target = filledBooleanArray(300, false);
    target[50] = true;
    target[100] = true;
    target[101] = true; // c == 102, p == 1, periodic == false, twShift == 199

    boolean[] array = filledBooleanArray(700, false);
    // j = 0: right half matches, left half fails at 50 -> shifts j = 199, memory = 0.
    array[100] = true;
    array[101] = true;
    // j = 199: right half matches, left half fails at 249 (verifies memory == 0) -> shifts j = 398.
    array[299] = true;
    array[300] = true;
    System.arraycopy(target, 0, array, 398, target.length);

    assertThat(Booleans.indexOf(array, target, 0, 697)).isEqualTo(-1);
    assertThat(Booleans.indexOf(array, target)).isEqualTo(398);
  }

  public void testIndexOf_arrayTarget_exhaustiveBinaryPatterns() {
    Random rng = new Random(0xBEEFL);
    boolean[] haystack = new boolean[20];
    for (int trial = 0; trial < 40; trial++) {
      for (int i = 0; i < haystack.length; i++) {
        haystack[i] = rng.nextBoolean();
      }
      for (int m = 1; m <= 6; m++) {
        boolean[] needle = new boolean[m];
        for (int mask = 0; mask < (1 << m); mask++) {
          for (int b = 0; b < m; b++) {
            needle[b] = ((mask >>> b) & 1) != 0;
          }
          int expected = naiveIndexOf(haystack, needle, 0, haystack.length);
          assertWithMessage("trial=%s, m=%s, mask=%s", trial, m, mask)
              .that(Booleans.indexOf(haystack, needle))
              .isEqualTo(expected);
        }
      }
    }
  }

  public void testIndexOf_arrayTarget_fibonacciBooleanNeedle() {
    boolean[] target = new boolean[233];
    boolean[] prev = {false};
    boolean[] curr = {false, true};
    while (curr.length < target.length) {
      boolean[] next = new boolean[curr.length + prev.length];
      System.arraycopy(curr, 0, next, 0, curr.length);
      System.arraycopy(prev, 0, next, curr.length, prev.length);
      prev = curr;
      curr = next;
    }
    System.arraycopy(curr, 0, target, 0, target.length);

    boolean[] array = new boolean[900];
    System.arraycopy(target, 0, array, 50, target.length - 1);
    array[50 + target.length - 1] = !target[target.length - 1];
    assertThat(Booleans.indexOf(array, target)).isEqualTo(-1);

    System.arraycopy(target, 0, array, 400, target.length);
    assertThat(Booleans.indexOf(array, target)).isEqualTo(400);
  }

  public void testIndexOf_arrayTarget_randomizedDifferential() {
    Random rng = new Random(0x1234_5678L);
    int[] haystackLengths = {0, 1, 2, 3, 15, 64, 65, 255, 256, 400};
    int[] needleLengths = {0, 1, 2, 3, 4, 7, 16, 47, 48, 64, 128, 255, 256, 300};
    for (int trial = 0; trial < 200; trial++) {
      int n = haystackLengths[rng.nextInt(haystackLengths.length)];
      int m = needleLengths[rng.nextInt(needleLengths.length)];
      boolean[] array = new boolean[n];
      for (int i = 0; i < n; i++) {
        array[i] = rng.nextBoolean();
      }
      boolean[] target = new boolean[m];
      for (int i = 0; i < m; i++) {
        target[i] = rng.nextBoolean();
      }
      if (m > 0 && m <= n && rng.nextBoolean()) {
        int plant = rng.nextInt(n - m + 1);
        System.arraycopy(target, 0, array, plant, m);
      }
      int from = n == 0 ? 0 : rng.nextInt(n + 1);
      int to = from + rng.nextInt(n - from + 1);
      int expected = naiveIndexOf(array, target, from, to);
      assertWithMessage("trial=%s, n=%s, m=%s, from=%s, to=%s", trial, n, m, from, to)
          .that(Booleans.indexOf(array, target, from, to))
          .isEqualTo(expected);
    }
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialPrefixMismatch() {
    int n = 1_000_000;
    int m = 250_000;
    boolean[] allFalse = filledBooleanArray(n, false);
    boolean[] prefixNeedle = filledBooleanArray(m, false);
    prefixNeedle[m - 1] = true;
    assertThat(Booleans.indexOf(allFalse, prefixNeedle)).isEqualTo(-1);
    allFalse[n - 1] = true;
    assertThat(Booleans.indexOf(allFalse, prefixNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialMidMismatch() {
    int n = 1_000_000;
    int m = 250_000;
    boolean[] allFalse = filledBooleanArray(n, false);
    boolean[] midNeedle = filledBooleanArray(m, false);
    midNeedle[m / 2 - 1] = true;
    assertThat(Booleans.indexOf(allFalse, midNeedle)).isEqualTo(-1);
    allFalse[n - m + (m / 2 - 1)] = true;
    assertThat(Booleans.indexOf(allFalse, midNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialNonPeriodicTwoWay() {
    int n = 1_000_000;
    int m = 250_000;
    boolean[] altHaystack = new boolean[n];
    for (int i = 0; i < n; i++) {
      altHaystack[i] = (i & 1) != 0;
    }
    boolean[] altNeedle = new boolean[m];
    for (int i = 0; i < m; i++) {
      altNeedle[i] = (i & 1) != 0;
    }
    altNeedle[m / 2 - 2] = true;
    altNeedle[m / 2 - 1] = true;
    assertThat(Booleans.indexOf(altHaystack, altNeedle)).isEqualTo(-1);
    System.arraycopy(altNeedle, 0, altHaystack, n - m, m);
    assertThat(Booleans.indexOf(altHaystack, altNeedle)).isEqualTo(n - m);
  }

  @GwtIncompatible // Large arrays would be slow under GWT/J2CL test timeouts.
  @AndroidIncompatible // Large arrays on slow Android emulators.
  public void testIndexOf_arrayTarget_linearTimeAdversarialPeriodicTwoWay() {
    int n = 1_000_004;
    int m = 250_000;
    boolean[] pattern = {false, true, false, false};
    boolean[] needle = repeatingBooleanPattern(pattern, m);
    boolean[] haystack = repeatingBooleanPattern(pattern, n);
    haystack[1] = false;
    haystack[250_001] = false;
    haystack[500_001] = false;
    haystack[750_001] = false;
    assertThat(Booleans.indexOf(haystack, needle, 0, 1_000_000)).isEqualTo(-1);
    assertThat(Booleans.indexOf(haystack, needle)).isEqualTo(750_004);
  }

  public void testIndexOf_arrays() {
    assertThat(Booleans.indexOf(EMPTY, false)).isEqualTo(-1);
    assertThat(Booleans.indexOf(ARRAY_FALSE, true)).isEqualTo(-1);
    assertThat(Booleans.indexOf(ARRAY_FALSE_FALSE, true)).isEqualTo(-1);
    assertThat(Booleans.indexOf(ARRAY_FALSE, false)).isEqualTo(0);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, false)).isEqualTo(0);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, true)).isEqualTo(1);
    assertThat(Booleans.indexOf(new boolean[] {false, false, true}, true)).isEqualTo(2);
  }

  public void testIndexOfIndexed() {
    assertThat(Booleans.indexOf(EMPTY, false, 0, 0)).isEqualTo(-1);
    assertThat(Booleans.indexOf(ARRAY_FALSE, true, 0, 1)).isEqualTo(-1);
    assertThat(Booleans.indexOf(ARRAY_FALSE_FALSE, true, 0, 2)).isEqualTo(-1);
    assertThat(Booleans.indexOf(ARRAY_FALSE, false, 0, 1)).isEqualTo(0);
    assertThat(Booleans.indexOf(ARRAY_FALSE, false, 0, 0)).isEqualTo(-1);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, false, 0, 2)).isEqualTo(0);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, false, 1, 2)).isEqualTo(-1);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, true, 0, 2)).isEqualTo(1);
    assertThat(Booleans.indexOf(ARRAY_FALSE_TRUE, true, 0, 1)).isEqualTo(-1);
    assertThat(Booleans.indexOf(new boolean[] {false, true, false, true}, true, 2, 4)).isEqualTo(3);
    assertThat(Booleans.indexOf(new boolean[] {true, true, true, true}, true, 1, 3)).isEqualTo(1);

    assertThrows(
        IndexOutOfBoundsException.class, () -> Booleans.indexOf(ARRAY_FALSE_TRUE, true, -1, 1));
    assertThrows(
        IndexOutOfBoundsException.class, () -> Booleans.indexOf(ARRAY_FALSE_TRUE, true, 0, 3));
    assertThrows(
        IndexOutOfBoundsException.class, () -> Booleans.indexOf(ARRAY_FALSE_TRUE, true, 2, 1));
  }

  public void testLastIndexOf() {
    assertThat(Booleans.lastIndexOf(EMPTY, false)).isEqualTo(-1);
    assertThat(Booleans.lastIndexOf(ARRAY_FALSE, true)).isEqualTo(-1);
    assertThat(Booleans.lastIndexOf(ARRAY_FALSE_FALSE, true)).isEqualTo(-1);
    assertThat(Booleans.lastIndexOf(ARRAY_FALSE, false)).isEqualTo(0);
    assertThat(Booleans.lastIndexOf(ARRAY_FALSE_TRUE, false)).isEqualTo(0);
    assertThat(Booleans.lastIndexOf(ARRAY_FALSE_TRUE, true)).isEqualTo(1);
    assertThat(Booleans.lastIndexOf(new boolean[] {false, true, true}, true)).isEqualTo(2);
  }

  public void testLastIndexOfIndexed() {
    assertThat(Booleans.lastIndexOf(EMPTY, false, 0, 0)).isEqualTo(-1);
    assertThat(Booleans.lastIndexOf(ARRAY_FALSE, true, 0, 1)).isEqualTo(-1);
    assertThat(Booleans.lastIndexOf(ARRAY_FALSE_FALSE, true, 0, 2)).isEqualTo(-1);
    assertThat(Booleans.lastIndexOf(ARRAY_FALSE, false, 0, 1)).isEqualTo(0);
    assertThat(Booleans.lastIndexOf(ARRAY_FALSE, false, 0, 0)).isEqualTo(-1);
    assertThat(Booleans.lastIndexOf(ARRAY_FALSE_TRUE, false, 0, 2)).isEqualTo(0);
    assertThat(Booleans.lastIndexOf(ARRAY_FALSE_TRUE, false, 1, 2)).isEqualTo(-1);
    assertThat(Booleans.lastIndexOf(ARRAY_FALSE_TRUE, true, 0, 2)).isEqualTo(1);
    assertThat(Booleans.lastIndexOf(ARRAY_FALSE_TRUE, true, 0, 1)).isEqualTo(-1);
    assertThat(Booleans.lastIndexOf(new boolean[] {false, true, false, true}, true, 0, 3))
        .isEqualTo(1);
    assertThat(Booleans.lastIndexOf(new boolean[] {true, true, true, true}, true, 1, 3))
        .isEqualTo(2);

    assertThrows(
        IndexOutOfBoundsException.class, () -> Booleans.lastIndexOf(ARRAY_FALSE_TRUE, true, -1, 1));
    assertThrows(
        IndexOutOfBoundsException.class, () -> Booleans.lastIndexOf(ARRAY_FALSE_TRUE, true, 0, 3));
    assertThrows(
        IndexOutOfBoundsException.class, () -> Booleans.lastIndexOf(ARRAY_FALSE_TRUE, true, 2, 1));
  }

  public void testConcat() {
    assertThat(Booleans.concat()).isEqualTo(EMPTY);
    assertThat(Booleans.concat(EMPTY)).isEqualTo(EMPTY);
    assertThat(Booleans.concat(EMPTY, EMPTY, EMPTY)).isEqualTo(EMPTY);
    assertThat(Booleans.concat(ARRAY_FALSE)).isEqualTo(ARRAY_FALSE);
    assertThat(Booleans.concat(ARRAY_FALSE)).isNotSameInstanceAs(ARRAY_FALSE);
    assertThat(Booleans.concat(EMPTY, ARRAY_FALSE, EMPTY)).isEqualTo(ARRAY_FALSE);
    assertThat(Booleans.concat(ARRAY_FALSE, ARRAY_FALSE, ARRAY_FALSE))
        .isEqualTo(new boolean[] {false, false, false});
    assertThat(Booleans.concat(ARRAY_FALSE, ARRAY_FALSE_TRUE))
        .isEqualTo(new boolean[] {false, false, true});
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

    boolean[][] arrays = new boolean[arraysDim1][];
    // it's shared to avoid using too much memory in tests
    boolean[] sharedArray = new boolean[arraysDim2];
    Arrays.fill(arrays, sharedArray);
    assertThrows(IllegalArgumentException.class, () -> Booleans.concat(arrays));
  }

  public void testEnsureCapacity() {
    assertThat(Booleans.ensureCapacity(EMPTY, 0, 1)).isSameInstanceAs(EMPTY);
    assertThat(Booleans.ensureCapacity(ARRAY_FALSE, 0, 1)).isSameInstanceAs(ARRAY_FALSE);
    assertThat(Booleans.ensureCapacity(ARRAY_FALSE, 1, 1)).isSameInstanceAs(ARRAY_FALSE);
    assertThat(Booleans.ensureCapacity(new boolean[] {true}, 2, 1))
        .isEqualTo(new boolean[] {true, false, false});
  }

  public void testEnsureCapacity_fail() {
    assertThrows(IllegalArgumentException.class, () -> Booleans.ensureCapacity(ARRAY_FALSE, -1, 1));
    assertThrows(IllegalArgumentException.class, () -> Booleans.ensureCapacity(ARRAY_FALSE, 1, -1));
  }

  public void testJoin() {
    assertThat(Booleans.join(",", EMPTY)).isEmpty();
    assertThat(Booleans.join(",", ARRAY_FALSE)).isEqualTo("false");
    assertThat(Booleans.join(",", false, true)).isEqualTo("false,true");
    assertThat(Booleans.join("", false, true, false)).isEqualTo("falsetruefalse");
  }

  public void testLexicographicalComparator() {
    List<boolean[]> ordered =
        asList(
            new boolean[] {},
            new boolean[] {false},
            new boolean[] {false, false},
            new boolean[] {false, true},
            new boolean[] {true},
            new boolean[] {true, false},
            new boolean[] {true, true},
            new boolean[] {true, true, true});

    Comparator<boolean[]> comparator = Booleans.lexicographicalComparator();
    testComparator(comparator, ordered);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testLexicographicalComparatorSerializable() {
    Comparator<boolean[]> comparator = Booleans.lexicographicalComparator();
    assertThat(reserialize(comparator)).isSameInstanceAs(comparator);
  }

  public void testReverse() {
    testReverse(new boolean[] {}, new boolean[] {});
    testReverse(new boolean[] {true}, new boolean[] {true});
    testReverse(new boolean[] {false, true}, new boolean[] {true, false});
    testReverse(new boolean[] {true, false, false}, new boolean[] {false, false, true});
    testReverse(new boolean[] {true, true, false, false}, new boolean[] {false, false, true, true});
  }

  private static void testReverse(boolean[] input, boolean[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Booleans.reverse(input);
    assertThat(input).isEqualTo(expectedOutput);
  }

  private static void testReverse(
      boolean[] input, int fromIndex, int toIndex, boolean[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Booleans.reverse(input, fromIndex, toIndex);
    assertThat(input).isEqualTo(expectedOutput);
  }

  public void testReverseIndexed() {
    testReverse(new boolean[] {}, 0, 0, new boolean[] {});
    testReverse(new boolean[] {true}, 0, 1, new boolean[] {true});
    testReverse(new boolean[] {false, true}, 0, 2, new boolean[] {true, false});
    testReverse(new boolean[] {true, false, false}, 0, 2, new boolean[] {false, true, false});
    testReverse(new boolean[] {true, false, false}, 0, 1, new boolean[] {true, false, false});
    testReverse(
        new boolean[] {true, true, false, false}, 1, 3, new boolean[] {true, false, true, false});
  }

  private static void testRotate(boolean[] input, int distance, boolean[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Booleans.rotate(input, distance);
    assertThat(input).isEqualTo(expectedOutput);
  }

  private static void testRotate(
      boolean[] input, int distance, int fromIndex, int toIndex, boolean[] expectedOutput) {
    input = Arrays.copyOf(input, input.length);
    Booleans.rotate(input, distance, fromIndex, toIndex);
    assertThat(input).isEqualTo(expectedOutput);
  }

  public void testRotate_emptyArray() {
    boolean[] empty = {};
    boolean[] expected = {};
    testRotate(empty, -1, expected);
    testRotate(empty, 0, expected);
    testRotate(empty, 1, expected);
  }

  public void testRotate_singleElementArray() {
    boolean[] single = {true};
    boolean[] expected = {true};
    testRotate(single, -2, expected);
    testRotate(single, -1, expected);
    testRotate(single, 0, expected);
    testRotate(single, 1, expected);
    testRotate(single, 2, expected);
  }

  public void testRotate_multiElementArray() {
    testRotate(new boolean[] {true, false}, -3, new boolean[] {false, true});
    testRotate(new boolean[] {true, false}, -1, new boolean[] {false, true});
    testRotate(new boolean[] {true, false}, -2, new boolean[] {true, false});
    testRotate(new boolean[] {true, false}, 0, new boolean[] {true, false});
    testRotate(new boolean[] {true, false}, 1, new boolean[] {false, true});
    testRotate(new boolean[] {true, false}, 2, new boolean[] {true, false});
    testRotate(new boolean[] {true, false}, 3, new boolean[] {false, true});

    testRotate(new boolean[] {true, false, true}, -5, new boolean[] {true, true, false});
    testRotate(new boolean[] {true, false, true}, -4, new boolean[] {false, true, true});
    testRotate(new boolean[] {true, false, true}, -3, new boolean[] {true, false, true});
    testRotate(new boolean[] {true, false, true}, -2, new boolean[] {true, true, false});
    testRotate(new boolean[] {true, false, true}, -1, new boolean[] {false, true, true});
    testRotate(new boolean[] {true, false, true}, 0, new boolean[] {true, false, true});
    testRotate(new boolean[] {true, false, true}, 1, new boolean[] {true, true, false});
    testRotate(new boolean[] {true, false, true}, 2, new boolean[] {false, true, true});
    testRotate(new boolean[] {true, false, true}, 3, new boolean[] {true, false, true});
    testRotate(new boolean[] {true, false, true}, 4, new boolean[] {true, true, false});
    testRotate(new boolean[] {true, false, true}, 5, new boolean[] {false, true, true});

    testRotate(
        new boolean[] {true, false, true, false}, -9, new boolean[] {false, true, false, true});
    testRotate(
        new boolean[] {true, false, true, false}, -5, new boolean[] {false, true, false, true});
    testRotate(
        new boolean[] {true, false, true, false}, -1, new boolean[] {false, true, false, true});
    testRotate(
        new boolean[] {true, false, true, false}, 0, new boolean[] {true, false, true, false});
    testRotate(
        new boolean[] {true, false, true, false}, 1, new boolean[] {false, true, false, true});
    testRotate(
        new boolean[] {true, false, true, false}, 5, new boolean[] {false, true, false, true});
    testRotate(
        new boolean[] {true, false, true, false}, 9, new boolean[] {false, true, false, true});

    testRotate(
        new boolean[] {true, false, true, false, true},
        -6,
        new boolean[] {false, true, false, true, true});
    testRotate(
        new boolean[] {true, false, true, false, true},
        -4,
        new boolean[] {true, true, false, true, false});
    testRotate(
        new boolean[] {true, false, true, false, true},
        -3,
        new boolean[] {false, true, true, false, true});
    testRotate(
        new boolean[] {true, false, true, false, true},
        -1,
        new boolean[] {false, true, false, true, true});
    testRotate(
        new boolean[] {true, false, true, false, true},
        0,
        new boolean[] {true, false, true, false, true});
    testRotate(
        new boolean[] {true, false, true, false, true},
        1,
        new boolean[] {true, true, false, true, false});
    testRotate(
        new boolean[] {true, false, true, false, true},
        3,
        new boolean[] {true, false, true, true, false});
    testRotate(
        new boolean[] {true, false, true, false, true},
        4,
        new boolean[] {false, true, false, true, true});
    testRotate(
        new boolean[] {true, false, true, false, true},
        6,
        new boolean[] {true, true, false, true, false});
  }

  public void testRotate_minValueDistance() {
    testRotate(
        new boolean[] {true, false, false}, Integer.MIN_VALUE, new boolean[] {false, true, false});
    testRotate(
        new boolean[] {false, true, false, false, true},
        Integer.MIN_VALUE,
        1,
        4,
        new boolean[] {false, false, true, false, true});
  }

  public void testRotateIndexed_emptyRange() {
    boolean[] empty = {};
    boolean[] expectedEmpty = {};
    testRotate(empty, 0, 0, 0, expectedEmpty);

    boolean[] single = {true};
    boolean[] expectedSingle = {true};
    testRotate(single, 1, 1, 1, expectedSingle);

    boolean[] array = {true, false, true};
    boolean[] expectedArray = {true, false, true};
    testRotate(array, 1, 1, 1, expectedArray);
    testRotate(array, -1, 2, 2, expectedArray);
  }

  public void testRotateIndexed_singleElementRange() {
    boolean[] single = {true};
    boolean[] expectedSingle = {true};
    testRotate(single, 0, 0, 1, expectedSingle);
    testRotate(single, 1, 0, 1, expectedSingle);

    boolean[] array = {true, false, true};
    boolean[] expectedArray = {true, false, true};
    testRotate(array, 1, 1, 2, expectedArray);
    testRotate(array, -1, 2, 3, expectedArray);
  }

  public void testRotateIndexed_multiElementRange() {
    // Rotate the central 5 elements, leaving the ends as-is
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        -6,
        1,
        6,
        new boolean[] {false, false, true, false, true, true, false});
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        -1,
        1,
        6,
        new boolean[] {false, false, true, false, true, true, false});
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        0,
        1,
        6,
        new boolean[] {false, true, false, true, false, true, false});
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        5,
        1,
        6,
        new boolean[] {false, true, false, true, false, true, false});
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        14,
        1,
        6,
        new boolean[] {false, false, true, false, true, true, false});

    // Rotate the first three elements
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        -2,
        0,
        3,
        new boolean[] {false, false, true, true, false, true, false});
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        -1,
        0,
        3,
        new boolean[] {true, false, false, true, false, true, false});
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        0,
        0,
        3,
        new boolean[] {false, true, false, true, false, true, false});
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        1,
        0,
        3,
        new boolean[] {false, false, true, true, false, true, false});
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        2,
        0,
        3,
        new boolean[] {true, false, false, true, false, true, false});

    // Rotate the last four elements
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        -6,
        3,
        7,
        new boolean[] {false, true, false, true, false, true, false});
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        -5,
        3,
        7,
        new boolean[] {false, true, false, false, true, false, true});
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        -4,
        3,
        7,
        new boolean[] {false, true, false, true, false, true, false});
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        -3,
        3,
        7,
        new boolean[] {false, true, false, false, true, false, true});
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        -2,
        3,
        7,
        new boolean[] {false, true, false, true, false, true, false});
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        -1,
        3,
        7,
        new boolean[] {false, true, false, false, true, false, true});
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        0,
        3,
        7,
        new boolean[] {false, true, false, true, false, true, false});
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        1,
        3,
        7,
        new boolean[] {false, true, false, false, true, false, true});
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        2,
        3,
        7,
        new boolean[] {false, true, false, true, false, true, false});
    testRotate(
        new boolean[] {false, true, false, true, false, true, false},
        3,
        3,
        7,
        new boolean[] {false, true, false, false, true, false, true});
  }

  public void testToArray() {
    // need explicit type parameter to avoid javac warning!?
    List<Boolean> none = Arrays.asList();
    assertThat(Booleans.toArray(none)).isEqualTo(EMPTY);

    List<Boolean> one = asList(false);
    assertThat(Booleans.toArray(one)).isEqualTo(ARRAY_FALSE);

    boolean[] array = {false, false, true};

    List<Boolean> three = asList(false, false, true);
    assertThat(Booleans.toArray(three)).isEqualTo(array);

    assertThat(Booleans.toArray(Booleans.asList(array))).isEqualTo(array);
  }

  public void testToArray_threadSafe() {
    // Only for booleans, we lengthen VALUES
    boolean[] VALUES = BooleansTest.VALUES;
    VALUES = Booleans.concat(VALUES, VALUES);

    for (int delta : new int[] {+1, 0, -1}) {
      for (int i = 0; i < VALUES.length; i++) {
        List<Boolean> list = Booleans.asList(VALUES).subList(0, i);
        Collection<Boolean> misleadingSize = misleadingSizeCollection(delta);
        misleadingSize.addAll(list);
        boolean[] arr = Booleans.toArray(misleadingSize);
        assertThat(arr).hasLength(i);
        for (int j = 0; j < i; j++) {
          assertThat(arr[j]).isEqualTo(VALUES[j]);
        }
      }
    }
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testToArray_withNull() {
    List<@Nullable Boolean> list = asList(false, true, null);
    assertThrows(NullPointerException.class, () -> Booleans.toArray(list));
  }

  @SuppressWarnings({"CollectionIsEmptyTruth", "CollectionIsNotEmptyTruth"})
  public void testAsListIsEmpty() {
    assertThat(Booleans.asList(EMPTY).isEmpty()).isTrue();
    assertThat(Booleans.asList(ARRAY_FALSE).isEmpty()).isFalse();
  }

  @SuppressWarnings("CollectionSizeTruth")
  public void testAsListSize() {
    assertThat(Booleans.asList(EMPTY).size()).isEqualTo(0);
    assertThat(Booleans.asList(ARRAY_FALSE).size()).isEqualTo(1);
    assertThat(Booleans.asList(ARRAY_FALSE_TRUE).size()).isEqualTo(2);
  }

  @SuppressWarnings("BooleanArrayIndexOfBoolean")
  public void testAsListIndexOf() {
    assertThat(Booleans.asList(EMPTY).indexOf((Object) "wrong type")).isEqualTo(-1);
    assertThat(Booleans.asList(EMPTY).indexOf(true)).isEqualTo(-1);
    assertThat(Booleans.asList(ARRAY_FALSE).indexOf(true)).isEqualTo(-1);
    assertThat(Booleans.asList(ARRAY_FALSE).indexOf(false)).isEqualTo(0);
    assertThat(Booleans.asList(ARRAY_FALSE_TRUE).indexOf(true)).isEqualTo(1);
  }

  public void testAsListLastIndexOf() {
    assertThat(Booleans.asList(EMPTY).lastIndexOf((Object) "wrong type")).isEqualTo(-1);
    assertThat(Booleans.asList(EMPTY).lastIndexOf(true)).isEqualTo(-1);
    assertThat(Booleans.asList(ARRAY_FALSE).lastIndexOf(true)).isEqualTo(-1);
    assertThat(Booleans.asList(ARRAY_FALSE_TRUE).lastIndexOf(true)).isEqualTo(1);
    assertThat(Booleans.asList(ARRAY_FALSE_FALSE).lastIndexOf(false)).isEqualTo(1);
  }

  @SuppressWarnings({"BooleanArrayContainsBoolean", "CollectionDoesNotContainTruth"})
  public void testAsListContains() {
    assertThat(Booleans.asList(EMPTY).contains((Object) "wrong type")).isFalse();
    assertThat(Booleans.asList(EMPTY).contains(true)).isFalse();
    assertThat(Booleans.asList(ARRAY_FALSE).contains(true)).isFalse();
    assertThat(Booleans.asList(ARRAY_TRUE).contains(true)).isTrue();
    assertThat(Booleans.asList(ARRAY_FALSE_TRUE).contains(false)).isTrue();
    assertThat(Booleans.asList(ARRAY_FALSE_TRUE).contains(true)).isTrue();
  }

  public void testAsListEquals() {
    assertThat(Booleans.asList(EMPTY).equals(ImmutableList.of())).isTrue();
    assertThat(Booleans.asList(ARRAY_FALSE).equals(Booleans.asList(ARRAY_FALSE))).isTrue();
    @SuppressWarnings("EqualsIncompatibleType")
    boolean listEqualsArray = Booleans.asList(ARRAY_FALSE).equals(ARRAY_FALSE);
    assertThat(listEqualsArray).isFalse();
    assertThat(Booleans.asList(ARRAY_FALSE).equals(null)).isFalse();
    assertThat(Booleans.asList(ARRAY_FALSE).equals(Booleans.asList(ARRAY_FALSE_TRUE))).isFalse();
    assertThat(Booleans.asList(ARRAY_FALSE_FALSE).equals(Booleans.asList(ARRAY_FALSE_TRUE)))
        .isFalse();
    assertEquals(1, Booleans.asList(ARRAY_FALSE_TRUE).lastIndexOf(true));
    List<Boolean> reference = Booleans.asList(ARRAY_FALSE);
    assertEquals(Booleans.asList(ARRAY_FALSE), reference);
    // Explicitly call `equals`; `assertEquals` might return fast
    assertThat(reference.equals(reference)).isTrue();
  }

  public void testAsListHashcode() {
    assertThat(Booleans.asList(EMPTY).hashCode()).isEqualTo(1);
    assertThat(Booleans.asList(ARRAY_FALSE).hashCode())
        .isEqualTo(Booleans.asList(ARRAY_FALSE).hashCode());
    List<Boolean> reference = Booleans.asList(ARRAY_FALSE);
    assertThat(reference.hashCode()).isEqualTo(Booleans.asList(ARRAY_FALSE).hashCode());
  }

  public void testAsListToString() {
    assertThat(Booleans.asList(ARRAY_FALSE).toString()).isEqualTo("[false]");
    assertThat(Booleans.asList(ARRAY_FALSE_TRUE).toString()).isEqualTo("[false, true]");
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testAsListSet() {
    List<Boolean> list = Booleans.asList(ARRAY_FALSE);
    assertThat(list.set(0, true)).isFalse();
    assertThat(list.set(0, false)).isTrue();
    assertThrows(NullPointerException.class, () -> list.set(0, null));
    assertThrows(IndexOutOfBoundsException.class, () -> list.set(1, true));
  }

  public void testCountTrue() {
    assertThat(Booleans.countTrue()).isEqualTo(0);
    assertThat(Booleans.countTrue(false)).isEqualTo(0);
    assertThat(Booleans.countTrue(true)).isEqualTo(1);
    assertThat(Booleans.countTrue(false, true, false, true, false, true)).isEqualTo(3);
    assertThat(Booleans.countTrue(false, false, true, false, false)).isEqualTo(1);
  }

  @J2ktIncompatible
  @GwtIncompatible // NullPointerTester
  public void testNulls() {
    new NullPointerTester().testAllPublicStaticMethods(Booleans.class);
  }

  private static boolean[] steppedBooleanArray(int length) {
    boolean[] array = new boolean[length];
    for (int i = 0; i < array.length; i++) {
      array[i] = (i % 7) == 0;
    }
    return array;
  }

  private static boolean[] filledBooleanArray(int length, boolean value) {
    boolean[] array = new boolean[length];
    Arrays.fill(array, value);
    return array;
  }

  private static boolean[] repeatingBooleanPattern(boolean[] pattern, int length) {
    boolean[] result = new boolean[length];
    for (int i = 0; i < length; i++) {
      result[i] = pattern[i % pattern.length];
    }
    return result;
  }

  private static int naiveIndexOf(boolean[] array, boolean[] target, int fromIndex, int toIndex) {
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
