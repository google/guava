/*
 * Copyright (C) 2011 The Guava Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */

package com.google.common.collect;

import static com.google.common.collect.Maps.newTreeMap;
import static com.google.common.collect.Sets.newTreeSet;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.google.common.annotations.GwtCompatible;
import org.junit.Test;

/**
 * Unit tests for {@code SortedIterables}.
 *
 * @author Louis Wasserman
 */
@GwtCompatible
public class SortedIterablesTest {
  @Test
  public void testSameComparator() {
    assertTrue(SortedIterables.hasSameComparator(Ordering.natural(), newTreeSet()));
    assertTrue(SortedIterables.hasSameComparator(Ordering.natural(), newTreeMap().keySet()));
    assertTrue(
        SortedIterables.hasSameComparator(
            Ordering.natural().reverse(), newTreeSet(Ordering.natural().reverse())));
  }

  @Test
  public void testComparator() {
    assertEquals(Ordering.natural(), SortedIterables.comparator(newTreeSet()));
  }
}
