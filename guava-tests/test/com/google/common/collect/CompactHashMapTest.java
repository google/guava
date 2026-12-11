/*
 * Copyright (C) 2012 The Guava Authors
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

import static com.google.common.collect.Iterables.getOnlyElement;
import static com.google.common.collect.Maps.immutableEntry;
import static com.google.common.truth.Truth.assertThat;
import static java.lang.Math.max;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.collect.testing.MapTestSuiteBuilder;
import com.google.common.collect.testing.TestStringMapGenerator;
import com.google.common.collect.testing.features.CollectionFeature;
import com.google.common.collect.testing.features.CollectionSize;
import com.google.common.collect.testing.features.MapFeature;
import com.google.common.testing.EqualsTester;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.NoSuchElementException;
import junit.framework.Test;
import junit.framework.TestCase;
import junit.framework.TestSuite;
import org.jspecify.annotations.NullUnmarked;

/**
 * Tests for {@code CompactHashMap}.
 *
 * @author Louis Wasserman
 */
@NullUnmarked
public class CompactHashMapTest extends TestCase {
  @AndroidIncompatible // test-suite builders
  public static Test suite() {
    TestSuite suite = new TestSuite();
    suite.addTest(
        MapTestSuiteBuilder.using(
                new TestStringMapGenerator() {
                  @Override
                  protected Map<String, String> create(Entry<String, String>[] entries) {
                    Map<String, String> map = CompactHashMap.create();
                    for (Entry<String, String> entry : entries) {
                      map.put(entry.getKey(), entry.getValue());
                    }
                    return map;
                  }
                })
            .named("CompactHashMap")
            .withFeatures(
                CollectionSize.ANY,
                MapFeature.GENERAL_PURPOSE,
                MapFeature.ALLOWS_NULL_KEYS,
                MapFeature.ALLOWS_NULL_VALUES,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.SUPPORTS_ITERATOR_REMOVE)
            .createTestSuite());
    suite.addTest(
        MapTestSuiteBuilder.using(
                new TestStringMapGenerator() {
                  @Override
                  protected Map<String, String> create(Entry<String, String>[] entries) {
                    CompactHashMap<String, String> map = CompactHashMap.create();
                    map.convertToHashFloodingResistantImplementation();
                    for (Entry<String, String> entry : entries) {
                      map.put(entry.getKey(), entry.getValue());
                    }
                    return map;
                  }
                })
            .named("CompactHashMap with flooding resistance")
            .withFeatures(
                CollectionSize.ANY,
                MapFeature.GENERAL_PURPOSE,
                MapFeature.ALLOWS_NULL_KEYS,
                MapFeature.ALLOWS_NULL_VALUES,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.SUPPORTS_ITERATOR_REMOVE)
            .createTestSuite());
    suite.addTestSuite(CompactHashMapTest.class);
    return suite;
  }

  public void testTrimToSize() {
    CompactHashMap<Integer, String> map = CompactHashMap.createWithExpectedSize(100);
    for (int i = 0; i < 10; i++) {
      map.put(i, Integer.toString(i));
    }
    map.trimToSize();
    assertThat(map.entries).hasLength(10);
    assertThat(map.keysAndValues).hasLength(20);
    assertEquals(10, map.size());
    for (int i = 0; i < 10; i++) {
      assertThat(map.get(i)).isEqualTo(Integer.toString(i));
    }
  }

  public void testEntrySetValueAfterRemoved() {
    CompactHashMap<Integer, String> map = CompactHashMap.create();
    map.put(1, "1");
    Entry<Integer, String> entry = getOnlyElement(map.entrySet());
    map.remove(1);
    entry.setValue("one");
    assertThat(map).containsEntry(1, "one");
  }

  public void testEntryReusingIterator() {
    CompactHashMap<String, Integer> map = CompactHashMap.create();
    map.put("a", 1);
    map.put(null, 2);
    map.put("b", null);

    Iterator<Entry<String, Integer>> itr = map.entryReusingIterator();
    assertThrows(IllegalStateException.class, itr::remove);
    List<Entry<String, Integer>> observed = new ArrayList<>();
    Entry<String, Integer> firstEntry = null;
    while (itr.hasNext()) {
      Entry<String, Integer> entry = itr.next();
      if (firstEntry == null) {
        firstEntry = entry;
      } else {
        assertThat(entry).isSameInstanceAs(firstEntry);
      }
      assertThrows(UnsupportedOperationException.class, () -> entry.setValue(99));
      observed.add(immutableEntry(entry.getKey(), entry.getValue()));
    }
    assertThat(observed)
        .containsExactly(
            immutableEntry("a", 1), immutableEntry(null, 2), immutableEntry("b", null));
    assertThrows(NoSuchElementException.class, itr::next);

    Iterator<Entry<String, Integer>> removingItr = map.entryReusingIterator();
    while (removingItr.hasNext()) {
      Entry<String, Integer> entry = removingItr.next();
      removingItr.remove();
      assertThrows(IllegalStateException.class, removingItr::remove);
      assertThrows(IllegalStateException.class, entry::getKey);
      assertThrows(IllegalStateException.class, entry::getValue);
    }
    assertThat(map).isEmpty();

    map.put("x", 10);
    Iterator<Entry<String, Integer>> cmeItr = map.entryReusingIterator();
    Entry<String, Integer> activeEntry = cmeItr.next();
    map.clear();
    assertThrows(ConcurrentModificationException.class, activeEntry::getKey);
    assertThrows(ConcurrentModificationException.class, activeEntry::getValue);
    assertThrows(ConcurrentModificationException.class, cmeItr::next);
    assertThrows(ConcurrentModificationException.class, cmeItr::remove);

    map.put("x", 10);
    map.convertToHashFloodingResistantImplementation();
    map.put("y", 20);
    Iterator<Entry<String, Integer>> delegateItr = map.entryReusingIterator();
    List<Entry<String, Integer>> delegateObserved = new ArrayList<>();
    while (delegateItr.hasNext()) {
      Entry<String, Integer> entry = delegateItr.next();
      delegateObserved.add(immutableEntry(entry.getKey(), entry.getValue()));
      delegateItr.remove();
    }
    assertThat(delegateObserved)
        .containsExactly(immutableEntry("x", 10), immutableEntry("y", 20))
        .inOrder();
    assertThat(map).isEmpty();
  }

  @J2ktIncompatible // access-order LinkedHashMap
  public void testAccessOrderLinkedHashMapKeySetIteratorRemove() {
    ListMultimap<String, Integer> multimap =
        Multimaps.newListMultimap(
            new LinkedHashMap<String, Collection<Integer>>(16, 0.75f, /* accessOrder= */ true),
            ArrayList::new);
    multimap.put("a", 1);
    multimap.put("b", 2);
    Iterator<String> itr = multimap.keySet().iterator();
    while (itr.hasNext()) {
      itr.next();
      itr.remove();
    }
    assertThat(multimap).isEmpty();
  }

  public void testAllocArraysDefault() {
    CompactHashMap<Integer, String> map = CompactHashMap.create();
    assertThat(map.needsAllocArrays()).isTrue();
    assertThat(map.entries).isNull();
    assertThat(map.keysAndValues).isNull();

    map.put(1, "1");
    assertThat(map.needsAllocArrays()).isFalse();
    assertThat(map.entries).hasLength(CompactHashing.DEFAULT_SIZE);
    assertThat(map.keysAndValues).hasLength(CompactHashing.DEFAULT_SIZE * 2);
  }

  public void testAllocArraysExpectedSize() {
    for (int i = 0; i <= CompactHashing.DEFAULT_SIZE; i++) {
      CompactHashMap<Integer, String> map = CompactHashMap.createWithExpectedSize(i);
      assertThat(map.needsAllocArrays()).isTrue();
      assertThat(map.entries).isNull();
      assertThat(map.keysAndValues).isNull();

      map.put(1, "1");
      assertThat(map.needsAllocArrays()).isFalse();
      int expectedSize = max(1, i);
      assertThat(map.entries).hasLength(expectedSize);
      assertThat(map.keysAndValues).hasLength(expectedSize * 2);
    }
  }

  public void testEquals() {
    /*
     * We get extensive testing of `equals` through the generated suite. Here, we mostly just need
     * something to prevent `PackageSanityTest` from running its automated equality checking, which
     * would call `createWithExpectedSize(1)` and `createWithExpectedSize(2)` and expect the results
     * to be non-equal. The test here also provides some very basic coverage for environments under
     * which we don't run the suite, like Android.
     *
     * (Perhaps `PackageSanityTest` should be made to automatically skip its testing on collection
     * classes.)
     */

    Map<Integer, String> map1 = CompactHashMap.create();
    map1.put(1, "one");
    map1.put(2, "two");

    Map<Integer, String> map2 = CompactHashMap.create();
    map2.put(2, "two");
    map2.put(1, "one");

    new EqualsTester()
        .addEqualityGroup(CompactHashMap.create(), ImmutableMap.of())
        .addEqualityGroup(map1, map2)
        .testEquals();
  }

  @J2ktIncompatible
  @GwtIncompatible // java.io.ObjectInputStream
  public void testDeserializeWithHugeSize() throws Exception {
    CompactHashMap<Integer, String> map = CompactHashMap.create();
    map.put(1, "1");
    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
      oos.writeObject(map);
    }
    try (ObjectInputStream ois =
        new ObjectInputStream(new ByteArrayInputStream(baos.toByteArray())) {
          @Override
          public int readInt() throws IOException {
            int unused = super.readInt();
            return Integer.MAX_VALUE;
          }
        }) {
      assertThrows(IOException.class, ois::readObject);
    }
  }
}
