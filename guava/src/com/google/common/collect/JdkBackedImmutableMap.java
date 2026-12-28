/*
 * Copyright (C) 2018 The Guava Authors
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
import static com.google.common.collect.ImmutableList.asImmutableList;
import static com.google.common.collect.Maps.immutableEntry;
import static com.google.common.collect.Maps.newHashMapWithExpectedSize;
import static java.util.Objects.requireNonNull;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import org.jspecify.annotations.Nullable;

/**
 * Implementation of ImmutableMap backed by a JDK HashMap, which has smartness protecting against
 * hash flooding.
 */
@GwtIncompatible
final class JdkBackedImmutableMap<K, V> extends ImmutableMap<K, V> {
  /**
   * Creates an {@code ImmutableMap} backed by a JDK {@link HashMap} from the first {@code n}
   * key-value pairs in {@code alternatingKeysAndValues}, which must all be non-null. Used when
   * probable hash flooding is detected, and by {@link ImmutableMap.Builder#buildJdkBacked}.
   */
  static <K, V> ImmutableMap<K, V> createFromAlternating(
      int n, @Nullable Object[] alternatingKeysAndValues, boolean throwIfDuplicateKeys) {
    Map<K, V> delegateMap = newHashMapWithExpectedSize(n);
    @SuppressWarnings({"rawtypes", "unchecked"}) // creating a typed Entry<K, V>[]
    @Nullable Entry<K, V>[] entryArray = new Entry[n];
    int uniqueCount = 0;
    for (int i = 0; i < n; i++) {
      @SuppressWarnings("unchecked") // alternatingKeysAndValues stores K at even indices
      K key = (K) requireNonNull(alternatingKeysAndValues[2 * i]);
      @SuppressWarnings("unchecked") // alternatingKeysAndValues stores V at odd indices
      V value = (V) requireNonNull(alternatingKeysAndValues[2 * i + 1]);
      V oldValue = delegateMap.put(key, value);
      if (oldValue == null) {
        entryArray[uniqueCount++] = immutableEntry(key, value);
      } else if (throwIfDuplicateKeys) {
        throw conflictException("key", key + "=" + value, key + "=" + oldValue);
      }
    }
    if (uniqueCount < n) {
      for (int i = 0; i < uniqueCount; i++) {
        Entry<K, V> entry = requireNonNull(entryArray[i]);
        K key = entry.getKey();
        V latestValue = requireNonNull(delegateMap.get(key));
        // Must update even if latestValue.equals(entry.getValue()) to preserve instance identity.
        @SuppressWarnings("ReferenceEquality")
        boolean valueChanged = latestValue != entry.getValue();
        if (valueChanged) {
          entryArray[i] = immutableEntry(key, latestValue);
        }
      }
    }
    return new JdkBackedImmutableMap<>(delegateMap, asImmutableList(entryArray, uniqueCount));
  }

  private final transient Map<K, V> delegateMap;
  private final transient ImmutableList<Entry<K, V>> entries;

  JdkBackedImmutableMap(Map<K, V> delegateMap, ImmutableList<Entry<K, V>> entries) {
    this.delegateMap = delegateMap;
    this.entries = entries;
  }

  @Override
  public int size() {
    return entries.size();
  }

  @Override
  public @Nullable V get(@Nullable Object key) {
    return delegateMap.get(key);
  }

  @Override
  public ImmutableSet<Entry<K, V>> entrySet() {
    return new ImmutableMapEntrySet.RegularEntrySet<>(this, entries);
  }

  @Override
  public void forEach(BiConsumer<? super K, ? super V> action) {
    checkNotNull(action);
    entries.forEach(e -> action.accept(e.getKey(), e.getValue()));
  }

  @Override
  public ImmutableSet<K> keySet() {
    return new ImmutableMapKeySet<>(this);
  }

  @Override
  public ImmutableCollection<V> values() {
    return new ImmutableMapValues<>(this);
  }

  @Override
  boolean isPartialView() {
    return false;
  }

  // redeclare to help optimizers with b/310253115
  @SuppressWarnings("RedundantOverride")
  @Override
  @J2ktIncompatible
    Object writeReplace() {
    return super.writeReplace();
  }
}
