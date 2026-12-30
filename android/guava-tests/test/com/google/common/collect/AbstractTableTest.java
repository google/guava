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

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.truth.Truth.assertThat;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.common.annotations.GwtCompatible;
import java.util.Collection;
import java.util.Map;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.Test;

/**
 * Test cases for a {@link Table} implementation supporting reads and writes.
 *
 * @author Jared Levy
 * @author Louis Wasserman
 */
@GwtCompatible
public abstract class AbstractTableTest<C extends @Nullable Character>
    extends AbstractTableReadTest<C> {

  void populate(Table<String, Integer, C> table, @Nullable Object... data) {
    checkArgument(data.length % 3 == 0);
    for (int i = 0; i < data.length; i += 3) {
      table.put(
          (String) data[i], (Integer) data[i + 1], nullableCellValue((Character) data[i + 2]));
    }
  }

  boolean supportsRemove() {
    return true;
  }

  boolean supportsNullValues() {
    return false;
  }

  @Test
  public void testClear() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    if (supportsRemove()) {
      table.clear();
      assertEquals(0, table.size());
      assertFalse(table.containsRow("foo"));
    } else {
      assertThrows(UnsupportedOperationException.class, () -> table.clear());
    }
  }

  @Test
  public void testPut() {
    assertThat(table.put("foo", 1, cellValue('a'))).isNull();
    assertThat(table.put("bar", 1, cellValue('b'))).isNull();
    assertThat(table.put("foo", 3, cellValue('c'))).isNull();
    assertEquals((Character) 'a', table.put("foo", 1, cellValue('d')));
    assertEquals((Character) 'd', table.get("foo", 1));
    assertEquals((Character) 'b', table.get("bar", 1));
    assertSize(3);
    assertEquals((Character) 'd', table.put("foo", 1, cellValue('d')));
    assertEquals((Character) 'd', table.get("foo", 1));
    assertSize(3);
  }

  @Test
  public void testPutNull() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    assertSize(3);
    assertThrows(NullPointerException.class, () -> table.put(null, 2, cellValue('d')));
    assertThrows(NullPointerException.class, () -> table.put("cat", null, cellValue('d')));
    if (supportsNullValues()) {
      assertThat(table.put("cat", 2, null)).isNull();
      assertTrue(table.contains("cat", 2));
    } else {
      assertThrows(NullPointerException.class, () -> table.put("cat", 2, null));
    }
    assertSize(3);
  }

  @Test
  public void testPutNullReplace() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');

    if (supportsNullValues()) {
      assertEquals((Character) 'b', table.put("bar", 1, nullableCellValue(null)));
      assertThat(table.get("bar", 1)).isNull();
    } else {
      assertThrows(NullPointerException.class, () -> table.put("bar", 1, nullableCellValue(null)));
    }
  }

  @Test
  public void testPutAllTable() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    Table<String, Integer, @NonNull C> other = HashBasedTable.create();
    other.put("foo", 1, cellValue('d'));
    other.put("bar", 2, cellValue('e'));
    other.put("cat", 2, cellValue('f'));
    table.putAll(other);
    assertEquals((Character) 'd', table.get("foo", 1));
    assertEquals((Character) 'b', table.get("bar", 1));
    assertEquals((Character) 'c', table.get("foo", 3));
    assertEquals((Character) 'e', table.get("bar", 2));
    assertEquals((Character) 'f', table.get("cat", 2));
    assertSize(5);
  }

  @Test
  public void testRemove() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    if (supportsRemove()) {
      assertThat(table.remove("cat", 1)).isNull();
      assertThat(table.remove("bar", 3)).isNull();
      assertEquals(3, table.size());
      assertEquals((Character) 'c', table.remove("foo", 3));
      assertEquals(2, table.size());
      assertEquals((Character) 'a', table.get("foo", 1));
      assertEquals((Character) 'b', table.get("bar", 1));
      assertThat(table.get("foo", 3)).isNull();
      assertThat(table.remove(null, 1)).isNull();
      assertThat(table.remove("foo", null)).isNull();
      assertThat(table.remove(null, null)).isNull();
      assertSize(2);
    } else {
      assertThrows(UnsupportedOperationException.class, () -> table.remove("foo", 3));
      assertEquals((Character) 'c', table.get("foo", 3));
    }
  }

  @Test
  public void testColumnValuesRemove() {
    if (supportsRemove()) {
      table = create("dog", 2, 'a', "foo", 1, 'a', "bar", 1, 'a', "cat", 1, 'b', "foo", 2, 'a');
      Collection<C> values = table.column(1).values();
      assertFalse(values.remove(null));
      assertFalse(values.remove(cellValue('z')));
      assertThat(values).containsExactly(cellValue('a'), cellValue('a'), cellValue('b'));

      assertTrue(values.remove(cellValue('a')));
      assertThat(values).containsExactly(cellValue('a'), cellValue('b'));
      assertEquals(4, table.size());
      assertEquals((Character) 'a', table.get("dog", 2));
      assertEquals((Character) 'a', table.get("foo", 2));
      assertEquals(table.contains("bar", 1), table.containsRow("bar"));

      assertTrue(values.remove(cellValue('a')));
      assertThat(values).containsExactly(cellValue('b'));
      assertFalse(table.containsRow("bar"));
      assertTrue(table.containsRow("foo"));
      assertFalse(table.contains("foo", 1));
      assertEquals((Character) 'a', table.get("dog", 2));
      assertEquals((Character) 'a', table.get("foo", 2));
      assertEquals(3, table.size());

      assertFalse(values.remove(cellValue('a')));
      assertThat(values).containsExactly(cellValue('b'));
    } else {
      table = create("foo", 1, 'a', "bar", 1, 'a', "cat", 1, 'b');
      Collection<C> values = table.column(1).values();
      C cell = cellValue('a');
      assertThrows(UnsupportedOperationException.class, () -> values.remove(cell));
      assertSize(3);
    }
  }

  @Test
  public void testRowClearAndPut() {
    if (supportsRemove()) {
      table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
      Map<Integer, C> row = table.row("foo");
      assertEquals(ImmutableMap.of(1, 'a', 3, 'c'), row);
      table.remove("foo", 3);
      assertEquals(ImmutableMap.of(1, 'a'), row);
      table.remove("foo", 1);
      assertEquals(ImmutableMap.of(), row);
      table.put("foo", 2, cellValue('b'));
      assertEquals(ImmutableMap.of(2, 'b'), row);
      row.clear();
      assertEquals(ImmutableMap.of(), row);
      table.put("foo", 5, cellValue('x'));
      assertEquals(ImmutableMap.of(5, 'x'), row);
    }
  }

  @SuppressWarnings("unchecked") // C can only be @Nullable Character or Character
  private @NonNull C cellValue(Character character) {
    return (C) character;
  }

  // Only safe wrt. ClassCastException. Not null-safe (can be used to test expected Table NPEs)
  @SuppressWarnings("unchecked")
  private C nullableCellValue(@Nullable Character character) {
    return (C) character;
  }
}
