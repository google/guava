/*
 * Copyright (C) 2009 The Guava Authors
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

import static com.google.common.collect.ImmutableSortedMap.toImmutableSortedMap;
import static com.google.common.collect.Maps.immutableEntry;
import static com.google.common.collect.Maps.newTreeMap;
import static com.google.common.collect.testing.Helpers.mapEntry;
import static com.google.common.testing.SerializableTester.reserialize;
import static com.google.common.testing.SerializableTester.reserializeAndAssert;
import static com.google.common.truth.Truth.assertThat;
import static java.util.Collections.singletonMap;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.base.Equivalence;
import com.google.common.collect.ImmutableSortedMap.Builder;
import com.google.common.collect.testing.ListTestSuiteBuilder;
import com.google.common.collect.testing.MapTestSuiteBuilder;
import com.google.common.collect.testing.NavigableMapTestSuiteBuilder;
import com.google.common.collect.testing.features.CollectionFeature;
import com.google.common.collect.testing.features.CollectionSize;
import com.google.common.collect.testing.features.MapFeature;
import com.google.common.collect.testing.google.SortedMapGenerators.ImmutableSortedMapCopyOfEntriesGenerator;
import com.google.common.collect.testing.google.SortedMapGenerators.ImmutableSortedMapEntryListGenerator;
import com.google.common.collect.testing.google.SortedMapGenerators.ImmutableSortedMapGenerator;
import com.google.common.collect.testing.google.SortedMapGenerators.ImmutableSortedMapKeyListGenerator;
import com.google.common.collect.testing.google.SortedMapGenerators.ImmutableSortedMapValueListGenerator;
import com.google.common.testing.CollectorTester;
import com.google.common.testing.NullPointerTester;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.BiPredicate;
import java.util.stream.Collector;
import java.util.stream.Stream;
import junit.framework.Test;
import junit.framework.TestCase;
import junit.framework.TestSuite;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Tests for {@link ImmutableSortedMap}.
 *
 * @author Kevin Bourrillion
 * @author Jesse Wilson
 * @author Jared Levy
 */
@GwtCompatible
@SuppressWarnings("AlwaysThrows")
@NullMarked
public class ImmutableSortedMapTest extends TestCase {
  // TODO: Avoid duplicating code in ImmutableMapTest

  @J2ktIncompatible
  @GwtIncompatible // suite
  @AndroidIncompatible // test-suite builders
  public static Test suite() {
    TestSuite suite = new TestSuite();
    suite.addTestSuite(ImmutableSortedMapTest.class);

    suite.addTest(
        NavigableMapTestSuiteBuilder.using(new ImmutableSortedMapGenerator())
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SERIALIZABLE_INCLUDING_VIEWS,
                CollectionFeature.KNOWN_ORDER,
                MapFeature.REJECTS_DUPLICATES_AT_CREATION,
                MapFeature.ALLOWS_ANY_NULL_QUERIES)
            .named("ImmutableSortedMap")
            .createTestSuite());
    suite.addTest(
        MapTestSuiteBuilder.using(new ImmutableSortedMapCopyOfEntriesGenerator())
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SERIALIZABLE_INCLUDING_VIEWS,
                CollectionFeature.KNOWN_ORDER,
                MapFeature.REJECTS_DUPLICATES_AT_CREATION,
                MapFeature.ALLOWS_ANY_NULL_QUERIES)
            .named("ImmutableSortedMap.copyOf[Iterable<Entry>]")
            .createTestSuite());

    suite.addTest(
        ListTestSuiteBuilder.using(new ImmutableSortedMapEntryListGenerator())
            .named("ImmutableSortedMap.entrySet.asList")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.REJECTS_DUPLICATES_AT_CREATION,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    suite.addTest(
        ListTestSuiteBuilder.using(new ImmutableSortedMapKeyListGenerator())
            .named("ImmutableSortedMap.keySet.asList")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.REJECTS_DUPLICATES_AT_CREATION,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    suite.addTest(
        ListTestSuiteBuilder.using(new ImmutableSortedMapValueListGenerator())
            .named("ImmutableSortedMap.values.asList")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.REJECTS_DUPLICATES_AT_CREATION,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    return suite;
  }

  // Creation tests

  public void testEmptyBuilder() {
    ImmutableSortedMap<String, Integer> map =
        ImmutableSortedMap.<String, Integer>naturalOrder().build();
    assertEquals(Collections.<String, Integer>emptyMap(), map);
  }

  public void testSingletonBuilder() {
    ImmutableSortedMap<String, Integer> map =
        ImmutableSortedMap.<String, Integer>naturalOrder().put("one", 1).build();
    assertMapEquals(map, "one", 1);
  }

  public void testBuilder() {
    ImmutableSortedMap<String, Integer> map =
        ImmutableSortedMap.<String, Integer>naturalOrder()
            .put("one", 1)
            .put("two", 2)
            .put("three", 3)
            .put("four", 4)
            .put("five", 5)
            .build();
    assertMapEquals(map, "five", 5, "four", 4, "one", 1, "three", 3, "two", 2);
  }

  @SuppressWarnings("DoNotCall")
  public void testBuilder_orderEntriesByValueFails() {
    ImmutableSortedMap.Builder<String, Integer> builder = ImmutableSortedMap.naturalOrder();
    assertThrows(
        UnsupportedOperationException.class, () -> builder.orderEntriesByValue(Ordering.natural()));
  }

  public void testBuilder_withImmutableEntry() {
    ImmutableSortedMap<String, Integer> map =
        ImmutableSortedMap.<String, Integer>naturalOrder().put(immutableEntry("one", 1)).build();
    assertMapEquals(map, "one", 1);
  }

  public void testBuilder_withImmutableEntryAndNullContents() {
    Builder<String, Integer> builder = ImmutableSortedMap.naturalOrder();
    assertThrows(NullPointerException.class, () -> builder.put(immutableEntry("one", null)));
    assertThrows(NullPointerException.class, () -> builder.put(immutableEntry(null, 1)));
  }

  private static class StringHolder {
    @Nullable String string;
  }

  public void testBuilder_withMutableEntry() {
    ImmutableSortedMap.Builder<String, Integer> builder = ImmutableSortedMap.naturalOrder();
    StringHolder holder = new StringHolder();
    holder.string = "one";
    Entry<String, Integer> entry =
        new AbstractMapEntry<String, Integer>() {
          @Override
          public String getKey() {
            return holder.string;
          }

          @Override
          public Integer getValue() {
            return 1;
          }
        };

    builder.put(entry);
    holder.string = "two";
    assertMapEquals(builder.build(), "one", 1);
  }

  public void testBuilderPutAllWithEmptyMap() {
    ImmutableSortedMap<String, Integer> map =
        ImmutableSortedMap.<String, Integer>naturalOrder().putAll(Collections.emptyMap()).build();
    assertEquals(Collections.<String, Integer>emptyMap(), map);
  }

  public void testBuilderPutAll() {
    Map<String, Integer> toPut = new LinkedHashMap<>();
    toPut.put("one", 1);
    toPut.put("two", 2);
    toPut.put("three", 3);
    Map<String, Integer> moreToPut = new LinkedHashMap<>();
    moreToPut.put("four", 4);
    moreToPut.put("five", 5);

    ImmutableSortedMap<String, Integer> map =
        ImmutableSortedMap.<String, Integer>naturalOrder().putAll(toPut).putAll(moreToPut).build();
    assertMapEquals(map, "five", 5, "four", 4, "one", 1, "three", 3, "two", 2);
  }

  public void testBuilderReuse() {
    Builder<String, Integer> builder = ImmutableSortedMap.naturalOrder();
    ImmutableSortedMap<String, Integer> mapOne = builder.put("one", 1).put("two", 2).build();
    ImmutableSortedMap<String, Integer> mapTwo = builder.put("three", 3).put("four", 4).build();

    assertMapEquals(mapOne, "one", 1, "two", 2);
    assertMapEquals(mapTwo, "four", 4, "one", 1, "three", 3, "two", 2);
  }

  public void testBuilderPutNullKey() {
    Builder<String, Integer> builder = ImmutableSortedMap.naturalOrder();
    assertThrows(NullPointerException.class, () -> builder.put(null, 1));
  }

  public void testBuilderPutNullValue() {
    Builder<String, Integer> builder = ImmutableSortedMap.naturalOrder();
    assertThrows(NullPointerException.class, () -> builder.put("one", null));
  }

  public void testBuilderPutNullKeyViaPutAll() {
    Builder<String, Integer> builder = ImmutableSortedMap.naturalOrder();
    assertThrows(
        NullPointerException.class, () -> builder.putAll(Collections.singletonMap(null, 1)));
  }

  public void testBuilderPutNullValueViaPutAll() {
    Builder<String, Integer> builder = ImmutableSortedMap.naturalOrder();
    assertThrows(
        NullPointerException.class, () -> builder.putAll(Collections.singletonMap("one", null)));
  }

  public void testPuttingTheSameKeyTwiceThrowsOnBuild() {
    Builder<String, Integer> builder =
        ImmutableSortedMap.<String, Integer>naturalOrder()
            .put("one", 1)
            .put("one", 2); // throwing on this line would be even better

    assertThrows(IllegalArgumentException.class, () -> builder.build());
  }

  public void testOf() {
    assertMapEquals(ImmutableSortedMap.of("one", 1), "one", 1);
    assertMapEquals(ImmutableSortedMap.of("one", 1, "two", 2), "one", 1, "two", 2);
    assertMapEquals(
        ImmutableSortedMap.of("one", 1, "two", 2, "three", 3), "one", 1, "three", 3, "two", 2);
    assertMapEquals(
        ImmutableSortedMap.of("one", 1, "two", 2, "three", 3, "four", 4),
        "four",
        4,
        "one",
        1,
        "three",
        3,
        "two",
        2);
    assertMapEquals(
        ImmutableSortedMap.of("one", 1, "two", 2, "three", 3, "four", 4, "five", 5),
        "five",
        5,
        "four",
        4,
        "one",
        1,
        "three",
        3,
        "two",
        2);
    assertMapEquals(
        ImmutableSortedMap.of(
            "one", 1,
            "two", 2,
            "three", 3,
            "four", 4,
            "five", 5,
            "six", 6),
        "five",
        5,
        "four",
        4,
        "one",
        1,
        "six",
        6,
        "three",
        3,
        "two",
        2);
    assertMapEquals(
        ImmutableSortedMap.of(
            "one", 1,
            "two", 2,
            "three", 3,
            "four", 4,
            "five", 5,
            "six", 6,
            "seven", 7),
        "five",
        5,
        "four",
        4,
        "one",
        1,
        "seven",
        7,
        "six",
        6,
        "three",
        3,
        "two",
        2);
    assertMapEquals(
        ImmutableSortedMap.of(
            "one", 1,
            "two", 2,
            "three", 3,
            "four", 4,
            "five", 5,
            "six", 6,
            "seven", 7,
            "eight", 8),
        "eight",
        8,
        "five",
        5,
        "four",
        4,
        "one",
        1,
        "seven",
        7,
        "six",
        6,
        "three",
        3,
        "two",
        2);
    assertMapEquals(
        ImmutableSortedMap.of(
            "one", 1,
            "two", 2,
            "three", 3,
            "four", 4,
            "five", 5,
            "six", 6,
            "seven", 7,
            "eight", 8,
            "nine", 9),
        "eight",
        8,
        "five",
        5,
        "four",
        4,
        "nine",
        9,
        "one",
        1,
        "seven",
        7,
        "six",
        6,
        "three",
        3,
        "two",
        2);
    assertMapEquals(
        ImmutableSortedMap.of(
            "one", 1,
            "two", 2,
            "three", 3,
            "four", 4,
            "five", 5,
            "six", 6,
            "seven", 7,
            "eight", 8,
            "nine", 9,
            "ten", 10),
        "eight",
        8,
        "five",
        5,
        "four",
        4,
        "nine",
        9,
        "one",
        1,
        "seven",
        7,
        "six",
        6,
        "ten",
        10,
        "three",
        3,
        "two",
        2);
  }

  public void testOfNullKey() {
    Integer n = null;
    assertThrows(NullPointerException.class, () -> ImmutableSortedMap.of(n, 1));

    assertThrows(NullPointerException.class, () -> ImmutableSortedMap.of("one", 1, null, 2));
  }

  public void testOfNullValue() {
    assertThrows(NullPointerException.class, () -> ImmutableSortedMap.of("one", null));

    assertThrows(NullPointerException.class, () -> ImmutableSortedMap.of("one", 1, "two", null));
  }

  @SuppressWarnings("DistinctVarargsChecker")
  public void testOfWithDuplicateKey() {
    assertThrows(IllegalArgumentException.class, () -> ImmutableSortedMap.of("one", 1, "one", 1));
  }

  public void testCopyOfEmptyMap() {
    ImmutableSortedMap<String, Integer> copy = ImmutableSortedMap.copyOf(Collections.emptyMap());
    assertEquals(Collections.<String, Integer>emptyMap(), copy);
    assertThat(ImmutableSortedMap.copyOf(copy)).isSameInstanceAs(copy);
    assertThat(copy.comparator()).isEqualTo(Ordering.natural());
  }

  public void testCopyOfSingletonMap() {
    ImmutableSortedMap<String, Integer> copy = ImmutableSortedMap.copyOf(singletonMap("one", 1));
    assertMapEquals(copy, "one", 1);
    assertThat(ImmutableSortedMap.copyOf(copy)).isSameInstanceAs(copy);
    assertThat(copy.comparator()).isEqualTo(Ordering.natural());
  }

  public void testCopyOf() {
    Map<String, Integer> original = new LinkedHashMap<>();
    original.put("one", 1);
    original.put("two", 2);
    original.put("three", 3);

    ImmutableSortedMap<String, Integer> copy = ImmutableSortedMap.copyOf(original);
    assertMapEquals(copy, "one", 1, "three", 3, "two", 2);
    assertThat(ImmutableSortedMap.copyOf(copy)).isSameInstanceAs(copy);
    assertThat(copy.comparator()).isEqualTo(Ordering.natural());
  }

  public void testCopyOfExplicitComparator() {
    Comparator<String> comparator = Ordering.<String>natural().reverse();
    Map<String, Integer> original = new LinkedHashMap<>();
    original.put("one", 1);
    original.put("two", 2);
    original.put("three", 3);

    ImmutableSortedMap<String, Integer> copy = ImmutableSortedMap.copyOf(original, comparator);
    assertMapEquals(copy, "two", 2, "three", 3, "one", 1);
    assertThat(ImmutableSortedMap.copyOf(copy, comparator)).isSameInstanceAs(copy);
    assertThat(copy.comparator()).isEqualTo(comparator);
  }

  public void testCopyOfImmutableSortedSetDifferentComparator() {
    Comparator<String> comparator = Ordering.<String>natural().reverse();
    Map<String, Integer> original = ImmutableSortedMap.of("one", 1, "two", 2, "three", 3);
    ImmutableSortedMap<String, Integer> copy = ImmutableSortedMap.copyOf(original, comparator);
    assertMapEquals(copy, "two", 2, "three", 3, "one", 1);
    assertThat(ImmutableSortedMap.copyOf(copy, comparator)).isSameInstanceAs(copy);
    assertThat(copy.comparator()).isEqualTo(comparator);
  }

  public void testCopyOfSortedNatural() {
    SortedMap<String, Integer> original = newTreeMap();
    original.put("one", 1);
    original.put("two", 2);
    original.put("three", 3);

    ImmutableSortedMap<String, Integer> copy = ImmutableSortedMap.copyOfSorted(original);
    assertMapEquals(copy, "one", 1, "three", 3, "two", 2);
    assertThat(ImmutableSortedMap.copyOfSorted(copy)).isSameInstanceAs(copy);
    assertThat(copy.comparator()).isEqualTo(Ordering.natural());
  }

  public void testCopyOfSortedExplicit() {
    Comparator<String> comparator = Ordering.<String>natural().reverse();
    SortedMap<String, Integer> original = newTreeMap(comparator);
    original.put("one", 1);
    original.put("two", 2);
    original.put("three", 3);

    ImmutableSortedMap<String, Integer> copy = ImmutableSortedMap.copyOfSorted(original);
    assertMapEquals(copy, "two", 2, "three", 3, "one", 1);
    assertThat(ImmutableSortedMap.copyOfSorted(copy)).isSameInstanceAs(copy);
    assertThat(copy.comparator()).isEqualTo(comparator);
  }

  private static class IntegerDiv10 implements Comparable<IntegerDiv10> {
    final int value;

    IntegerDiv10(int value) {
      this.value = value;
    }

    @Override
    public int compareTo(IntegerDiv10 o) {
      return value / 10 - o.value / 10;
    }

    @Override
    public String toString() {
      return Integer.toString(value);
    }
  }

  public void testCopyOfDuplicateKey() {
    Map<IntegerDiv10, String> original =
        ImmutableMap.of(
            new IntegerDiv10(3), "three",
            new IntegerDiv10(20), "twenty",
            new IntegerDiv10(11), "eleven",
            new IntegerDiv10(35), "thirty five",
            new IntegerDiv10(12), "twelve");

    assertThrows(IllegalArgumentException.class, () -> ImmutableSortedMap.copyOf(original));
  }

  public void testImmutableMapCopyOfImmutableSortedMap() {
    IntegerDiv10 three = new IntegerDiv10(3);
    IntegerDiv10 eleven = new IntegerDiv10(11);
    IntegerDiv10 twelve = new IntegerDiv10(12);
    IntegerDiv10 twenty = new IntegerDiv10(20);
    Map<IntegerDiv10, String> original =
        ImmutableSortedMap.of(three, "three", eleven, "eleven", twenty, "twenty");
    Map<IntegerDiv10, String> copy = ImmutableMap.copyOf(original);
    assertTrue(original.containsKey(twelve));
    assertFalse(copy.containsKey(twelve));
  }

  public void testBuilderReverseOrder() {
    ImmutableSortedMap<String, Integer> map =
        ImmutableSortedMap.<String, Integer>reverseOrder()
            .put("one", 1)
            .put("two", 2)
            .put("three", 3)
            .put("four", 4)
            .put("five", 5)
            .build();
    assertMapEquals(map, "two", 2, "three", 3, "one", 1, "four", 4, "five", 5);
    assertEquals(Ordering.<String>natural().reverse(), map.comparator());
  }

  public void testBuilderComparator() {
    Comparator<String> comparator = Ordering.<String>natural().reverse();
    ImmutableSortedMap<String, Integer> map =
        new ImmutableSortedMap.Builder<String, Integer>(comparator)
            .put("one", 1)
            .put("two", 2)
            .put("three", 3)
            .put("four", 4)
            .put("five", 5)
            .build();
    assertMapEquals(map, "two", 2, "three", 3, "one", 1, "four", 4, "five", 5);
    assertThat(map.comparator()).isEqualTo(comparator);
  }

  public void testToImmutableSortedMap() {
    Collector<Entry<String, Integer>, ?, ImmutableSortedMap<String, Integer>> collector =
        toImmutableSortedMap(Entry::getKey, Entry::getValue);
    BiPredicate<ImmutableSortedMap<String, Integer>, ImmutableSortedMap<String, Integer>>
        equivalence =
            Equivalence.equals()
                .onResultOf(ImmutableSortedMap<String, Integer>::comparator)
                .and(Equivalence.equals().onResultOf(map -> map.entrySet().asList()))
                .and(Equivalence.equals());
    ImmutableSortedMap<String, Integer> expected =
        ImmutableSortedMap.<String, Integer>naturalOrder()
            .put("one", 1)
            .put("three", 3)
            .put("two", 2)
            .buildOrThrow();
    CollectorTester.of(collector, equivalence)
        .expectCollects(expected, mapEntry("one", 1), mapEntry("two", 2), mapEntry("three", 3));
  }

  public void testToImmutableSortedMap_withComparator() {
    Collector<Entry<String, Integer>, ?, ImmutableSortedMap<String, Integer>> collector =
        toImmutableSortedMap(String.CASE_INSENSITIVE_ORDER, Entry::getKey, Entry::getValue);
    BiPredicate<ImmutableSortedMap<String, Integer>, ImmutableSortedMap<String, Integer>>
        equivalence =
            Equivalence.equals()
                .onResultOf(ImmutableSortedMap<String, Integer>::comparator)
                .and(Equivalence.equals().onResultOf(map -> map.entrySet().asList()))
                .and(Equivalence.equals());
    ImmutableSortedMap<String, Integer> expected =
        ImmutableSortedMap.<String, Integer>orderedBy(String.CASE_INSENSITIVE_ORDER)
            .put("one", 1)
            .put("three", 3)
            .put("two", 2)
            .buildOrThrow();
    CollectorTester.of(collector, equivalence)
        .expectCollects(expected, mapEntry("one", 1), mapEntry("two", 2), mapEntry("three", 3));
  }

  public void testToImmutableSortedMap_exceptionOnDuplicateKey() {
    Collector<Entry<String, Integer>, ?, ImmutableSortedMap<String, Integer>> collector =
        toImmutableSortedMap(Entry::getKey, Entry::getValue);
    assertThrows(
        IllegalArgumentException.class,
        () -> Stream.of(mapEntry("one", 1), mapEntry("one", 11)).collect(collector));
  }

  public void testToImmutableSortedMap_withComparator_exceptionOnDuplicateKey() {
    Collector<Entry<String, Integer>, ?, ImmutableSortedMap<String, Integer>> collector =
        toImmutableSortedMap(String.CASE_INSENSITIVE_ORDER, Entry::getKey, Entry::getValue);
    assertThrows(
        IllegalArgumentException.class,
        () -> Stream.of(mapEntry("one", 1), mapEntry("one", 11)).collect(collector));
  }

  public void testToImmutableSortedMapMerging() {
    Collector<Entry<String, Integer>, ?, ImmutableSortedMap<String, Integer>> collector =
        toImmutableSortedMap(Entry::getKey, Entry::getValue, Integer::sum);
    Equivalence<ImmutableMap<String, Integer>> equivalence =
        Equivalence.equals().<Entry<String, Integer>>pairwise().onResultOf(ImmutableMap::entrySet);
    CollectorTester.of(collector, equivalence)
        .expectCollects(
            ImmutableSortedMap.of("one", 1, "three", 3, "two", 4),
            mapEntry("one", 1),
            mapEntry("two", 2),
            mapEntry("three", 3),
            mapEntry("two", 2));
  }

  public void testToImmutableSortedMapMerging_withComparator() {
    Collector<Entry<String, Integer>, ?, ImmutableSortedMap<String, Integer>> collector =
        toImmutableSortedMap(
            String.CASE_INSENSITIVE_ORDER, Entry::getKey, Entry::getValue, Integer::sum);
    Equivalence<ImmutableMap<String, Integer>> equivalence =
        Equivalence.equals().<Entry<String, Integer>>pairwise().onResultOf(ImmutableMap::entrySet);
    CollectorTester.of(collector, equivalence)
        .expectCollects(
            ImmutableSortedMap.of("one", 1, "three", 3, "two", 4),
            mapEntry("one", 1),
            mapEntry("two", 2),
            mapEntry("three", 3),
            mapEntry("two", 2));
  }

  // Other tests

  public void testNullGet() {
    ImmutableSortedMap<String, Integer> map = ImmutableSortedMap.of("one", 1);
    assertThat(map.get(null)).isNull();
  }

  @J2ktIncompatible
  @GwtIncompatible // NullPointerTester
  public void testNullPointers() {
    NullPointerTester tester = new NullPointerTester();
    tester.testAllPublicStaticMethods(ImmutableSortedMap.class);
    tester.testAllPublicInstanceMethods(ImmutableSortedMap.<String, Integer>naturalOrder());
    tester.testAllPublicInstanceMethods(ImmutableSortedMap.of());
    tester.testAllPublicInstanceMethods(ImmutableSortedMap.of("one", 1));
    tester.testAllPublicInstanceMethods(ImmutableSortedMap.of("one", 1, "two", 2, "three", 3));
  }

  public void testNullValuesInCopyOfMap() {
    for (int i = 1; i <= 10; i++) {
      for (int j = 0; j < i; j++) {
        Map<Integer, @Nullable Integer> source = new TreeMap<>();
        for (int k = 0; k < i; k++) {
          source.put(k, k);
        }
        source.put(j, null);
        assertThrows(NullPointerException.class, () -> ImmutableSortedMap.copyOf(source));
      }
    }
  }

  public void testNullValuesInCopyOfEntries() {
    for (int i = 1; i <= 10; i++) {
      for (int j = 0; j < i; j++) {
        Map<Integer, @Nullable Integer> source = new TreeMap<>();
        for (int k = 0; k < i; k++) {
          source.put(k, k);
        }
        source.put(j, null);
        assertThrows(
            NullPointerException.class, () -> ImmutableSortedMap.copyOf(source.entrySet()));
      }
    }
  }

  private static <K, V> void assertMapEquals(Map<K, V> map, Object... alternatingKeysAndValues) {
    Map<Object, Object> expected = new LinkedHashMap<>();
    for (int i = 0; i < alternatingKeysAndValues.length; i += 2) {
      expected.put(alternatingKeysAndValues[i], alternatingKeysAndValues[i + 1]);
    }
    assertThat(map).containsExactlyEntriesIn(expected).inOrder();
  }

  private static class IntHolder implements Serializable {
    private int value;

    IntHolder(int value) {
      this.value = value;
    }

    @Override
    public boolean equals(@Nullable Object o) {
      return (o instanceof IntHolder) && ((IntHolder) o).value == value;
    }

    @Override
    public int hashCode() {
      return value;
    }

    @GwtIncompatible @J2ktIncompatible private static final long serialVersionUID = 5;
  }

  public void testMutableValues() {
    IntHolder holderA = new IntHolder(1);
    IntHolder holderB = new IntHolder(2);
    Map<String, IntHolder> map = ImmutableSortedMap.of("a", holderA, "b", holderB);
    holderA.value = 3;
    assertTrue(map.entrySet().contains(immutableEntry("a", new IntHolder(3))));
    Map<String, Integer> intMap = ImmutableSortedMap.of("a", 3, "b", 2);
    assertEquals(intMap.hashCode(), map.entrySet().hashCode());
    assertEquals(intMap.hashCode(), map.hashCode());
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testViewSerialization() {
    Map<String, Integer> map = ImmutableSortedMap.of("one", 1, "two", 2, "three", 3);
    reserializeAndAssert(map.entrySet());
    reserializeAndAssert(map.keySet());
    assertEquals(new ArrayList<>(map.values()), new ArrayList<>(reserialize(map.values())));
  }

  public void testHeadMapInclusive() {
    Map<String, Integer> map =
        ImmutableSortedMap.of("one", 1, "two", 2, "three", 3).headMap("three", true);
    assertThat(map.entrySet())
        .containsExactly(immutableEntry("one", 1), immutableEntry("three", 3))
        .inOrder();
  }

  public void testHeadMapExclusive() {
    Map<String, Integer> map =
        ImmutableSortedMap.of("one", 1, "two", 2, "three", 3).headMap("three", false);
    assertThat(map.entrySet()).containsExactly(immutableEntry("one", 1));
  }

  public void testTailMapInclusive() {
    Map<String, Integer> map =
        ImmutableSortedMap.of("one", 1, "two", 2, "three", 3).tailMap("three", true);
    assertThat(map.entrySet())
        .containsExactly(immutableEntry("three", 3), immutableEntry("two", 2))
        .inOrder();
  }

  public void testTailMapExclusive() {
    Map<String, Integer> map =
        ImmutableSortedMap.of("one", 1, "two", 2, "three", 3).tailMap("three", false);
    assertThat(map.entrySet()).containsExactly(immutableEntry("two", 2));
  }

  public void testSubMapExclusiveExclusive() {
    Map<String, Integer> map =
        ImmutableSortedMap.of("one", 1, "two", 2, "three", 3).subMap("one", false, "two", false);
    assertThat(map.entrySet()).containsExactly(immutableEntry("three", 3));
  }

  public void testSubMapInclusiveExclusive() {
    Map<String, Integer> map =
        ImmutableSortedMap.of("one", 1, "two", 2, "three", 3).subMap("one", true, "two", false);
    assertThat(map.entrySet())
        .containsExactly(immutableEntry("one", 1), immutableEntry("three", 3))
        .inOrder();
  }

  public void testSubMapExclusiveInclusive() {
    Map<String, Integer> map =
        ImmutableSortedMap.of("one", 1, "two", 2, "three", 3).subMap("one", false, "two", true);
    assertThat(map.entrySet())
        .containsExactly(immutableEntry("three", 3), immutableEntry("two", 2))
        .inOrder();
  }

  public void testSubMapInclusiveInclusive() {
    Map<String, Integer> map =
        ImmutableSortedMap.of("one", 1, "two", 2, "three", 3).subMap("one", true, "two", true);
    assertThat(map.entrySet())
        .containsExactly(
            immutableEntry("one", 1), immutableEntry("three", 3), immutableEntry("two", 2))
        .inOrder();
  }

  private static class SelfComparableExample implements Comparable<SelfComparableExample> {
    @Override
    public int compareTo(SelfComparableExample o) {
      return 0;
    }
  }

  public void testBuilderGenerics_selfComparable() {
    ImmutableSortedMap.Builder<SelfComparableExample, Object> unusedNatural =
        ImmutableSortedMap.naturalOrder();

    ImmutableSortedMap.Builder<SelfComparableExample, Object> unusedReverse =
        ImmutableSortedMap.reverseOrder();
  }

  private static class SuperComparableExample extends SelfComparableExample {}

  public void testBuilderGenerics_superComparable() {
    ImmutableSortedMap.Builder<SuperComparableExample, Object> unusedNatural =
        ImmutableSortedMap.naturalOrder();

    ImmutableSortedMap.Builder<SuperComparableExample, Object> unusedReverse =
        ImmutableSortedMap.reverseOrder();
  }

  public void testSingletonArrayKey() {
    Comparator<Object[]> arrayComparator =
        (a, b) -> String.valueOf(a[0]).compareTo(String.valueOf(b[0]));
    Object[] objKey = new Object[] {"b"};
    ImmutableSortedMap<Object[], Integer> objMap =
        ImmutableSortedMap.<Object[], Integer>orderedBy(arrayComparator)
            .put(objKey, 42)
            .buildOrThrow();
    assertThat(objMap.size()).isEqualTo(1);
    assertThat(objMap.get(new Object[] {"b"})).isEqualTo(42);
    assertThat(objMap.get(new Object[] {"a"})).isNull();
    assertThat(objMap.keySet()).containsExactly((Object) objKey);
    assertThat(objMap.values()).containsExactly(42);
    assertThat(objMap.entrySet()).containsExactly(immutableEntry(objKey, 42));
    assertThat(objMap.headMap(new Object[] {"b"}, true)).isEqualTo(objMap);
    assertThat(objMap.headMap(new Object[] {"b"}, false)).isEmpty();
    assertThat(objMap.tailMap(new Object[] {"b"}, true)).isEqualTo(objMap);
    assertThat(objMap.tailMap(new Object[] {"b"}, false)).isEmpty();

    Comparator<String[]> strArrayComparator = (a, b) -> a[0].compareTo(b[0]);
    String[] strKey = new String[] {"x"};
    ImmutableSortedMap<String[], Integer> strMap =
        ImmutableSortedMap.<String[], Integer>orderedBy(strArrayComparator)
            .put(strKey, 7)
            .buildOrThrow();
    assertThat(strMap.size()).isEqualTo(1);
    assertThat(strMap.get(new String[] {"x"})).isEqualTo(7);
    assertThat(strMap.get(new String[] {"y"})).isNull();
    assertThat(strMap.keySet()).containsExactly((Object) strKey);
    assertThat(strMap.values()).containsExactly(7);
  }

  @GwtIncompatible // NavigableMap
  public void testSingletonArrayKeyDescending() {
    Comparator<Object[]> arrayComparator =
        (a, b) -> String.valueOf(a[0]).compareTo(String.valueOf(b[0]));
    ImmutableSortedMap<Object[], Integer> objMap =
        ImmutableSortedMap.<Object[], Integer>orderedBy(arrayComparator)
            .put(new Object[] {"b"}, 42)
            .buildOrThrow();
    assertThat(objMap.descendingMap().get(new Object[] {"b"})).isEqualTo(42);
    assertThat(objMap.descendingMap().size()).isEqualTo(1);

    Comparator<String[]> strArrayComparator = (a, b) -> a[0].compareTo(b[0]);
    ImmutableSortedMap<String[], Integer> strMap =
        ImmutableSortedMap.<String[], Integer>orderedBy(strArrayComparator)
            .put(new String[] {"x"}, 7)
            .buildOrThrow();
    assertThat(strMap.descendingMap().get(new String[] {"x"})).isEqualTo(7);
  }

  @J2ktIncompatible // unchecked cast of non-Comparable to Comparable segfaults on J2KT-native
  @GwtIncompatible // super-web TreeMap returns value without checking Comparable
  public void testSingletonNonComparableKeyGetReturnsNull() {
    Object key = new Object();
    ImmutableSortedMap<Object, String> map = ImmutableSortedMap.copyOf(singletonMap(key, "v"));
    assertThat(map.size()).isEqualTo(1);
    assertThat(map.get(key)).isNull();
    assertThat(map.get("not-a-key")).isNull();
    assertThat(map.values()).containsExactly("v");
  }

  public void testSingletonCaseInsensitiveComparator() {
    ImmutableSortedMap<String, Integer> map =
        ImmutableSortedMap.<String, Integer>orderedBy(String.CASE_INSENSITIVE_ORDER)
            .put("Alpha", 1)
            .buildOrThrow();
    assertThat(map.get("alpha")).isEqualTo(1);
    assertThat(map.get("ALPHA")).isEqualTo(1);
    assertThat(map.get("beta")).isNull();
    assertThat(map.entrySet().contains(immutableEntry("Alpha", 1))).isTrue();
    assertThat(map.entrySet().contains(immutableEntry("alpha", 2))).isFalse();
  }

  @GwtIncompatible // NavigableMap & super-web SingletonImmutableSet entrySet uses equals instead
  // of comparator
  public void testSingletonCaseInsensitiveComparatorJvmAndJ2kt() {
    ImmutableSortedMap<String, Integer> map =
        ImmutableSortedMap.<String, Integer>orderedBy(String.CASE_INSENSITIVE_ORDER)
            .put("Alpha", 1)
            .buildOrThrow();
    assertThat(map.entrySet().contains(immutableEntry("alpha", 1))).isTrue();
    assertThat(map.descendingMap().get("ALPHA")).isEqualTo(1);
  }

  @GwtIncompatible // NavigableMap
  public void testChainedSubMapAndDescendingMap() {
    ImmutableSortedMap<String, Integer> base =
        ImmutableSortedMap.of("a", 1, "b", 2, "c", 3, "d", 4, "e", 5);
    ImmutableSortedMap<String, Integer> sub = base.subMap("b", true, "e", false);
    assertThat(sub.entrySet())
        .containsExactly(immutableEntry("b", 2), immutableEntry("c", 3), immutableEntry("d", 4))
        .inOrder();
    ImmutableSortedMap<String, Integer> descSub = sub.descendingMap();
    assertThat(descSub.entrySet())
        .containsExactly(immutableEntry("d", 4), immutableEntry("c", 3), immutableEntry("b", 2))
        .inOrder();
    assertThat(descSub.get("c")).isEqualTo(3);
    assertThat(descSub.get("a")).isNull();
    assertThat(descSub.get("e")).isNull();
    assertThat(descSub.lowerKey("c")).isEqualTo("d");
    assertThat(descSub.higherKey("c")).isEqualTo("b");
    assertThat(descSub.subMap("d", true, "b", false).entrySet())
        .containsExactly(immutableEntry("d", 4), immutableEntry("c", 3))
        .inOrder();
    assertThat(descSub.subMap("c", true, "c", true).entrySet())
        .containsExactly(immutableEntry("c", 3));
    assertThat(descSub.descendingMap().comparator()).isEqualTo(base.comparator());
    assertThat(descSub.descendingMap().entrySet())
        .containsExactlyElementsIn(sub.entrySet())
        .inOrder();
    assertThat(base.descendingMap().descendingMap().comparator()).isEqualTo(base.comparator());

    // Comparator.reverseOrder() round-trip (symmetric even on JDK 8-9 (before JDK-8171826) and
    // Android API 24-33, where Collections.reverseOrder wrapped naturalOrder/reverseOrder in
    // ReverseComparator2).
    Comparator<String> jdkReverse = Comparator.reverseOrder();
    ImmutableSortedMap<String, Integer> revBase =
        ImmutableSortedMap.<String, Integer>orderedBy(jdkReverse)
            .put("a", 1)
            .put("b", 2)
            .put("c", 3)
            .buildOrThrow();
    ImmutableSortedMap<String, Integer> revDesc = revBase.descendingMap();
    assertThat(revDesc.comparator()).isEqualTo(Comparator.<String>naturalOrder());
    assertThat(revDesc.entrySet())
        .containsExactly(immutableEntry("a", 1), immutableEntry("b", 2), immutableEntry("c", 3))
        .inOrder();
    assertThat(revDesc.descendingMap().comparator()).isEqualTo(jdkReverse);
  }

  @GwtIncompatible // NavigableMap & incompatible-key CCE
  @SuppressWarnings("CollectionIncompatibleType")
  public void testJdkNaturalOrderComparatorLookupAndDescendingRoundTrip() {
    Comparator<String> jdkNatural = Comparator.naturalOrder();
    ImmutableSortedMap<String, Integer> map =
        ImmutableSortedMap.<String, Integer>orderedBy(jdkNatural)
            .put("a", 1)
            .put("b", 2)
            .put("c", 3)
            .buildOrThrow();
    assertThat(map.get("b")).isEqualTo(2);
    assertThat(map.get(42)).isNull();
    assertThat(map.headMap("b", true).keySet()).containsExactly("a", "b").inOrder();
    assertThat(map.descendingMap().comparator()).isEqualTo(Comparator.<String>reverseOrder());
    assertThat(map.descendingMap().descendingMap().comparator()).isEqualTo(jdkNatural);
  }

  @GwtIncompatible // NavigableMap
  public void testSingletonArrayValue() {
    Object[] value = new Object[] {"v"};
    ImmutableSortedMap<String, Object[]> map = ImmutableSortedMap.of("k", value);
    assertThat(map.get("k")).isSameInstanceAs(value);
    assertThat(map.containsValue(value)).isTrue();
    assertThat(map.values()).hasSize(1);
    assertThat(map.values().asList().get(0)).isSameInstanceAs(value);
    assertThat(map.entrySet()).containsExactly(immutableEntry("k", value));
    assertThat(map.descendingMap().get("k")).isSameInstanceAs(value);
    Object[] seen = new Object[1];
    map.forEach((k, v) -> seen[0] = v);
    assertThat(seen[0]).isSameInstanceAs(value);
  }

  @GwtIncompatible // NavigableMap
  public void testSingletonDescendingComparatorRoundTrip() {
    Comparator<String> jdkNatural = Comparator.naturalOrder();
    Comparator<String> jdkReverse = Comparator.reverseOrder();
    ImmutableSortedMap<String, Integer> natOne =
        ImmutableSortedMap.<String, Integer>orderedBy(jdkNatural).put("a", 1).buildOrThrow();
    assertThat(natOne.descendingMap().comparator()).isEqualTo(jdkReverse);
    assertThat(natOne.descendingMap().descendingMap().comparator()).isEqualTo(jdkNatural);

    ImmutableSortedMap<String, Integer> revOne =
        ImmutableSortedMap.<String, Integer>orderedBy(jdkReverse).put("a", 1).buildOrThrow();
    assertThat(revOne.descendingMap().comparator()).isEqualTo(jdkNatural);
    assertThat(revOne.descendingMap().descendingMap().comparator()).isEqualTo(jdkReverse);
  }

  public void testSubMapToSingletonArrayKey() {
    Comparator<Object[]> arrayComparator =
        (a, b) -> String.valueOf(a[0]).compareTo(String.valueOf(b[0]));
    Object[] keyA = new Object[] {"a"};
    Object[] keyB = new Object[] {"b"};
    Object[] keyC = new Object[] {"c"};
    ImmutableSortedMap<Object[], Integer> map =
        ImmutableSortedMap.<Object[], Integer>orderedBy(arrayComparator)
            .put(keyA, 1)
            .put(keyB, 2)
            .put(keyC, 3)
            .buildOrThrow();

    ImmutableSortedMap<Object[], Integer> singleSub =
        map.subMap(new Object[] {"b"}, true, new Object[] {"b"}, true);
    assertThat(singleSub.size()).isEqualTo(1);
    assertThat(singleSub.get(new Object[] {"b"})).isEqualTo(2);
    assertThat(singleSub.get(new Object[] {"a"})).isNull();
    assertThat(singleSub.keySet()).containsExactly((Object) keyB);
    assertThat(singleSub.values()).containsExactly(2);
    assertThat(singleSub.entrySet()).containsExactly(immutableEntry(keyB, 2));

    ImmutableSortedMap<Object[], Integer> singleHead = map.headMap(new Object[] {"a"}, true);
    assertThat(singleHead.size()).isEqualTo(1);
    assertThat(singleHead.get(new Object[] {"a"})).isEqualTo(1);

    ImmutableSortedMap<Object[], Integer> singleTail = map.tailMap(new Object[] {"c"}, true);
    assertThat(singleTail.size()).isEqualTo(1);
    assertThat(singleTail.get(new Object[] {"c"})).isEqualTo(3);
  }

  @GwtIncompatible // fromPreSorted
  public void testFromPreSortedOversizedBackingArray() {
    // Default builder capacity grows 4 -> 7 in both current and java7; current trims on build(),
    // while java7 retains the length-7 backing array and exercises the KeysAndValues fallback.
    ImmutableList.Builder<String> keyBuilder = ImmutableList.builder();
    ImmutableList.Builder<Integer> valueBuilder = ImmutableList.builder();
    for (int i = 0; i < 5; i++) {
      keyBuilder.add("k" + i);
      valueBuilder.add(i);
    }
    ImmutableSortedMap<String, Integer> map =
        ImmutableSortedMap.fromPreSorted(
            Ordering.natural(), keyBuilder.build(), valueBuilder.build());
    assertThat(map.size()).isEqualTo(5);
    assertThat(map.get("k2")).isEqualTo(2);
    assertThat(map.get("missing")).isNull();
    assertThat(map.keySet()).containsExactly("k0", "k1", "k2", "k3", "k4").inOrder();
    assertThat(map.values()).containsExactly(0, 1, 2, 3, 4).inOrder();
    assertThat(map.subMap("k1", true, "k3", true).keySet())
        .containsExactly("k1", "k2", "k3")
        .inOrder();
    assertThat(map.descendingMap().keySet())
        .containsExactly("k4", "k3", "k2", "k1", "k0")
        .inOrder();
  }

  @GwtIncompatible // fromPreSorted
  public void testFromPreSortedSubListInputs() {
    // ImmutableList.subList returns null from internalArray() in current (exercising the null-array
    // KeysAndValues fallback) and exposes a non-null sliced internalArray() with start > 0 or end <
    // length in java7 (exercising the slice/length guards and KeysAndValues fallback).
    ImmutableList<String> fullKeys = ImmutableList.of("k0", "k1", "k2", "k3", "k4", "k5");
    ImmutableList<Integer> fullValues = ImmutableList.of(0, 1, 2, 3, 4, 5);

    ImmutableSortedMap<String, Integer> prefix =
        ImmutableSortedMap.fromPreSorted(
            Ordering.natural(), fullKeys.subList(0, 5), fullValues.subList(0, 5));
    assertThat(prefix.isPartialView()).isTrue();
    assertThat(prefix.size()).isEqualTo(5);
    assertThat(prefix.get("k2")).isEqualTo(2);
    assertThat(prefix.get("k5")).isNull();
    assertThat(prefix.keySet()).containsExactly("k0", "k1", "k2", "k3", "k4").inOrder();
    assertThat(prefix.values()).containsExactly(0, 1, 2, 3, 4).inOrder();

    ImmutableSortedMap<String, Integer> shifted =
        ImmutableSortedMap.fromPreSorted(
            Ordering.natural(), fullKeys.subList(1, 5), fullValues.subList(1, 5));
    assertThat(shifted.isPartialView()).isTrue();
    assertThat(shifted.size()).isEqualTo(4);
    assertThat(shifted.get("k0")).isNull();
    assertThat(shifted.get("k2")).isEqualTo(2);
    assertThat(shifted.get("k5")).isNull();
    assertThat(shifted.keySet()).containsExactly("k1", "k2", "k3", "k4").inOrder();
    assertThat(shifted.values()).containsExactly(1, 2, 3, 4).inOrder();

    ImmutableSortedMap<String, Integer> keysOnlySliced =
        ImmutableSortedMap.fromPreSorted(
            Ordering.natural(), fullKeys.subList(0, 5), ImmutableList.of(0, 1, 2, 3, 4));
    assertThat(keysOnlySliced.isPartialView()).isTrue();
    assertThat(keysOnlySliced.get("k4")).isEqualTo(4);
    assertThat(keysOnlySliced.get("k5")).isNull();

    ImmutableSortedMap<String, Integer> valuesOnlyPrefixSliced =
        ImmutableSortedMap.fromPreSorted(
            Ordering.natural(),
            ImmutableList.of("k0", "k1", "k2", "k3", "k4"),
            fullValues.subList(0, 5));
    assertThat(valuesOnlyPrefixSliced.isPartialView()).isTrue();
    assertThat(valuesOnlyPrefixSliced.values()).containsExactly(0, 1, 2, 3, 4).inOrder();

    ImmutableSortedMap<String, Integer> valuesOnlySliced =
        ImmutableSortedMap.fromPreSorted(
            Ordering.natural(),
            ImmutableList.of("k0", "k1", "k2", "k3", "k4"),
            fullValues.subList(1, 6));
    assertThat(valuesOnlySliced.isPartialView()).isTrue();
    assertThat(valuesOnlySliced.get("k0")).isEqualTo(1);
    assertThat(valuesOnlySliced.get("k4")).isEqualTo(5);
    assertThat(valuesOnlySliced.values()).containsExactly(1, 2, 3, 4, 5).inOrder();
  }

  @GwtIncompatible // NavigableMap
  public void testDescendingKeySet_emptyMaps() {
    ImmutableSortedMap<String, Integer> emptyNatural = ImmutableSortedMap.of();
    ImmutableSortedSet<String> naturalDesc = emptyNatural.descendingKeySet();
    assertThat(naturalDesc).isSameInstanceAs(emptyNatural.keySet().descendingSet());
    assertThat(naturalDesc.comparator().compare("a", "b")).isGreaterThan(0);
    assertThat(naturalDesc.descendingSet().comparator()).isEqualTo(Ordering.natural());

    Comparator<String> jdkNatural = Comparator.naturalOrder();
    Comparator<String> jdkReverse = Comparator.reverseOrder();
    ImmutableSortedMap<String, Integer> emptyJdkNat =
        ImmutableSortedMap.<String, Integer>orderedBy(jdkNatural).buildOrThrow();
    assertThat(emptyJdkNat.descendingKeySet().comparator()).isEqualTo(jdkReverse);
    assertThat(emptyJdkNat.descendingKeySet().descendingSet().comparator().compare("a", "b"))
        .isLessThan(0);

    ImmutableSortedMap<String, Integer> emptyJdkRev =
        ImmutableSortedMap.<String, Integer>orderedBy(jdkReverse).buildOrThrow();
    assertThat(emptyJdkRev.descendingKeySet().comparator()).isEqualTo(jdkNatural);
    assertThat(emptyJdkRev.descendingKeySet().descendingSet().comparator().compare("a", "b"))
        .isGreaterThan(0);

    ImmutableSortedMap<String, Integer> emptyCustom =
        ImmutableSortedMap.<String, Integer>orderedBy(String.CASE_INSENSITIVE_ORDER).buildOrThrow();
    assertThat(emptyCustom.descendingKeySet().comparator().compare("a", "B")).isGreaterThan(0);
    assertThat(emptyCustom.descendingKeySet().descendingSet().comparator())
        .isEqualTo(String.CASE_INSENSITIVE_ORDER);
  }

  @GwtIncompatible // NavigableMap
  public void testDescendingKeySet_nonEmptyAndSubMaps() {
    ImmutableSortedMap<String, Integer> singleton = ImmutableSortedMap.of("a", 1);
    assertThat(singleton.descendingKeySet()).containsExactly("a");
    assertThat(singleton.descendingKeySet().comparator().compare("a", "b")).isGreaterThan(0);
    assertThat(singleton.descendingKeySet().descendingSet().comparator())
        .isEqualTo(Ordering.natural());

    ImmutableSortedMap<String, Integer> multi =
        ImmutableSortedMap.of("a", 1, "b", 2, "c", 3, "d", 4);
    assertThat(multi.descendingKeySet()).containsExactly("d", "c", "b", "a").inOrder();
    assertThat(multi.descendingKeySet().descendingSet().comparator()).isEqualTo(Ordering.natural());

    ImmutableSortedMap<String, Integer> sub = multi.subMap("b", true, "c", true);
    assertThat(sub.descendingKeySet()).containsExactly("c", "b").inOrder();
    assertThat(sub.descendingKeySet().descendingSet().comparator()).isEqualTo(Ordering.natural());

    Comparator<String> jdkNatural = Comparator.naturalOrder();
    Comparator<String> jdkReverse = Comparator.reverseOrder();
    ImmutableSortedMap<String, Integer> jdkNatMap =
        ImmutableSortedMap.<String, Integer>orderedBy(jdkNatural)
            .put("a", 1)
            .put("b", 2)
            .buildOrThrow();
    assertThat(jdkNatMap.descendingKeySet()).containsExactly("b", "a").inOrder();
    assertThat(jdkNatMap.descendingKeySet().comparator()).isEqualTo(jdkReverse);

    ImmutableSortedMap<String, Integer> customMap =
        ImmutableSortedMap.<String, Integer>orderedBy(String.CASE_INSENSITIVE_ORDER)
            .put("a", 1)
            .put("b", 2)
            .buildOrThrow();
    assertThat(customMap.descendingKeySet()).containsExactly("b", "a").inOrder();
    assertThat(customMap.descendingKeySet().descendingSet().comparator())
        .isEqualTo(String.CASE_INSENSITIVE_ORDER);
  }

  @J2ktIncompatible // kotlin.comparisons.ReversedComparator does not override equals()
  @GwtIncompatible // NavigableMap
  public void testDescendingKeySet_comparatorMatchesCollectionsReverseOrder() {
    ImmutableSortedMap<String, Integer> emptyNatural = ImmutableSortedMap.of();
    assertThat(emptyNatural.descendingKeySet().comparator())
        .isEqualTo(Collections.reverseOrder(Ordering.natural()));
    ImmutableSortedMap<String, Integer> multi = ImmutableSortedMap.of("a", 1, "b", 2);
    assertThat(multi.descendingKeySet().comparator())
        .isEqualTo(multi.keySet().descendingSet().comparator());
    ImmutableSortedMap<String, Integer> emptyCustom =
        ImmutableSortedMap.<String, Integer>orderedBy(String.CASE_INSENSITIVE_ORDER).buildOrThrow();
    assertThat(emptyCustom.descendingKeySet().comparator())
        .isEqualTo(Collections.reverseOrder(String.CASE_INSENSITIVE_ORDER));
  }
}
