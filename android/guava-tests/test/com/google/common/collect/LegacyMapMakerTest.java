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

import static com.google.common.base.Preconditions.checkState;
import static com.google.common.collect.Maps.immutableEntry;
import static com.google.common.testing.SerializableTester.reserialize;
import static com.google.common.testing.SerializableTester.reserializeAndAssert;
import static com.google.common.truth.Truth.assertThat;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyMap;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.common.collect.MapMakerInternalMap.InternalEntry;
import com.google.common.collect.MapMakerInternalMap.Segment;
import com.google.common.testing.EqualsTester;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicReferenceArray;
import org.jspecify.annotations.NullUnmarked;
import org.jspecify.annotations.Nullable;
import org.junit.Test;

/** Legacy unit tests for MapMaker. */
@NullUnmarked
public class LegacyMapMakerTest {
  // Maker tests

  @Test
  public void testSizingDefaults() {
    MapMakerInternalMap<?, ?, ?, ?> map = makeCustomMap(new MapMaker());
    assertThat(map.segments).hasLength(4); // concurrency level
    assertEquals(4, map.segments[0].table.length()); // capacity / conc level
  }

  @Test
  public void testInitialCapacity_small() {
    MapMaker maker = new MapMaker().initialCapacity(5);
    MapMakerInternalMap<?, ?, ?, ?> map = makeCustomMap(maker);

    assertEquals(2, map.segments[0].table.length());
  }

  @Test
  public void testInitialCapacity_smallest() {
    MapMaker maker = new MapMaker().initialCapacity(0);
    MapMakerInternalMap<?, ?, ?, ?> map = makeCustomMap(maker);

    // 1 is as low as it goes, not 0. it feels dirty to know this/test this.
    assertEquals(1, map.segments[0].table.length());
  }

  @Test
  public void testInitialCapacity_large() {
    new MapMaker().initialCapacity(Integer.MAX_VALUE);
    // that the maker didn't blow up is enough;
    // don't actually create this monster!
  }

  @Test
  public void testInitialCapacity_negative() {
    MapMaker maker = new MapMaker();
    assertThrows(IllegalArgumentException.class, () -> maker.initialCapacity(-1));
  }

  @Test
  public void testInitialCapacity_setTwice() {
    MapMaker maker = new MapMaker().initialCapacity(16);
    assertThrows(IllegalStateException.class, () -> maker.initialCapacity(16));
  }

  @Test
  public void testConcurrencyLevel_small() {
    MapMaker maker = new MapMaker().concurrencyLevel(1);
    MapMakerInternalMap<?, ?, ?, ?> map = makeCustomMap(maker);
    assertThat(map.segments).hasLength(1);
  }

  @Test
  public void testConcurrencyLevel_large() {
    new MapMaker().concurrencyLevel(Integer.MAX_VALUE);
    // don't actually build this beast
  }

  @Test
  public void testConcurrencyLevel_zero() {
    MapMaker maker = new MapMaker();
    assertThrows(IllegalArgumentException.class, () -> maker.concurrencyLevel(0));
  }

  @Test
  public void testConcurrencyLevel_setTwice() {
    MapMaker maker = new MapMaker().concurrencyLevel(16);
    assertThrows(IllegalStateException.class, () -> maker.concurrencyLevel(16));
  }

  @Test
  public void testKeyStrengthSetTwice() {
    MapMaker maker1 = new MapMaker().weakKeys();
    assertThrows(IllegalStateException.class, () -> maker1.weakKeys());
  }

  @Test
  public void testValueStrengthSetTwice() {
    MapMaker maker1 = new MapMaker().weakValues();
    assertThrows(IllegalStateException.class, () -> maker1.weakValues());
  }

  @Test
  public void testReturnsPlainConcurrentHashMapWhenPossible() {
    Map<?, ?> map = new MapMaker().concurrencyLevel(5).initialCapacity(5).makeMap();
    assertThat(map).isInstanceOf(ConcurrentHashMap.class);
  }

  // Tests for basic map functionality

  @Test
  public void testReplace() {
    ConcurrentMap<Object, Object> map = new MapMaker().makeMap();
    assertThat(map.replace("one", 1)).isNull();
  }

  @Test
  public void testNoNotificationOnRemove() {
    ConcurrentMap<Object, Object> map = new MapMaker().makeMap();
    map.put("one", 1);
    assertEquals(1, map.size());
    map.remove("one");
    assertEquals(0, map.size());
  }

  @Test
  public void testWeakKeyIdentityLookup() {
    ConcurrentMap<MyInteger, String> map = new MapMaker().weakKeys().makeMap();
    MyInteger key1 = new MyInteger(12357);
    MyInteger key2 = new MyInteger(12357);
    map.put(key1, "a");
    assertTrue(map.containsKey(key1));
    assertFalse(map.containsKey(key2));
  }

  @Test
  public void testWeakValueIdentityLookup() {
    ConcurrentMap<String, MyInteger> map = new MapMaker().weakValues().makeMap();
    MyInteger value1 = new MyInteger(12357);
    MyInteger value2 = new MyInteger(12357);
    map.put("a", value1);
    assertTrue(map.containsValue(value1));
    assertFalse(map.containsValue(value2));
  }

  @Test
  public void testWeakKeyEntrySetRemove() {
    ConcurrentMap<MyInteger, String> map = new MapMaker().weakKeys().makeMap();
    MyInteger key1 = new MyInteger(12357);
    MyInteger key2 = new MyInteger(12357);
    map.put(key1, "a");
    assertFalse(map.entrySet().remove(immutableEntry(key2, "a")));
    assertEquals(1, map.size());
    assertTrue(map.entrySet().remove(immutableEntry(key1, "a")));
    assertEquals(0, map.size());
  }

  @Test
  public void testEntrySetIteratorRemove() {
    ConcurrentMap<String, Integer> map = new MapMaker().makeMap();
    map.put("foo", 1);
    map.put("bar", 2);
    assertEquals(2, map.size());
    Iterator<Entry<String, Integer>> iterator = map.entrySet().iterator();
    assertThrows(IllegalStateException.class, () -> iterator.remove());
    iterator.next();
    iterator.remove();
    assertEquals(1, map.size());
    assertThrows(IllegalStateException.class, () -> iterator.remove());
    iterator.next();
    iterator.remove();
    assertEquals(0, map.size());
  }

  @Test
  public void testSerialization_weakKeys() {
    ConcurrentMap<String, Integer> map = new MapMaker().weakKeys().makeMap();
    map.put("one", 1);
    reserialize(map);

    map = new MapMaker().makeMap();
    map.put("one", 1);
    reserialize(map);
  }

  // Tests for operations when acting equivalently to a ConcurrentHashMap

  private static <T> ConcurrentMap<T, T> makeMap() {
    return makeCustomMap(new MapMaker());
  }

  private static final int WARMED_SIZE = 100;

  @Test
  public void testClear_populated() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    warmUp(map, 0, WARMED_SIZE);
    map.clear();
    checkEmpty(map);
    checkValidState(map);
  }

  @Test
  public void testSize_populated() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    warmUp(map, 0, WARMED_SIZE);
    assertEquals(WARMED_SIZE, map.size());
    checkValidState(map);
  }

  @Test
  public void testIsEmpty_populated() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    map.put(1, 2);
    assertFalse(map.isEmpty());
  }

  @Test
  public void testEqualsAndHashCode_populated() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    Map<Integer, Integer> other = new HashMap<>();
    warmUp(map, 0, WARMED_SIZE);
    warmUp(other, 0, WARMED_SIZE);
    new EqualsTester().addEqualityGroup(map, other).addEqualityGroup(new HashMap<>()).testEquals();
    checkValidState(map);
  }

  @Test
  public void testEqualsAndHashCode_populatedFails() {
    Map<Integer, Integer> data1 = new HashMap<>();
    Map<Integer, Integer> data2 = new HashMap<>();
    warmUp(data1, 0, 100);
    warmUp(data2, 50, 150);
    Map<Integer, Integer> empty = ImmutableMap.of();

    checkEqualsAndHashCodeFails(data1, empty);
    checkEqualsAndHashCodeFails(data1, data2);
  }

  @Test
  public void testContainsKey_found() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    map.put(1, 2);
    assertTrue(map.containsKey(1));
    checkValidState(map);
  }

  @Test
  public void testContainsValue_found() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    map.put(1, 2);
    assertTrue(map.containsValue(2));
    checkValidState(map);
  }

  @Test
  public void testGet_found() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    map.put(1, 2);
    assertEquals(Integer.valueOf(2), map.get(1));
    checkValidState(map);
  }

  @Test
  public void testPut() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    assertThat(map.put(1, 2)).isNull();
    assertEquals(Integer.valueOf(2), map.put(1, 3));
    assertEquals(Integer.valueOf(3), map.get(1));
    checkValidState(map);
  }

  @Test
  public void testPutAll() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    Map<Integer, Integer> data = ImmutableMap.of(0, 0, 1, 1, 2, 2, 3, 3, 4, 4);
    map.putAll(data);
    assertEquals(data, map);
    checkValidState(map);
  }

  @Test
  public void testPutIfAbsent() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    for (int i = 0; i < 10; i++) {
      assertThat(map.putIfAbsent(i, -i)).isNull();
      assertEquals(Integer.valueOf(-i), map.putIfAbsent(i, -1));
      assertEquals(Integer.valueOf(-i), map.get(i));
    }
    assertEquals(10, map.size());
    checkValidState(map);
  }

  @Test
  public void testPutOnUnset() {
    if (!isMapMakerInternalMap(makeMap())) {
      return;
    }
    MapMakerInternalMap<Integer, Integer, ?, ?> map = toMapMakerInternalMap(makeMap());

    Integer key = 1;

    Integer valueOne = 1;
    map.put(key, valueOne);
    assertThat(map.get(key)).isEqualTo(valueOne);
    assertEquals(1, map.size());

    int hash = map.hash(key);
    Segment<Integer, Integer, ?, ?> segment = map.segmentFor(hash);
    InternalEntry<Integer, Integer, ?> entry = segment.getEntry(key, hash);
    segment.removeTableEntryForTesting(entry);
    assertThat(map.get(key)).isNull();
    assertEquals(0, map.size());
    checkValidState(map);

    Integer valueTwo = 2;
    map.put(key, valueTwo);
    assertThat(map.get(key)).isEqualTo(valueTwo);
    assertEquals(1, map.size());
    checkValidState(map);
  }

  @Test
  public void testRemove_byKey() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    warmUp(map, 0, WARMED_SIZE);
    for (Integer i = 0; i < WARMED_SIZE; i++) {
      assertEquals(i, map.remove(i));
      assertThat(map.remove(i)).isNull();
      assertFalse(map.containsKey(i));
    }
    checkEmpty(map);
  }

  @Test
  public void testRemove_byKeyAndValue() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    warmUp(map, 0, WARMED_SIZE);
    for (Integer i = 0; i < WARMED_SIZE; i++) {
      assertFalse(map.remove(i, -1));
      assertTrue(map.remove(i, i));
      assertFalse(map.remove(i, -1));
      assertFalse(map.containsKey(i));
    }
    checkEmpty(map);
  }

  @Test
  public void testReplace_byKey() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    map.put(1, 2);
    assertEquals(Integer.valueOf(2), map.replace(1, 3));
    assertEquals(Integer.valueOf(3), map.get(1));
    assertEquals(1, map.size());
    checkValidState(map);
  }

  @Test
  public void testReplace_byKeyAndValue() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    map.put(1, 2);
    assertFalse(map.replace(1, 3, 4));
    assertTrue(map.replace(1, 2, 3));
    assertEquals(Integer.valueOf(3), map.get(1));
    assertEquals(1, map.size());
    checkValidState(map);
  }

  @Test
  public void testToString_populated() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    warmUp(map, 0, 5);
    String s = map.toString();
    for (int i = 1; i < 5; i++) {
      assertThat(s).contains(String.valueOf(i));
    }
  }

  @Test
  public void testSerialization_populated() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    warmUp(map, 0, WARMED_SIZE);
    ConcurrentMap<Integer, Integer> newMap = reserializeAndAssert(map);
    if (isMapMakerInternalMap(map)) {
      assertEquals(
          toMapMakerInternalMap(map).concurrencyLevel,
          toMapMakerInternalMap(newMap).concurrencyLevel);
    }
    checkValidState(map);
    checkValidState(newMap);
  }

  @Test
  public void testKeySet_populated() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    Set<Integer> keys = map.keySet();
    warmUp(map, 0, WARMED_SIZE);

    Set<Integer> expected = new HashMap<Integer, Integer>(map).keySet();
    assertThat(keys).containsExactlyElementsIn(expected);
    assertThat(asList(keys.toArray()))
        .containsExactlyElementsIn(ImmutableSet.<Object>copyOf(expected));
    assertThat(asList(keys.toArray(new Integer[map.size()]))).containsExactlyElementsIn(expected);

    new EqualsTester()
        .addEqualityGroup(map.keySet(), keys)
        .addEqualityGroup(ImmutableSet.of())
        .testEquals();
    assertEquals(WARMED_SIZE, keys.size());
    for (int i = 0; i < WARMED_SIZE; i++) {
      assertTrue(keys.contains(i));
      assertTrue(keys.remove(i));
      assertFalse(keys.remove(i));
      assertFalse(keys.contains(i));
    }
    checkEmpty(keys);
    checkEmpty(map);
  }

  @Test
  public void testValues_populated() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    Collection<Integer> values = map.values();
    warmUp(map, 0, WARMED_SIZE);

    Collection<Integer> expected = new HashMap<Integer, Integer>(map).values();
    assertThat(values).containsExactlyElementsIn(expected);
    assertThat(asList(values.toArray()))
        .containsExactlyElementsIn(ImmutableList.<Object>copyOf(expected));
    assertThat(asList(values.toArray(new Integer[map.size()]))).containsExactlyElementsIn(expected);

    assertEquals(WARMED_SIZE, values.size());
    for (int i = 0; i < WARMED_SIZE; i++) {
      assertTrue(values.contains(i));
      assertTrue(values.remove(i));
      assertFalse(values.remove(i));
      assertFalse(values.contains(i));
    }
    checkEmpty(values);
    checkEmpty(map);
  }

  @Test
  public void testEntrySet_populated() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    Set<Entry<Integer, Integer>> entries = map.entrySet();
    warmUp(map, 0, WARMED_SIZE);

    Set<Entry<Integer, Integer>> expected = new HashMap<Integer, Integer>(map).entrySet();
    assertThat(entries).containsExactlyElementsIn(expected);
    assertThat(asList(entries.toArray()))
        .containsExactlyElementsIn(ImmutableSet.<Object>copyOf(expected));
    assertThat(asList(entries.toArray(new Entry<?, ?>[map.size()])))
        .containsExactlyElementsIn(ImmutableSet.<Entry<?, ?>>copyOf(expected));

    new EqualsTester()
        .addEqualityGroup(map.entrySet(), entries)
        .addEqualityGroup(ImmutableSet.of())
        .testEquals();
    assertEquals(WARMED_SIZE, entries.size());
    for (int i = 0; i < WARMED_SIZE; i++) {
      Entry<Integer, Integer> newEntry = immutableEntry(i, i);
      assertTrue(entries.contains(newEntry));
      assertTrue(entries.remove(newEntry));
      assertFalse(entries.remove(newEntry));
      assertFalse(entries.contains(newEntry));
    }
    checkEmpty(entries);
    checkEmpty(map);
  }

  @Test
  public void testWriteThroughEntry() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    map.put(1, 2);
    Entry<Integer, Integer> entry = map.entrySet().iterator().next();

    map.remove(1);
    assertTrue(map.isEmpty());

    entry.setValue(3);
    assertEquals(1, map.size());
    assertEquals(Integer.valueOf(3), map.get(1));
    checkValidState(map);

    assertThrows(NullPointerException.class, () -> entry.setValue(null));
  }

  @Test
  public void testEmpty() {
    checkEmpty(makeMap());
  }

  @Test
  public void testClear_empty() {
    ConcurrentMap<?, ?> map = makeMap();
    map.clear();
    checkEmpty(map);
  }

  @Test
  public void testSize_empty() {
    ConcurrentMap<?, ?> map = makeMap();
    assertEquals(0, map.size());
    checkEmpty(map);
  }

  @Test
  public void testIsEmpty_empty() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    assertTrue(map.isEmpty());
  }

  @Test
  public void testEquals_null() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    assertFalse(map.equals(null));
  }

  @Test
  public void testEqualsAndHashCode_same() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    new EqualsTester().addEqualityGroup(map).testEquals();
    checkValidState(map);
  }

  @Test
  public void testEqualsAndHashCode_empty() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    new EqualsTester()
        .addEqualityGroup(map, ImmutableMap.of())
        .addEqualityGroup(ImmutableMap.of(0, 0))
        .testEquals();
    checkEmpty(map);
  }

  @Test
  public void testEqualsAndHashCode_emptyFails() {
    Map<Integer, Integer> empty = ImmutableMap.of();
    Map<Integer, Integer> data = new HashMap<>();
    warmUp(data, 0, 100);
    checkEqualsAndHashCodeFails(empty, data);
  }

  private static void checkEqualsAndHashCodeFails(
      Map<Integer, Integer> firstData, Map<Integer, Integer> secondData) {
    ConcurrentMap<Integer, Integer> map = makeMap();
    map.putAll(firstData);
    Map<Integer, Integer> other = new HashMap<>(secondData);
    new EqualsTester().addEqualityGroup(map).addEqualityGroup(other).testEquals();
    checkValidState(map);
  }

  @Test
  public void testContainsKey_null() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    assertFalse(map.containsKey(null));
    checkEmpty(map);
  }

  @Test
  public void testContainsKey_notFound() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    map.put(1, 2);
    assertFalse(map.containsKey(2));
    checkValidState(map);
  }

  @Test
  public void testContainsValue_null() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    assertFalse(map.containsValue(null));
    checkEmpty(map);
  }

  @Test
  public void testContainsValue_notFound() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    map.put(1, 2);
    assertFalse(map.containsValue(1));
    checkValidState(map);
  }

  @Test
  public void testGet_null() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    assertThat(map.get(null)).isNull();
    checkEmpty(map);
  }

  @Test
  public void testGet_notFound() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    map.put(1, 2);
    assertThat(map.get(2)).isNull();
    checkValidState(map);
  }

  @Test
  public void testPut_null() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    assertThrows(NullPointerException.class, () -> map.put(1, null));
    assertThrows(NullPointerException.class, () -> map.put(null, 2));
    assertThrows(NullPointerException.class, () -> map.put(null, null));
    checkEmpty(map);
  }

  @Test
  public void testPutAll_null() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    assertThrows(NullPointerException.class, () -> map.putAll(null));
    checkEmpty(map);
  }

  @Test
  public void testPutAll_empty() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    map.putAll(ImmutableMap.of());
    assertEquals(ImmutableMap.of(), map);
    checkValidState(map);
  }

  @Test
  public void testPutIfAbsent_null() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    assertThrows(NullPointerException.class, () -> map.putIfAbsent(1, null));
    assertThrows(NullPointerException.class, () -> map.putIfAbsent(null, 2));
    assertThrows(NullPointerException.class, () -> map.putIfAbsent(null, null));
    checkEmpty(map);
  }

  @Test
  public void testRemove_null() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    assertThat(map.remove(null)).isNull();
    assertFalse(map.remove(1, null));
    assertFalse(map.remove(null, 2));
    assertFalse(map.remove(null, null));
    checkEmpty(map);
  }

  @Test
  public void testRemove_empty() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    assertThat(map.remove(1)).isNull();
    assertFalse(map.remove(1, 2));
    checkEmpty(map);
  }

  @Test
  public void testReplace_null() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    assertThrows(NullPointerException.class, () -> map.replace(null, 2, 3));
    assertFalse(map.replace(1, null, 3));
    assertThrows(NullPointerException.class, () -> map.replace(1, 2, null));
    checkEmpty(map);
  }

  @Test
  public void testReplace_empty() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    assertThat(map.replace(1, 2)).isNull();
    assertFalse(map.replace(1, 2, 3));
    checkEmpty(map);
  }

  @Test
  public void testToString_empty() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    assertThat(map.toString()).isEqualTo(emptyMap().toString());
  }

  @Test
  public void testSerialization_empty() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    reserializeAndAssert(map);
    checkEmpty(map);
  }

  /* ---------------- Key Set -------------- */

  @Test
  public void testKeySet_nullToArray() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    Set<Integer> keys = map.keySet();
    assertThrows(NullPointerException.class, () -> keys.toArray((Object[]) null));
    checkEmpty(map);
  }

  @Test
  public void testKeySet_empty() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    Set<Integer> keys = map.keySet();
    checkEmpty(keys);
  }

  @Test
  public void testKeySet_addNotSupported() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    assertThrows(UnsupportedOperationException.class, () -> assertFalse(map.keySet().add(1)));
  }

  @Test
  public void testKeySet_clear() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    warmUp(map, 0, 100);

    Set<Integer> keys = map.keySet();
    keys.clear();
    checkEmpty(keys);
    checkEmpty(map);
  }

  /* ---------------- Values -------------- */

  @Test
  public void testValues_nullToArray() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    Collection<Integer> values = map.values();
    assertThrows(NullPointerException.class, () -> values.toArray((Object[]) null));
    checkEmpty(map);
  }

  @Test
  public void testValues_empty() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    Collection<Integer> values = map.values();
    checkEmpty(values);
  }

  @Test
  public void testValues_addNotSupported() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    assertThrows(UnsupportedOperationException.class, () -> assertFalse(map.values().add(1)));
  }

  @Test
  public void testValues_clear() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    warmUp(map, 0, 100);

    Collection<Integer> values = map.values();
    values.clear();
    checkEmpty(values);
    checkEmpty(map);
  }

  /* ---------------- Entry Set -------------- */

  @Test
  public void testEntrySet_nullToArray() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    Set<Entry<Integer, Integer>> entries = map.entrySet();
    assertThrows(NullPointerException.class, () -> entries.toArray((Object[]) null));
    checkEmpty(map);
  }

  @Test
  public void testEntrySet_empty() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    Set<Entry<Integer, Integer>> entries = map.entrySet();
    checkEmpty(entries);
  }

  @Test
  public void testEntrySet_addNotSupported() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    assertThrows(
        UnsupportedOperationException.class,
        () -> assertFalse(map.entrySet().add(immutableEntry(1, -1))));
  }

  @Test
  public void testEntrySet_clear() {
    ConcurrentMap<Integer, Integer> map = makeMap();
    warmUp(map, 0, 100);

    Set<Entry<Integer, Integer>> entries = map.entrySet();
    entries.clear();
    checkEmpty(entries);
    checkEmpty(map);
  }

  // Common assertions and utilities

  /* ---------------- Assertions -------------- */

  static <K, V> MapMakerInternalMap<K, V, ?, ?> toMapMakerInternalMap(ConcurrentMap<K, V> map) {
    MapMakerInternalMap<K, V, ?, ?> cchm = coerceToMapMakerInternalMap(map);
    checkState(cchm != null);
    return cchm;
  }

  static boolean isMapMakerInternalMap(ConcurrentMap<?, ?> map) {
    return coerceToMapMakerInternalMap(map) != null;
  }

  @SuppressWarnings("unchecked")
  private static <K, V> @Nullable MapMakerInternalMap<K, V, ?, ?> coerceToMapMakerInternalMap(
      ConcurrentMap<K, V> map) {
    if (map instanceof MapMakerInternalMap) {
      return (MapMakerInternalMap) map;
    }
    return null;
  }

  static void checkValidState(ConcurrentMap<?, ?> map) {
    if (!isMapMakerInternalMap(map)) {
      return;
    }
    MapMakerInternalMap<?, ?, ?, ?> cchm = toMapMakerInternalMap(map);

    for (MapMakerInternalMap.Segment<?, ?, ?, ?> segment : cchm.segments) {
      segment.runCleanup();
      assertEquals(segment.count, segmentSize(segment));
      assertFalse(segment.isLocked());
      Map<?, ?> table = segmentTable(segment);
      assertEquals(segment.count, table.size());
      for (Entry<?, ?> entry : table.entrySet()) {
        assertThat(entry.getKey()).isNotNull();
        assertThat(entry.getValue()).isNotNull();
        assertThat(cchm.get(entry.getKey())).isEqualTo(entry.getValue());
      }
    }
  }

  static void checkEmpty(ConcurrentMap<?, ?> map) {
    checkEmpty(map.keySet());
    checkEmpty(map.values());
    checkEmpty(map.entrySet());
    assertEquals(ImmutableMap.of(), map);
    assertEquals(ImmutableMap.of().hashCode(), map.hashCode());
    assertThat(map.toString()).isEqualTo(ImmutableMap.of().toString());

    if (isMapMakerInternalMap(map)) {
      MapMakerInternalMap<?, ?, ?, ?> cchm = toMapMakerInternalMap(map);

      checkValidState(cchm);
      assertTrue(cchm.isEmpty());
      assertEquals(0, cchm.size());
      for (MapMakerInternalMap.Segment<?, ?, ?, ?> segment : cchm.segments) {
        assertEquals(0, segment.count);
        assertEquals(0, segmentSize(segment));
      }
    }
  }

  static void checkEmpty(Collection<?> collection) {
    assertTrue(collection.isEmpty());
    assertEquals(0, collection.size());
    assertFalse(collection.iterator().hasNext());
    assertThat(collection.toArray()).isEmpty();
    assertThat(collection.toArray(new Object[0])).isEmpty();
    if (collection instanceof Set) {
      new EqualsTester()
          .addEqualityGroup(ImmutableSet.of(), collection)
          .addEqualityGroup(ImmutableSet.of(""))
          .testEquals();
    } else if (collection instanceof List) {
      new EqualsTester()
          .addEqualityGroup(ImmutableList.of(), collection)
          .addEqualityGroup(ImmutableList.of(""))
          .testEquals();
    }
  }

  /* ---------------- Utility functions -------------- */

  static int segmentSize(MapMakerInternalMap.Segment<?, ?, ?, ?> segment) {
    Map<?, ?> map = segmentTable(segment);
    return map.size();
  }

  static <K, V> Map<K, V> segmentTable(Segment<K, V, ?, ?> segment) {
    AtomicReferenceArray<? extends InternalEntry<K, V, ?>> table = segment.table;
    Map<K, V> map = new LinkedHashMap<>();
    for (int i = 0; i < table.length(); i++) {
      for (InternalEntry<K, V, ?> entry = table.get(i); entry != null; entry = entry.getNext()) {
        K key = entry.getKey();
        V value = entry.getValue();
        if (key != null && value != null) {
          assertThat(map.put(key, value)).isNull();
        }
      }
    }
    return map;
  }

  @SuppressWarnings("unchecked")
  static <K, V> MapMakerInternalMap<K, V, ?, ?> makeCustomMap(MapMaker maker) {
    maker.useCustomMap = true;
    return (MapMakerInternalMap<K, V, ?, ?>) maker.makeMap();
  }

  static void warmUp(Map<Integer, Integer> map, int start, int end) {
    for (int i = start; i < end; i++) {
      map.put(i, i);
    }
  }
}
