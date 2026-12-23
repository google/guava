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

package com.google.common.collect.testing;

import static com.google.common.collect.testing.Helpers.NullsBeforeB;
import static com.google.common.collect.testing.Helpers.assertContains;
import static com.google.common.collect.testing.Helpers.assertContainsAllOf;
import static com.google.common.collect.testing.Helpers.assertContentsAnyOrder;
import static com.google.common.collect.testing.Helpers.assertContentsInOrder;
import static com.google.common.collect.testing.Helpers.assertEmpty;
import static com.google.common.collect.testing.Helpers.assertEqualIgnoringOrder;
import static com.google.common.collect.testing.Helpers.assertEqualInOrder;
import static com.google.common.collect.testing.Helpers.testComparator;
import static com.google.common.collect.testing.Helpers.testCompareToAndEquals;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyIterator;
import static java.util.Collections.singleton;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import org.junit.Assert;
import org.junit.Test;
import org.junit.function.ThrowingRunnable;

/**
 * Unit test for {@link Helpers}.
 *
 * @author Chris Povirk
 */
@GwtCompatible
public class HelpersTest {
  private static void assertFailsWithAssertionError(ThrowingRunnable runnable) {
    AssertionError error = assertThrows(AssertionError.class, runnable);
    Assert.assertEquals(AssertionError.class, error.getClass());
  }

  @Test
  public void testNullsBeforeB() {
    testComparator(NullsBeforeB.INSTANCE, "a", "azzzzzz", null, "b", "c");
  }

  @Test
  public void testIsEmpty_iterable() {
    List<Object> list = new ArrayList<>();
    assertEmpty(list);
    assertEmpty(() -> emptyIterator());

    list.add("a");
    assertFailsWithAssertionError(() -> assertEmpty(list));
    assertFailsWithAssertionError(() ->
        assertEmpty(
            new Iterable<String>() {
              @Override
              public Iterator<String> iterator() {
                return singleton("a").iterator();
              }
            }));
  }

  @Test
  public void testIsEmpty_map() {
    Map<Object, Object> map = new HashMap<>();
    assertEmpty(map);

    map.put("a", "b");
    assertFailsWithAssertionError(() -> assertEmpty(map));
  }

  @Test
  public void testAssertEqualInOrder() {
    List<?> list = asList("a", "b", "c");
    assertEqualInOrder(list, list);

    List<?> fewer = asList("a", "b");
    assertFailsWithAssertionError(() -> assertEqualInOrder(list, fewer));

    assertFailsWithAssertionError(() -> assertEqualInOrder(fewer, list));

    List<?> differentOrder = asList("a", "c", "b");
    assertFailsWithAssertionError(() -> assertEqualInOrder(list, differentOrder));

    List<?> differentContents = asList("a", "b", "C");
    assertFailsWithAssertionError(() -> assertEqualInOrder(list, differentContents));
  }

  @Test
  public void testAssertContentsInOrder() {
    List<?> list = asList("a", "b", "c");
    assertContentsInOrder(list, "a", "b", "c");

    assertFailsWithAssertionError(() -> assertContentsInOrder(list, "a", "b"));

    assertFailsWithAssertionError(() -> assertContentsInOrder(list, "a", "b", "c", "d"));

    assertFailsWithAssertionError(() -> assertContentsInOrder(list, "a", "c", "b"));

    assertFailsWithAssertionError(() -> assertContentsInOrder(list, "a", "B", "c"));
  }

  @Test
  public void testAssertContains() {
    List<?> list = asList("a", "b");
    assertContains(list, "a");
    assertContains(list, "b");

    assertFailsWithAssertionError(() -> assertContains(list, "c"));
  }

  @Test
  public void testAssertContainsAllOf() {
    List<?> list = asList("a", "a", "b", "c");
    assertContainsAllOf(list, "a");
    assertContainsAllOf(list, "a", "a");
    assertContainsAllOf(list, "a", "b", "c");
    assertContainsAllOf(list, "a", "b", "c", "a");

    assertFailsWithAssertionError(() -> assertContainsAllOf(list, "d"));

    assertFailsWithAssertionError(() -> assertContainsAllOf(list, "a", "b", "c", "d"));

    assertFailsWithAssertionError(() -> assertContainsAllOf(list, "a", "a", "a"));
  }

  @Test
  public void testAssertEqualIgnoringOrder() {
    List<?> list = asList("a", "b", "c");
    assertEqualIgnoringOrder(asList("c", "a", "b"), list);

    assertFailsWithAssertionError(() -> assertEqualIgnoringOrder(asList("a", "b"), list));
    assertFailsWithAssertionError(() -> assertEqualIgnoringOrder(asList("a", "b", "c", "d"), list));
  }

  @Test
  public void testAssertContentsAnyOrder() {
    List<?> list = asList("a", "b", "c");
    assertContentsAnyOrder(list, "c", "b", "a");

    assertFailsWithAssertionError(() -> assertContentsAnyOrder(list, "a", "b"));
    assertFailsWithAssertionError(() -> assertContentsAnyOrder(list, "a", "b", "c", "d"));
  }

  @Test
  public void testTestComparator_failures() {
    assertFailsWithAssertionError(() -> testComparator(NullsBeforeB.INSTANCE, "b", "a"));
    assertFailsWithAssertionError(() -> testComparator((unusedA, unusedB) -> 1, asList("a")));
  }

  @Test
  public void testTestCompareToAndEquals() {
    testCompareToAndEquals(asList(1, 2, 3));

    assertFailsWithAssertionError(() -> testCompareToAndEquals(asList(2, 1)));
  }
}
