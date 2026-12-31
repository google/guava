/*
 * Copyright (C) 2012 The Guava Authors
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

import static com.google.common.collect.BoundType.OPEN;
import static com.google.common.collect.Maps.immutableEntry;
import static com.google.common.testing.SerializableTester.reserializeAndAssert;
import static com.google.common.truth.Truth.assertThat;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.testing.CollectorTester;
import java.util.ArrayList;
import java.util.List;
import java.util.Map.Entry;
import java.util.NoSuchElementException;
import org.jspecify.annotations.NullUnmarked;
import org.junit.Test;

/**
 * Tests for {@code ImmutableRangeMap}.
 *
 * @author Louis Wasserman
 */
@GwtIncompatible // NavigableMap
@NullUnmarked
public class ImmutableRangeMapTest {
  private static final ImmutableList<Range<Integer>> RANGES;
  private static final int MIN_BOUND = 0;
  private static final int MAX_BOUND = 10;

  static {
    ImmutableList.Builder<Range<Integer>> builder = ImmutableList.builder();

    builder.add(Range.all());

    // Add one-ended ranges
    for (int i = MIN_BOUND; i <= MAX_BOUND; i++) {
      for (BoundType type : BoundType.values()) {
        builder.add(Range.upTo(i, type));
        builder.add(Range.downTo(i, type));
      }
    }

    // Add two-ended ranges
    for (int i = MIN_BOUND; i <= MAX_BOUND; i++) {
      for (int j = i + 1; j <= MAX_BOUND; j++) {
        for (BoundType lowerType : BoundType.values()) {
          for (BoundType upperType : BoundType.values()) {
            if (i == j & lowerType == OPEN & upperType == OPEN) {
              continue;
            }
            builder.add(Range.range(i, lowerType, j, upperType));
          }
        }
      }
    }
    RANGES = builder.build();
  }

  @Test
  public void testBuilderRejectsEmptyRanges() {
    for (int i = MIN_BOUND; i <= MAX_BOUND; i++) {
      int ii = i;
      ImmutableRangeMap.Builder<Integer, Integer> builder = ImmutableRangeMap.builder();
      assertThrows(IllegalArgumentException.class, () -> builder.put(Range.closedOpen(ii, ii), 1));
      assertThrows(IllegalArgumentException.class, () -> builder.put(Range.openClosed(ii, ii), 1));
    }
  }

  @Test
  public void testOfEmptyRange() {
    ImmutableRangeMap<Integer, Integer> rangeMap = ImmutableRangeMap.of(Range.closedOpen(1, 1), 1);
    assertThat(rangeMap.asMapOfRanges()).isEmpty();
    assertThat(rangeMap.get(1)).isNull();
    assertThat(rangeMap).isEqualTo(ImmutableRangeMap.of());
  }

  @Test
  public void testOverlapRejection() {
    for (Range<Integer> range1 : RANGES) {
      for (Range<Integer> range2 : RANGES) {
        boolean expectRejection =
            range1.isConnected(range2) && !range1.intersection(range2).isEmpty();
        ImmutableRangeMap.Builder<Integer, Integer> builder = ImmutableRangeMap.builder();
        builder.put(range1, 1).put(range2, 2);
        try {
          ImmutableRangeMap<Integer, Integer> unused = builder.build();
          assertFalse(expectRejection);
        } catch (IllegalArgumentException e) {
          assertTrue(expectRejection);
        }
      }
    }
  }

  @Test
  public void testGet() {
    for (Range<Integer> range1 : RANGES) {
      for (Range<Integer> range2 : RANGES) {
        if (!range1.isConnected(range2) || range1.intersection(range2).isEmpty()) {
          ImmutableRangeMap<Integer, Integer> rangeMap =
              ImmutableRangeMap.<Integer, Integer>builder().put(range1, 1).put(range2, 2).build();

          for (int i = MIN_BOUND; i <= MAX_BOUND; i++) {
            Integer expectedValue = null;
            if (range1.contains(i)) {
              expectedValue = 1;
            } else if (range2.contains(i)) {
              expectedValue = 2;
            }

            assertEquals(expectedValue, rangeMap.get(i));
          }
        }
      }
    }
  }

  @Test
  public void testSpanEmpty() {
    assertThrows(NoSuchElementException.class, () -> ImmutableRangeMap.of().span());
  }

  @Test
  public void testSpanSingleRange() {
    for (Range<Integer> range : RANGES) {
      RangeMap<Integer, Integer> rangemap =
          ImmutableRangeMap.<Integer, Integer>builder().put(range, 1).build();
      assertEquals(range, rangemap.span());
    }
  }

  @Test
  public void testSpanTwoRanges() {
    for (Range<Integer> range1 : RANGES) {
      for (Range<Integer> range2 : RANGES) {
        if (!range1.isConnected(range2) || range1.intersection(range2).isEmpty()) {
          RangeMap<Integer, Integer> rangemap =
              ImmutableRangeMap.<Integer, Integer>builder().put(range1, 1).put(range2, 2).build();
          assertEquals(range1.span(range2), rangemap.span());
        }
      }
    }
  }

  @Test
  public void testGetEntry() {
    for (Range<Integer> range1 : RANGES) {
      for (Range<Integer> range2 : RANGES) {
        if (!range1.isConnected(range2) || range1.intersection(range2).isEmpty()) {
          ImmutableRangeMap<Integer, Integer> rangeMap =
              ImmutableRangeMap.<Integer, Integer>builder().put(range1, 1).put(range2, 2).build();

          for (int i = MIN_BOUND; i <= MAX_BOUND; i++) {
            Entry<Range<Integer>, Integer> expectedEntry = null;
            if (range1.contains(i)) {
              expectedEntry = immutableEntry(range1, 1);
            } else if (range2.contains(i)) {
              expectedEntry = immutableEntry(range2, 2);
            }

            assertEquals(expectedEntry, rangeMap.getEntry(i));
          }
        }
      }
    }
  }

  @Test
  public void testGetLargeRangeMap() {
    ImmutableRangeMap.Builder<Integer, Integer> builder = ImmutableRangeMap.builder();
    for (int i = 0; i < 100; i++) {
      builder.put(Range.closedOpen(i, i + 1), i);
    }
    ImmutableRangeMap<Integer, Integer> map = builder.build();
    for (int i = 0; i < 100; i++) {
      assertEquals(Integer.valueOf(i), map.get(i));
    }
  }

  // Android: takes ~25s
  @Test
  public void testAsMapOfRanges() {
    for (Range<Integer> range1 : RANGES) {
      for (Range<Integer> range2 : RANGES) {
        if (!range1.isConnected(range2) || range1.intersection(range2).isEmpty()) {
          ImmutableRangeMap<Integer, Integer> rangeMap =
              ImmutableRangeMap.<Integer, Integer>builder().put(range1, 1).put(range2, 2).build();

          ImmutableMap<Range<Integer>, Integer> expectedAsMap =
              ImmutableMap.of(range1, 1, range2, 2);
          ImmutableMap<Range<Integer>, Integer> asMap = rangeMap.asMapOfRanges();
          ImmutableMap<Range<Integer>, Integer> descendingMap = rangeMap.asDescendingMapOfRanges();
          assertEquals(expectedAsMap, asMap);
          assertEquals(expectedAsMap, descendingMap);
          reserializeAndAssert(asMap);
          reserializeAndAssert(descendingMap);
          assertEquals(
              ImmutableList.copyOf(asMap.entrySet()).reverse(),
              ImmutableList.copyOf(descendingMap.entrySet()));

          for (Range<Integer> query : RANGES) {
            assertEquals(expectedAsMap.get(query), asMap.get(query));
          }
        }
      }
    }
  }

  @AndroidIncompatible // ~30s; doable but probably not worth it. We could test on fewer ranges

  @Test
  public void testSubRangeMap() {
    for (Range<Integer> range1 : RANGES) {
      for (Range<Integer> range2 : RANGES) {
        if (!range1.isConnected(range2) || range1.intersection(range2).isEmpty()) {
          for (Range<Integer> subRange : RANGES) {
            ImmutableRangeMap<Integer, Integer> rangeMap =
                ImmutableRangeMap.<Integer, Integer>builder().put(range1, 1).put(range2, 2).build();

            ImmutableRangeMap.Builder<Integer, Integer> expectedBuilder =
                ImmutableRangeMap.builder();
            for (Entry<Range<Integer>, Integer> entry : rangeMap.asMapOfRanges().entrySet()) {
              if (entry.getKey().isConnected(subRange)
                  && !entry.getKey().intersection(subRange).isEmpty()) {
                expectedBuilder.put(entry.getKey().intersection(subRange), entry.getValue());
              }
            }

            ImmutableRangeMap<Integer, Integer> expected = expectedBuilder.build();
            assertEquals(expected, rangeMap.subRangeMap(subRange));
          }
        }
      }
    }
  }

  @Test
  public void testSerialization() {
    ImmutableRangeMap<Integer, Integer> emptyRangeMap = ImmutableRangeMap.of();
    reserializeAndAssert(emptyRangeMap);

    ImmutableRangeMap<Integer, Integer> nonEmptyRangeMap =
        new ImmutableRangeMap.Builder<Integer, Integer>()
            .put(Range.closed(2, 4), 5)
            .put(Range.open(6, 7), 3)
            .put(Range.closedOpen(8, 10), 4)
            .put(Range.openClosed(15, 17), 2)
            .build();

    ImmutableMap<Range<Integer>, Integer> test = nonEmptyRangeMap.asMapOfRanges();

    for (Range<Integer> range : test.keySet()) {
      reserializeAndAssert(range);
    }

    reserializeAndAssert(test.keySet());

    reserializeAndAssert(nonEmptyRangeMap);
  }

  @Test
  public void testAsDescendingMapOfRangesComparator() {
    ImmutableRangeMap<Integer, Integer> rangeMap =
        ImmutableRangeMap.<Integer, Integer>builder()
            .put(Range.closedOpen(0, 2), 1)
            .put(Range.closedOpen(2, 4), 2)
            .put(Range.closedOpen(4, 6), 3)
            .build();
    ImmutableSortedMap<Range<Integer>, Integer> ascending =
        (ImmutableSortedMap<Range<Integer>, Integer>) rangeMap.asMapOfRanges();
    ImmutableSortedMap<Range<Integer>, Integer> descending =
        (ImmutableSortedMap<Range<Integer>, Integer>) rangeMap.asDescendingMapOfRanges();
    assertThat(ascending.comparator()).isEqualTo(Range.<Integer>rangeLexOrdering());
    assertThat(descending.comparator()).isEqualTo(Range.<Integer>rangeLexOrdering().reverse());
    assertThat(descending.keySet())
        .containsExactly(Range.closedOpen(4, 6), Range.closedOpen(2, 4), Range.closedOpen(0, 2))
        .inOrder();
    assertThat(descending.get(Range.closedOpen(2, 4))).isEqualTo(2);
    assertThat(descending.headMap(Range.closedOpen(2, 4), true).values())
        .containsExactly(3, 2)
        .inOrder();
    assertThat(descending.descendingMap().values()).containsExactly(1, 2, 3).inOrder();
  }

  /**
   * {@code subRangeMap(...).asMapOfRanges()} is backed by a lazily computed list (end ranges are
   * clipped on access), so it exercises the non-array {@code ImmutableSortedMap} view path.
   */
  @Test
  public void testSubRangeMapAsMapOfRangesView() {
    ImmutableRangeMap<Integer, Integer> rangeMap =
        ImmutableRangeMap.<Integer, Integer>builder()
            .put(Range.closedOpen(0, 2), 10)
            .put(Range.closedOpen(2, 4), 20)
            .put(Range.closedOpen(4, 6), 30)
            .put(Range.closedOpen(6, 8), 40)
            .build();
    ImmutableSortedMap<Range<Integer>, Integer> view =
        (ImmutableSortedMap<Range<Integer>, Integer>)
            rangeMap.subRangeMap(Range.closed(1, 7)).asMapOfRanges();
    Range<Integer> first = Range.closedOpen(1, 2);
    Range<Integer> last = Range.closed(6, 7);

    assertThat(view.isPartialView()).isTrue();
    assertThat(view.size()).isEqualTo(4);
    assertThat(view.keySet())
        .containsExactly(first, Range.closedOpen(2, 4), Range.closedOpen(4, 6), last)
        .inOrder();
    assertThat(view.values()).containsExactly(10, 20, 30, 40).inOrder();
    assertThat(view.firstKey()).isEqualTo(first);
    assertThat(view.lastKey()).isEqualTo(last);
    assertThat(view.get(first)).isEqualTo(10);
    assertThat(view.get(last)).isEqualTo(40);
    assertThat(view.get(Range.closedOpen(0, 2))).isNull();
    @SuppressWarnings("CollectionIncompatibleType") // testing a key of the wrong type
    Integer wrongType = view.get("not a range");
    assertThat(wrongType).isNull();
    assertThat(view.containsValue(30)).isTrue();
    assertThat(view.containsValue(50)).isFalse();

    List<Integer> forEachValues = new ArrayList<>();
    view.forEach((k, v) -> forEachValues.add(v));
    assertThat(forEachValues).containsExactly(10, 20, 30, 40).inOrder();

    assertThat(view.headMap(Range.closedOpen(4, 6)).values()).containsExactly(10, 20).inOrder();
    assertThat(view.tailMap(Range.closedOpen(4, 6), false).values()).containsExactly(40);
    assertThat(view.subMap(Range.closedOpen(2, 4), true, last, false).values())
        .containsExactly(20, 30)
        .inOrder();
    assertThat(view.floorEntry(Range.closedOpen(3, 5)))
        .isEqualTo(immutableEntry(Range.closedOpen(2, 4), 20));
    assertThat(view.lowerEntry(Range.closedOpen(4, 6)))
        .isEqualTo(immutableEntry(Range.closedOpen(2, 4), 20));
    assertThat(view.ceilingKey(Range.closedOpen(3, 5))).isEqualTo(Range.closedOpen(4, 6));
    assertThat(view.higherEntry(Range.closedOpen(4, 6))).isEqualTo(immutableEntry(last, 40));
    assertThat(view.firstEntry()).isEqualTo(immutableEntry(first, 10));
    assertThat(view.lastEntry()).isEqualTo(immutableEntry(last, 40));
    assertThat(view.descendingKeySet())
        .containsExactly(last, Range.closedOpen(4, 6), Range.closedOpen(2, 4), first)
        .inOrder();

    ImmutableSortedMap<Range<Integer>, Integer> descending = view.descendingMap();
    assertThat(descending.values()).containsExactly(40, 30, 20, 10).inOrder();
    assertThat(descending.get(first)).isEqualTo(10);
    assertThat(descending.headMap(Range.closedOpen(2, 4)).values())
        .containsExactly(40, 30)
        .inOrder();
    assertThat(descending.descendingMap().values()).containsExactly(10, 20, 30, 40).inOrder();
    assertThat(descending.descendingMap().comparator()).isEqualTo(view.comparator());

    ImmutableSortedMap<Range<Integer>, Integer> copy = ImmutableSortedMap.copyOfSorted(view);
    assertThat(copy.isPartialView()).isFalse();
    assertThat(copy.comparator()).isEqualTo(view.comparator());
    assertThat(view).isEqualTo(copy);
    assertThat(view.hashCode()).isEqualTo(copy.hashCode());
  }

  @Test
  public void testToImmutableRangeMap() {
    Range<Integer> rangeOne = Range.closedOpen(1, 5);
    Range<Integer> rangeTwo = Range.openClosed(6, 7);
    ImmutableRangeMap<Integer, Integer> rangeMap =
        new ImmutableRangeMap.Builder<Integer, Integer>().put(rangeOne, 1).put(rangeTwo, 6).build();
    CollectorTester.of(
            ImmutableRangeMap.<Range<Integer>, Integer, Integer>toImmutableRangeMap(
                k -> k, k -> k.lowerEndpoint()))
        .expectCollects(rangeMap, rangeOne, rangeTwo);
  }
}
