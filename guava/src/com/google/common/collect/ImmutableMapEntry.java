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

package com.google.common.collect;

import static com.google.common.collect.CollectPreconditions.checkEntryNotNull;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import java.util.AbstractMap.SimpleImmutableEntry;

/**
 * Non-null {@code Entry} implementation for {@link ImmutableMap}.
 *
 * @author Louis Wasserman
 */
@GwtIncompatible // unnecessary
final class ImmutableMapEntry<K, V> extends SimpleImmutableEntry<K, V> {
  ImmutableMapEntry(K key, V value) {
    super(key, value);
    checkEntryNotNull(key, value);
  }

  @Override
  @ParametricNullness
  public K getKey() {
    return super.getKey();
  }

  @Override
  @ParametricNullness
  public V getValue() {
    return super.getValue();
  }

  @Override
  @ParametricNullness
  public V setValue(@ParametricNullness V value) {
    return super.setValue(value);
  }

  // No longer used for new writes, but kept so that old data can still be read.
  @J2ktIncompatible
  @SuppressWarnings("unused") // Used only by Java deserialization.
  private static final class NonTerminalImmutableMapEntry<K, V> extends SimpleImmutableEntry<K, V> {
    NonTerminalImmutableMapEntry(K key, V value) {
      super(key, value);
      throw new AssertionError();
    }

        private Object readResolve() {
      return new SimpleImmutableEntry<>(getKey(), getValue());
    }

    private static final long serialVersionUID = 4688219911744180988L;
  }

  // No longer used for new writes, but kept so that old data can still be read.
  @J2ktIncompatible
  @SuppressWarnings("unused") // Used only by Java deserialization.
  private static final class NonTerminalImmutableBiMapEntry<K, V>
      extends SimpleImmutableEntry<K, V> {
    NonTerminalImmutableBiMapEntry(K key, V value) {
      super(key, value);
      throw new AssertionError();
    }

        private Object readResolve() {
      return new SimpleImmutableEntry<>(getKey(), getValue());
    }

    private static final long serialVersionUID = -6064540915656919570L;
  }

  @J2ktIncompatible private static final long serialVersionUID = 6861280784855967699L;
}
