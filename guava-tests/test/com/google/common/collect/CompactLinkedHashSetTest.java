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

import static com.google.common.truth.Truth.assertThat;
import static java.lang.Math.max;
import static java.util.Arrays.asList;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.collect.testing.SetTestSuiteBuilder;
import com.google.common.collect.testing.TestStringSetGenerator;
import com.google.common.collect.testing.features.CollectionFeature;
import com.google.common.collect.testing.features.CollectionSize;
import com.google.common.collect.testing.features.Feature;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Set;
import java.util.Spliterator;
import junit.framework.Test;
import junit.framework.TestCase;
import junit.framework.TestSuite;
import org.jspecify.annotations.NullUnmarked;

/**
 * Tests for CompactLinkedHashSet.
 *
 * @author Dimitris Andreou
 */
@GwtIncompatible // java.util.Arrays#copyOf(Object[], int), java.lang.reflect.Array
@NullUnmarked
public class CompactLinkedHashSetTest extends TestCase {
  @AndroidIncompatible // test-suite builders
  public static Test suite() {
    List<Feature<?>> allFeatures =
        Arrays.asList(
            CollectionSize.ANY,
            CollectionFeature.ALLOWS_NULL_VALUES,
            CollectionFeature.FAILS_FAST_ON_CONCURRENT_MODIFICATION,
            CollectionFeature.GENERAL_PURPOSE,
            CollectionFeature.REMOVE_OPERATIONS,
            CollectionFeature.SERIALIZABLE,
            CollectionFeature.KNOWN_ORDER,
            CollectionFeature.SUPPORTS_ADD,
            CollectionFeature.SUPPORTS_REMOVE);

    TestSuite suite = new TestSuite();
    suite.addTestSuite(CompactLinkedHashSetTest.class);
    suite.addTest(
        SetTestSuiteBuilder.using(
                new TestStringSetGenerator() {
                  @Override
                  protected Set<String> create(String[] elements) {
                    return CompactLinkedHashSet.create(asList(elements));
                  }
                })
            .named("CompactLinkedHashSet")
            .withFeatures(allFeatures)
            .createTestSuite());
    suite.addTest(
        SetTestSuiteBuilder.using(
                new TestStringSetGenerator() {
                  @Override
                  protected Set<String> create(String[] elements) {
                    CompactLinkedHashSet<String> set = CompactLinkedHashSet.create();
                    set.add("dummyFirst");
                    set.add("dummySecond");
                    Collections.addAll(set, elements);
                    set.remove("dummyFirst");
                    set.remove("dummySecond");
                    return set;
                  }
                })
            .named("CompactLinkedHashSet with links allocated")
            .withFeatures(allFeatures)
            .createTestSuite());
    suite.addTest(
        SetTestSuiteBuilder.using(
                new TestStringSetGenerator() {
                  @Override
                  protected Set<String> create(String[] elements) {
                    CompactLinkedHashSet<String> set = CompactLinkedHashSet.create();
                    set.convertToHashFloodingResistantImplementation();
                    Collections.addAll(set, elements);
                    return set;
                  }
                })
            .named("CompactLinkedHashSet with flooding protection")
            .withFeatures(allFeatures)
            .createTestSuite());
    return suite;
  }

  public void testAllocArraysDefault() {
    CompactLinkedHashSet<Integer> set = CompactLinkedHashSet.create();
    assertThat(set.needsAllocArrays()).isTrue();
    assertThat(set.elements).isNull();
    assertThat(set.links).isNull();

    set.add(1);
    assertThat(set.needsAllocArrays()).isFalse();
    assertThat(set.elements).hasLength(CompactHashing.DEFAULT_SIZE);
    assertThat(set.links).isNull();
  }

  public void testAllocArraysExpectedSize() {
    for (int i = 0; i <= CompactHashing.DEFAULT_SIZE; i++) {
      CompactLinkedHashSet<Integer> set = CompactLinkedHashSet.createWithExpectedSize(i);
      assertThat(set.needsAllocArrays()).isTrue();
      assertThat(set.elements).isNull();
      assertThat(set.links).isNull();

      set.add(1);
      assertThat(set.needsAllocArrays()).isFalse();
      int expectedSize = max(1, i);
      assertThat(set.elements).hasLength(expectedSize);
      assertThat(set.links).isNull();
    }
  }

  public void testLazyLinksAndResetOnClear() {
    CompactLinkedHashSet<Integer> set = CompactLinkedHashSet.create();
    set.add(1);
    set.add(4);
    set.add(3);
    assertThat(set.links).isNull();

    // Removing the last inserted element keeps dense insertion order without allocating links.
    set.remove(3);
    assertThat(set.links).isNull();
    assertThat(set).containsExactly(1, 4).inOrder();

    // Removing an earlier element lazily initializes links.
    set.add(2);
    set.remove(1);
    assertThat(set.links).hasLength(CompactHashing.DEFAULT_SIZE);
    assertThat(set).containsExactly(4, 2).inOrder();

    // clear() releases links.
    set.clear();
    assertThat(set.links).isNull();
    set.add(5);
    set.add(6);
    assertThat(set.links).isNull();
    assertThat(set).containsExactly(5, 6).inOrder();
  }

  public void testLazyLinksResizeAndTrimToEmpty() {
    CompactLinkedHashSet<Integer> set = CompactLinkedHashSet.createWithExpectedSize(8);
    for (int i = 0; i < 8; i++) {
      set.add(i);
    }
    assertThat(set.links).isNull();

    // Non-tail removal allocates links, then growth resizes links alongside elements.
    set.remove(0);
    assertThat(set.links).hasLength(8);
    for (int i = 8; i < 32; i++) {
      set.add(i);
    }
    assertThat(set.elements.length).isAtLeast(31);
    assertThat(set.links).hasLength(set.elements.length);
    assertThat(set)
        .containsExactlyElementsIn(
            ContiguousSet.create(Range.closedOpen(1, 32), DiscreteDomain.integers()))
        .inOrder();

    // Shrinking via trimToSize() resizes links, and trimming an empty set releases links.
    for (int i = 1; i < 20; i++) {
      set.remove(i);
    }
    set.trimToSize();
    assertThat(set.links).hasLength(12);
    assertThat(set)
        .containsExactlyElementsIn(
            ContiguousSet.create(Range.closedOpen(20, 32), DiscreteDomain.integers()))
        .inOrder();

    for (int i = 20; i < 32; i++) {
      set.remove(i);
    }
    set.trimToSize();
    assertThat(set.links).isNull();
    assertThat(set).isEmpty();

    // Re-inserting after trimming to empty grows from capacity 0 without allocating links.
    set.add(100);
    set.add(101);
    assertThat(set.links).isNull();
    assertThat(set).containsExactly(100, 101).inOrder();
    set.remove(100);
    assertThat(set.links).isNotNull();
    assertThat(set).containsExactly(101).inOrder();
  }

  public void testConvertToHashFloodingResistantPreservesOrderAndClearsLinks() {
    CompactLinkedHashSet<Integer> set = CompactLinkedHashSet.create();
    set.add(1);
    set.add(2);
    set.add(3);
    set.remove(1);
    assertThat(set.links).isNotNull();

    set.convertToHashFloodingResistantImplementation();
    assertThat(set.isUsingHashFloodingResistance()).isTrue();
    assertThat(set.links).isNull();
    assertThat(set).containsExactly(2, 3).inOrder();
  }

  public void testSpliteratorLateBindingAndFailFast() {
    CompactLinkedHashSet<String> set = CompactLinkedHashSet.create();
    Spliterator<String> emptySpliterator = set.spliterator();
    set.add("a");
    List<String> collected = new ArrayList<>();
    emptySpliterator.forEachRemaining(collected::add);
    assertThat(collected).containsExactly("a");

    CompactLinkedHashSet<String> deferred = CompactLinkedHashSet.create("a", "b", "c");
    assertThat(deferred.links).isNull();
    Spliterator<String> deferredSpliterator = deferred.spliterator();
    deferred.remove("a");
    List<String> deferredCollected = new ArrayList<>();
    deferredSpliterator.forEachRemaining(deferredCollected::add);
    assertThat(deferredCollected).containsExactly("b", "c").inOrder();

    CompactLinkedHashSet<String> populated = CompactLinkedHashSet.create("a", "b", "c");
    assertThat(populated.links).isNull();
    Spliterator<String> spliterator = populated.spliterator();
    List<String> seen = new ArrayList<>();
    assertTrue(spliterator.tryAdvance(seen::add));
    assertThat(seen).containsExactly("a");
    populated.remove("a");
    assertThrows(
        ConcurrentModificationException.class, () -> spliterator.forEachRemaining(seen::add));
  }
}
