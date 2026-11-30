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

import static com.google.common.base.Preconditions.checkState;
import static com.google.common.collect.Maps.immutableEntry;
import static com.google.common.truth.Truth.assertThat;
import static java.lang.Math.max;
import static org.junit.Assert.assertThrows;

import com.google.common.collect.testing.MapTestSuiteBuilder;
import com.google.common.collect.testing.TestStringMapGenerator;
import com.google.common.collect.testing.features.CollectionFeature;
import com.google.common.collect.testing.features.CollectionSize;
import com.google.common.collect.testing.features.MapFeature;
import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Spliterator;
import junit.framework.Test;
import junit.framework.TestCase;
import junit.framework.TestSuite;
import org.jspecify.annotations.NullUnmarked;

/**
 * Tests for {@code CompactLinkedHashMap}.
 *
 * @author Louis Wasserman
 */
@NullUnmarked
public class CompactLinkedHashMapTest extends TestCase {
  @AndroidIncompatible // test-suite builders
  public static Test suite() {
    TestSuite suite = new TestSuite();
    suite.addTest(
        MapTestSuiteBuilder.using(
                new TestStringMapGenerator() {
                  @Override
                  protected Map<String, String> create(Entry<String, String>[] entries) {
                    Map<String, String> map = CompactLinkedHashMap.create();
                    for (Entry<String, String> entry : entries) {
                      map.put(entry.getKey(), entry.getValue());
                    }
                    return map;
                  }
                })
            .named("CompactLinkedHashMap")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SUPPORTS_ITERATOR_REMOVE,
                MapFeature.GENERAL_PURPOSE,
                MapFeature.ALLOWS_NULL_KEYS,
                MapFeature.ALLOWS_NULL_VALUES,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.KNOWN_ORDER)
            .createTestSuite());
    suite.addTest(
        MapTestSuiteBuilder.using(
                new TestStringMapGenerator() {
                  @Override
                  protected Map<String, String> create(Entry<String, String>[] entries) {
                    CompactLinkedHashMap<String, String> map = CompactLinkedHashMap.create();
                    // Add two dummies so removing dummyFirst is non-tail even when entries is
                    // empty.
                    map.put("dummyFirst", "dummyFirstValue");
                    map.put("dummySecond", "dummySecondValue");
                    for (Entry<String, String> entry : entries) {
                      map.put(entry.getKey(), entry.getValue());
                    }
                    map.remove("dummyFirst");
                    map.remove("dummySecond");
                    checkState(map.links != null);
                    return map;
                  }
                })
            .named("CompactLinkedHashMap with links allocated")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SUPPORTS_ITERATOR_REMOVE,
                MapFeature.GENERAL_PURPOSE,
                MapFeature.ALLOWS_NULL_KEYS,
                MapFeature.ALLOWS_NULL_VALUES,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.KNOWN_ORDER)
            .createTestSuite());
    suite.addTest(
        MapTestSuiteBuilder.using(
                new TestStringMapGenerator() {
                  @Override
                  protected Map<String, String> create(Entry<String, String>[] entries) {
                    CompactLinkedHashMap<String, String> map = CompactLinkedHashMap.create();
                    map.convertToHashFloodingResistantImplementation();
                    for (Entry<String, String> entry : entries) {
                      map.put(entry.getKey(), entry.getValue());
                    }
                    return map;
                  }
                })
            .named("CompactLinkedHashMap with flooding resistance")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SUPPORTS_ITERATOR_REMOVE,
                MapFeature.GENERAL_PURPOSE,
                MapFeature.ALLOWS_NULL_KEYS,
                MapFeature.ALLOWS_NULL_VALUES,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.KNOWN_ORDER)
            .createTestSuite());
    suite.addTestSuite(CompactLinkedHashMapTest.class);
    return suite;
  }

  public void testInsertionOrder() {
    Map<Integer, String> map = CompactLinkedHashMap.create();
    map.put(1, "a");
    map.put(4, "b");
    map.put(3, "d");
    map.put(2, "c");
    testHasMapEntriesInOrder(map, 1, "a", 4, "b", 3, "d", 2, "c");
  }

  public void testInsertionOrderAfterPutKeyTwice() {
    Map<Integer, String> map = CompactLinkedHashMap.create();
    map.put(1, "a");
    map.put(4, "b");
    map.put(3, "d");
    map.put(2, "c");
    map.put(1, "e");
    testHasMapEntriesInOrder(map, 1, "e", 4, "b", 3, "d", 2, "c");
  }

  public void testInsertionOrderAfterRemoveFirstEntry() {
    Map<Integer, String> map = CompactLinkedHashMap.create();
    map.put(1, "a");
    map.put(4, "b");
    map.put(3, "d");
    map.put(2, "c");
    map.remove(1);
    testHasMapEntriesInOrder(map, 4, "b", 3, "d", 2, "c");
  }

  public void testInsertionOrderAfterRemoveMiddleEntry() {
    Map<Integer, String> map = CompactLinkedHashMap.create();
    map.put(1, "a");
    map.put(4, "b");
    map.put(3, "d");
    map.put(2, "c");
    map.remove(4);
    testHasMapEntriesInOrder(map, 1, "a", 3, "d", 2, "c");
  }

  public void testInsertionOrderAfterRemoveLastEntry() {
    Map<Integer, String> map = CompactLinkedHashMap.create();
    map.put(1, "a");
    map.put(4, "b");
    map.put(3, "d");
    map.put(2, "c");
    map.remove(2);
    testHasMapEntriesInOrder(map, 1, "a", 4, "b", 3, "d");
  }

  public void testTrimToSize() {
    CompactLinkedHashMap<Integer, String> map = CompactLinkedHashMap.createWithExpectedSize(100);
    map.put(1, "a");
    map.put(4, "b");
    map.put(3, "d");
    map.put(2, "c");
    map.trimToSize();
    assertThat(map.entries).hasLength(4);
    assertThat(map.keysAndValues).hasLength(8);
    assertThat(map.links).isNull();
    assertEquals(4, map.size());
    testHasMapEntriesInOrder(map, 1, "a", 4, "b", 3, "d", 2, "c");

    map.remove(4);
    assertThat(map.links).hasLength(4);
    map.trimToSize();
    assertThat(map.links).hasLength(3);
    testHasMapEntriesInOrder(map, 1, "a", 3, "d", 2, "c");
  }

  public void testLazyLinksAndResetOnClear() {
    CompactLinkedHashMap<Integer, String> map = CompactLinkedHashMap.create();
    map.put(1, "a");
    map.put(2, "b");
    map.put(3, "c");
    assertThat(map.links).isNull();

    // Removing the last inserted entry preserves dense insertion order without allocating links.
    map.remove(3);
    assertThat(map.links).isNull();
    testHasMapEntriesInOrder(map, 1, "a", 2, "b");

    // Removing a non-tail entry lazily initializes links.
    map.put(4, "d");
    map.remove(1);
    assertThat(map.links).hasLength(CompactHashing.DEFAULT_SIZE);
    testHasMapEntriesInOrder(map, 2, "b", 4, "d");

    // clear() releases links back to the unlinked fast path.
    map.clear();
    assertThat(map.links).isNull();
    map.put(5, "e");
    map.put(6, "f");
    assertThat(map.links).isNull();
    testHasMapEntriesInOrder(map, 5, "e", 6, "f");
  }

  public void testAccessOrderLastEntryWithoutLinksStaysUnlinkedAndFailsFast() {
    CompactLinkedHashMap<Integer, String> map =
        new CompactLinkedHashMap<>(/* expectedSize= */ 4, /* accessOrder= */ true);
    map.put(1, "a");
    map.put(2, "b");
    map.put(3, "c");
    Iterator<Integer> it = map.keySet().iterator();

    assertThat(map.get(3)).isEqualTo("c");

    assertThat(map.links).isNull();
    assertThrows(ConcurrentModificationException.class, it::next);
    testHasMapEntriesInOrder(map, 1, "a", 2, "b", 3, "c");
  }

  public void testAccessOrderNonTailGetAllocatesLinksAndMovesToEnd() {
    CompactLinkedHashMap<Integer, String> map =
        new CompactLinkedHashMap<>(/* expectedSize= */ 4, /* accessOrder= */ true);
    map.put(1, "a");
    map.put(2, "b");
    map.put(3, "c");
    assertThat(map.links).isNull();

    assertThat(map.get(1)).isEqualTo("a");

    assertThat(map.links).hasLength(4);
    testHasMapEntriesInOrder(map, 2, "b", 3, "c", 1, "a");
  }

  public void testAccessOrderLastEntryWithLinksPreservesOrderAndFailsFast() {
    CompactLinkedHashMap<Integer, String> map =
        new CompactLinkedHashMap<>(/* expectedSize= */ 4, /* accessOrder= */ true);
    map.put(1, "a");
    map.put(2, "b");
    map.put(3, "c");
    assertThat(map.get(1)).isEqualTo("a");
    assertThat(map.links).hasLength(4);
    Iterator<Integer> it = map.keySet().iterator();

    assertThat(map.get(1)).isEqualTo("a");

    assertThrows(ConcurrentModificationException.class, it::next);
    testHasMapEntriesInOrder(map, 2, "b", 3, "c", 1, "a");
  }

  public void testAccessOrderPutExistingNonTailKeyAllocatesLinksAndMovesToEnd() {
    CompactLinkedHashMap<Integer, String> map =
        new CompactLinkedHashMap<>(/* expectedSize= */ 4, /* accessOrder= */ true);
    map.put(1, "a");
    map.put(2, "b");
    map.put(3, "c");
    assertThat(map.links).isNull();

    assertThat(map.put(1, "a2")).isEqualTo("a");

    assertThat(map.links).hasLength(4);
    testHasMapEntriesInOrder(map, 2, "b", 3, "c", 1, "a2");
  }

  public void testAccessOrderPutExistingKeyWithLinksMovesToEnd() {
    CompactLinkedHashMap<Integer, String> map =
        new CompactLinkedHashMap<>(/* expectedSize= */ 4, /* accessOrder= */ true);
    map.put(1, "a");
    map.put(2, "b");
    map.put(3, "c");
    assertThat(map.get(1)).isEqualTo("a");
    assertThat(map.links).hasLength(4);

    assertThat(map.put(2, "b2")).isEqualTo("b");

    testHasMapEntriesInOrder(map, 3, "c", 1, "a", 2, "b2");
  }

  public void testLazyLinksResizeAcrossGrowth() {
    CompactLinkedHashMap<Integer, Integer> map = CompactLinkedHashMap.createWithExpectedSize(8);
    for (int i = 0; i < 8; i++) {
      map.put(i, i);
    }
    assertThat(map.links).isNull();

    map.remove(0);
    assertThat(map.links).hasLength(8);
    for (int i = 8; i < 32; i++) {
      map.put(i, i);
    }

    assertThat(map.entries.length).isAtLeast(31);
    assertThat(map.links).hasLength(map.entries.length);
    assertThat(map.keySet())
        .containsExactlyElementsIn(
            ContiguousSet.create(Range.closedOpen(1, 32), DiscreteDomain.integers()))
        .inOrder();
  }

  public void testLazyLinksTrimToEmptyReleasesLinksAndAllowsRegrowth() {
    CompactLinkedHashMap<Integer, Integer> map = CompactLinkedHashMap.createWithExpectedSize(8);
    for (int i = 0; i < 8; i++) {
      map.put(i, i);
    }
    for (int i = 0; i < 8; i++) {
      map.remove(i);
    }
    assertThat(map.links).isNotNull();

    map.trimToSize();
    assertThat(map.links).isNull();
    assertThat(map).isEmpty();

    // Re-inserting after trimming to empty grows from capacity 0 without allocating links.
    map.put(100, 100);
    map.put(101, 101);
    assertThat(map.links).isNull();
    testHasMapEntriesInOrder(map, 100, 100, 101, 101);

    map.remove(100);
    assertThat(map.links).isNotNull();
    testHasMapEntriesInOrder(map, 101, 101);
  }

  public void testConvertToHashFloodingResistantDenseInsertionOrder() {
    CompactLinkedHashMap<Integer, String> map = CompactLinkedHashMap.create();
    map.put(1, "a");
    map.put(2, "b");
    map.put(3, "c");
    assertThat(map.links).isNull();

    map.convertToHashFloodingResistantImplementation();

    assertThat(map.delegateOrNull()).isNotNull();
    assertThat(map.links).isNull();
    testHasMapEntriesInOrder(map, 1, "a", 2, "b", 3, "c");
  }

  public void testConvertToHashFloodingResistantLinkedInsertionOrder() {
    CompactLinkedHashMap<Integer, String> map = CompactLinkedHashMap.create();
    map.put(1, "a");
    map.put(2, "b");
    map.put(3, "c");
    map.remove(1);
    assertThat(map.links).isNotNull();

    map.convertToHashFloodingResistantImplementation();

    assertThat(map.delegateOrNull()).isNotNull();
    assertThat(map.links).isNull();
    testHasMapEntriesInOrder(map, 2, "b", 3, "c");
  }

  public void testConvertToHashFloodingResistantDenseAccessOrder() {
    CompactLinkedHashMap<Integer, String> map =
        new CompactLinkedHashMap<>(/* expectedSize= */ 4, /* accessOrder= */ true);
    map.put(1, "a");
    map.put(2, "b");
    map.put(3, "c");
    assertThat(map.links).isNull();

    map.convertToHashFloodingResistantImplementation();

    assertThat(map.delegateOrNull()).isNotNull();
    assertThat(map.links).isNull();
    testHasMapEntriesInOrder(map, 1, "a", 2, "b", 3, "c");
    assertThat(map.get(1)).isEqualTo("a");
    testHasMapEntriesInOrder(map, 2, "b", 3, "c", 1, "a");
  }

  public void testConvertToHashFloodingResistantLinkedAccessOrder() {
    CompactLinkedHashMap<Integer, String> map =
        new CompactLinkedHashMap<>(/* expectedSize= */ 4, /* accessOrder= */ true);
    map.put(1, "a");
    map.put(2, "b");
    map.put(3, "c");
    assertThat(map.get(1)).isEqualTo("a");
    assertThat(map.links).isNotNull();

    map.convertToHashFloodingResistantImplementation();

    assertThat(map.delegateOrNull()).isNotNull();
    assertThat(map.links).isNull();
    testHasMapEntriesInOrder(map, 2, "b", 3, "c", 1, "a");
    assertThat(map.get(2)).isEqualTo("b");
    testHasMapEntriesInOrder(map, 3, "c", 1, "a", 2, "b");
  }

  public void testViewSpliteratorsLateBindingFromEmpty() {
    CompactLinkedHashMap<Integer, String> map = CompactLinkedHashMap.create();
    Spliterator<Integer> keySpliterator = map.keySet().spliterator();
    Spliterator<String> valueSpliterator = map.values().spliterator();
    Spliterator<Entry<Integer, String>> entrySpliterator = map.entrySet().spliterator();

    map.put(1, "a");

    List<Integer> keys = new ArrayList<>();
    List<String> values = new ArrayList<>();
    List<Entry<Integer, String>> entries = new ArrayList<>();
    keySpliterator.forEachRemaining(keys::add);
    valueSpliterator.forEachRemaining(values::add);
    entrySpliterator.forEachRemaining(entries::add);
    assertThat(keys).containsExactly(1);
    assertThat(values).containsExactly("a");
    assertThat(entries).containsExactly(immutableEntry(1, "a"));
  }

  public void testViewSpliteratorsLateBindingAcrossLinkAllocation() {
    CompactLinkedHashMap<Integer, String> map = CompactLinkedHashMap.create();
    map.put(1, "a");
    map.put(2, "b");
    map.put(3, "c");
    assertThat(map.links).isNull();

    Spliterator<Integer> keySpliterator = map.keySet().spliterator();
    Spliterator<String> valueSpliterator = map.values().spliterator();
    Spliterator<Entry<Integer, String>> entrySpliterator = map.entrySet().spliterator();

    map.remove(1);
    assertThat(map.links).isNotNull();

    List<Integer> keys = new ArrayList<>();
    List<String> values = new ArrayList<>();
    List<Entry<Integer, String>> entries = new ArrayList<>();
    keySpliterator.forEachRemaining(keys::add);
    valueSpliterator.forEachRemaining(values::add);
    entrySpliterator.forEachRemaining(entries::add);
    assertThat(keys).containsExactly(2, 3).inOrder();
    assertThat(values).containsExactly("b", "c").inOrder();
    assertThat(entries).containsExactly(immutableEntry(2, "b"), immutableEntry(3, "c")).inOrder();
  }

  public void testViewSpliteratorsFailFastAfterLinkAllocation() {
    CompactLinkedHashMap<Integer, String> map = CompactLinkedHashMap.create();
    map.put(1, "a");
    map.put(2, "b");
    map.put(3, "c");
    assertThat(map.links).isNull();

    Spliterator<Integer> keySpliterator = map.keySet().spliterator();
    Spliterator<String> valueSpliterator = map.values().spliterator();
    Spliterator<Entry<Integer, String>> entrySpliterator = map.entrySet().spliterator();

    List<Integer> keys = new ArrayList<>();
    List<String> values = new ArrayList<>();
    List<Entry<Integer, String>> entries = new ArrayList<>();
    assertThat(keySpliterator.tryAdvance(keys::add)).isTrue();
    assertThat(valueSpliterator.tryAdvance(values::add)).isTrue();
    assertThat(entrySpliterator.tryAdvance(entries::add)).isTrue();
    assertThat(keys).containsExactly(1);
    assertThat(values).containsExactly("a");
    assertThat(entries).containsExactly(immutableEntry(1, "a"));

    map.remove(1);
    assertThat(map.links).isNotNull();

    assertThrows(
        ConcurrentModificationException.class, () -> keySpliterator.forEachRemaining(keys::add));
    assertThrows(
        ConcurrentModificationException.class,
        () -> valueSpliterator.forEachRemaining(values::add));
    assertThrows(
        ConcurrentModificationException.class,
        () -> entrySpliterator.forEachRemaining(entries::add));
  }

  private static void testHasMapEntriesInOrder(Map<?, ?> map, Object... alternatingKeysAndValues) {
    List<? extends Entry<?, ?>> entries = new ArrayList<>(map.entrySet());
    List<Object> keys = new ArrayList<>(map.keySet());
    List<Object> values = new ArrayList<>(map.values());
    assertThat(alternatingKeysAndValues).hasLength(2 * entries.size());
    assertThat(alternatingKeysAndValues).hasLength(2 * keys.size());
    assertThat(alternatingKeysAndValues).hasLength(2 * values.size());
    for (int i = 0; i < map.size(); i++) {
      Object expectedKey = alternatingKeysAndValues[2 * i];
      Object expectedValue = alternatingKeysAndValues[2 * i + 1];
      Entry<Object, Object> expectedEntry = immutableEntry(expectedKey, expectedValue);
      assertEquals(expectedEntry, entries.get(i));
      assertEquals(expectedKey, keys.get(i));
      assertEquals(expectedValue, values.get(i));
    }
  }

  public void testAllocArraysDefault() {
    CompactLinkedHashMap<Integer, String> map = CompactLinkedHashMap.create();
    assertThat(map.needsAllocArrays()).isTrue();
    assertThat(map.entries).isNull();
    assertThat(map.keysAndValues).isNull();
    assertThat(map.links).isNull();

    map.put(1, Integer.toString(1));
    assertThat(map.needsAllocArrays()).isFalse();
    assertThat(map.entries).hasLength(CompactHashing.DEFAULT_SIZE);
    assertThat(map.keysAndValues).hasLength(CompactHashing.DEFAULT_SIZE * 2);
    assertThat(map.links).isNull();
  }

  public void testAllocArraysExpectedSize() {
    for (int i = 0; i <= CompactHashing.DEFAULT_SIZE; i++) {
      CompactLinkedHashMap<Integer, String> map = CompactLinkedHashMap.createWithExpectedSize(i);
      assertThat(map.needsAllocArrays()).isTrue();
      assertThat(map.entries).isNull();
      assertThat(map.keysAndValues).isNull();
      assertThat(map.links).isNull();

      map.put(1, Integer.toString(1));
      assertThat(map.needsAllocArrays()).isFalse();
      int expectedSize = max(1, i);
      assertThat(map.entries).hasLength(expectedSize);
      assertThat(map.keysAndValues).hasLength(expectedSize * 2);
      assertThat(map.links).isNull();
    }
  }
}
