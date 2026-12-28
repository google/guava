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
import com.google.common.primitives.Ints;
import com.google.common.testing.CollectorTester;
import com.google.common.testing.EqualsTester;
import com.google.common.testing.NullPointerTester;
import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.AbstractCollection;
import java.util.AbstractMap;
import java.util.AbstractMap.SimpleEntry;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.ArrayList;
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
    @Nullable Object[] builderArray = builder.alternatingKeysAndValues;
    for (int i = 0; i < 10; i++) {
      builder.put(i, i);
    }
    @Nullable Object[] builderArrayAfterPuts = builder.alternatingKeysAndValues;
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
      assertThrows(IllegalArgumentException.class, builder::buildOrThrow);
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
    assertThat(ImmutableMap.copyOf(map)).isInstanceOf(ImmutableEnumMap.class);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testViewSerialization() {
    Map<String, Integer> map = ImmutableMap.of("one", 1, "two", 2, "three", 3);
    LenientSerializableTester.reserializeAndAssertLenient(map.entrySet());
    LenientSerializableTester.reserializeAndAssertLenient(map.keySet());

    Collection<Integer> reserializedValues = reserialize(map.values());
    assertEquals(new ArrayList<>(map.values()), new ArrayList<>(reserializedValues));
    assertThat(reserializedValues).isInstanceOf(ImmutableCollection.class);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testKeySetIsSerializable_regularImmutableMap() {
    class NonSerializableClass {}

    Map<String, NonSerializableClass> map =
        ImmutableMap.ofEntries(
            ImmutableMap.entryOf("one", new NonSerializableClass()),
            ImmutableMap.entryOf("two", new NonSerializableClass()));
    assertThat(map).isInstanceOf(RegularImmutableMap.class);
    Set<String> set = map.keySet();

    LenientSerializableTester.reserializeAndAssertLenient(set);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testKeySetIsSerializable_jdkBackedImmutableMap() {
    class NonSerializableClass {}

    ImmutableMap<String, NonSerializableClass> map =
        JdkBackedImmutableMap.createFromAlternating(
            1, new Object[] {"one", new NonSerializableClass()}, /* throwIfDuplicateKeys= */ true);
    Set<String> set = map.keySet();

    LenientSerializableTester.reserializeAndAssertLenient(set);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testValuesCollectionIsSerializable_regularImmutableMap() {
    class NonSerializableClass {}

    Map<NonSerializableClass, String> map =
        ImmutableMap.ofEntries(
            ImmutableMap.entryOf(new NonSerializableClass(), "value1"),
            ImmutableMap.entryOf(new NonSerializableClass(), "value2"));
    assertThat(map).isInstanceOf(RegularImmutableMap.class);
    Collection<String> collection = map.values();

    LenientSerializableTester.reserializeAndAssertElementsEqual(collection);
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testValuesCollectionIsSerializable_jdkBackedImmutableMap() {
    class NonSerializableClass {}

    ImmutableMap<NonSerializableClass, String> map =
        JdkBackedImmutableMap.createFromAlternating(
            1,
            new Object[] {new NonSerializableClass(), "value"},
            /* throwIfDuplicateKeys= */ true);
    Collection<String> collection = map.values();

    LenientSerializableTester.reserializeAndAssertElementsEqual(collection);
  }

  @GwtIncompatible // JdkBackedImmutableMap
  public void testJdkBackedCreateFromAlternating_duplicateKeepingLastPreservesFirstKeyAndOrder() {
    FixedHashEqualKey firstA = new FixedHashEqualKey(2, "a1");
    FixedHashEqualKey secondA = new FixedHashEqualKey(2, "a2");
    FixedHashEqualKey keyB = new FixedHashEqualKey(1, "b");
    FixedHashEqualKey keyC = new FixedHashEqualKey(3, "c");
    ImmutableMap<FixedHashEqualKey, String> map =
        JdkBackedImmutableMap.createFromAlternating(
            4,
            new @Nullable Object[] {firstA, "v1", keyB, "v2", secondA, "v3", keyC, "v4"},
            /* throwIfDuplicateKeys= */ false);
    assertThat(map).containsExactly(firstA, "v3", keyB, "v2", keyC, "v4").inOrder();
    assertThat(map.keySet().iterator().next()).isSameInstanceAs(firstA);
  }

  @GwtIncompatible // JdkBackedImmutableMap
  public void testJdkBackedCreateFromAlternating_allDuplicateKeysCollapsesToSingleEntry() {
    FixedHashEqualKey firstA = new FixedHashEqualKey(2, "a1");
    FixedHashEqualKey secondA = new FixedHashEqualKey(2, "a2");
    ImmutableMap<FixedHashEqualKey, String> map =
        JdkBackedImmutableMap.createFromAlternating(
            2,
            new @Nullable Object[] {firstA, "v1", secondA, "v2"},
            /* throwIfDuplicateKeys= */ false);
    assertThat(map).containsExactly(firstA, "v2");
    assertThat(map.keySet().iterator().next()).isSameInstanceAs(firstA);
  }

  @GwtIncompatible // JdkBackedImmutableMap
  public void testJdkBackedCreateFromAlternating_duplicateKeepingLastUpdatesEqualValueInstance() {
    FixedHashEqualKey firstValue = new FixedHashEqualKey(1, "v1");
    FixedHashEqualKey secondValue = new FixedHashEqualKey(1, "v2");
    ImmutableMap<String, FixedHashEqualKey> map =
        JdkBackedImmutableMap.createFromAlternating(
            2,
            new @Nullable Object[] {"dup", firstValue, "dup", secondValue},
            /* throwIfDuplicateKeys= */ false);
    assertThat(map.get("dup")).isSameInstanceAs(secondValue);
    assertThat(map.entrySet().iterator().next().getValue()).isSameInstanceAs(secondValue);
  }

  @GwtIncompatible // JdkBackedImmutableMap
  public void testJdkBackedCreateFromAlternating_duplicateThrowsConflictException() {
    IllegalArgumentException thrown =
        assertThrows(
            IllegalArgumentException.class,
            () ->
                JdkBackedImmutableMap.createFromAlternating(
                    2,
                    new @Nullable Object[] {"dup", "v1", "dup", "v2"},
                    /* throwIfDuplicateKeys= */ true));
    assertThat(thrown)
        .hasMessageThat()
        .isEqualTo("Multiple entries with same key: dup=v2 and dup=v1");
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

    ImmutableMap<Integer, Integer> map = ImmutableMap.ofEntries(entries);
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
  public void ignore_testSerializationNoDuplication_jdkBackedImmutableMap() throws Exception {
    // Tests that serializing a map, its keySet, and values only writes
    // the underlying data once.

    Object[] alternatingKeysAndValues = new Object[2000];
    for (int i = 0; i < 1000; i++) {
      alternatingKeysAndValues[2 * i] = i;
      alternatingKeysAndValues[2 * i + 1] = i;
    }

    ImmutableMap<Integer, Integer> map =
        JdkBackedImmutableMap.createFromAlternating(
            1000, alternatingKeysAndValues, /* throwIfDuplicateKeys= */ true);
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

  @GwtIncompatible // orderEntriesByValue + buildKeepingLast
  public void testBuilder_orderEntriesByValue_buildOrThrowThenAddAndBuildKeepingLast() {
    Builder<String, Integer> builder =
        new Builder<String, Integer>(20).orderEntriesByValue(Ordering.natural());
    for (int i = 0; i < 20; i++) {
      builder.put("k" + i, 20 - i);
    }
    ImmutableMap<String, Integer> firstSorted = builder.buildOrThrow();
    builder.put("k20", 0);
    ImmutableMap<String, Integer> secondSorted = builder.buildKeepingLast();
    assertThat(firstSorted).hasSize(20);
    assertThat(firstSorted.keySet().asList().get(0)).isEqualTo("k19");
    assertThat(secondSorted).hasSize(21);
    assertThat(secondSorted.keySet().asList().get(0)).isEqualTo("k20");
  }

  @GwtIncompatible // orderEntriesByValue + buildKeepingLast
  public void testBuilder_orderEntriesByValue_setAfterBuildKeepingLastWithDuplicates() {
    Builder<String, Integer> dupBuilder =
        new Builder<String, Integer>(3).put("b", 2).put("a", 3).put("a", 1);
    ImmutableMap<String, Integer> priorKept = dupBuilder.buildKeepingLast();
    assertMapEquals(priorKept, "b", 2, "a", 1);
    ImmutableMap<String, Integer> valueSortedKept =
        dupBuilder.orderEntriesByValue(Ordering.natural()).buildKeepingLast();
    assertMapEquals(valueSortedKept, "a", 1, "b", 2);
    assertThrows(IllegalArgumentException.class, dupBuilder::buildOrThrow);
    assertMapEquals(priorKept, "b", 2, "a", 1);
  }

  public void testBuilder_orderEntriesByValue_afterSharingArray() {
    Builder<String, Integer> builder = new Builder<String, Integer>(2).put("b", 2).put("a", 1);
    ImmutableMap<String, Integer> first = builder.buildOrThrow();
    ImmutableMap<String, Integer> sorted =
        builder.orderEntriesByValue(Ordering.natural()).buildOrThrow();
    assertMapEquals(first, "b", 2, "a", 1);
    assertMapEquals(sorted, "a", 1, "b", 2);
  }

  @GwtIncompatible // orderEntriesByValue + buildKeepingLast
  public void testBuilder_orderEntriesByValue_buildKeepingLastDedupToSingleKey() {
    Builder<String, Integer> builder =
        new Builder<String, Integer>(2)
            .put("a", 2)
            .put("a", 1)
            .orderEntriesByValue(Ordering.natural());
    ImmutableMap<String, Integer> single = builder.buildKeepingLast();
    assertThat(single).isInstanceOf(SingletonImmutableBiMap.class);
    assertMapEquals(single, "a", 1);
    assertThrows(IllegalArgumentException.class, builder::buildOrThrow);
  }

  private static final ImmutableList<Integer> BIT_SHIFT_WRAPAROUND_BAD_INDICES =
      ImmutableList.of(-1, 2, Integer.MIN_VALUE, Integer.MIN_VALUE + 1, 1 << 30, (1 << 30) + 1);

  /**
   * Verifies that {@code entrySet().asList().get(index)} rejects indices whose {@code 2 * index}
   * multiplication would wrap into valid flat-array bounds.
   */
  public void testEntrySetAsList_outOfBoundsBitShiftWraparound() {
    ImmutableList<Entry<String, Integer>> entries =
        ImmutableMap.of("a", 1, "b", 2).entrySet().asList();
    for (int badIndex : BIT_SHIFT_WRAPAROUND_BAD_INDICES) {
      assertThrows(IndexOutOfBoundsException.class, () -> entries.get(badIndex));
    }
  }

  /**
   * Verifies that {@code keySet().asList().get(index)} rejects indices whose {@code 2 * index}
   * multiplication would wrap into valid flat-array bounds.
   */
  public void testKeySetAsList_outOfBoundsBitShiftWraparound() {
    ImmutableList<String> keys = ImmutableMap.of("a", 1, "b", 2).keySet().asList();
    for (int badIndex : BIT_SHIFT_WRAPAROUND_BAD_INDICES) {
      assertThrows(IndexOutOfBoundsException.class, () -> keys.get(badIndex));
    }
  }

  /**
   * Verifies that {@code values().asList().get(index)} rejects indices whose {@code 2 * index}
   * multiplication would wrap into valid flat-array bounds.
   */
  public void testValuesAsList_outOfBoundsBitShiftWraparound() {
    ImmutableList<Integer> values = ImmutableMap.of("a", 1, "b", 2).values().asList();
    for (int badIndex : BIT_SHIFT_WRAPAROUND_BAD_INDICES) {
      assertThrows(IndexOutOfBoundsException.class, () -> values.get(badIndex));
    }
  }

  public void testEquals_regularImmutableMap_identicalValuesSkipEquals() {
    EqualsCountingValue value = new EqualsCountingValue();
    ImmutableMap<String, Object> first = ImmutableMap.of("a", value, "b", "bval");
    ImmutableMap<String, Object> second = ImmutableMap.of("a", value, "b", "bval");
    assertThat(first.equals(second)).isTrue();
    assertThat(value.equalsCalls).isEqualTo(0);
  }

  /** A value that counts calls to its {@link #equals} method. */
  private static final class EqualsCountingValue {
    int equalsCalls;

    @Override
    public boolean equals(@Nullable Object object) {
      equalsCalls++;
      return this == object;
    }

    @Override
    public int hashCode() {
      return 0;
    }
  }

  public void testCopyOfNonCollectionIterable_empty() {
    Iterable<Entry<String, Integer>> empty = Collections::emptyIterator;
    assertThat(ImmutableMap.copyOf(empty)).isSameInstanceAs(ImmutableMap.of());
  }

  public void testCopyOfNonCollectionIterable_singleton() {
    Iterable<Entry<String, Integer>> single =
        () -> Collections.singletonList(mapEntry("one", 1)).iterator();
    assertMapEquals(ImmutableMap.copyOf(single), "one", 1);
  }

  public void testCopyOfNonCollectionIterable_multiple() {
    Iterable<Entry<String, Integer>> two =
        () -> asList(mapEntry("one", 1), mapEntry("two", 2)).iterator();
    assertMapEquals(ImmutableMap.copyOf(two), "one", 1, "two", 2);
  }

  @J2ktIncompatible // null keys/values/entries in @NullMarked
  @SuppressWarnings("nullness")
  public void testCopyOfNonCollectionIterable_singleNullEntryThrows() {
    Iterable<Entry<String, Integer>> nullEntry =
        () -> Collections.<Entry<String, Integer>>singletonList(null).iterator();
    assertThrows(NullPointerException.class, () -> ImmutableMap.copyOf(nullEntry));
  }

  @J2ktIncompatible // null keys/values/entries in @NullMarked
  @SuppressWarnings("nullness")
  public void testCopyOfNonCollectionIterable_singleNullKeyThrows() {
    Iterable<Entry<String, Integer>> nullKey =
        () -> Collections.singletonList(mapEntry((String) null, 1)).iterator();
    assertThrows(NullPointerException.class, () -> ImmutableMap.copyOf(nullKey));
  }

  @J2ktIncompatible // null keys/values/entries in @NullMarked
  @SuppressWarnings("nullness")
  public void testCopyOfNonCollectionIterable_singleNullValueThrows() {
    Iterable<Entry<String, Integer>> nullValue =
        () -> Collections.singletonList(mapEntry("one", (Integer) null)).iterator();
    assertThrows(NullPointerException.class, () -> ImmutableMap.copyOf(nullValue));
  }

  @J2ktIncompatible // null keys/values/entries in @NullMarked
  @SuppressWarnings("nullness")
  public void testCopyOfNonCollectionIterable_multiNullFirstKeyThrows() {
    Iterable<Entry<String, Integer>> multiNullFirstKey =
        () -> asList(mapEntry((String) null, 1), mapEntry("two", 2)).iterator();
    assertThrows(NullPointerException.class, () -> ImmutableMap.copyOf(multiNullFirstKey));
  }

  @J2ktIncompatible // null keys/values/entries in @NullMarked
  @SuppressWarnings("nullness")
  public void testCopyOfNonCollectionIterable_multiNullLaterEntryThrows() {
    Iterable<Entry<String, Integer>> multiNullLaterEntry =
        () -> asList(mapEntry("one", 1), (Entry<String, Integer>) null).iterator();
    assertThrows(NullPointerException.class, () -> ImmutableMap.copyOf(multiNullLaterEntry));
  }

  @J2ktIncompatible // null keys/values/entries in @NullMarked
  @SuppressWarnings("nullness")
  public void testCopyOfNonCollectionIterable_multiNullLaterValueThrows() {
    Iterable<Entry<String, Integer>> multiNullLaterValue =
        () -> asList(mapEntry("one", 1), mapEntry("two", (Integer) null)).iterator();
    assertThrows(NullPointerException.class, () -> ImmutableMap.copyOf(multiNullLaterValue));
  }

  @GwtIncompatible
  public void testRegularImmutableMap_tier1ByteBoundaries() {
    for (int n : new int[] {0, 1, 2, 6, 7, 8, 16, 17, 32, 33, 64, 65, 128, 129, 254, 255}) {
      verifyRegularMapAtSize(n);
    }
  }

  @GwtIncompatible
  public void testRegularImmutableMap_tier2Swar16Boundaries() {
    for (int n : new int[] {256, 257, 1024, 65_535, 65_536}) {
      verifyRegularMapAtSize(n);
    }
  }

  @GwtIncompatible
  public void testRegularImmutableMap_tier3Swar24Boundaries() {
    for (int n : new int[] {65_537, 104_857, 104_858}) {
      verifyRegularMapAtSize(n);
    }
  }

  @GwtIncompatible
  private static void verifyRegularMapAtSize(int n) {
    ImmutableMap.Builder<Integer, Integer> builder = ImmutableMap.builderWithExpectedSize(n);
    for (int i = 0; i < n; i++) {
      builder.put(i, i * 3 + 1);
    }
    ImmutableMap<Integer, Integer> map = builder.buildOrThrow();
    if (n != 1) {
      assertThat(map).isInstanceOf(RegularImmutableMap.class);
    }
    assertThat(map).hasSize(n);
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

  @GwtIncompatible
  public void testBuildKeepingLast_shrinksWithinByteTable() {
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
  }

  @GwtIncompatible
  public void testBuildKeepingLast_shrinksByteTableWithHighIndexDuplicates() {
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
  }

  @GwtIncompatible
  public void testBuildKeepingLast_compactsSwar16ToMaxByteTable() {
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
  }

  @GwtIncompatible
  public void testBuildKeepingLast_compactsSwar16ToSmallByteTable() {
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
  }

  @GwtIncompatible
  public void testBuildKeepingLast_compactsSwar24ToSwar16() {
    // 66,000 entries with 65,000 unique keys: starts in SWAR-24 (> 65,536), compacts into SWAR-16.
    ImmutableMap.Builder<Integer, Integer> swar24To16 =
        ImmutableMap.builderWithExpectedSize(66_000);
    for (int i = 0; i < 65_000; i++) {
      swar24To16.put(i, i);
    }
    for (int i = 0; i < 1_000; i++) {
      swar24To16.put(i, -i - 1);
    }
    ImmutableMap<Integer, Integer> swar24ToSwar16Map = swar24To16.buildKeepingLast();
    assertThat(swar24ToSwar16Map).hasSize(65_000);
    assertThat(swar24ToSwar16Map.get(0)).isEqualTo(-1);
    assertThat(swar24ToSwar16Map.get(999)).isEqualTo(-1000);
    assertThat(swar24ToSwar16Map.get(1000)).isEqualTo(1000);
    assertThat(swar24ToSwar16Map.get(64_999)).isEqualTo(64_999);
    assertThrows(IllegalArgumentException.class, swar24To16::buildOrThrow);
  }

  @GwtIncompatible
  private static int[] findHashesForLinearSlots(int tableSize) {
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
    return hashForSlot;
  }

  @GwtIncompatible
  public void testHashFloodingTier1_contiguousAscendingRun() {
    int[] hashForSlot = findHashesForLinearSlots(512);
    ImmutableMap.Builder<Object, Integer> builder = ImmutableMap.builder();
    Object[] keys = new Object[255];
    for (int i = 0; i < 255; i++) {
      keys[i] = fixedHashObject(hashForSlot[i]);
      builder.put(keys[i], i);
    }
    ImmutableMap<Object, Integer> map = builder.buildOrThrow();
    assertThat(map).isInstanceOf(JdkBackedImmutableMap.class);
    assertThat(map).hasSize(255);
    for (int i = 0; i < 255; i++) {
      assertThat(map.get(keys[i])).isEqualTo(i);
    }
  }

  @GwtIncompatible
  public void testHashFloodingTier1_wrapAroundAscendingRun() {
    int[] hashForSlot = findHashesForLinearSlots(512);
    // 24 slots at [488..511] + 23 slots at [0..22] = 47 > maxRunLength(512) (46), with
    // neither half exceeding 46 so only the circular wrap-around check triggers.
    ImmutableMap.Builder<Object, Integer> wrapBuilder = ImmutableMap.builder();
    List<Object> wrapKeys = new ArrayList<>();
    for (int slot = 488; slot < 512; slot++) {
      Object k = fixedHashObject(hashForSlot[slot]);
      wrapKeys.add(k);
      wrapBuilder.put(k, wrapKeys.size());
    }
    for (int slot = 0; slot < 23; slot++) {
      Object k = fixedHashObject(hashForSlot[slot]);
      wrapKeys.add(k);
      wrapBuilder.put(k, wrapKeys.size());
    }
    // Add spaced filler keys so n >= 129 (tableSize == 512) without creating any other long run.
    for (int slot = 26; slot < 486 && wrapKeys.size() < 130; slot += 4) {
      Object k = fixedHashObject(hashForSlot[slot]);
      wrapKeys.add(k);
      wrapBuilder.put(k, wrapKeys.size());
    }
    ImmutableMap<Object, Integer> wrapMap = wrapBuilder.buildOrThrow();
    assertThat(wrapMap).isInstanceOf(JdkBackedImmutableMap.class);
    assertThat(wrapMap).hasSize(wrapKeys.size());
    for (int i = 0; i < wrapKeys.size(); i++) {
      assertThat(wrapMap.get(wrapKeys.get(i))).isEqualTo(i + 1);
    }
  }

  @GwtIncompatible
  public void testHashFloodingTier1_atMaxLinearProbesStaysRegular() {
    // tableSize = 64 (17 <= n <= 32), maxProbes(64) = 21: 21 identical-hash keys stay
    // RegularImmutableMap.
    ImmutableMap.Builder<Object, Integer> builder = ImmutableMap.builderWithExpectedSize(25);
    for (int i = 0; i < 21; i++) {
      builder.put(fixedHashObject(0x12345678), i);
    }
    for (int i = 0; i < 4; i++) {
      builder.put("pad-" + i, 100 + i);
    }
    ImmutableMap<Object, Integer> regular = builder.buildOrThrow();
    assertThat(regular).isInstanceOf(RegularImmutableMap.class);
    assertThat(regular).hasSize(25);
  }

  @GwtIncompatible
  public void testHashFloodingTier1_exceedingMaxLinearProbesFallsBackToJdk() {
    // tableSize = 64 (17 <= n <= 32), maxProbes(64) = 21: 22 identical-hash keys fall back
    // to JdkBackedImmutableMap.
    ImmutableMap.Builder<Object, Integer> builder = ImmutableMap.builderWithExpectedSize(26);
    for (int i = 0; i < 22; i++) {
      builder.put(fixedHashObject(0x12345678), i);
    }
    for (int i = 0; i < 4; i++) {
      builder.put("pad-" + i, 100 + i);
    }
    ImmutableMap<Object, Integer> flooded = builder.buildOrThrow();
    assertThat(flooded).isInstanceOf(JdkBackedImmutableMap.class);
    assertThat(flooded).hasSize(26);
  }

  private static final class CaseInsensitiveKey {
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

  @GwtIncompatible
  public void testDuplicateKeyException_tier1PreservesDistinctToString() {
    ImmutableMap.Builder<Object, Integer> linearBuilder =
        ImmutableMap.<Object, Integer>builder()
            // 3 entries so buildOrThrow exercises the n >= 3 Tier-1 byte[] path rather than
            // create2().
            .put("filler", 0)
            .put(new CaseInsensitiveKey("Foo"), 1)
            .put(new CaseInsensitiveKey("foo"), 2);
    IllegalArgumentException linearEx =
        assertThrows(IllegalArgumentException.class, linearBuilder::buildOrThrow);
    assertThat(linearEx).hasMessageThat().contains("foo=2");
    assertThat(linearEx).hasMessageThat().contains("Foo=1");
  }

  @GwtIncompatible
  public void testDuplicateKeyException_tier2SwarPreservesDistinctToString() {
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

  @GwtIncompatible
  private static Object[] createTier2LinearChainKeys(int n, boolean completeChain) {
    int numGroups = SwarTables.chooseNumGroups(n);
    int maxProbes = SwarTables.maxGroupProbes(numGroups);
    int[] chainGroups = new int[maxProbes];
    boolean[] inChain = new boolean[numGroups];
    int startGroup = numGroups - 5;
    for (int step = 0; step < maxProbes; step++) {
      int cur = (startGroup + step) % numGroups;
      chainGroups[step] = cur;
      inChain[cur] = true;
    }
    int[][] hashesByGroup = new int[numGroups][8];
    int[] counts = new int[numGroups];
    boolean[][] usedLow7 = new boolean[numGroups][128];
    int filledGroups = 0;
    for (int h = 0; filledGroups < numGroups; h++) {
      int smeared = Hashing.smear(h);
      int g = SwarTables.fastRange(smeared, numGroups);
      int low7 = smeared & 0x7F;
      if (counts[g] < 8 && !usedLow7[g][low7]) {
        usedLow7[g][low7] = true;
        hashesByGroup[g][counts[g]++] = h;
        if (counts[g] == 8) {
          filledGroups++;
        }
      }
    }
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
        fillerGroup = (fillerGroup + 1) % numGroups;
      }
      keys[idx++] = fixedHashObject(hashesByGroup[fillerGroup][fillerLane]);
      fillerGroup = (fillerGroup + 1) % numGroups;
      if (fillerGroup == 0) {
        fillerLane++;
      }
    }
    return keys;
  }

  @GwtIncompatible
  public void testHashFloodingTier2Swar_belowMaxFullGroupChainStaysRegular() {
    int n = 300;
    Object[] belowLimitKeys = createTier2LinearChainKeys(n, /* completeChain= */ false);
    ImmutableMap.Builder<Object, Integer> builder = ImmutableMap.builderWithExpectedSize(n);
    for (int i = 0; i < n; i++) {
      builder.put(belowLimitKeys[i], i);
    }
    ImmutableMap<Object, Integer> map = builder.buildOrThrow();
    assertThat(map).isInstanceOf(RegularImmutableMap.class);
    assertThat(map).hasSize(n);
  }

  @GwtIncompatible
  public void testHashFloodingTier2Swar_fullGroupChainBuildOrThrowFallsBackToJdk() {
    int n = 300;
    Object[] keys = createTier2LinearChainKeys(n, /* completeChain= */ true);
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
  }

  @GwtIncompatible
  public void testHashFloodingTier2Swar_fullGroupChainBuildKeepingLastFallsBackToJdk() {
    int n = 300;
    Object[] keys = createTier2LinearChainKeys(n, /* completeChain= */ true);
    // Duplicate key does not shrink numGroups (!needsRehash), so hasLongFullGroupChain runs on the
    // retained table and falls back to JDK.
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

  @GwtIncompatible // SingletonImmutableBiMap
  public void testRegularImmutableMapCreate_sizeOneUsesSingletonImmutableBiMap() {
    ImmutableMap<String, Integer> direct =
        RegularImmutableMap.create(
            1, new @Nullable Object[] {"only", 42}, /* throwIfDuplicateKeys= */ true);
    assertThat(direct).isInstanceOf(SingletonImmutableBiMap.class);
    assertThat(direct).containsExactly("only", 42);
    assertThat(direct.get("only")).isEqualTo(42);
    assertThat(direct.get("missing")).isNull();
    assertThat(direct.get(null)).isNull();
    assertThat(direct.hashCode()).isEqualTo("only".hashCode() ^ Integer.hashCode(42));
    assertThat(direct.entrySet()).containsExactly(mapEntry("only", 42));
    assertThat(direct.keySet()).containsExactly("only");
    assertThat(direct.values()).containsExactly(42);
  }

  @GwtIncompatible // SingletonImmutableBiMap
  public void testBuildKeepingLast_tier1DedupToSingleKeyUsesSingletonImmutableBiMap() {
    ImmutableMap.Builder<String, Integer> builder =
        ImmutableMap.<String, Integer>builder().put("only", 1).put("only", 2).put("only", 3);
    ImmutableMap<String, Integer> deduped = builder.buildKeepingLast();
    assertThat(deduped).isInstanceOf(SingletonImmutableBiMap.class);
    assertThat(deduped).containsExactly("only", 3);
    assertThat(deduped.get("only")).isEqualTo(3);
    assertThat(deduped.get("missing")).isNull();
    assertThrows(IllegalArgumentException.class, builder::buildOrThrow);
  }

  public void testBuildKeepingLast_swarDedupToSingleKey() {
    Builder<String, Integer> swarDup = ImmutableMap.builderWithExpectedSize(300);
    for (int i = 0; i < 300; i++) {
      swarDup.put("k", i);
    }
    assertMapEquals(swarDup.buildKeepingLast(), "k", 299);
    assertThrows(IllegalArgumentException.class, swarDup::buildOrThrow);
  }

  @GwtIncompatible
  public void testCheckMaxEntryCount_acceptsValidCounts() {
    ImmutableMap.checkMaxEntryCount(0);
    ImmutableMap.checkMaxEntryCount(1);
    ImmutableMap.checkMaxEntryCount(ImmutableMap.MAX_ENTRIES);
  }

  @GwtIncompatible
  public void testCheckMaxEntryCount_rejectsNegativeCounts() {
    assertThrows(IllegalArgumentException.class, () -> ImmutableMap.checkMaxEntryCount(-1));
    assertThrows(
        IllegalArgumentException.class, () -> ImmutableMap.checkMaxEntryCount(Integer.MIN_VALUE));
  }

  @GwtIncompatible
  public void testCheckMaxEntryCount_rejectsCountsAboveMaxEntries() {
    assertThrows(
        IllegalArgumentException.class,
        () -> ImmutableMap.checkMaxEntryCount(ImmutableMap.MAX_ENTRIES + 1));
    assertThrows(
        IllegalArgumentException.class, () -> ImmutableMap.checkMaxEntryCount(Integer.MAX_VALUE));
  }

  @GwtIncompatible
  private static Object[] createNonCollidingFillersForHash(
      int collidingHash, int numGroups, int count) {
    int collidingGroup = SwarTables.fastRange(Hashing.smear(collidingHash), numGroups);
    int collidingH2 = SwarTables.h2(Hashing.smear(collidingHash));
    Object[] fillers = new Object[count];
    int candidate = 1;
    for (int i = 0; i < count; i++) {
      while (SwarTables.h2(Hashing.smear(candidate)) == collidingH2
          || SwarTables.fastRange(Hashing.smear(candidate), numGroups) == collidingGroup) {
        candidate++;
      }
      fillers[i] = fixedHashObject(candidate++);
    }
    return fillers;
  }

  @GwtIncompatible
  public void testHashFloodingTier2Swar_atTagMatchCapStaysRegular() {
    int collidingHash = 0x12345678;
    int numGroups = SwarTables.chooseNumGroups(263);
    Object[] fillers = createNonCollidingFillersForHash(collidingHash, numGroups, 250);
    Object[] colliding = new Object[SwarTables.MAX_TAG_MATCHES];
    for (int i = 0; i < colliding.length; i++) {
      colliding[i] = fixedHashObject(collidingHash);
    }

    // 12 distinct colliding keys + duplicate of the 12th stays RegularImmutableMap.
    ImmutableMap.Builder<Object, Integer> builder = ImmutableMap.builder();
    for (int i = 0; i < colliding.length; i++) {
      builder.put(colliding[i], i);
    }
    builder.put(colliding[colliding.length - 1], 999);
    for (int i = 0; i < fillers.length; i++) {
      builder.put(fillers[i], 1000 + i);
    }
    ImmutableMap<Object, Integer> atBoundary = builder.buildKeepingLast();
    assertThat(atBoundary).isInstanceOf(RegularImmutableMap.class);
    assertThat(atBoundary).hasSize(colliding.length + fillers.length);
    assertThat(atBoundary.get(colliding[colliding.length - 1])).isEqualTo(999);
    assertThat(atBoundary.get(colliding[0])).isEqualTo(0);
    assertThrows(IllegalArgumentException.class, builder::buildOrThrow);
  }

  @GwtIncompatible
  public void testHashFloodingTier2Swar_exceedingTagMatchCapFallsBackToJdk() {
    int collidingHash = 0x12345678;
    int numGroups = SwarTables.chooseNumGroups(263);
    Object[] fillers = createNonCollidingFillersForHash(collidingHash, numGroups, 250);
    Object[] colliding = new Object[SwarTables.MAX_TAG_MATCHES + 1];
    for (int i = 0; i < colliding.length; i++) {
      colliding[i] = fixedHashObject(collidingHash);
    }

    // Adding a 13th distinct identical-hash key exceeds MAX_TAG_MATCHES and falls back to JDK.
    ImmutableMap.Builder<Object, Integer> builder = ImmutableMap.builder();
    for (int i = 0; i < colliding.length; i++) {
      builder.put(colliding[i], i);
    }
    for (int i = 0; i < fillers.length; i++) {
      builder.put(fillers[i], 1000 + i);
    }
    ImmutableMap<Object, Integer> overBoundary = builder.buildOrThrow();
    assertThat(overBoundary).isInstanceOf(JdkBackedImmutableMap.class);
    assertThat(overBoundary).hasSize(colliding.length + fillers.length);
    for (int i = 0; i < colliding.length; i++) {
      assertThat(overBoundary.get(colliding[i])).isEqualTo(i);
    }
  }

  @GwtIncompatible // super-web ImmutableMap.Builder.orderEntriesByValue()
  public void testBuilderReuse_orderEntriesByValue_buildOrThrow() {
    ImmutableMap.Builder<String, Integer> builder =
        ImmutableMap.<String, Integer>builderWithExpectedSize(2)
            .orderEntriesByValue(Ordering.natural());
    builder.put("b", 2);
    builder.put("a", 1);
    ImmutableMap<String, Integer> first = builder.buildOrThrow();
    assertThat(first).containsExactly("a", 1, "b", 2).inOrder();

    builder.put("c", 0);
    ImmutableMap<String, Integer> second = builder.buildOrThrow();
    assertThat(first).containsExactly("a", 1, "b", 2).inOrder();
    assertThat(first.get("a")).isEqualTo(1);
    assertThat(first.get("b")).isEqualTo(2);
    assertThat(second).containsExactly("c", 0, "a", 1, "b", 2).inOrder();
  }

  @GwtIncompatible // super-web ImmutableMap.Builder.orderEntriesByValue().buildKeepingLast()
  public void testBuilderReuse_orderEntriesByValue_buildKeepingLast() {
    ImmutableMap.Builder<String, Integer> keepLastBuilder =
        ImmutableMap.<String, Integer>builder().orderEntriesByValue(Ordering.natural());
    keepLastBuilder.put("b", 3);
    keepLastBuilder.put("a", 2);
    keepLastBuilder.put("b", 1);
    ImmutableMap<String, Integer> keepLastFirst = keepLastBuilder.buildKeepingLast();
    assertThat(keepLastFirst).containsExactly("b", 1, "a", 2).inOrder();

    keepLastBuilder.put("c", 0);
    ImmutableMap<String, Integer> keepLastSecond = keepLastBuilder.buildKeepingLast();
    assertThat(keepLastFirst).containsExactly("b", 1, "a", 2).inOrder();
    assertThat(keepLastSecond).containsExactly("c", 0, "b", 1, "a", 2).inOrder();
    assertThrows(IllegalArgumentException.class, keepLastBuilder::buildOrThrow);
  }

  @GwtIncompatible
  public void testBuilderWithExpectedSize_rejectsOverflow() {
    assertThrows(
        IllegalArgumentException.class,
        () -> ImmutableMap.builderWithExpectedSize(ImmutableMap.MAX_ENTRIES + 1));
    assertThrows(
        IllegalArgumentException.class,
        () -> ImmutableMap.builderWithExpectedSize(Integer.MAX_VALUE));
  }

  @GwtIncompatible
  public void testBuilderPutAll_rejectsHugeCollectionOverflow() {
    Collection<Entry<String, Integer>> hugeCollection =
        new AbstractCollection<Entry<String, Integer>>() {
          @Override
          public Iterator<Entry<String, Integer>> iterator() {
            return Collections.emptyIterator();
          }

          @Override
          public int size() {
            return Integer.MAX_VALUE;
          }
        };
    ImmutableMap.Builder<String, Integer> builder =
        ImmutableMap.<String, Integer>builder().put("a", 1);
    assertThrows(IllegalArgumentException.class, () -> builder.putAll(hugeCollection));
  }

  @GwtIncompatible // super-web ImmutableMap.copyOf(Collection) uses toArray(new Entry[size()])
  public void testCopyOfCollection_emptyDespiteReportedSize() {
    Collection<Entry<String, Integer>> emptyDespiteSize = sizedEntries(2, Collections.emptyList());
    assertThat(ImmutableMap.copyOf(emptyDespiteSize)).isSameInstanceAs(ImmutableMap.of());
  }

  @GwtIncompatible // super-web ImmutableMap.copyOf(Collection) uses toArray(new Entry[size()])
  public void testCopyOfCollection_singletonDespiteReportedSize() {
    Collection<Entry<String, Integer>> singletonDespiteSize =
        sizedEntries(2, Collections.singletonList(mapEntry("a", 1)));
    assertThat(ImmutableMap.copyOf(singletonDespiteSize)).containsExactly("a", 1);
  }

  @GwtIncompatible // super-web ImmutableMap.copyOf(Collection) uses toArray(new Entry[size()])
  public void testCopyOfCollection_concurrentGrowth() {
    Collection<Entry<String, Integer>> grown =
        sizedEntries(
            2, asList(mapEntry("a", 1), mapEntry("b", 2), mapEntry("c", 3), mapEntry("d", 4)));
    assertThat(ImmutableMap.copyOf(grown))
        .containsExactly("a", 1, "b", 2, "c", 3, "d", 4)
        .inOrder();
  }

  @GwtIncompatible // super-web ImmutableMap.copyOf(Collection) uses toArray(new Entry[size()])
  public void testCopyOfCollection_concurrentShrink() {
    Collection<Entry<String, Integer>> shrunk =
        sizedEntries(5, asList(mapEntry("a", 1), mapEntry("b", 2)));
    assertThat(ImmutableMap.copyOf(shrunk)).containsExactly("a", 1, "b", 2).inOrder();
  }

  @GwtIncompatible // super-web ImmutableMap.copyOf(Collection) uses toArray(new Entry[size()])
  public void testCopyOfCollection_negativeReportedSizeThrows() {
    Collection<Entry<String, Integer>> negativeSize = sizedEntries(-1, Collections.emptyList());
    assertThrows(IllegalArgumentException.class, () -> ImmutableMap.copyOf(negativeSize));
  }

  @GwtIncompatible
  private static <K, V> Collection<Entry<K, V>> sizedEntries(
      int reportedSize, List<Entry<K, V>> actual) {
    return new AbstractCollection<Entry<K, V>>() {
      @Override
      public Iterator<Entry<K, V>> iterator() {
        return actual.iterator();
      }

      @Override
      public int size() {
        return reportedSize;
      }
    };
  }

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

  @GwtIncompatible
  public void testFlatEquals_self() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("a", 1, "b", 2);
    assertThat(map).isInstanceOf(RegularImmutableMap.class);
    assertThat(map.equals(map)).isTrue();
  }

  @GwtIncompatible
  @SuppressWarnings("EqualsIncompatibleType") // intentionally verifying Map.equals returns false
  public void testFlatEquals_nullAndNonMap() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("a", 1, "b", 2);
    assertThat(map.equals(null)).isFalse();
    assertThat(map.equals("not a map")).isFalse();
  }

  @GwtIncompatible
  public void testFlatEquals_differentSize() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("a", 1, "b", 2);
    assertThat(map.equals(ImmutableMap.of("a", 1))).isFalse();
  }

  @GwtIncompatible
  public void testFlatEquals_equalImmutableBiMap() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("a", 1, "b", 2);
    assertThat(map.equals(ImmutableBiMap.of("a", 1, "b", 2))).isTrue();
  }

  @GwtIncompatible
  public void testFlatEquals_differentValue() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("a", 1, "b", 2);
    assertThat(map.equals(ImmutableMap.of("a", 1, "b", 3))).isFalse();
  }

  @GwtIncompatible
  public void testFlatEquals_equalJdkBackedImmutableMap() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("a", 1, "b", 2);
    assertThat(
            map.equals(
                ImmutableMap.<String, Integer>builder().put("a", 1).put("b", 2).buildJdkBacked()))
        .isTrue();
  }

  @GwtIncompatible
  public void testFlatEquals_nullValuedMap() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("a", 1, "b", 2);
    Map<String, @Nullable Integer> nullValued = new HashMap<>();
    nullValued.put("a", 1);
    nullValued.put("b", null);
    assertThat(map.equals(nullValued)).isFalse();
  }

  @GwtIncompatible
  public void testFlatEquals_emptyMap() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("a", 1, "b", 2);
    assertThat(ImmutableMap.of().equals(Collections.emptyMap())).isTrue();
    assertThat(ImmutableMap.of().equals(map)).isFalse();
  }

  @GwtIncompatible
  @SuppressWarnings("EqualsIncompatibleType") // intentionally verifying Map.equals returns false
  public void testFlatEquals_enumMap() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("a", 1, "b", 2);
    EnumMap<AnEnum, String> enumMap = new EnumMap<>(AnEnum.class);
    enumMap.put(AnEnum.A, "a");
    enumMap.put(AnEnum.B, "b");
    assertThat(map.equals(enumMap)).isFalse();
  }

  @GwtIncompatible
  public void testFlatEquals_mapWhoseGetThrowsNullPointerException() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("a", 1, "b", 2);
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

  @J2ktIncompatible // KT-58242: incompatible Comparable key types in TreeMap
  @GwtIncompatible
  @SuppressWarnings("EqualsIncompatibleType") // intentionally verifying Map.equals returns false
  public void testFlatEquals_incompatibleTreeMap() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("a", 1, "b", 2);
    TreeMap<Integer, String> incompatibleTreeMap = new TreeMap<>(ImmutableMap.of(1, "a", 2, "b"));
    assertThat(map.equals(incompatibleTreeMap)).isFalse();
  }

  @J2ktIncompatible // KT-58242: incompatible Comparable key types in ImmutableSortedMap
  @GwtIncompatible
  @SuppressWarnings("EqualsIncompatibleType") // intentionally verifying Map.equals returns false
  public void testFlatEquals_incompatibleImmutableSortedMap() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("a", 1, "b", 2);
    ImmutableSortedMap<Integer, String> incompatibleSorted = ImmutableSortedMap.of(1, "a", 2, "b");
    assertThat(map.equals(incompatibleSorted)).isFalse();
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testRegularEntrySet_serialization() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("one", 1, "two", 2, "three", 3);
    reserializeAndAssert(map.entrySet());
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testRegularEntrySetAsList_serialization() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("one", 1, "two", 2, "three", 3);
    reserializeAndAssert(map.entrySet().asList());
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testRegularKeySet_serialization() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("one", 1, "two", 2, "three", 3);
    assertThat(reserialize(map.keySet())).containsExactly("one", "two", "three").inOrder();
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testRegularValues_serialization() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("one", 1, "two", 2, "three", 3);
    assertThat(reserialize(map.values())).containsExactly(1, 2, 3).inOrder();
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testEmptyEntrySet_serialization() {
    reserializeAndAssert(ImmutableMap.of().entrySet());
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testEmptyEntrySetAsList_serialization() {
    reserializeAndAssert(ImmutableMap.of().entrySet().asList());
  }

  @GwtIncompatible
  private static Object[] findSameGroupKeys(int numGroups, int count) {
    Object[] sameGroupKeys = new Object[count];
    int found = 0;
    for (int h = 0; found < count; h++) {
      if (SwarTables.fastRange(Hashing.smear(h), numGroups) == 0) {
        sameGroupKeys[found++] = fixedHashObject(h);
      }
    }
    return sameGroupKeys;
  }

  @GwtIncompatible
  private static Builder<Object, Integer> createSameSwarGroupDuplicateBuilder(
      Object[] sameGroupKeys, Map<Object, Integer> expected) {
    Builder<Object, Integer> builder = ImmutableMap.builderWithExpectedSize(280);
    for (int i = 0; i < sameGroupKeys.length; i++) {
      builder.put(sameGroupKeys[i], i);
      expected.put(sameGroupKeys[i], i);
    }
    // Interleave duplicates before later unique keys so compaction shifts subsequent entries.
    for (int i = 0; i < sameGroupKeys.length; i++) {
      int updated = 1000 + i;
      builder.put(sameGroupKeys[i], updated);
      expected.put(sameGroupKeys[i], updated);
    }
    for (int i = 0; i < 272; i++) {
      String k = "unique-" + i;
      builder.put(k, i);
      expected.put(k, i);
    }
    return builder;
  }

  @GwtIncompatible
  public void testBuildKeepingLast_sameSwarGroupDuplicateCollisions() {
    // n = 280 -> uniqueCount = 276 both require 51 SWAR-16 groups, exercising !needsRehash with
    // duplicates interleaved before later unique keys (shifting entries via uniqueCount < i).
    int numGroups = SwarTables.chooseNumGroups(280);
    assertThat(SwarTables.chooseNumGroups(276)).isEqualTo(numGroups);
    Object[] sameGroupKeys = findSameGroupKeys(numGroups, 4);
    Map<Object, Integer> expected = new LinkedHashMap<>();
    Builder<Object, Integer> builder = createSameSwarGroupDuplicateBuilder(sameGroupKeys, expected);

    ImmutableMap<Object, Integer> map = builder.buildKeepingLast();
    assertThat(map).isInstanceOf(RegularImmutableMap.class);
    assertThat(map).hasSize(276);
    assertThat(map).containsExactlyEntriesIn(expected).inOrder();
    for (Entry<Object, Integer> entry : expected.entrySet()) {
      assertThat(map.get(entry.getKey())).isEqualTo(entry.getValue());
    }
  }

  @GwtIncompatible
  public void testBuildKeepingLast_sameSwarGroupDuplicateCollisions_reusedBuilderIsolation() {
    int numGroups = SwarTables.chooseNumGroups(280);
    Object[] sameGroupKeys = findSameGroupKeys(numGroups, 4);
    Builder<Object, Integer> builder =
        createSameSwarGroupDuplicateBuilder(sameGroupKeys, new LinkedHashMap<>());

    ImmutableMap<Object, Integer> map = builder.buildKeepingLast();
    builder.put(sameGroupKeys[0], 9999);
    ImmutableMap<Object, Integer> map2 = builder.buildKeepingLast();
    assertThat(map.get(sameGroupKeys[0])).isEqualTo(1000);
    assertThat(map2.get(sameGroupKeys[0])).isEqualTo(9999);
    assertThrows(IllegalArgumentException.class, builder::buildOrThrow);
  }

  /**
   * Verifies that Tier-2 SWAR construction in {@link RegularImmutableMap} keeps low-7-bit H2 tags
   * orthogonal to high-bit {@link SwarTables#fastRange} group indices: 15 keys mapping to group 0
   * with 15 distinct low-7-bit H2 tags must stay in {@link RegularImmutableMap} without triggering
   * H2 tag-match flooding.
   */
  @GwtIncompatible
  public void testHashFlooding_highBitGroupCollisionsFilteredByLowBitH2() {
    int numGroups = SwarTables.chooseNumGroups(300);
    Object[] sameGroupDistinctLow7 = new Object[15];
    int found = 0;
    boolean[] seenLow7 = new boolean[128];
    for (int h = 0; found < sameGroupDistinctLow7.length; h++) {
      int smeared = Hashing.smear(h);
      int low7 = smeared & 0x7F;
      if (SwarTables.fastRange(smeared, numGroups) == 0 && !seenLow7[low7]) {
        seenLow7[low7] = true;
        sameGroupDistinctLow7[found++] = fixedHashObject(h);
      }
    }

    ImmutableMap.Builder<Object, Integer> builder = ImmutableMap.builderWithExpectedSize(300);
    for (int i = 0; i < sameGroupDistinctLow7.length; i++) {
      builder.put(sameGroupDistinctLow7[i], i);
    }
    for (int i = 0; i < 300 - sameGroupDistinctLow7.length; i++) {
      builder.put("pad-" + i, 1000 + i);
    }
    ImmutableMap<Object, Integer> map = builder.buildOrThrow();
    assertThat(map).isInstanceOf(RegularImmutableMap.class);
    assertThat(map).hasSize(300);
    for (int i = 0; i < sameGroupDistinctLow7.length; i++) {
      assertThat(map.get(sameGroupDistinctLow7[i])).isEqualTo(i);
    }
  }

  public void testOfSmall_twoCollidingKeys() {
    Object k1 = fixedHashObject(42);
    Object k2 = fixedHashObject(42);
    Object k3 = fixedHashObject(42);
    ImmutableMap<Object, String> map2 = ImmutableMap.of(k1, "a", k2, "b");
    assertThat(map2).containsExactly(k1, "a", k2, "b").inOrder();
    assertThat(map2.get(k1)).isEqualTo("a");
    assertThat(map2.get(k2)).isEqualTo("b");
    assertThat(map2.get(k3)).isNull();
  }

  public void testOfSmall_twoDuplicateKeysThrows() {
    Object k1 = fixedHashObject(42);
    assertThrows(IllegalArgumentException.class, () -> ImmutableMap.of(k1, "a", k1, "b"));
  }

  public void testOfSmall_threeCollidingKeys() {
    Object k1 = fixedHashObject(42);
    Object k2 = fixedHashObject(42);
    Object k3 = fixedHashObject(42);
    ImmutableMap<Object, String> map3 = ImmutableMap.of(k1, "a", k2, "b", k3, "c");
    assertThat(map3).containsExactly(k1, "a", k2, "b", k3, "c").inOrder();
  }

  public void testOfSmall_threeDuplicateKeysThrows() {
    Object k1 = fixedHashObject(42);
    Object k2 = fixedHashObject(42);
    assertThrows(IllegalArgumentException.class, () -> ImmutableMap.of(k1, "a", k2, "b", k1, "c"));
  }

  public void testOfEntries_empty() {
    assertThat(ImmutableMap.ofEntries()).isEmpty();
  }

  public void testOfEntries_singleton() {
    assertThat(ImmutableMap.ofEntries(immutableEntry("only", 1))).containsExactly("only", 1);
  }

  public void testOfEntries_smallUpToSixteen() {
    assertThat(ImmutableMap.ofEntries(immutableEntry("k0", 0), immutableEntry("k1", 1)))
        .containsExactly("k0", 0, "k1", 1)
        .inOrder();
    @SuppressWarnings("unchecked") // creating Entry<String, Integer>[]
    Entry<String, Integer>[] entries16 = (Entry<String, Integer>[]) new Entry<?, ?>[16];
    for (int i = 0; i < 16; i++) {
      entries16[i] = immutableEntry("k" + i, i);
    }
    assertThat(ImmutableMap.ofEntries(entries16)).hasSize(16);
  }

  public void testOfEntries_duplicateKeyThrows() {
    Entry<String, Integer> dupA1 = immutableEntry("a", 1);
    Entry<String, Integer> dupB2 = immutableEntry("b", 2);
    Entry<String, Integer> dupA3 = immutableEntry("a", 3);
    assertThrows(IllegalArgumentException.class, () -> ImmutableMap.ofEntries(dupA1, dupB2, dupA3));
  }

  public void testOfEntries_seventeenEntries() {
    @SuppressWarnings("unchecked") // creating Entry<String, Integer>[]
    Entry<String, Integer>[] entries17 = (Entry<String, Integer>[]) new Entry<?, ?>[17];
    for (int i = 0; i < 17; i++) {
      entries17[i] = immutableEntry("m" + i, i);
    }
    assertThat(ImmutableMap.ofEntries(entries17).get("m16")).isEqualTo(16);
  }

  @GwtIncompatible // white-box Builder.alternatingKeysAndValues
  public void testBuilder_zeroInitialCapacityDoublesEvenly() {
    // Zero initial capacity doubles cleanly without odd array lengths: 0 -> 2 -> 4 -> 8 -> 16.
    Builder<String, Integer> zeroCap = ImmutableMap.builderWithExpectedSize(0);
    assertThat(zeroCap.alternatingKeysAndValues.length).isEqualTo(0);
    zeroCap.put("k0", 0);
    assertThat(zeroCap.alternatingKeysAndValues.length).isEqualTo(2);
    zeroCap.put("k1", 1);
    assertThat(zeroCap.alternatingKeysAndValues.length).isEqualTo(4);
    zeroCap.put("k2", 2);
    assertThat(zeroCap.alternatingKeysAndValues.length).isEqualTo(8);
    for (int i = 3; i < 16; i++) {
      zeroCap.put("k" + i, i);
    }
    assertThat(zeroCap.alternatingKeysAndValues.length).isEqualTo(32);
    assertThat(zeroCap.buildOrThrow()).hasSize(16);
  }

  @GwtIncompatible // white-box Builder.alternatingKeysAndValues
  public void testBuilder_defaultCapacityGrowsAcrossTierBoundaries() {
    for (int targetSize : new int[] {4, 5, 8, 9, 16, 17, 64, 65, 255, 256, 257}) {
      Builder<String, Integer> builder = ImmutableMap.builder();
      for (int i = 0; i < targetSize; i++) {
        builder.put("key" + i, i);
      }
      assertThat(builder.alternatingKeysAndValues.length % 2).isEqualTo(0);
      ImmutableMap<String, Integer> map = builder.buildOrThrow();
      assertThat(map).hasSize(targetSize);
      assertThat(map.get("key" + (targetSize - 1))).isEqualTo(targetSize - 1);
    }
  }

  @GwtIncompatible // white-box Builder.alternatingKeysAndValues
  public void testBuilder_putAllAllocatesExactThenDoublesOnSubsequentPut() {
    Map<String, Integer> ten = new LinkedHashMap<>();
    for (int i = 0; i < 10; i++) {
      ten.put("t" + i, i);
    }
    Builder<String, Integer> bulkThenPut = ImmutableMap.builder();
    bulkThenPut.putAll(ten);
    assertThat(bulkThenPut.alternatingKeysAndValues.length).isEqualTo(20);
    ImmutableMap<String, Integer> firstBuilt = bulkThenPut.buildOrThrow();
    assertThat(firstBuilt).hasSize(10);
    bulkThenPut.put("t10", 10);
    assertThat(bulkThenPut.alternatingKeysAndValues.length).isEqualTo(40);
    assertThat(bulkThenPut.buildKeepingLast()).hasSize(11);
    assertThat(firstBuilt).hasSize(10);
  }

  @GwtIncompatible // white-box Builder.growAndPut
  public void testBuilder_growAndPutEnforcesMaxEntriesOverflow() {
    assertThrows(
        IllegalArgumentException.class,
        () -> Builder.growAndPut(new @Nullable Object[0], Integer.MAX_VALUE / 2, "k", "v"));
    assertThrows(
        IllegalArgumentException.class,
        () -> Builder.growAndPut(new @Nullable Object[0], Integer.MAX_VALUE, "k", "v"));
  }

  public void testCopyOf_linkedHashMapSmallSizesAndBoundary() {
    for (int n = 2; n <= 17; n++) {
      Map<String, Integer> linked = new LinkedHashMap<>();
      for (int i = 0; i < n; i++) {
        linked.put("k" + i, i);
      }
      ImmutableMap<String, Integer> copy = ImmutableMap.copyOf(linked);
      assertThat(copy).containsExactlyEntriesIn(linked).inOrder();
      for (int i = 0; i < n; i++) {
        assertThat(copy.get("k" + i)).isEqualTo(i);
      }
      assertThat(copy.get("missing")).isNull();
    }
  }

  public void testCopyOf_hashMapSmallSizesAndBoundary() {
    for (int n = 2; n <= 17; n++) {
      Map<String, Integer> hash = new HashMap<>();
      for (int i = 0; i < n; i++) {
        hash.put("k" + i, i);
      }
      ImmutableMap<String, Integer> copy = ImmutableMap.copyOf(hash);
      assertThat(copy).containsExactlyEntriesIn(hash);
      for (int i = 0; i < n; i++) {
        assertThat(copy.get("k" + i)).isEqualTo(i);
      }
    }
  }

  public void testCopyOf_entryListSmallSizesAndBoundary() {
    for (int n = 2; n <= 17; n++) {
      Map<String, Integer> expected = new LinkedHashMap<>();
      List<Entry<String, Integer>> list = new ArrayList<>();
      for (int i = 0; i < n; i++) {
        String key = "k" + i;
        expected.put(key, i);
        list.add(immutableEntry(key, i));
      }
      ImmutableMap<String, Integer> copy = ImmutableMap.copyOf(list);
      assertThat(copy).containsExactlyEntriesIn(expected).inOrder();
      for (int i = 0; i < n; i++) {
        assertThat(copy.get("k" + i)).isEqualTo(i);
      }
    }
  }

  public void testCopyOf_nonCollectionIterableSmallSizesAndBoundary() {
    for (int n = 2; n <= 17; n++) {
      Map<String, Integer> expected = new LinkedHashMap<>();
      List<Entry<String, Integer>> list = new ArrayList<>();
      for (int i = 0; i < n; i++) {
        String key = "k" + i;
        expected.put(key, i);
        list.add(immutableEntry(key, i));
      }
      // Non-Collection Iterable hits exact 2 * n capacity via 2x growth at n = 4, 8, 16.
      ImmutableMap<String, Integer> copy =
          ImmutableMap.copyOf(Iterables.unmodifiableIterable(list));
      assertThat(copy).containsExactlyEntriesIn(expected).inOrder();
      for (int i = 0; i < n; i++) {
        assertThat(copy.get("k" + i)).isEqualTo(i);
      }
    }
  }

  private static Object[][] createTwoEntryKeysBySlot(int perSlot) {
    Object[][] keysBySlot = new Object[4][perSlot];
    int[] counts = new int[4];
    for (int h = 0; Ints.min(counts) < perSlot; h++) {
      int slot = Hashing.smear(h) & 3;
      int idx = counts[slot];
      if (idx < perSlot) {
        int fixedHash = h;
        String label = "k[" + slot + "," + idx + "]";
        keysBySlot[slot][idx] =
            new Object() {
              @Override
              public int hashCode() {
                return fixedHash;
              }

              @Override
              public boolean equals(@Nullable Object other) {
                return this == other;
              }

              @Override
              public String toString() {
                return label;
              }
            };
        counts[slot]++;
      }
    }
    return keysBySlot;
  }

  public void testTwoEntrySharedTables_allSlotPairs() {
    // Construct 3 distinct keys per 2-entry hash slot (s in 0..3) so all 16 (s1, s2) table
    // configurations, wrap-around diagonal collisions, and equal-slot misses run.
    Object[][] keysBySlot = createTwoEntryKeysBySlot(3);

    for (int s1 = 0; s1 < 4; s1++) {
      Object k1 = keysBySlot[s1][0];
      for (int s2 = 0; s2 < 4; s2++) {
        Object k2 = s1 == s2 ? keysBySlot[s2][1] : keysBySlot[s2][0];
        List<ImmutableMap<Object, String>> variants = new ArrayList<>();
        variants.add(ImmutableMap.of(k1, "v1", k2, "v2"));
        variants.add(ImmutableMap.ofEntries(immutableEntry(k1, "v1"), immutableEntry(k2, "v2")));
        variants.add(
            ImmutableMap.<Object, String>builderWithExpectedSize(2)
                .put(k1, "v1")
                .put(k2, "v2")
                .buildOrThrow());
        variants.add(
            ImmutableMap.<Object, String>builder().put(k1, "v1").put(k2, "v2").buildOrThrow());
        variants.add(
            ImmutableMap.<Object, String>builderWithExpectedSize(2)
                .put(k1, "v1")
                .put(k2, "v2")
                .buildKeepingLast());
        variants.add(
            ImmutableMap.<Object, String>builder()
                .put(k1, "stale")
                .put(k2, "v2")
                .put(k1, "v1")
                .buildKeepingLast());

        for (ImmutableMap<Object, String> map : variants) {
          assertThat(map).containsExactly(k1, "v1", k2, "v2").inOrder();
          assertThat(map.get(k1)).isEqualTo("v1");
          assertThat(map.get(k2)).isEqualTo("v2");
          assertThat(map.containsKey(k1)).isTrue();
          assertThat(map.containsKey(k2)).isTrue();
          for (int missSlot = 0; missSlot < 4; missSlot++) {
            assertThat(map.get(keysBySlot[missSlot][2])).isNull();
          }
          // Non-exact miss when s1 == s2 must probe past both entries and terminate at 0.
          if (s1 == s2) {
            Object extraSameSlot =
                new Object() {
                  @Override
                  public int hashCode() {
                    return k1.hashCode();
                  }

                  @Override
                  public boolean equals(@Nullable Object other) {
                    return this == other;
                  }
                };
            assertThat(map.get(extraSameSlot)).isNull();
          }
        }
      }
    }
  }

  private static final class FixedHashEqualKey {
    private final int fixedHash;
    private final String label;

    FixedHashEqualKey(int fixedHash, String label) {
      this.fixedHash = fixedHash;
      this.label = label;
    }

    @Override
    public int hashCode() {
      return fixedHash;
    }

    @Override
    public boolean equals(@Nullable Object other) {
      return other instanceof FixedHashEqualKey
          && ((FixedHashEqualKey) other).fixedHash == fixedHash;
    }

    @Override
    public String toString() {
      return label;
    }
  }

  public void testTwoEntrySharedTables_duplicateKeys() {
    Object[][] keysBySlot = createTwoEntryKeysBySlot(1);
    for (int slot = 0; slot < 4; slot++) {
      int fixedHash = keysBySlot[slot][0].hashCode();
      FixedHashEqualKey firstKey = new FixedHashEqualKey(fixedHash, "first[" + slot + "]");
      FixedHashEqualKey secondKey = new FixedHashEqualKey(fixedHash, "second[" + slot + "]");
      assertThrows(
          IllegalArgumentException.class, () -> ImmutableMap.of(firstKey, "v1", secondKey, "v2"));
      Entry<FixedHashEqualKey, String> dupEntry1 = immutableEntry(firstKey, "v1");
      Entry<FixedHashEqualKey, String> dupEntry2 = immutableEntry(secondKey, "v2");
      assertThrows(
          IllegalArgumentException.class, () -> ImmutableMap.ofEntries(dupEntry1, dupEntry2));
      Builder<FixedHashEqualKey, String> dupBuilder =
          ImmutableMap.<FixedHashEqualKey, String>builderWithExpectedSize(2)
              .put(firstKey, "v1")
              .put(secondKey, "v2");
      assertThrows(IllegalArgumentException.class, dupBuilder::buildOrThrow);
    }
  }

  @GwtIncompatible // super-web ImmutableMap reports duplicate keys differently
  public void testTwoEntrySharedTables_duplicateKeyMessageOrder() {
    Object[][] keysBySlot = createTwoEntryKeysBySlot(1);
    for (int slot = 0; slot < 4; slot++) {
      int fixedHash = keysBySlot[slot][0].hashCode();
      FixedHashEqualKey firstKey = new FixedHashEqualKey(fixedHash, "first[" + slot + "]");
      FixedHashEqualKey secondKey = new FixedHashEqualKey(fixedHash, "second[" + slot + "]");
      String expectedConflict = secondKey + "=v2 and " + firstKey + "=v1";
      IllegalArgumentException ofException =
          assertThrows(
              IllegalArgumentException.class,
              () -> ImmutableMap.of(firstKey, "v1", secondKey, "v2"));
      assertThat(ofException).hasMessageThat().contains(expectedConflict);

      Entry<FixedHashEqualKey, String> dupEntry1 = immutableEntry(firstKey, "v1");
      Entry<FixedHashEqualKey, String> dupEntry2 = immutableEntry(secondKey, "v2");
      IllegalArgumentException ofEntriesException =
          assertThrows(
              IllegalArgumentException.class, () -> ImmutableMap.ofEntries(dupEntry1, dupEntry2));
      assertThat(ofEntriesException).hasMessageThat().contains(expectedConflict);

      Builder<FixedHashEqualKey, String> dupBuilder =
          ImmutableMap.<FixedHashEqualKey, String>builderWithExpectedSize(2)
              .put(firstKey, "v1")
              .put(secondKey, "v2");
      IllegalArgumentException builderException =
          assertThrows(IllegalArgumentException.class, dupBuilder::buildOrThrow);
      assertThat(builderException).hasMessageThat().contains(expectedConflict);
    }
  }

  public void testTwoEntrySharedTables_buildKeepingLastDuplicateCollapsesToSingleEntry() {
    Object[][] keysBySlot = createTwoEntryKeysBySlot(1);
    for (int slot = 0; slot < 4; slot++) {
      int fixedHash = keysBySlot[slot][0].hashCode();
      FixedHashEqualKey firstKey = new FixedHashEqualKey(fixedHash, "first[" + slot + "]");
      FixedHashEqualKey secondKey = new FixedHashEqualKey(fixedHash, "second[" + slot + "]");
      Builder<FixedHashEqualKey, String> builder =
          ImmutableMap.<FixedHashEqualKey, String>builderWithExpectedSize(2)
              .put(firstKey, "v1")
              .put(secondKey, "v2");
      ImmutableMap<FixedHashEqualKey, String> map = builder.buildKeepingLast();
      assertThat(map).containsExactly(firstKey, "v2");
      assertThat(map.keySet().iterator().next()).isSameInstanceAs(firstKey);
      assertThrows(IllegalArgumentException.class, builder::buildOrThrow);
    }
  }

  // super-web buildKeepingLast() returns RegularImmutableMap for 2-put deduplicated builders.
  @GwtIncompatible
  public void testTwoEntrySharedTables_buildKeepingLastDuplicateUsesSingletonImmutableBiMap() {
    ImmutableMap<String, Integer> deduped =
        ImmutableMap.<String, Integer>builderWithExpectedSize(2)
            .put("a", 1)
            .put("a", 2)
            .buildKeepingLast();
    assertThat(deduped).isInstanceOf(SingletonImmutableBiMap.class);
    assertThat(deduped).containsExactly("a", 2);
  }

  @GwtIncompatible // package-private Builder.combine
  public void testBuilderCombine_emptyRightReturnsSameBuilder() {
    Builder<String, Integer> left = ImmutableMap.<String, Integer>builder().put("a", 1).put("b", 2);
    Builder<String, Integer> empty = ImmutableMap.builderWithExpectedSize(0);
    assertThat(left.combine(empty)).isSameInstanceAs(left);
    assertThat(left.buildOrThrow()).containsExactly("a", 1, "b", 2).inOrder();
  }

  @GwtIncompatible // package-private Builder.combine
  public void testBuilderCombine_emptyLeftAdoptsRightEntries() {
    Builder<String, Integer> emptyLeft = ImmutableMap.builder();
    Builder<String, Integer> right =
        ImmutableMap.<String, Integer>builder().put("x", 10).put("y", 20);
    assertThat(emptyLeft.combine(right).buildOrThrow()).containsExactly("x", 10, "y", 20).inOrder();
  }

  public void testToString_empty() {
    assertThat(ImmutableMap.of().toString()).isEqualTo("{}");
  }

  public void testToString_twoEntries() {
    assertThat(ImmutableMap.of("a", 1, "b", 2).toString()).isEqualTo("{a=1, b=2}");
  }

  public void testToString_sixteenEntries() {
    ImmutableMap.Builder<String, Integer> b16 = ImmutableMap.builderWithExpectedSize(16);
    Map<String, Integer> lhm16 = new LinkedHashMap<>();
    for (int i = 0; i < 16; i++) {
      b16.put("k" + i, i);
      lhm16.put("k" + i, i);
    }
    assertThat(b16.buildOrThrow().toString()).isEqualTo(lhm16.toString());
  }

  public void testToString_swarTable() {
    ImmutableMap.Builder<String, Integer> b300 = ImmutableMap.builderWithExpectedSize(300);
    Map<String, Integer> lhm300 = new LinkedHashMap<>();
    for (int i = 0; i < 300; i++) {
      b300.put("k" + i, i);
      lhm300.put("k" + i, i);
    }
    assertThat(b300.buildOrThrow().toString()).isEqualTo(lhm300.toString());
  }

  public void testBuilderPutAll_regularImmutableMap_copiesAndIsolatesReuse() {
    ImmutableMap<String, Integer> regular =
        ImmutableMap.of("k0", 0, "k1", 1, "k2", 2, "k3", 3, "k4", 4);
    Builder<String, Integer> builder = ImmutableMap.<String, Integer>builder().putAll(regular);
    ImmutableMap<String, Integer> first = builder.buildOrThrow();
    assertThat(first).containsExactlyEntriesIn(regular).inOrder();
    builder.put("k0", 99);
    assertThrows(IllegalArgumentException.class, builder::buildOrThrow);
    assertThat(builder.buildKeepingLast())
        .containsExactly("k0", 99, "k1", 1, "k2", 2, "k3", 3, "k4", 4)
        .inOrder();
    assertThat(first).containsExactlyEntriesIn(regular).inOrder();
    assertThat(regular).containsExactly("k0", 0, "k1", 1, "k2", 2, "k3", 3, "k4", 4).inOrder();
  }

  public void testBuilderPutAll_regularImmutableMapEntrySet_copiesAndIsolatesReuse() {
    ImmutableMap<String, Integer> regular =
        ImmutableMap.of("k0", 0, "k1", 1, "k2", 2, "k3", 3, "k4", 4);
    Builder<String, Integer> builder =
        ImmutableMap.<String, Integer>builder().putAll(regular.entrySet());
    ImmutableMap<String, Integer> first = builder.buildOrThrow();
    assertThat(first).containsExactlyEntriesIn(regular).inOrder();
    builder.put("k0", 99);
    assertThrows(IllegalArgumentException.class, builder::buildOrThrow);
    assertThat(builder.buildKeepingLast())
        .containsExactly("k0", 99, "k1", 1, "k2", 2, "k3", 3, "k4", 4)
        .inOrder();
    assertThat(first).containsExactlyEntriesIn(regular).inOrder();
    assertThat(regular).containsExactly("k0", 0, "k1", 1, "k2", 2, "k3", 3, "k4", 4).inOrder();
  }

  public void testBuilderPutAll_regularImmutableMap_appendsToNonEmptyBuilder() {
    ImmutableMap<String, Integer> regular =
        ImmutableMap.of("k0", 0, "k1", 1, "k2", 2, "k3", 3, "k4", 4);
    ImmutableMap<String, Integer> appended =
        ImmutableMap.<String, Integer>builder()
            .put("pre", -1)
            .putAll(regular)
            .putAll(ImmutableMap.<String, Integer>of())
            .putAll(regular.entrySet())
            .put("post", 5)
            .buildKeepingLast();
    assertThat(appended)
        .containsExactly("pre", -1, "k0", 0, "k1", 1, "k2", 2, "k3", 3, "k4", 4, "post", 5)
        .inOrder();
  }

  public void testBuilderPutAll_regularImmutableMap_orderEntriesByValueDoesNotMutateSource() {
    ImmutableMap<String, Integer> regular =
        ImmutableMap.of("k0", 0, "k1", 1, "k2", 2, "k3", 3, "k4", 4);
    ImmutableMap<String, Integer> sorted =
        ImmutableMap.<String, Integer>builder()
            .putAll(regular)
            .orderEntriesByValue(Collections.reverseOrder())
            .buildOrThrow();
    assertThat(sorted).containsExactly("k4", 4, "k3", 3, "k2", 2, "k1", 1, "k0", 0).inOrder();
    assertThat(regular).containsExactly("k0", 0, "k1", 1, "k2", 2, "k3", 3, "k4", 4).inOrder();
  }

  public void testBuilderPutAll_regularImmutableMap_subclassReceivesPutEntryCalls() {
    ImmutableMap<String, Integer> regular =
        ImmutableMap.of("k0", 0, "k1", 1, "k2", 2, "k3", 3, "k4", 4);
    List<Entry<? extends String, ? extends Integer>> seen = new ArrayList<>();
    Builder<String, Integer> subclass =
        new Builder<String, Integer>() {
          @Override
          public Builder<String, Integer> put(Entry<? extends String, ? extends Integer> entry) {
            seen.add(entry);
            return super.put(entry);
          }
        };
    subclass.putAll(regular);
    subclass.putAll(regular.entrySet());
    assertThat(seen).hasSize(10);
    assertThat(subclass.buildKeepingLast()).containsExactlyEntriesIn(regular).inOrder();
  }

  /**
   * Duplicate-key messages name the same pair of entries as earlier releases: the last occurrence
   * of the key whose second-to-last occurrence comes latest, then that second-to-last occurrence.
   */
  @GwtIncompatible // super-web ImmutableMap reports duplicate keys differently
  public void testDuplicateKeyMessage_builderThreeOccurrences() {
    String threeOccurrences = "Multiple entries with same key: a=3 and a=2";
    for (int filler : new int[] {0, 20, 300}) { // createSmall, linear table, SWAR table
      ImmutableMap.Builder<String, Integer> builder = ImmutableMap.builder();
      for (int i = 0; i < filler; i++) {
        builder.put("filler" + i, i);
      }
      builder.put("a", 1).put("a", 2).put("a", 3);
      IllegalArgumentException thrown =
          assertThrows(IllegalArgumentException.class, builder::buildOrThrow);
      assertThat(thrown).hasMessageThat().isEqualTo(threeOccurrences);
    }
  }

  @GwtIncompatible // super-web ImmutableMap reports duplicate keys differently
  public void testDuplicateKeyMessage_builderTwoDuplicatedKeys() {
    String twoDuplicatedKeys = "Multiple entries with same key: b=4 and b=2";
    for (int filler : new int[] {0, 20, 300}) { // createSmall, linear table, SWAR table
      ImmutableMap.Builder<String, Integer> twoKeys = ImmutableMap.builder();
      twoKeys.put("a", 1).put("b", 2).put("a", 3);
      for (int i = 0; i < filler; i++) {
        twoKeys.put("filler" + i, i);
      }
      twoKeys.put("b", 4);
      IllegalArgumentException thrown =
          assertThrows(IllegalArgumentException.class, twoKeys::buildOrThrow);
      assertThat(thrown).hasMessageThat().isEqualTo(twoDuplicatedKeys);
    }
  }

  @GwtIncompatible // super-web ImmutableMap reports duplicate keys differently
  public void testDuplicateKeyMessage_ofTwoOccurrences() {
    IllegalArgumentException thrown =
        assertThrows(IllegalArgumentException.class, () -> ImmutableMap.of("a", 1, "a", 2));
    assertThat(thrown).hasMessageThat().isEqualTo("Multiple entries with same key: a=2 and a=1");
  }

  @GwtIncompatible // super-web ImmutableMap reports duplicate keys differently
  public void testDuplicateKeyMessage_ofThreeOccurrences() {
    IllegalArgumentException thrown =
        assertThrows(IllegalArgumentException.class, () -> ImmutableMap.of("a", 1, "a", 2, "a", 3));
    assertThat(thrown).hasMessageThat().isEqualTo("Multiple entries with same key: a=3 and a=2");
  }

  @GwtIncompatible // super-web ImmutableMap reports duplicate keys differently
  public void testDuplicateKeyMessage_ofTwoDuplicatedKeys() {
    IllegalArgumentException thrown =
        assertThrows(
            IllegalArgumentException.class, () -> ImmutableMap.of("a", 1, "b", 2, "a", 3, "b", 4));
    assertThat(thrown).hasMessageThat().isEqualTo("Multiple entries with same key: b=4 and b=2");
  }
}
