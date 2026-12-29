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

import static com.google.common.base.Predicates.alwaysFalse;
import static com.google.common.base.Predicates.alwaysTrue;
import static com.google.common.base.Predicates.equalTo;
import static com.google.common.collect.Iterables.removeIf;
import static com.google.common.collect.Lists.newArrayList;
import static com.google.common.collect.Maps.immutableEntry;
import static com.google.common.collect.Sets.newHashSet;
import static com.google.common.truth.Truth.assertThat;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static java.util.Collections.nCopies;
import static java.util.Collections.singletonList;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.base.Function;
import com.google.common.base.Functions;
import com.google.common.base.Joiner;
import com.google.common.base.Predicate;
import com.google.common.collect.testing.IteratorFeature;
import com.google.common.collect.testing.IteratorTester;
import com.google.common.testing.NullPointerTester;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.NullUnmarked;
import org.jspecify.annotations.Nullable;
import org.junit.Test;

/**
 * Unit test for {@link FluentIterable}.
 *
 * @author Marcin Mikosik
 */
@GwtCompatible
@NullUnmarked
public class FluentIterableTest {

  @GwtIncompatible // NullPointerTester
  @Test
  public void testNullPointerExceptions() {
    NullPointerTester tester = new NullPointerTester();
    tester.testAllPublicStaticMethods(FluentIterable.class);
  }

  @Test
  public void testFromArrayAndAppend() {
    FluentIterable<TimeUnit> unused = FluentIterable.from(TimeUnit.values()).append(SECONDS);
  }

  @Test
  public void testFromArrayAndIteratorRemove() {
    FluentIterable<TimeUnit> units = FluentIterable.from(TimeUnit.values());
    assertThrows(UnsupportedOperationException.class, () -> removeIf(units, equalTo(SECONDS)));
  }

  @Test
  public void testFrom() {
    assertEquals(
        ImmutableList.of(1, 2, 3, 4),
        newArrayList(FluentIterable.from(ImmutableList.of(1, 2, 3, 4))));
  }

  @SuppressWarnings({
    "deprecation", // test of deprecated method
    // We need to test that from(FluentIterable) really is just a null check.
    "InlineMeInliner",
  })
  @Test
  public void testFrom_alreadyFluentIterable() {
    FluentIterable<Integer> iterable = FluentIterable.from(asList(1));
    assertThat(FluentIterable.from(iterable)).isSameInstanceAs(iterable);
  }

  @Test
  public void testOf() {
    assertEquals(ImmutableList.of(1, 2, 3, 4), newArrayList(FluentIterable.of(1, 2, 3, 4)));
  }

  @Test
  public void testFromArray() {
    assertEquals(
        ImmutableList.of("1", "2", "3", "4"),
        newArrayList(FluentIterable.from(new Object[] {"1", "2", "3", "4"})));
  }

  @Test
  public void testOf_empty() {
    assertEquals(ImmutableList.of(), newArrayList(FluentIterable.of()));
  }

  // Exhaustive tests are in IteratorsTest. These are copied from IterablesTest.
  @Test
  public void testConcatIterable() {
    List<Integer> list1 = newArrayList(1);
    List<Integer> list2 = newArrayList(4);

    List<List<Integer>> input = newArrayList(list1, list2);

    FluentIterable<Integer> result = FluentIterable.concat(input);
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
    FluentIterable<Integer> result = FluentIterable.concat(list1, list2, list3, list4, list5);
    assertEquals(asList(1, 4, 7, 8, 9, 10), newArrayList(result));
    assertThat(result.toString()).isEqualTo("[1, 4, 7, 8, 9, 10]");
  }

  @Test
  public void testConcatNullPointerException() {
    List<Integer> list1 = newArrayList(1);
    List<Integer> list2 = newArrayList(4);

    assertThrows(NullPointerException.class, () -> FluentIterable.concat(list1, null, list2));
  }

  @Test
  public void testConcatPeformingFiniteCycle() {
    Iterable<Integer> iterable = asList(1, 2, 3);
    int n = 4;
    FluentIterable<Integer> repeated = FluentIterable.concat(nCopies(n, iterable));
    assertThat(repeated).containsExactly(1, 2, 3, 1, 2, 3, 1, 2, 3, 1, 2, 3).inOrder();
  }

  interface X {}

  interface Y {}

  static class A implements X, Y {}

  static class B implements X, Y {}

  /**
   * This test passes if the {@code concat(…).filter(…).filter(…)} statement at the end compiles.
   * That statement compiles only if {@link FluentIterable#concat concat(aIterable, bIterable)}
   * returns a {@link FluentIterable} of elements of an anonymous type whose supertypes are the <a
   * href="https://docs.oracle.com/javase/specs/jls/se27/html/jls-4.html#jls-4.9">intersection</a>
   * of the supertypes of {@code A} and the supertypes of {@code B}.
   */
  @Test
  public void testConcatIntersectionType() {
    Iterable<A> aIterable = ImmutableList.of();
    Iterable<B> bIterable = ImmutableList.of();

    Predicate<X> xPredicate = alwaysTrue();
    Predicate<Y> yPredicate = alwaysTrue();

    FluentIterable<?> unused =
        FluentIterable.concat(aIterable, bIterable).filter(xPredicate).filter(yPredicate);

    /* The following fails to compile:
     *
     * The method append(Iterable<? extends FluentIterableTest.A>) in the type
     * FluentIterable<FluentIterableTest.A> is not applicable for the arguments
     * (Iterable<FluentIterableTest.B>)
     */
    // FluentIterable.from(aIterable).append(bIterable);

    /* The following fails to compile:
     *
     * The method filter(Predicate<? super Object>) in the type FluentIterable<Object> is not
     * applicable for the arguments (Predicate<FluentIterableTest.X>)
     */
    // FluentIterable.of().append(aIterable).append(bIterable).filter(xPredicate);
  }

  @Test
  public void testSize0() {
    assertEquals(0, FluentIterable.<String>of().size());
  }

  @Test
  public void testSize1Collection() {
    assertEquals(1, FluentIterable.from(asList("a")).size());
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
    assertEquals(2, FluentIterable.from(iterable).size());
  }

  @Test
  public void testSize_collectionDoesntIterate() {
    List<Integer> nums = asList(1, 2, 3, 4, 5);
    List<Integer> collection =
        new ArrayList<Integer>(nums) {
          @Override
          public Iterator<Integer> iterator() {
            throw new AssertionError("Don't iterate me!");
          }
        };
    assertEquals(5, FluentIterable.from(collection).size());
  }

  @Test
  public void testContains_nullSetYes() {
    Iterable<String> set = newHashSet("a", null, "b");
    assertTrue(FluentIterable.from(set).contains(null));
  }

  @Test
  public void testContains_nullSetNo() {
    Iterable<String> set = ImmutableSortedSet.of("a", "b");
    assertFalse(FluentIterable.from(set).contains(null));
  }

  @Test
  public void testContains_nullIterableYes() {
    Iterable<String> iterable = iterable("a", null, "b");
    assertTrue(FluentIterable.from(iterable).contains(null));
  }

  @Test
  public void testContains_nullIterableNo() {
    Iterable<String> iterable = iterable("a", "b");
    assertFalse(FluentIterable.from(iterable).contains(null));
  }

  @Test
  public void testContains_nonNullSetYes() {
    Iterable<String> set = newHashSet("a", null, "b");
    assertTrue(FluentIterable.from(set).contains("b"));
  }

  @Test
  public void testContains_nonNullSetNo() {
    Iterable<String> set = newHashSet("a", "b");
    assertFalse(FluentIterable.from(set).contains("c"));
  }

  @Test
  public void testContains_nonNullIterableYes() {
    Iterable<String> set = iterable("a", null, "b");
    assertTrue(FluentIterable.from(set).contains("b"));
  }

  @Test
  public void testContains_nonNullIterableNo() {
    Iterable<String> iterable = iterable("a", "b");
    assertFalse(FluentIterable.from(iterable).contains("c"));
  }

  @Test
  public void testOfToString() {
    assertThat(FluentIterable.of("yam", "bam", "jam", "ham").toString())
        .isEqualTo("[yam, bam, jam, ham]");
  }

  @Test
  public void testToString() {
    assertThat(FluentIterable.from(emptyList()).toString()).isEqualTo("[]");
    assertThat(FluentIterable.<String>of().toString()).isEqualTo("[]");

    assertThat(FluentIterable.from(asList("yam", "bam", "jam", "ham")).toString())
        .isEqualTo("[yam, bam, jam, ham]");
  }

  @Test
  public void testCycle() {
    FluentIterable<String> cycle = FluentIterable.from(asList("a", "b")).cycle();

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
    assertThat(cycle.iterator().next()).isEqualTo("a");
  }

  @Test
  public void testCycle_emptyIterable() {
    FluentIterable<Integer> cycle = FluentIterable.<Integer>of().cycle();
    assertFalse(cycle.iterator().hasNext());
  }

  @Test
  public void testCycle_removingAllElementsStopsCycle() {
    FluentIterable<Integer> cycle = fluent(1, 2).cycle();
    Iterator<Integer> iterator = cycle.iterator();
    iterator.next();
    iterator.remove();
    iterator.next();
    iterator.remove();
    assertFalse(iterator.hasNext());
    assertFalse(cycle.iterator().hasNext());
  }

  @Test
  public void testAppend() {
    FluentIterable<Integer> result =
        FluentIterable.from(asList(1, 2, 3)).append(newArrayList(4, 5, 6));
    assertEquals(asList(1, 2, 3, 4, 5, 6), newArrayList(result));
    assertThat(result.toString()).isEqualTo("[1, 2, 3, 4, 5, 6]");

    result = FluentIterable.from(asList(1, 2, 3)).append(4, 5, 6);
    assertEquals(asList(1, 2, 3, 4, 5, 6), newArrayList(result));
    assertThat(result.toString()).isEqualTo("[1, 2, 3, 4, 5, 6]");
  }

  @Test
  public void testAppend_toEmpty() {
    FluentIterable<Integer> result = FluentIterable.<Integer>of().append(newArrayList(1, 2, 3));
    assertEquals(asList(1, 2, 3), newArrayList(result));
  }

  @Test
  public void testAppend_emptyList() {
    FluentIterable<Integer> result =
        FluentIterable.from(asList(1, 2, 3)).append(new ArrayList<Integer>());
    assertEquals(asList(1, 2, 3), newArrayList(result));
  }

  @Test
  public void testAppend_nullPointerException() {
    assertThrows(
        NullPointerException.class,
        () -> FluentIterable.from(asList(1, 2)).append((List<Integer>) null));
  }

  /*
   * Tests for partition(int size) method.
   */

  @Test
  public void testFilter() {
    FluentIterable<String> filtered =
        FluentIterable.from(asList("foo", "bar")).filter(equalTo("foo"));

    List<String> expected = singletonList("foo");
    List<String> actual = newArrayList(filtered);
    assertEquals(expected, actual);
    assertCanIterateAgain(filtered);
    assertThat(filtered.toString()).isEqualTo("[foo]");
  }

  private static class TypeA {}

  private interface TypeB {}

  private static class HasBoth extends TypeA implements TypeB {}

  @GwtIncompatible // Iterables.filter(Iterable, Class)
  @Test
  public void testFilterByType() {
    HasBoth hasBoth = new HasBoth();
    FluentIterable<TypeA> alist =
        FluentIterable.from(asList(new TypeA(), new TypeA(), hasBoth, new TypeA()));
    Iterable<TypeB> blist = alist.filter(TypeB.class);
    assertThat(blist).containsExactly(hasBoth).inOrder();
  }

  @Test
  public void testAnyMatch() {
    ArrayList<String> list = new ArrayList<>();
    FluentIterable<String> iterable = FluentIterable.from(list);
    Predicate<String> predicate = equalTo("pants");

    assertFalse(iterable.anyMatch(predicate));
    list.add("cool");
    assertFalse(iterable.anyMatch(predicate));
    list.add("pants");
    assertTrue(iterable.anyMatch(predicate));
  }

  @Test
  public void testAllMatch() {
    List<String> list = new ArrayList<>();
    FluentIterable<String> iterable = FluentIterable.from(list);
    Predicate<String> predicate = equalTo("cool");

    assertTrue(iterable.allMatch(predicate));
    list.add("cool");
    assertTrue(iterable.allMatch(predicate));
    list.add("pants");
    assertFalse(iterable.allMatch(predicate));
  }

  @Test
  public void testFirstMatch() {
    FluentIterable<String> iterable = FluentIterable.from(newArrayList("cool", "pants"));
    assertThat(iterable.firstMatch(equalTo("cool"))).hasValue("cool");
    assertThat(iterable.firstMatch(equalTo("pants"))).hasValue("pants");
    assertThat(iterable.firstMatch(alwaysFalse())).isAbsent();
    assertThat(iterable.firstMatch(alwaysTrue())).hasValue("cool");
  }

  private static final class IntegerValueOfFunction implements Function<String, Integer> {
    @Override
    public Integer apply(@Nullable String from) {
      return Integer.valueOf(from);
    }
  }

  @Test
  public void testTransformWith() {
    List<String> input = asList("1", "2", "3");
    Iterable<Integer> iterable = FluentIterable.from(input).transform(new IntegerValueOfFunction());

    assertEquals(asList(1, 2, 3), newArrayList(iterable));
    assertCanIterateAgain(iterable);
    assertThat(iterable.toString()).isEqualTo("[1, 2, 3]");
  }

  @Test
  public void testTransformWith_poorlyBehavedTransform() {
    List<String> input = asList("1", null, "3");
    Iterable<Integer> iterable = FluentIterable.from(input).transform(new IntegerValueOfFunction());

    Iterator<Integer> resultIterator = iterable.iterator();
    resultIterator.next();

    assertThrows(NumberFormatException.class, () -> resultIterator.next());
  }

  private static final class StringValueOfFunction implements Function<Integer, String> {
    @Override
    public String apply(@Nullable Integer from) {
      return String.valueOf(from);
    }
  }

  @Test
  public void testTransformWith_nullFriendlyTransform() {
    List<Integer> input = asList(1, 2, null, 3);
    Iterable<String> result = FluentIterable.from(input).transform(new StringValueOfFunction());

    assertEquals(asList("1", "2", "null", "3"), newArrayList(result));
  }

  private static final class RepeatedStringValueOfFunction
      implements Function<Integer, List<String>> {
    @Override
    public List<String> apply(Integer from) {
      String value = String.valueOf(from);
      return ImmutableList.of(value, value);
    }
  }

  @Test
  public void testTransformAndConcat() {
    List<Integer> input = asList(1, 2, 3);
    Iterable<String> result =
        FluentIterable.from(input).transformAndConcat(new RepeatedStringValueOfFunction());
    assertEquals(asList("1", "1", "2", "2", "3", "3"), newArrayList(result));
  }

  private static final class RepeatedStringValueOfWildcardFunction
      implements Function<Integer, List<? extends String>> {
    @Override
    public List<String> apply(Integer from) {
      String value = String.valueOf(from);
      return ImmutableList.of(value, value);
    }
  }

  @Test
  public void testTransformAndConcat_wildcardFunctionGenerics() {
    List<Integer> input = asList(1, 2, 3);
    FluentIterable<String> unused =
        FluentIterable.from(input).transformAndConcat(new RepeatedStringValueOfWildcardFunction());
  }

  @Test
  public void testFirst_list() {
    List<String> list = newArrayList("a", "b", "c");
    assertThat(FluentIterable.from(list).first()).hasValue("a");
  }

  @Test
  public void testFirst_null() {
    List<String> list = newArrayList(null, "a", "b");
    assertThrows(NullPointerException.class, () -> FluentIterable.from(list).first());
  }

  @Test
  public void testFirst_emptyList() {
    List<String> list = emptyList();
    assertThat(FluentIterable.from(list).first()).isAbsent();
  }

  @Test
  public void testFirst_sortedSet() {
    SortedSet<String> sortedSet = ImmutableSortedSet.of("b", "c", "a");
    assertThat(FluentIterable.from(sortedSet).first()).hasValue("a");
  }

  @Test
  public void testFirst_emptySortedSet() {
    SortedSet<String> sortedSet = ImmutableSortedSet.of();
    assertThat(FluentIterable.from(sortedSet).first()).isAbsent();
  }

  @Test
  public void testFirst_iterable() {
    Set<String> set = ImmutableSet.of("a", "b", "c");
    assertThat(FluentIterable.from(set).first()).hasValue("a");
  }

  @Test
  public void testFirst_emptyIterable() {
    Set<String> set = new HashSet<>();
    assertThat(FluentIterable.from(set).first()).isAbsent();
  }

  @Test
  public void testLast_list() {
    List<String> list = newArrayList("a", "b", "c");
    assertThat(FluentIterable.from(list).last()).hasValue("c");
  }

  @Test
  public void testLast_null() {
    List<String> list = newArrayList("a", "b", null);
    assertThrows(NullPointerException.class, () -> FluentIterable.from(list).last());
  }

  @Test
  public void testLast_emptyList() {
    List<String> list = emptyList();
    assertThat(FluentIterable.from(list).last()).isAbsent();
  }

  @Test
  public void testLast_sortedSet() {
    SortedSet<String> sortedSet = ImmutableSortedSet.of("b", "c", "a");
    assertThat(FluentIterable.from(sortedSet).last()).hasValue("c");
  }

  @Test
  public void testLast_emptySortedSet() {
    SortedSet<String> sortedSet = ImmutableSortedSet.of();
    assertThat(FluentIterable.from(sortedSet).last()).isAbsent();
  }

  @Test
  public void testLast_iterable() {
    Set<String> set = ImmutableSet.of("a", "b", "c");
    assertThat(FluentIterable.from(set).last()).hasValue("c");
  }

  @Test
  public void testLast_emptyIterable() {
    Set<String> set = new HashSet<>();
    assertThat(FluentIterable.from(set).last()).isAbsent();
  }

  @Test
  public void testSkip_simple() {
    Collection<String> set = ImmutableSet.of("a", "b", "c", "d", "e");
    assertEquals(newArrayList("c", "d", "e"), newArrayList(FluentIterable.from(set).skip(2)));
    assertThat(FluentIterable.from(set).skip(2).toString()).isEqualTo("[c, d, e]");
  }

  @Test
  public void testSkip_simpleList() {
    Collection<String> list = newArrayList("a", "b", "c", "d", "e");
    assertEquals(newArrayList("c", "d", "e"), newArrayList(FluentIterable.from(list).skip(2)));
    assertThat(FluentIterable.from(list).skip(2).toString()).isEqualTo("[c, d, e]");
  }

  @Test
  public void testSkip_pastEnd() {
    Collection<String> set = ImmutableSet.of("a", "b");
    assertEquals(emptyList(), newArrayList(FluentIterable.from(set).skip(20)));
  }

  @Test
  public void testSkip_pastEndList() {
    Collection<String> list = newArrayList("a", "b");
    assertEquals(emptyList(), newArrayList(FluentIterable.from(list).skip(20)));
  }

  @Test
  public void testSkip_skipNone() {
    Collection<String> set = ImmutableSet.of("a", "b");
    assertEquals(newArrayList("a", "b"), newArrayList(FluentIterable.from(set).skip(0)));
  }

  @Test
  public void testSkip_skipNoneList() {
    Collection<String> list = newArrayList("a", "b");
    assertEquals(newArrayList("a", "b"), newArrayList(FluentIterable.from(list).skip(0)));
  }

  @Test
  public void testSkip_iterator() {
    new IteratorTester<Integer>(
        5, IteratorFeature.MODIFIABLE, newArrayList(2, 3), IteratorTester.KnownOrder.KNOWN_ORDER) {
      @Override
      protected Iterator<Integer> newTargetIterator() {
        Collection<Integer> collection = new LinkedHashSet<>();
        Collections.addAll(collection, 1, 2, 3);
        return FluentIterable.from(collection).skip(1).iterator();
      }
    }.test();
  }

  @Test
  public void testSkip_iteratorList() {
    new IteratorTester<Integer>(
        5, IteratorFeature.MODIFIABLE, newArrayList(2, 3), IteratorTester.KnownOrder.KNOWN_ORDER) {
      @Override
      protected Iterator<Integer> newTargetIterator() {
        return FluentIterable.from(newArrayList(1, 2, 3)).skip(1).iterator();
      }
    }.test();
  }

  @Test
  public void testSkip_nonStructurallyModifiedList() {
    List<String> list = newArrayList("a", "b", "c");
    FluentIterable<String> tail = FluentIterable.from(list).skip(1);
    Iterator<String> tailIterator = tail.iterator();
    list.set(2, "c2");
    assertThat(tailIterator.next()).isEqualTo("b");
    assertThat(tailIterator.next()).isEqualTo("c2");
    assertFalse(tailIterator.hasNext());
  }

  @Test
  public void testSkip_structurallyModifiedSkipSome() {
    Collection<String> set = new LinkedHashSet<>();
    Collections.addAll(set, "a", "b", "c");
    FluentIterable<String> tail = FluentIterable.from(set).skip(1);
    set.remove("b");
    set.addAll(newArrayList("X", "Y", "Z"));
    assertThat(tail).containsExactly("c", "X", "Y", "Z").inOrder();
  }

  @Test
  public void testSkip_structurallyModifiedSkipSomeList() {
    List<String> list = newArrayList("a", "b", "c");
    FluentIterable<String> tail = FluentIterable.from(list).skip(1);
    list.subList(1, 3).clear();
    list.addAll(0, newArrayList("X", "Y", "Z"));
    assertThat(tail).containsExactly("Y", "Z", "a").inOrder();
  }

  @Test
  public void testSkip_structurallyModifiedSkipAll() {
    Collection<String> set = new LinkedHashSet<>();
    Collections.addAll(set, "a", "b", "c");
    FluentIterable<String> tail = FluentIterable.from(set).skip(2);
    set.remove("a");
    set.remove("b");
    assertFalse(tail.iterator().hasNext());
  }

  @Test
  public void testSkip_structurallyModifiedSkipAllList() {
    List<String> list = newArrayList("a", "b", "c");
    FluentIterable<String> tail = FluentIterable.from(list).skip(2);
    list.subList(0, 2).clear();
    assertThat(tail).isEmpty();
  }

  @Test
  public void testSkip_illegalArgument() {
    assertThrows(
        IllegalArgumentException.class, () -> FluentIterable.from(asList("a", "b", "c")).skip(-1));
  }

  @Test
  public void testLimit() {
    Iterable<String> iterable = newArrayList("foo", "bar", "baz");
    FluentIterable<String> limited = FluentIterable.from(iterable).limit(2);

    assertEquals(ImmutableList.of("foo", "bar"), newArrayList(limited));
    assertCanIterateAgain(limited);
    assertThat(limited.toString()).isEqualTo("[foo, bar]");
  }

  @Test
  public void testLimit_illegalArgument() {
    assertThrows(
        IllegalArgumentException.class,
        () -> FluentIterable.from(newArrayList("a", "b", "c")).limit(-1));
  }

  @Test
  public void testIsEmpty() {
    assertTrue(FluentIterable.from(Collections.emptyList()).isEmpty());
    assertFalse(FluentIterable.from(newArrayList("foo")).isEmpty());
  }

  @Test
  public void testToList() {
    assertEquals(newArrayList(1, 2, 3, 4), fluent(1, 2, 3, 4).toList());
  }

  @Test
  public void testToList_empty() {
    assertTrue(fluent().toList().isEmpty());
  }

  @Test
  public void testToSortedList_withComparator() {
    assertEquals(
        newArrayList(4, 3, 2, 1),
        fluent(4, 1, 3, 2).toSortedList(Ordering.<Integer>natural().reverse()));
  }

  @Test
  public void testToSortedList_withDuplicates() {
    assertEquals(
        newArrayList(4, 3, 1, 1),
        fluent(1, 4, 1, 3).toSortedList(Ordering.<Integer>natural().reverse()));
  }

  @Test
  public void testToSet() {
    assertThat(fluent(1, 2, 3, 4).toSet()).containsExactly(1, 2, 3, 4).inOrder();
  }

  @Test
  public void testToSet_removeDuplicates() {
    assertThat(fluent(1, 2, 1, 2).toSet()).containsExactly(1, 2).inOrder();
  }

  @Test
  public void testToSet_empty() {
    assertTrue(fluent().toSet().isEmpty());
  }

  @Test
  public void testToSortedSet() {
    assertThat(fluent(1, 4, 2, 3).toSortedSet(Ordering.<Integer>natural().reverse()))
        .containsExactly(4, 3, 2, 1)
        .inOrder();
  }

  @Test
  public void testToSortedSet_removeDuplicates() {
    assertThat(fluent(1, 4, 1, 3).toSortedSet(Ordering.<Integer>natural().reverse()))
        .containsExactly(4, 3, 1)
        .inOrder();
  }

  @Test
  public void testToMultiset() {
    assertThat(fluent(1, 2, 1, 3, 2, 4).toMultiset()).containsExactly(1, 1, 2, 2, 3, 4).inOrder();
  }

  @Test
  public void testToMultiset_empty() {
    assertThat(fluent().toMultiset()).isEmpty();
  }

  @Test
  public void testToMap() {
    assertThat(fluent(1, 2, 3).toMap(Functions.toStringFunction()).entrySet())
        .containsExactly(immutableEntry(1, "1"), immutableEntry(2, "2"), immutableEntry(3, "3"))
        .inOrder();
  }

  @Test
  public void testToMap_nullKey() {
    assertThrows(
        NullPointerException.class, () -> fluent(1, null, 2).toMap(Functions.constant("foo")));
  }

  @Test
  public void testToMap_nullValue() {
    assertThrows(NullPointerException.class, () -> fluent(1, 2, 3).toMap(Functions.constant(null)));
  }

  @Test
  public void testIndex() {
    ImmutableListMultimap<Integer, String> expected =
        ImmutableListMultimap.<Integer, String>builder()
            .putAll(3, "one", "two")
            .put(5, "three")
            .put(4, "four")
            .build();
    ImmutableListMultimap<Integer, String> index =
        FluentIterable.from(asList("one", "two", "three", "four"))
            .index(
                new Function<String, Integer>() {
                  @Override
                  public Integer apply(String input) {
                    return input.length();
                  }
                });
    assertEquals(expected, index);
  }

  @Test
  public void testIndex_nullKey() {
    assertThrows(NullPointerException.class, () -> fluent(1, 2, 3).index(Functions.constant(null)));
  }

  @Test
  public void testIndex_nullValue() {
    assertThrows(
        NullPointerException.class, () -> fluent(1, null, 2).index(Functions.constant("foo")));
  }

  @Test
  public void testUniqueIndex() {
    ImmutableMap<Integer, String> expected = ImmutableMap.of(3, "two", 5, "three", 4, "four");
    ImmutableMap<Integer, String> index =
        FluentIterable.from(asList("two", "three", "four"))
            .uniqueIndex(
                new Function<String, Integer>() {
                  @Override
                  public Integer apply(String input) {
                    return input.length();
                  }
                });
    assertEquals(expected, index);
  }

  @Test
  public void testUniqueIndex_duplicateKey() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            FluentIterable.from(asList("one", "two", "three", "four"))
                .uniqueIndex(
                    new Function<String, Integer>() {
                      @Override
                      public Integer apply(String input) {
                        return input.length();
                      }
                    }));
  }

  @Test
  public void testUniqueIndex_nullKey() {
    assertThrows(
        NullPointerException.class, () -> fluent(1, 2, 3).uniqueIndex(Functions.constant(null)));
  }

  @Test
  public void testUniqueIndex_nullValue() {
    assertThrows(
        NullPointerException.class,
        () ->
            fluent(1, null, 2)
                .uniqueIndex(
                    new Function<Integer, Object>() {
                      @Override
                      public Object apply(@Nullable Integer input) {
                        return String.valueOf(input);
                      }
                    }));
  }

  @Test
  public void testCopyInto_list() {
    assertThat(fluent(1, 3, 5).copyInto(newArrayList(1, 2)))
        .containsExactly(1, 2, 1, 3, 5)
        .inOrder();
  }

  @Test
  public void testCopyInto_set() {
    assertThat(fluent(1, 3, 5).copyInto(newHashSet(1, 2))).containsExactly(1, 2, 3, 5);
  }

  @Test
  public void testCopyInto_setAllDuplicates() {
    assertThat(fluent(1, 3, 5).copyInto(newHashSet(1, 2, 3, 5))).containsExactly(1, 2, 3, 5);
  }

  @Test
  public void testCopyInto_nonCollection() {
    ArrayList<Integer> list = newArrayList(1, 2, 3);

    ArrayList<Integer> iterList = newArrayList(9, 8, 7);
    Iterable<Integer> iterable =
        new Iterable<Integer>() {
          @Override
          public Iterator<Integer> iterator() {
            return iterList.iterator();
          }
        };

    assertThat(FluentIterable.from(iterable).copyInto(list))
        .containsExactly(1, 2, 3, 9, 8, 7)
        .inOrder();
  }

  @Test
  public void testJoin() {
    assertThat(fluent(2, 1, 3, 4).join(Joiner.on(","))).isEqualTo("2,1,3,4");
  }

  @Test
  public void testJoin_empty() {
    assertThat(fluent().join(Joiner.on(","))).isEqualTo("");
  }

  @Test
  public void testGet() {
    assertThat(FluentIterable.from(newArrayList("a", "b", "c")).get(0)).isEqualTo("a");
    assertThat(FluentIterable.from(newArrayList("a", "b", "c")).get(1)).isEqualTo("b");
    assertThat(FluentIterable.from(newArrayList("a", "b", "c")).get(2)).isEqualTo("c");
  }

  @Test
  public void testGet_outOfBounds() {
    assertThrows(
        IndexOutOfBoundsException.class,
        () -> FluentIterable.from(newArrayList("a", "b", "c")).get(-1));

    assertThrows(
        IndexOutOfBoundsException.class,
        () -> FluentIterable.from(newArrayList("a", "b", "c")).get(3));
  }

  /*
   * Full and proper black-box testing of a Stream-returning method is extremely involved, and is
   * overkill when nearly all Streams are produced using well-tested JDK calls. So, we cheat and
   * just test that the toArray() contents are as expected.
   */
  @Test
  public void testStream() {
    assertThat(FluentIterable.of().stream()).isEmpty();
    assertThat(FluentIterable.of("a").stream()).containsExactly("a");
    assertThat(FluentIterable.of(1, 2, 3).stream().filter(n -> n > 1)).containsExactly(2, 3);
  }

  private static void assertCanIterateAgain(Iterable<?> iterable) {
    for (Object unused : iterable) {
      // do nothing
    }
  }

  private static FluentIterable<Integer> fluent(Integer... elements) {
    return FluentIterable.from(newArrayList(elements));
  }

  private static Iterable<String> iterable(String... elements) {
    List<String> list = asList(elements);
    return new Iterable<String>() {
      @Override
      public Iterator<String> iterator() {
        return list.iterator();
      }
    };
  }
}
