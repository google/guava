/*
 * Copyright (C) 2013 The Guava Authors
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

package com.google.common.collect.testing.testers;

import static com.google.common.collect.testing.Helpers.getMethod;
import static com.google.common.collect.testing.features.CollectionFeature.ALLOWS_NULL_VALUES;
import static com.google.common.collect.testing.features.CollectionFeature.KNOWN_ORDER;
import static com.google.common.collect.testing.features.CollectionFeature.SUPPORTS_ADD;
import static com.google.common.collect.testing.features.CollectionFeature.SUPPORTS_REMOVE;
import static com.google.common.collect.testing.features.CollectionSize.SEVERAL;
import static com.google.common.collect.testing.features.CollectionSize.ZERO;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.collect.testing.AbstractCollectionTester;
import com.google.common.collect.testing.SpliteratorTester;
import com.google.common.collect.testing.features.CollectionFeature;
import com.google.common.collect.testing.features.CollectionSize;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Spliterator;
import org.junit.Test;

/**
 * A generic JUnit test which tests {@code spliterator} operations on a collection. Can't be invoked
 * directly; please see {@link com.google.common.collect.testing.CollectionTestSuiteBuilder}.
 *
 * @author Louis Wasserman
 */
@GwtCompatible
public class CollectionSpliteratorTester<E> extends AbstractCollectionTester<E> {

  @CollectionFeature.Require(absent = KNOWN_ORDER)
  @Test
  public void testSpliteratorUnknownOrder() {
    SpliteratorTester.of(collection::spliterator).expect(getSampleElements());
  }

  @CollectionFeature.Require(KNOWN_ORDER)
  @Test
  public void testSpliteratorKnownOrder() {
    SpliteratorTester.of(collection::spliterator).expect(getOrderedElements()).inOrder();
  }

  @CollectionFeature.Require(ALLOWS_NULL_VALUES)
  @CollectionSize.Require(absent = ZERO)
  @Test
  public void testSpliteratorNullable() {
    initCollectionWithNullElement();
    assertFalse(collection.spliterator().hasCharacteristics(Spliterator.NONNULL));
    SpliteratorTester.of(collection::spliterator).expect(createArrayWithNullElement());
  }

  @CollectionFeature.Require(SUPPORTS_REMOVE)
  @Test
  public void testSpliteratorAfterClear() {
    collection.clear();
    SpliteratorTester.of(collection::spliterator).expect();
  }

  @CollectionFeature.Require({SUPPORTS_REMOVE, KNOWN_ORDER})
  @CollectionSize.Require(SEVERAL)
  @Test
  public void testSpliteratorAfterRemove_ordered() {
    List<E> expected = new ArrayList<>(getOrderedElements());
    E removed = expected.remove(0);
    assertTrue(collection.remove(removed));
    SpliteratorTester.of(collection::spliterator).expect(expected).inOrder();
  }

  @CollectionFeature.Require(SUPPORTS_ADD)
  @Test
  public void testSpliteratorNotImmutable_collectionAllowsAdd() {
    // If add is supported, verify that IMMUTABLE is not reported.
    assertFalse(collection.spliterator().hasCharacteristics(Spliterator.IMMUTABLE));
  }

  @CollectionFeature.Require(SUPPORTS_REMOVE)
  @Test
  public void testSpliteratorNotImmutable_collectionAllowsRemove() {
    // If remove is supported, verify that IMMUTABLE is not reported.
    assertFalse(collection.spliterator().hasCharacteristics(Spliterator.IMMUTABLE));
  }

  /**
   * Tests that the spliterator does not report both {@code CONCURRENT} and {@code SIZED}
   * characteristics, which are incompatible per the {@link Spliterator} specification.
   */
  public void testSpliteratorNotConcurrentAndSized() {
    Spliterator<E> spliterator = collection.spliterator();
    assertFalse(
        "spliterator should not have both CONCURRENT and SIZED characteristics",
        spliterator.hasCharacteristics(Spliterator.CONCURRENT)
            && spliterator.hasCharacteristics(Spliterator.SIZED));
  }

  /**
   * Tests that the spliterator does not report both {@code CONCURRENT} and {@code IMMUTABLE}
   * characteristics, which are incompatible per the {@link Spliterator} specification.
   */
  public void testSpliteratorNotConcurrentAndImmutable() {
    Spliterator<E> spliterator = collection.spliterator();
    assertFalse(
        "spliterator should not have both CONCURRENT and IMMUTABLE characteristics",
        spliterator.hasCharacteristics(Spliterator.CONCURRENT)
            && spliterator.hasCharacteristics(Spliterator.IMMUTABLE));
  }

  /**
   * Tests that if the spliterator reports {@code SORTED}, it also reports {@code ORDERED}, as
   * required by the {@link Spliterator} specification.
   */
  public void testSpliteratorSortedRequiresOrdered() {
    Spliterator<E> spliterator = collection.spliterator();
    if (spliterator.hasCharacteristics(Spliterator.SORTED)) {
      assertTrue(
          "spliterator reporting SORTED must also report ORDERED",
          spliterator.hasCharacteristics(Spliterator.ORDERED));
    }
  }

  /**
   * Tests that if the spliterator reports {@code SUBSIZED}, it also reports {@code SIZED}, as
   * required by the {@link Spliterator} specification.
   */
  public void testSpliteratorSubsizedRequiresSized() {
    Spliterator<E> spliterator = collection.spliterator();
    if (spliterator.hasCharacteristics(Spliterator.SUBSIZED)) {
      assertTrue(
          "spliterator reporting SUBSIZED must also report SIZED",
          spliterator.hasCharacteristics(Spliterator.SIZED));
    }
  }

  @J2ktIncompatible
  @GwtIncompatible // reflection
  public static Method getSpliteratorNotImmutableCollectionAllowsAddMethod() {
    return getMethod(
        CollectionSpliteratorTester.class, "testSpliteratorNotImmutable_collectionAllowsAdd");
  }

  @J2ktIncompatible
  @GwtIncompatible // reflection
  public static Method getSpliteratorNotImmutableCollectionAllowsRemoveMethod() {
    return getMethod(
        CollectionSpliteratorTester.class, "testSpliteratorNotImmutable_collectionAllowsRemove");
  }
}
