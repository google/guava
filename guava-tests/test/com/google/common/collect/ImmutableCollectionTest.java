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

import static com.google.common.collect.Maps.immutableEntry;
import static com.google.common.truth.Truth.assertThat;
import static java.util.Arrays.asList;
import static org.junit.Assert.assertEquals;

import java.util.List;
import org.jspecify.annotations.NullUnmarked;
import org.junit.Test;

/**
 * Tests for {@code ImmutableCollection}.
 *
 * @author Louis Wasserman
 */
@NullUnmarked
public class ImmutableCollectionTest {
  @Test
  public void testCapacityExpansion() {
    assertEquals(1, ImmutableCollection.Builder.expandedCapacity(0, 1));
    assertEquals(2, ImmutableCollection.Builder.expandedCapacity(0, 2));
    assertEquals(2, ImmutableCollection.Builder.expandedCapacity(1, 2));
    assertEquals(
        Integer.MAX_VALUE, ImmutableCollection.Builder.expandedCapacity(0, Integer.MAX_VALUE));
    assertEquals(
        Integer.MAX_VALUE, ImmutableCollection.Builder.expandedCapacity(1, Integer.MAX_VALUE));
    assertEquals(
        Integer.MAX_VALUE,
        ImmutableCollection.Builder.expandedCapacity(Integer.MAX_VALUE - 1, Integer.MAX_VALUE));

    assertEquals(13, ImmutableCollection.Builder.expandedCapacity(8, 9));
  }

  @Test
  public void testToArray_exactObjectArrayAndDefensiveCopy() {
    Object[] empty = ImmutableList.of().toArray();
    assertThat(empty.getClass()).isEqualTo(Object[].class);
    assertThat(empty).isEmpty();
    for (ImmutableCollection<?> c :
        asList(
            ImmutableList.of(),
            ImmutableSet.of(),
            ImmutableSortedSet.of(),
            ImmutableMap.of().keySet(),
            ImmutableMap.of().values(),
            ImmutableMap.of().entrySet(),
            ImmutableListMultimap.of().values(),
            ImmutableMultiset.of())) {
      assertThat(c.toArray()).isSameInstanceAs(empty);
    }

    assertToArray(ImmutableList.of("a"), asList("a"));
    assertToArray(ImmutableSet.of("a"), asList("a"));
    assertToArray(ImmutableSortedSet.of("a"), asList("a"));
    assertToArray(ImmutableList.of("a", "b", "c"), asList("a", "b", "c"));
    assertToArray(
        ImmutableList.builderWithExpectedSize(10).add("a", "b").build(), asList("a", "b"));
    assertToArray(ImmutableList.copyOf(new String[] {"a", "b"}), asList("a", "b"));
    assertToArray(ImmutableList.sortedCopyOf(asList("b", "a")), asList("a", "b"));
    assertToArray(ImmutableSet.of("a", "b", "c"), asList("a", "b", "c"));
    assertToArray(ImmutableSet.builderWithExpectedSize(10).add("a", "b").build(), asList("a", "b"));
    assertToArray(ImmutableSet.copyOf(new String[] {"a", "b"}), asList("a", "b"));
    assertToArray(ImmutableSortedSet.of("b", "a"), asList("a", "b"));
    assertToArray(ImmutableSortedSet.copyOf(new String[] {"b", "a"}), asList("a", "b"));
    assertToArray(ImmutableSet.of("a", "b").asList(), asList("a", "b"));
    assertToArray(ImmutableSortedSet.of("b", "a").asList(), asList("a", "b"));
    assertToArray(ImmutableSortedSet.copyOf(new String[] {"b", "a"}).asList(), asList("a", "b"));
    assertToArray(ImmutableList.of("a", "b", "c").subList(1, 2), asList("b"));
    assertToArray(ImmutableList.of("a", "b", "c", "d").subList(1, 3), asList("b", "c"));
    assertToArray(
        ImmutableList.copyOf(new String[] {"a", "b", "c", "d"}).subList(1, 3), asList("b", "c"));
    assertToArray(
        ImmutableList.of("a", "b", "c", "d", "e").subList(1, 4).subList(1, 3), asList("c", "d"));
    assertToArray(ImmutableList.of("a", "b", "c").reverse(), asList("c", "b", "a"));
    assertToArray(ImmutableList.of("a", "b", "c", "d").reverse().subList(1, 3), asList("c", "b"));
    assertToArray(ImmutableMap.of("k1", "v1").keySet(), asList("k1"));
    assertToArray(ImmutableMap.of("k1", "v1").values(), asList("v1"));
    assertToArray(ImmutableMap.of("k1", "v1").entrySet(), asList(immutableEntry("k1", "v1")));
    assertToArray(ImmutableMap.of("k1", "v1", "k2", "v2").keySet(), asList("k1", "k2"));
    assertToArray(ImmutableMap.of("k1", "v1", "k2", "v2").values(), asList("v1", "v2"));
    assertToArray(
        ImmutableMap.of("k1", "v1", "k2", "v2").entrySet(),
        asList(immutableEntry("k1", "v1"), immutableEntry("k2", "v2")));
    assertToArray(ImmutableListMultimap.of("k", "v1", "k", "v2").values(), asList("v1", "v2"));
    assertToArray(ImmutableMultiset.of("a", "a", "b"), asList("a", "a", "b"));
  }

  private static void assertToArray(ImmutableCollection<?> collection, List<?> expected) {
    Object[] array = collection.toArray();
    assertThat(array.getClass()).isEqualTo(Object[].class);
    assertThat(asList(array)).containsExactlyElementsIn(expected).inOrder();
    array[0] = new Object();
    assertThat(asList(collection.toArray())).containsExactlyElementsIn(expected).inOrder();
  }
}
