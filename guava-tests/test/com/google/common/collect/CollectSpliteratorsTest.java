/*
 * Copyright (C) 2015 The Guava Authors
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

package com.google.common.collect;

import static com.google.common.collect.Lists.charactersOf;
import static com.google.common.truth.Truth.assertThat;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.base.Ascii;
import com.google.common.collect.testing.SpliteratorTester;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Spliterator;
import java.util.function.Consumer;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import org.jspecify.annotations.Nullable;
import org.junit.Test;

/** Tests for {@code CollectSpliterators}. */
@GwtCompatible
public class CollectSpliteratorsTest {
  @Test
  public void testMap() {
    SpliteratorTester.of(() ->
            CollectSpliterators.map(
                Arrays.spliterator(new String[] {"a", "b", "c", "d", "e"}), 0, Ascii::toUpperCase))
        .expect("A", "B", "C", "D", "E");
  }

  @Test
  public void testFlatMap() {
    SpliteratorTester.of(() ->
            CollectSpliterators.flatMap(
                Arrays.spliterator(new String[] {"abc", "", "de", "f", "g", ""}),
                (String str) -> charactersOf(str).spliterator(),
                Spliterator.SIZED | Spliterator.DISTINCT | Spliterator.NONNULL,
                7))
        .expect('a', 'b', 'c', 'd', 'e', 'f', 'g');
  }

  @Test
  public void testFlatMap_nullStream() {
    SpliteratorTester.of(() ->
            CollectSpliterators.flatMap(
                Arrays.spliterator(new String[] {"abc", "", "de", "f", "g", ""}),
                (String str) -> str.isEmpty() ? null : charactersOf(str).spliterator(),
                Spliterator.SIZED | Spliterator.DISTINCT | Spliterator.NONNULL,
                7))
        .expect('a', 'b', 'c', 'd', 'e', 'f', 'g');
  }

  @Test
  public void testFlatMapToInt_nullStream() {
    SpliteratorTester.ofInt(() ->
            CollectSpliterators.flatMapToInt(
                Arrays.spliterator(new Integer[] {1, 0, 1, 2, 3}),
                (Integer i) -> i == 0 ? null : IntStream.of(i).spliterator(),
                Spliterator.SIZED | Spliterator.DISTINCT | Spliterator.NONNULL,
                4))
        .expect(1, 1, 2, 3);
  }

  @Test
  public void testFlatMapToLong_nullStream() {
    SpliteratorTester.ofLong(() ->
            CollectSpliterators.flatMapToLong(
                Arrays.spliterator(new Long[] {1L, 0L, 1L, 2L, 3L}),
                (Long i) -> i == 0L ? null : LongStream.of(i).spliterator(),
                Spliterator.SIZED | Spliterator.DISTINCT | Spliterator.NONNULL,
                4))
        .expect(1L, 1L, 2L, 3L);
  }

  @Test
  public void testFlatMapToDouble_nullStream() {
    SpliteratorTester.ofDouble(() ->
            CollectSpliterators.flatMapToDouble(
                Arrays.spliterator(new Double[] {1.0, 0.0, 1.0, 2.0, 3.0}),
                (Double i) -> i == 0.0 ? null : DoubleStream.of(i).spliterator(),
                Spliterator.SIZED | Spliterator.DISTINCT | Spliterator.NONNULL,
                4))
        .expect(1.0, 1.0, 2.0, 3.0);
  }

  @Test
  public void testMultisetsSpliterator() {
    Multiset<String> multiset = TreeMultiset.create();
    multiset.add("a", 3);
    multiset.add("b", 1);
    multiset.add("c", 2);

    List<String> actualValues = new ArrayList<>();
    multiset.spliterator().forEachRemaining(actualValues::add);
    assertThat(multiset).containsExactly("a", "a", "a", "b", "c", "c").inOrder();
  }

  @Test
  public void testIndexed() {
    SpliteratorTester.of(() -> CollectSpliterators.indexed(5, 0, i -> "e" + i))
        .expect("e0", "e1", "e2", "e3", "e4")
        .inOrder();
  }

  @Test
  public void testIndexed_characteristics() {
    Spliterator<Integer> spliterator =
        CollectSpliterators.indexed(3, Spliterator.DISTINCT | Spliterator.NONNULL, i -> i);
    assertThat(spliterator.characteristics())
        .isEqualTo(
            Spliterator.ORDERED
                | Spliterator.SIZED
                | Spliterator.SUBSIZED
                | Spliterator.DISTINCT
                | Spliterator.NONNULL);
  }

  @Test
  public void testIndexed_empty() {
    SpliteratorTester.of(() -> CollectSpliterators.indexed(0, 0, i -> "e" + i)).expect().inOrder();
  }

  @Test
  public void testIndexed_singleElementDoesNotSplit() {
    Spliterator<String> spliterator = CollectSpliterators.indexed(1, 0, i -> "only");
    assertThat(spliterator.trySplit()).isNull();
    assertThat(spliterator.estimateSize()).isEqualTo(1L);
  }

  @Test
  public void testIndexed_negativeSizeIsEmpty() {
    SpliteratorTester.of(() -> CollectSpliterators.indexed(-1, 0, i -> "e" + i)).expect().inOrder();
  }

  @Test
  public void testIndexed_minValueSizeIsEmpty() {
    SpliteratorTester.of(() -> CollectSpliterators.indexed(Integer.MIN_VALUE, 0, i -> "e" + i))
        .expect()
        .inOrder();
  }

  @Test
  public void testIndexed_trySplitDoesNotOverflow() {
    Spliterator<Integer> right = CollectSpliterators.indexed(Integer.MAX_VALUE, 0, i -> i);
    Spliterator<Integer> firstLeft = right.trySplit();
    assertThat(firstLeft).isNotNull();
    assertThat(firstLeft.estimateSize()).isEqualTo(1_073_741_823L);
    // Second right-half split has lo = 1_073_741_823 and fence = 2_147_483_647, whose sum overflows
    // signed 32-bit int.
    Spliterator<Integer> secondLeft = right.trySplit();
    assertThat(secondLeft).isNotNull();
    assertThat(secondLeft.estimateSize()).isEqualTo(536_870_912L);
    assertThat(right.estimateSize()).isEqualTo(536_870_912L);
    List<Integer> firstElements = new ArrayList<>();
    assertThat(firstLeft.tryAdvance(firstElements::add)).isTrue();
    assertThat(secondLeft.tryAdvance(firstElements::add)).isTrue();
    assertThat(right.tryAdvance(firstElements::add)).isTrue();
    assertThat(firstElements).containsExactly(0, 1_073_741_823, 1_610_612_735).inOrder();
  }

  @Test
  public void testIndexed_trySplitPreservesCharacteristicsAndComparator() {
    Comparator<Integer> comparator = Comparator.reverseOrder();
    int extra = Spliterator.DISTINCT | Spliterator.NONNULL | Spliterator.SORTED;
    Spliterator<Integer> right = CollectSpliterators.indexed(4, extra, i -> 4 - i, comparator);
    int expectedCharacteristics = right.characteristics();
    Spliterator<Integer> left = right.trySplit();
    assertThat(left).isNotNull();
    assertThat(left.characteristics()).isEqualTo(expectedCharacteristics);
    assertThat(left.getComparator()).isSameInstanceAs(comparator);
  }

  @Test
  public void testIndexed_withComparator() {
    Comparator<Integer> comparator = Comparator.reverseOrder();
    SpliteratorTester.of(
            () -> CollectSpliterators.indexed(4, Spliterator.SORTED, i -> 4 - i, comparator))
        .expect(4, 3, 2, 1)
        .inOrder();
    assertThat(
            CollectSpliterators.indexed(4, Spliterator.SORTED, i -> 4 - i, comparator)
                .getComparator())
        .isSameInstanceAs(comparator);
  }

  @Test
  public void testIndexed_withSortedAndNullComparator() {
    SpliteratorTester.of(() -> CollectSpliterators.indexed(3, Spliterator.SORTED, i -> i, null))
        .expect(0, 1, 2)
        .inOrder();
    assertThat(CollectSpliterators.indexed(3, Spliterator.SORTED, i -> i, null).getComparator())
        .isNull();
  }

  @Test
  public void testIndexed_getComparatorWithoutSortedThrows() {
    Spliterator<Integer> spliterator = CollectSpliterators.indexed(2, 0, i -> i);
    assertThrows(IllegalStateException.class, spliterator::getComparator);
  }

  @Test
  public void testIndexed_comparatorWithoutSortedThrows() {
    Comparator<Integer> comparator = Comparator.naturalOrder();
    assertThrows(
        IllegalArgumentException.class,
        () -> CollectSpliterators.indexed(2, 0, i -> i, comparator));
  }

  @Test
  public void testIndexed_forEachRemainingExhaustsSpliterator() {
    Spliterator<String> spliterator = CollectSpliterators.indexed(3, 0, i -> "e" + i);
    List<String> firstPass = new ArrayList<>();
    spliterator.forEachRemaining(firstPass::add);
    assertThat(firstPass).containsExactly("e0", "e1", "e2").inOrder();
    assertThat(spliterator.estimateSize()).isEqualTo(0L);
    assertThat(spliterator.trySplit()).isNull();
    List<String> secondPass = new ArrayList<>();
    assertThat(spliterator.tryAdvance(secondPass::add)).isFalse();
    spliterator.forEachRemaining(secondPass::add);
    assertThat(secondPass).isEmpty();
  }

  @Test
  public void testIndexed_nullableElements() {
    // Use expect(Iterable) because SpliteratorTester.expect(Object...) is non-null in J2KT.
    SpliteratorTester.<@Nullable String>of(
            () -> CollectSpliterators.indexed(3, 0, i -> (i == 1) ? null : "e" + i))
        .expect(Arrays.<@Nullable String>asList("e0", null, "e2"))
        .inOrder();
  }

  @J2ktIncompatible // null arguments in @NullMarked code
  @SuppressWarnings("nullness") // intentionally verifying runtime null check
  @Test
  public void testIndexed_nullFunctionThrows() {
    assertThrows(NullPointerException.class, () -> CollectSpliterators.indexed(0, 0, null));
  }

  @J2ktIncompatible // null arguments in @NullMarked code
  @SuppressWarnings("nullness") // intentionally verifying runtime null check
  @Test
  public void testIndexed_tryAdvanceNullActionOnEmptyThrows() {
    Spliterator<Integer> spliterator = CollectSpliterators.indexed(0, 0, i -> i);
    assertThrows(
        NullPointerException.class, () -> spliterator.tryAdvance((Consumer<Integer>) null));
  }

  @J2ktIncompatible // null arguments in @NullMarked code
  @SuppressWarnings("nullness") // intentionally verifying runtime null check
  @Test
  public void testIndexed_forEachRemainingNullActionOnEmptyThrows() {
    Spliterator<Integer> spliterator = CollectSpliterators.indexed(0, 0, i -> i);
    assertThrows(
        NullPointerException.class, () -> spliterator.forEachRemaining((Consumer<Integer>) null));
  }

  @J2ktIncompatible // null arguments in @NullMarked code
  @SuppressWarnings("nullness") // intentionally verifying runtime null check
  @Test
  public void testIndexed_tryAdvanceNullActionOnNonEmptyDoesNotAdvance() {
    Spliterator<Integer> spliterator =
        CollectSpliterators.indexed(
            2,
            0,
            i -> {
              throw new AssertionError("function should not be called");
            });
    assertThrows(
        NullPointerException.class, () -> spliterator.tryAdvance((Consumer<Integer>) null));
    assertThat(spliterator.estimateSize()).isEqualTo(2L);
  }

  @J2ktIncompatible // null arguments in @NullMarked code
  @SuppressWarnings("nullness") // intentionally verifying runtime null check
  @Test
  public void testIndexed_forEachRemainingNullActionOnNonEmptyDoesNotAdvance() {
    Spliterator<Integer> spliterator =
        CollectSpliterators.indexed(
            2,
            0,
            i -> {
              throw new AssertionError("function should not be called");
            });
    assertThrows(
        NullPointerException.class, () -> spliterator.forEachRemaining((Consumer<Integer>) null));
    assertThat(spliterator.estimateSize()).isEqualTo(2L);
  }
}
