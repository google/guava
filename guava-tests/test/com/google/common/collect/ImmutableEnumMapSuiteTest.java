/*
 * Copyright (C) 2012 The Guava Authors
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

import static com.google.common.collect.Maps.immutableEnumMap;
import static com.google.common.collect.testing.features.CollectionFeature.ALLOWS_NULL_QUERIES;
import static com.google.common.collect.testing.features.CollectionFeature.SERIALIZABLE;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.collect.testing.AnEnum;
import com.google.common.collect.testing.FeatureSpecificTestSuiteBuilder;
import com.google.common.collect.testing.MapTestSuiteBuilder;
import com.google.common.collect.testing.TestEnumMapGenerator;
import com.google.common.collect.testing.TestSuiteBuilderRunner;
import com.google.common.collect.testing.features.CollectionSize;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import org.junit.runner.RunWith;

/** Test-suite-builder tests for {@link ImmutableEnumMap}. */
@GwtIncompatible
@J2ktIncompatible
@AndroidIncompatible // test-suite builders
@RunWith(TestSuiteBuilderRunner.class)
public class ImmutableEnumMapSuiteTest {
  public static class ImmutableEnumMapGenerator extends TestEnumMapGenerator {
    @Override
    protected Map<AnEnum, String> create(Entry<AnEnum, String>[] entries) {
      Map<AnEnum, String> map = new HashMap<>();
      for (Entry<AnEnum, String> entry : entries) {
        map.put(entry.getKey(), entry.getValue());
      }
      return immutableEnumMap(map);
    }
  }

  public static FeatureSpecificTestSuiteBuilder<?, ?> suite() {
    return MapTestSuiteBuilder.using(new ImmutableEnumMapGenerator())
        .named("Maps.immutableEnumMap")
        .withFeatures(CollectionSize.ANY, SERIALIZABLE, ALLOWS_NULL_QUERIES);
  }
}
