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

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.annotations.GwtCompatible;

/**
 * Crochemore-Perrin Two-Way subsequence search over arbitrary indexed sequences in worst-case
 * {@code O((toIndex - fromIndex) + targetLength)} time and {@code O(1)} auxiliary space.
 */
@GwtCompatible
final class TwoWaySearch {
  /**
   * Total preorder comparator over elements of the search target.
   *
   * <p>Implementations must define a total preorder on {@code [0, targetLength)} such that {@code
   * compare(target, i, j) == 0} if and only if {@code target[i]} and {@code target[j]} match the
   * exact same array elements under {@link ElementMatcher}. In particular, floating-point callers
   * must reject {@code NaN} in {@code target} before calling {@link #indexOf} and must treat {@code
   * -0.0} and {@code +0.0} as equal (rather than using {@link Float#compare} or {@link
   * Double#compare}).
   */
  @FunctionalInterface
  interface TargetComparator<A> {
    /**
     * Compares {@code target[i]} and {@code target[j]}, returning a negative integer, zero, or a
     * positive integer as {@code target[i]} is less than, equal to, or greater than {@code
     * target[j]}.
     */
    int compare(A target, int i, int j);
  }

  /** Tests whether an element in the searched array equals an element in the search target. */
  @FunctionalInterface
  interface ElementMatcher<A> {
    /** Returns {@code true} if {@code array[arrayIndex]} equals {@code target[targetIndex]}. */
    boolean matches(A array, int arrayIndex, A target, int targetIndex);
  }

  /**
   * Returns the lowest index {@code i} in {@code [fromIndex, toIndex - targetLength]} such that
   * {@code elementMatcher.matches(array, i + k, target, k)} holds for all {@code 0 <= k <
   * targetLength}, or {@code -1} if no such index exists.
   *
   * <p>The {@code array} and {@code target} containers are passed through to {@code
   * targetComparator} and {@code elementMatcher} so callers can pass non-capturing lambdas with
   * zero per-call allocation.
   *
   * <p>Requires {@code targetComparator} to form a total preorder over {@code [0, targetLength)}
   * whose zero equivalence agrees with {@code elementMatcher} (two target indices compare equal iff
   * they match the exact same array elements).
   *
   * @throws IllegalArgumentException if {@code fromIndex < 0}, {@code toIndex < fromIndex}, or
   *     {@code targetLength < 0}
   */
  static <A> int indexOf(
      A array,
      int fromIndex,
      int toIndex,
      A target,
      int targetLength,
      TargetComparator<A> targetComparator,
      ElementMatcher<A> elementMatcher) {
    checkNotNull(array);
    checkNotNull(target);
    checkNotNull(targetComparator);
    checkNotNull(elementMatcher);
    checkArgument(fromIndex >= 0, "fromIndex (%s) must not be negative", fromIndex);
    checkArgument(
        toIndex >= fromIndex,
        "toIndex (%s) must not be less than fromIndex (%s)",
        toIndex,
        fromIndex);
    checkArgument(targetLength >= 0, "targetLength (%s) must not be negative", targetLength);
    if (targetLength == 0) {
      return fromIndex;
    } else if (toIndex - fromIndex < targetLength) {
      return -1;
    } else {
      int limit = toIndex - targetLength;

      // Crochemore-Perrin critical factorization: the later of the maximal suffixes under the
      // forward and reverse orders splits target into [0, c) and [c, targetLength), where p is the
      // period of [c, targetLength).
      long s1 = maximalSuffix(target, targetLength, targetComparator, /* reverseOrder= */ false);
      long s2 = maximalSuffix(target, targetLength, targetComparator, /* reverseOrder= */ true);
      long factor = ((int) (s1 >>> 32) > (int) (s2 >>> 32)) ? s1 : s2;
      int c = (int) (factor >>> 32);
      int p = (int) factor;
      // When c == 0, targetRangeEquals checks 0 elements (true), and the search loop always
      // returns on right-half match since c <= memory (0 <= 0) without shifting.
      boolean periodic = targetRangeEquals(target, targetComparator, 0, p, c);
      int twShift = periodic ? p : Math.max(c, targetLength - c) + 1;

      int memory = 0;
      int j = fromIndex;
      while (j <= limit) {
        int i = Math.max(c, memory);
        while (i < targetLength && elementMatcher.matches(array, j + i, target, i)) {
          i++;
        }
        if (i < targetLength) {
          j += i - c + 1;
          memory = 0;
        } else if (c <= memory
            || rangeMatches(array, target, elementMatcher, j + memory, memory, c - memory)) {
          return j;
        } else {
          j += twShift;
          // Only a periodic prefix guarantees target[0 .. targetLength - twShift) matches the
          // suffix just verified at the shifted j; non-periodic shifts must leave memory == 0.
          if (periodic) {
            memory = targetLength - twShift;
          }
        }
      }
      return -1;
    }
  }

  /**
   * Computes the lexicographically maximal suffix of {@code target} under {@code targetComparator}
   * (or its reverse) in {@code O(targetLength)} time and {@code O(1)} space. Packs {@code (start <<
   * 32) | period} into a {@code long} to avoid allocation.
   */
  private static <A> long maximalSuffix(
      A target, int targetLength, TargetComparator<A> targetComparator, boolean reverseOrder) {
    int maxSuffix = -1;
    int j = 0;
    int k = 1;
    int p = 1;
    while (k < targetLength - j) {
      int cmp = targetComparator.compare(target, j + k, maxSuffix + k);
      boolean less = reverseOrder ? (cmp > 0) : (cmp < 0);
      if (less) {
        j += k;
        k = 1;
        p = j - maxSuffix;
      } else if (cmp == 0) {
        if (k != p) {
          k++;
        } else {
          j += p;
          k = 1;
        }
      } else {
        maxSuffix = j;
        j = maxSuffix + 1;
        k = 1;
        p = 1;
      }
    }
    return (((long) (maxSuffix + 1)) << 32) | (p & 0xFFFF_FFFFL);
  }

  private static <A> boolean targetRangeEquals(
      A target, TargetComparator<A> targetComparator, int aOff, int bOff, int len) {
    for (int i = 0; i < len; i++) {
      if (targetComparator.compare(target, aOff + i, bOff + i) != 0) {
        return false;
      }
    }
    return true;
  }

  private static <A> boolean rangeMatches(
      A array, A target, ElementMatcher<A> elementMatcher, int arrayOff, int targetOff, int len) {
    for (int i = 0; i < len; i++) {
      if (!elementMatcher.matches(array, arrayOff + i, target, targetOff + i)) {
        return false;
      }
    }
    return true;
  }

  private TwoWaySearch() {}
}
