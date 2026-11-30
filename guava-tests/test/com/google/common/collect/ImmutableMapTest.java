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

import static com.google.common.collect.ImmutableMap.toImmutableMap;
import static com.google.common.collect.Maps.immutableEntry;
import static com.google.common.collect.testing.Helpers.mapEntry;
import static com.google.common.testing.SerializableTester.reserialize;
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
import com.google.common.collect.ImmutableMap.Builder;
import com.google.common.collect.testing.AnEnum;
import com.google.common.collect.testing.CollectionTestSuiteBuilder;
import com.google.common.collect.testing.ListTestSuiteBuilder;
import com.google.common.collect.testing.MapTestSuiteBuilder;
import com.google.common.collect.testing.TestStringMapGenerator;
import com.google.common.collect.testing.features.CollectionFeature;
import com.google.common.collect.testing.features.CollectionSize;
import com.google.common.collect.testing.features.MapFeature;
import com.google.common.collect.testing.google.MapGenerators.ImmutableMapCopyOfEntriesGenerator;
import com.google.common.collect.testing.google.MapGenerators.ImmutableMapCopyOfEnumMapGenerator;
import com.google.common.collect.testing.google.MapGenerators.ImmutableMapCopyOfGenerator;
import com.google.common.collect.testing.google.MapGenerators.ImmutableMapEntryListGenerator;
import com.google.common.collect.testing.google.MapGenerators.ImmutableMapGenerator;
import com.google.common.collect.testing.google.MapGenerators.ImmutableMapKeyListGenerator;
import com.google.common.collect.testing.google.MapGenerators.ImmutableMapUnhashableValuesGenerator;
import com.google.common.collect.testing.google.MapGenerators.ImmutableMapValueListGenerator;
import com.google.common.collect.testing.google.MapGenerators.ImmutableMapValuesAsSingletonSetGenerator;
import com.google.common.testing.CollectorTester;
import com.google.common.testing.EqualsTester;
import com.google.common.testing.NullPointerTester;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.AbstractMap;
import java.util.AbstractMap.SimpleEntry;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.Spliterator;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collector;
import java.util.stream.Stream;
import junit.framework.Test;
import junit.framework.TestCase;
import junit.framework.TestSuite;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Tests for {@link ImmutableMap}.
 *
 * @author Kevin Bourrillion
 * @author Jesse Wilson
 */
@GwtCompatible
@SuppressWarnings("AlwaysThrows")
@NullMarked
public class ImmutableMapTest extends TestCase {

  @J2ktIncompatible
  @GwtIncompatible // suite
  @AndroidIncompatible // test-suite builders
  public static Test suite() {
    TestSuite suite = new TestSuite();
    suite.addTestSuite(ImmutableMapTest.class);

    suite.addTest(
        MapTestSuiteBuilder.using(new ImmutableMapGenerator())
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SERIALIZABLE_INCLUDING_VIEWS,
                CollectionFeature.KNOWN_ORDER,
                MapFeature.REJECTS_DUPLICATES_AT_CREATION,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .named("ImmutableMap")
            .createTestSuite());

    suite.addTest(
        MapTestSuiteBuilder.using(
                new TestStringMapGenerator() {
                  @Override
                  protected Map<String, String> create(Entry<String, String>[] entries) {
                    ImmutableMap.Builder<String, String> builder = ImmutableMap.builder();
                    builder.putAll(asList(entries));
                    return builder.buildJdkBacked();
                  }
                })
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SERIALIZABLE_INCLUDING_VIEWS,
                CollectionFeature.KNOWN_ORDER,
                MapFeature.REJECTS_DUPLICATES_AT_CREATION,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .named("ImmutableMap [JDK backed]")
            .createTestSuite());

    suite.addTest(
        MapTestSuiteBuilder.using(new ImmutableMapCopyOfGenerator())
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SERIALIZABLE_INCLUDING_VIEWS,
                CollectionFeature.KNOWN_ORDER,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .named("ImmutableMap.copyOf[Map]")
            .createTestSuite());

    suite.addTest(
        MapTestSuiteBuilder.using(new ImmutableMapCopyOfEntriesGenerator())
            .withFeatures(
                CollectionSize.ANY,
                MapFeature.REJECTS_DUPLICATES_AT_CREATION,
                CollectionFeature.SERIALIZABLE_INCLUDING_VIEWS,
                CollectionFeature.KNOWN_ORDER,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .named("ImmutableMap.copyOf[Iterable<Entry>]")
            .createTestSuite());

    suite.addTest(
        MapTestSuiteBuilder.using(new ImmutableMapCopyOfEnumMapGenerator())
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SERIALIZABLE_INCLUDING_VIEWS,
                CollectionFeature.KNOWN_ORDER,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .named("ImmutableMap.copyOf[EnumMap]")
            .createTestSuite());

    suite.addTest(
        MapTestSuiteBuilder.using(new ImmutableMapValuesAsSingletonSetGenerator())
            .withFeatures(
                CollectionSize.ANY,
                MapFeature.REJECTS_DUPLICATES_AT_CREATION,
                CollectionFeature.KNOWN_ORDER,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .named("ImmutableMap.asMultimap.asMap")
            .createTestSuite());

    suite.addTest(
        CollectionTestSuiteBuilder.using(new ImmutableMapUnhashableValuesGenerator())
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.KNOWN_ORDER,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .named("ImmutableMap.values, unhashable")
            .createTestSuite());

    suite.addTest(
        ListTestSuiteBuilder.using(new ImmutableMapKeyListGenerator())
            .named("ImmutableMap.keySet.asList")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.REJECTS_DUPLICATES_AT_CREATION,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    suite.addTest(
        ListTestSuiteBuilder.using(new ImmutableMapEntryListGenerator())
            .named("ImmutableMap.entrySet.asList")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.REJECTS_DUPLICATES_AT_CREATION,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    suite.addTest(
        ListTestSuiteBuilder.using(new ImmutableMapValueListGenerator())
            .named("ImmutableMap.values.asList")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    return suite;
  }

  // Creation tests

  public void testEmptyBuilder() {
    ImmutableMap<String, Integer> map = new Builder<String, Integer>().buildOrThrow();
    assertEquals(Collections.<String, Integer>emptyMap(), map);
  }

  public void testSingletonBuilder() {
    ImmutableMap<String, Integer> map = new Builder<String, Integer>().put("one", 1).buildOrThrow();
    assertMapEquals(map, "one", 1);
  }

  public void testBuilder() {
    ImmutableMap<String, Integer> map =
        new Builder<String, Integer>()
            .put("one", 1)
            .put("two", 2)
            .put("three", 3)
            .put("four", 4)
            .put("five", 5)
            .buildOrThrow();
    assertMapEquals(map, "one", 1, "two", 2, "three", 3, "four", 4, "five", 5);
  }

  @GwtIncompatible
  public void testBuilderExactlySizedReusesArray() {
    ImmutableMap.Builder<Integer, Integer> builder = ImmutableMap.builderWithExpectedSize(10);
    Object[] builderArray = builder.alternatingKeysAndValues;
    for (int i = 0; i < 10; i++) {
      builder.put(i, i);
    }
    Object[] builderArrayAfterPuts = builder.alternatingKeysAndValues;
    RegularImmutableMap<Integer, Integer> map =
        (RegularImmutableMap<Integer, Integer>) builder.buildOrThrow();
    assertThat(builderArrayAfterPuts).isSameInstanceAs(builderArray);
    assertThat(map.alternatingKeysAndValues).isSameInstanceAs(builderArray);
  }

  public void testBuilder_orderEntriesByValue() {
    ImmutableMap<String, Integer> map =
        new Builder<String, Integer>()
            .orderEntriesByValue(Ordering.natural())
            .put("three", 3)
            .put("one", 1)
            .put("five", 5)
            .put("four", 4)
            .put("two", 2)
            .buildOrThrow();
    assertMapEquals(map, "one", 1, "two", 2, "three", 3, "four", 4, "five", 5);
  }

  public void testBuilder_orderEntriesByValueAfterExactSizeBuild() {
    Builder<String, Integer> builder = new Builder<String, Integer>(2).put("four", 4).put("one", 1);
    ImmutableMap<String, Integer> keyOrdered = builder.buildOrThrow();
    ImmutableMap<String, Integer> valueOrdered =
        builder.orderEntriesByValue(Ordering.natural()).buildOrThrow();
    assertMapEquals(keyOrdered, "four", 4, "one", 1);
    assertMapEquals(valueOrdered, "one", 1, "four", 4);
  }

  public void testBuilder_orderEntriesByValue_usedTwiceFails() {
    ImmutableMap.Builder<String, Integer> builder =
        new Builder<String, Integer>().orderEntriesByValue(Ordering.natural());
    assertThrows(
        IllegalStateException.class, () -> builder.orderEntriesByValue(Ordering.natural()));
  }

  @GwtIncompatible // we haven't implemented this
  public void testBuilder_orderEntriesByValue_keepingLast() {
    ImmutableMap.Builder<String, Integer> builder =
        new Builder<String, Integer>()
            .orderEntriesByValue(Ordering.natural())
            .put("three", 3)
            .put("one", 1)
            .put("five", 5)
            .put("four", 3)
            .put("four", 5)
            .put("four", 4) // this should win because it's last
            .put("two", 2);
    assertMapEquals(
        builder.buildKeepingLast(), "one", 1, "two", 2, "three", 3, "four", 4, "five", 5);
    assertThrows(IllegalArgumentException.class, () -> builder.buildOrThrow());
  }

  @GwtIncompatible // we haven't implemented this
  public void testBuilder_orderEntriesByValueAfterExactSizeBuild_keepingLastWithoutDuplicates() {
    ImmutableMap.Builder<String, Integer> builder =
        new Builder<String, Integer>(3)
            .orderEntriesByValue(Ordering.natural())
            .put("three", 3)
            .put("one", 1);
    assertMapEquals(builder.buildKeepingLast(), "one", 1, "three", 3);
  }

  @GwtIncompatible // we haven't implemented this
  public void testBuilder_orderEntriesByValue_keepingLast_builderSizeFieldPreserved() {
    ImmutableMap.Builder<String, Integer> builder =
        new Builder<String, Integer>()
            .orderEntriesByValue(Ordering.natural())
            .put("one", 1)
            .put("one", 1);
    assertMapEquals(builder.buildKeepingLast(), "one", 1);
    assertThrows(IllegalArgumentException.class, () -> builder.buildOrThrow());
  }

  public void testBuilder_withImmutableEntry() {
    ImmutableMap<String, Integer> map =
        new Builder<String, Integer>().put(immutableEntry("one", 1)).buildOrThrow();
    assertMapEquals(map, "one", 1);
  }

  public void testBuilder_withImmutableEntryAndNullContents() {
    Builder<String, Integer> builder = new Builder<>();
    assertThrows(NullPointerException.class, () -> builder.put(immutableEntry("one", null)));
    assertThrows(NullPointerException.class, () -> builder.put(immutableEntry(null, 1)));
  }

  private static class StringHolder {
    @Nullable String string;
  }

  public void testBuilder_withMutableEntry() {
    ImmutableMap.Builder<String, Integer> builder = new Builder<>();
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
    assertMapEquals(builder.buildOrThrow(), "one", 1);
  }

  public void testBuilderPutAllWithEmptyMap() {
    ImmutableMap<String, Integer> map =
        new Builder<String, Integer>().putAll(Collections.emptyMap()).buildOrThrow();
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

    ImmutableMap<String, Integer> map =
        new Builder<String, Integer>().putAll(toPut).putAll(moreToPut).buildOrThrow();
    assertMapEquals(map, "one", 1, "two", 2, "three", 3, "four", 4, "five", 5);
  }

  public void testBuilderReuse() {
    Builder<String, Integer> builder = new Builder<>();
    ImmutableMap<String, Integer> mapOne = builder.put("one", 1).put("two", 2).buildOrThrow();
    ImmutableMap<String, Integer> mapTwo = builder.put("three", 3).put("four", 4).buildOrThrow();

    assertMapEquals(mapOne, "one", 1, "two", 2);
    assertMapEquals(mapTwo, "one", 1, "two", 2, "three", 3, "four", 4);
  }

  public void testBuilderPutNullKeyFailsAtomically() {
    Builder<String, Integer> builder = new Builder<>();
    assertThrows(NullPointerException.class, () -> builder.put(null, 1));
    builder.put("foo", 2);
    assertMapEquals(builder.buildOrThrow(), "foo", 2);
  }

  public void testBuilderPutImmutableEntryWithNullKeyFailsAtomically() {
    Builder<String, Integer> builder = new Builder<>();
    assertThrows(NullPointerException.class, () -> builder.put(immutableEntry(null, 1)));
    builder.put("foo", 2);
    assertMapEquals(builder.buildOrThrow(), "foo", 2);
  }

  public void testBuilderPutMutableEntryWithNullKeyFailsAtomically() {
    Builder<String, Integer> builder = new Builder<>();
    assertThrows(
        NullPointerException.class, () -> builder.put(new SimpleEntry<String, Integer>(null, 1)));
    builder.put("foo", 2);
    assertMapEquals(builder.buildOrThrow(), "foo", 2);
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

  public void testPuttingTheSameKeyTwiceThrowsOnBuild() {
    Builder<String, Integer> builder =
        new Builder<String, Integer>()
            .put("one", 1)
            .put("one", 1); // throwing on this line might be better but it's too late to change

    assertThrows(IllegalArgumentException.class, () -> builder.buildOrThrow());
  }

  public void testBuildKeepingLast_allowsOverwrite() {
    Builder<Integer, String> builder =
        new Builder<Integer, String>()
            .put(1, "un")
            .put(2, "deux")
            .put(70, "soixante-dix")
            .put(70, "septante")
            .put(70, "seventy")
            .put(1, "one")
            .put(2, "two");
    ImmutableMap<Integer, String> map = builder.buildKeepingLast();
    assertMapEquals(map, 1, "one", 2, "two", 70, "seventy");
  }

  public void testBuildKeepingLast_smallTableSameHash() {
    String key1 = "QED";
    String key2 = "R&D";
    assertThat(key1.hashCode()).isEqualTo(key2.hashCode());
    ImmutableMap<String, Integer> map =
        ImmutableMap.<String, Integer>builder()
            .put(key1, 1)
            .put(key2, 2)
            .put(key1, 3)
            .put(key2, 4)
            .buildKeepingLast();
    assertMapEquals(map, key1, 3, key2, 4);
  }

  // The java7 branch has different code depending on whether the entry indexes fit in a byte,
  // short, or int. The small table in testBuildKeepingLast_allowsOverwrite will test the byte
  // case. This method tests the short case.
  public void testBuildKeepingLast_shortTable() {
    Builder<Integer, String> builder = ImmutableMap.builder();
    Map<Integer, String> expected = new LinkedHashMap<>();
    for (int i = 0; i < 1000; i++) {
      // Truncate to even key, so we have put(0, "0") then put(0, "1"). Half the entries are
      // duplicates.
      Integer key = i & ~1;
      String value = String.valueOf(i);
      builder.put(key, value);
      expected.put(key, value);
    }
    ImmutableMap<Integer, String> map = builder.buildKeepingLast();
    assertThat(map).hasSize(500);
    assertThat(map).containsExactlyEntriesIn(expected).inOrder();
  }

  // This method tests the int case.
  public void testBuildKeepingLast_bigTable() {
    Builder<Integer, String> builder = ImmutableMap.builder();
    Map<Integer, String> expected = new LinkedHashMap<>();
    for (int i = 0; i < 200_000; i++) {
      // Truncate to even key, so we have put(0, "0") then put(0, "1"). Half the entries are
      // duplicates.
      Integer key = i & ~1;
      String value = String.valueOf(i);
      builder.put(key, value);
      expected.put(key, value);
    }
    ImmutableMap<Integer, String> map = builder.buildKeepingLast();
    assertThat(map).hasSize(100_000);
    assertThat(map).containsExactlyEntriesIn(expected).inOrder();
  }

  private static class ClassWithTerribleHashCode implements Comparable<ClassWithTerribleHashCode> {
    private final int value;

    ClassWithTerribleHashCode(int value) {
      this.value = value;
    }

    @Override
    public int compareTo(ClassWithTerribleHashCode that) {
      return Integer.compare(this.value, that.value);
    }

    @Override
    public boolean equals(@Nullable Object x) {
      return x instanceof ClassWithTerribleHashCode
          && ((ClassWithTerribleHashCode) x).value == value;
    }

    @Override
    public int hashCode() {
      return 23;
    }

    @Override
    public String toString() {
      return "ClassWithTerribleHashCode(" + value + ")";
    }
  }

  @GwtIncompatible
  public void testBuildKeepingLast_collisions() {
    for (int size : new int[] {80, 300}) { // linear-probing and SWAR-probing flood thresholds
      Map<ClassWithTerribleHashCode, Integer> expected = new LinkedHashMap<>();
      Builder<ClassWithTerribleHashCode, Integer> builder = new Builder<>();
      for (int i = 0; i < size; i++) {
        ClassWithTerribleHashCode key = new ClassWithTerribleHashCode(i);
        builder.put(key, i);
        builder.put(key, -i);
        expected.put(key, -i);
      }
      ImmutableMap<ClassWithTerribleHashCode, Integer> map = builder.buildKeepingLast();
      assertThat(map).containsExactlyEntriesIn(expected).inOrder();
      assertThat(map).isInstanceOf(JdkBackedImmutableMap.class);
    }
  }

  /**
   * Verifies that view {@code asList().get(index)} rejects indices whose {@code index << 1} bit
   * shift would wrap into valid flat-array bounds (such as {@link Integer#MIN_VALUE} or {@code 1 <<
   * 30}).
   */
  public void testKeySetAndValuesAsList_outOfBoundsBitShiftWraparound() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("a", 1, "b", 2);
    ImmutableList<Entry<String, Integer>> entries = map.entrySet().asList();
    ImmutableList<String> keys = map.keySet().asList();
    ImmutableList<Integer> values = map.values().asList();
    int[] badIndices = {-1, 2, Integer.MIN_VALUE, Integer.MIN_VALUE + 1, 1 << 30, (1 << 30) + 1};
    for (int badIndex : badIndices) {
      assertThrows(IndexOutOfBoundsException.class, () -> entries.get(badIndex));
      assertThrows(IndexOutOfBoundsException.class, () -> keys.get(badIndex));
      assertThrows(IndexOutOfBoundsException.class, () -> values.get(badIndex));
    }
  }

  @GwtIncompatible // Pattern, Matcher
  public void testBuilder_keepingLast_thenOrThrow() {
    ImmutableMap.Builder<String, Integer> builder =
        new Builder<String, Integer>()
            .put("three", 3)
            .put("one", 1)
            .put("five", 5)
            .put("four", 3)
            .put("four", 5)
            .put("four", 4) // this should win because it's last
            .put("two", 2);
    assertMapEquals(
        builder.buildKeepingLast(), "three", 3, "one", 1, "five", 5, "four", 4, "two", 2);
    IllegalArgumentException expected =
        assertThrows(IllegalArgumentException.class, () -> builder.buildOrThrow());
    // We don't really care which values the exception message contains, but they should be
    // different from each other. If buildKeepingLast() collapsed duplicates, that might end up not
    // being true.
    Pattern pattern = Pattern.compile("Multiple entries with same key: four=(.*) and four=(.*)");
    assertThat(expected).hasMessageThat().matches(pattern);
    Matcher matcher = pattern.matcher(expected.getMessage());
    assertThat(matcher.matches()).isTrue();
    assertThat(matcher.group(1)).isNotEqualTo(matcher.group(2));
  }

  public void testOf() {
    assertMapEquals(ImmutableMap.of("one", 1), "one", 1);
    assertMapEquals(ImmutableMap.of("one", 1, "two", 2), "one", 1, "two", 2);
    assertMapEquals(
        ImmutableMap.of("one", 1, "two", 2, "three", 3), "one", 1, "two", 2, "three", 3);
    assertMapEquals(
        ImmutableMap.of("one", 1, "two", 2, "three", 3, "four", 4),
        "one",
        1,
        "two",
        2,
        "three",
        3,
        "four",
        4);
    assertMapEquals(
        ImmutableMap.of("one", 1, "two", 2, "three", 3, "four", 4, "five", 5),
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
        ImmutableMap.of(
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
        ImmutableMap.of(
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
        ImmutableMap.of(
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
        ImmutableMap.of(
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
        ImmutableMap.of(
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
    assertThrows(NullPointerException.class, () -> ImmutableMap.of(null, 1));

    assertThrows(NullPointerException.class, () -> ImmutableMap.of("one", 1, null, 2));
  }

  public void testOfNullValue() {
    assertThrows(NullPointerException.class, () -> ImmutableMap.of("one", null));

    assertThrows(NullPointerException.class, () -> ImmutableMap.of("one", 1, "two", null));
  }

  public void testOfWithDuplicateKey() {
    assertThrows(IllegalArgumentException.class, () -> ImmutableMap.of("one", 1, "one", 1));
  }

  public void testCopyOfEmptyMap() {
    ImmutableMap<String, Integer> copy = ImmutableMap.copyOf(Collections.emptyMap());
    assertEquals(Collections.<String, Integer>emptyMap(), copy);
    assertThat(ImmutableMap.copyOf(copy)).isSameInstanceAs(copy);
  }

  public void testCopyOfSingletonMap() {
    ImmutableMap<String, Integer> copy = ImmutableMap.copyOf(singletonMap("one", 1));
    assertMapEquals(copy, "one", 1);
    assertThat(ImmutableMap.copyOf(copy)).isSameInstanceAs(copy);
  }

  public void testCopyOfNonCollectionIterable() {
    Iterable<Entry<String, Integer>> empty = Collections::emptyIterator;
    assertThat(ImmutableMap.copyOf(empty)).isSameInstanceAs(ImmutableMap.of());

    Iterable<Entry<String, Integer>> single =
        () -> Collections.singletonList(mapEntry("one", 1)).iterator();
    assertMapEquals(ImmutableMap.copyOf(single), "one", 1);

    Iterable<Entry<String, Integer>> two =
        () -> asList(mapEntry("one", 1), mapEntry("two", 2)).iterator();
    assertMapEquals(ImmutableMap.copyOf(two), "one", 1, "two", 2);

    Iterable<Entry<String, Integer>> nullEntry =
        () -> Collections.<Entry<String, Integer>>singletonList(null).iterator();
    assertThrows(NullPointerException.class, () -> ImmutableMap.copyOf(nullEntry));

    Iterable<Entry<String, Integer>> nullKey =
        () -> Collections.singletonList(mapEntry((String) null, 1)).iterator();
    assertThrows(NullPointerException.class, () -> ImmutableMap.copyOf(nullKey));

    Iterable<Entry<String, Integer>> nullValue =
        () -> Collections.singletonList(mapEntry("one", (Integer) null)).iterator();
    assertThrows(NullPointerException.class, () -> ImmutableMap.copyOf(nullValue));
  }

  public void testCopyOf() {
    Map<String, Integer> original = new LinkedHashMap<>();
    original.put("one", 1);
    original.put("two", 2);
    original.put("three", 3);

    ImmutableMap<String, Integer> copy = ImmutableMap.copyOf(original);
    assertMapEquals(copy, "one", 1, "two", 2, "three", 3);
    assertThat(ImmutableMap.copyOf(copy)).isSameInstanceAs(copy);
  }

  public void testToImmutableMap() {
    Collector<Entry<String, Integer>, ?, ImmutableMap<String, Integer>> collector =
        toImmutableMap(Entry::getKey, Entry::getValue);
    Equivalence<ImmutableMap<String, Integer>> equivalence =
        Equivalence.equals().<Entry<String, Integer>>pairwise().onResultOf(ImmutableMap::entrySet);
    CollectorTester.of(collector, equivalence)
        .expectCollects(
            ImmutableMap.of("one", 1, "two", 2, "three", 3),
            mapEntry("one", 1),
            mapEntry("two", 2),
            mapEntry("three", 3));
  }

  public void testToImmutableMap_exceptionOnDuplicateKey() {
    Collector<Entry<String, Integer>, ?, ImmutableMap<String, Integer>> collector =
        toImmutableMap(Entry::getKey, Entry::getValue);
    assertThrows(
        IllegalArgumentException.class,
        () -> Stream.of(mapEntry("one", 1), mapEntry("one", 11)).collect(collector));
  }

  public void testToImmutableMapMerging() {
    Collector<Entry<String, Integer>, ?, ImmutableMap<String, Integer>> collector =
        toImmutableMap(Entry::getKey, Entry::getValue, Integer::sum);
    Equivalence<ImmutableMap<String, Integer>> equivalence =
        Equivalence.equals().<Entry<String, Integer>>pairwise().onResultOf(ImmutableMap::entrySet);
    CollectorTester.of(collector, equivalence)
        .expectCollects(
            ImmutableMap.of("one", 1, "two", 4, "three", 3),
            mapEntry("one", 1),
            mapEntry("two", 2),
            mapEntry("three", 3),
            mapEntry("two", 2));
  }

  // Non-creation tests

  public void testNullGet() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("one", 1);
    assertThat(map.get(null)).isNull();
  }

  public void testAsMultimap() {
    ImmutableMap<String, Integer> map =
        ImmutableMap.of("one", 1, "won", 1, "two", 2, "too", 2, "three", 3);
    ImmutableSetMultimap<String, Integer> expected =
        ImmutableSetMultimap.of("one", 1, "won", 1, "two", 2, "too", 2, "three", 3);
    assertEquals(expected, map.asMultimap());
  }

  public void testAsMultimapWhenEmpty() {
    ImmutableMap<String, Integer> map = ImmutableMap.of();
    ImmutableSetMultimap<String, Integer> expected = ImmutableSetMultimap.of();
    assertEquals(expected, map.asMultimap());
  }

  @J2ktIncompatible
  @GwtIncompatible // NullPointerTester
  public void testNullPointers() {
    NullPointerTester tester = new NullPointerTester();
    tester.testAllPublicStaticMethods(ImmutableMap.class);
    tester.testAllPublicInstanceMethods(new ImmutableMap.Builder<Object, Object>());
    tester.testAllPublicInstanceMethods(ImmutableMap.of());
    tester.testAllPublicInstanceMethods(ImmutableMap.of("one", 1));
    tester.testAllPublicInstanceMethods(ImmutableMap.of("one", 1, "two", 2, "three", 3));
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
    Map<String, IntHolder> map = ImmutableMap.of("a", holderA, "b", holderB);
    holderA.value = 3;
    assertTrue(map.entrySet().contains(immutableEntry("a", new IntHolder(3))));
    Map<String, Integer> intMap = ImmutableMap.of("a", 3, "b", 2);
    assertEquals(intMap.hashCode(), map.entrySet().hashCode());
    assertEquals(intMap.hashCode(), map.hashCode());
  }

  public void testCopyOfEnumMap() {
    EnumMap<AnEnum, String> map = new EnumMap<>(AnEnum.class);
    map.put(AnEnum.B, "foo");
    map.put(AnEnum.C, "bar");
    assertTrue(ImmutableMap.copyOf(map) instanceof ImmutableEnumMap);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testViewSerialization() {
    Map<String, Integer> map = ImmutableMap.of("one", 1, "two", 2, "three", 3);
    LenientSerializableTester.reserializeAndAssertLenient(map.entrySet());
    LenientSerializableTester.reserializeAndAssertLenient(map.keySet());

    Collection<Integer> reserializedValues = reserialize(map.values());
    assertEquals(new ArrayList<>(map.values()), new ArrayList<>(reserializedValues));
    assertTrue(reserializedValues instanceof ImmutableCollection);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testKeySetIsSerializable_regularImmutableMap() {
    class NonSerializableClass {}

    Map<String, NonSerializableClass> map =
        RegularImmutableMap.fromEntries(ImmutableMap.entryOf("one", new NonSerializableClass()));
    Set<String> set = map.keySet();

    LenientSerializableTester.reserializeAndAssertLenient(set);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testKeySetIsSerializable_jdkBackedImmutableMap() {
    class NonSerializableClass {}

    Entry<String, NonSerializableClass>[] entries =
        arrayOf(ImmutableMap.entryOf("one", new NonSerializableClass()));

    ImmutableMap<String, NonSerializableClass> map =
        JdkBackedImmutableMap.create(1, entries, /* throwIfDuplicateKeys= */ true);
    Set<String> set = map.keySet();

    LenientSerializableTester.reserializeAndAssertLenient(set);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testValuesCollectionIsSerializable_regularImmutableMap() {
    class NonSerializableClass {}

    Map<NonSerializableClass, String> map =
        RegularImmutableMap.fromEntries(ImmutableMap.entryOf(new NonSerializableClass(), "value"));
    Collection<String> collection = map.values();

    LenientSerializableTester.reserializeAndAssertElementsEqual(collection);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testValuesCollectionIsSerializable_jdkBackedImmutableMap() {
    class NonSerializableClass {}

    Entry<NonSerializableClass, String>[] entries =
        arrayOf(ImmutableMap.entryOf(new NonSerializableClass(), "value"));

    ImmutableMap<NonSerializableClass, String> map =
        JdkBackedImmutableMap.create(1, entries, /* throwIfDuplicateKeys= */ true);
    Collection<String> collection = map.values();

    LenientSerializableTester.reserializeAndAssertElementsEqual(collection);
  }

  // TODO: Re-enable this test after moving to new serialization format in ImmutableMap.
  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  @SuppressWarnings("unchecked")
  public void ignore_testSerializationNoDuplication_regularImmutableMap() throws Exception {
    // Tests that serializing a map, its keySet, and values only writes the underlying data once.

    Entry<Integer, Integer>[] entries = (Entry<Integer, Integer>[]) new Entry<?, ?>[1000];
    for (int i = 0; i < 1000; i++) {
      entries[i] = ImmutableMap.entryOf(i, i);
    }

    ImmutableMap<Integer, Integer> map = RegularImmutableMap.fromEntries(entries);
    Set<Integer> keySet = map.keySet();
    Collection<Integer> values = map.values();

    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    ObjectOutputStream oos = new ObjectOutputStream(bytes);
    oos.writeObject(map);
    oos.flush();

    int mapSize = bytes.size();
    oos.writeObject(keySet);
    oos.writeObject(values);
    oos.close();

    int finalSize = bytes.size();

    assertThat(finalSize - mapSize).isLessThan(100);
  }

  // TODO: Re-enable this test after moving to new serialization format in ImmutableMap.
  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  @SuppressWarnings("unchecked")
  public void ignore_testSerializationNoDuplication_jdkBackedImmutableMap() throws Exception {
    // Tests that serializing a map, its keySet, and values only writes
    // the underlying data once.

    Entry<Integer, Integer>[] entries = (Entry<Integer, Integer>[]) new Entry<?, ?>[1000];
    for (int i = 0; i < 1000; i++) {
      entries[i] = ImmutableMap.entryOf(i, i);
    }

    ImmutableMap<Integer, Integer> map =
        JdkBackedImmutableMap.create(entries.length, entries, /* throwIfDuplicateKeys= */ true);
    Set<Integer> keySet = map.keySet();
    Collection<Integer> values = map.values();

    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    ObjectOutputStream oos = new ObjectOutputStream(bytes);
    oos.writeObject(map);
    oos.flush();

    int mapSize = bytes.size();
    oos.writeObject(keySet);
    oos.writeObject(values);
    oos.close();

    int finalSize = bytes.size();

    assertThat(finalSize - mapSize).isLessThan(100);
  }

  private static <T> T[] arrayOf(T... objs) {
    return objs;
  }

  @J2ktIncompatible
  @GwtIncompatible // assumptions about splitting
  public void testKeySetSplittable() {
    ImmutableMap<Integer, Integer> map =
        ImmutableMap.<Integer, Integer>builder()
            .put(1, 1)
            .put(2, 2)
            .put(3, 3)
            .put(4, 4)
            .put(5, 5)
            .put(6, 6)
            .buildOrThrow();
    assertThat(map.keySet().spliterator().trySplit()).isNotNull();
  }

  public void testEquals() {
    new EqualsTester()
        .addEqualityGroup(
            ImmutableMap.of(),
            ImmutableMap.builder().buildOrThrow(),
            ImmutableMap.ofEntries(),
            map())
        .addEqualityGroup(
            ImmutableMap.of(1, 1),
            ImmutableMap.builder().put(1, 1).buildOrThrow(),
            ImmutableMap.ofEntries(entry(1, 1)),
            map(1, 1))
        .addEqualityGroup(
            ImmutableMap.of(1, 1, 2, 2),
            ImmutableMap.builder().put(1, 1).put(2, 2).buildOrThrow(),
            ImmutableMap.ofEntries(entry(1, 1), entry(2, 2)),
            map(1, 1, 2, 2))
        .addEqualityGroup(
            ImmutableMap.of(1, 1, 2, 2, 3, 3),
            ImmutableMap.builder().put(1, 1).put(2, 2).put(3, 3).buildOrThrow(),
            ImmutableMap.ofEntries(entry(1, 1), entry(2, 2), entry(3, 3)),
            map(1, 1, 2, 2, 3, 3))
        .addEqualityGroup(
            ImmutableMap.of(1, 4, 2, 2, 3, 3),
            ImmutableMap.builder().put(1, 4).put(2, 2).put(3, 3).buildOrThrow(),
            ImmutableMap.ofEntries(entry(1, 4), entry(2, 2), entry(3, 3)),
            map(1, 4, 2, 2, 3, 3))
        .addEqualityGroup(
            ImmutableMap.of(1, 1, 2, 4, 3, 3),
            ImmutableMap.builder().put(1, 1).put(2, 4).put(3, 3).buildOrThrow(),
            ImmutableMap.ofEntries(entry(1, 1), entry(2, 4), entry(3, 3)),
            map(1, 1, 2, 4, 3, 3))
        .addEqualityGroup(
            ImmutableMap.of(1, 1, 2, 2, 3, 4),
            ImmutableMap.builder().put(1, 1).put(2, 2).put(3, 4).buildOrThrow(),
            ImmutableMap.ofEntries(entry(1, 1), entry(2, 2), entry(3, 4)),
            map(1, 1, 2, 2, 3, 4))
        .addEqualityGroup(
            ImmutableMap.of(1, 2, 2, 3, 3, 1),
            ImmutableMap.builder().put(1, 2).put(2, 3).put(3, 1).buildOrThrow(),
            ImmutableMap.ofEntries(entry(1, 2), entry(2, 3), entry(3, 1)),
            map(1, 2, 2, 3, 3, 1))
        .addEqualityGroup(
            ImmutableMap.of(1, 1, 2, 2, 3, 3, 4, 4),
            ImmutableMap.builder().put(1, 1).put(2, 2).put(3, 3).put(4, 4).buildOrThrow(),
            ImmutableMap.ofEntries(entry(1, 1), entry(2, 2), entry(3, 3), entry(4, 4)),
            map(1, 1, 2, 2, 3, 3, 4, 4))
        .addEqualityGroup(
            ImmutableMap.of(1, 1, 2, 2, 3, 3, 4, 4, 5, 5),
            ImmutableMap.builder().put(1, 1).put(2, 2).put(3, 3).put(4, 4).put(5, 5).buildOrThrow(),
            ImmutableMap.ofEntries(entry(1, 1), entry(2, 2), entry(3, 3), entry(4, 4), entry(5, 5)),
            map(1, 1, 2, 2, 3, 3, 4, 4, 5, 5))
        .testEquals();
  }

  public void testOfEntriesNull() {
    Entry<@Nullable Integer, @Nullable Integer> nullKey = entry(null, 23);
    assertThrows(NullPointerException.class, () -> ImmutableMap.ofEntries(nullKey));
    Entry<@Nullable Integer, @Nullable Integer> nullValue = entry(23, null);
    assertThrows(NullPointerException.class, () -> ImmutableMap.ofEntries(nullValue));
  }

  private static <T> Map<T, T> map(T... keysAndValues) {
    assertThat(keysAndValues.length % 2).isEqualTo(0);
    LinkedHashMap<T, T> map = new LinkedHashMap<>();
    for (int i = 0; i < keysAndValues.length; i += 2) {
      T key = keysAndValues[i];
      T value = keysAndValues[i + 1];
      T old = map.put(key, value);
      assertWithMessage("Key %s set to %s and %s", key, value, old).that(old).isNull();
    }
    return map;
  }

  private static <T extends @Nullable Object> Entry<T, T> entry(T key, T value) {
    return new SimpleImmutableEntry<>(key, value);
  }

  public void testCopyOfMutableEntryList() {
    List<Entry<String, String>> entryList =
        asList(new SimpleEntry<>("a", "1"), new SimpleEntry<>("b", "2"));
    ImmutableMap<String, String> map = ImmutableMap.copyOf(entryList);
    assertThat(map).containsExactly("a", "1", "b", "2").inOrder();
    entryList.get(0).setValue("3");
    assertThat(map).containsExactly("a", "1", "b", "2").inOrder();
  }

  public void testBuilderPutAllEntryList() {
    List<Entry<String, String>> entryList =
        asList(new SimpleEntry<>("a", "1"), new SimpleEntry<>("b", "2"));
    ImmutableMap<String, String> map =
        ImmutableMap.<String, String>builder().putAll(entryList).buildOrThrow();
    assertThat(map).containsExactly("a", "1", "b", "2").inOrder();
    entryList.get(0).setValue("3");
    assertThat(map).containsExactly("a", "1", "b", "2").inOrder();
  }

  public void testBuilderPutAllEntryListJdkBacked() {
    List<Entry<String, String>> entryList =
        asList(new SimpleEntry<>("a", "1"), new SimpleEntry<>("b", "2"));
    ImmutableMap<String, String> map =
        ImmutableMap.<String, String>builder().putAll(entryList).buildJdkBacked();
    assertThat(map).containsExactly("a", "1", "b", "2").inOrder();
    entryList.get(0).setValue("3");
    assertThat(map).containsExactly("a", "1", "b", "2").inOrder();
  }

  @GwtIncompatible
  public void testEntrySetSpliteratorDistinct() {
    ImmutableMap<String, String> map = ImmutableMap.of("foo", "bar", "baz", "quux");
    assertThat(map.entrySet().spliterator().characteristics() & Spliterator.DISTINCT)
        .isNotEqualTo(0);
  }

  /**
   * Exercises every {@link RegularImmutableMap} hash-table tier and boundary size:
   *
   * <ul>
   *   <li>Tier 1 {@code byte[]} linear probing ({@code n <= 255}), including 50% load-factor
   *       doublings ({@code 16->17}, {@code 32->33}, {@code 64->65}, {@code 128->129}), signed-byte
   *       wraparound ({@code 128}), and maximum 0-based entry index {@code 254} at {@code n = 255}.
   *   <li>Tier 2 SWAR-16 ({@code 256 <= n <= 65,536}).
   *   <li>Tier 2 SWAR-32 ({@code n > 65,536}).
   * </ul>
   */
  @GwtIncompatible
  public void testRegularImmutableMapAllTiersAndBoundaries() {
    int[] sizes = {
      0, 1, 2, 6, 7, 8, 16, 17, 32, 33, 64, 65, 128, 129, 254, 255, 256, 257, 1024, 65_535, 65_536,
      65_537, 104_857, 104_858
    };
    for (int n : sizes) {
      ImmutableMap.Builder<Integer, Integer> builder = ImmutableMap.builderWithExpectedSize(n);
      for (int i = 0; i < n; i++) {
        builder.put(i, i * 3 + 1);
      }
      ImmutableMap<Integer, Integer> map = builder.buildOrThrow();
      if (n != 1) {
        assertThat(map).isInstanceOf(RegularImmutableMap.class);
      }
      assertThat(map).hasSize(n);
      // Spot-check hits, misses, and null handling across all tiers.
      if (n > 0) {
        assertThat(map.get(0)).isEqualTo(1);
        assertThat(map.get(n / 2)).isEqualTo((n / 2) * 3 + 1);
        assertThat(map.get(n - 1)).isEqualTo((n - 1) * 3 + 1);
        assertThat(map.containsKey(0)).isTrue();
        assertThat(map.containsKey(n - 1)).isTrue();
      }
      assertThat(map.get(-1)).isNull();
      assertThat(map.get(n)).isNull();
      assertThat(map.get(null)).isNull();
      assertThat(map.containsKey(-1)).isFalse();
      if (n <= 1024) {
        Map<Integer, Integer> expected = new LinkedHashMap<>();
        int expectedHash = 0;
        for (int i = 0; i < n; i++) {
          assertThat(map.get(i)).isEqualTo(i * 3 + 1);
          expected.put(i, i * 3 + 1);
          expectedHash += Integer.hashCode(i) ^ Integer.hashCode(i * 3 + 1);
        }
        assertThat(map.hashCode()).isEqualTo(expectedHash);
        assertThat(map).containsExactlyEntriesIn(expected).inOrder();
        assertThat(map).isEqualTo(expected);
      }
    }
  }

  /**
   * Exercises {@link ImmutableMap.Builder#buildKeepingLast} when deduplication shrinks a map across
   * table-size or storage-tier boundaries (within {@code byte[]}, SWAR-16 to {@code byte[]} at the
   * {@code n = 255} max-byte boundary and below, and SWAR-32 to SWAR-16), verifying that lookups
   * succeed and a subsequent {@link ImmutableMap.Builder#buildOrThrow} still fails.
   */
  @GwtIncompatible
  public void testBuildKeepingLastCrossingTierBoundaries() {
    // 16 entries with 6 unique keys: shrinks byte[] table size from 32 to 16.
    ImmutableMap.Builder<Integer, Integer> byteShrink = ImmutableMap.builder();
    for (int i = 0; i < 6; i++) {
      byteShrink.put(i, i);
      byteShrink.put(i, i + 100);
    }
    byteShrink.put(0, 999);
    byteShrink.put(1, 998);
    byteShrink.put(2, 997);
    byteShrink.put(3, 996);
    ImmutableMap<Integer, Integer> shrunkByteMap = byteShrink.buildKeepingLast();
    assertThat(shrunkByteMap).hasSize(6);
    assertThat(shrunkByteMap.get(0)).isEqualTo(999);
    assertThat(shrunkByteMap.get(5)).isEqualTo(105);
    assertThrows(IllegalArgumentException.class, byteShrink::buildOrThrow);

    // 220 entries with 120 unique keys (duplicates at entry indices >= 64): stays in byte[] and
    // shrinks table size from 512 to 256 under the 50% load-factor limit.
    ImmutableMap.Builder<Integer, Integer> byteHighIndexShrink = ImmutableMap.builder();
    for (int i = 0; i < 120; i++) {
      byteHighIndexShrink.put(i, i);
    }
    for (int i = 20; i < 120; i++) {
      byteHighIndexShrink.put(i, i + 1000);
    }
    ImmutableMap<Integer, Integer> shrunkHighIndexByteMap = byteHighIndexShrink.buildKeepingLast();
    assertThat(shrunkHighIndexByteMap).hasSize(120);
    for (int i = 0; i < 120; i++) {
      assertThat(shrunkHighIndexByteMap.get(i)).isEqualTo(i < 20 ? i : i + 1000);
    }
    assertThrows(IllegalArgumentException.class, byteHighIndexShrink::buildOrThrow);

    // 256 entries with 255 unique keys: starts in SWAR-16 (>= 256), compacts into byte[] at the
    // exact max capacity (n = 255, max entry index 254).
    ImmutableMap.Builder<Integer, Integer> swarToByteMax = ImmutableMap.builder();
    for (int i = 0; i < 255; i++) {
      swarToByteMax.put(i, i);
    }
    swarToByteMax.put(254, -254);
    ImmutableMap<Integer, Integer> swarToMaxByteMap = swarToByteMax.buildKeepingLast();
    assertThat(swarToMaxByteMap).hasSize(255);
    assertThat(swarToMaxByteMap.get(0)).isEqualTo(0);
    assertThat(swarToMaxByteMap.get(128)).isEqualTo(128);
    assertThat(swarToMaxByteMap.get(254)).isEqualTo(-254);
    assertThrows(IllegalArgumentException.class, swarToByteMax::buildOrThrow);

    // 300 entries with 150 unique keys: starts in SWAR-16 (>= 256), compacts into byte[] (<= 255).
    ImmutableMap.Builder<Integer, Integer> swarToByte = ImmutableMap.builder();
    for (int i = 0; i < 150; i++) {
      swarToByte.put(i, i);
      swarToByte.put(i, -i);
    }
    ImmutableMap<Integer, Integer> swarToByteMap = swarToByte.buildKeepingLast();
    assertThat(swarToByteMap).hasSize(150);
    for (int i = 0; i < 150; i++) {
      assertThat(swarToByteMap.get(i)).isEqualTo(-i);
    }
    assertThrows(IllegalArgumentException.class, swarToByte::buildOrThrow);

    // 66,000 entries with 65,000 unique keys: starts in SWAR-32 (> 65,536), compacts into SWAR-16.
    ImmutableMap.Builder<Integer, Integer> swar32To16 =
        ImmutableMap.builderWithExpectedSize(66_000);
    for (int i = 0; i < 65_000; i++) {
      swar32To16.put(i, i);
    }
    for (int i = 0; i < 1_000; i++) {
      swar32To16.put(i, -i - 1);
    }
    ImmutableMap<Integer, Integer> swar32ToSwar16Map = swar32To16.buildKeepingLast();
    assertThat(swar32ToSwar16Map).hasSize(65_000);
    assertThat(swar32ToSwar16Map.get(0)).isEqualTo(-1);
    assertThat(swar32ToSwar16Map.get(999)).isEqualTo(-1000);
    assertThat(swar32ToSwar16Map.get(1000)).isEqualTo(1000);
    assertThat(swar32ToSwar16Map.get(64_999)).isEqualTo(64_999);
    assertThrows(IllegalArgumentException.class, swar32To16::buildOrThrow);
  }

  /**
   * Verifies that Tier-1 {@code byte[]} construction detects adversarial ascending smeared-hash
   * placement (including circular wrap-around across the end of the table), where each insertion
   * lands at its home slot with zero probes but creates a long occupied run.
   */
  @GwtIncompatible
  public void testHashFloodingTier1AscendingSmearedHashes() {
    int tableSize = 512;
    int mask = tableSize - 1;
    int[] hashForSlot = new int[tableSize];
    boolean[] foundSlot = new boolean[tableSize];
    int found = 0;
    for (int h = 0; found < tableSize; h++) {
      int slot = Hashing.smear(h) & mask;
      if (!foundSlot[slot]) {
        foundSlot[slot] = true;
        hashForSlot[slot] = h;
        found++;
      }
    }

    // Contiguous run at slots [0..254] and wrap-around run at slots [450..511, 0..192].
    for (int startSlot : new int[] {0, 450}) {
      ImmutableMap.Builder<Object, Integer> builder = ImmutableMap.builder();
      Object[] keys = new Object[255];
      for (int i = 0; i < 255; i++) {
        int fixedHash = hashForSlot[(startSlot + i) & mask];
        keys[i] =
            new Object() {
              @Override
              public int hashCode() {
                return fixedHash;
              }

              @Override
              public boolean equals(@Nullable Object other) {
                return this == other;
              }
            };
        builder.put(keys[i], i);
      }
      ImmutableMap<Object, Integer> map = builder.buildOrThrow();
      assertThat(map).isInstanceOf(JdkBackedImmutableMap.class);
      assertThat(map).hasSize(255);
      for (int i = 0; i < 255; i++) {
        assertThat(map.get(keys[i])).isEqualTo(i);
      }
    }
  }

  /**
   * Verifies that Tier-2 SWAR construction detects small identical-hash collision clusters well
   * below the 17-group (136-slot) probe limit by bounding tag-matching key comparisons per insert.
   */
  @GwtIncompatible
  public void testHashFloodingTier2SwarIdenticalHashClusters() {
    ImmutableMap.Builder<Object, Integer> builder = ImmutableMap.builder();
    Object[] collidingKeys = new Object[14];
    for (int i = 0; i < collidingKeys.length; i++) {
      collidingKeys[i] =
          new Object() {
            @Override
            public int hashCode() {
              return 0x12345678;
            }

            @Override
            public boolean equals(@Nullable Object other) {
              return this == other;
            }
          };
      builder.put(collidingKeys[i], i);
    }
    for (int i = 0; i < 286; i++) {
      builder.put("normal-" + i, 1000 + i);
    }
    ImmutableMap<Object, Integer> map = builder.buildOrThrow();
    assertThat(map).isInstanceOf(JdkBackedImmutableMap.class);
    assertThat(map).hasSize(300);
    for (int i = 0; i < collidingKeys.length; i++) {
      assertThat(map.get(collidingKeys[i])).isEqualTo(i);
    }
    assertThat(map.get("normal-0")).isEqualTo(1000);
    assertThat(map.get("normal-285")).isEqualTo(1285);
  }

  /**
   * Verifies that duplicate-key exceptions format both the existing key and the conflicting key
   * using their own {@code toString()} representations across both Tier-1 and Tier-2 tables.
   */
  @GwtIncompatible
  public void testDuplicateKeyExceptionPreservesDistinctToString() {
    final class CaseInsensitiveKey {
      final String raw;

      CaseInsensitiveKey(String raw) {
        this.raw = raw;
      }

      @Override
      public int hashCode() {
        return raw.toLowerCase(Locale.ROOT).hashCode();
      }

      @Override
      public boolean equals(@Nullable Object other) {
        return other instanceof CaseInsensitiveKey
            && raw.equalsIgnoreCase(((CaseInsensitiveKey) other).raw);
      }

      @Override
      public String toString() {
        return raw;
      }
    }

    // Tier 1 (byte[])
    ImmutableMap.Builder<Object, Integer> linearBuilder =
        ImmutableMap.<Object, Integer>builder()
            .put(new CaseInsensitiveKey("Foo"), 1)
            .put(new CaseInsensitiveKey("foo"), 2);
    IllegalArgumentException linearEx =
        assertThrows(IllegalArgumentException.class, linearBuilder::buildOrThrow);
    assertThat(linearEx).hasMessageThat().contains("foo=2");
    assertThat(linearEx).hasMessageThat().contains("Foo=1");

    // Tier 2 (SWAR)
    ImmutableMap.Builder<Object, Integer> swarBuilder = ImmutableMap.builder();
    swarBuilder.put(new CaseInsensitiveKey("Bar"), 1);
    for (int i = 0; i < 260; i++) {
      swarBuilder.put("k" + i, i);
    }
    swarBuilder.put(new CaseInsensitiveKey("bar"), 2);
    IllegalArgumentException swarEx =
        assertThrows(IllegalArgumentException.class, swarBuilder::buildOrThrow);
    assertThat(swarEx).hasMessageThat().contains("bar=2");
    assertThat(swarEx).hasMessageThat().contains("Bar=1");
  }

  /**
   * Verifies that Tier-2 SWAR {@link RegularImmutableMap} construction detects adversarial
   * zero-probe triangular full-group chains (both in {@code buildOrThrow} and in {@code
   * buildKeepingLast} without rehashing) via {@link SwarTables#hasLongFullGroupChain}.
   */
  @GwtIncompatible
  public void testHashFloodingTier2SwarTriangularFullGroupChain() {
    // n = 300 -> numGroups = chooseNumGroups(300, 6) = 64, maxProbes = maxGroupProbes(64) = 24.
    int n = 300;
    int numGroups = SwarTables.chooseNumGroups(n, /* maxPerGroup= */ 6);
    int groupMask = numGroups - 1;
    int maxProbes = SwarTables.maxGroupProbes(numGroups);

    // Collect the first `maxProbes` groups along triangular probing starting from group 50.
    int[] chainGroups = new int[maxProbes];
    boolean[] inChain = new boolean[numGroups];
    int cur = 50;
    for (int step = 0; step < maxProbes; step++) {
      chainGroups[step] = cur;
      inChain[cur] = true;
      cur = (cur + step + 1) & groupMask;
    }

    // Find 8 distinct-H2 hashes for every group so every insert lands in its home group with 0
    // probes and 0 tag matches.
    int[][] hashesByGroup = new int[numGroups][8];
    int[] counts = new int[numGroups];
    boolean[][] usedTop7 = new boolean[numGroups][128];
    int filledGroups = 0;
    for (int h = 0; filledGroups < numGroups; h++) {
      int smeared = Hashing.smear(h);
      int g = smeared & groupMask;
      int top7 = smeared >>> 25;
      if (counts[g] < 8 && !usedTop7[g][top7]) {
        usedTop7[g][top7] = true;
        hashesByGroup[g][counts[g]++] = h;
        if (counts[g] == 8) {
          filledGroups++;
        }
      }
    }

    // 1. Negative control: filling maxProbes - 1 groups (leaving 1 lane open in the last chain
    // group) must stay RegularImmutableMap.
    Object[] belowLimitKeys =
        buildTriangularChainKeys(
            n, groupMask, chainGroups, inChain, hashesByGroup, /* completeChain= */ false);
    ImmutableMap.Builder<Object, Integer> belowLimitBuilder =
        ImmutableMap.builderWithExpectedSize(n);
    for (int i = 0; i < n; i++) {
      belowLimitBuilder.put(belowLimitKeys[i], i);
    }
    ImmutableMap<Object, Integer> belowLimitMap = belowLimitBuilder.buildOrThrow();
    assertThat(belowLimitMap).isInstanceOf(RegularImmutableMap.class);
    assertThat(belowLimitMap).hasSize(n);

    // 2. buildOrThrow() must detect the 24-group triangular chain and fall back to JDK.
    Object[] keys =
        buildTriangularChainKeys(
            n, groupMask, chainGroups, inChain, hashesByGroup, /* completeChain= */ true);
    ImmutableMap.Builder<Object, Integer> builder = ImmutableMap.builderWithExpectedSize(n);
    for (int i = 0; i < n; i++) {
      builder.put(keys[i], i);
    }
    ImmutableMap<Object, Integer> floodedMap = builder.buildOrThrow();
    assertThat(floodedMap).isInstanceOf(JdkBackedImmutableMap.class);
    assertThat(floodedMap).hasSize(n);
    for (int i = 0; i < n; i++) {
      assertThat(floodedMap.get(keys[i])).isEqualTo(i);
    }

    // 3. buildKeepingLast() with a duplicate that does NOT shrink numGroups (!needsRehash) must
    // still detect the triangular chain on the retained table and fall back to JDK.
    ImmutableMap.Builder<Object, Integer> dupBuilder = ImmutableMap.builderWithExpectedSize(n + 1);
    for (int i = 0; i < n; i++) {
      dupBuilder.put(keys[i], i);
    }
    dupBuilder.put(keys[0], 999);
    ImmutableMap<Object, Integer> floodedDupMap = dupBuilder.buildKeepingLast();
    assertThat(floodedDupMap).isInstanceOf(JdkBackedImmutableMap.class);
    assertThat(floodedDupMap).hasSize(n);
    assertThat(floodedDupMap.get(keys[0])).isEqualTo(999);
    assertThrows(IllegalArgumentException.class, dupBuilder::buildOrThrow);
  }

  @GwtIncompatible
  private static Object[] buildTriangularChainKeys(
      int n,
      int groupMask,
      int[] chainGroups,
      boolean[] inChain,
      int[][] hashesByGroup,
      boolean completeChain) {
    Object[] keys = new Object[n];
    int idx = 0;
    for (int s = 0; s < chainGroups.length; s++) {
      int lanesToFill = (!completeChain && s == chainGroups.length - 1) ? 7 : 8;
      for (int lane = 0; lane < lanesToFill; lane++) {
        keys[idx++] = fixedHashObject(hashesByGroup[chainGroups[s]][lane]);
      }
    }
    int fillerGroup = 0;
    int fillerLane = 0;
    while (idx < n) {
      while (inChain[fillerGroup]) {
        fillerGroup = (fillerGroup + 1) & groupMask;
      }
      keys[idx++] = fixedHashObject(hashesByGroup[fillerGroup][fillerLane]);
      fillerGroup = (fillerGroup + 1) & groupMask;
      if (fillerGroup == 0) {
        fillerLane++;
      }
    }
    return keys;
  }

  @GwtIncompatible
  private static Object fixedHashObject(int fixedHash) {
    return new Object() {
      @Override
      public int hashCode() {
        return fixedHash;
      }

      @Override
      public boolean equals(@Nullable Object other) {
        return this == other;
      }
    };
  }

  /**
   * Verifies shared flat map equality ({@link ImmutableMapEntrySet.FlatEntrySet#equalsForward}) on
   * {@link RegularImmutableMap} across self-identity, null-valued maps, empty maps, and
   * incompatible typed/sorted maps whose {@code get()} throws {@code ClassCastException} or {@code
   * NullPointerException}.
   */
  @GwtIncompatible
  @SuppressWarnings("EqualsIncompatibleType") // intentionally verifying Map.equals returns false
  public void testFlatEquals_incompatibleMapsAndEdgeCases() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("a", 1, "b", 2);
    assertThat(map).isInstanceOf(RegularImmutableMap.class);

    assertThat(map.equals(map)).isTrue();
    assertThat(map.equals(null)).isFalse();
    assertThat(map.equals("not a map")).isFalse();
    assertThat(map.equals(ImmutableMap.of("a", 1))).isFalse();
    assertThat(map.equals(ImmutableBiMap.of("a", 1, "b", 2))).isTrue();
    assertThat(map.equals(ImmutableMap.of("a", 1, "b", 3))).isFalse();
    assertThat(
            map.equals(
                ImmutableMap.<String, Integer>builder().put("a", 1).put("b", 2).buildJdkBacked()))
        .isTrue();

    Map<String, @Nullable Integer> nullValued = new HashMap<>();
    nullValued.put("a", 1);
    nullValued.put("b", null);
    assertThat(map.equals(nullValued)).isFalse();

    assertThat(ImmutableMap.of().equals(Collections.emptyMap())).isTrue();
    assertThat(ImmutableMap.of().equals(map)).isFalse();

    TreeMap<Integer, String> incompatibleTreeMap = new TreeMap<>(ImmutableMap.of(1, "a", 2, "b"));
    assertThat(map.equals(incompatibleTreeMap)).isFalse();

    ImmutableSortedMap<Integer, String> incompatibleSorted = ImmutableSortedMap.of(1, "a", 2, "b");
    assertThat(map.equals(incompatibleSorted)).isFalse();

    EnumMap<AnEnum, String> enumMap = new EnumMap<>(AnEnum.class);
    enumMap.put(AnEnum.A, "a");
    enumMap.put(AnEnum.B, "b");
    assertThat(map.equals(enumMap)).isFalse();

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
    assertThat(map.equals(npeMap)).isFalse();
  }

  /**
   * Verifies {@link ImmutableMapEntrySet.FlatEntrySet} paths on {@link RegularImmutableMap} ({@code
   * iterator}, {@code copyIntoArray} with non-zero offset, {@code forEach}, {@code spliterator},
   * and {@code asList} bounds and containment).
   */
  @GwtIncompatible
  @SuppressWarnings({
    "CollectionIncompatibleType", // verifying contains() rejects incompatible entry types
    "DoNotCall", // verifying UnmodifiableIterator.remove() throws UnsupportedOperationException
  })
  public void testFlatEntrySet_forwardPaths() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("one", 1, "two", 2, "three", 3, "four", 4);
    ImmutableSet<Entry<String, Integer>> entrySet = map.entrySet();
    assertThat(entrySet).isInstanceOf(ImmutableMapEntrySet.FlatEntrySet.class);
    List<Entry<String, Integer>> expected =
        asList(mapEntry("one", 1), mapEntry("two", 2), mapEntry("three", 3), mapEntry("four", 4));

    // iterator()
    Iterator<Entry<String, Integer>> it = entrySet.iterator();
    List<Entry<String, Integer>> iterated = new ArrayList<>();
    while (it.hasNext()) {
      iterated.add(it.next());
    }
    assertThat(iterated).containsExactlyElementsIn(expected).inOrder();
    assertThrows(NoSuchElementException.class, it::next);
    Iterator<Entry<String, Integer>> it2 = entrySet.iterator();
    Entry<String, Integer> unused = it2.next();
    assertThrows(UnsupportedOperationException.class, it2::remove);

    // copyIntoArray() with non-zero offset
    @Nullable Object[] dst = new @Nullable Object[expected.size() + 2];
    dst[0] = "leading";
    dst[expected.size() + 1] = "trailing";
    int nextOffset = entrySet.copyIntoArray(dst, 1);
    assertThat(nextOffset).isEqualTo(1 + expected.size());
    assertThat(dst[0]).isEqualTo("leading");
    assertThat(dst[expected.size() + 1]).isEqualTo("trailing");
    for (int i = 0; i < expected.size(); i++) {
      assertThat(dst[1 + i]).isEqualTo(expected.get(i));
    }

    // forEach()
    List<Entry<String, Integer>> visited = new ArrayList<>();
    entrySet.forEach(visited::add);
    assertThat(visited).containsExactlyElementsIn(expected).inOrder();
    assertThrows(NullPointerException.class, () -> entrySet.forEach(null));

    // spliterator() (splitting tested on JVM below)
    Spliterator<Entry<String, Integer>> sp = entrySet.spliterator();
    int required =
        Spliterator.ORDERED | Spliterator.DISTINCT | Spliterator.NONNULL | Spliterator.IMMUTABLE;
    assertThat(sp.characteristics() & required).isEqualTo(required);
    Spliterator<Entry<String, Integer>> firstHalf = sp.trySplit();
    List<Entry<String, Integer>> splitVisited = new ArrayList<>();
    if (firstHalf != null) {
      firstHalf.forEachRemaining(splitVisited::add);
    }
    sp.forEachRemaining(splitVisited::add);
    assertThat(splitVisited).containsExactlyElementsIn(expected).inOrder();

    // asList()
    ImmutableList<Entry<String, Integer>> asList = entrySet.asList();
    assertThat(asList).containsExactlyElementsIn(expected).inOrder();
    assertThrows(IndexOutOfBoundsException.class, () -> asList.get(-1));
    assertThrows(IndexOutOfBoundsException.class, () -> asList.get(expected.size()));
    assertThrows(IndexOutOfBoundsException.class, () -> asList.get(1 << 30));
    assertThat(asList.contains(mapEntry("two", 2))).isTrue();
    assertThat(asList.contains(mapEntry("two", 99))).isFalse();
    assertThat(asList.contains(mapEntry(2, "two"))).isFalse();
  }

  @J2ktIncompatible
  @GwtIncompatible // assumptions about splitting
  public void testFlatEntrySet_splittable() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("one", 1, "two", 2, "three", 3, "four", 4);
    assertThat(map.entrySet().spliterator().trySplit()).isNotNull();
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testFlatEntrySet_andViewsSerialization() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("one", 1, "two", 2, "three", 3);
    reserializeAndAssert(map.entrySet());
    reserializeAndAssert(map.entrySet().asList());
    // KeySet and Values serialize via ImmutableSet/ImmutableList SerializedForm rather than
    // capturing the entire map, so deserialized instances have concrete ImmutableSet/List types.
    assertThat(reserialize(map.keySet())).containsExactly("one", "two", "three").inOrder();
    assertThat(reserialize(map.values())).containsExactly(1, 2, 3).inOrder();
    reserializeAndAssert(ImmutableMap.of().entrySet());
    reserializeAndAssert(ImmutableMap.of().entrySet().asList());
  }

  /**
   * Verifies {@link ImmutableMap.Builder#buildKeepingLast} when duplicate keys collide within the
   * exact same SWAR-16 group (both without rehashing and with builder reuse afterward), proving
   * packed entry indices are never corrupted and first-seen key order with last-seen values is
   * preserved.
   */
  @GwtIncompatible
  public void testBuildKeepingLast_sameSwarGroupDuplicateCollisions() {
    // n = 280 -> numGroups = 64 (groupMask = 63). Pick 5 distinct keys mapping to group 0, put
    // them with duplicates interleaved across 275 other keys so deduplication stays in SWAR-16
    // (uniqueCount = 270 -> numGroups still 64, needsRehash = false).
    int groupMask = 63;
    Object[] sameGroupKeys = new Object[5];
    int found = 0;
    for (int h = 0; found < sameGroupKeys.length; h++) {
      if ((Hashing.smear(h) & groupMask) == 0) {
        int fixedHash = h;
        sameGroupKeys[found++] =
            new Object() {
              @Override
              public int hashCode() {
                return fixedHash;
              }

              @Override
              public boolean equals(@Nullable Object other) {
                return this == other;
              }
            };
      }
    }

    ImmutableMap.Builder<Object, Integer> builder = ImmutableMap.builderWithExpectedSize(280);
    Map<Object, Integer> expected = new LinkedHashMap<>();
    for (int i = 0; i < sameGroupKeys.length; i++) {
      builder.put(sameGroupKeys[i], i);
      expected.put(sameGroupKeys[i], i);
    }
    for (int i = 0; i < 265; i++) {
      String k = "unique-" + i;
      builder.put(k, i);
      expected.put(k, i);
    }
    // Duplicate all 5 keys twice within the same SWAR group (10 duplicate puts total).
    for (int round = 1; round <= 2; round++) {
      for (int i = 0; i < sameGroupKeys.length; i++) {
        int updated = round * 1000 + i;
        builder.put(sameGroupKeys[i], updated);
        expected.put(sameGroupKeys[i], updated);
      }
    }

    ImmutableMap<Object, Integer> map = builder.buildKeepingLast();
    assertThat(map).isInstanceOf(RegularImmutableMap.class);
    assertThat(map).hasSize(270);
    assertThat(map).containsExactlyEntriesIn(expected).inOrder();
    for (Entry<Object, Integer> entry : expected.entrySet()) {
      assertThat(map.get(entry.getKey())).isEqualTo(entry.getValue());
    }

    // Reusing the builder after buildKeepingLast must keep the first map immutable and preserve
    // all original puts for subsequent builds.
    builder.put(sameGroupKeys[0], 9999);
    ImmutableMap<Object, Integer> map2 = builder.buildKeepingLast();
    assertThat(map.get(sameGroupKeys[0])).isEqualTo(2000);
    assertThat(map2.get(sameGroupKeys[0])).isEqualTo(9999);
    assertThrows(IllegalArgumentException.class, builder::buildOrThrow);
  }

  /**
   * Verifies that Tier-2 SWAR construction in {@link RegularImmutableMap} keeps high-7-bit H2 tags
   * orthogonal to low-bit power-of-2 group indices: 15 keys with identical low 7 bits (mapping to
   * group 0) and distinct top 7 bits must stay in {@link RegularImmutableMap} without triggering H2
   * tag-match flooding.
   */
  @GwtIncompatible
  public void testHashFlooding_lowBitGroupCollisionsFilteredByHighBitH2() {
    // n = 300 -> numGroups = 64 (groupMask = 63 = low 6 bits). Pick 15 keys with identical low 7
    // bits (smeared & 0x7F == 0) and 15 distinct top-7-bit H2 tags (smeared >>> 25).
    Object[] sameLowBitsDistinctHigh7 = new Object[15];
    int found = 0;
    boolean[] seenHigh7 = new boolean[128];
    for (int h = 0; found < sameLowBitsDistinctHigh7.length; h++) {
      int smeared = Hashing.smear(h);
      int high7 = smeared >>> 25;
      if ((smeared & 0x7F) == 0 && !seenHigh7[high7]) {
        seenHigh7[high7] = true;
        int fixedHash = h;
        sameLowBitsDistinctHigh7[found++] =
            new Object() {
              @Override
              public int hashCode() {
                return fixedHash;
              }

              @Override
              public boolean equals(@Nullable Object other) {
                return this == other;
              }
            };
      }
    }

    ImmutableMap.Builder<Object, Integer> builder = ImmutableMap.builderWithExpectedSize(300);
    for (int i = 0; i < sameLowBitsDistinctHigh7.length; i++) {
      builder.put(sameLowBitsDistinctHigh7[i], i);
    }
    for (int i = 0; i < 300 - sameLowBitsDistinctHigh7.length; i++) {
      builder.put("pad-" + i, 1000 + i);
    }
    ImmutableMap<Object, Integer> map = builder.buildOrThrow();
    assertThat(map).isInstanceOf(RegularImmutableMap.class);
    assertThat(map).hasSize(300);
    for (int i = 0; i < sameLowBitsDistinctHigh7.length; i++) {
      assertThat(map.get(sameLowBitsDistinctHigh7[i])).isEqualTo(i);
    }
  }

  /**
   * Verifies wire-compatible Java deserialization of pre-refactor {@link ImmutableMapEntry}, {@code
   * NonTerminalImmutableMapEntry}, and {@code NonTerminalImmutableBiMapEntry} serialized payloads,
   * ensuring the {@code final} entry class and {@code private} deserialization stubs still read
   * legacy streams cleanly.
   */
  @J2ktIncompatible
  @GwtIncompatible // ObjectInputStream
  public void testLegacyImmutableMapEntryDeserialization() throws Exception {
    // Captured from pre-refactor Guava via ObjectOutputStream.writeObject(...) on:
    //   1. new ImmutableMapEntry<>("k1", "v1")
    //   2. new NonTerminalImmutableMapEntry<>("k2", "v2", e1)
    //   3. new NonTerminalImmutableBiMapEntry<>("k3", "v3", e1, e2)
    String immutableMapEntryBase64 =
        "rO0ABXNyACtjb20uZ29vZ2xlLmNvbW1vbi5jb2xsZWN0LkltbXV0YWJsZU1hcEVudHJ5XzgqhW2Np9MCAAB4cgAq"
            + "amF2YS51dGlsLkFic3RyYWN0TWFwJFNpbXBsZUltbXV0YWJsZUVudHJ5YxBwiTLmX4ECAAJMAANrZXl0ABJM"
            + "amF2YS9sYW5nL09iamVjdDtMAAV2YWx1ZXEAfgACeHB0AAJrMXQAAnYx";
    String nonTerminalMapEntryBase64 =
        "rO0ABXNyAEhjb20uZ29vZ2xlLmNvbW1vbi5jb2xsZWN0LkltbXV0YWJsZU1hcEVudHJ5JE5vblRlcm1pbmFsSW1t"
            + "dXRhYmxlTWFwRW50cnlBD+crpGzS/AIAAHhyACtjb20uZ29vZ2xlLmNvbW1vbi5jb2xsZWN0LkltbXV0YWJs"
            + "ZU1hcEVudHJ5XzgqhW2Np9MCAAB4cgAqamF2YS51dGlsLkFic3RyYWN0TWFwJFNpbXBsZUltbXV0YWJsZUVu"
            + "dHJ5YxBwiTLmX4ECAAJMAANrZXl0ABJMamF2YS9sYW5nL09iamVjdDtMAAV2YWx1ZXEAfgADeHB0AAJrMnQA"
            + "AnYy";
    String nonTerminalBiMapEntryBase64 =
        "rO0ABXNyAEpjb20uZ29vZ2xlLmNvbW1vbi5jb2xsZWN0LkltbXV0YWJsZU1hcEVudHJ5JE5vblRlcm1pbmFsSW1t"
            + "dXRhYmxlQmlNYXBFbnRyeavWbCskcnXuAgAAeHIASGNvbS5nb29nbGUuY29tbW9uLmNvbGxlY3QuSW1tdXRh"
            + "YmxlTWFwRW50cnkkTm9uVGVybWluYWxJbW11dGFibGVNYXBFbnRyeUEP5yukbNL8AgAAeHIAK2NvbS5nb29n"
            + "bGUuY29tbW9uLmNvbGxlY3QuSW1tdXRhYmxlTWFwRW50cnlfOCqFbY2n0wIAAHhyACpqYXZhLnV0aWwuQWJz"
            + "dHJhY3RNYXAkU2ltcGxlSW1tdXRhYmxlRW50cnljEHCJMuZfgQIAAkwAA2tleXQAEkxqYXZhL2xhbmcvT2Jq"
            + "ZWN0O0wABXZhbHVlcQB+AAR4cHQAAmszdAACdjM=";

    Object e1 = deserializeBase64(immutableMapEntryBase64);
    assertThat(e1).isInstanceOf(ImmutableMapEntry.class);
    assertThat(e1).isEqualTo(mapEntry("k1", "v1"));

    Object e2 = deserializeBase64(nonTerminalMapEntryBase64);
    assertThat(e2.getClass()).isEqualTo(SimpleImmutableEntry.class);
    assertThat(e2).isEqualTo(mapEntry("k2", "v2"));

    Object e3 = deserializeBase64(nonTerminalBiMapEntryBase64);
    assertThat(e3.getClass()).isEqualTo(SimpleImmutableEntry.class);
    assertThat(e3).isEqualTo(mapEntry("k3", "v3"));

    // Verify RegularImmutableMap.makeImmutable reuses ImmutableMapEntry instances directly and
    // copies mutable entries into fresh ImmutableMapEntry instances.
    ImmutableMapEntry<String, Integer> existing = new ImmutableMapEntry<>("a", 1);
    assertThat(RegularImmutableMap.makeImmutable(existing)).isSameInstanceAs(existing);
    Entry<String, Integer> mutable = new SimpleEntry<>("b", 2);
    ImmutableMapEntry<String, Integer> copied = RegularImmutableMap.makeImmutable(mutable);
    assertThat(copied).isEqualTo(mapEntry("b", 2));
    assertThat(copied).isNotSameInstanceAs(mutable);
  }

  @J2ktIncompatible
  @GwtIncompatible // ObjectInputStream
  private static Object deserializeBase64(String base64) throws Exception {
    byte[] bytes = Base64.getDecoder().decode(base64);
    try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
      return ois.readObject();
    }
  }
}
