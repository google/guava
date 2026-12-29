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

package com.google.common.collect;

import static com.google.common.collect.Maps.immutableEntry;
import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.collect.testing.SampleElements;
import com.google.common.collect.testing.SampleElements.Unhashables;
import com.google.common.collect.testing.UnhashableObject;
import com.google.common.testing.EqualsTester;
import com.google.common.testing.NullPointerTester;
import java.util.Map.Entry;
import org.jspecify.annotations.Nullable;
import org.junit.Test;

/**
 * Tests for {@link ImmutableMultimap}.
 *
 * @author Jared Levy
 */
@GwtCompatible
public class ImmutableMultimapTest {

  @Test
  public void testBuilder_withImmutableEntry() {
    ImmutableMultimap<String, Integer> multimap =
        new ImmutableMultimap.Builder<String, Integer>().put(immutableEntry("one", 1)).build();
    assertThat(multimap.get("one")).containsExactly(1);
  }

  @Test
  public void testBuilder_withImmutableEntryAndNullContents() {
    ImmutableMultimap.Builder<String, Integer> builder = new ImmutableMultimap.Builder<>();
    assertThrows(NullPointerException.class, () -> builder.put(immutableEntry("one", null)));
    assertThrows(NullPointerException.class, () -> builder.put(immutableEntry(null, 1)));
  }

  @Test
  public void testBuilderWithExpectedKeysNegative() {
    assertThrows(
        IllegalArgumentException.class, () -> ImmutableMultimap.builderWithExpectedKeys(-1));
  }

  @Test
  public void testBuilderWithExpectedKeysZero() {
    ImmutableMultimap.Builder<String, String> builder =
        ImmutableMultimap.builderWithExpectedKeys(0);
    builder.put("key", "value");
    assertThat(builder.build().entries()).containsExactly(immutableEntry("key", "value"));
  }

  @Test
  public void testBuilderWithExpectedKeysPositive() {
    ImmutableMultimap.Builder<String, String> builder =
        ImmutableMultimap.builderWithExpectedKeys(1);
    builder.put("key", "value");
    assertThat(builder.build().entries()).containsExactly(immutableEntry("key", "value"));
  }

  @Test
  public void testBuilderWithExpectedValuesPerKeyNegative() {
    assertThrows(
        IllegalArgumentException.class, () -> ImmutableMultimap.builder().expectedValuesPerKey(-1));
  }

  @Test
  public void testBuilderWithExpectedValuesPerKeyZero() {
    ImmutableMultimap.Builder<String, String> builder =
        ImmutableMultimap.<String, String>builder().expectedValuesPerKey(0);
    builder.put("key", "value");
    assertThat(builder.build().entries()).containsExactly(immutableEntry("key", "value"));
  }

  @Test
  public void testBuilderWithExpectedValuesPerKeyPositive() {
    ImmutableMultimap.Builder<String, String> builder =
        ImmutableMultimap.<String, String>builder().expectedValuesPerKey(1);
    builder.put("key", "value");
    assertThat(builder.build().entries()).containsExactly(immutableEntry("key", "value"));
  }

  private static class StringHolder {
    @Nullable String string;
  }

  @Test
  public void testBuilder_withMutableEntry() {
    ImmutableMultimap.Builder<String, Integer> builder = new ImmutableMultimap.Builder<>();
    StringHolder holder = new StringHolder();
    holder.string = "one";
    Entry<String, Integer> entry =
        new AbstractMapEntry<String, Integer>() {
          @Override
          public String getKey() {
            return holder.string;
          }

          @Override
          public Integer getValue() {
            return 1;
          }
        };

    builder.put(entry);
    holder.string = "two";
    assertThat(builder.build().get("one")).containsExactly(1);
  }

  @Test
  public void testConstructionReturnsImmutableListMultimap() {
    assertThat(ImmutableMultimap.of()).isInstanceOf(ImmutableListMultimap.class);
    assertThat(ImmutableMultimap.of("a", 1)).isInstanceOf(ImmutableListMultimap.class);
    assertThat(ImmutableMultimap.of("a", 1, "b", 2)).isInstanceOf(ImmutableListMultimap.class);
    assertThat(ImmutableMultimap.of("a", 1, "b", 2, "c", 3))
        .isInstanceOf(ImmutableListMultimap.class);
    assertThat(ImmutableMultimap.of("a", 1, "b", 2, "c", 3, "d", 4))
        .isInstanceOf(ImmutableListMultimap.class);
    assertThat(ImmutableMultimap.of("a", 1, "b", 2, "c", 3, "d", 4, "e", 5))
        .isInstanceOf(ImmutableListMultimap.class);
    assertThat(ImmutableMultimap.<String, Integer>builder().build())
        .isInstanceOf(ImmutableListMultimap.class);
    assertThat(ImmutableMultimap.<String, Integer>builder().put("a", 1).build())
        .isInstanceOf(ImmutableListMultimap.class);
    assertThat(ImmutableMultimap.<String, Integer>builderWithExpectedKeys(1).build())
        .isInstanceOf(ImmutableListMultimap.class);
    assertThat(ImmutableMultimap.<String, Integer>builderWithExpectedKeys(1).put("a", 1).build())
        .isInstanceOf(ImmutableListMultimap.class);
    assertThat(ImmutableMultimap.copyOf(HashMultimap.<String, Integer>create()))
        .isInstanceOf(ImmutableListMultimap.class);
    HashMultimap<String, Integer> nonEmpty = HashMultimap.create();
    nonEmpty.put("a", 1);
    assertThat(ImmutableMultimap.copyOf(nonEmpty)).isInstanceOf(ImmutableListMultimap.class);
    assertThat(ImmutableMultimap.copyOf(ImmutableList.<Entry<String, Integer>>of()))
        .isInstanceOf(ImmutableListMultimap.class);
    assertThat(ImmutableMultimap.copyOf(ImmutableList.of(immutableEntry("a", 1))))
        .isInstanceOf(ImmutableListMultimap.class);
  }

  // TODO: test ImmutableMultimap builder and factory methods

  @Test
  public void testCopyOf() {
    ImmutableSetMultimap<String, String> setMultimap = ImmutableSetMultimap.of("k1", "v1");
    ImmutableMultimap<String, String> setMultimapCopy = ImmutableMultimap.copyOf(setMultimap);
    assertWithMessage("copyOf(ImmutableSetMultimap) should not create a new instance")
        .that(setMultimapCopy)
        .isSameInstanceAs(setMultimap);

    ImmutableListMultimap<String, String> listMultimap = ImmutableListMultimap.of("k1", "v1");
    ImmutableMultimap<String, String> listMultimapCopy = ImmutableMultimap.copyOf(listMultimap);
    assertWithMessage("copyOf(ImmutableListMultimap) should not create a new instance")
        .that(listMultimapCopy)
        .isSameInstanceAs(listMultimap);
  }

  @Test
  public void testUnhashableSingletonValue() {
    SampleElements<UnhashableObject> unhashables = new Unhashables();
    Multimap<Integer, UnhashableObject> multimap = ImmutableMultimap.of(0, unhashables.e0());
    assertEquals(1, multimap.get(0).size());
    assertTrue(multimap.get(0).contains(unhashables.e0()));
  }

  @Test
  public void testUnhashableMixedValues() {
    SampleElements<UnhashableObject> unhashables = new Unhashables();
    Multimap<Integer, Object> multimap =
        ImmutableMultimap.of(0, unhashables.e0(), 2, "hey you", 0, unhashables.e1());
    assertEquals(2, multimap.get(0).size());
    assertTrue(multimap.get(0).contains(unhashables.e0()));
    assertTrue(multimap.get(0).contains(unhashables.e1()));
    assertTrue(multimap.get(2).contains("hey you"));
  }

  @Test
  public void testEquals() {
    new EqualsTester()
        .addEqualityGroup(ImmutableMultimap.of(), ImmutableMultimap.of())
        .addEqualityGroup(ImmutableMultimap.of(1, "a"), ImmutableMultimap.of(1, "a"))
        .addEqualityGroup(
            ImmutableMultimap.of(1, "a", 2, "b"), ImmutableMultimap.of(2, "b", 1, "a"))
        .testEquals();
  }

  @J2ktIncompatible
  @GwtIncompatible // reflection
  @Test
  public void testNulls() throws Exception {
    NullPointerTester tester = new NullPointerTester();
    tester.testAllPublicStaticMethods(ImmutableMultimap.class);
    tester.ignore(ImmutableListMultimap.class.getMethod("get", Object.class));
    tester.testAllPublicInstanceMethods(ImmutableMultimap.of());
    tester.testAllPublicInstanceMethods(ImmutableMultimap.of("a", 1));
  }
}
