/*
 * Copyright (C) 2007 The Guava Authors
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

import static com.google.common.collect.Lists.newArrayList;
import static com.google.common.collect.Maps.immutableEntry;
import static com.google.common.collect.testing.IteratorFeature.MODIFIABLE;
import static com.google.common.collect.testing.IteratorFeature.SUPPORTS_REMOVE;
import static com.google.common.collect.testing.IteratorFeature.SUPPORTS_SET;
import static com.google.common.truth.Truth.assertThat;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.collect.testing.IteratorTester;
import com.google.common.collect.testing.ListIteratorTester;
import com.google.common.collect.testing.features.CollectionFeature;
import com.google.common.collect.testing.features.CollectionSize;
import com.google.common.collect.testing.features.MapFeature;
import com.google.common.collect.testing.google.ListMultimapTestSuiteBuilder;
import com.google.common.collect.testing.google.TestStringListMultimapGenerator;
import com.google.common.testing.EqualsTester;
import com.google.common.testing.NullPointerTester;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.ListIterator;
import java.util.Map.Entry;
import java.util.RandomAccess;
import java.util.Set;
import junit.framework.Test;
import junit.framework.TestCase;
import junit.framework.TestSuite;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Tests for {@code LinkedListMultimap}.
 *
 * @author Mike Bostock
 */
@GwtCompatible
@NullMarked
// Truth can't support isInstanceOf for interface types under J2CL
@SuppressWarnings({"IsInstanceOfTruth", "IsNotInstanceOfTruth"})
public class LinkedListMultimapTest extends TestCase {

  @J2ktIncompatible
  @GwtIncompatible // suite
  @AndroidIncompatible // test-suite builders
  public static Test suite() {
    TestSuite suite = new TestSuite();
    suite.addTest(
        ListMultimapTestSuiteBuilder.using(
                new TestStringListMultimapGenerator() {
                  @Override
                  protected ListMultimap<String, String> create(Entry<String, String>[] entries) {
                    ListMultimap<String, String> multimap = LinkedListMultimap.create();
                    for (Entry<String, String> entry : entries) {
                      multimap.put(entry.getKey(), entry.getValue());
                    }
                    return multimap;
                  }
                })
            .named("LinkedListMultimap")
            .withFeatures(
                MapFeature.ALLOWS_NULL_KEYS,
                MapFeature.ALLOWS_NULL_VALUES,
                MapFeature.ALLOWS_ANY_NULL_QUERIES,
                MapFeature.GENERAL_PURPOSE,
                CollectionFeature.SUPPORTS_ITERATOR_REMOVE,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.KNOWN_ORDER,
                CollectionSize.ANY)
            .createTestSuite());
    suite.addTestSuite(LinkedListMultimapTest.class);
    return suite;
  }

  /** Confirm that get() returns a List that doesn't implement RandomAccess. */
  public void testGetRandomAccess() {
    Multimap<String, Integer> multimap = LinkedListMultimap.create();
    multimap.put("foo", 1);
    multimap.put("foo", 3);
    assertThat(multimap.get("foo") instanceof RandomAccess).isFalse();
    assertThat(multimap.get("bar") instanceof RandomAccess).isFalse();
  }

  /**
   * Confirm that removeAll() returns a List that implements RandomAccess, even though get()
   * doesn't.
   */
  public void testRemoveAllRandomAccess() {
    Multimap<String, Integer> multimap = LinkedListMultimap.create();
    multimap.put("foo", 1);
    multimap.put("foo", 3);
    assertThat(multimap.removeAll("foo") instanceof RandomAccess).isTrue();
    assertThat(multimap.removeAll("bar") instanceof RandomAccess).isTrue();
  }

  /**
   * Confirm that replaceValues() returns a List that implements RandomAccess, even though get()
   * doesn't.
   */
  public void testReplaceValuesRandomAccess() {
    Multimap<String, Integer> multimap = LinkedListMultimap.create();
    multimap.put("foo", 1);
    multimap.put("foo", 3);
    assertThat(multimap.replaceValues("foo", asList(2, 4)) instanceof RandomAccess).isTrue();
    assertThat(multimap.replaceValues("bar", asList(2, 4)) instanceof RandomAccess).isTrue();
  }

  public void testCreateFromMultimap() {
    Multimap<String, Integer> multimap = LinkedListMultimap.create();
    multimap.put("foo", 1);
    multimap.put("bar", 3);
    multimap.put("foo", 2);
    LinkedListMultimap<String, Integer> copy = LinkedListMultimap.create(multimap);
    assertEquals(multimap, copy);
    assertThat(copy.entries()).containsExactlyElementsIn(multimap.entries()).inOrder();
  }

  public void testCreateFromSize() {
    LinkedListMultimap<String, Integer> multimap = LinkedListMultimap.create(20);
    multimap.put("foo", 1);
    multimap.put("bar", 2);
    multimap.put("foo", 3);
    assertEquals(ImmutableList.of(1, 3), multimap.get("foo"));
  }

  public void testCreateFromIllegalSize() {
    assertThrows(IllegalArgumentException.class, () -> LinkedListMultimap.create(-20));
  }

  public void testLinkedGetAdd() {
    LinkedListMultimap<String, Integer> map = LinkedListMultimap.create();
    map.put("bar", 1);
    Collection<Integer> foos = map.get("foo");
    foos.add(2);
    foos.add(3);
    map.put("bar", 4);
    map.put("foo", 5);
    assertThat(map.toString()).isEqualTo("{bar=[1, 4], foo=[2, 3, 5]}");
    assertThat(map.entries().toString()).isEqualTo("[bar=1, foo=2, foo=3, bar=4, foo=5]");
  }

  public void testLinkedGetInsert() {
    ListMultimap<String, Integer> map = LinkedListMultimap.create();
    map.put("bar", 1);
    List<Integer> foos = map.get("foo");
    foos.add(2);
    foos.add(0, 3);
    map.put("bar", 4);
    map.put("foo", 5);
    assertThat(map.toString()).isEqualTo("{bar=[1, 4], foo=[3, 2, 5]}");
    assertThat(map.entries().toString()).isEqualTo("[bar=1, foo=3, foo=2, bar=4, foo=5]");
  }

  public void testLinkedPutInOrder() {
    Multimap<String, Integer> map = LinkedListMultimap.create();
    map.put("foo", 1);
    map.put("bar", 2);
    map.put("bar", 3);
    assertThat(map.toString()).isEqualTo("{foo=[1], bar=[2, 3]}");
    assertThat(map.entries().toString()).isEqualTo("[foo=1, bar=2, bar=3]");
  }

  public void testLinkedPutOutOfOrder() {
    Multimap<String, Integer> map = LinkedListMultimap.create();
    map.put("bar", 1);
    map.put("foo", 2);
    map.put("bar", 3);
    assertThat(map.toString()).isEqualTo("{bar=[1, 3], foo=[2]}");
    assertThat(map.entries().toString()).isEqualTo("[bar=1, foo=2, bar=3]");
  }

  public void testLinkedPutAllMultimap() {
    Multimap<String, Integer> src = LinkedListMultimap.create();
    src.put("bar", 1);
    src.put("foo", 2);
    src.put("bar", 3);
    Multimap<String, Integer> dst = LinkedListMultimap.create();
    dst.putAll(src);
    assertThat(dst.toString()).isEqualTo("{bar=[1, 3], foo=[2]}");
    assertThat(src.entries().toString()).isEqualTo("[bar=1, foo=2, bar=3]");
  }

  public void testLinkedReplaceValues() {
    Multimap<String, Integer> map = LinkedListMultimap.create();
    map.put("bar", 1);
    map.put("foo", 2);
    map.put("bar", 3);
    map.put("bar", 4);
    assertThat(map.toString()).isEqualTo("{bar=[1, 3, 4], foo=[2]}");
    map.replaceValues("bar", asList(1, 2));
    assertThat(map.entries().toString()).isEqualTo("[bar=1, foo=2, bar=2]");
    assertThat(map.toString()).isEqualTo("{bar=[1, 2], foo=[2]}");
  }

  public void testLinkedClear() {
    ListMultimap<String, Integer> map = LinkedListMultimap.create();
    map.put("foo", 1);
    map.put("foo", 2);
    map.put("bar", 3);
    List<Integer> foos = map.get("foo");
    Collection<Integer> values = map.values();
    assertEquals(asList(1, 2), foos);
    assertThat(values).containsExactly(1, 2, 3).inOrder();
    map.clear();
    assertEquals(emptyList(), foos);
    assertThat(values).isEmpty();
    assertThat(map.entries().toString()).isEqualTo("[]");
    assertThat(map.toString()).isEqualTo("{}");
  }

  public void testLinkedKeySet() {
    Multimap<String, Integer> map = LinkedListMultimap.create();
    map.put("bar", 1);
    map.put("foo", 2);
    map.put("bar", 3);
    map.put("bar", 4);
    assertThat(map.keySet().toString()).isEqualTo("[bar, foo]");
    map.keySet().remove("bar");
    assertThat(map.toString()).isEqualTo("{foo=[2]}");
  }

  public void testLinkedKeys() {
    Multimap<String, Integer> map = LinkedListMultimap.create();
    map.put("bar", 1);
    map.put("foo", 2);
    map.put("bar", 3);
    map.put("bar", 4);
    assertThat(map.entries().toString()).isEqualTo("[bar=1, foo=2, bar=3, bar=4]");
    assertThat(map.keys()).containsExactly("bar", "foo", "bar", "bar").inOrder();
    map.keys().remove("bar"); // bar is no longer the first key!
    assertThat(map.toString()).isEqualTo("{foo=[2], bar=[3, 4]}");
  }

  public void testLinkedValues() {
    Multimap<String, Integer> map = LinkedListMultimap.create();
    map.put("bar", 1);
    map.put("foo", 2);
    map.put("bar", 3);
    map.put("bar", 4);
    assertThat(map.values().toString()).isEqualTo("[1, 2, 3, 4]");
    map.values().remove(2);
    assertThat(map.toString()).isEqualTo("{bar=[1, 3, 4]}");
  }

  public void testLinkedEntries() {
    Multimap<String, Integer> map = LinkedListMultimap.create();
    map.put("bar", 1);
    map.put("foo", 2);
    map.put("bar", 3);
    Iterator<Entry<String, Integer>> entries = map.entries().iterator();
    Entry<String, Integer> entry = entries.next();
    assertThat(entry.getKey()).isEqualTo("bar");
    assertEquals(1, (int) entry.getValue());
    entry = entries.next();
    assertThat(entry.getKey()).isEqualTo("foo");
    assertEquals(2, (int) entry.getValue());
    entry.setValue(4);
    entry = entries.next();
    assertThat(entry.getKey()).isEqualTo("bar");
    assertEquals(3, (int) entry.getValue());
    assertFalse(entries.hasNext());
    entries.remove();
    assertThat(map.toString()).isEqualTo("{bar=[1], foo=[4]}");
  }

  public void testLinkedAsMapEntries() {
    Multimap<String, Integer> map = LinkedListMultimap.create();
    map.put("bar", 1);
    map.put("foo", 2);
    map.put("bar", 3);
    Iterator<Entry<String, Collection<Integer>>> entries = map.asMap().entrySet().iterator();
    Entry<String, Collection<Integer>> barEntry = entries.next();
    assertThat(barEntry.getKey()).isEqualTo("bar");
    assertThat(barEntry.getValue()).containsExactly(1, 3).inOrder();
    assertThrows(UnsupportedOperationException.class, () -> barEntry.setValue(Arrays.asList()));
    entries.remove(); // clear
    Entry<String, Collection<Integer>> fooEntry = entries.next();
    assertThat(fooEntry.getKey()).isEqualTo("foo");
    assertThat(fooEntry.getValue()).contains(2);
    assertFalse(entries.hasNext());
    assertThat(map.toString()).isEqualTo("{foo=[2]}");
  }

  public void testEntriesAfterMultimapUpdate() {
    ListMultimap<String, Integer> multimap = LinkedListMultimap.create();
    multimap.put("foo", 2);
    multimap.put("bar", 3);
    Collection<Entry<String, Integer>> entries = multimap.entries();
    Iterator<Entry<String, Integer>> iterator = entries.iterator();
    Entry<String, Integer> entrya = iterator.next();
    Entry<String, Integer> entryb = iterator.next();

    assertEquals(2, (int) multimap.get("foo").set(0, 4));
    assertFalse(multimap.containsEntry("foo", 2));
    assertTrue(multimap.containsEntry("foo", 4));
    assertTrue(multimap.containsEntry("bar", 3));
    assertEquals(4, (int) entrya.getValue());
    assertEquals(3, (int) entryb.getValue());

    assertTrue(multimap.put("foo", 5));
    assertTrue(multimap.containsEntry("foo", 5));
    assertTrue(multimap.containsEntry("foo", 4));
    assertTrue(multimap.containsEntry("bar", 3));
    assertEquals(4, (int) entrya.getValue());
    assertEquals(3, (int) entryb.getValue());
  }

  @GwtIncompatible // unreasonably slow
  public void testEntriesIteration() {
    List<Entry<String, Integer>> addItems =
        ImmutableList.of(
            immutableEntry("foo", 99), immutableEntry("foo", 88), immutableEntry("bar", 77));

    for (int startIndex : new int[] {0, 3, 5}) {
      List<Entry<String, Integer>> list =
          newArrayList(
              immutableEntry("foo", 2),
              immutableEntry("foo", 3),
              immutableEntry("bar", 4),
              immutableEntry("bar", 5),
              immutableEntry("foo", 6));
      new ListIteratorTester<Entry<String, Integer>>(
          3, addItems, ImmutableList.of(SUPPORTS_REMOVE), list, startIndex) {
        @Nullable LinkedListMultimap<String, Integer> multimap;

        @Override
        protected ListIterator<Entry<String, Integer>> newTargetIterator() {
          multimap = LinkedListMultimap.create();
          multimap.putAll("foo", asList(2, 3));
          multimap.putAll("bar", asList(4, 5));
          multimap.put("foo", 6);
          return multimap.entries().listIterator(startIndex);
        }

        @Override
        protected void verify(List<Entry<String, Integer>> elements) {
          assertEquals(elements, multimap.entries());
        }
      }.test();
    }
  }

  @GwtIncompatible // unreasonably slow
  public void testKeysIteration() {
    new IteratorTester<String>(
        6,
        MODIFIABLE,
        newArrayList("foo", "foo", "bar", "bar", "foo"),
        IteratorTester.KnownOrder.KNOWN_ORDER) {
      @Nullable Multimap<String, Integer> multimap;

      @Override
      protected Iterator<String> newTargetIterator() {
        multimap = LinkedListMultimap.create();
        multimap.putAll("foo", asList(2, 3));
        multimap.putAll("bar", asList(4, 5));
        multimap.putAll("foo", asList(6));
        return multimap.keys().iterator();
      }

      @Override
      protected void verify(List<String> elements) {
        assertEquals(elements, new ArrayList<>(multimap.keys()));
      }
    }.test();
  }

  @GwtIncompatible // unreasonably slow
  public void testValuesIteration() {
    List<Integer> addItems = ImmutableList.of(99, 88, 77);

    for (int startIndex : new int[] {0, 3, 5}) {
      new ListIteratorTester<Integer>(
          3,
          addItems,
          ImmutableList.of(SUPPORTS_REMOVE, SUPPORTS_SET),
          newArrayList(2, 3, 4, 5, 6),
          startIndex) {
        @Nullable LinkedListMultimap<String, Integer> multimap;

        @Override
        protected ListIterator<Integer> newTargetIterator() {
          multimap = LinkedListMultimap.create();
          multimap.put("bar", 2);
          multimap.putAll("foo", asList(3, 4));
          multimap.put("bar", 5);
          multimap.put("foo", 6);
          return multimap.values().listIterator(startIndex);
        }

        @Override
        protected void verify(List<Integer> elements) {
          assertEquals(elements, multimap.values());
        }
      }.test();
    }
  }

  @GwtIncompatible // unreasonably slow
  public void testKeySetIteration() {
    new IteratorTester<String>(
        6,
        MODIFIABLE,
        new LinkedHashSet<>(asList("foo", "bar", "baz", "dog", "cat")),
        IteratorTester.KnownOrder.KNOWN_ORDER) {
      @Nullable Multimap<String, Integer> multimap;

      @Override
      protected Iterator<String> newTargetIterator() {
        multimap = LinkedListMultimap.create();
        multimap.putAll("foo", asList(2, 3));
        multimap.putAll("bar", asList(4, 5));
        multimap.putAll("foo", asList(6));
        multimap.putAll("baz", asList(7, 8));
        multimap.putAll("dog", asList(9));
        multimap.putAll("bar", asList(10, 11));
        multimap.putAll("cat", asList(12, 13, 14));
        return multimap.keySet().iterator();
      }

      @Override
      protected void verify(List<String> elements) {
        assertEquals(new HashSet<>(elements), multimap.keySet());
      }
    }.test();
  }

  @GwtIncompatible // unreasonably slow
  public void testAsSetIteration() {
    Set<Entry<String, Collection<Integer>>> set =
        new LinkedHashSet<>(
            asList(
                immutableEntry("foo", asList(2, 3, 6)),
                immutableEntry("bar", asList(4, 5, 10, 11)),
                immutableEntry("baz", asList(7, 8)),
                immutableEntry("dog", asList(9)),
                immutableEntry("cat", asList(12, 13, 14))));

    new IteratorTester<Entry<String, Collection<Integer>>>(
        6, MODIFIABLE, set, IteratorTester.KnownOrder.KNOWN_ORDER) {
      @Nullable Multimap<String, Integer> multimap;

      @Override
      protected Iterator<Entry<String, Collection<Integer>>> newTargetIterator() {
        multimap = LinkedListMultimap.create();
        multimap.putAll("foo", asList(2, 3));
        multimap.putAll("bar", asList(4, 5));
        multimap.putAll("foo", asList(6));
        multimap.putAll("baz", asList(7, 8));
        multimap.putAll("dog", asList(9));
        multimap.putAll("bar", asList(10, 11));
        multimap.putAll("cat", asList(12, 13, 14));
        return multimap.asMap().entrySet().iterator();
      }

      @Override
      protected void verify(List<Entry<String, Collection<Integer>>> elements) {
        assertEquals(new HashSet<>(elements), multimap.asMap().entrySet());
      }
    }.test();
  }

  public void testEquals() {
    new EqualsTester()
        .addEqualityGroup(
            LinkedListMultimap.create(), LinkedListMultimap.create(), LinkedListMultimap.create(1))
        .testEquals();
  }

  @GwtIncompatible // reflection
  public void testNulls() throws Exception {
    NullPointerTester tester = new NullPointerTester();
    tester.testAllPublicStaticMethods(LinkedListMultimap.class);
    tester.ignore(LinkedListMultimap.class.getMethod("get", Object.class));
    tester.ignore(LinkedListMultimap.class.getMethod("removeAll", Object.class));
    tester.testAllPublicInstanceMethods(LinkedListMultimap.create());
  }
}
