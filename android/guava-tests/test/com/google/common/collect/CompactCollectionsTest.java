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

import static com.google.common.truth.Truth.assertThat;
import static java.util.Arrays.asList;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.base.Supplier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.junit.Test;

/**
 * Cross-platform unit tests for {@link CompactHashMap}, {@link CompactHashSet}, {@link
 * CompactLinkedHashMap}, and {@link CompactLinkedHashSet}.
 */
@GwtCompatible
public class CompactCollectionsTest {

  @Test
  public void testCompactHashMapFactories() {
    CompactHashMap<String, Integer> map = CompactHashMap.create();
    assertThat(map).isEmpty();
    map.put("a", 1);
    assertThat(map).containsExactly("a", 1);

    CompactHashMap<String, Integer> zero = CompactHashMap.createWithExpectedSize(0);
    assertThat(zero).isEmpty();
    zero.put("b", 2);
    assertThat(zero).containsExactly("b", 2);

    CompactHashMap<String, Integer> ten = CompactHashMap.createWithExpectedSize(10);
    assertThat(ten).isEmpty();
    ten.put("c", 3);
    assertThat(ten).containsExactly("c", 3);

    assertThrows(IllegalArgumentException.class, () -> CompactHashMap.createWithExpectedSize(-1));
  }

  @Test
  public void testCompactHashSetFactories() {
    CompactHashSet<String> set = CompactHashSet.create();
    assertThat(set).isEmpty();
    set.add("a");
    assertThat(set).containsExactly("a");

    CompactHashSet<String> zero = CompactHashSet.createWithExpectedSize(0);
    assertThat(zero).isEmpty();
    zero.add("b");
    assertThat(zero).containsExactly("b");

    CompactHashSet<String> ten = CompactHashSet.createWithExpectedSize(10);
    assertThat(ten).isEmpty();
    ten.add("c");
    assertThat(ten).containsExactly("c");

    assertThat(CompactHashSet.create(asList("x", "y", "x"))).containsExactly("x", "y").inOrder();
    assertThat(CompactHashSet.create("p", "q", "p")).containsExactly("p", "q").inOrder();

    assertThrows(IllegalArgumentException.class, () -> CompactHashSet.createWithExpectedSize(-1));
  }

  @Test
  public void testCompactLinkedHashSetFactories() {
    CompactLinkedHashSet<String> set = CompactLinkedHashSet.create();
    assertThat(set).isEmpty();
    set.add("a");
    assertThat(set).containsExactly("a");

    CompactLinkedHashSet<String> zero = CompactLinkedHashSet.createWithExpectedSize(0);
    assertThat(zero).isEmpty();
    zero.add("b");
    assertThat(zero).containsExactly("b");

    CompactLinkedHashSet<String> ten = CompactLinkedHashSet.createWithExpectedSize(10);
    assertThat(ten).isEmpty();
    ten.add("c");
    assertThat(ten).containsExactly("c");

    assertThat(CompactLinkedHashSet.create(asList("x", "y", "x")))
        .containsExactly("x", "y")
        .inOrder();
    assertThat(CompactLinkedHashSet.create("p", "q", "p")).containsExactly("p", "q").inOrder();

    assertThrows(
        IllegalArgumentException.class, () -> CompactLinkedHashSet.createWithExpectedSize(-1));
  }

  @J2ktIncompatible
  @Test
  public void testCompactLinkedHashMapFactories() {
    CompactLinkedHashMap<String, Integer> map = CompactLinkedHashMap.create();
    assertThat(map).isEmpty();
    map.put("a", 1);
    assertThat(map).containsExactly("a", 1);

    CompactLinkedHashMap<String, Integer> zero = CompactLinkedHashMap.createWithExpectedSize(0);
    assertThat(zero).isEmpty();
    zero.put("b", 2);
    assertThat(zero).containsExactly("b", 2);

    CompactLinkedHashMap<String, Integer> ten = CompactLinkedHashMap.createWithExpectedSize(10);
    assertThat(ten).isEmpty();
    ten.put("c", 3);
    assertThat(ten).containsExactly("c", 3);

    assertThrows(
        IllegalArgumentException.class, () -> CompactLinkedHashMap.createWithExpectedSize(-1));
    assertThrows(
        IllegalArgumentException.class, () -> new CompactLinkedHashMap<String, Integer>(-1, true));
  }

  @Test
  public void testCompactHashMapNoRemovalInsertionOrder() {
    CompactHashMap<@Nullable String, @Nullable Integer> map = CompactHashMap.create();
    map.put("c", 3);
    map.put("a", 1);
    map.put("b", null);
    map.put(null, 4);

    assertThat(map.keySet()).containsExactly("c", "a", "b", null).inOrder();
    assertThat(map.values()).containsExactly(3, 1, null, 4).inOrder();
    assertThat(map.entrySet())
        .containsExactly(
            Maps.<@Nullable String, @Nullable Integer>immutableEntry("c", 3),
            Maps.<@Nullable String, @Nullable Integer>immutableEntry("a", 1),
            Maps.<@Nullable String, @Nullable Integer>immutableEntry("b", null),
            Maps.<@Nullable String, @Nullable Integer>immutableEntry(null, 4))
        .inOrder();
  }

  @Test
  public void testCompactHashSetNoRemovalInsertionOrder() {
    CompactHashSet<@Nullable String> set = CompactHashSet.create();
    set.add("c");
    set.add("a");
    set.add("b");
    set.add(null);

    assertThat(set).containsExactly("c", "a", "b", null).inOrder();
  }

  @J2ktIncompatible
  @Test
  public void testCompactLinkedHashMapAccessOrder() {
    CompactLinkedHashMap<String, Integer> map =
        new CompactLinkedHashMap<>(4, /* accessOrder= */ true);
    map.put("a", 1);
    map.put("b", 2);
    map.put("c", 3);

    assertThat(map.get("a")).isEqualTo(1);
    assertThat(map.keySet()).containsExactly("b", "c", "a").inOrder();

    assertThat(map.put("b", 20)).isEqualTo(2);
    assertThat(map.keySet()).containsExactly("c", "a", "b").inOrder();

    map.trimToSize();
    assertThat(map.keySet()).containsExactly("c", "a", "b").inOrder();
    assertThat(map.values()).containsExactly(3, 1, 20).inOrder();
  }

  @Test
  public void testSelfReferentialToString() {
    CompactHashSet<Object> hashSet = CompactHashSet.create();
    hashSet.add(hashSet);
    assertThat(hashSet.toString()).isEqualTo("[(this Collection)]");

    CompactLinkedHashSet<Object> linkedHashSet = CompactLinkedHashSet.create();
    linkedHashSet.add(linkedHashSet);
    assertThat(linkedHashSet.toString()).isEqualTo("[(this Collection)]");

    CompactHashMap<Object, Object> hashMap = CompactHashMap.create();
    Set<Object> keys = hashMap.keySet();
    hashMap.put(keys, "v");
    assertThat(keys.toString()).isEqualTo("[(this Collection)]");

    hashMap.clear();
    Collection<Object> vals = hashMap.values();
    hashMap.put("k", vals);
    assertThat(vals.toString()).isEqualTo("[(this Collection)]");
  }

  @J2ktIncompatible
  @Test
  public void testCompactLinkedHashMapSelfReferentialToString() {
    CompactLinkedHashMap<Object, Object> linkedHashMap = CompactLinkedHashMap.create();
    Set<Object> keys = linkedHashMap.keySet();
    linkedHashMap.put(keys, "v");
    assertThat(keys.toString()).isEqualTo("[(this Collection)]");

    linkedHashMap.clear();
    Collection<Object> vals = linkedHashMap.values();
    linkedHashMap.put("k", vals);
    assertThat(vals.toString()).isEqualTo("[(this Collection)]");
  }

  @Test
  public void testCompactHashMapNullKeyNullValueEqualityAndEntrySet() {
    CompactHashMap<@Nullable String, @Nullable Integer> map = CompactHashMap.create();
    map.put(null, null);

    CompactHashMap<@Nullable String, @Nullable Integer> otherWithNullNull = CompactHashMap.create();
    otherWithNullNull.put(null, null);

    CompactHashMap<@Nullable String, @Nullable Integer> otherWithNullNonNull =
        CompactHashMap.create();
    otherWithNullNonNull.put(null, 1);

    CompactHashMap<@Nullable String, @Nullable Integer> separateNullKeyAndValue =
        CompactHashMap.create();
    separateNullKeyAndValue.put(null, 1);
    separateNullKeyAndValue.put("a", null);

    assertThat(map).isEqualTo(otherWithNullNull);
    assertThat(map).isNotEqualTo(otherWithNullNonNull);
    assertThat(otherWithNullNonNull).isNotEqualTo(map);
    assertThat(map.hashCode()).isEqualTo(otherWithNullNull.hashCode());
    assertThat(
            map.entrySet()
                .contains(Maps.<@Nullable String, @Nullable Integer>immutableEntry(null, null)))
        .isTrue();
    assertThat(
            otherWithNullNonNull
                .entrySet()
                .contains(Maps.<@Nullable String, @Nullable Integer>immutableEntry(null, null)))
        .isFalse();
    assertThat(
            separateNullKeyAndValue
                .entrySet()
                .contains(Maps.<@Nullable String, @Nullable Integer>immutableEntry(null, null)))
        .isFalse();
    assertThat(map.entrySet()).isEqualTo(otherWithNullNull.entrySet());
    assertThat(map.entrySet()).isNotEqualTo(otherWithNullNonNull.entrySet());
  }

  @J2ktIncompatible
  @Test
  public void testCompactLinkedHashMapNullKeyNullValueEqualityAndEntrySet() {
    CompactLinkedHashMap<@Nullable String, @Nullable Integer> map = CompactLinkedHashMap.create();
    map.put(null, null);

    CompactLinkedHashMap<@Nullable String, @Nullable Integer> otherWithNullNull =
        CompactLinkedHashMap.create();
    otherWithNullNull.put(null, null);

    CompactLinkedHashMap<@Nullable String, @Nullable Integer> otherWithNullNonNull =
        CompactLinkedHashMap.create();
    otherWithNullNonNull.put(null, 1);

    assertThat(map).isEqualTo(otherWithNullNull);
    assertThat(map).isNotEqualTo(otherWithNullNonNull);
    assertThat(otherWithNullNonNull).isNotEqualTo(map);
    assertThat(map.hashCode()).isEqualTo(otherWithNullNull.hashCode());
    assertThat(
            map.entrySet()
                .contains(Maps.<@Nullable String, @Nullable Integer>immutableEntry(null, null)))
        .isTrue();
    assertThat(
            otherWithNullNonNull
                .entrySet()
                .contains(Maps.<@Nullable String, @Nullable Integer>immutableEntry(null, null)))
        .isFalse();
    assertThat(map.entrySet()).isEqualTo(otherWithNullNull.entrySet());
    assertThat(map.entrySet()).isNotEqualTo(otherWithNullNonNull.entrySet());
  }

  @Test
  public void testTrimToSizeAndToArray() {
    CompactHashMap<String, Integer> map = CompactHashMap.createWithExpectedSize(16);
    map.put("a", 1);
    map.put("b", 2);
    map.trimToSize();
    assertThat(map).containsExactly("a", 1, "b", 2).inOrder();

    CompactHashSet<String> set = CompactHashSet.createWithExpectedSize(16);
    set.add("a");
    set.add("b");
    set.trimToSize();
    assertThat(set).containsExactly("a", "b").inOrder();
    @Nullable String[] setArray = new @Nullable String[2];
    set.toArray(setArray);
    assertThat(setArray).asList().containsExactly("a", "b").inOrder();

    CompactLinkedHashSet<String> linkedSet = CompactLinkedHashSet.createWithExpectedSize(16);
    linkedSet.add("a");
    linkedSet.add("b");
    linkedSet.trimToSize();
    assertThat(linkedSet).containsExactly("a", "b").inOrder();
    @Nullable String[] linkedSetArray = new @Nullable String[2];
    linkedSet.toArray(linkedSetArray);
    assertThat(linkedSetArray).asList().containsExactly("a", "b").inOrder();
  }

  @Test
  public void testCompactHashMapBackedMultimapIterationAndRemoval() {
    assertMultimapIterationAndRemoval(
        Multimaps.newListMultimap(
            CompactHashMap.<@Nullable String, Collection<@Nullable Integer>>create(),
            new Supplier<List<@Nullable Integer>>() {
              @Override
              public List<@Nullable Integer> get() {
                return new ArrayList<>();
              }
            }));
  }

  @J2ktIncompatible
  @Test
  public void testCompactLinkedHashMapBackedMultimapIterationAndRemoval() {
    assertMultimapIterationAndRemoval(
        Multimaps.newListMultimap(
            CompactLinkedHashMap.<@Nullable String, Collection<@Nullable Integer>>create(),
            new Supplier<List<@Nullable Integer>>() {
              @Override
              public List<@Nullable Integer> get() {
                return new ArrayList<>();
              }
            }));
  }

  private static void assertMultimapIterationAndRemoval(
      ListMultimap<@Nullable String, @Nullable Integer> multimap) {
    multimap.put("a", 1);
    multimap.put("a", 2);
    multimap.put(null, null);
    multimap.put("b", 3);

    assertThat(multimap.keys().entrySet()).hasSize(3);

    Iterator<@Nullable Integer> valItr = multimap.values().iterator();
    while (valItr.hasNext()) {
      Integer v = valItr.next();
      if (Objects.equals(v, 1) || v == null) {
        valItr.remove();
      }
    }
    assertThat(multimap.get("a")).containsExactly(2);
    assertThat(multimap.containsKey(null)).isFalse();

    List<@Nullable Integer> liveViewB = multimap.get("b");
    Iterator<@Nullable String> keySetItr = multimap.keySet().iterator();
    while (keySetItr.hasNext()) {
      if (Objects.equals(keySetItr.next(), "b")) {
        keySetItr.remove();
      }
    }
    assertThat(liveViewB).isEmpty();
    assertThat(multimap.keySet()).containsExactly("a");

    Iterator<@Nullable String> cmeKeySetItr = multimap.keySet().iterator();
    cmeKeySetItr.next();
    multimap.clear();
    assertThrows(ConcurrentModificationException.class, cmeKeySetItr::remove);
  }
}
