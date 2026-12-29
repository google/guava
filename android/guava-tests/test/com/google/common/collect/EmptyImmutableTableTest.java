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

import static com.google.common.truth.Truth.assertThat;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.testing.EqualsTester;
import org.junit.Test;

/**
 * Tests an empty {@link ImmutableTable}.
 *
 * @author Gregory Kick
 */
@GwtCompatible
public class EmptyImmutableTableTest extends AbstractImmutableTableTest {
  private static final ImmutableTable<Character, Integer, String> INSTANCE = ImmutableTable.of();

  @Override
  Iterable<ImmutableTable<Character, Integer, String>> getTestInstances() {
    return ImmutableSet.of(INSTANCE);
  }

  @Test
  public void testHashCode() {
    assertEquals(0, INSTANCE.hashCode());
  }

  @Test
  public void testEqualsObject() {
    Table<Character, Integer, String> nonEmptyTable = HashBasedTable.create();
    nonEmptyTable.put('A', 1, "blah");

    new EqualsTester()
        .addEqualityGroup(INSTANCE, HashBasedTable.create(), TreeBasedTable.create())
        .addEqualityGroup(nonEmptyTable)
        .testEquals();
  }

  @GwtIncompatible // ArrayTable
  @Test
  public void testEqualsObjectNullValues() {
    new EqualsTester()
        .addEqualityGroup(INSTANCE)
        .addEqualityGroup(ArrayTable.create(ImmutableSet.of('A'), ImmutableSet.of(1)))
        .testEquals();
  }

  @Test
  public void testToString() {
    assertThat(INSTANCE.toString()).isEqualTo("{}");
  }

  @Test
  public void testSize() {
    assertEquals(0, INSTANCE.size());
  }

  @Test
  public void testGet() {
    assertThat(INSTANCE.get('a', 1)).isNull();
  }

  @Test
  public void testIsEmpty() {
    assertTrue(INSTANCE.isEmpty());
  }

  @Test
  public void testCellSet() {
    assertEquals(ImmutableSet.of(), INSTANCE.cellSet());
  }

  @Test
  public void testColumn() {
    assertEquals(ImmutableMap.of(), INSTANCE.column(1));
  }

  @Test
  public void testColumnKeySet() {
    assertEquals(ImmutableSet.of(), INSTANCE.columnKeySet());
  }

  @Test
  public void testColumnMap() {
    assertEquals(ImmutableMap.of(), INSTANCE.columnMap());
  }

  @Test
  public void testContains() {
    assertFalse(INSTANCE.contains('a', 1));
  }

  @Test
  public void testContainsColumn() {
    assertFalse(INSTANCE.containsColumn(1));
  }

  @Test
  public void testContainsRow() {
    assertFalse(INSTANCE.containsRow('a'));
  }

  @Test
  public void testContainsValue() {
    assertFalse(INSTANCE.containsValue("blah"));
  }

  @Test
  public void testRow() {
    assertEquals(ImmutableMap.of(), INSTANCE.row('a'));
  }

  @Test
  public void testRowKeySet() {
    assertEquals(ImmutableSet.of(), INSTANCE.rowKeySet());
  }

  @Test
  public void testRowMap() {
    assertEquals(ImmutableMap.of(), INSTANCE.rowMap());
  }

  @Test
  public void testValues() {
    assertTrue(INSTANCE.values().isEmpty());
  }
}
