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

import static com.google.common.base.Preconditions.checkNotNull;
import static com.google.common.collect.Iterables.elementsEqual;
import static com.google.common.collect.Lists.cartesianProduct;
import static com.google.common.collect.Lists.charactersOf;
import static com.google.common.collect.Lists.computeArrayListCapacity;
import static com.google.common.collect.Lists.newArrayList;
import static com.google.common.collect.Lists.newArrayListWithCapacity;
import static com.google.common.collect.Lists.newArrayListWithExpectedSize;
import static com.google.common.collect.Lists.newCopyOnWriteArrayList;
import static com.google.common.collect.Lists.newLinkedList;
import static com.google.common.collect.Lists.partition;
import static com.google.common.collect.Lists.transform;
import static com.google.common.collect.testing.IteratorFeature.UNMODIFIABLE;
import static com.google.common.testing.SerializableTester.reserializeAndAssert;
import static com.google.common.truth.Truth.assertThat;
import static java.lang.System.arraycopy;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static java.util.Collections.nCopies;
import static java.util.Collections.singletonList;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.base.Function;
import com.google.common.base.Functions;
import com.google.common.collect.ForwardingList.SimpleForwardingList;
import com.google.common.collect.testing.IteratorTester;
import com.google.common.collect.testing.ListTestSuiteBuilder;
import com.google.common.collect.testing.TestStringListGenerator;
import com.google.common.collect.testing.features.CollectionFeature;
import com.google.common.collect.testing.features.CollectionSize;
import com.google.common.collect.testing.features.ListFeature;
import com.google.common.collect.testing.google.ListGenerators.CharactersOfCharSequenceGenerator;
import com.google.common.collect.testing.google.ListGenerators.CharactersOfStringGenerator;
import com.google.common.testing.NullPointerTester;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.ListIterator;
import java.util.NoSuchElementException;
import java.util.RandomAccess;
import java.util.Spliterator;
import java.util.concurrent.CopyOnWriteArrayList;
import junit.framework.Test;
import junit.framework.TestCase;
import junit.framework.TestSuite;
import org.jspecify.annotations.NullMarked;

/**
 * Unit test for {@code Lists}.
 *
 * @author Kevin Bourrillion
 * @author Mike Bostock
 * @author Jared Levy
 */
@GwtCompatible
@NullMarked
// Truth can't support isInstanceOf for interface types under J2CL
@SuppressWarnings({"IsInstanceOfTruth", "IsNotInstanceOfTruth"})
public class ListsTest extends TestCase {

  private static final Collection<Integer> SOME_COLLECTION = asList(0, 1, 1);

  private static final Iterable<Integer> SOME_ITERABLE = new SomeIterable();

  private static final class RemoveFirstFunction implements Function<String, String>, Serializable {
    @Override
    public String apply(String from) {
      return from.isEmpty() ? from : from.substring(1);
    }
  }

  private static class SomeIterable implements Iterable<Integer>, Serializable {
    @Override
    public Iterator<Integer> iterator() {
      return SOME_COLLECTION.iterator();
    }

    @GwtIncompatible @J2ktIncompatible private static final long serialVersionUID = 0;
  }

  private static final ImmutableList<Integer> SOME_LIST = ImmutableList.of(1, 2, 3, 4);

  private static final List<Integer> SOME_SEQUENTIAL_LIST = new LinkedList<>(asList(1, 2, 3, 4));

  private static final List<String> SOME_STRING_LIST = asList("1", "2", "3", "4");

  private static final Function<Number, String> SOME_FUNCTION = new SomeFunction();

  private static class SomeFunction implements Function<Number, String>, Serializable {
    @Override
    public String apply(Number n) {
      return String.valueOf(n);
    }

    @GwtIncompatible @J2ktIncompatible private static final long serialVersionUID = 0;
  }

  @J2ktIncompatible
  @GwtIncompatible // suite
  @AndroidIncompatible // test-suite builders
  public static Test suite() {
    TestSuite suite = new TestSuite();
    suite.addTestSuite(ListsTest.class);

    suite.addTest(
        ListTestSuiteBuilder.using(
                new TestStringListGenerator() {
                  @Override
                  protected List<String> create(String[] elements) {
                    String[] rest = new String[elements.length - 1];
                    arraycopy(elements, 1, rest, 0, elements.length - 1);
                    return Lists.asList(elements[0], rest);
                  }
                })
            .named("Lists.asList, 2 parameter")
            .withFeatures(
                CollectionSize.SEVERAL,
                CollectionSize.ONE,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.ALLOWS_NULL_VALUES)
            .createTestSuite());

    suite.addTest(
        ListTestSuiteBuilder.using(
                new TestStringListGenerator() {
                  @Override
                  protected List<String> create(String[] elements) {
                    String[] rest = new String[elements.length - 2];
                    arraycopy(elements, 2, rest, 0, elements.length - 2);
                    return Lists.asList(elements[0], elements[1], rest);
                  }
                })
            .named("Lists.asList, 3 parameter")
            .withFeatures(
                CollectionSize.SEVERAL,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.ALLOWS_NULL_VALUES)
            .createTestSuite());

    Function<String, String> removeFirst = new RemoveFirstFunction();

    suite.addTest(
        ListTestSuiteBuilder.using(
                new TestStringListGenerator() {
                  @Override
                  protected List<String> create(String[] elements) {
                    List<String> fromList = new ArrayList<>();
                    for (String element : elements) {
                      fromList.add("q" + checkNotNull(element));
                    }
                    return transform(fromList, removeFirst);
                  }
                })
            .named("Lists.transform, random access, no nulls")
            .withFeatures(
                CollectionSize.ANY,
                ListFeature.REMOVE_OPERATIONS,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    suite.addTest(
        ListTestSuiteBuilder.using(
                new TestStringListGenerator() {
                  @Override
                  protected List<String> create(String[] elements) {
                    List<String> fromList = new LinkedList<>();
                    for (String element : elements) {
                      fromList.add("q" + checkNotNull(element));
                    }
                    return transform(fromList, removeFirst);
                  }
                })
            .named("Lists.transform, sequential access, no nulls")
            .withFeatures(
                CollectionSize.ANY,
                ListFeature.REMOVE_OPERATIONS,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    suite.addTest(
        ListTestSuiteBuilder.using(
                new TestStringListGenerator() {
                  @Override
                  protected List<String> create(String[] elements) {
                    List<String> fromList = newArrayList(elements);
                    return transform(fromList, Functions.identity());
                  }
                })
            .named("Lists.transform, random access, nulls")
            .withFeatures(
                CollectionSize.ANY,
                ListFeature.REMOVE_OPERATIONS,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.ALLOWS_NULL_VALUES)
            .createTestSuite());

    suite.addTest(
        ListTestSuiteBuilder.using(
                new TestStringListGenerator() {
                  @Override
                  protected List<String> create(String[] elements) {
                    List<String> fromList = new LinkedList<>(asList(elements));
                    return transform(fromList, Functions.identity());
                  }
                })
            .named("Lists.transform, sequential access, nulls")
            .withFeatures(
                CollectionSize.ANY,
                ListFeature.REMOVE_OPERATIONS,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.ALLOWS_NULL_VALUES)
            .createTestSuite());

    suite.addTest(
        ListTestSuiteBuilder.using(
                new TestStringListGenerator() {
                  @Override
                  protected List<String> create(String[] elements) {
                    List<String> list = new ArrayList<>();
                    for (int i = elements.length - 1; i >= 0; i--) {
                      list.add(elements[i]);
                    }
                    return Lists.reverse(list);
                  }
                })
            .named("Lists.reverse[ArrayList]")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.ALLOWS_NULL_VALUES,
                ListFeature.GENERAL_PURPOSE)
            .createTestSuite());

    suite.addTest(
        ListTestSuiteBuilder.using(
                new TestStringListGenerator() {
                  @Override
                  protected List<String> create(String[] elements) {
                    String[] reverseElements = new String[elements.length];
                    for (int i = elements.length - 1, j = 0; i >= 0; i--, j++) {
                      reverseElements[j] = elements[i];
                    }
                    return Lists.reverse(asList(reverseElements));
                  }
                })
            .named("Lists.reverse[Arrays.asList]")
            .withFeatures(
                CollectionSize.ANY, CollectionFeature.ALLOWS_NULL_VALUES, ListFeature.SUPPORTS_SET)
            .createTestSuite());

    suite.addTest(
        ListTestSuiteBuilder.using(
                new TestStringListGenerator() {
                  @Override
                  protected List<String> create(String[] elements) {
                    List<String> list = new LinkedList<>();
                    for (int i = elements.length - 1; i >= 0; i--) {
                      list.add(elements[i]);
                    }
                    return Lists.reverse(list);
                  }
                })
            .named("Lists.reverse[LinkedList]")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.ALLOWS_NULL_VALUES,
                ListFeature.GENERAL_PURPOSE)
            .createTestSuite());

    suite.addTest(
        ListTestSuiteBuilder.using(
                new TestStringListGenerator() {
                  @Override
                  protected List<String> create(String[] elements) {
                    ImmutableList.Builder<String> builder = ImmutableList.builder();
                    for (int i = elements.length - 1; i >= 0; i--) {
                      builder.add(elements[i]);
                    }
                    return Lists.reverse(builder.build());
                  }
                })
            .named("Lists.reverse[ImmutableList]")
            .withFeatures(CollectionSize.ANY, CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    suite.addTest(
        ListTestSuiteBuilder.using(new CharactersOfStringGenerator())
            .named("Lists.charactersOf[String]")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    suite.addTest(
        ListTestSuiteBuilder.using(new CharactersOfCharSequenceGenerator())
            .named("Lists.charactersOf[CharSequence]")
            .withFeatures(CollectionSize.ANY, CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    return suite;
  }

  public void testCharactersOfIsView() {
    StringBuilder builder = new StringBuilder("abc");
    List<Character> chars = charactersOf(builder);
    assertEquals(asList('a', 'b', 'c'), chars);
    builder.append("def");
    assertEquals(asList('a', 'b', 'c', 'd', 'e', 'f'), chars);
    builder.deleteCharAt(5);
    assertEquals(asList('a', 'b', 'c', 'd', 'e'), chars);
  }

  public void testNewArrayListEmpty() {
    @SuppressWarnings("UseCollectionConstructor") // test of factory method
    ArrayList<Integer> list = newArrayList();
    assertEquals(emptyList(), list);
  }

  public void testNewArrayListWithCapacity() {
    ArrayList<Integer> list = newArrayListWithCapacity(0);
    assertEquals(emptyList(), list);

    ArrayList<Integer> bigger = newArrayListWithCapacity(256);
    assertEquals(emptyList(), bigger);
  }

  public void testNewArrayListWithCapacity_negative() {
    assertThrows(IllegalArgumentException.class, () -> newArrayListWithCapacity(-1));
  }

  public void testNewArrayListWithExpectedSize() {
    ArrayList<Integer> list = newArrayListWithExpectedSize(0);
    assertEquals(emptyList(), list);

    ArrayList<Integer> bigger = newArrayListWithExpectedSize(256);
    assertEquals(emptyList(), bigger);
  }

  public void testNewArrayListWithExpectedSize_negative() {
    assertThrows(IllegalArgumentException.class, () -> newArrayListWithExpectedSize(-1));
  }

  public void testNewArrayListVarArgs() {
    ArrayList<Integer> list = newArrayList(0, 1, 1);
    assertThat(list).containsExactly(0, 1, 1).inOrder();
  }

  public void testComputeArrayListCapacity() {
    assertEquals(5, computeArrayListCapacity(0));
    assertEquals(13, computeArrayListCapacity(8));
    assertEquals(89, computeArrayListCapacity(77));
    assertEquals(22000005, computeArrayListCapacity(20000000));
    assertEquals(Integer.MAX_VALUE, computeArrayListCapacity(Integer.MAX_VALUE - 1000));
  }

  public void testNewArrayListFromCollection() {
    @SuppressWarnings("UseCollectionConstructor") // test of factory method
    ArrayList<Integer> list = newArrayList(SOME_COLLECTION);
    assertThat(list).containsExactlyElementsIn(SOME_COLLECTION).inOrder();
  }

  public void testNewArrayListFromIterable() {
    ArrayList<Integer> list = newArrayList(SOME_ITERABLE);
    assertThat(list).containsExactlyElementsIn(SOME_COLLECTION).inOrder();
  }

  public void testNewArrayListFromIterator() {
    ArrayList<Integer> list = newArrayList(SOME_COLLECTION.iterator());
    assertThat(list).containsExactlyElementsIn(SOME_COLLECTION).inOrder();
  }

  public void testNewLinkedListEmpty() {
    @SuppressWarnings("UseCollectionConstructor") // test of factory method
    LinkedList<Integer> list = newLinkedList();
    assertEquals(emptyList(), list);
  }

  public void testNewLinkedListFromCollection() {
    @SuppressWarnings("UseCollectionConstructor") // test of factory method
    LinkedList<Integer> list = newLinkedList(SOME_COLLECTION);
    assertThat(list).containsExactlyElementsIn(SOME_COLLECTION).inOrder();
  }

  public void testNewLinkedListFromIterable() {
    LinkedList<Integer> list = newLinkedList(SOME_ITERABLE);
    assertThat(list).containsExactlyElementsIn(SOME_COLLECTION).inOrder();
  }

  // We need to test our factory method.
  @SuppressWarnings({"UseCollectionConstructor", "InlineMeInliner"})
  @J2ktIncompatible
  @GwtIncompatible // CopyOnWriteArrayList
  public void testNewCOWALEmpty() {
    CopyOnWriteArrayList<Integer> list = newCopyOnWriteArrayList();
    assertEquals(emptyList(), list);
  }

  @J2ktIncompatible
  @GwtIncompatible // CopyOnWriteArrayList
  public void testNewCOWALFromIterable() {
    CopyOnWriteArrayList<Integer> list = newCopyOnWriteArrayList(SOME_ITERABLE);
    assertThat(list).containsExactlyElementsIn(SOME_COLLECTION).inOrder();
  }

  @J2ktIncompatible
  @GwtIncompatible // NullPointerTester
  public void testNullPointerExceptions() {
    NullPointerTester tester = new NullPointerTester();
    tester.testAllPublicStaticMethods(Lists.class);
  }

  /**
   * This is just here to illustrate how {@code Arrays#asList} differs from {@code
   * Lists#newArrayList}.
   */
  public void testArraysAsList() {
    List<String> ourWay = newArrayList("foo", "bar", "baz");
    List<String> otherWay = asList("foo", "bar", "baz");

    // They're logically equal
    assertEquals(ourWay, otherWay);

    // The result of Arrays.asList() is mutable
    otherWay.set(0, "FOO");
    assertThat(otherWay.get(0)).isEqualTo("FOO");

    // But it can't grow
    assertThrows(UnsupportedOperationException.class, () -> otherWay.add("nope"));

    // And it can't shrink
    assertThrows(UnsupportedOperationException.class, () -> otherWay.remove(2));
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testAsList1() {
    List<String> list = Lists.asList("foo", new String[] {"bar", "baz"});
    checkFooBarBazList(list);
    reserializeAndAssert(list);
    assertThat(list).isInstanceOf(RandomAccess.class);

    new IteratorTester<String>(
        5, UNMODIFIABLE, asList("foo", "bar", "baz"), IteratorTester.KnownOrder.KNOWN_ORDER) {
      @Override
      protected Iterator<String> newTargetIterator() {
        return Lists.asList("foo", new String[] {"bar", "baz"}).iterator();
      }
    }.test();
  }

  private static void checkFooBarBazList(List<String> list) {
    assertThat(list).containsExactly("foo", "bar", "baz").inOrder();
    assertEquals(3, list.size());
    assertIndexIsOutOfBounds(list, -1);
    assertThat(list.get(0)).isEqualTo("foo");
    assertThat(list.get(1)).isEqualTo("bar");
    assertThat(list.get(2)).isEqualTo("baz");
    assertIndexIsOutOfBounds(list, 3);
  }

  public void testAsList1Small() {
    List<String> list = Lists.asList("foo", new String[0]);
    assertThat(list).contains("foo");
    assertEquals(1, list.size());
    assertIndexIsOutOfBounds(list, -1);
    assertThat(list.get(0)).isEqualTo("foo");
    assertIndexIsOutOfBounds(list, 1);
    assertThat(list instanceof RandomAccess).isTrue();

    new IteratorTester<String>(
        3, UNMODIFIABLE, singletonList("foo"), IteratorTester.KnownOrder.KNOWN_ORDER) {
      @Override
      protected Iterator<String> newTargetIterator() {
        return Lists.asList("foo", new String[0]).iterator();
      }
    }.test();
  }

  public void testAsList2() {
    List<String> list = Lists.asList("foo", "bar", new String[] {"baz"});
    checkFooBarBazList(list);
    assertThat(list instanceof RandomAccess).isTrue();

    new IteratorTester<String>(
        5, UNMODIFIABLE, asList("foo", "bar", "baz"), IteratorTester.KnownOrder.KNOWN_ORDER) {
      @Override
      protected Iterator<String> newTargetIterator() {
        return Lists.asList("foo", "bar", new String[] {"baz"}).iterator();
      }
    }.test();
  }

  @J2ktIncompatible
  @GwtIncompatible // SerializableTester
  public void testAsList2Small() {
    List<String> list = Lists.asList("foo", "bar", new String[0]);
    assertThat(list).containsExactly("foo", "bar").inOrder();
    assertEquals(2, list.size());
    assertIndexIsOutOfBounds(list, -1);
    assertThat(list.get(0)).isEqualTo("foo");
    assertThat(list.get(1)).isEqualTo("bar");
    assertIndexIsOutOfBounds(list, 2);
    reserializeAndAssert(list);
    assertThat(list).isInstanceOf(RandomAccess.class);

    new IteratorTester<String>(
        5, UNMODIFIABLE, asList("foo", "bar"), IteratorTester.KnownOrder.KNOWN_ORDER) {
      @Override
      protected Iterator<String> newTargetIterator() {
        return Lists.asList("foo", "bar", new String[0]).iterator();
      }
    }.test();
  }

  private static void assertIndexIsOutOfBounds(List<String> list, int index) {
    assertThrows(IndexOutOfBoundsException.class, () -> list.get(index));
  }

  public void testReverseViewRandomAccess() {
    List<Integer> fromList = new ArrayList<>(SOME_LIST);
    List<Integer> toList = Lists.reverse(fromList);
    assertReverseView(fromList, toList);
  }

  public void testReverseViewSequential() {
    List<Integer> fromList = new LinkedList<>(SOME_SEQUENTIAL_LIST);
    List<Integer> toList = Lists.reverse(fromList);
    assertReverseView(fromList, toList);
  }

  private static void assertReverseView(List<Integer> fromList, List<Integer> toList) {
    /* fromList modifications reflected in toList */
    fromList.set(0, 5);
    assertEquals(asList(4, 3, 2, 5), toList);
    fromList.add(6);
    assertEquals(asList(6, 4, 3, 2, 5), toList);
    fromList.add(2, 9);
    assertEquals(asList(6, 4, 3, 9, 2, 5), toList);
    fromList.remove(Integer.valueOf(2));
    assertEquals(asList(6, 4, 3, 9, 5), toList);
    fromList.remove(/* index */ 3);
    assertEquals(asList(6, 3, 9, 5), toList);

    /* toList modifications reflected in fromList */
    toList.remove(/* index */ 0);
    assertEquals(asList(5, 9, 3), fromList);
    toList.add(7);
    assertEquals(asList(7, 5, 9, 3), fromList);
    toList.add(5);
    assertEquals(asList(5, 7, 5, 9, 3), fromList);
    toList.remove(Integer.valueOf(5));
    assertEquals(asList(5, 7, 9, 3), fromList);
    toList.set(1, 8);
    assertEquals(asList(5, 7, 8, 3), fromList);
    toList.clear();
    assertEquals(emptyList(), fromList);
  }

  @SafeVarargs
  private static <E> List<E> list(E... elements) {
    return ImmutableList.copyOf(elements);
  }

  public void testCartesianProduct_binary1x1() {
    assertThat(cartesianProduct(list(1), list(2))).contains(list(1, 2));
  }

  public void testCartesianProduct_binary1x2() {
    assertThat(cartesianProduct(list(1), list(2, 3)))
        .containsExactly(list(1, 2), list(1, 3))
        .inOrder();
  }

  public void testCartesianProduct_binary2x2() {
    assertThat(cartesianProduct(list(1, 2), list(3, 4)))
        .containsExactly(list(1, 3), list(1, 4), list(2, 3), list(2, 4))
        .inOrder();
  }

  public void testCartesianProduct_2x2x2() {
    assertThat(cartesianProduct(list(0, 1), list(0, 1), list(0, 1)))
        .containsExactly(
            list(0, 0, 0),
            list(0, 0, 1),
            list(0, 1, 0),
            list(0, 1, 1),
            list(1, 0, 0),
            list(1, 0, 1),
            list(1, 1, 0),
            list(1, 1, 1))
        .inOrder();
  }

  public void testCartesianProduct_contains() {
    List<List<Integer>> actual = cartesianProduct(list(1, 2), list(3, 4));
    assertTrue(actual.contains(list(1, 3)));
    assertTrue(actual.contains(list(1, 4)));
    assertTrue(actual.contains(list(2, 3)));
    assertTrue(actual.contains(list(2, 4)));
    assertFalse(actual.contains(list(3, 1)));
  }

  public void testCartesianProduct_indexOf() {
    List<List<Integer>> actual = cartesianProduct(list(1, 2), list(3, 4));
    assertEquals(0, actual.indexOf(list(1, 3)));
    assertEquals(1, actual.indexOf(list(1, 4)));
    assertEquals(2, actual.indexOf(list(2, 3)));
    assertEquals(3, actual.indexOf(list(2, 4)));
    assertEquals(-1, actual.indexOf(list(3, 1)));

    assertEquals(-1, actual.indexOf(list(1)));
    assertEquals(-1, actual.indexOf(list(1, 1, 1)));
  }

  public void testCartesianProduct_lastIndexOf() {
    List<List<Integer>> actual = cartesianProduct(list(1, 1), list(2, 3));
    assertThat(actual.lastIndexOf(list(1, 2))).isEqualTo(2);
    assertThat(actual.lastIndexOf(list(1, 3))).isEqualTo(3);
    assertThat(actual.lastIndexOf(list(1, 1))).isEqualTo(-1);

    assertThat(actual.lastIndexOf(list(1))).isEqualTo(-1);
    assertThat(actual.lastIndexOf(list(1, 1, 1))).isEqualTo(-1);
  }

  public void testCartesianProduct_unrelatedTypes() {
    List<Integer> x = list(1, 2);
    List<String> y = list("3", "4");

    List<Object> exp1 = list(1, "3");
    List<Object> exp2 = list(1, "4");
    List<Object> exp3 = list(2, "3");
    List<Object> exp4 = list(2, "4");

    assertThat(Lists.<Object>cartesianProduct(x, y))
        .containsExactly(exp1, exp2, exp3, exp4)
        .inOrder();
  }

  public void testCartesianProductTooBig() {
    List<String> list = nCopies(10000, "foo");
    assertThrows(
        IllegalArgumentException.class, () -> cartesianProduct(list, list, list, list, list));
  }

  public void testTransformHashCodeRandomAccess() {
    List<String> list = transform(SOME_LIST, SOME_FUNCTION);
    assertEquals(SOME_STRING_LIST.hashCode(), list.hashCode());
  }

  public void testTransformHashCodeSequential() {
    List<String> list = transform(SOME_SEQUENTIAL_LIST, SOME_FUNCTION);
    assertEquals(SOME_STRING_LIST.hashCode(), list.hashCode());
  }

  public void testTransformModifiableRandomAccess() {
    List<Integer> fromList = new ArrayList<>(SOME_LIST);
    List<String> list = transform(fromList, SOME_FUNCTION);
    assertTransformModifiable(list);
  }

  public void testTransformModifiableSequential() {
    List<Integer> fromList = new LinkedList<>(SOME_SEQUENTIAL_LIST);
    List<String> list = transform(fromList, SOME_FUNCTION);
    assertTransformModifiable(list);
  }

  private static void assertTransformModifiable(List<String> list) {
    assertThrows(UnsupportedOperationException.class, () -> list.add("5"));
    list.remove(0);
    assertEquals(asList("2", "3", "4"), list);
    list.remove("3");
    assertEquals(asList("2", "4"), list);
    assertThrows(UnsupportedOperationException.class, () -> list.set(0, "5"));
    list.clear();
    assertEquals(emptyList(), list);
  }

  public void testTransformViewRandomAccess() {
    List<Integer> fromList = new ArrayList<>(SOME_LIST);
    List<String> toList = transform(fromList, SOME_FUNCTION);
    assertTransformView(fromList, toList);
  }

  public void testTransformViewSequential() {
    List<Integer> fromList = new LinkedList<>(SOME_SEQUENTIAL_LIST);
    List<String> toList = transform(fromList, SOME_FUNCTION);
    assertTransformView(fromList, toList);
  }

  private static void assertTransformView(List<Integer> fromList, List<String> toList) {
    /* fromList modifications reflected in toList */
    fromList.set(0, 5);
    assertEquals(asList("5", "2", "3", "4"), toList);
    fromList.add(6);
    assertEquals(asList("5", "2", "3", "4", "6"), toList);
    fromList.remove(Integer.valueOf(2));
    assertEquals(asList("5", "3", "4", "6"), toList);
    fromList.remove(/* index */ 2);
    assertEquals(asList("5", "3", "6"), toList);

    /* toList modifications reflected in fromList */
    toList.remove(2);
    assertEquals(asList(5, 3), fromList);
    toList.remove("5");
    assertEquals(asList(3), fromList);
    toList.clear();
    assertEquals(emptyList(), fromList);
  }

  public void testTransformRandomAccess() {
    List<String> list = transform(SOME_LIST, SOME_FUNCTION);
    assertThat(list instanceof RandomAccess).isTrue();
  }

  public void testTransformSequential() {
    List<String> list = transform(SOME_SEQUENTIAL_LIST, SOME_FUNCTION);
    assertThat(list instanceof RandomAccess).isFalse();
  }

  public void testTransformRandomAccessIsNotEmpty() {
    List<String> transformedList = transform(SOME_LIST, SOME_FUNCTION);
    assertFalse(transformedList.isEmpty());
  }

  public void testTransformSequentialIsNotEmpty() {
    List<String> transformedList = transform(SOME_SEQUENTIAL_LIST, SOME_FUNCTION);
    assertFalse(transformedList.isEmpty());
  }

  public void testTransformListIteratorRandomAccess() {
    List<Integer> fromList = new ArrayList<>(SOME_LIST);
    List<String> list = transform(fromList, SOME_FUNCTION);
    assertTransformListIterator(list);
  }

  public void testTransformListIteratorSequential() {
    List<Integer> fromList = new LinkedList<>(SOME_SEQUENTIAL_LIST);
    List<String> list = transform(fromList, SOME_FUNCTION);
    assertTransformListIterator(list);
  }

  public void testTransformPreservesIOOBEsThrownByFunction() {
    assertThrows(
        IndexOutOfBoundsException.class,
        () ->
            transform(
                    ImmutableList.of("foo", "bar"),
                    new Function<String, String>() {
                      @Override
                      public String apply(String input) {
                        throw new IndexOutOfBoundsException();
                      }
                    })
                .toArray());
  }

  private static void assertTransformListIterator(List<String> list) {
    ListIterator<String> iterator = list.listIterator(1);
    assertEquals(1, iterator.nextIndex());
    assertThat(iterator.next()).isEqualTo("2");
    assertThat(iterator.next()).isEqualTo("3");
    assertThat(iterator.next()).isEqualTo("4");
    assertEquals(4, iterator.nextIndex());
    assertThrows(NoSuchElementException.class, () -> iterator.next());
    assertEquals(3, iterator.previousIndex());
    assertThat(iterator.previous()).isEqualTo("4");
    assertThat(iterator.previous()).isEqualTo("3");
    assertThat(iterator.previous()).isEqualTo("2");
    assertTrue(iterator.hasPrevious());
    assertThat(iterator.previous()).isEqualTo("1");
    assertFalse(iterator.hasPrevious());
    assertEquals(-1, iterator.previousIndex());
    assertThrows(NoSuchElementException.class, () -> iterator.previous());
    iterator.remove();
    assertEquals(asList("2", "3", "4"), list);
    assertFalse(list.isEmpty());

    // An UnsupportedOperationException or IllegalStateException may occur.
    RuntimeException expectedAdd = assertThrows(RuntimeException.class, () -> iterator.add("1"));
    if (!(expectedAdd instanceof UnsupportedOperationException
        || expectedAdd instanceof IllegalStateException)) {
      throw expectedAdd;
    }
    RuntimeException expectedSet = assertThrows(RuntimeException.class, () -> iterator.set("1"));
    if (!(expectedSet instanceof UnsupportedOperationException
        || expectedSet instanceof IllegalStateException)) {
      throw expectedSet;
    }
  }

  public void testTransformIteratorRandomAccess() {
    List<Integer> fromList = new ArrayList<>(SOME_LIST);
    List<String> list = transform(fromList, SOME_FUNCTION);
    assertTransformIterator(list);
  }

  public void testTransformIteratorSequential() {
    List<Integer> fromList = new LinkedList<>(SOME_SEQUENTIAL_LIST);
    List<String> list = transform(fromList, SOME_FUNCTION);
    assertTransformIterator(list);
  }

  @J2ktIncompatible
  @GwtIncompatible // CopyOnWriteArrayList, Spliterator
  public void testTransformSpliteratorDoesNotThrowConcurrentModificationException() {
    // CopyOnWriteArrayList is documented to never throw ConcurrentModificationException; Lists
    // .transform() is documented to return a threadsafe list when the input list and function are
    // threadsafe. The spliterator of the transformed list must honor that by delegating to the
    // backing list's own (snapshotting) spliterator, rather than falling back to the JDK's default
    // index-based RandomAccessSpliterator, which translates concurrent structural changes into a
    // ConcurrentModificationException.
    CopyOnWriteArrayList<Integer> fromList = new CopyOnWriteArrayList<>(SOME_LIST);
    List<String> transformed = transform(fromList, SOME_FUNCTION);

    Spliterator<String> spliterator = transformed.spliterator();
    List<String> results = new ArrayList<>();
    assertTrue(spliterator.tryAdvance(results::add));

    // Structurally mutate the backing list after the spliterator was created but before it has
    // finished being consumed.
    fromList.clear();

    // Must not throw, and must still report the elements from the original snapshot, exactly as
    // fromList.spliterator() itself would.
    spliterator.forEachRemaining(results::add);
    assertEquals(SOME_STRING_LIST, results);
  }

  @J2ktIncompatible
  @GwtIncompatible // CopyOnWriteArrayList, Spliterator
  public void testTransformSpliteratorPropagatesBackingListCharacteristics() {
    CopyOnWriteArrayList<Integer> fromList = new CopyOnWriteArrayList<>(SOME_LIST);
    List<String> transformed = transform(fromList, SOME_FUNCTION);

    // CopyOnWriteArrayList.spliterator() reports IMMUTABLE (among other bits); a spliterator that
    // instead falls back to the default RandomAccessSpliterator would not, since that
    // implementation has no way of knowing the backing list is safe to snapshot.
    assertTrue(transformed.spliterator().hasCharacteristics(Spliterator.IMMUTABLE));
  }

  @GwtIncompatible // Spliterator
  public void testTransformSpliteratorRandomAccess() {
    List<Integer> fromList = new ArrayList<>(SOME_LIST);
    List<String> transformed = transform(fromList, SOME_FUNCTION);

    List<String> results = new ArrayList<>();
    transformed.spliterator().forEachRemaining(results::add);
    assertEquals(SOME_STRING_LIST, results);
  }

  public void testTransformForEachRandomAccess() {
    List<Integer> fromList = new ArrayList<>(SOME_LIST);
    List<String> transformed = transform(fromList, SOME_FUNCTION);

    List<String> results = new ArrayList<>();
    transformed.forEach(results::add);
    assertEquals(SOME_STRING_LIST, results);
  }

  @J2ktIncompatible
  @GwtIncompatible // CopyOnWriteArrayList, Spliterator
  public void testTransformSpliteratorSequentialPropagatesBackingListCharacteristics() {
    List<Integer> nonRandomAccess =
        new SimpleForwardingList<Integer>(new CopyOnWriteArrayList<>(SOME_LIST)) {
          @Override
          public Spliterator<Integer> spliterator() {
            return delegate().spliterator();
          }
        };
    assertThat(nonRandomAccess).isNotInstanceOf(RandomAccess.class);
    List<String> transformed = transform(nonRandomAccess, SOME_FUNCTION);
    assertThat(transformed).isNotInstanceOf(RandomAccess.class);
    assertTrue(transformed.spliterator().hasCharacteristics(Spliterator.IMMUTABLE));
  }

  @GwtIncompatible // Spliterator
  public void testTransformSpliteratorSequential() {
    List<Integer> fromList = new LinkedList<>(SOME_LIST);
    List<String> transformed = transform(fromList, SOME_FUNCTION);

    List<String> results = new ArrayList<>();
    transformed.spliterator().forEachRemaining(results::add);
    assertEquals(SOME_STRING_LIST, results);
  }

  public void testTransformForEachSequential() {
    List<Integer> fromList = new LinkedList<>(SOME_LIST);
    List<String> transformed = transform(fromList, SOME_FUNCTION);

    List<String> results = new ArrayList<>();
    transformed.forEach(results::add);
    assertEquals(SOME_STRING_LIST, results);
  }

  /**
   * This test depends on the fact that {@code AbstractSequentialList.iterator} transforms the
   * {@code iterator()} call into a call on {@code listIterator(int)}. This is fine because the
   * behavior is clearly documented so it's not expected to change.
   */
  public void testTransformedSequentialIterationUsesBackingListIterationOnly() {
    List<Integer> randomAccessList = new ArrayList<>(SOME_SEQUENTIAL_LIST);
    List<Integer> listIteratorOnlyList = new ListIterationOnlyList<>(randomAccessList);
    List<String> transform = transform(listIteratorOnlyList, SOME_FUNCTION);
    assertTrue(elementsEqual(transform, transform(randomAccessList, SOME_FUNCTION)));
  }

  private static class ListIterationOnlyList<E> extends ForwardingList<E> {
    private final List<E> realDelegate;

    private ListIterationOnlyList(List<E> realDelegate) {
      this.realDelegate = realDelegate;
    }

    @Override
    public int size() {
      return realDelegate.size();
    }

    @Override
    public ListIterator<E> listIterator(int index) {
      return realDelegate.listIterator(index);
    }

    @Override
    protected List<E> delegate() {
      throw new UnsupportedOperationException("This list only supports ListIterator");
    }
  }

  private static void assertTransformIterator(List<String> list) {
    Iterator<String> iterator = list.iterator();
    assertTrue(iterator.hasNext());
    assertThat(iterator.next()).isEqualTo("1");
    assertTrue(iterator.hasNext());
    assertThat(iterator.next()).isEqualTo("2");
    assertTrue(iterator.hasNext());
    assertThat(iterator.next()).isEqualTo("3");
    assertTrue(iterator.hasNext());
    assertThat(iterator.next()).isEqualTo("4");
    assertFalse(iterator.hasNext());
    assertThrows(NoSuchElementException.class, () -> iterator.next());
    iterator.remove();
    assertEquals(asList("1", "2", "3"), list);
    assertFalse(iterator.hasNext());
  }

  public void testPartition_badSize() {
    List<Integer> source = singletonList(1);
    assertThrows(IllegalArgumentException.class, () -> partition(source, 0));
  }

  public void testPartition_empty() {
    List<Integer> source = emptyList();
    List<List<Integer>> partitions = partition(source, 1);
    assertTrue(partitions.isEmpty());
    assertEquals(0, partitions.size());
  }

  public void testPartition_1_1() {
    List<Integer> source = singletonList(1);
    List<List<Integer>> partitions = partition(source, 1);
    assertEquals(1, partitions.size());
    assertEquals(singletonList(1), partitions.get(0));
  }

  public void testPartition_1_2() {
    List<Integer> source = singletonList(1);
    List<List<Integer>> partitions = partition(source, 2);
    assertEquals(1, partitions.size());
    assertEquals(singletonList(1), partitions.get(0));
  }

  public void testPartition_2_1() {
    List<Integer> source = asList(1, 2);
    List<List<Integer>> partitions = partition(source, 1);
    assertEquals(2, partitions.size());
    assertEquals(singletonList(1), partitions.get(0));
    assertEquals(singletonList(2), partitions.get(1));
  }

  public void testPartition_3_2() {
    List<Integer> source = asList(1, 2, 3);
    List<List<Integer>> partitions = partition(source, 2);
    assertEquals(2, partitions.size());
    assertEquals(asList(1, 2), partitions.get(0));
    assertEquals(asList(3), partitions.get(1));
  }

  @GwtIncompatible // ArrayList.subList doesn't implement RandomAccess in GWT.
  public void testPartitionRandomAccessTrue() {
    List<Integer> source = asList(1, 2, 3);
    List<List<Integer>> partitions = partition(source, 2);

    assertTrue(
        "partition should be RandomAccess, but not: " + partitions.getClass(),
        partitions instanceof RandomAccess);

    assertTrue(
        "partition[0] should be RandomAccess, but not: " + partitions.get(0).getClass(),
        partitions.get(0) instanceof RandomAccess);

    assertTrue(
        "partition[1] should be RandomAccess, but not: " + partitions.get(1).getClass(),
        partitions.get(1) instanceof RandomAccess);
  }

  public void testPartitionRandomAccessFalse() {
    List<Integer> source = new LinkedList<>(asList(1, 2, 3));
    List<List<Integer>> partitions = partition(source, 2);
    assertThat(partitions instanceof RandomAccess).isFalse();
    assertThat(partitions.get(0) instanceof RandomAccess).isFalse();
    assertThat(partitions.get(1) instanceof RandomAccess).isFalse();
  }

  // TODO: use the ListTestSuiteBuilder

  public void testPartition_view() {
    List<Integer> list = asList(1, 2, 3);
    List<List<Integer>> partitions = partition(list, 3);

    // Changes before the partition is retrieved are reflected
    list.set(0, 3);

    Iterator<List<Integer>> iterator = partitions.iterator();

    // Changes before the partition is retrieved are reflected
    list.set(1, 4);

    List<Integer> first = iterator.next();

    // Changes after are too (unlike Iterables.partition)
    list.set(2, 5);

    assertEquals(asList(3, 4, 5), first);

    // Changes to a sublist also write through to the original list
    first.set(1, 6);
    assertEquals(asList(3, 6, 5), list);
  }

  public void testPartitionSize_1() {
    List<Integer> list = asList(1, 2, 3);
    assertEquals(1, partition(list, Integer.MAX_VALUE).size());
    assertEquals(1, partition(list, Integer.MAX_VALUE - 1).size());
  }

  @GwtIncompatible // cannot do such a big explicit copy
  @J2ktIncompatible // too slow
  public void testPartitionSize_2() {
    assertEquals(2, partition(nCopies(0x40000001, 1), 0x40000000).size());
  }

  @GwtIncompatible // Spliterator
  @J2ktIncompatible
  public void testAsListSpliteratorIsImmutable() {
    List<String> list = Lists.asList("a", new String[] {"b", "c"});
    int characteristics = list.spliterator().characteristics();
    assertTrue("asList should report IMMUTABLE", (characteristics & Spliterator.IMMUTABLE) != 0);
    assertTrue("asList should report ORDERED", (characteristics & Spliterator.ORDERED) != 0);
    assertTrue("asList should report SIZED", (characteristics & Spliterator.SIZED) != 0);
  }

  @GwtIncompatible // Spliterator
  @J2ktIncompatible
  public void testAsListSpliteratorIteration() {
    List<String> list = Lists.asList("a", new String[] {"b", "c"});
    List<String> collected = new ArrayList<>();
    list.spliterator().forEachRemaining(collected::add);
    assertEquals(asList("a", "b", "c"), collected);
  }

  @GwtIncompatible // Spliterator
  @J2ktIncompatible
  public void testAsListTwoSpliteratorIsImmutable() {
    List<String> list = Lists.asList("a", "b", new String[] {"c"});
    int characteristics = list.spliterator().characteristics();
    assertTrue(
        "asList(2+) should report IMMUTABLE", (characteristics & Spliterator.IMMUTABLE) != 0);
  }

  @GwtIncompatible // Spliterator
  @J2ktIncompatible
  public void testAsListTwoSpliteratorIteration() {
    List<String> list = Lists.asList("a", "b", new String[] {"c"});
    List<String> collected = new ArrayList<>();
    list.spliterator().forEachRemaining(collected::add);
    assertEquals(asList("a", "b", "c"), collected);
  }

  @GwtIncompatible // Spliterator
  @J2ktIncompatible
  public void testCharactersOfSpliteratorCharacteristics() {
    List<Character> chars = Lists.charactersOf("hello");
    int characteristics = chars.spliterator().characteristics();
    assertTrue("charactersOf should report ORDERED", (characteristics & Spliterator.ORDERED) != 0);
    assertTrue("charactersOf should report NONNULL", (characteristics & Spliterator.NONNULL) != 0);
    assertTrue("charactersOf should report SIZED", (characteristics & Spliterator.SIZED) != 0);
  }

  @GwtIncompatible // Spliterator
  @J2ktIncompatible
  public void testCharactersOfSpliteratorIteration() {
    List<Character> chars = Lists.charactersOf("hello");
    List<Character> collected = new ArrayList<>();
    chars.spliterator().forEachRemaining(collected::add);
    assertEquals(asList('h', 'e', 'l', 'l', 'o'), collected);
  }

  @GwtIncompatible // CopyOnWriteArrayList
  @J2ktIncompatible
  public void testAbstractListWrapperSpliteratorDelegates() {
    CopyOnWriteArrayList<String> cow = new CopyOnWriteArrayList<>(asList("a", "b", "c"));
    int cowCharacteristics = cow.spliterator().characteristics();
    assertTrue((cowCharacteristics & Spliterator.IMMUTABLE) != 0);
  }
}
