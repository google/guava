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

import static com.google.common.collect.Tables.immutableCell;
import static com.google.common.testing.SerializableTester.reserializeAndAssert;
import static com.google.common.truth.Truth.assertThat;
import static java.util.Arrays.asList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.collect.Table.Cell;
import com.google.common.testing.EqualsTester;
import com.google.common.testing.NullPointerTester;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.junit.Test;

/**
 * Test cases for {@link ArrayTable}.
 *
 * @author Jared Levy
 */
@GwtCompatible
public class ArrayTableTest extends AbstractTableTest<@Nullable Character> {

  @Override
  ArrayTable<String, Integer, Character> create(@Nullable Object... data) {
    // TODO: Specify different numbers of rows and columns, to detect problems
    // that arise when the wrong size is used.
    ArrayTable<String, Integer, Character> table =
        ArrayTable.create(asList("foo", "bar", "cat"), asList(1, 2, 3));
    populate(table, data);
    return table;
  }

  @Override
  void assertSize(int expectedSize) {
    assertEquals(9, table.size());
  }

  @Override
  boolean supportsRemove() {
    return false;
  }

  @Override
  boolean supportsNullValues() {
    return true;
  }

  // Overriding tests of behavior that differs for ArrayTable.

  @Override
  @Test
  public void testContains() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    assertTrue(table.contains("foo", 1));
    assertTrue(table.contains("bar", 1));
    assertTrue(table.contains("foo", 3));
    assertTrue(table.contains("foo", 2));
    assertTrue(table.contains("bar", 3));
    assertTrue(table.contains("cat", 1));
    assertFalse(table.contains("foo", -1));
    assertFalse(table.contains("bad", 1));
    assertFalse(table.contains("bad", -1));
    assertFalse(table.contains("foo", null));
    assertFalse(table.contains(null, 1));
    assertFalse(table.contains(null, null));
  }

  @Override
  @Test
  public void testContainsRow() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    assertTrue(table.containsRow("foo"));
    assertTrue(table.containsRow("bar"));
    assertTrue(table.containsRow("cat"));
    assertFalse(table.containsRow("bad"));
    assertFalse(table.containsRow(null));
  }

  @Override
  @Test
  public void testContainsColumn() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    assertTrue(table.containsColumn(1));
    assertTrue(table.containsColumn(3));
    assertTrue(table.containsColumn(2));
    assertFalse(table.containsColumn(-1));
    assertFalse(table.containsColumn(null));
  }

  @Override
  @Test
  public void testContainsValue() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    assertTrue(table.containsValue('a'));
    assertTrue(table.containsValue('b'));
    assertTrue(table.containsValue('c'));
    assertFalse(table.containsValue('x'));
    assertTrue(table.containsValue(null));
  }

  @Override
  @Test
  public void testIsEmpty() {
    assertFalse(table.isEmpty());
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    assertFalse(table.isEmpty());
  }

  @Override
  @Test
  public void testEquals() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    Table<String, Integer, Character> hashCopy = HashBasedTable.create();
    hashCopy.put("foo", 1, 'a');
    hashCopy.put("bar", 1, 'b');
    hashCopy.put("foo", 3, 'c');
    Table<String, Integer, @Nullable Character> reordered =
        create("foo", 3, 'c', "foo", 1, 'a', "bar", 1, 'b');
    Table<String, Integer, @Nullable Character> smaller = create("foo", 1, 'a', "bar", 1, 'b');
    Table<String, Integer, @Nullable Character> swapOuter =
        create("bar", 1, 'a', "foo", 1, 'b', "bar", 3, 'c');
    Table<String, Integer, @Nullable Character> swapValues =
        create("foo", 1, 'c', "bar", 1, 'b', "foo", 3, 'a');

    new EqualsTester()
        .addEqualityGroup(table, reordered)
        .addEqualityGroup(hashCopy)
        .addEqualityGroup(smaller)
        .addEqualityGroup(swapOuter)
        .addEqualityGroup(swapValues)
        .testEquals();
  }

  @Override
  @Test
  public void testHashCode() {
    table = ArrayTable.create(asList("foo", "bar"), asList(1, 3));
    table.put("foo", 1, 'a');
    table.put("bar", 1, 'b');
    table.put("foo", 3, 'c');
    int expected =
        Objects.hash("foo", 1, 'a')
            + Objects.hash("bar", 1, 'b')
            + Objects.hash("foo", 3, 'c')
            + Objects.hash("bar", 3, 0);
    assertEquals(expected, table.hashCode());
  }

  @Override
  @Test
  public void testRow() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    Map<Integer, @Nullable Character> expected = new HashMap<>();
    expected.put(1, 'a');
    expected.put(3, 'c');
    expected.put(2, null);
    assertEquals(expected, table.row("foo"));
  }

  @Override
  @Test
  public void testColumn() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    Map<String, @Nullable Character> expected = new HashMap<>();
    expected.put("foo", 'a');
    expected.put("bar", 'b');
    expected.put("cat", null);
    assertEquals(expected, table.column(1));
  }

  @Override
  @Test
  public void testToStringSize1() {
    table = ArrayTable.create(ImmutableList.of("foo"), ImmutableList.of(1));
    table.put("foo", 1, 'a');
    assertThat(table.toString()).isEqualTo("{foo={1=a}}");
  }

  @Test
  public void testCreateDuplicateRows() {
    assertThrows(
        IllegalArgumentException.class,
        () -> ArrayTable.create(asList("foo", "bar", "foo"), asList(1, 2, 3)));
  }

  @Test
  public void testCreateDuplicateColumns() {
    assertThrows(
        IllegalArgumentException.class,
        () -> ArrayTable.create(asList("foo", "bar"), asList(1, 2, 3, 2)));
  }

  @Test
  public void testCreateEmptyRows() {
    assertThrows(
        IllegalArgumentException.class,
        () -> ArrayTable.create(Arrays.<String>asList(), asList(1, 2, 3)));
  }

  @Test
  public void testCreateEmptyColumns() {
    assertThrows(
        IllegalArgumentException.class,
        () -> ArrayTable.create(asList("foo", "bar"), Arrays.<Integer>asList()));
  }

  @Test
  public void testCreateEmptyRowsXColumns() {
    ArrayTable<String, String, Character> table =
        ArrayTable.create(Arrays.asList(), Arrays.asList());
    assertThat(table).isEmpty();
    assertThat(table).hasSize(0);
    assertThat(table.columnKeyList()).isEmpty();
    assertThat(table.rowKeyList()).isEmpty();
    assertThat(table.columnKeySet()).isEmpty();
    assertThat(table.rowKeySet()).isEmpty();
    assertThrows(IndexOutOfBoundsException.class, () -> table.at(0, 0));
  }

  @GwtIncompatible // toArray
  @Test
  public void testEmptyToArry() {
    ArrayTable<String, String, Character> table =
        ArrayTable.create(Arrays.asList(), Arrays.asList());
    assertThat(table.toArray(Character.class)).asList().isEmpty();
  }

  @Test
  public void testCreateCopyArrayTable() {
    Table<String, Integer, @Nullable Character> original =
        create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    Table<String, Integer, @Nullable Character> copy = ArrayTable.create(original);
    assertEquals(original, copy);
    original.put("foo", 1, 'd');
    assertEquals((Character) 'd', original.get("foo", 1));
    assertEquals((Character) 'a', copy.get("foo", 1));
    assertEquals(copy.rowKeySet(), original.rowKeySet());
    assertEquals(copy.columnKeySet(), original.columnKeySet());
  }

  @Test
  public void testCreateCopyHashBasedTable() {
    Table<String, Integer, Character> original = HashBasedTable.create();
    original.put("foo", 1, 'a');
    original.put("bar", 1, 'b');
    original.put("foo", 3, 'c');
    Table<String, Integer, @Nullable Character> copy = ArrayTable.create(original);
    assertEquals(4, copy.size());
    assertEquals((Character) 'a', copy.get("foo", 1));
    assertEquals((Character) 'b', copy.get("bar", 1));
    assertEquals((Character) 'c', copy.get("foo", 3));
    assertThat(copy.get("bar", 3)).isNull();
    original.put("foo", 1, 'd');
    assertEquals((Character) 'd', original.get("foo", 1));
    assertEquals((Character) 'a', copy.get("foo", 1));
    assertEquals(copy.rowKeySet(), ImmutableSet.of("foo", "bar"));
    assertEquals(copy.columnKeySet(), ImmutableSet.of(1, 3));
  }

  @Test
  public void testCreateCopyEmptyTable() {
    Table<String, Integer, Character> original = HashBasedTable.create();
    ArrayTable<String, Integer, Character> copy = ArrayTable.create(original);
    assertThat(copy).isEqualTo(original);
    assertThat(copy)
        .isEqualTo(ArrayTable.create(Arrays.<String>asList(), Arrays.<Integer>asList()));
    assertThat(copy).isEmpty();
  }

  @Test
  public void testCreateCopyEmptyArrayTable() {
    Table<String, Integer, @Nullable Character> original =
        ArrayTable.create(Arrays.asList(), Arrays.asList());
    ArrayTable<String, Integer, Character> copy = ArrayTable.create(original);
    assertThat(copy).isEqualTo(original);
    assertThat(copy).isEmpty();
  }

  @Test
  public void testSerialization() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    reserializeAndAssert(table);
  }

  @J2ktIncompatible
  @GwtIncompatible // reflection
  @Test
  public void testNullPointerStatic() {
    new NullPointerTester().testAllPublicStaticMethods(ArrayTable.class);
  }

  @Test
  public void testToString_ordered() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    assertThat(table.toString())
        .isEqualTo(
            "{foo={1=a, 2=null, 3=c}, "
                + "bar={1=b, 2=null, 3=null}, "
                + "cat={1=null, 2=null, 3=null}}");
    assertThat(table.rowMap().toString())
        .isEqualTo(
            "{foo={1=a, 2=null, 3=c}, "
                + "bar={1=b, 2=null, 3=null}, "
                + "cat={1=null, 2=null, 3=null}}");
  }

  @Test
  public void testCellSetToString_ordered() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    assertThat(table.cellSet().toString())
        .isEqualTo(
            "[(foo,1)=a, (foo,2)=null, (foo,3)=c, "
                + "(bar,1)=b, (bar,2)=null, (bar,3)=null, "
                + "(cat,1)=null, (cat,2)=null, (cat,3)=null]");
  }

  @Test
  public void testRowKeySetToString_ordered() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    assertThat(table.rowKeySet().toString()).isEqualTo("[foo, bar, cat]");
  }

  @Test
  public void testColumnKeySetToString_ordered() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    assertThat(table.columnKeySet().toString()).isEqualTo("[1, 2, 3]");
  }

  @Test
  public void testValuesToString_ordered() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    assertThat(table.values().toString())
        .isEqualTo("[a, null, c, b, null, null, null, null, null]");
  }

  @Test
  public void testRowKeyList() {
    ArrayTable<String, Integer, Character> table =
        create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    assertThat(table.rowKeyList()).containsExactly("foo", "bar", "cat").inOrder();
  }

  @Test
  public void testColumnKeyList() {
    ArrayTable<String, Integer, Character> table =
        create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    assertThat(table.columnKeyList()).containsExactly(1, 2, 3).inOrder();
  }

  @Test
  public void testGetMissingKeys() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    assertThat(table.get("dog", 1)).isNull();
    assertThat(table.get("foo", 4)).isNull();
  }

  @Test
  public void testAt() {
    ArrayTable<String, Integer, Character> table =
        create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    assertEquals((Character) 'b', table.at(1, 0));
    assertEquals((Character) 'c', table.at(0, 2));
    assertThat(table.at(1, 2)).isNull();
    assertThrows(IndexOutOfBoundsException.class, () -> table.at(1, 3));
    assertThrows(IndexOutOfBoundsException.class, () -> table.at(1, -1));
    assertThrows(IndexOutOfBoundsException.class, () -> table.at(3, 2));
    assertThrows(IndexOutOfBoundsException.class, () -> table.at(-1, 2));
  }

  @Test
  public void testSet() {
    ArrayTable<String, Integer, Character> table =
        create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    assertEquals((Character) 'b', table.set(1, 0, 'd'));
    assertEquals((Character) 'd', table.get("bar", 1));
    assertThat(table.set(2, 0, 'e')).isNull();
    assertEquals((Character) 'e', table.get("cat", 1));
    assertEquals((Character) 'a', table.set(0, 0, null));
    assertThat(table.get("foo", 1)).isNull();
    assertThrows(IndexOutOfBoundsException.class, () -> table.set(1, 3, 'z'));
    assertThrows(IndexOutOfBoundsException.class, () -> table.set(1, -1, 'z'));
    assertThrows(IndexOutOfBoundsException.class, () -> table.set(3, 2, 'z'));
    assertThrows(IndexOutOfBoundsException.class, () -> table.set(-1, 2, 'z'));
    assertFalse(table.containsValue('z'));
  }

  @Test
  public void testEraseAll() {
    ArrayTable<String, Integer, Character> table =
        create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    table.eraseAll();
    assertEquals(9, table.size());
    assertThat(table.get("bar", 1)).isNull();
    assertTrue(table.containsRow("foo"));
    assertFalse(table.containsValue('a'));
  }

  @Test
  public void testPutIllegal() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    IllegalArgumentException expected =
        assertThrows(IllegalArgumentException.class, () -> table.put("dog", 1, 'd'));
    assertThat(expected).hasMessageThat().isEqualTo("Row dog not in [foo, bar, cat]");
    expected = assertThrows(IllegalArgumentException.class, () -> table.put("foo", 4, 'd'));
    assertThat(expected).hasMessageThat().isEqualTo("Column 4 not in [1, 2, 3]");
    assertFalse(table.containsValue('d'));
  }

  @Test
  public void testErase() {
    ArrayTable<String, Integer, Character> table =
        create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    assertEquals((Character) 'b', table.erase("bar", 1));
    assertThat(table.get("bar", 1)).isNull();
    assertEquals(9, table.size());
    assertThat(table.erase("bar", 1)).isNull();
    assertThat(table.erase("foo", 2)).isNull();
    assertThat(table.erase("dog", 1)).isNull();
    assertThat(table.erase("bar", 5)).isNull();
    assertThat(table.erase(null, 1)).isNull();
    assertThat(table.erase("bar", null)).isNull();
  }

  @GwtIncompatible // ArrayTable.toArray(Class)
  @Test
  public void testToArray() {
    ArrayTable<String, Integer, Character> table =
        create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    Character[][] array = table.toArray(Character.class);
    assertThat(array).hasLength(3);
    assertThat(array[0]).asList().containsExactly('a', null, 'c').inOrder();
    assertThat(array[1]).asList().containsExactly('b', null, null).inOrder();
    assertThat(array[2]).asList().containsExactly(null, null, null).inOrder();
    table.set(0, 2, 'd');
    assertEquals((Character) 'c', array[0][2]);
    array[0][2] = 'e';
    assertEquals((Character) 'd', table.at(0, 2));
  }

  @Test
  public void testCellReflectsChanges() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    Cell<String, Integer, Character> cell = table.cellSet().iterator().next();
    assertEquals(immutableCell("foo", 1, 'a'), cell);
    assertEquals((Character) 'a', table.put("foo", 1, 'd'));
    assertEquals(immutableCell("foo", 1, 'd'), cell);
  }

  @Test
  public void testRowMissing() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    Map<Integer, Character> row = table.row("dog");
    assertTrue(row.isEmpty());
    assertThrows(UnsupportedOperationException.class, () -> row.put(1, 'd'));
  }

  @Test
  public void testColumnMissing() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    Map<String, Character> column = table.column(4);
    assertTrue(column.isEmpty());
    assertThrows(UnsupportedOperationException.class, () -> column.put("foo", 'd'));
  }

  @Test
  public void testRowPutIllegal() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    Map<Integer, Character> map = table.row("foo");
    IllegalArgumentException expected =
        assertThrows(IllegalArgumentException.class, () -> map.put(4, 'd'));
    assertThat(expected).hasMessageThat().isEqualTo("Column 4 not in [1, 2, 3]");
  }

  @Test
  public void testColumnPutIllegal() {
    table = create("foo", 1, 'a', "bar", 1, 'b', "foo", 3, 'c');
    Map<String, Character> map = table.column(3);
    IllegalArgumentException expected =
        assertThrows(IllegalArgumentException.class, () -> map.put("dog", 'd'));
    assertThat(expected).hasMessageThat().isEqualTo("Row dog not in [foo, bar, cat]");
  }

  @J2ktIncompatible
  @GwtIncompatible // reflection
  @Test
  public void testNulls() {
    new NullPointerTester().testAllPublicInstanceMethods(create());
  }

  @GwtIncompatible
  @J2ktIncompatible
  @Test
  public void testSerializable() {
    reserializeAndAssert(create());
  }
}
