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

import static java.util.Arrays.asList;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.collect.ForwardingQueueTest.StandardImplForwardingQueue;
import com.google.common.collect.testing.FeatureSpecificTestSuiteBuilder;
import com.google.common.collect.testing.QueueTestSuiteBuilder;
import com.google.common.collect.testing.TestStringQueueGenerator;
import com.google.common.collect.testing.TestSuiteBuilderRunner;
import com.google.common.collect.testing.features.CollectionFeature;
import com.google.common.collect.testing.features.CollectionSize;
import java.util.LinkedList;
import java.util.Queue;
import org.jspecify.annotations.NullUnmarked;
import org.junit.runner.RunWith;

/** Test-suite-builder tests for {@link ForwardingQueue}. */
@GwtIncompatible
@J2ktIncompatible
@AndroidIncompatible // test-suite builders
@NullUnmarked
@RunWith(TestSuiteBuilderRunner.class)
public class ForwardingQueueSuiteTest {
  public static FeatureSpecificTestSuiteBuilder<?, ?> suite() {
    return QueueTestSuiteBuilder.using(
            new TestStringQueueGenerator() {

              @Override
              protected Queue<String> create(String[] elements) {
                return new StandardImplForwardingQueue<>(new LinkedList<>(asList(elements)));
              }
            })
        .named("ForwardingQueue[LinkedList] with standard implementations")
        .withFeatures(
            CollectionSize.ANY,
            CollectionFeature.ALLOWS_NULL_VALUES,
            CollectionFeature.GENERAL_PURPOSE);
  }
}
