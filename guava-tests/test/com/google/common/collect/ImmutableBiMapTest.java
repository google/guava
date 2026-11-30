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

package com.google.common.collect;

import static com.google.common.collect.ImmutableBiMap.toImmutableBiMap;
import static com.google.common.collect.Maps.immutableEntry;
import static com.google.common.collect.Sets.newHashSet;
import static com.google.common.collect.testing.Helpers.mapEntry;
import static com.google.common.testing.SerializableTester.reserializeAndAssert;
import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;
import static java.util.Arrays.asList;
import static java.util.Collections.singletonMap;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.base.Equivalence;
import com.google.common.collect.ImmutableBiMap.Builder;
import com.google.common.collect.testing.AnEnum;
import com.google.common.collect.testing.features.CollectionFeature;
import com.google.common.collect.testing.features.CollectionSize;
import com.google.common.collect.testing.features.MapFeature;
import com.google.common.collect.testing.google.BiMapGenerators.ImmutableBiMapCopyOfEntriesGenerator;
import com.google.common.collect.testing.google.BiMapGenerators.ImmutableBiMapCopyOfGenerator;
import com.google.common.collect.testing.google.BiMapGenerators.ImmutableBiMapGenerator;
import com.google.common.collect.testing.google.BiMapInverseTester;
import com.google.common.collect.testing.google.BiMapTestSuiteBuilder;
import com.google.common.collect.testing.google.TestStringBiMapGenerator;
import com.google.common.testing.CollectorTester;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.Spliterator;
import java.util.TreeMap;
import java.util.stream.Collector;
import java.util.stream.Stream;
import junit.framework.Test;
import junit.framework.TestCase;
import junit.framework.TestSuite;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Tests for {@link ImmutableBiMap}.
 *
 * @author Jared Levy
 */
@GwtCompatible
@NullMarked
public class ImmutableBiMapTest extends TestCase {

  // TODO: Reduce duplication of ImmutableMapTest code

  @J2ktIncompatible
  @GwtIncompatible // suite
  @AndroidIncompatible // test-suite builders
  public static Test suite() {
    TestSuite suite = new TestSuite();

    suite.addTest(
        BiMapTestSuiteBuilder.using(new ImmutableBiMapGenerator())
            .named("ImmutableBiMap")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.KNOWN_ORDER,
                MapFeature.REJECTS_DUPLICATES_AT_CREATION,
                MapFeature.ALLOWS_ANY_NULL_QUERIES)
            .suppressing(BiMapInverseTester.getInverseSameAfterSerializingMethods())
            .suppressing(BiMapInverseTester.getInverseSameMethod())
            .createTestSuite());
    suite.addTest(
        BiMapTestSuiteBuilder.using(
                new TestStringBiMapGenerator() {
                  @Override
                  protected BiMap<String, String> create(Entry<String, String>[] entries) {
                    return ImmutableBiMap.<String, String>builder()
                        .putAll(asList(entries))
                        .buildJdkBacked();
                  }
                })
            .named("ImmutableBiMap [JDK backed]")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.KNOWN_ORDER,
                MapFeature.REJECTS_DUPLICATES_AT_CREATION,
                MapFeature.ALLOWS_ANY_NULL_QUERIES)
            .suppressing(BiMapInverseTester.getInverseSameAfterSerializingMethods())
            .suppressing(BiMapInverseTester.getInverseSameMethod())
            .createTestSuite());
    suite.addTest(
        BiMapTestSuiteBuilder.using(new ImmutableBiMapCopyOfGenerator())
            .named("ImmutableBiMap.copyOf[Map]")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.KNOWN_ORDER,
                MapFeature.ALLOWS_ANY_NULL_QUERIES)
            .suppressing(BiMapInverseTester.getInverseSameAfterSerializingMethods())
            .suppressing(BiMapInverseTester.getInverseSameMethod())
            .createTestSuite());
    suite.addTest(
        BiMapTestSuiteBuilder.using(new ImmutableBiMapCopyOfEntriesGenerator())
            .named("ImmutableBiMap.copyOf[Iterable<Entry>]")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.KNOWN_ORDER,
                MapFeature.REJECTS_DUPLICATES_AT_CREATION,
                MapFeature.ALLOWS_ANY_NULL_QUERIES)
            .suppressing(BiMapInverseTester.getInverseSameAfterSerializingMethods())
            .suppressing(BiMapInverseTester.getInverseSameMethod())
            .createTestSuite());
    suite.addTestSuite(ImmutableBiMapTest.class);

    return suite;
  }

  // Creation tests

  public void testEmptyBuilder() {
    ImmutableBiMap<String, Integer> map = new Builder<String, Integer>().build();
    assertEquals(Collections.<String, Integer>emptyMap(), map);
    assertEquals(Collections.<Integer, String>emptyMap(), map.inverse());
    assertThat(map).isSameInstanceAs(ImmutableBiMap.of());
  }

  public void testSingletonBuilder() {
    ImmutableBiMap<String, Integer> map = new Builder<String, Integer>().put("one", 1).build();
    assertMapEquals(map, "one", 1);
    assertMapEquals(map.inverse(), 1, "one");
  }

  public void testBuilder_withImmutableEntry() {
    ImmutableBiMap<String, Integer> map =
        new Builder<String, Integer>().put(immutableEntry("one", 1)).build();
    assertMapEquals(map, "one", 1);
  }

  public void testBuilder() {
    ImmutableBiMap<String, Integer> map =
        ImmutableBiMap.<String, Integer>builder()
            .put("one", 1)
            .put("two", 2)
            .put("three", 3)
            .put("four", 4)
            .put("five", 5)
            .build();
    assertMapEquals(map, "one", 1, "two", 2, "three", 3, "four", 4, "five", 5);
    assertMapEquals(map.inverse(), 1, "one", 2, "two", 3, "three", 4, "four", 5, "five");
  }

  @GwtIncompatible
  public void testBuilderExactlySizedReusesArray() {
    ImmutableBiMap.Builder<Integer, Integer> builder = ImmutableBiMap.builderWithExpectedSize(10);
    @Nullable Object[] builderArray = builder.alternatingKeysAndValues;
    for (int i = 0; i < 10; i++) {
      builder.put(i, i);
    }
    @Nullable Object[] builderArrayAfterPuts = builder.alternatingKeysAndValues;
    RegularImmutableBiMap<Integer, Integer> map =
        (RegularImmutableBiMap<Integer, Integer>) builder.buildOrThrow();
    Object[] mapInternalArray = map.alternatingKeysAndValues;
    assertThat(builderArrayAfterPuts).isSameInstanceAs(builderArray);
    assertThat(mapInternalArray).isSameInstanceAs(builderArray);
  }

  public void testBuilder_orderEntriesByValue() {
    ImmutableBiMap<String, Integer> map =
        ImmutableBiMap.<String, Integer>builder()
            .orderEntriesByValue(Ordering.natural())
            .put("three", 3)
            .put("one", 1)
            .put("five", 5)
            .put("four", 4)
            .put("two", 2)
            .build();
    assertMapEquals(map, "one", 1, "two", 2, "three", 3, "four", 4, "five", 5);
    assertMapEquals(map.inverse(), 1, "one", 2, "two", 3, "three", 4, "four", 5, "five");
  }

  public void testBuilder_orderEntriesByValueAfterExactSizeBuild() {
    ImmutableBiMap.Builder<String, Integer> builder =
        new ImmutableBiMap.Builder<String, Integer>(2).put("four", 4).put("one", 1);
    ImmutableMap<String, Integer> keyOrdered = builder.build();
    ImmutableMap<String, Integer> valueOrdered =
        builder.orderEntriesByValue(Ordering.natural()).build();
    assertMapEquals(keyOrdered, "four", 4, "one", 1);
    assertMapEquals(valueOrdered, "one", 1, "four", 4);
  }

  public void testBuilder_orderEntriesByValue_usedTwiceFails() {
    ImmutableBiMap.Builder<String, Integer> builder =
        new Builder<String, Integer>().orderEntriesByValue(Ordering.natural());
    assertThrows(
        IllegalStateException.class, () -> builder.orderEntriesByValue(Ordering.natural()));
  }

  public void testBuilderPutAllWithEmptyMap() {
    ImmutableBiMap<String, Integer> map =
        new Builder<String, Integer>().putAll(Collections.emptyMap()).build();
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

    ImmutableBiMap<String, Integer> map =
        new Builder<String, Integer>().putAll(toPut).putAll(moreToPut).build();
    assertMapEquals(map, "one", 1, "two", 2, "three", 3, "four", 4, "five", 5);
    assertMapEquals(map.inverse(), 1, "one", 2, "two", 3, "three", 4, "four", 5, "five");
  }

  public void testBuilderReuse() {
    Builder<String, Integer> builder = new Builder<>();
    ImmutableBiMap<String, Integer> mapOne = builder.put("one", 1).put("two", 2).build();
    ImmutableBiMap<String, Integer> mapTwo = builder.put("three", 3).put("four", 4).build();

    assertMapEquals(mapOne, "one", 1, "two", 2);
    assertMapEquals(mapOne.inverse(), 1, "one", 2, "two");
    assertMapEquals(mapTwo, "one", 1, "two", 2, "three", 3, "four", 4);
    assertMapEquals(mapTwo.inverse(), 1, "one", 2, "two", 3, "three", 4, "four");
  }

  public void testBuilderPutNullKey() {
    Builder<String, Integer> builder = new Builder<>();
    assertThrows(NullPointerException.class, () -> builder.put(null, 1));
  }

  public void testBuilderPutNullValue() {
    Builder<String, Integer> builder = new Builder<>();
    assertThrows(NullPointerException.class, () -> builder.put("one", null));
  }

  public void testBuilderPutNullKeyViaPutAll() {
    Builder<String, Integer> builder = new Builder<>();
    assertThrows(
        NullPointerException.class, () -> builder.putAll(Collections.singletonMap(null, 1)));
  }

  public void testBuilderPutNullValueViaPutAll() {
    Builder<String, Integer> builder = new Builder<>();
    assertThrows(
        NullPointerException.class, () -> builder.putAll(Collections.singletonMap("one", null)));
  }

  @SuppressWarnings("AlwaysThrows")
  public void testPuttingTheSameKeyTwiceThrowsOnBuild() {
    Builder<String, Integer> builder =
        new Builder<String, Integer>()
            .put("one", 1)
            .put("one", 1); // throwing on this line would be even better

    IllegalArgumentException expected =
        assertThrows(IllegalArgumentException.class, () -> builder.build());
    assertThat(expected).hasMessageThat().contains("one");
  }

  public void testOf() {
    assertMapEquals(ImmutableBiMap.of("one", 1), "one", 1);
    assertMapEquals(ImmutableBiMap.of("one", 1).inverse(), 1, "one");
    assertMapEquals(ImmutableBiMap.of("one", 1, "two", 2), "one", 1, "two", 2);
    assertMapEquals(ImmutableBiMap.of("one", 1, "two", 2).inverse(), 1, "one", 2, "two");
    assertMapEquals(
        ImmutableBiMap.of("one", 1, "two", 2, "three", 3), "one", 1, "two", 2, "three", 3);
    assertMapEquals(
        ImmutableBiMap.of("one", 1, "two", 2, "three", 3).inverse(),
        1,
        "one",
        2,
        "two",
        3,
        "three");
    assertMapEquals(
        ImmutableBiMap.of("one", 1, "two", 2, "three", 3, "four", 4),
        "one",
        1,
        "two",
        2,
        "three",
        3,
        "four",
        4);
    assertMapEquals(
        ImmutableBiMap.of("one", 1, "two", 2, "three", 3, "four", 4).inverse(),
        1,
        "one",
        2,
        "two",
        3,
        "three",
        4,
        "four");
    assertMapEquals(
        ImmutableBiMap.of("one", 1, "two", 2, "three", 3, "four", 4, "five", 5),
        "one",
        1,
        "two",
        2,
        "three",
        3,
        "four",
        4,
        "five",
        5);
    assertMapEquals(
        ImmutableBiMap.of("one", 1, "two", 2, "three", 3, "four", 4, "five", 5).inverse(),
        1,
        "one",
        2,
        "two",
        3,
        "three",
        4,
        "four",
        5,
        "five");
    assertMapEquals(
        ImmutableBiMap.of(
            "one", 1,
            "two", 2,
            "three", 3,
            "four", 4,
            "five", 5,
            "six", 6),
        "one",
        1,
        "two",
        2,
        "three",
        3,
        "four",
        4,
        "five",
        5,
        "six",
        6);
    assertMapEquals(
        ImmutableBiMap.of(
            "one", 1,
            "two", 2,
            "three", 3,
            "four", 4,
            "five", 5,
            "six", 6,
            "seven", 7),
        "one",
        1,
        "two",
        2,
        "three",
        3,
        "four",
        4,
        "five",
        5,
        "six",
        6,
        "seven",
        7);
    assertMapEquals(
        ImmutableBiMap.of(
            "one", 1,
            "two", 2,
            "three", 3,
            "four", 4,
            "five", 5,
            "six", 6,
            "seven", 7,
            "eight", 8),
        "one",
        1,
        "two",
        2,
        "three",
        3,
        "four",
        4,
        "five",
        5,
        "six",
        6,
        "seven",
        7,
        "eight",
        8);
    assertMapEquals(
        ImmutableBiMap.of(
            "one", 1,
            "two", 2,
            "three", 3,
            "four", 4,
            "five", 5,
            "six", 6,
            "seven", 7,
            "eight", 8,
            "nine", 9),
        "one",
        1,
        "two",
        2,
        "three",
        3,
        "four",
        4,
        "five",
        5,
        "six",
        6,
        "seven",
        7,
        "eight",
        8,
        "nine",
        9);
    assertMapEquals(
        ImmutableBiMap.of(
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
        "one",
        1,
        "two",
        2,
        "three",
        3,
        "four",
        4,
        "five",
        5,
        "six",
        6,
        "seven",
        7,
        "eight",
        8,
        "nine",
        9,
        "ten",
        10);
  }

  public void testOfNullKey() {
    assertThrows(NullPointerException.class, () -> ImmutableBiMap.of(null, 1));

    assertThrows(NullPointerException.class, () -> ImmutableBiMap.of("one", 1, null, 2));
  }

  public void testOfNullValue() {
    assertThrows(NullPointerException.class, () -> ImmutableBiMap.of("one", null));

    assertThrows(NullPointerException.class, () -> ImmutableBiMap.of("one", 1, "two", null));
  }

  @SuppressWarnings({"AlwaysThrows", "DistinctVarargsChecker"})
  public void testOfWithDuplicateKey() {
    IllegalArgumentException expected =
        assertThrows(IllegalArgumentException.class, () -> ImmutableBiMap.of("one", 1, "one", 1));
    assertThat(expected).hasMessageThat().contains("one");
  }

  @SuppressWarnings({
    "AlwaysThrows",
    "DistinctVarargsChecker"
  }) // verifying null validation runs before duplicate conflict checks
  public void testOfNullCheckPrecedesDuplicateConflict() {
    assertThrows(NullPointerException.class, () -> ImmutableBiMap.of("a", 1, "a", null));
    assertThrows(NullPointerException.class, () -> ImmutableBiMap.of("a", 1, "a", 2, "b", null));
    assertThrows(NullPointerException.class, () -> ImmutableBiMap.of("a", 1, "b", 1, null, 2));
    assertThrows(NullPointerException.class, () -> ImmutableBiMap.of("a", 1, "b", 1, "c", null));
  }

  public void testOfEntries() {
    assertMapEquals(ImmutableBiMap.ofEntries(entry("one", 1), entry("two", 2)), "one", 1, "two", 2);
  }

  public void testOfEntriesNull() {
    Entry<@Nullable Integer, Integer> nullKey = entry(null, 23);
    assertThrows(NullPointerException.class, () -> ImmutableBiMap.ofEntries(nullKey));
    Entry<Integer, @Nullable Integer> nullValue =
        ImmutableBiMapTest.<@Nullable Integer>entry(23, null);
    assertThrows(NullPointerException.class, () -> ImmutableBiMap.ofEntries(nullValue));
  }

  private static <T extends @Nullable Object> Entry<T, T> entry(T key, T value) {
    return new AbstractMap.SimpleImmutableEntry<>(key, value);
  }

  public void testCopyOfEmptyMap() {
    ImmutableBiMap<String, Integer> copy = ImmutableBiMap.copyOf(Collections.emptyMap());
    assertEquals(Collections.<String, Integer>emptyMap(), copy);
    assertThat(ImmutableBiMap.copyOf(copy)).isSameInstanceAs(copy);
    assertThat(copy).isSameInstanceAs(ImmutableBiMap.of());
  }

  public void testCopyOfSingletonMap() {
    ImmutableBiMap<String, Integer> copy = ImmutableBiMap.copyOf(singletonMap("one", 1));
    assertMapEquals(copy, "one", 1);
    assertThat(ImmutableBiMap.copyOf(copy)).isSameInstanceAs(copy);
  }

  public void testCopyOf() {
    Map<String, Integer> original = new LinkedHashMap<>();
    original.put("one", 1);
    original.put("two", 2);
    original.put("three", 3);

    ImmutableBiMap<String, Integer> copy = ImmutableBiMap.copyOf(original);
    assertMapEquals(copy, "one", 1, "two", 2, "three", 3);
    assertThat(ImmutableBiMap.copyOf(copy)).isSameInstanceAs(copy);
  }

  public void testHostileToArrayCannotPoisonImmutability() {
    Map<String, Integer> backing = new LinkedHashMap<>();
    backing.put("one", 1);
    backing.put("two", 2);
    backing.put("three", 3);

    List<@Nullable Object[]> leakedObjectArrays = new ArrayList<>();
    Set<Entry<String, Integer>> hostileEntries =
        new ForwardingSet<Entry<String, Integer>>() {
          @Override
          protected Set<Entry<String, Integer>> delegate() {
            return backing.entrySet();
          }

          @Override
          public @Nullable Object[] toArray() {
            @Nullable Object[] array = super.toArray();
            leakedObjectArrays.add(array);
            if (array.length > 0) {
              array[0] = mapEntry("poison", 99);
            }
            return array;
          }

          @Override
          @SuppressWarnings({
            "nullness",
            "unchecked"
          }) // b/192354773 in our checker affects toArray declarations
          public <T extends @Nullable Object> T[] toArray(T[] array) {
            T[] result = super.toArray(array);
            leakedObjectArrays.add(result);
            if (result.length > 0) {
              result[0] = (T) mapEntry("poison", 99);
            }
            return result;
          }
        };
    Map<String, Integer> hostileMap =
        new ForwardingMap<String, Integer>() {
          @Override
          protected Map<String, Integer> delegate() {
            return backing;
          }

          @Override
          public Set<Entry<String, Integer>> entrySet() {
            return hostileEntries;
          }
        };

    ImmutableBiMap<String, Integer> fromEntries = ImmutableBiMap.copyOf(hostileEntries);
    ImmutableBiMap<String, Integer> fromMap = ImmutableBiMap.copyOf(hostileMap);
    ImmutableBiMap<String, Integer> fromBuilderEntries =
        ImmutableBiMap.<String, Integer>builder().putAll(hostileEntries).buildOrThrow();
    ImmutableBiMap<String, Integer> fromBuilderMap =
        ImmutableBiMap.<String, Integer>builder().putAll(hostileMap).buildOrThrow();

    @SuppressWarnings({"unchecked", "rawtypes"}) // creating a typed Entry<String, Integer>[]
    Entry<String, Integer>[] varargsEntries =
        new Entry[] {
          new AbstractMap.SimpleEntry<>("one", 1),
          new AbstractMap.SimpleEntry<>("two", 2),
          new AbstractMap.SimpleEntry<>("three", 3),
        };
    ImmutableBiMap<String, Integer> fromOfEntries = ImmutableBiMap.ofEntries(varargsEntries);

    // Mutate every leaked/input array and mutable Entry after construction.
    for (@Nullable Object[] leaked : leakedObjectArrays) {
      for (int i = 0; i < leaked.length; i++) {
        leaked[i] = null;
      }
    }
    varargsEntries[0].setValue(99);
    varargsEntries[0] = mapEntry("poison", 99);

    for (ImmutableBiMap<String, Integer> bimap :
        asList(fromEntries, fromMap, fromBuilderEntries, fromBuilderMap, fromOfEntries)) {
      assertMapEquals(bimap, "one", 1, "two", 2, "three", 3);
      assertMapEquals(bimap.inverse(), 1, "one", 2, "two", 3, "three");
      assertThat(bimap.get("poison")).isNull();
      assertThat(bimap.inverse().get(99)).isNull();
    }
  }

  public void testEmpty() {
    ImmutableBiMap<String, Integer> bimap = ImmutableBiMap.of();
    assertEquals(Collections.<String, Integer>emptyMap(), bimap);
    assertEquals(Collections.<Integer, String>emptyMap(), bimap.inverse());
  }

  public void testFromHashMap() {
    Map<String, Integer> hashMap = new LinkedHashMap<>();
    hashMap.put("one", 1);
    hashMap.put("two", 2);
    ImmutableBiMap<String, Integer> bimap = ImmutableBiMap.copyOf(hashMap);
    assertMapEquals(bimap, "one", 1, "two", 2);
    assertMapEquals(bimap.inverse(), 1, "one", 2, "two");
  }

  public void testFromImmutableMap() {
    ImmutableBiMap<String, Integer> bimap =
        ImmutableBiMap.copyOf(
            new ImmutableMap.Builder<String, Integer>()
                .put("one", 1)
                .put("two", 2)
                .put("three", 3)
                .put("four", 4)
                .put("five", 5)
                .buildOrThrow());
    assertMapEquals(bimap, "one", 1, "two", 2, "three", 3, "four", 4, "five", 5);
    assertMapEquals(bimap.inverse(), 1, "one", 2, "two", 3, "three", 4, "four", 5, "five");
  }

  public void testDuplicateValues() {
    ImmutableMap<String, Integer> map =
        new ImmutableMap.Builder<String, Integer>()
            .put("one", 1)
            .put("two", 2)
            .put("uno", 1)
            .put("dos", 2)
            .buildOrThrow();

    IllegalArgumentException expected =
        assertThrows(IllegalArgumentException.class, () -> ImmutableBiMap.copyOf(map));
    assertThat(expected).hasMessageThat().containsMatch("1|2");
  }

  public void testToImmutableBiMap() {
    Collector<Entry<String, Integer>, ?, ImmutableBiMap<String, Integer>> collector =
        toImmutableBiMap(Entry::getKey, Entry::getValue);
    Equivalence<ImmutableBiMap<String, Integer>> equivalence =
        Equivalence.equals()
            .<Entry<String, Integer>>pairwise()
            .onResultOf(ImmutableBiMap::entrySet);
    CollectorTester.of(collector, equivalence)
        .expectCollects(
            ImmutableBiMap.of("one", 1, "two", 2, "three", 3),
            mapEntry("one", 1),
            mapEntry("two", 2),
            mapEntry("three", 3));
  }

  public void testToImmutableBiMap_exceptionOnDuplicateKey() {
    Collector<Entry<String, Integer>, ?, ImmutableBiMap<String, Integer>> collector =
        toImmutableBiMap(Entry::getKey, Entry::getValue);
    assertThrows(
        IllegalArgumentException.class,
        () -> Stream.of(mapEntry("one", 1), mapEntry("one", 11)).collect(collector));
  }

  // BiMap-specific tests

  @SuppressWarnings("DoNotCall")
  public void testForcePut() {
    BiMap<String, Integer> bimap = ImmutableBiMap.copyOf(ImmutableMap.of("one", 1, "two", 2));
    assertThrows(UnsupportedOperationException.class, () -> bimap.forcePut("three", 3));
  }

  public void testKeySet() {
    ImmutableBiMap<String, Integer> bimap =
        ImmutableBiMap.copyOf(ImmutableMap.of("one", 1, "two", 2, "three", 3, "four", 4));
    Set<String> keys = bimap.keySet();
    assertEquals(newHashSet("one", "two", "three", "four"), keys);
    assertThat(keys).containsExactly("one", "two", "three", "four").inOrder();
  }

  public void testValues() {
    ImmutableBiMap<String, Integer> bimap =
        ImmutableBiMap.copyOf(ImmutableMap.of("one", 1, "two", 2, "three", 3, "four", 4));
    Set<Integer> values = bimap.values();
    assertEquals(newHashSet(1, 2, 3, 4), values);
    assertThat(values).containsExactly(1, 2, 3, 4).inOrder();
  }

  public void testDoubleInverse() {
    ImmutableBiMap<String, Integer> bimap =
        ImmutableBiMap.copyOf(ImmutableMap.of("one", 1, "two", 2));
    assertThat(bimap.inverse().inverse()).isSameInstanceAs(bimap);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testEmptySerialization() {
    ImmutableBiMap<String, Integer> bimap = ImmutableBiMap.of();
    assertThat(reserializeAndAssert(bimap)).isSameInstanceAs(bimap);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testSerialization() {
    ImmutableBiMap<String, Integer> bimap =
        ImmutableBiMap.copyOf(ImmutableMap.of("one", 1, "two", 2));
    ImmutableBiMap<String, Integer> copy = reserializeAndAssert(bimap);
    assertEquals(Integer.valueOf(1), copy.get("one"));
    assertThat(copy.inverse().get(1)).isEqualTo("one");
    assertThat(copy.inverse().inverse()).isSameInstanceAs(copy);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testInverseSerialization() {
    ImmutableBiMap<String, Integer> bimap =
        ImmutableBiMap.copyOf(ImmutableMap.of(1, "one", 2, "two")).inverse();
    ImmutableBiMap<String, Integer> copy = reserializeAndAssert(bimap);
    assertEquals(Integer.valueOf(1), copy.get("one"));
    assertThat(copy.inverse().get(1)).isEqualTo("one");
    assertThat(copy.inverse().inverse()).isSameInstanceAs(copy);
  }

  private static <K, V> void assertMapEquals(Map<K, V> map, Object... alternatingKeysAndValues) {
    Map<Object, Object> expected = new LinkedHashMap<>();
    for (int i = 0; i < alternatingKeysAndValues.length; i += 2) {
      expected.put(alternatingKeysAndValues[i], alternatingKeysAndValues[i + 1]);
    }
    assertThat(map).containsExactlyEntriesIn(expected).inOrder();
  }

  /**
   * Exercises every {@link RegularImmutableBiMap} tier and power-of-two group boundary cardinality
   * ({@code 0, 1, 2, 7, 8, 14, 15, 255, 256, 257, 448, 449, 65535, 65536, 65537}) for both forward
   * and inverse views.
   */
  @GwtIncompatible
  public void testRegularImmutableBiMapAllTiersAndBoundaries() {
    int[] sizes = {0, 1, 2, 7, 8, 14, 15, 255, 256, 257, 448, 449, 65_535, 65_536, 65_537};
    for (int n : sizes) {
      ImmutableBiMap.Builder<Integer, Integer> builder = ImmutableBiMap.builderWithExpectedSize(n);
      Map<Integer, Integer> expectedForward = new LinkedHashMap<>();
      Map<Integer, Integer> expectedInverse = new LinkedHashMap<>();
      for (int i = 0; i < n; i++) {
        int val = i + 1_000_000;
        builder.put(i, val);
        if (n <= 257) {
          expectedForward.put(i, val);
          expectedInverse.put(val, i);
        }
      }
      ImmutableBiMap<Integer, Integer> bimap = builder.buildOrThrow();
      ImmutableBiMap<Integer, Integer> inverse = bimap.inverse();
      if (n >= 2) {
        assertThat(bimap).isInstanceOf(RegularImmutableBiMap.class);
      }
      assertThat(bimap).hasSize(n);
      assertThat(inverse).hasSize(n);
      assertThat(bimap.get(-1)).isNull();
      assertThat(bimap.get(n)).isNull();
      assertThat(bimap.get(null)).isNull();
      assertThat(inverse.get(-1)).isNull();
      assertThat(inverse.get(n + 1_000_000)).isNull();
      assertThat(inverse.get(null)).isNull();
      assertThat(bimap.containsKey(-1)).isFalse();
      assertThat(bimap.containsValue(-1)).isFalse();

      int expectedHash = 0;
      for (int i = 0; i < n; i++) {
        int val = i + 1_000_000;
        assertThat(bimap.get(i)).isEqualTo(val);
        assertThat(inverse.get(val)).isEqualTo(i);
        expectedHash += Integer.hashCode(i) ^ Integer.hashCode(val);
      }
      assertThat(bimap.hashCode()).isEqualTo(expectedHash);
      assertThat(inverse.hashCode()).isEqualTo(expectedHash);

      if (n > 0) {
        assertThat(bimap.containsKey(0)).isTrue();
        assertThat(bimap.containsKey(n - 1)).isTrue();
        assertThat(bimap.containsValue(1_000_000)).isTrue();
        assertThat(bimap.containsValue(n - 1 + 1_000_000)).isTrue();
      }
      if (n <= 257) {
        assertThat(bimap).containsExactlyEntriesIn(expectedForward).inOrder();
        assertThat(inverse).containsExactlyEntriesIn(expectedInverse).inOrder();
        assertThat(bimap).isEqualTo(expectedForward);
        assertThat(inverse).isEqualTo(expectedInverse);
      } else {
        // Verify insertion-order iteration across STRIDE_16/STRIDE_24 boundaries.
        int index = 0;
        for (Entry<Integer, Integer> entry : bimap.entrySet()) {
          assertThat(entry.getKey()).isEqualTo(index);
          assertThat(entry.getValue()).isEqualTo(index + 1_000_000);
          index++;
        }
        assertThat(index).isEqualTo(n);
        int invIndex = 0;
        for (Entry<Integer, Integer> entry : inverse.entrySet()) {
          assertThat(entry.getKey()).isEqualTo(invIndex + 1_000_000);
          assertThat(entry.getValue()).isEqualTo(invIndex);
          invIndex++;
        }
        assertThat(invIndex).isEqualTo(n);
      }
    }
  }

  /**
   * Verifies shared flat map equality ({@link ImmutableMapEntrySet.FlatEntrySet#equalsForward} and
   * {@link ImmutableMapEntrySet.FlatEntrySet#equalsInverse}) across self-identity, incompatible
   * typed/sorted maps, null-valued maps, empty maps, and symmetric/asymmetric inverses.
   */
  @GwtIncompatible
  @SuppressWarnings("EqualsIncompatibleType") // intentionally verifying Map.equals returns false
  public void testFlatEquals_forwardAndInverse() {
    ImmutableBiMap<String, Integer> bimap = ImmutableBiMap.of("a", 1, "b", 2);
    ImmutableBiMap<Integer, String> inverse = bimap.inverse();
    assertThat(bimap).isInstanceOf(RegularImmutableBiMap.class);

    // Self-identity, null, non-Map, and size mismatch.
    assertThat(bimap.equals(bimap)).isTrue();
    assertThat(inverse.equals(inverse)).isTrue();
    assertThat(bimap.equals(null)).isFalse();
    assertThat(inverse.equals(null)).isFalse();
    assertThat(bimap.equals("not a map")).isFalse();
    assertThat(inverse.equals("not a map")).isFalse();
    assertThat(bimap.equals(ImmutableMap.of("a", 1))).isFalse();
    assertThat(inverse.equals(ImmutableMap.of(1, "a"))).isFalse();

    // Equal & unequal RegularImmutableMap, RegularImmutableBiMap, HashMap, JdkBackedImmutableBiMap.
    assertThat(bimap.equals(ImmutableMap.of("a", 1, "b", 2))).isTrue();
    assertThat(bimap.equals(ImmutableMap.of("a", 1, "b", 3))).isFalse();
    assertThat(inverse.equals(ImmutableMap.of(1, "a", 2, "b"))).isTrue();
    assertThat(inverse.equals(ImmutableMap.of(1, "a", 2, "c"))).isFalse();
    ImmutableBiMap<String, Integer> jdkBacked =
        ImmutableBiMap.<String, Integer>builder().put("a", 1).put("b", 2).buildJdkBacked();
    assertThat(bimap.equals(jdkBacked)).isTrue();
    assertThat(inverse.equals(jdkBacked.inverse())).isTrue();

    // Equal-size map mapping a matching key to null must return false without NPE.
    Map<String, @Nullable Integer> nullValuedForward = new HashMap<>();
    nullValuedForward.put("a", 1);
    nullValuedForward.put("b", null);
    assertThat(bimap.equals(nullValuedForward)).isFalse();

    Map<Integer, @Nullable String> nullValuedInverse = new HashMap<>();
    nullValuedInverse.put(1, "a");
    nullValuedInverse.put(2, null);
    assertThat(inverse.equals(nullValuedInverse)).isFalse();

    // EMPTY map equality.
    assertThat(ImmutableBiMap.of().equals(Collections.emptyMap())).isTrue();
    assertThat(ImmutableBiMap.of().equals(bimap)).isFalse();

    // Symmetric vs. asymmetric BiMap compared against its own inverse.
    ImmutableBiMap<String, String> symmetric = ImmutableBiMap.of("a", "b", "b", "a");
    assertThat(symmetric.equals(symmetric.inverse())).isTrue();
    assertThat(symmetric.inverse().equals(symmetric)).isTrue();
    assertThat(bimap.equals(inverse)).isFalse();
    assertThat(inverse.equals(bimap)).isFalse();

    // Incompatible typed/sorted maps whose get() throws ClassCastException must return false.
    TreeMap<Integer, String> intKeyTreeMap = new TreeMap<>(ImmutableMap.of(1, "a", 2, "b"));
    TreeMap<String, Integer> stringKeyTreeMap = new TreeMap<>(ImmutableMap.of("a", 1, "b", 2));
    assertThat(bimap.equals(intKeyTreeMap)).isFalse();
    assertThat(inverse.equals(stringKeyTreeMap)).isFalse();

    ImmutableSortedMap<Integer, String> intSorted = ImmutableSortedMap.of(1, "a", 2, "b");
    ImmutableSortedMap<String, Integer> stringSorted = ImmutableSortedMap.of("a", 1, "b", 2);
    assertThat(bimap.equals(intSorted)).isFalse();
    assertThat(inverse.equals(stringSorted)).isFalse();

    EnumMap<AnEnum, String> enumMap = new EnumMap<>(AnEnum.class);
    enumMap.put(AnEnum.A, "a");
    enumMap.put(AnEnum.B, "b");
    assertThat(bimap.equals(enumMap)).isFalse();
    assertThat(inverse.equals(enumMap)).isFalse();

    // Map throwing NullPointerException from get() must return false.
    Map<Object, Object> npeMap =
        new AbstractMap<Object, Object>() {
          @Override
          public int size() {
            return 2;
          }

          @Override
          public @Nullable Object get(@Nullable Object key) {
            throw new NullPointerException("simulated NPE");
          }

          @Override
          public Set<Entry<Object, Object>> entrySet() {
            return Collections.emptySet();
          }
        };
    assertThat(bimap.equals(npeMap)).isFalse();
    assertThat(inverse.equals(npeMap)).isFalse();
  }

  /**
   * Verifies all five entry-producing paths of {@link ImmutableMapEntrySet.FlatEntrySet} for both
   * forward ({@code forForward}) and inverse ({@code forInverse}) {@link RegularImmutableBiMap}
   * views.
   */
  @GwtIncompatible
  public void testFlatEntrySet_forwardAndInversePaths() {
    ImmutableBiMap<String, Integer> bimap =
        ImmutableBiMap.of("one", 1, "two", 2, "three", 3, "four", 4);
    verifyFlatEntrySet(
        bimap.entrySet(),
        asList(mapEntry("one", 1), mapEntry("two", 2), mapEntry("three", 3), mapEntry("four", 4)),
        mapEntry(1, "one"),
        mapEntry("one", 99));
    verifyFlatEntrySet(
        bimap.inverse().entrySet(),
        asList(mapEntry(1, "one"), mapEntry(2, "two"), mapEntry(3, "three"), mapEntry(4, "four")),
        mapEntry("one", 1),
        mapEntry(1, "wrong"));
  }

  @GwtIncompatible
  @SuppressWarnings({
    "CollectionIncompatibleType", // verifying contains() rejects incompatible entry types
    "DoNotCall", // verifying UnmodifiableIterator.remove() throws UnsupportedOperationException
  })
  private static <K, V> void verifyFlatEntrySet(
      ImmutableSet<Entry<K, V>> entrySet,
      List<Entry<K, V>> expected,
      Entry<?, ?> swappedEntry,
      Entry<?, ?> wrongValueEntry) {
    assertThat(entrySet).isInstanceOf(ImmutableMapEntrySet.FlatEntrySet.class);
    assertThat(entrySet).hasSize(expected.size());

    // 1. iterator(): exact order, orientation, NoSuchElementException,
    // UnsupportedOperationException.
    Iterator<Entry<K, V>> it = entrySet.iterator();
    List<Entry<K, V>> fromIterator = new ArrayList<>();
    while (it.hasNext()) {
      fromIterator.add(it.next());
    }
    assertThat(fromIterator).containsExactlyElementsIn(expected).inOrder();
    assertThrows(NoSuchElementException.class, it::next);
    Iterator<Entry<K, V>> it2 = entrySet.iterator();
    Entry<K, V> unused = it2.next();
    assertThrows(UnsupportedOperationException.class, it2::remove);

    // 2. copyIntoArray() with non-zero destination offset, toArray(), and toArray(T[]).
    @Nullable Object[] dst = new @Nullable Object[expected.size() + 3];
    dst[0] = "before";
    dst[1] = "sentinel";
    dst[expected.size() + 2] = "after";
    int endOffset = entrySet.copyIntoArray(dst, 2);
    assertThat(endOffset).isEqualTo(2 + expected.size());
    assertThat(dst[0]).isEqualTo("before");
    assertThat(dst[1]).isEqualTo("sentinel");
    assertThat(dst[expected.size() + 2]).isEqualTo("after");
    for (int i = 0; i < expected.size(); i++) {
      assertThat(dst[2 + i]).isEqualTo(expected.get(i));
    }
    assertThat(entrySet.toArray()).asList().containsExactlyElementsIn(expected).inOrder();
    @SuppressWarnings({"unchecked", "rawtypes"}) // creating a typed Entry<K, V>[]
    Entry<K, V>[] typed = entrySet.toArray(new Entry[0]);
    assertThat(typed).asList().containsExactlyElementsIn(expected).inOrder();

    // 3. forEach(): order, orientation, and null-action rejection.
    List<Entry<K, V>> fromForEach = new ArrayList<>();
    entrySet.forEach(fromForEach::add);
    assertThat(fromForEach).containsExactlyElementsIn(expected).inOrder();
    assertThrows(NullPointerException.class, () -> entrySet.forEach(null));

    // 4. spliterator(): characteristics and traversal (splitting tested on JVM below).
    Spliterator<Entry<K, V>> sp = entrySet.spliterator();
    int requiredCharacteristics =
        Spliterator.ORDERED | Spliterator.DISTINCT | Spliterator.NONNULL | Spliterator.IMMUTABLE;
    assertThat(sp.characteristics() & requiredCharacteristics).isEqualTo(requiredCharacteristics);
    Spliterator<Entry<K, V>> split = sp.trySplit();
    List<Entry<K, V>> fromSpliterator = new ArrayList<>();
    if (split != null) {
      split.forEachRemaining(fromSpliterator::add);
    }
    sp.forEachRemaining(fromSpliterator::add);
    assertThat(fromSpliterator).containsExactlyElementsIn(expected).inOrder();

    // 5. asList(): get bounds checking (including 1 << 30 overflow), contains().
    ImmutableList<Entry<K, V>> asList = entrySet.asList();
    assertThat(asList).containsExactlyElementsIn(expected).inOrder();
    assertThrows(IndexOutOfBoundsException.class, () -> asList.get(-1));
    assertThrows(IndexOutOfBoundsException.class, () -> asList.get(expected.size()));
    assertThrows(IndexOutOfBoundsException.class, () -> asList.get(1 << 30));
    assertThat(asList.contains(expected.get(0))).isTrue();
    assertThat(asList.contains(swappedEntry)).isFalse();
    assertThat(asList.contains(wrongValueEntry)).isFalse();
    assertThat(asList.contains("not an entry")).isFalse();
  }

  @J2ktIncompatible
  @GwtIncompatible // assumptions about splitting
  public void testFlatEntrySet_splittableForwardAndInverse() {
    ImmutableBiMap<String, Integer> bimap =
        ImmutableBiMap.of("one", 1, "two", 2, "three", 3, "four", 4);
    assertThat(bimap.entrySet().spliterator().trySplit()).isNotNull();
    assertThat(bimap.inverse().entrySet().spliterator().trySplit()).isNotNull();
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testFlatEntrySet_serializationForwardAndInverse() {
    ImmutableBiMap<String, Integer> bimap = ImmutableBiMap.of("one", 1, "two", 2, "three", 3);
    reserializeAndAssert(bimap.entrySet());
    reserializeAndAssert(bimap.entrySet().asList());
    reserializeAndAssert(bimap.inverse().entrySet());
    reserializeAndAssert(bimap.inverse().entrySet().asList());
  }

  /**
   * Verifies overflow and bounds guards in {@link
   * RegularImmutableBiMap#fromAlternatingKeysAndValues} (including {@code Integer.MIN_VALUE} where
   * {@code n * 2} would wrap to {@code 0}) and 0/1-entry handling in {@link
   * RegularImmutableBiMap#fromEntries}.
   */
  @GwtIncompatible
  public void testFromEntriesAndAlternatingKeysAndValues_overflowAndBoundsGuards() {
    @Nullable Object[] emptyObjects = new @Nullable Object[0];
    assertThrows(
        IllegalArgumentException.class,
        () ->
            RegularImmutableBiMap.fromAlternatingKeysAndValues(
                Integer.MAX_VALUE / 2 + 1, emptyObjects));
    assertThrows(
        IllegalArgumentException.class,
        () -> RegularImmutableBiMap.fromAlternatingKeysAndValues(Integer.MAX_VALUE, emptyObjects));
    assertThrows(
        IndexOutOfBoundsException.class,
        () -> RegularImmutableBiMap.fromAlternatingKeysAndValues(-1, emptyObjects));
    assertThrows(
        IndexOutOfBoundsException.class,
        () -> RegularImmutableBiMap.fromAlternatingKeysAndValues(Integer.MIN_VALUE, emptyObjects));
    assertThrows(
        IndexOutOfBoundsException.class,
        () -> RegularImmutableBiMap.fromAlternatingKeysAndValues(2, new @Nullable Object[2]));

    @SuppressWarnings({"unchecked", "rawtypes"}) // creating a typed Entry<String, Integer>[]
    Entry<String, Integer>[] emptyEntries = new Entry[0];
    @SuppressWarnings({"unchecked", "rawtypes"}) // creating a typed Entry<String, Integer>[]
    Entry<String, Integer>[] singletonEntries = new Entry[] {mapEntry("a", 1)};

    assertThat(RegularImmutableBiMap.fromEntries(emptyEntries))
        .isSameInstanceAs(ImmutableBiMap.of());
    assertThat(RegularImmutableBiMap.fromEntries(singletonEntries)).containsExactly("a", 1);
  }

  /**
   * Verifies that identical-hash H2 collision clusters stay {@link RegularImmutableBiMap} up to
   * {@link SwarTables#MAX_TAG_MATCHES} (12) and fall back to {@link JdkBackedImmutableBiMap} at 13
   * while preserving duplicate rejection on both keys and values.
   */
  @GwtIncompatible
  public void testHashFlooding_h2Collisions() {
    for (boolean floodKeys : new boolean[] {true, false}) {
      Object[] colliding = new Object[SwarTables.MAX_TAG_MATCHES + 1];
      for (int i = 0; i < colliding.length; i++) {
        colliding[i] = fixedHashObject(0x12345678);
      }

      // 12 identical-hash entries stay RegularImmutableBiMap.
      ImmutableBiMap.Builder<Object, Object> atLimitBuilder = ImmutableBiMap.builder();
      for (int i = 0; i < SwarTables.MAX_TAG_MATCHES; i++) {
        putDirectional(atLimitBuilder, floodKeys, colliding[i], "p-" + i);
      }
      ImmutableBiMap<Object, Object> atLimitMap = atLimitBuilder.buildOrThrow();
      assertThat(atLimitMap).isInstanceOf(RegularImmutableBiMap.class);
      assertThat(atLimitMap).hasSize(SwarTables.MAX_TAG_MATCHES);
      for (int i = 0; i < SwarTables.MAX_TAG_MATCHES; i++) {
        assertBidirectionalMapping(atLimitMap, floodKeys, colliding[i], "p-" + i);
      }

      // A duplicate of the 12th colliding entry still throws IllegalArgumentException cleanly.
      ImmutableBiMap.Builder<Object, Object> atLimitDupBuilder = ImmutableBiMap.builder();
      for (int i = 0; i < SwarTables.MAX_TAG_MATCHES; i++) {
        putDirectional(atLimitDupBuilder, floodKeys, colliding[i], "p-" + i);
      }
      putDirectional(
          atLimitDupBuilder, floodKeys, colliding[SwarTables.MAX_TAG_MATCHES - 1], "dup");
      assertThrows(IllegalArgumentException.class, atLimitDupBuilder::buildOrThrow);

      // 13 identical-hash entries fall back to JdkBackedImmutableBiMap.
      ImmutableBiMap.Builder<Object, Object> overLimitBuilder = ImmutableBiMap.builder();
      for (int i = 0; i < colliding.length; i++) {
        putDirectional(overLimitBuilder, floodKeys, colliding[i], "p-" + i);
      }
      ImmutableBiMap<Object, Object> overLimitMap = overLimitBuilder.buildOrThrow();
      assertThat(overLimitMap).isInstanceOf(JdkBackedImmutableBiMap.class);
      assertThat(overLimitMap).hasSize(colliding.length);
      for (int i = 0; i < colliding.length; i++) {
        assertBidirectionalMapping(overLimitMap, floodKeys, colliding[i], "p-" + i);
      }

      // Duplicate rejection must still trigger even when hash flooding forces fallback.
      ImmutableBiMap.Builder<Object, Object> dupBuilder = ImmutableBiMap.builder();
      for (int i = 0; i < colliding.length; i++) {
        putDirectional(dupBuilder, floodKeys, colliding[i], "p-" + i);
      }
      putDirectional(dupBuilder, floodKeys, colliding[0], "dup");
      assertThrows(IllegalArgumentException.class, dupBuilder::buildOrThrow);
    }
  }

  /**
   * Verifies that low-bit group collisions (identical low 7 bits, all landing in group 0) with 15
   * distinct top-7-bit H2 tags stay in {@link RegularImmutableBiMap} without triggering tag-match
   * flooding ({@link SwarTables#MAX_TAG_MATCHES} = 12) in either forward or inverse sub-tables.
   */
  @GwtIncompatible
  public void testHashFlooding_lowBitGroupIndependence() {
    Object[] sameLowBitsDistinctTop7 = new Object[15];
    int found = 0;
    boolean[] seenTop7 = new boolean[128];
    for (int h = 0; found < sameLowBitsDistinctTop7.length; h++) {
      int smeared = Hashing.smear(h);
      int top7 = smeared >>> 25;
      if ((smeared & 0x7F) == 0 && !seenTop7[top7]) {
        seenTop7[top7] = true;
        sameLowBitsDistinctTop7[found++] = fixedHashObject(h);
      }
    }
    // n = 256 -> numGroups = 64 (groupMask = 63, 50% load so random padding never forms a chain).
    int n = 256;
    for (boolean testKeys : new boolean[] {true, false}) {
      ImmutableBiMap.Builder<Object, Object> lowBitBuilder =
          ImmutableBiMap.builderWithExpectedSize(n);
      for (int i = 0; i < sameLowBitsDistinctTop7.length; i++) {
        putDirectional(lowBitBuilder, testKeys, sameLowBitsDistinctTop7[i], "lb-" + i);
      }
      for (int i = 0; i < n - sameLowBitsDistinctTop7.length; i++) {
        lowBitBuilder.put("pad-k-" + i, "pad-v-" + i);
      }
      ImmutableBiMap<Object, Object> lowBitMap = lowBitBuilder.buildOrThrow();
      assertThat(lowBitMap).isInstanceOf(RegularImmutableBiMap.class);
      for (int i = 0; i < sameLowBitsDistinctTop7.length; i++) {
        assertBidirectionalMapping(lowBitMap, testKeys, sameLowBitsDistinctTop7[i], "lb-" + i);
      }
    }
  }

  /**
   * Verifies that {@link RegularImmutableBiMap}'s post-build triangular full-group chain guard
   * ({@link SwarTables#hasLongFullGroupChain}) detects wrap-around triangular chains in both the
   * forward ({@code [0, half)}) and inverse ({@code [half, 2 * half)}) sub-tables at the exact
   * {@link SwarTables#maxGroupProbes} threshold even when every individual insertion succeeds in 0
   * probe steps with 0 H2 matches.
   */
  @GwtIncompatible
  public void testHashFlooding_triangularFullGroupChainWrapAround() {
    // n = 300 -> numGroups = chooseNumGroups(300, 7) = 64, maxProbes = maxGroupProbes(64) = 24.
    // Triangular probing from startGroup = 50 visits 24 distinct groups wrapping around 63 -> 0.
    // Filling 23 groups (maxProbes - 1) stays RegularImmutableBiMap; filling all 24 groups
    // (192 entries) with the remaining 108 entries spread across the 40 non-chain groups (<= 3
    // entries/group) lands every insert in its home group with 0 probes and 0 tag matches while
    // triggering post-build hasLongFullGroupChain fallback.
    int n = 300;
    int numGroups = SwarTables.chooseNumGroups(n, 7);
    int groupMask = numGroups - 1;
    int maxProbes = SwarTables.maxGroupProbes(numGroups);

    int[] chainGroups = new int[maxProbes];
    boolean[] inChain = new boolean[numGroups];
    int cur = 50;
    for (int step = 0; step < maxProbes; step++) {
      chainGroups[step] = cur;
      inChain[cur] = true;
      cur = (cur + step + 1) & groupMask;
    }

    int[][] hashesByGroup = new int[numGroups][8];
    int[] counts = new int[numGroups];
    boolean[][] usedTop7 = new boolean[numGroups][128];
    int filledGroups = 0;
    for (int h = 0; filledGroups < numGroups; h++) {
      int smeared = Hashing.smear(h);
      int group = smeared & groupMask;
      int top7 = smeared >>> 25;
      if (counts[group] < 8 && !usedTop7[group][top7]) {
        usedTop7[group][top7] = true;
        hashesByGroup[group][counts[group]++] = h;
        if (counts[group] == 8) {
          filledGroups++;
        }
      }
    }

    // Build both (maxProbes - 1)-full-group and maxProbes-full-group crafted sequences.
    for (boolean completeChain : new boolean[] {false, true}) {
      Object[] crafted = new Object[n];
      int idx = 0;
      for (int s = 0; s < maxProbes; s++) {
        int lanesToFill = (!completeChain && s == maxProbes - 1) ? 7 : 8;
        for (int lane = 0; lane < lanesToFill; lane++) {
          crafted[idx++] = fixedHashObject(hashesByGroup[chainGroups[s]][lane]);
        }
      }
      int fillerGroup = 0;
      int fillerLane = 0;
      while (idx < n) {
        while (inChain[fillerGroup]) {
          fillerGroup = (fillerGroup + 1) & groupMask;
        }
        crafted[idx++] = fixedHashObject(hashesByGroup[fillerGroup][fillerLane]);
        fillerGroup = (fillerGroup + 1) & groupMask;
        if (fillerGroup == 0) {
          fillerLane++;
        }
      }

      for (boolean floodForward : new boolean[] {true, false}) {
        ImmutableBiMap.Builder<Object, Object> builder = ImmutableBiMap.builderWithExpectedSize(n);
        for (int i = 0; i < n; i++) {
          putDirectional(builder, floodForward, crafted[i], "partner-" + i);
        }
        ImmutableBiMap<Object, Object> bimap = builder.buildOrThrow();
        if (completeChain) {
          assertWithMessage("completeChain floodForward=%s", floodForward)
              .that(bimap)
              .isInstanceOf(JdkBackedImmutableBiMap.class);
        } else {
          assertWithMessage("maxProbes-1 floodForward=%s", floodForward)
              .that(bimap)
              .isInstanceOf(RegularImmutableBiMap.class);
        }
        assertThat(bimap).hasSize(n);
        for (int i = 0; i < n; i++) {
          assertBidirectionalMapping(bimap, floodForward, crafted[i], "partner-" + i);
        }
      }
    }
  }

  @GwtIncompatible
  private static void putDirectional(
      ImmutableBiMap.Builder<Object, Object> builder,
      boolean targetAsKey,
      Object target,
      Object partner) {
    if (targetAsKey) {
      builder.put(target, partner);
    } else {
      builder.put(partner, target);
    }
  }

  @GwtIncompatible
  private static void assertBidirectionalMapping(
      ImmutableBiMap<Object, Object> bimap, boolean targetAsKey, Object target, Object partner) {
    if (targetAsKey) {
      assertThat(bimap.get(target)).isEqualTo(partner);
      assertThat(bimap.inverse().get(partner)).isSameInstanceAs(target);
    } else {
      assertThat(bimap.get(partner)).isSameInstanceAs(target);
      assertThat(bimap.inverse().get(target)).isEqualTo(partner);
    }
  }

  @GwtIncompatible
  private static Object fixedHashObject(int hash) {
    return new Object() {
      @Override
      public int hashCode() {
        return hash;
      }

      @Override
      public boolean equals(@Nullable Object other) {
        return this == other;
      }
    };
  }

  /** No-op test so that the class has at least one method, making Maven's test runner happy. */
  public void testNoop() {}
}
