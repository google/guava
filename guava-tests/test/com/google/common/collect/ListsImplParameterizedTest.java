/*
 * Copyright (C) 2017 The Guava Authors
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
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

/** Parameterized tests for {@link ListsImplTest} across all {@link ListExample} variants. */
@GwtIncompatible
@J2ktIncompatible
@RunWith(Parameterized.class)
public class ListsImplParameterizedTest extends ListsImplTest {
  @Parameters(name = "{0}")
  public static ImmutableList<ListExample> examples() {
    return allExamples();
  }

  private final ListExample example;

  public ListsImplParameterizedTest(ListExample example) {
    this.example = example;
  }

  @Override
  protected ListExample getExample() {
    return example;
  }
}
