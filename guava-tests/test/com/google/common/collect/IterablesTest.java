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

import static com.google.common.base.Predicates.alwaysFalse;
import static com.google.common.base.Predicates.alwaysTrue;
import static com.google.common.base.Predicates.equalTo;
import static com.google.common.collect.Iterables.all;
import static com.google.common.collect.Iterables.any;
import static com.google.common.collect.Iterables.concat;
import static com.google.common.collect.Iterables.elementsEqual;
import static com.google.common.collect.Iterables.filter;
import static com.google.common.collect.Iterables.find;
import static com.google.common.collect.Iterables.frequency;
import static com.google.common.collect.Iterables.getOnlyElement;
import static com.google.common.collect.Iterables.mergeSorted;
import static com.google.common.collect.Iterables.removeIf;
import static com.google.common.collect.Iterables.skip;
import static com.google.common.collect.Iterables.tryFind;
import static com.google.common.collect.Lists.newArrayList;
import static com.google.common.collect.Lists.newLinkedList;
import static com.google.common.collect.Lists.transform;
import static com.google.common.collect.Sets.newHashSet;
import static com.google.common.collect.testing.IteratorFeature.MODIFIABLE;
import static com.google.common.collect.testing.IteratorFeature.UNMODIFIABLE;
import static com.google.common.truth.Truth.assertThat;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static java.util.Collections.emptySet;
import static java.util.Collections.nCopies;
import static java.util.Collections.singleton;
import static java.util.Collections.singletonList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.base.Function;
import com.google.common.base.Predicate;
import com.google.common.collect.ForwardingQueue.SimpleForwardingQueue;
import com.google.common.collect.testing.IteratorTester;
import com.google.common.testing.ClassSanityTester;
import com.google.common.testing.NullPointerTester;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Queue;
import java.util.RandomAccess;
import java.util.Set;
import java.util.SortedSet;
import org.jspecify.annotations.Nullable;
import org.junit.Test;

/**
 * Unit test for {@code Iterables}.
 *
 * @author Kevin Bourrillion
 * @author Jared Levy
 */
@GwtCompatible
public class IterablesTest {

  @Test
  public void testSize0() {
    Iterable<String> iterable = emptySet();
    assertEquals(0, Iterables.size(iterable));
  }

  @Test
  public void testSize1Collection() {
    Iterable<String> iterable = singleton("a");
    assertEquals(1, Iterables.size(iterable));
  }

  @Test
  public void testSize2NonCollection() {
    Iterable<Integer> iterable =
        new Iterable<Integer>() {
          @Override
          public Iterator<Integer> iterator() {
            return asList(0, 1).iterator();
          }
        };
    assertEquals(2, Iterables.size(iterable));
  }

  @SuppressWarnings("serial")
  @Test
  public void testSize_collection_doesntIterate() {
    List<Integer> nums = asList(1, 2, 3, 4, 5);
    List<Integer> collection =
        new ArrayList<Integer>(nums) {
          @Override
          public Iterator<Integer> iterator() {
            throw new AssertionError("Don't iterate me!");
          }
        };
    assertEquals(5, Iterables.size(collection));
  }

  private static <T extends @Nullable Object> Iterable<T> iterable(T... elements) {
    List<T> list = asList(elements);
    return new Iterable<T>() {
      @Override
      public Iterator<T> iterator() {
        return list.iterator();
      }
    };
  }

  @Test
  public void test_contains_null_set_yes() {
    Iterable<@Nullable String> set = newHashSet("a", null, "b");
    assertTrue(Iterables.contains(set, null));
  }

  @Test
  public void test_contains_null_set_no() {
    Iterable<String> set = newHashSet("a", "b");
    assertFalse(Iterables.contains(set, null));
  }

  @Test
  public void test_contains_null_iterable_yes() {
    Iterable<@Nullable String> set = iterable("a", null, "b");
    assertTrue(Iterables.contains(set, null));
  }

  @Test
  public void test_contains_null_iterable_no() {
    Iterable<String> set = iterable("a", "b");
    assertFalse(Iterables.contains(set, null));
  }

  @Test
  public void test_contains_nonnull_set_yes() {
    Iterable<@Nullable String> set = newHashSet("a", null, "b");
    assertTrue(Iterables.contains(set, "b"));
  }

  @Test
  public void test_contains_nonnull_set_no() {
    Iterable<String> set = newHashSet("a", "b");
    assertFalse(Iterables.contains(set, "c"));
  }

  @Test
  public void test_contains_nonnull_iterable_yes() {
    Iterable<@Nullable String> set = iterable("a", null, "b");
    assertTrue(Iterables.contains(set, "b"));
  }

  @Test
  public void test_contains_nonnull_iterable_no() {
    Iterable<String> set = iterable("a", "b");
    assertFalse(Iterables.contains(set, "c"));
  }

  @Test
  public void testGetOnlyElement_noDefault_valid() {
    Iterable<String> iterable = singletonList("foo");
    assertThat(getOnlyElement(iterable)).isEqualTo("foo");
  }

  @Test
  public void testGetOnlyElement_noDefault_empty() {
    Iterable<String> iterable = emptyList();
    assertThrows(NoSuchElementException.class, () -> getOnlyElement(iterable));
  }

  @Test
  public void testGetOnlyElement_noDefault_multiple() {
    Iterable<String> iterable = asList("foo", "bar");
    assertThrows(IllegalArgumentException.class, () -> getOnlyElement(iterable));
  }

  @Test
  public void testGetOnlyElement_withDefault_singleton() {
    Iterable<String> iterable = singletonList("foo");
    assertThat(getOnlyElement(iterable, "bar")).isEqualTo("foo");
  }

  @Test
  public void testGetOnlyElement_withDefault_empty() {
    Iterable<String> iterable = emptyList();
    assertThat(getOnlyElement(iterable, "bar")).isEqualTo("bar");
  }

  @Test
  public void testGetOnlyElement_withDefault_empty_null() {
    Iterable<String> iterable = emptyList();
    assertThat(Iterables.<@Nullable String>getOnlyElement(iterable, null)).isNull();
  }

  @Test
  public void testGetOnlyElement_withDefault_multiple() {
    Iterable<String> iterable = asList("foo", "bar");
    assertThrows(IllegalArgumentException.class, () -> getOnlyElement(iterable, "x"));
  }

  @GwtIncompatible // Iterables.toArray(Iterable, Class)
  @Test
  public void testToArrayEmpty() {
    Iterable<String> iterable = emptyList();
    String[] array = Iterables.toArray(iterable, String.class);
    assertThat(array).isEmpty();
  }

  @GwtIncompatible // Iterables.toArray(Iterable, Class)
  @Test
  public void testToArraySingleton() {
    Iterable<String> iterable = singletonList("a");
    String[] array = Iterables.toArray(iterable, String.class);
    assertThat(array).isEqualTo(new String[] {"a"});
  }

  @GwtIncompatible // Iterables.toArray(Iterable, Class)
  @Test
  public void testToArray() {
    String[] sourceArray = {"a", "b", "c"};
    Iterable<String> iterable = asList(sourceArray);
    String[] newArray = Iterables.toArray(iterable, String.class);
    assertThat(newArray).isEqualTo(sourceArray);
  }

  @Test
  public void testAny() {
    List<String> list = new ArrayList<>();
    Predicate<String> predicate = equalTo("pants");

    assertFalse(any(list, predicate));
    list.add("cool");
    assertFalse(any(list, predicate));
    list.add("pants");
    assertTrue(any(list, predicate));
  }

  @Test
  public void testAll() {
    List<String> list = new ArrayList<>();
    Predicate<String> predicate = equalTo("cool");

    assertTrue(all(list, predicate));
    list.add("cool");
    assertTrue(all(list, predicate));
    list.add("pants");
    assertFalse(all(list, predicate));
  }

  @Test
  public void testFind() {
    Iterable<String> list = newArrayList("cool", "pants");
    assertThat(find(list, equalTo("cool"))).isEqualTo("cool");
    assertThat(find(list, equalTo("pants"))).isEqualTo("pants");
    assertThrows(NoSuchElementException.class, () -> find(list, alwaysFalse()));
    assertThat(find(list, alwaysTrue())).isEqualTo("cool");
    assertCanIterateAgain(list);
  }

  @Test
  public void testFind_withDefault() {
    Iterable<String> list = newArrayList("cool", "pants");
    assertThat(find(list, equalTo("cool"), "woot")).isEqualTo("cool");
    assertThat(find(list, equalTo("pants"), "woot")).isEqualTo("pants");
    assertThat(find(list, alwaysFalse(), "woot")).isEqualTo("woot");
    assertThat(find(list, alwaysFalse(), null)).isNull();
    assertThat(find(list, alwaysTrue(), "woot")).isEqualTo("cool");
    assertCanIterateAgain(list);
  }

  @Test
  public void testTryFind() {
    Iterable<String> list = newArrayList("cool", "pants");
    assertThat(tryFind(list, equalTo("cool"))).hasValue("cool");
    assertThat(tryFind(list, equalTo("pants"))).hasValue("pants");
    assertThat(tryFind(list, alwaysTrue())).hasValue("cool");
    assertThat(tryFind(list, alwaysFalse())).isAbsent();
    assertCanIterateAgain(list);
  }

  private static class TypeA {}

  private interface TypeB {}

  private static class HasBoth extends TypeA implements TypeB {}

  @GwtIncompatible // Iterables.filter(Iterable, Class)
  @Test
  public void testFilterByType_iterator() {
    HasBoth hasBoth = new HasBoth();
    Iterable<TypeA> alist = newArrayList(new TypeA(), new TypeA(), hasBoth, new TypeA());
    Iterable<TypeB> blist = filter(alist, TypeB.class);
    assertThat(blist).containsExactly(hasBoth).inOrder();
  }

  @GwtIncompatible // Iterables.filter(Iterable, Class)
  @Test
  public void testFilterByType_forEach() {
    HasBoth hasBoth1 = new HasBoth();
    HasBoth hasBoth2 = new HasBoth();
    Iterable<TypeA> alist = newArrayList(hasBoth1, new TypeA(), hasBoth2, new TypeA());
    Iterable<TypeB> blist = filter(alist, TypeB.class);

    Iterator<TypeB> expectedIterator = Arrays.<TypeB>asList(hasBoth1, hasBoth2).iterator();
    blist.forEach(b -> assertThat(b).isEqualTo(expectedIterator.next()));
    assertThat(expectedIterator.hasNext()).isFalse();
  }

  @Test
  public void testTransform_iterator() {
    List<String> input = asList("1", "2", "3");
    Iterable<Integer> result =
        Iterables.transform(
            input,
            new Function<String, Integer>() {
              @Override
              public Integer apply(String from) {
                return Integer.valueOf(from);
              }
            });

    List<Integer> actual = newArrayList(result);
    List<Integer> expected = asList(1, 2, 3);
    assertEquals(expected, actual);
    assertCanIterateAgain(result);
    assertThat(result.toString()).isEqualTo("[1, 2, 3]");
  }

  @Test
  public void testTransform_forEach() {
    List<Integer> input = asList(1, 2, 3, 4);
    Iterable<String> result =
        Iterables.transform(
            input,
            new Function<Integer, String>() {
              @Override
              public String apply(Integer from) {
                return Integer.toBinaryString(from);
              }
            });

    Iterator<String> expectedIterator = asList("1", "10", "11", "100").iterator();
    result.forEach(s -> assertEquals(expectedIterator.next(), s));
    assertFalse(expectedIterator.hasNext());
  }

  @Test
  public void testPoorlyBehavedTransform() {
    List<String> input = asList("1", "not a number", "3");
    Iterable<Integer> result =
        Iterables.transform(
            input,
            new Function<String, Integer>() {
              @Override
              public Integer apply(String from) {
                return Integer.valueOf(from);
              }
            });

    Iterator<Integer> resultIterator = result.iterator();
    resultIterator.next();

    assertThrows(NumberFormatException.class, () -> resultIterator.next());
  }

  @Test
  public void testNullFriendlyTransform() {
    List<@Nullable Integer> input = asList(1, 2, null, 3);
    Iterable<String> result =
        Iterables.transform(
            input,
            new Function<@Nullable Integer, String>() {
              @Override
              public String apply(@Nullable Integer from) {
                return String.valueOf(from);
              }
            });

    List<String> actual = newArrayList(result);
    List<String> expected = asList("1", "2", "null", "3");
    assertEquals(expected, actual);
  }

  // Far less exhaustive than the tests in IteratorsTest
  @Test
  public void testCycle() {
    Iterable<String> cycle = Iterables.cycle("a", "b");

    int howManyChecked = 0;
    for (String string : cycle) {
      String expected = (howManyChecked % 2 == 0) ? "a" : "b";
      assertThat(string).isEqualTo(expected);
      if (howManyChecked++ == 5) {
        break;
      }
    }

    // We left the last iterator pointing to "b". But a new iterator should
    // always point to "a".
    for (String string : cycle) {
      assertThat(string).isEqualTo("a");
      break;
    }

    assertThat(cycle.toString()).isEqualTo("[a, b] (cycled)");
  }

  // Again, the exhaustive tests are in IteratorsTest
  @Test
  public void testConcatIterable() {
    List<Integer> list1 = newArrayList(1);
    List<Integer> list2 = newArrayList(4);

    List<List<Integer>> input = newArrayList(list1, list2);

    Iterable<Integer> result = concat(input);
    assertEquals(asList(1, 4), newArrayList(result));

    // Now change the inputs and see result dynamically change as well

    list1.add(2);
    List<Integer> list3 = newArrayList(3);
    input.add(1, list3);

    assertEquals(asList(1, 2, 3, 4), newArrayList(result));
    assertThat(result.toString()).isEqualTo("[1, 2, 3, 4]");
  }

  @Test
  public void testConcatVarargs() {
    List<Integer> list1 = newArrayList(1);
    List<Integer> list2 = newArrayList(4);
    List<Integer> list3 = newArrayList(7, 8);
    List<Integer> list4 = newArrayList(9);
    List<Integer> list5 = newArrayList(10);
    Iterable<Integer> result = concat(list1, list2, list3, list4, list5);
    assertEquals(asList(1, 4, 7, 8, 9, 10), newArrayList(result));
    assertThat(result.toString()).isEqualTo("[1, 4, 7, 8, 9, 10]");
  }

  @Test
  public void testConcatNullPointerException() {
    List<Integer> list1 = newArrayList(1);
    List<Integer> list2 = newArrayList(4);

    assertThrows(NullPointerException.class, () -> concat(list1, null, list2));
  }

  @Test
  public void testConcatPeformingFiniteCycle() {
    Iterable<Integer> iterable = asList(1, 2, 3);
    int n = 4;
    Iterable<Integer> repeated = concat(nCopies(n, iterable));
    assertThat(repeated).containsExactly(1, 2, 3, 1, 2, 3, 1, 2, 3, 1, 2, 3).inOrder();
  }

  @Test
  public void testPartition_badSize() {
    Iterable<Integer> source = singleton(1);
    assertThrows(IllegalArgumentException.class, () -> Iterables.partition(source, 0));
  }

  @Test
  public void testPartition_empty() {
    Iterable<Integer> source = emptySet();
    Iterable<List<Integer>> partitions = Iterables.partition(source, 1);
    assertTrue(Iterables.isEmpty(partitions));
  }

  @Test
  public void testPartition_singleton1() {
    Iterable<Integer> source = singleton(1);
    Iterable<List<Integer>> partitions = Iterables.partition(source, 1);
    assertEquals(1, Iterables.size(partitions));
    assertEquals(singletonList(1), partitions.iterator().next());
  }

  @Test
  public void testPartition_view() {
    List<Integer> list = asList(1, 2);
    Iterable<List<Integer>> partitions = Iterables.partition(list, 2);

    // Changes before the partition is retrieved are reflected
    list.set(0, 3);

    Iterator<List<Integer>> iterator = partitions.iterator();

    // Changes before the partition is retrieved are reflected
    list.set(1, 4);

    List<Integer> first = iterator.next();

    // Changes after are not
    list.set(0, 5);

    assertEquals(ImmutableList.of(3, 4), first);
  }

  @GwtIncompatible // Arrays.asList(...).subList doesn't implement RandomAccess in GWT
  @Test
  public void testPartitionRandomAccessInput() {
    Iterable<Integer> source = asList(1, 2, 3);
    Iterable<List<Integer>> partitions = Iterables.partition(source, 2);
    Iterator<List<Integer>> iterator = partitions.iterator();
    assertThat(iterator.next()).isInstanceOf(RandomAccess.class);
    assertThat(iterator.next()).isInstanceOf(RandomAccess.class);
  }

  @GwtIncompatible // Arrays.asList(...).subList() doesn't implement RandomAccess in GWT
  @Test
  public void testPartitionNonRandomAccessInput() {
    Iterable<Integer> source = new LinkedList<>(asList(1, 2, 3));
    Iterable<List<Integer>> partitions = Iterables.partition(source, 2);
    Iterator<List<Integer>> iterator = partitions.iterator();
    // Even though the input list doesn't implement RandomAccess, the output
    // lists do.
    assertThat(iterator.next()).isInstanceOf(RandomAccess.class);
    assertThat(iterator.next()).isInstanceOf(RandomAccess.class);
  }

  @Test
  public void testPaddedPartition_basic() {
    List<Integer> list = asList(1, 2, 3, 4, 5);
    Iterable<List<@Nullable Integer>> partitions = Iterables.paddedPartition(list, 2);
    assertEquals(3, Iterables.size(partitions));
    assertEquals(Arrays.<@Nullable Integer>asList(5, null), Iterables.getLast(partitions));
  }

  // Truth can't support isInstanceOf for interface types under J2CL
  @SuppressWarnings("IsInstanceOfTruth")
  @Test
  public void testPaddedPartitionRandomAccessInput() {
    Iterable<Integer> source = asList(1, 2, 3);
    Iterable<List<Integer>> partitions = Iterables.paddedPartition(source, 2);
    Iterator<List<Integer>> iterator = partitions.iterator();
    assertThat(iterator.next() instanceof RandomAccess).isTrue();
    assertThat(iterator.next() instanceof RandomAccess).isTrue();
  }

  // Truth can't support isInstanceOf for interface types under J2CL
  @SuppressWarnings("IsInstanceOfTruth")
  @Test
  public void testPaddedPartitionNonRandomAccessInput() {
    Iterable<Integer> source = new LinkedList<>(asList(1, 2, 3));
    Iterable<List<Integer>> partitions = Iterables.paddedPartition(source, 2);
    Iterator<List<Integer>> iterator = partitions.iterator();
    // Even though the input list doesn't implement RandomAccess, the output
    // lists do.
    assertThat(iterator.next() instanceof RandomAccess).isTrue();
    assertThat(iterator.next() instanceof RandomAccess).isTrue();
  }

  // More tests in IteratorsTest
  @Test
  public void testAddAllToList() {
    List<String> alreadyThere = newArrayList("already", "there");
    List<String> freshlyAdded = newArrayList("freshly", "added");

    boolean changed = Iterables.addAll(alreadyThere, freshlyAdded);
    assertThat(alreadyThere).containsExactly("already", "there", "freshly", "added").inOrder();
    assertTrue(changed);
  }

  private static void assertCanIterateAgain(Iterable<?> iterable) {
    for (@SuppressWarnings("unused") Object obj : iterable) {}
  }

  @J2ktIncompatible
  @GwtIncompatible // NullPointerTester
  @Test
  public void testNullPointerExceptions() {
    NullPointerTester tester = new NullPointerTester();
    tester.testAllPublicStaticMethods(Iterables.class);
  }

  // More exhaustive tests are in IteratorsTest.
  @Test
  public void testElementsEqual() {
    Iterable<?> a;
    Iterable<?> b;

    // A few elements.
    a = asList(4, 8, 15, 16, 23, 42);
    b = asList(4, 8, 15, 16, 23, 42);
    assertTrue(elementsEqual(a, b));

    // An element differs.
    a = asList(4, 8, 15, 12, 23, 42);
    b = asList(4, 8, 15, 16, 23, 42);
    assertFalse(elementsEqual(a, b));

    // null versus non-null.
    a = Arrays.<@Nullable Integer>asList(4, 8, 15, null, 23, 42);
    b = asList(4, 8, 15, 16, 23, 42);
    assertFalse(elementsEqual(a, b));
    assertFalse(elementsEqual(b, a));

    // Different lengths.
    a = asList(4, 8, 15, 16, 23);
    b = asList(4, 8, 15, 16, 23, 42);
    assertFalse(elementsEqual(a, b));
    assertFalse(elementsEqual(b, a));
  }

  @Test
  public void testToString() {
    List<String> list = emptyList();
    assertThat(Iterables.toString(list)).isEqualTo("[]");

    list = newArrayList("yam", "bam", "jam", "ham");
    assertThat(Iterables.toString(list)).isEqualTo("[yam, bam, jam, ham]");
  }

  @Test
  public void testLimit() {
    Iterable<String> iterable = newArrayList("foo", "bar", "baz");
    Iterable<String> limited = Iterables.limit(iterable, 2);

    List<String> expected = ImmutableList.of("foo", "bar");
    List<String> actual = newArrayList(limited);
    assertEquals(expected, actual);
    assertCanIterateAgain(limited);
    assertThat(limited.toString()).isEqualTo("[foo, bar]");
  }

  @Test
  public void testLimit_illegalArgument() {
    List<String> list = newArrayList("a", "b", "c");
    assertThrows(IllegalArgumentException.class, () -> Iterables.limit(list, -1));
  }

  @Test
  public void testIsEmpty() {
    Iterable<String> emptyList = emptyList();
    assertTrue(Iterables.isEmpty(emptyList));

    Iterable<String> singletonList = singletonList("foo");
    assertFalse(Iterables.isEmpty(singletonList));
  }

  @Test
  public void testSkip_simple() {
    Collection<String> set = ImmutableSet.of("a", "b", "c", "d", "e");
    assertEquals(newArrayList("c", "d", "e"), newArrayList(skip(set, 2)));
    assertThat(skip(set, 2).toString()).isEqualTo("[c, d, e]");
  }

  @Test
  public void testSkip_simpleList() {
    Collection<String> list = newArrayList("a", "b", "c", "d", "e");
    assertEquals(newArrayList("c", "d", "e"), newArrayList(skip(list, 2)));
    assertThat(skip(list, 2).toString()).isEqualTo("[c, d, e]");
  }

  @Test
  public void testSkip_pastEnd() {
    Collection<String> set = ImmutableSet.of("a", "b");
    assertEquals(emptyList(), newArrayList(skip(set, 20)));
  }

  @Test
  public void testSkip_pastEndList() {
    Collection<String> list = newArrayList("a", "b");
    assertEquals(emptyList(), newArrayList(skip(list, 20)));
  }

  @Test
  public void testSkip_skipNone() {
    Collection<String> set = ImmutableSet.of("a", "b");
    assertEquals(newArrayList("a", "b"), newArrayList(skip(set, 0)));
  }

  @Test
  public void testSkip_skipNoneList() {
    Collection<String> list = newArrayList("a", "b");
    assertEquals(newArrayList("a", "b"), newArrayList(skip(list, 0)));
  }

  @Test
  public void testSkip_removal() {
    Collection<String> set = newHashSet("a", "b");
    Iterator<String> iterator = skip(set, 2).iterator();
    try {
      iterator.next();
    } catch (NoSuchElementException suppressed) {
      // We want remove() to fail even after a failed call to next().
    }
    assertThrows(IllegalStateException.class, () -> iterator.remove());
  }

  @Test
  public void testSkip_allOfMutableList_modifiable() {
    List<String> list = newArrayList("a", "b");
    Iterator<String> iterator = skip(list, 2).iterator();
    assertThrows(IllegalStateException.class, () -> iterator.remove());
  }

  @Test
  public void testSkip_allOfImmutableList_modifiable() {
    List<String> list = ImmutableList.of("a", "b");
    Iterator<String> iterator = skip(list, 2).iterator();
    assertThrows(UnsupportedOperationException.class, () -> iterator.remove());
  }

  @GwtIncompatible // slow (~35s)
  @Test
  public void testSkip_iterator() {
    new IteratorTester<Integer>(
        5, MODIFIABLE, newArrayList(2, 3), IteratorTester.KnownOrder.KNOWN_ORDER) {
      @Override
      protected Iterator<Integer> newTargetIterator() {
        return skip(new LinkedHashSet<>(asList(1, 2, 3)), 1).iterator();
      }
    }.test();
  }

  @GwtIncompatible // slow (~35s)
  @Test
  public void testSkip_iteratorList() {
    new IteratorTester<Integer>(
        5, MODIFIABLE, newArrayList(2, 3), IteratorTester.KnownOrder.KNOWN_ORDER) {
      @Override
      protected Iterator<Integer> newTargetIterator() {
        return skip(newArrayList(1, 2, 3), 1).iterator();
      }
    }.test();
  }

  @Test
  public void testSkip_nonStructurallyModifiedList() {
    List<String> list = newArrayList("a", "b", "c");
    Iterable<String> tail = skip(list, 1);
    Iterator<String> tailIterator = tail.iterator();
    list.set(2, "C");
    assertThat(tailIterator.next()).isEqualTo("b");
    assertThat(tailIterator.next()).isEqualTo("C");
    assertFalse(tailIterator.hasNext());
  }

  @Test
  public void testSkip_structurallyModifiedSkipSome() {
    Collection<String> set = new LinkedHashSet<>(asList("a", "b", "c"));
    Iterable<String> tail = skip(set, 1);
    set.remove("b");
    set.addAll(newArrayList("A", "B", "C"));
    assertThat(tail).containsExactly("c", "A", "B", "C").inOrder();
  }

  @Test
  public void testSkip_structurallyModifiedSkipSomeList() {
    List<String> list = newArrayList("a", "b", "c");
    Iterable<String> tail = skip(list, 1);
    list.subList(1, 3).clear();
    list.addAll(0, newArrayList("A", "B", "C"));
    assertThat(tail).containsExactly("B", "C", "a").inOrder();
  }

  @Test
  public void testSkip_structurallyModifiedSkipAll() {
    Collection<String> set = new LinkedHashSet<>(asList("a", "b", "c"));
    Iterable<String> tail = skip(set, 2);
    set.remove("a");
    set.remove("b");
    assertFalse(tail.iterator().hasNext());
  }

  @Test
  public void testSkip_structurallyModifiedSkipAllList() {
    List<String> list = newArrayList("a", "b", "c");
    Iterable<String> tail = skip(list, 2);
    list.subList(0, 2).clear();
    assertTrue(Iterables.isEmpty(tail));
  }

  @Test
  public void testSkip_illegalArgument() {
    List<String> list = newArrayList("a", "b", "c");
    assertThrows(IllegalArgumentException.class, () -> skip(list, -1));
  }

  private static void testGetOnAbc(Iterable<String> iterable) {
    assertThrows(IndexOutOfBoundsException.class, () -> Iterables.get(iterable, -1));
    assertThat(Iterables.get(iterable, 0)).isEqualTo("a");
    assertThat(Iterables.get(iterable, 1)).isEqualTo("b");
    assertThat(Iterables.get(iterable, 2)).isEqualTo("c");
    assertThrows(IndexOutOfBoundsException.class, () -> Iterables.get(iterable, 3));
    assertThrows(IndexOutOfBoundsException.class, () -> Iterables.get(iterable, 4));
  }

  private static void testGetOnEmpty(Iterable<String> iterable) {
    assertThrows(IndexOutOfBoundsException.class, () -> Iterables.get(iterable, 0));
  }

  @Test
  public void testGet_list() {
    testGetOnAbc(newArrayList("a", "b", "c"));
  }

  @Test
  public void testGet_emptyList() {
    testGetOnEmpty(Collections.emptyList());
  }

  @Test
  public void testGet_sortedSet() {
    testGetOnAbc(ImmutableSortedSet.of("b", "c", "a"));
  }

  @Test
  public void testGet_emptySortedSet() {
    testGetOnEmpty(ImmutableSortedSet.of());
  }

  @Test
  public void testGet_iterable() {
    testGetOnAbc(ImmutableSet.of("a", "b", "c"));
  }

  @Test
  public void testGet_emptyIterable() {
    testGetOnEmpty(new HashSet<String>());
  }

  @Test
  public void testGet_withDefault_negativePosition() {
    assertThrows(
        IndexOutOfBoundsException.class, () -> Iterables.get(newArrayList("a", "b", "c"), -1, "d"));
  }

  @Test
  public void testGet_withDefault_simple() {
    ArrayList<String> list = newArrayList("a", "b", "c");
    assertThat(Iterables.get(list, 1, "d")).isEqualTo("b");
  }

  @Test
  public void testGet_withDefault_iterable() {
    Set<String> set = ImmutableSet.of("a", "b", "c");
    assertThat(Iterables.get(set, 1, "d")).isEqualTo("b");
  }

  @Test
  public void testGet_withDefault_last() {
    ArrayList<String> list = newArrayList("a", "b", "c");
    assertThat(Iterables.get(list, 2, "d")).isEqualTo("c");
  }

  @Test
  public void testGet_withDefault_lastPlusOne() {
    ArrayList<String> list = newArrayList("a", "b", "c");
    assertThat(Iterables.get(list, 3, "d")).isEqualTo("d");
  }

  @Test
  public void testGet_withDefault_doesntIterate() {
    List<String> list = new DiesOnIteratorArrayList();
    list.add("a");
    assertThat(Iterables.get(list, 0, "b")).isEqualTo("a");
  }

  @Test
  public void testGetFirst_withDefault_singleton() {
    Iterable<String> iterable = singletonList("foo");
    assertThat(Iterables.getFirst(iterable, "bar")).isEqualTo("foo");
  }

  @Test
  public void testGetFirst_withDefault_empty() {
    Iterable<String> iterable = emptyList();
    assertThat(Iterables.getFirst(iterable, "bar")).isEqualTo("bar");
  }

  @Test
  public void testGetFirst_withDefault_empty_null() {
    Iterable<String> iterable = emptyList();
    assertThat(Iterables.<@Nullable String>getFirst(iterable, null)).isNull();
  }

  @Test
  public void testGetFirst_withDefault_multiple() {
    Iterable<String> iterable = asList("foo", "bar");
    assertThat(Iterables.getFirst(iterable, "qux")).isEqualTo("foo");
  }

  @Test
  public void testGetLast_list() {
    List<String> list = newArrayList("a", "b", "c");
    assertThat(Iterables.getLast(list)).isEqualTo("c");
  }

  @Test
  public void testGetLast_emptyList() {
    List<String> list = emptyList();
    assertThrows(NoSuchElementException.class, () -> Iterables.getLast(list));
  }

  @Test
  public void testGetLast_sortedSet() {
    SortedSet<String> sortedSet = ImmutableSortedSet.of("b", "c", "a");
    assertThat(Iterables.getLast(sortedSet)).isEqualTo("c");
  }

  @Test
  public void testGetLast_withDefault_singleton() {
    Iterable<String> iterable = singletonList("foo");
    assertThat(Iterables.getLast(iterable, "bar")).isEqualTo("foo");
  }

  @Test
  public void testGetLast_withDefault_empty() {
    Iterable<String> iterable = emptyList();
    assertThat(Iterables.getLast(iterable, "bar")).isEqualTo("bar");
  }

  @Test
  public void testGetLast_withDefault_empty_null() {
    Iterable<String> iterable = emptyList();
    assertThat(Iterables.<@Nullable String>getLast(iterable, null)).isNull();
  }

  @Test
  public void testGetLast_withDefault_multiple() {
    Iterable<String> iterable = asList("foo", "bar");
    assertThat(Iterables.getLast(iterable, "qux")).isEqualTo("bar");
  }

  /**
   * {@link ArrayList} extension that forbids the use of {@link Collection#iterator} for tests that
   * need to prove that it isn't called.
   */
  private static class DiesOnIteratorArrayList extends ArrayList<String> {
    /**
     * @throws UnsupportedOperationException all the time
     */
    @Override
    public Iterator<String> iterator() {
      throw new UnsupportedOperationException();
    }
  }

  @Test
  public void testGetLast_withDefault_not_empty_list() {
    // TODO: verify that this is the best testing strategy.
    List<String> diesOnIteratorList = new DiesOnIteratorArrayList();
    diesOnIteratorList.add("bar");

    assertThat(Iterables.getLast(diesOnIteratorList, "qux")).isEqualTo("bar");
  }

  @Test
  public void testGetLast_emptySortedSet() {
    SortedSet<String> sortedSet = ImmutableSortedSet.of();
    assertThrows(NoSuchElementException.class, () -> Iterables.getLast(sortedSet));
    assertThat(Iterables.getLast(sortedSet, "c")).isEqualTo("c");
  }

  @Test
  public void testGetLast_iterable() {
    Set<String> set = ImmutableSet.of("a", "b", "c");
    assertThat(Iterables.getLast(set)).isEqualTo("c");
  }

  @Test
  public void testGetLast_emptyIterable() {
    Set<String> set = new HashSet<>();
    assertThrows(NoSuchElementException.class, () -> Iterables.getLast(set));
  }

  @Test
  public void testUnmodifiableIterable() {
    List<String> list = newArrayList("a", "b", "c");
    Iterable<String> iterable = Iterables.unmodifiableIterable(list);
    Iterator<String> iterator = iterable.iterator();
    iterator.next();
    assertThrows(UnsupportedOperationException.class, () -> iterator.remove());
    assertThat(iterable.toString()).isEqualTo("[a, b, c]");
  }

  @Test
  public void testUnmodifiableIterable_forEach() {
    List<String> list = newArrayList("a", "b", "c", "d");
    Iterable<String> iterable = Iterables.unmodifiableIterable(list);
    Iterator<String> expectedIterator = list.iterator();
    iterable.forEach(s -> assertEquals(expectedIterator.next(), s));
    assertFalse(expectedIterator.hasNext());
  }

  @SuppressWarnings({"deprecation", "InlineMeInliner"}) // test of a deprecated method
  @Test
  public void testUnmodifiableIterableShortCircuit() {
    List<String> list = newArrayList("a", "b", "c");
    Iterable<String> iterable = Iterables.unmodifiableIterable(list);
    Iterable<String> iterable2 = Iterables.unmodifiableIterable(iterable);
    assertThat(iterable2).isSameInstanceAs(iterable);
    ImmutableList<String> immutableList = ImmutableList.of("a", "b", "c");
    assertThat(Iterables.unmodifiableIterable(immutableList)).isSameInstanceAs(immutableList);
    assertThat(Iterables.unmodifiableIterable((List<String>) immutableList))
        .isSameInstanceAs(immutableList);
  }

  @Test
  public void testFrequency_multiset() {
    Multiset<String> multiset = ImmutableMultiset.of("a", "b", "a", "c", "b", "a");
    assertEquals(3, frequency(multiset, "a"));
    assertEquals(2, frequency(multiset, "b"));
    assertEquals(1, frequency(multiset, "c"));
    assertEquals(0, frequency(multiset, "d"));
    assertEquals(0, frequency(multiset, 4.2));
    assertEquals(0, frequency(multiset, null));
  }

  @Test
  public void testFrequency_set() {
    Set<String> set = newHashSet("a", "b", "c");
    assertEquals(1, frequency(set, "a"));
    assertEquals(1, frequency(set, "b"));
    assertEquals(1, frequency(set, "c"));
    assertEquals(0, frequency(set, "d"));
    assertEquals(0, frequency(set, 4.2));
    assertEquals(0, frequency(set, null));
  }

  @Test
  public void testFrequency_list() {
    List<String> list = newArrayList("a", "b", "a", "c", "b", "a");
    assertEquals(3, frequency(list, "a"));
    assertEquals(2, frequency(list, "b"));
    assertEquals(1, frequency(list, "c"));
    assertEquals(0, frequency(list, "d"));
    assertEquals(0, frequency(list, 4.2));
    assertEquals(0, frequency(list, null));
  }

  @Test
  public void testRemoveAll_collection() {
    List<String> list = newArrayList("a", "b", "c", "d", "e");
    assertTrue(Iterables.removeAll(list, newArrayList("b", "d", "f")));
    assertEquals(newArrayList("a", "c", "e"), list);
    assertFalse(Iterables.removeAll(list, newArrayList("x", "y", "z")));
    assertEquals(newArrayList("a", "c", "e"), list);
  }

  @Test
  public void testRemoveAll_iterable() {
    List<String> list = newArrayList("a", "b", "c", "d", "e");
    Iterable<String> iterable =
        new Iterable<String>() {
          @Override
          public Iterator<String> iterator() {
            return list.iterator();
          }
        };
    assertTrue(Iterables.removeAll(iterable, newArrayList("b", "d", "f")));
    assertEquals(newArrayList("a", "c", "e"), list);
    assertFalse(Iterables.removeAll(iterable, newArrayList("x", "y", "z")));
    assertEquals(newArrayList("a", "c", "e"), list);
  }

  @Test
  public void testRetainAll_collection() {
    List<String> list = newArrayList("a", "b", "c", "d", "e");
    assertTrue(Iterables.retainAll(list, newArrayList("b", "d", "f")));
    assertEquals(newArrayList("b", "d"), list);
    assertFalse(Iterables.retainAll(list, newArrayList("b", "e", "d")));
    assertEquals(newArrayList("b", "d"), list);
  }

  @Test
  public void testRetainAll_iterable() {
    List<String> list = newArrayList("a", "b", "c", "d", "e");
    Iterable<String> iterable =
        new Iterable<String>() {
          @Override
          public Iterator<String> iterator() {
            return list.iterator();
          }
        };
    assertTrue(Iterables.retainAll(iterable, newArrayList("b", "d", "f")));
    assertEquals(newArrayList("b", "d"), list);
    assertFalse(Iterables.retainAll(iterable, newArrayList("b", "e", "d")));
    assertEquals(newArrayList("b", "d"), list);
  }

  @Test
  public void testRemoveIf_randomAccess() {
    List<String> list = newArrayList("a", "b", "c", "d", "e");
    assertTrue(
        removeIf(
            list,
            new Predicate<String>() {
              @Override
              public boolean apply(String s) {
                return s.equals("b") || s.equals("d") || s.equals("f");
              }
            }));
    assertEquals(newArrayList("a", "c", "e"), list);
    assertFalse(
        removeIf(
            list,
            new Predicate<String>() {
              @Override
              public boolean apply(String s) {
                return s.equals("x") || s.equals("y") || s.equals("z");
              }
            }));
    assertEquals(newArrayList("a", "c", "e"), list);
  }

  // Truth can't support isInstanceOf for interface types under J2CL
  @SuppressWarnings("IsInstanceOfTruth")
  @Test
  public void testRemoveIf_randomAccess_notPermittingDuplicates() {
    // https://github.com/google/guava/issues/1596
    List<String> uniqueList = newArrayList("a", "b", "c", "d", "e");
    assertThat(uniqueList).containsNoDuplicates();

    assertThat(uniqueList instanceof RandomAccess).isTrue();
    assertTrue(
        removeIf(
            uniqueList,
            new Predicate<String>() {
              @Override
              public boolean apply(String s) {
                return s.equals("b") || s.equals("d") || s.equals("f");
              }
            }));
    assertEquals(newArrayList("a", "c", "e"), uniqueList);
    assertFalse(
        removeIf(
            uniqueList,
            new Predicate<String>() {
              @Override
              public boolean apply(String s) {
                return s.equals("x") || s.equals("y") || s.equals("z");
              }
            }));
    assertEquals(newArrayList("a", "c", "e"), uniqueList);
  }

  @Test
  public void testRemoveIf_transformedList() {
    List<String> list = newArrayList("1", "2", "3", "4", "5");
    List<Integer> transformed =
        transform(
            list,
            new Function<String, Integer>() {
              @Override
              public Integer apply(String s) {
                return Integer.valueOf(s);
              }
            });
    assertTrue(
        removeIf(
            transformed,
            new Predicate<Integer>() {
              @Override
              public boolean apply(Integer n) {
                return (n & 1) == 0; // isEven()
              }
            }));
    assertEquals(newArrayList("1", "3", "5"), list);
    assertFalse(
        removeIf(
            transformed,
            new Predicate<Integer>() {
              @Override
              public boolean apply(Integer n) {
                return (n & 1) == 0; // isEven()
              }
            }));
    assertEquals(newArrayList("1", "3", "5"), list);
  }

  @Test
  public void testRemoveIf_noRandomAccess() {
    List<String> list = new LinkedList<>(asList("a", "b", "c", "d", "e"));
    assertTrue(
        removeIf(
            list,
            new Predicate<String>() {
              @Override
              public boolean apply(String s) {
                return s.equals("b") || s.equals("d") || s.equals("f");
              }
            }));
    assertEquals(newArrayList("a", "c", "e"), list);
    assertFalse(
        removeIf(
            list,
            new Predicate<String>() {
              @Override
              public boolean apply(String s) {
                return s.equals("x") || s.equals("y") || s.equals("z");
              }
            }));
    assertEquals(newArrayList("a", "c", "e"), list);
  }

  @Test
  public void testRemoveIf_iterable() {
    List<String> list = new LinkedList<>(asList("a", "b", "c", "d", "e"));
    Iterable<String> iterable =
        new Iterable<String>() {
          @Override
          public Iterator<String> iterator() {
            return list.iterator();
          }
        };
    assertTrue(
        removeIf(
            iterable,
            new Predicate<String>() {
              @Override
              public boolean apply(String s) {
                return s.equals("b") || s.equals("d") || s.equals("f");
              }
            }));
    assertEquals(newArrayList("a", "c", "e"), list);
    assertFalse(
        removeIf(
            iterable,
            new Predicate<String>() {
              @Override
              public boolean apply(String s) {
                return s.equals("x") || s.equals("y") || s.equals("z");
              }
            }));
    assertEquals(newArrayList("a", "c", "e"), list);
  }

  // The Maps returned by Maps.filterEntries(), Maps.filterKeys(), and
  // Maps.filterValues() are not tested with removeIf() since Maps are not
  // Iterable.  Those returned by Iterators.filter() and Iterables.filter()
  // are not tested because they are unmodifiable.

  @Test
  public void testConsumingIterable() {
    // Test data
    List<String> list = new ArrayList<>(asList("a", "b"));

    // Test & Verify
    Iterable<String> consumingIterable = Iterables.consumingIterable(list);
    assertThat(consumingIterable.toString()).isEqualTo("Iterables.consumingIterable(...)");
    Iterator<String> consumingIterator = consumingIterable.iterator();

    assertThat(list).containsExactly("a", "b").inOrder();

    assertTrue(consumingIterator.hasNext());
    assertThat(list).containsExactly("a", "b").inOrder();
    assertThat(consumingIterator.next()).isEqualTo("a");
    assertThat(list).contains("b");

    assertTrue(consumingIterator.hasNext());
    assertThat(consumingIterator.next()).isEqualTo("b");
    assertThat(list).isEmpty();

    assertFalse(consumingIterator.hasNext());
  }

  @GwtIncompatible // ?
  // TODO: Figure out why this is failing in GWT.
  @Test
  public void testConsumingIterable_duelingIterators() {
    // Test data
    List<String> list = new ArrayList<>(asList("a", "b"));

    // Test & Verify
    Iterator<String> i1 = Iterables.consumingIterable(list).iterator();
    Iterator<String> i2 = Iterables.consumingIterable(list).iterator();

    i1.next();
    assertThrows(ConcurrentModificationException.class, () -> i2.next());
  }

  @Test
  public void testConsumingIterable_queue_iterator() {
    List<Integer> items = ImmutableList.of(4, 8, 15, 16, 23, 42);
    new IteratorTester<Integer>(3, UNMODIFIABLE, items, IteratorTester.KnownOrder.KNOWN_ORDER) {
      @Override
      protected Iterator<Integer> newTargetIterator() {
        return Iterables.consumingIterable(new LinkedList<>(items)).iterator();
      }
    }.test();
  }

  @Test
  public void testConsumingIterable_queue_removesFromQueue() {
    Queue<Integer> queue = new LinkedList<>(asList(5, 14));

    Iterator<Integer> consumingIterator = Iterables.consumingIterable(queue).iterator();

    assertEquals(5, queue.peek().intValue());
    assertEquals(5, consumingIterator.next().intValue());

    assertEquals(14, queue.peek().intValue());
    assertTrue(consumingIterator.hasNext());
    assertTrue(queue.isEmpty());
  }

  @Test
  public void testConsumingIterable_noIteratorCall() {
    Queue<Integer> queue = new UnIterableQueue<>(new LinkedList<>(asList(5, 14)));

    Iterator<Integer> consumingIterator = Iterables.consumingIterable(queue).iterator();
    /*
     * Make sure that we can get an element off without calling
     * UnIterableQueue.iterator().
     */
    assertEquals(5, consumingIterator.next().intValue());
  }

  private static class UnIterableQueue<T> extends SimpleForwardingQueue<T> {
    UnIterableQueue(Queue<T> queue) {
      super(queue);
    }

    @Override
    public Iterator<T> iterator() {
      throw new UnsupportedOperationException();
    }
  }

  @Test
  public void testIndexOf_empty() {
    List<String> list = new ArrayList<>();
    assertEquals(-1, Iterables.indexOf(list, equalTo("")));
  }

  @Test
  public void testIndexOf_oneElement() {
    List<String> list = newArrayList("bob");
    assertEquals(0, Iterables.indexOf(list, equalTo("bob")));
    assertEquals(-1, Iterables.indexOf(list, equalTo("jack")));
  }

  @Test
  public void testIndexOf_twoElements() {
    List<String> list = newArrayList("mary", "bob");
    assertEquals(0, Iterables.indexOf(list, equalTo("mary")));
    assertEquals(1, Iterables.indexOf(list, equalTo("bob")));
    assertEquals(-1, Iterables.indexOf(list, equalTo("jack")));
  }

  @Test
  public void testIndexOf_withDuplicates() {
    List<String> list = newArrayList("mary", "bob", "bob", "bob", "sam");
    assertEquals(0, Iterables.indexOf(list, equalTo("mary")));
    assertEquals(1, Iterables.indexOf(list, equalTo("bob")));
    assertEquals(4, Iterables.indexOf(list, equalTo("sam")));
    assertEquals(-1, Iterables.indexOf(list, equalTo("jack")));
  }

  private static final Predicate<CharSequence> STARTSWITH_A =
      new Predicate<CharSequence>() {
        @Override
        public boolean apply(CharSequence input) {
          return (input.length() > 0) && (input.charAt(0) == 'a');
        }
      };

  @SuppressWarnings("UnnecessaryStringBuilder") // false positive in a weird case
  @Test
  public void testIndexOf_genericPredicate() {
    List<CharSequence> sequences = new ArrayList<>();
    sequences.add("bob");
    sequences.add(new StringBuilder("charlie"));
    sequences.add(new StringBuilder("henry"));
    sequences.add(new StringBuilder("apple"));
    sequences.add("lemon");

    assertEquals(3, Iterables.indexOf(sequences, STARTSWITH_A));
  }

  @Test
  public void testIndexOf_genericPredicate2() {
    List<String> sequences = newArrayList("bob", "charlie", "henry", "apple", "lemon");
    assertEquals(3, Iterables.indexOf(sequences, STARTSWITH_A));
  }

  @Test
  public void testMergeSorted_empty() {
    // Setup
    Iterable<Iterable<Integer>> elements = ImmutableList.of();

    // Test
    Iterable<Integer> iterable = mergeSorted(elements, Ordering.natural());

    // Verify
    Iterator<Integer> iterator = iterable.iterator();
    assertFalse(iterator.hasNext());
    assertThrows(NoSuchElementException.class, () -> iterator.next());
  }

  @Test
  public void testMergeSorted_single_empty() {
    // Setup
    Iterable<Integer> iterable0 = ImmutableList.of();
    Iterable<Iterable<Integer>> iterables = ImmutableList.of(iterable0);

    // Test & Verify
    verifyMergeSorted(iterables, ImmutableList.of());
  }

  @Test
  public void testMergeSorted_single() {
    // Setup
    Iterable<Integer> iterable0 = ImmutableList.of(1, 2, 3);
    Iterable<Iterable<Integer>> iterables = ImmutableList.of(iterable0);

    // Test & Verify
    verifyMergeSorted(iterables, iterable0);
  }

  @Test
  public void testMergeSorted_pyramid() {
    List<Iterable<Integer>> iterables = new LinkedList<>();
    List<Integer> allIntegers = new ArrayList<>();

    // Creates iterators like: {{}, {0}, {0, 1}, {0, 1, 2}, ...}
    for (int i = 0; i < 10; i++) {
      List<Integer> list = new LinkedList<>();
      for (int j = 0; j < i; j++) {
        list.add(j);
        allIntegers.add(j);
      }
      iterables.add(Ordering.<Integer>natural().sortedCopy(list));
    }

    verifyMergeSorted(iterables, allIntegers);
  }

  // Like the pyramid, but creates more unique values, along with repeated ones.
  @Test
  public void testMergeSorted_skipping_pyramid() {
    List<Iterable<Integer>> iterables = new LinkedList<>();
    List<Integer> allIntegers = new ArrayList<>();

    for (int i = 0; i < 20; i++) {
      List<Integer> list = new LinkedList<>();
      for (int j = 0; j < i; j++) {
        list.add(j * i);
        allIntegers.add(j * i);
      }
      iterables.add(Ordering.<Integer>natural().sortedCopy(list));
    }

    verifyMergeSorted(iterables, allIntegers);
  }

  @J2ktIncompatible
  @GwtIncompatible // reflection
  @Test
  public void testIterables_nullCheck() throws Exception {
    new ClassSanityTester()
        .forAllPublicStaticMethods(Iterables.class)
        .thatReturn(Iterable.class)
        .testNulls();
  }

  private static void verifyMergeSorted(
      Iterable<Iterable<Integer>> iterables, Iterable<Integer> unsortedExpected) {
    Iterable<Integer> expected = Ordering.<Integer>natural().sortedCopy(unsortedExpected);

    Iterable<Integer> mergedIterator = mergeSorted(iterables, Ordering.natural());

    assertEquals(newLinkedList(expected), newLinkedList(mergedIterator));
  }

  @Test
  public void testMergeSorted_stable_allEqual() {
    ImmutableList<Integer> first = ImmutableList.of(0, 2, 4, 6, 8);
    ImmutableList<Integer> second = ImmutableList.of(1, 3, 5, 7, 9);

    Comparator<Object> comparator = Ordering.allEqual();
    Iterable<Integer> merged = mergeSorted(ImmutableList.of(first, second), comparator);

    assertThat(merged).containsExactly(0, 2, 4, 6, 8, 1, 3, 5, 7, 9).inOrder();
  }
}
