/*
 * Copyright (C) 2009 The Guava Authors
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

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.collect.ClassToInstanceMapTesting.Impl;
import com.google.common.collect.ClassToInstanceMapTesting.TestClassToInstanceMapGenerator;
import com.google.common.collect.testing.FeatureSpecificTestSuiteBuilder;
import com.google.common.collect.testing.MapTestSuiteBuilder;
import com.google.common.collect.testing.TestSuiteBuilderRunner;
import com.google.common.collect.testing.features.CollectionFeature;
import com.google.common.collect.testing.features.CollectionSize;
import com.google.common.collect.testing.features.MapFeature;
import java.util.Map;
import java.util.Map.Entry;
import org.jspecify.annotations.NullUnmarked;
import org.junit.runner.RunWith;

/** Test-suite-builder tests for {@link ImmutableClassToInstanceMap}. */
@GwtIncompatible
@J2ktIncompatible
@AndroidIncompatible // test-suite builders
@NullUnmarked
@RunWith(TestSuiteBuilderRunner.class)
public class ImmutableClassToInstanceMapSuiteTest {
  public static FeatureSpecificTestSuiteBuilder<?, ?> suite() {
    return MapTestSuiteBuilder.using(
            new TestClassToInstanceMapGenerator() {
              // Other tests will verify what real, warning-free usage looks like
              // but here we have to do some serious fudging
              @Override
              @SuppressWarnings({"unchecked", "rawtypes"})
              public Map<Class<?>, Impl> create(Object... elements) {
                ImmutableClassToInstanceMap.Builder<Impl> builder =
                    ImmutableClassToInstanceMap.builder();
                for (Object object : elements) {
                  Entry<?, ?> entry = (Entry<?, ?>) object;
                  builder.put((Class) entry.getKey(), (Impl) entry.getValue());
                }
                return (Map) builder.build();
              }
            })
        .named("ImmutableClassToInstanceMap")
        .withFeatures(
            MapFeature.REJECTS_DUPLICATES_AT_CREATION,
            MapFeature.RESTRICTS_KEYS,
            CollectionFeature.KNOWN_ORDER,
            CollectionSize.ANY,
            MapFeature.ALLOWS_ANY_NULL_QUERIES,
            CollectionFeature.SERIALIZABLE);
  }
}
