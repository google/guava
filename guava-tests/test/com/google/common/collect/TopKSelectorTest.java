/*
 * Copyright (C) 2014 The Guava Authors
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

import static com.google.common.collect.Collections2.permutations;
import static com.google.common.truth.Truth.assertThat;
import static java.util.Collections.nCopies;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.math.IntMath;
import com.google.common.primitives.Ints;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import org.jspecify.annotations.NullUnmarked;
import org.jspecify.annotations.Nullable;
import org.junit.Test;

/**
 * Tests for {@code TopKSelector}.
 *
 * @author Louis Wasserman
 */
@GwtCompatible
@NullUnmarked
public class TopKSelectorTest {

  @Test
  public void testNegativeK() {
    assertThrows(IllegalArgumentException.class, () -> TopKSelector.<String>least(-1));
    assertThrows(IllegalArgumentException.class, () -> TopKSelector.<String>greatest(-1));
    assertThrows(IllegalArgumentException.class, () -> TopKSelector.least(-1, Ordering.natural()));
    assertThrows(
        IllegalArgumentException.class, () -> TopKSelector.greatest(-1, Ordering.natural()));
  }

  @Test
  public void testZeroK() {
    TopKSelector<Integer> top = TopKSelector.least(0);
    for (int i = 0; i < 10; i++) {
      top.offer(i);
    }
    assertThat(top.topK()).isEmpty();
  }

  @Test
  public void testNoElementsOffered() {
    TopKSelector<Integer> top = TopKSelector.least(10);
    assertThat(top.topK()).isEmpty();
  }

  @Test
  public void testOfferedFewerThanK() {
    TopKSelector<Integer> top = TopKSelector.least(10);
    top.offer(3);
    top.offer(5);
    top.offer(2);
    assertThat(top.topK()).containsExactly(2, 3, 5).inOrder();
  }

  @Test
  public void testOfferedKPlusOne() {
    for (List<Integer> list : permutations(Ints.asList(1, 2, 3, 4, 5))) {
      TopKSelector<Integer> top = TopKSelector.least(4);
      top.offerAll(list);
      assertThat(top.topK()).containsExactly(1, 2, 3, 4).inOrder();
    }
  }

  @Test
  public void testOfferedThreeK() {
    for (List<Integer> list : permutations(Ints.asList(1, 2, 3, 4, 5, 6))) {
      TopKSelector<Integer> top = TopKSelector.least(2);
      top.offerAll(list);
      assertThat(top.topK()).containsExactly(1, 2).inOrder();
    }
  }

  @Test
  public void testDifferentComparator() {
    TopKSelector<String> top = TopKSelector.least(3, String.CASE_INSENSITIVE_ORDER);
    top.offerAll(ImmutableList.of("a", "B", "c", "D", "e", "F"));
    assertThat(top.topK()).containsExactly("a", "B", "c").inOrder();
  }

  @Test
  public void testWorstCase() {
    int n = 2000000;
    int k = 200000;
    long[] compareCalls = {0};
    Comparator<Integer> cmp =
        new Comparator<Integer>() {
          @Override
          public int compare(Integer o1, Integer o2) {
            compareCalls[0]++;
            return o1.compareTo(o2);
          }
        };
    TopKSelector<Integer> top = TopKSelector.least(k, cmp);
    top.offer(1);
    for (int i = 1; i < n; i++) {
      top.offer(0);
    }
    assertThat(top.topK()).containsExactlyElementsIn(nCopies(k, 0));
    assertThat(compareCalls[0]).isAtMost(10L * n * IntMath.log2(k, RoundingMode.CEILING));
  }

  @Test
  public void testExceedMaxIteration() {
    /*
     * Bug #5692 occurred when TopKSelector called Arrays.sort incorrectly.
     */
    TopKSelector<Integer> top = TopKSelector.least(7);
    top.offerAll(Ints.asList(5, 7, 6, 2, 4, 3, 1, 0, 0, 0, 0, 0, 0, 0));
    assertThat(top.topK()).isEqualTo(Ints.asList(0, 0, 0, 0, 0, 0, 0));
  }

  @Test
  public void testLargeKSmallInputDoesNotOom() {
    for (int k :
        new int[] {
          1_000_000_000, Integer.MAX_VALUE / 2, Integer.MAX_VALUE / 2 + 1, Integer.MAX_VALUE
        }) {
      TopKSelector<Integer> empty = TopKSelector.least(k);
      assertThat(empty.topK()).isEmpty();

      TopKSelector<Integer> least = TopKSelector.least(k);
      least.offerAll(ImmutableList.of(3, 1, 4, 1, 5));
      assertThat(least.topK()).containsExactly(1, 1, 3, 4, 5).inOrder();

      TopKSelector<Integer> greatest = TopKSelector.greatest(k);
      greatest.offerAll(ImmutableList.of(3, 1, 4, 1, 5));
      assertThat(greatest.topK()).containsExactly(5, 4, 3, 1, 1).inOrder();

      TopKSelector<Integer> leastResized = TopKSelector.least(k);
      ContiguousSet<Integer> twentyFive = ContiguousSet.closedOpen(0, 25);
      leastResized.offerAll(twentyFive.asList().reverse());
      assertThat(leastResized.topK()).containsExactlyElementsIn(twentyFive).inOrder();
    }
  }

  @Test
  public void testOfferedMany_variousOrders() {
    int k = 50;
    int n = 500;
    TopKSelector<Integer> ascending = TopKSelector.least(k);
    TopKSelector<Integer> descending = TopKSelector.least(k);
    TopKSelector<Integer> permuted = TopKSelector.least(k);
    for (int i = 0; i < n; i++) {
      ascending.offer(i);
      descending.offer(n - 1 - i);
      // 37 is coprime to n (500), so (i * 37) % n visits every element in [0, n) once.
      permuted.offer((i * 37) % n);
    }
    ContiguousSet<Integer> expected = ContiguousSet.closedOpen(0, k);
    assertThat(ascending.topK()).containsExactlyElementsIn(expected).inOrder();
    assertThat(descending.topK()).containsExactlyElementsIn(expected).inOrder();
    assertThat(permuted.topK()).containsExactlyElementsIn(expected).inOrder();
  }

  @Test
  public void testOfferAfterTopK() {
    TopKSelector<Integer> top = TopKSelector.least(3);
    assertThat(top.topK()).isEmpty();
    top.offer(5);
    top.offer(2);
    assertThat(top.topK()).containsExactly(2, 5).inOrder();
    top.offer(4);
    top.offer(1);
    assertThat(top.topK()).containsExactly(1, 2, 4).inOrder();
    top.offer(0);
    assertThat(top.topK()).containsExactly(0, 1, 2).inOrder();
  }

  @Test
  public void testOfferAfterTopK_largerK() {
    int k = 20;
    TopKSelector<Integer> top = TopKSelector.least(k);
    assertThat(top.topK()).isEmpty();
    top.offerAll(ContiguousSet.closedOpen(45, 55));
    assertThat(top.topK()).containsExactlyElementsIn(ContiguousSet.closedOpen(45, 55)).inOrder();
    top.offerAll(ContiguousSet.closedOpen(25, 45));
    assertThat(top.topK()).containsExactlyElementsIn(ContiguousSet.closedOpen(25, 45)).inOrder();
    top.offerAll(ContiguousSet.closedOpen(0, 25));
    assertThat(top.topK()).containsExactlyElementsIn(ContiguousSet.closedOpen(0, 20)).inOrder();
  }

  @Test
  public void testNullElements() {
    TopKSelector<@Nullable Integer> top =
        TopKSelector.<@Nullable Integer>least(3, Ordering.<Integer>natural().nullsFirst());
    top.offer(3);
    top.offer(null);
    top.offer(1);
    top.offer(2);
    assertThat(top.topK()).containsExactly(null, 1, 2).inOrder();
  }

  @Test
  public void testNullElementsLargeK() {
    TopKSelector<@Nullable Integer> largeK =
        TopKSelector.<@Nullable Integer>least(
            Integer.MAX_VALUE, Ordering.<Integer>natural().nullsLast());
    largeK.offer(2);
    largeK.offer(null);
    largeK.offer(1);
    assertThat(largeK.topK()).containsExactly(1, 2, null).inOrder();
  }

  @Test
  public void testExpandedBufferCapacity_clampsToMaxArraySizeBeforeOverflow() {
    // Regression test: expandedCapacity(1_431_655_765, 1_431_655_766) overflows int to MAX_VALUE,
    // which must clamp to Integer.MAX_VALUE - 8 while minCapacity <= Integer.MAX_VALUE - 8.
    assertThat(TopKSelector.expandedBufferCapacity(1_431_655_765, 1_431_655_766, Integer.MAX_VALUE))
        .isEqualTo(Integer.MAX_VALUE - 8);
  }

  @Test
  public void testExpandedBufferCapacity_growsPastMaxArraySizeWhenMinCapacityRequiresIt() {
    assertThat(
            TopKSelector.expandedBufferCapacity(
                Integer.MAX_VALUE - 8, Integer.MAX_VALUE - 7, Integer.MAX_VALUE))
        .isEqualTo(Integer.MAX_VALUE);
  }

  @Test
  public void testExpandedBufferCapacity_capsAtMaxBufferSizePastMaxArraySize() {
    assertThat(
            TopKSelector.expandedBufferCapacity(
                Integer.MAX_VALUE - 8, Integer.MAX_VALUE - 7, Integer.MAX_VALUE - 2))
        .isEqualTo(Integer.MAX_VALUE - 2);
  }
}
