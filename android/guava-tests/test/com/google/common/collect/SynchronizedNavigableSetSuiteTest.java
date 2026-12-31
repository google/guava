/*
 * Copyright (C) 2010 The Guava Authors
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

import static com.google.common.collect.SynchronizedNavigableSetTest.MUTEX;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.collect.SynchronizedNavigableSetTest.LockHeldAssertingNavigableSet;
import com.google.common.collect.testing.FeatureSpecificTestSuiteBuilder;
import com.google.common.collect.testing.NavigableSetTestSuiteBuilder;
import com.google.common.collect.testing.SafeTreeSet;
import com.google.common.collect.testing.TestStringSortedSetGenerator;
import com.google.common.collect.testing.TestSuiteBuilderRunner;
import com.google.common.collect.testing.features.CollectionFeature;
import com.google.common.collect.testing.features.CollectionSize;
import java.util.Collections;
import java.util.List;
import java.util.NavigableSet;
import org.jspecify.annotations.NullUnmarked;
import org.junit.runner.RunWith;

/** Test-suite-builder tests for {@link Synchronized} navigable sets. */
@GwtIncompatible
@J2ktIncompatible
@AndroidIncompatible // test-suite builders
@NullUnmarked
@RunWith(TestSuiteBuilderRunner.class)
public class SynchronizedNavigableSetSuiteTest {
  public static FeatureSpecificTestSuiteBuilder<?, ?> suite() {
    return NavigableSetTestSuiteBuilder.using(
            new TestStringSortedSetGenerator() {

              @Override
              protected NavigableSet<String> create(String[] elements) {
                NavigableSet<String> innermost = new SafeTreeSet<>();
                Collections.addAll(innermost, elements);
                LockHeldAssertingNavigableSet<String> inner =
                    new LockHeldAssertingNavigableSet<>(innermost, MUTEX);
                NavigableSet<String> outer = Synchronized.navigableSet(inner, MUTEX);
                return outer;
              }

              @Override
              public List<String> order(List<String> insertionOrder) {
                return Ordering.natural().sortedCopy(insertionOrder);
              }
            })
        .named("Sets.synchronizedNavigableSet[SafeTreeSet]")
        .withFeatures(
            CollectionSize.ANY,
            CollectionFeature.KNOWN_ORDER,
            CollectionFeature.GENERAL_PURPOSE,
            CollectionFeature.SERIALIZABLE);
  }
}
