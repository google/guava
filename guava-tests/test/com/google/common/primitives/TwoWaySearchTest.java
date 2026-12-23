/*
 * Copyright (C) 2026 The Guava Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */

package com.google.common.primitives;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.primitives.TwoWaySearch.ElementMatcher;
import com.google.common.primitives.TwoWaySearch.TargetComparator;
import java.util.Arrays;
import junit.framework.TestCase;
import org.jspecify.annotations.NullMarked;

/** Unit tests for {@link TwoWaySearch}. */
@NullMarked
@GwtCompatible
public class TwoWaySearchTest extends TestCase {

  private static final int[] EMPTY = {};

  private static final TargetComparator<int[]> FAILING_COMPARATOR =
      (target, i, j) -> {
        throw new AssertionError("targetComparator should not be called");
      };

  private static final ElementMatcher<int[]> FAILING_MATCHER =
      (array, arrayIndex, target, targetIndex) -> {
        throw new AssertionError("elementMatcher should not be called");
      };

  private static final int[] periodicTarget = {0, 0, 1, 0, 0, 1, 0, 0}; // c=2, p=3, periodic=true
  private static final int[] nonPeriodicTarget = {1, 0}; // c=1, p=1, periodic=false, twShift=2

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_nullArrayAtZeroBounds_throwsNullPointerException() {
    assertThrows(
        NullPointerException.class,
        () ->
            TwoWaySearch.indexOf(
                (int[]) null, 0, 0, EMPTY, 0, FAILING_COMPARATOR, FAILING_MATCHER));
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_nullTargetAtZeroBounds_throwsNullPointerException() {
    assertThrows(
        NullPointerException.class,
        () ->
            TwoWaySearch.indexOf(
                EMPTY, 0, 0, (int[]) null, 0, FAILING_COMPARATOR, FAILING_MATCHER));
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_nullTargetComparatorAtZeroBounds_throwsNullPointerException() {
    assertThrows(
        NullPointerException.class,
        () ->
            TwoWaySearch.indexOf(
                EMPTY, 0, 0, EMPTY, 0, (TargetComparator<int[]>) null, FAILING_MATCHER));
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_nullElementMatcherAtZeroBounds_throwsNullPointerException() {
    assertThrows(
        NullPointerException.class,
        () ->
            TwoWaySearch.indexOf(
                EMPTY, 0, 0, EMPTY, 0, FAILING_COMPARATOR, (ElementMatcher<int[]>) null));
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_nullTargetComparatorWithInvalidBounds_throwsNullPointerException() {
    assertThrows(
        NullPointerException.class,
        () ->
            TwoWaySearch.indexOf(
                EMPTY, -1, -2, EMPTY, -3, (TargetComparator<int[]>) null, FAILING_MATCHER));
  }

  @SuppressWarnings("nullness") // test of a bogus call
  public void testIndexOf_nullElementMatcherWithInvalidBounds_throwsNullPointerException() {
    assertThrows(
        NullPointerException.class,
        () ->
            TwoWaySearch.indexOf(
                EMPTY, -1, -2, EMPTY, -3, FAILING_COMPARATOR, (ElementMatcher<int[]>) null));
  }

  public void testIndexOf_negativeFromIndex_throwsIllegalArgumentException() {
    assertThrows(
        IllegalArgumentException.class,
        () -> TwoWaySearch.indexOf(EMPTY, -1, 5, EMPTY, 2, FAILING_COMPARATOR, FAILING_MATCHER));
  }

  public void testIndexOf_toIndexLessThanFromIndexWithEmptyTarget_throwsIllegalArgumentException() {
    assertThrows(
        IllegalArgumentException.class,
        () -> TwoWaySearch.indexOf(EMPTY, 5, 2, EMPTY, 0, FAILING_COMPARATOR, FAILING_MATCHER));
  }

  public void
      testIndexOf_toIndexLessThanFromIndexOverflowingSubtraction_throwsIllegalArgumentException() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            TwoWaySearch.indexOf(
                EMPTY, 10, Integer.MIN_VALUE, EMPTY, 2, FAILING_COMPARATOR, FAILING_MATCHER));
  }

  public void testIndexOf_negativeTargetLength_throwsIllegalArgumentException() {
    assertThrows(
        IllegalArgumentException.class,
        () -> TwoWaySearch.indexOf(EMPTY, 0, 5, EMPTY, -1, FAILING_COMPARATOR, FAILING_MATCHER));
  }

  public void testIndexOf_emptyTargetInEmptyRange_returnsFromIndex() {
    assertThat(TwoWaySearch.indexOf(EMPTY, 3, 3, EMPTY, 0, FAILING_COMPARATOR, FAILING_MATCHER))
        .isEqualTo(3);
  }

  public void testIndexOf_emptyTargetInNonEmptyRange_returnsFromIndex() {
    assertThat(TwoWaySearch.indexOf(EMPTY, 2, 7, EMPTY, 0, FAILING_COMPARATOR, FAILING_MATCHER))
        .isEqualTo(2);
  }

  public void testIndexOf_rangeShorterThanTarget_returnsMinusOne() {
    assertThat(TwoWaySearch.indexOf(EMPTY, 2, 5, EMPTY, 4, FAILING_COMPARATOR, FAILING_MATCHER))
        .isEqualTo(-1);
  }

  public void testIndexOf_singleElementTargetAtRangeStart_matchesWithoutComparator() {
    int[] array = {7, 9, 4, 9};
    int[] target = {9};
    assertThat(searchWithBoundsChecks(array, target, 1, 4, FAILING_COMPARATOR)).isEqualTo(1);
  }

  public void testIndexOf_singleElementTargetAtRangeMiddle_matchesWithoutComparator() {
    int[] array = {7, 3, 9, 4};
    int[] target = {9};
    assertThat(searchWithBoundsChecks(array, target, 1, 4, FAILING_COMPARATOR)).isEqualTo(2);
  }

  public void testIndexOf_singleElementTargetAtRangeEnd_matchesWithoutComparator() {
    int[] array = {7, 3, 4, 9};
    int[] target = {9};
    assertThat(searchWithBoundsChecks(array, target, 1, 4, FAILING_COMPARATOR)).isEqualTo(3);
  }

  public void testIndexOf_singleElementTargetAbsentInRange_returnsMinusOneWithoutComparator() {
    int[] array = {9, 3, 4, 9};
    int[] target = {9};
    assertThat(searchWithBoundsChecks(array, target, 1, 3, FAILING_COMPARATOR)).isEqualTo(-1);
  }

  public void testIndexOf_extremeComparatorNonPeriodicReverseMaxSuffix_matches() {
    int[] array = {1, 1, 0};
    int[] target = {1, 0};
    assertThat(
            searchWithBoundsChecks(
                array, target, 0, array.length, (t, i, j) -> extremeCompare(t[i], t[j])))
        .isEqualTo(1);
  }

  public void testIndexOf_extremeComparatorPeriodicReverseMaxSuffix_matches() {
    int[] array = {0, 0, 1, 1, 0, 1};
    int[] target = {1, 0, 1};
    assertThat(
            searchWithBoundsChecks(
                array, target, 0, array.length, (t, i, j) -> extremeCompare(t[i], t[j])))
        .isEqualTo(3);
  }

  public void testIndexOf_extremeComparatorNonPeriodicForwardMaxSuffix_matches() {
    int[] array = {0, 0, 1};
    int[] target = {0, 1};
    assertThat(
            searchWithBoundsChecks(
                array, target, 0, array.length, (t, i, j) -> extremeCompare(t[i], t[j])))
        .isEqualTo(1);
  }

  public void testIndexOf_extremeComparatorPeriodicForwardMaxSuffix_matches() {
    int[] array = {1, 1, 0, 0, 1, 0};
    int[] target = {0, 1, 0};
    assertThat(
            searchWithBoundsChecks(
                array, target, 0, array.length, (t, i, j) -> extremeCompare(t[i], t[j])))
        .isEqualTo(3);
  }

  public void testIndexOf_periodicLeftHalfMismatch_advancesByPeriodAndReusesMemory() {
    // At j = 0, right half [2..7] matches and left half fails at array[0] = 9, shifting j += 3
    // with memory = 5 >= c = 2 so j = 3 matches via the c <= memory shortcut.
    int[] array = {9, 0, 1, 0, 0, 1, 0, 0, 1, 0, 0};
    assertThat(searchInts(array, periodicTarget, 0, array.length)).isEqualTo(3);
  }

  public void testIndexOf_periodicRightHalfMismatchAfterMemory_resetsMemory() {
    // At j = 0, left-half mismatch sets j = 3, memory = 5. At j = 3, right-half mismatch at
    // array[8] = 9 resets memory = 0 and shifts to j = 7, where array[8] = 9 must fail left half.
    int[] array = {9, 0, 1, 0, 0, 1, 0, 0, 9, 1, 0, 0, 1, 0, 0};
    assertThat(searchInts(array, periodicTarget, 0, array.length)).isEqualTo(-1);
  }

  public void testIndexOf_nonPeriodicLeftHalfMismatch_advancesByMaxHalfPlusOne() {
    // target has c = 2, p = 3, periodic = false, twShift = max(2, 3) + 1 = 4.
    int[] target = {0, 1, 2, 2, 0};
    int[] array = {9, 1, 2, 2, 0, 1, 2, 2, 0};
    assertThat(searchInts(array, target, 0, array.length)).isEqualTo(4);
  }

  public void testIndexOf_nonPeriodicLeftHalfMismatch_doesNotReuseMemory() {
    // target has c = 2, p = 3, periodic = false, twShift = 4. At j = 0, left half fails and shifts
    // to j = 4. If memory were erroneously set to 5 - 4 = 1, the check at j = 4 would skip
    // array[4] != target[0] and falsely return 4.
    int[] target = {1, 0, 2, 2, 0};
    int[] array = {9, 0, 2, 2, 0, 0, 2, 2, 0};
    assertThat(searchInts(array, target, 0, array.length)).isEqualTo(-1);
  }

  public void testIndexOf_rightHalfMismatch_advancesByMismatchOffsetPlusOne() {
    // target has c = 1; at j = 0, i = 1 matches and i = 2 mismatches, shifting j += 2 - 1 + 1 = 2.
    int[] target = {0, 2, 1, 0};
    int[] array = {0, 2, 0, 2, 1, 0};
    assertThat(searchInts(array, target, 0, array.length)).isEqualTo(2);
  }

  public void testIndexOf_overlappingOccurrences_returnsLowestIndexInSubrange() {
    int[] target = {1, 2, 1, 2, 1};
    int[] array = {1, 2, 1, 2, 1, 2, 1, 2, 1};
    assertThat(searchInts(array, target, 1, array.length)).isEqualTo(2);
  }

  public void testIndexOf_periodicLeftHalfMismatches_usesLinearElementComparisons() {
    int[] pattern = {4, 3, 1, 2};
    int targetLength = 100;
    int arrayLength = 1004;
    int[] target = repeatingPattern(pattern, targetLength);
    int[] array = repeatingPattern(pattern, arrayLength);
    for (int i = 1; i < arrayLength - targetLength; i += targetLength) {
      array[i] = 9;
    }

    int[] comparisons = new int[1];
    int result =
        TwoWaySearch.indexOf(
            array,
            0,
            arrayLength,
            target,
            targetLength,
            (t, i, j) -> Integer.compare(t[i], t[j]),
            (a, arrayIndex, t, targetIndex) -> {
              comparisons[0]++;
              return a[arrayIndex] == t[targetIndex];
            });

    assertThat(result).isEqualTo(904);
    assertThat(comparisons[0]).isAtMost(arrayLength + targetLength);
  }

  public void testIndexOf_nearMaxIntPeriodicTarget_matchesAtLimit() {
    int[] backing = backingEndingWith(periodicTarget);
    assertThat(searchNearMaxInt(backing, periodicTarget))
        .isEqualTo(Integer.MAX_VALUE - periodicTarget.length);
  }

  public void testIndexOf_nearMaxIntPeriodicTarget_rightHalfMismatchAtLimitReturnsMinusOne() {
    int[] backing = backingEndingWith(periodicTarget);
    backing[backing.length - 1] = 8;
    assertThat(searchNearMaxInt(backing, periodicTarget)).isEqualTo(-1);
  }

  public void testIndexOf_nearMaxIntPeriodicTarget_leftHalfMismatchAtLimitReturnsMinusOne() {
    int[] backing = backingEndingWith(periodicTarget);
    backing[backing.length - periodicTarget.length] = 8;
    assertThat(searchNearMaxInt(backing, periodicTarget)).isEqualTo(-1);
  }

  public void testIndexOf_nearMaxIntNonPeriodicTarget_matchesAtLimit() {
    int[] backing = backingEndingWith(nonPeriodicTarget);
    assertThat(searchNearMaxInt(backing, nonPeriodicTarget))
        .isEqualTo(Integer.MAX_VALUE - nonPeriodicTarget.length);
  }

  public void testIndexOf_nearMaxIntNonPeriodicTarget_rightHalfMismatchAtLimitReturnsMinusOne() {
    int[] backing = backingEndingWith(nonPeriodicTarget);
    backing[backing.length - 1] = 8;
    assertThat(searchNearMaxInt(backing, nonPeriodicTarget)).isEqualTo(-1);
  }

  public void testIndexOf_nearMaxIntNonPeriodicTarget_leftHalfMismatchAtLimitReturnsMinusOne() {
    int[] backing = backingEndingWith(nonPeriodicTarget);
    backing[backing.length - nonPeriodicTarget.length] = 8;
    assertThat(searchNearMaxInt(backing, nonPeriodicTarget)).isEqualTo(-1);
  }

  public void testIndexOf_nearMaxIntConstantTarget_rightHalfMismatchAtLimitReturnsMinusOne() {
    // c = 0, m = 2: right-half mismatch at i = 1 at limit = MAX_VALUE - 2 advances j to MAX_VALUE.
    int[] target = {1, 1};
    int[] backing = backingEndingWith(target);
    backing[backing.length - 1] = 8;
    assertThat(searchNearMaxInt(backing, target)).isEqualTo(-1);
  }

  private static int searchInts(int[] array, int[] target, int fromIndex, int toIndex) {
    return searchWithBoundsChecks(
        array, target, fromIndex, toIndex, (t, i, j) -> Integer.compare(t[i], t[j]));
  }

  private static int searchNearMaxInt(int[] backing, int[] target) {
    int base = Integer.MAX_VALUE - backing.length;
    return searchWithBoundsChecks(
        backing, base, target, base, Integer.MAX_VALUE, (t, i, j) -> Integer.compare(t[i], t[j]));
  }

  private static int searchWithBoundsChecks(
      int[] array, int[] target, int fromIndex, int toIndex, TargetComparator<int[]> comparator) {
    return searchWithBoundsChecks(
        array, /* baseOffset= */ 0, target, fromIndex, toIndex, comparator);
  }

  private static int searchWithBoundsChecks(
      int[] backing,
      int baseOffset,
      int[] target,
      int fromIndex,
      int toIndex,
      TargetComparator<int[]> comparator) {
    return TwoWaySearch.indexOf(
        backing,
        fromIndex,
        toIndex,
        target,
        target.length,
        (t, i, j) -> {
          assertThat(t).isSameInstanceAs(target);
          assertThat(i).isAtLeast(0);
          assertThat(i).isLessThan(target.length);
          assertThat(j).isAtLeast(0);
          assertThat(j).isLessThan(target.length);
          return comparator.compare(t, i, j);
        },
        (a, arrayIndex, t, targetIndex) -> {
          assertThat(a).isSameInstanceAs(backing);
          assertThat(t).isSameInstanceAs(target);
          assertThat(arrayIndex).isAtLeast(fromIndex);
          assertThat(arrayIndex).isLessThan(toIndex);
          assertThat(targetIndex).isAtLeast(0);
          assertThat(targetIndex).isLessThan(target.length);
          return a[arrayIndex - baseOffset] == t[targetIndex];
        });
  }

  private static int[] backingEndingWith(int[] target) {
    int[] backing = filledArray(32, 9);
    System.arraycopy(target, 0, backing, backing.length - target.length, target.length);
    return backing;
  }

  // Returns Integer.MIN_VALUE / Integer.MAX_VALUE to verify maximalSuffix never negates cmp.
  private static int extremeCompare(int a, int b) {
    if (a < b) {
      return Integer.MIN_VALUE;
    } else if (a > b) {
      return Integer.MAX_VALUE;
    } else {
      return 0;
    }
  }

  private static int[] filledArray(int length, int value) {
    int[] array = new int[length];
    Arrays.fill(array, value);
    return array;
  }

  private static int[] repeatingPattern(int[] pattern, int length) {
    int[] result = new int[length];
    for (int i = 0; i < length; i++) {
      result[i] = pattern[i % pattern.length];
    }
    return result;
  }
}
