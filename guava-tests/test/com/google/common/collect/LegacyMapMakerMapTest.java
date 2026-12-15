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

import static com.google.common.testing.SerializableTester.reserialize;
import static com.google.common.truth.Truth.assertThat;
import static java.util.Collections.singletonMap;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.testing.junit.testparameterinjector.TestParameter;
import com.google.testing.junit.testparameterinjector.TestParameterInjector;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentMap;
import org.jspecify.annotations.NullUnmarked;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Legacy map unit tests for MapMaker across key strengths. */
@RunWith(TestParameterInjector.class)
@NullUnmarked
public final class LegacyMapMakerMapTest {
  @TestParameter private KeyStrength keyStrength;

  private enum KeyStrength {
    WEAK {
      @Override
      <K, V> ConcurrentMap<K, V> makeMap() {
        return new MapMaker().weakKeys().makeMap();
      }
    },
    STRONG {
      @Override
      <K, V> ConcurrentMap<K, V> makeMap() {
        return new MapMaker().makeMap();
      }
    };

    abstract <K, V> ConcurrentMap<K, V> makeMap();
  }

  /** Enums conveniently maintain instance identity across serialization. */
  private enum Key {
    FOO,
    BAR,
    TEE
  }

  private enum Value {
    FOO,
    BAR,
    TEE
  }

  @Test
  public void testContainsKey() {
    ConcurrentMap<Object, String> map = keyStrength.makeMap();
    Object k = "key";
    map.put(k, "value");
    assertTrue(map.containsKey(k));
  }

  @Test
  public void testClear() {
    ConcurrentMap<String, String> map = keyStrength.makeMap();
    String k = "key";
    map.put(k, "value");
    assertFalse(map.isEmpty());
    map.clear();
    assertTrue(map.isEmpty());
    assertThat(map.get(k)).isNull();
  }

  @Test
  public void testKeySet() {
    ConcurrentMap<String, String> map = keyStrength.makeMap();
    map.put("a", "foo");
    map.put("b", "foo");
    ImmutableSet<String> expected = ImmutableSet.of("a", "b");
    assertEquals(expected, map.keySet());
  }

  @Test
  public void testValues() {
    ConcurrentMap<String, String> map = keyStrength.makeMap();
    map.put("a", "1");
    map.put("b", "2");
    ImmutableSet<String> expected = ImmutableSet.of("1", "2");
    Set<String> actual = new HashSet<>();
    actual.addAll(map.values());
    assertEquals(expected, actual);
  }

  @Test
  public void testPutIfAbsent() {
    ConcurrentMap<String, String> map = keyStrength.makeMap();
    map.putIfAbsent("a", "1");
    assertThat(map.get("a")).isEqualTo("1");
    map.putIfAbsent("a", "2");
    assertThat(map.get("a")).isEqualTo("1");
  }

  @Test
  public void testReplace() {
    ConcurrentMap<String, String> map = keyStrength.makeMap();
    map.put("a", "1");
    map.replace("a", "2", "2");
    assertThat(map.get("a")).isEqualTo("1");
    map.replace("a", "1", "2");
    assertThat(map.get("a")).isEqualTo("2");
  }

  @Test
  public void testContainsValue() {
    ConcurrentMap<String, Object> map = keyStrength.makeMap();
    Object v = "value";
    map.put("key", v);
    assertTrue(map.containsValue(v));
  }

  @Test
  public void testEntrySet() {
    ConcurrentMap<String, String> map = keyStrength.makeMap();
    map.put("a", "1");
    map.put("b", "2");
    ImmutableMap<String, String> expected = ImmutableMap.of("a", "1", "b", "2");
    assertEquals(expected.entrySet(), map.entrySet());
  }

  @Test
  public void testPutAll() {
    ConcurrentMap<Object, Object> map = keyStrength.makeMap();
    Object k = "key";
    Object v = "value";
    map.putAll(singletonMap(k, v));
    assertThat(map.get(k)).isEqualTo(v);
  }

  @Test
  public void testRemove() {
    ConcurrentMap<Object, String> map = keyStrength.makeMap();
    Object k = "key";
    map.put(k, "value");
    map.remove(k);
    assertFalse(map.containsKey(k));
  }

  @Test
  public void testPutGet() {
    Object k = new Object();
    Object v = new Object();
    ConcurrentMap<Object, Object> map = keyStrength.makeMap();
    map.put(k, v);
    assertEquals(1, map.size());
    assertThat(map.get(k)).isEqualTo(v);
    assertEquals(1, map.size());
    assertThat(map.get(new Object())).isNull();
  }

  // TODO(fry): figure out how to test partially-collected keys

  @Test
  public void testReferenceMapSerialization() {
    Map<Key, Value> original = keyStrength.makeMap();
    original.put(Key.FOO, Value.FOO);
    Map<Key, Value> map = reserialize(original);
    map.put(Key.BAR, Value.BAR);
    assertThat(map.get(Key.FOO)).isEqualTo(Value.FOO);
    assertThat(map.get(Key.BAR)).isEqualTo(Value.BAR);
    assertThat(map.get(Key.TEE)).isNull();
  }
}
