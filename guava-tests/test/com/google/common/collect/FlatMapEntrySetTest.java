/*
 * Copyright (C) 2026 The Guava Authors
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

import static com.google.common.collect.Iterators.addAll;
import static com.google.common.collect.testing.Helpers.mapEntry;
import static com.google.common.truth.Truth.assertThat;
import static java.util.Arrays.asList;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import java.util.AbstractMap;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.Spliterator;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;
import org.junit.Test;

/** Unit tests for {@link FlatMapEntrySet}. */
@GwtCompatible
public class FlatMapEntrySetTest {
  private static FlatMapEntrySet<String, Integer> flatEntrySet(Object... alternatingKeysAndValues) {
    ImmutableMap.Builder<String, Integer> builder = ImmutableMap.builder();
    for (int i = 0; i < alternatingKeysAndValues.length; i += 2) {
      builder.put((String) alternatingKeysAndValues[i], (Integer) alternatingKeysAndValues[i + 1]);
    }
    return FlatMapEntrySet.forForward(builder.buildOrThrow(), alternatingKeysAndValues);
  }

  @Test
  public void testIterationAndAsList() {
    ImmutableSet<Entry<String, Integer>> entrySet =
        flatEntrySet("one", 1, "two", 2, "three", 3, "four", 4);
    ImmutableList<Entry<String, Integer>> expected =
        ImmutableList.of(
            mapEntry("one", 1), mapEntry("two", 2), mapEntry("three", 3), mapEntry("four", 4));
    assertThat(entrySet).hasSize(4);

    Iterator<Entry<String, Integer>> iterator = entrySet.iterator();
    List<Entry<String, Integer>> iterated = new ArrayList<>();
    addAll(iterated, iterator);
    assertThat(iterated).containsExactlyElementsIn(expected).inOrder();
    assertThrows(NoSuchElementException.class, iterator::next);

    List<Entry<String, Integer>> visited = new ArrayList<>();
    entrySet.forEach(visited::add);
    assertThat(visited).containsExactlyElementsIn(expected).inOrder();

    ImmutableList<Entry<String, Integer>> asList = entrySet.asList();
    assertThat(asList).containsExactlyElementsIn(expected).inOrder();
    for (int badIndex : new int[] {-1, 4, Integer.MIN_VALUE, Integer.MAX_VALUE, 1 << 30}) {
      assertThrows(IndexOutOfBoundsException.class, () -> asList.get(badIndex));
    }
    assertThat(asList.contains(mapEntry("two", 2))).isTrue();
    assertThat(asList.contains(mapEntry("two", 99))).isFalse();

    assertThat(entrySet.contains(mapEntry("three", 3))).isTrue();
    assertThat(entrySet.contains(mapEntry("three", 4))).isFalse();
    assertThat(entrySet.contains(mapEntry("five", 5))).isFalse();
    assertThat(entrySet).isEqualTo(ImmutableSet.copyOf(expected));
    assertThat(entrySet.hashCode()).isEqualTo(ImmutableSet.copyOf(expected).hashCode());
  }

  @GwtIncompatible // copyIntoArray, Spliterator
  @Test
  public void testCopyIntoArrayAndSpliterator() {
    FlatMapEntrySet<String, Integer> entrySet =
        flatEntrySet("one", 1, "two", 2, "three", 3, "four", 4);
    ImmutableList<Entry<String, Integer>> expected =
        ImmutableList.of(
            mapEntry("one", 1), mapEntry("two", 2), mapEntry("three", 3), mapEntry("four", 4));

    @Nullable Object[] dst = new @Nullable Object[6];
    dst[0] = "leading";
    dst[5] = "trailing";
    assertThat(entrySet.copyIntoArray(dst, 1)).isEqualTo(5);
    assertThat(dst)
        .asList()
        .containsExactly(
            "leading",
            mapEntry("one", 1),
            mapEntry("two", 2),
            mapEntry("three", 3),
            mapEntry("four", 4),
            "trailing")
        .inOrder();
    assertThat(entrySet.toArray()).asList().containsExactlyElementsIn(expected).inOrder();

    Spliterator<Entry<String, Integer>> spliterator = entrySet.spliterator();
    int required =
        Spliterator.ORDERED | Spliterator.DISTINCT | Spliterator.NONNULL | Spliterator.IMMUTABLE;
    assertThat(spliterator.characteristics() & required).isEqualTo(required);
    assertThat(spliterator.estimateSize()).isEqualTo(4L);
    Spliterator<Entry<String, Integer>> prefix = spliterator.trySplit();
    List<Entry<String, Integer>> splitVisited = new ArrayList<>();
    if (prefix != null) {
      prefix.forEachRemaining(splitVisited::add);
    }
    spliterator.forEachRemaining(splitVisited::add);
    assertThat(splitVisited).containsExactlyElementsIn(expected).inOrder();
  }

  @J2ktIncompatible
  @GwtIncompatible // assumptions about splitting
  @Test
  public void testSpliteratorSplits() {
    assertThat(flatEntrySet("one", 1, "two", 2, "three", 3, "four", 4).spliterator().trySplit())
        .isNotNull();
  }

  @Test
  public void testContainsAll() {
    FlatMapEntrySet<String, Integer> entrySet = flatEntrySet("k0", 0, "k1", 1, "k2", 2);
    ImmutableSet<?> sameInstance = entrySet;
    assertThat(entrySet.containsAll(sameInstance)).isTrue();
    assertThat(entrySet.containsAll(ImmutableList.of())).isTrue();

    // Other FlatMapEntrySets, including ones sharing the same array.
    Object[] sharedAlternatingKeysAndValues = {"k0", 0, "k1", 1};
    assertThat(
            flatEntrySet(sharedAlternatingKeysAndValues)
                .containsAll(
                    FlatMapEntrySet.forForward(
                        ImmutableMap.of("k0", 0, "k1", 1), sharedAlternatingKeysAndValues)))
        .isTrue();
    assertThat(entrySet.containsAll(flatEntrySet("k2", 2, "k0", 0))).isTrue();
    assertThat(entrySet.containsAll(flatEntrySet("k2", 2, "k1", 1, "k0", 0))).isTrue();
    assertThat(entrySet.containsAll(flatEntrySet("k0", 0, "k1", 1, "k2", 2, "k3", 3))).isFalse();
    assertThat(entrySet.containsAll(flatEntrySet("k0", 0, "k1", -1))).isFalse();
    assertThat(entrySet.containsAll(flatEntrySet("missing", 0))).isFalse();

    // Arbitrary collections.
    assertThat(entrySet.containsAll(asList(mapEntry("k1", 1), mapEntry("k1", 1)))).isTrue();
    assertThat(entrySet.containsAll(ImmutableMap.of("k0", 0, "k2", 2).entrySet())).isTrue();
    assertThat(entrySet.containsAll(asList(mapEntry("k0", 0), mapEntry("k1", 2)))).isFalse();
    assertThat(entrySet.containsAll(asList(mapEntry("k0", 0), "notAnEntry"))).isFalse();

    // An identity-based Set may hold more distinct-but-equal entries than the map has entries.
    Set<Entry<String, Integer>> identitySet = Sets.newIdentityHashSet();
    identitySet.add(new SimpleImmutableEntry<>("k0", 0));
    identitySet.add(new SimpleImmutableEntry<>("k0", 0));
    identitySet.add(new SimpleImmutableEntry<>("k1", 1));
    identitySet.add(new SimpleImmutableEntry<>("k1", 1));
    assertThat(identitySet).hasSize(4);
    assertThat(entrySet.containsAll(identitySet)).isTrue();
  }

  @SuppressWarnings("EqualsIncompatibleType") // verifying equalsForward returns false
  @Test
  public void testEqualsForward() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("a", 1, "b", 2);
    Object[] alternatingKeysAndValues = {"a", 1, "b", 2};
    assertThat(FlatMapEntrySet.equalsForward(map, alternatingKeysAndValues, map)).isTrue();
    assertThat(FlatMapEntrySet.equalsForward(map, alternatingKeysAndValues, null)).isFalse();
    assertThat(FlatMapEntrySet.equalsForward(map, alternatingKeysAndValues, "not a map")).isFalse();
    assertThat(FlatMapEntrySet.equalsForward(map, alternatingKeysAndValues, map.entrySet()))
        .isFalse();
    assertThat(
            FlatMapEntrySet.equalsForward(
                map, alternatingKeysAndValues, ImmutableMap.of("b", 2, "a", 1)))
        .isTrue();
    assertThat(FlatMapEntrySet.equalsForward(map, alternatingKeysAndValues, new HashMap<>(map)))
        .isTrue();
    assertThat(
            FlatMapEntrySet.equalsForward(
                map, alternatingKeysAndValues, ImmutableBiMap.of("a", 1, "b", 2)))
        .isTrue();
    assertThat(
            FlatMapEntrySet.equalsForward(map, alternatingKeysAndValues, ImmutableMap.of("a", 1)))
        .isFalse();
    assertThat(
            FlatMapEntrySet.equalsForward(
                map, alternatingKeysAndValues, ImmutableMap.of("a", 1, "b", 2, "c", 3)))
        .isFalse();
    assertThat(
            FlatMapEntrySet.equalsForward(
                map, alternatingKeysAndValues, ImmutableMap.of("a", 1, "b", 3)))
        .isFalse();
    assertThat(
            FlatMapEntrySet.equalsForward(
                map, alternatingKeysAndValues, ImmutableMap.of("a", 1, "c", 2)))
        .isFalse();
    assertThat(
            FlatMapEntrySet.equalsForward(ImmutableMap.of(), new Object[0], Collections.emptyMap()))
        .isTrue();

    Map<String, @Nullable Integer> nullValued = new HashMap<>();
    nullValued.put("a", 1);
    nullValued.put("b", null);
    assertThat(FlatMapEntrySet.equalsForward(map, alternatingKeysAndValues, nullValued)).isFalse();

    Map<Object, Object> throwingMap =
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
    assertThat(FlatMapEntrySet.equalsForward(map, alternatingKeysAndValues, throwingMap)).isFalse();
  }

  @J2ktIncompatible
  @GwtIncompatible // ClassCastException from TreeMap.get with incompatible key types
  @SuppressWarnings("EqualsIncompatibleType") // verifying equalsForward returns false
  @Test
  public void testEqualsForwardIncompatibleKeyTypes() {
    ImmutableMap<String, Integer> map = ImmutableMap.of("a", 1, "b", 2);
    Object[] alternatingKeysAndValues = {"a", 1, "b", 2};
    TreeMap<Integer, String> incompatible = new TreeMap<>(ImmutableMap.of(1, "a", 2, "b"));
    assertThat(FlatMapEntrySet.equalsForward(map, alternatingKeysAndValues, incompatible))
        .isFalse();
  }

  @Test
  public void testEqualsForward_identicalValuesSkipEquals() {
    CountingValue value = new CountingValue(1);
    ImmutableMap<Object, Object> map = ImmutableMap.of("a", value, "b", "bval");
    Object[] alternatingKeysAndValues = {"a", value, "b", "bval"};
    assertThat(
            FlatMapEntrySet.equalsForward(
                map, alternatingKeysAndValues, ImmutableMap.of("a", value, "b", "bval")))
        .isTrue();
    assertThat(value.equalsCalls).isEqualTo(0);
  }

  @Test
  public void testEqualsForward_distinctEqualValuesCallEquals() {
    CountingValue firstValue = new CountingValue(1);
    CountingValue secondValue = new CountingValue(1);
    ImmutableMap<Object, Object> map = ImmutableMap.of("a", firstValue, "b", "bval");
    Object[] alternatingKeysAndValues = {"a", firstValue, "b", "bval"};
    assertThat(
            FlatMapEntrySet.equalsForward(
                map, alternatingKeysAndValues, ImmutableMap.of("a", secondValue, "b", "bval")))
        .isTrue();
    assertThat(firstValue.equalsCalls).isEqualTo(1);
  }

  @Test
  public void testContainsAll_identicalValuesSkipEquals() {
    CountingValue value = new CountingValue(1);
    ImmutableMap<Object, Object> map = ImmutableMap.of("a", value, "b", "bval");
    ImmutableMap<Object, Object> other = ImmutableMap.of("a", value, "b", "bval");
    FlatMapEntrySet<Object, Object> first =
        FlatMapEntrySet.forForward(map, new Object[] {"a", value, "b", "bval"});
    FlatMapEntrySet<Object, Object> second =
        FlatMapEntrySet.forForward(other, new Object[] {"a", value, "b", "bval"});
    assertThat(first.containsAll(second)).isTrue();
    assertThat(value.equalsCalls).isEqualTo(0);
  }

  @Test
  public void testContainsAll_distinctEqualValuesCallEquals() {
    CountingValue firstValue = new CountingValue(1);
    CountingValue secondValue = new CountingValue(1);
    ImmutableMap<Object, Object> map = ImmutableMap.of("a", firstValue, "b", "bval");
    ImmutableMap<Object, Object> other = ImmutableMap.of("a", secondValue, "b", "bval");
    FlatMapEntrySet<Object, Object> first =
        FlatMapEntrySet.forForward(map, new Object[] {"a", firstValue, "b", "bval"});
    FlatMapEntrySet<Object, Object> second =
        FlatMapEntrySet.forForward(other, new Object[] {"a", secondValue, "b", "bval"});
    assertThat(first.containsAll(second)).isTrue();
    assertThat(firstValue.equalsCalls).isEqualTo(1);
  }

  @Test
  public void testContainsAll_sameBackingArraySkipsLookupsAndEquals() {
    CountingKey key = new CountingKey("a");
    CountingValue value = new CountingValue(1);
    ImmutableMap<Object, Object> map = ImmutableMap.of(key, value, "b", "bval");
    Object[] sharedArray = {key, value, "b", "bval"};
    FlatMapEntrySet<Object, Object> first = FlatMapEntrySet.forForward(map, sharedArray);
    FlatMapEntrySet<Object, Object> second = FlatMapEntrySet.forForward(map, sharedArray);
    key.hashCodeCalls = 0;
    key.equalsCalls = 0;
    value.equalsCalls = 0;
    assertThat(first.containsAll(second)).isTrue();
    assertThat(key.hashCodeCalls).isEqualTo(0);
    assertThat(key.equalsCalls).isEqualTo(0);
    assertThat(value.equalsCalls).isEqualTo(0);
  }

  /** A key that counts {@link #hashCode} and {@link #equals} invocations. */
  private static final class CountingKey {
    final String name;
    int hashCodeCalls;
    int equalsCalls;

    CountingKey(String name) {
      this.name = name;
    }

    @Override
    public boolean equals(@Nullable Object object) {
      equalsCalls++;
      return object instanceof CountingKey && name.equals(((CountingKey) object).name);
    }

    @Override
    public int hashCode() {
      hashCodeCalls++;
      return name.hashCode();
    }
  }

  /** A value that counts invocations of {@link #equals}. */
  private static final class CountingValue {
    final int id;
    int equalsCalls;

    CountingValue(int id) {
      this.id = id;
    }

    @Override
    public boolean equals(@Nullable Object object) {
      equalsCalls++;
      return object instanceof CountingValue && id == ((CountingValue) object).id;
    }

    @Override
    public int hashCode() {
      return id;
    }
  }

  @J2ktIncompatible // null arguments in @NullMarked code
  @SuppressWarnings("nullness")
  @Test
  public void testNullArguments() {
    FlatMapEntrySet<String, Integer> entrySet = flatEntrySet("k0", 0, "k1", 1);
    assertThrows(NullPointerException.class, () -> entrySet.containsAll(null));
    assertThrows(NullPointerException.class, () -> entrySet.forEach(null));
    assertThat(entrySet.containsAll(asList(mapEntry("k0", 0), null))).isFalse();
    assertThat(entrySet.contains(null)).isFalse();
  }
}
