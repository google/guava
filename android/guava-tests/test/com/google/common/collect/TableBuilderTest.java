/*
 * Copyright (C) 2026 The Guava Authors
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

import static com.google.common.testing.SerializableTester.reserializeAndAssert;
import static com.google.common.truth.Truth.assertThat;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.collect.TableBuilder.RowSortedTableBuilder;
import com.google.common.collect.TableBuilder.RowSortedTableBuilderWithRowKeys;
import com.google.common.collect.TableBuilder.TableBuilderWithRowKeys;
import com.google.common.testing.NullPointerTester;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.TreeMap;
import junit.framework.TestCase;
import org.jspecify.annotations.NullMarked;

/** Tests for {@link TableBuilder}. */
@GwtCompatible
@NullMarked
public class TableBuilderTest extends TestCase {

  @J2ktIncompatible
  @GwtIncompatible // doesn't build without explicit type parameters on build() methods
  public void testGenerics() {
    Table<String, Integer, Double> unusedA =
        TableBuilder.hashRowKeys().linkedHashColumnKeys().build();
    Table<String, Integer, Double> unusedB =
        TableBuilder.linkedHashRowKeys().treeColumnKeys().build();
    RowSortedTable<String, Integer, Double> unusedC =
        TableBuilder.treeRowKeys().hashColumnKeys().build();
    RowSortedTable<String, Integer, Double> unusedD =
        TableBuilder.treeRowKeys(String.CASE_INSENSITIVE_ORDER).treeColumnKeys().build();
    Table<RoundingMode, RoundingMode, String> unusedE =
        TableBuilder.enumRowKeys(RoundingMode.class).enumColumnKeys(RoundingMode.class).build();
  }

  public void testGenerics_gwtCompatible() {
    Table<String, Integer, Double> unusedA =
        TableBuilder.hashRowKeys().linkedHashColumnKeys().build();
    Table<String, Integer, Double> unusedB =
        rawtypeToWildcard(TableBuilder.linkedHashRowKeys().treeColumnKeys()).build();
    RowSortedTable<String, Integer, Double> unusedC =
        rawtypeToWildcard(TableBuilder.treeRowKeys()).hashColumnKeys().build();
    RowSortedTable<String, Integer, Double> unusedD =
        rawtypeToWildcard(TableBuilder.treeRowKeys(String.CASE_INSENSITIVE_ORDER).treeColumnKeys())
            .build();
    Table<RoundingMode, RoundingMode, String> unusedE =
        TableBuilder.enumRowKeys(RoundingMode.class).enumColumnKeys(RoundingMode.class).build();
  }

  @J2ktIncompatible
  @GwtIncompatible // doesn't build without explicit type parameters on build() methods
  public void testTreeRowKeys() {
    RowSortedTable<String, Integer, Character> table =
        TableBuilder.treeRowKeys().hashColumnKeys().build();
    table.put("c", 1, 'x');
    table.put("a", 2, 'y');
    table.put("b", 3, 'z');
    assertThat(table.rowKeySet()).containsExactly("a", "b", "c").inOrder();
    assertThat(table.rowKeySet().first()).isEqualTo("a");
    assertThat(table.rowMap().lastKey()).isEqualTo("c");
    assertThat(table.rowMap().headMap("c").keySet()).containsExactly("a", "b").inOrder();
    assertThat(table.rowMap().tailMap("b").keySet()).containsExactly("b", "c").inOrder();
    assertThat(table.rowMap().subMap("a", "c").keySet()).containsExactly("a", "b").inOrder();
  }

  public void testTreeRowKeys_gwtCompatible() {
    RowSortedTable<String, Integer, Character> table =
        rawtypeToWildcard(TableBuilder.treeRowKeys()).hashColumnKeys().build();
    table.put("c", 1, 'x');
    table.put("a", 2, 'y');
    table.put("b", 3, 'z');
    assertThat(table.rowKeySet()).containsExactly("a", "b", "c").inOrder();
    assertThat(table.rowKeySet().first()).isEqualTo("a");
    assertThat(table.rowMap().lastKey()).isEqualTo("c");
    assertThat(table.rowMap().headMap("c").keySet()).containsExactly("a", "b").inOrder();
    assertThat(table.rowMap().tailMap("b").keySet()).containsExactly("b", "c").inOrder();
    assertThat(table.rowMap().subMap("a", "c").keySet()).containsExactly("a", "b").inOrder();
  }

  public void testTreeRowKeysWithComparator() {
    RowSortedTable<String, Integer, String> table =
        TableBuilder.treeRowKeys(Ordering.<String>natural().reverse())
            .treeColumnKeys(Ordering.<Integer>natural().reverse())
            .build();
    table.put("a", 1, "a1");
    table.put("c", 2, "c2");
    table.put("b", 3, "b3");
    table.put("b", 1, "b1");
    table.put("b", 2, "b2");

    assertThat(table.rowKeySet()).containsExactly("c", "b", "a").inOrder();
    assertThat(table.row("b").keySet()).containsExactly(3, 2, 1).inOrder();
    assertThat(table.rowMap().comparator()).isEqualTo(Ordering.natural().reverse());
  }

  public void testLinkedHashOrdering() {
    Table<String, String, Integer> table =
        TableBuilder.linkedHashRowKeys().linkedHashColumnKeys().build();
    table.put("r2", "c2", 1);
    table.put("r1", "c1", 2);
    table.put("r2", "c1", 3);
    table.put("r3", "c3", 4);

    assertThat(table.rowKeySet()).containsExactly("r2", "r1", "r3").inOrder();
    assertThat(table.row("r2").keySet()).containsExactly("c2", "c1").inOrder();

    // Removing all cells in r2 and re-adding moves r2 to the end.
    table.row("r2").clear();
    table.put("r2", "c9", 5);
    assertThat(table.rowKeySet()).containsExactly("r1", "r3", "r2").inOrder();
  }

  public void testTreeColumnKeysOrdering() {
    Table<String, Integer, String> table =
        TableBuilder.linkedHashRowKeys()
            .treeColumnKeys(Ordering.<Integer>natural().reverse())
            .build();
    table.put("r2", 1, "a");
    table.put("r2", 3, "b");
    table.put("r2", 2, "c");
    table.put("r1", 10, "d");
    table.put("r1", 5, "e");

    assertThat(table.rowKeySet()).containsExactly("r2", "r1").inOrder();
    assertThat(table.row("r2").keySet()).containsExactly(3, 2, 1).inOrder();
    assertThat(table.row("r1").keySet()).containsExactly(10, 5).inOrder();
  }

  public void testEnumRowAndColumnKeysOrdering() {
    Table<RoundingMode, RoundingMode, Integer> table =
        TableBuilder.enumRowKeys(RoundingMode.class).enumColumnKeys(RoundingMode.class).build();
    table.put(RoundingMode.HALF_UP, RoundingMode.FLOOR, 1);
    table.put(RoundingMode.UP, RoundingMode.CEILING, 2);
    table.put(RoundingMode.HALF_UP, RoundingMode.UP, 3);
    table.put(RoundingMode.DOWN, RoundingMode.DOWN, 4);

    assertThat(table.rowKeySet())
        .containsExactly(RoundingMode.UP, RoundingMode.DOWN, RoundingMode.HALF_UP)
        .inOrder();
    assertThat(table.row(RoundingMode.HALF_UP).keySet())
        .containsExactly(RoundingMode.UP, RoundingMode.FLOOR)
        .inOrder();
  }

  public void testBackingMapImplementations() {
    StandardTable<String, String, Integer> hashTable =
        (StandardTable<String, String, Integer>)
            TableBuilder.hashRowKeys().hashColumnKeys().<String, String, Integer>build();
    assertThat(hashTable.backingMap.getClass())
        .isEqualTo(Platform.newHashMapWithExpectedSize(0).getClass());
    assertThat(hashTable.factory.get().getClass())
        .isEqualTo(Platform.newHashMapWithExpectedSize(0).getClass());

    StandardTable<String, String, Integer> linkedTable =
        (StandardTable<String, String, Integer>)
            TableBuilder.linkedHashRowKeys()
                .linkedHashColumnKeys()
                .<String, String, Integer>build();
    assertThat(linkedTable.backingMap.getClass())
        .isEqualTo(Platform.newLinkedHashMapWithExpectedSize(0).getClass());
    assertThat(linkedTable.factory.get().getClass())
        .isEqualTo(Platform.newLinkedHashMapWithExpectedSize(0).getClass());

    StandardRowSortedTable<String, String, Integer> treeTable =
        (StandardRowSortedTable<String, String, Integer>)
            TableBuilder.treeRowKeys(String.CASE_INSENSITIVE_ORDER)
                .treeColumnKeys(String.CASE_INSENSITIVE_ORDER)
                .<String, String, Integer>build();
    assertThat(treeTable.backingMap.getClass()).isEqualTo(TreeMap.class);
    assertThat(treeTable.factory.get().getClass()).isEqualTo(TreeMap.class);

    StandardTable<RoundingMode, RoundingMode, Integer> enumTable =
        (StandardTable<RoundingMode, RoundingMode, Integer>)
            TableBuilder.enumRowKeys(RoundingMode.class)
                .enumColumnKeys(RoundingMode.class)
                .<RoundingMode, RoundingMode, Integer>build();
    assertThat(enumTable.backingMap.getClass()).isEqualTo(EnumMap.class);
    assertThat(enumTable.factory.get().getClass()).isEqualTo(EnumMap.class);
  }

  public void testExpectedSizeZero() {
    ImmutableList<TableBuilder<Object, Object>> builders =
        ImmutableList.of(
            TableBuilder.hashRowKeys(0).hashColumnKeys(0),
            TableBuilder.hashRowKeys(0).linkedHashColumnKeys(0),
            TableBuilder.linkedHashRowKeys(0).hashColumnKeys(0),
            TableBuilder.linkedHashRowKeys(0).linkedHashColumnKeys(0));
    for (TableBuilder<Object, Object> builder : builders) {
      Table<String, String, Integer> table = builder.build();
      for (int i = 0; i < 10; i++) {
        table.put("r" + i, "c" + i, i);
      }
      assertThat(table.size()).isEqualTo(10);
    }

    RowSortedTable<String, String, Integer> sorted =
        TableBuilder.treeRowKeys(String.CASE_INSENSITIVE_ORDER).hashColumnKeys(0).build();
    sorted.put("b", "x", 1);
    sorted.put("a", "y", 2);
    assertThat(sorted.rowKeySet()).containsExactly("a", "b").inOrder();

    RowSortedTable<String, String, Integer> sortedLinked =
        TableBuilder.treeRowKeys(String.CASE_INSENSITIVE_ORDER).linkedHashColumnKeys(0).build();
    sortedLinked.put("b", "x", 1);
    sortedLinked.put("b", "a", 2);
    assertThat(sortedLinked.row("b").keySet()).containsExactly("x", "a").inOrder();
  }

  public void testNegativeExpectedSizesThrow() {
    assertThrows(IllegalArgumentException.class, () -> TableBuilder.hashRowKeys(-1));
    assertThrows(IllegalArgumentException.class, () -> TableBuilder.linkedHashRowKeys(-1));

    TableBuilderWithRowKeys<Object> rowBuilder = TableBuilder.hashRowKeys();
    assertThrows(IllegalArgumentException.class, () -> rowBuilder.hashColumnKeys(-1));
    assertThrows(IllegalArgumentException.class, () -> rowBuilder.linkedHashColumnKeys(-1));

    RowSortedTableBuilderWithRowKeys<String> sortedRowBuilder =
        TableBuilder.treeRowKeys(String.CASE_INSENSITIVE_ORDER);
    assertThrows(IllegalArgumentException.class, () -> sortedRowBuilder.hashColumnKeys(-1));
    assertThrows(IllegalArgumentException.class, () -> sortedRowBuilder.linkedHashColumnKeys(-1));
  }

  public void testBuildCopy() {
    ImmutableTable<String, Integer, Character> source =
        ImmutableTable.<String, Integer, Character>builder()
            .put("foo", 3, 'a')
            .put("bar", 1, 'b')
            .put("foo", 2, 'c')
            .buildOrThrow();

    Table<String, Integer, Character> copy =
        TableBuilder.linkedHashRowKeys().linkedHashColumnKeys().build(source);
    assertThat(copy).isEqualTo(source);
    assertThat(copy.rowKeySet()).containsExactly("foo", "bar").inOrder();
    assertThat(copy.row("foo").keySet()).containsExactly(3, 2).inOrder();
    copy.put("baz", 4, 'd');
    assertThat(source.containsRow("baz")).isFalse();

    RowSortedTable<String, Integer, Character> sortedCopy =
        TableBuilder.treeRowKeys(String.CASE_INSENSITIVE_ORDER)
            .linkedHashColumnKeys()
            .build(source);
    assertThat(sortedCopy).isEqualTo(source);
    assertThat(sortedCopy.rowKeySet()).containsExactly("bar", "foo").inOrder();
    assertThat(sortedCopy.row("foo").keySet()).containsExactly(3, 2).inOrder();

    // ArrayTable has null values by default; build(Table) rejects null cell values.
    ArrayTable<String, Integer, Character> tableWithNullValue =
        ArrayTable.create(ImmutableList.of("r1"), ImmutableList.of(1));
    TableBuilder<Object, Object> builder = TableBuilder.hashRowKeys().hashColumnKeys();
    assertThrows(NullPointerException.class, () -> builder.build(tableWithNullValue));
  }

  public void testBuilderImmutabilityAndReuse() {
    TableBuilderWithRowKeys<Object> rowBuilder = TableBuilder.linkedHashRowKeys();
    TableBuilder<Object, Object> hashCols = rowBuilder.hashColumnKeys();
    TableBuilder<Object, Object> linkedCols = rowBuilder.linkedHashColumnKeys();

    Table<String, String, Integer> first = hashCols.build();
    Table<String, String, Integer> second = hashCols.build();
    Table<String, String, Integer> third = linkedCols.build();

    first.put("r", "c", 1);
    assertThat(second).isEmpty();
    assertThat(third).isEmpty();
    assertThat(first.get("r", "c")).isEqualTo(1);
  }

  @SuppressWarnings("nullness") // intentionally testing runtime null-rejection contract
  public void testNullKeysAndValuesRejectedInBuiltTable() {
    Table<String, String, Integer> table = TableBuilder.hashRowKeys().hashColumnKeys().build();
    assertThrows(NullPointerException.class, () -> table.put(null, "c", 1));
    assertThrows(NullPointerException.class, () -> table.put("r", null, 1));
    assertThrows(NullPointerException.class, () -> table.put("r", "c", null));
    assertThat(table.contains(null, "c")).isFalse();
    assertThat(table.contains("r", null)).isFalse();
    assertThat(table.get(null, "c")).isNull();
    assertThat(table.get("r", null)).isNull();
    assertThat(table.remove(null, "c")).isNull();
    assertThat(table.remove("r", null)).isNull();
    assertThat(table).isEmpty();
  }

  @GwtIncompatible
  @J2ktIncompatible
  public void testBuilderNullArgumentChecks() {
    NullPointerTester tester = new NullPointerTester();
    tester.setDefault(Comparator.class, Ordering.natural());
    tester.setDefault(Class.class, RoundingMode.class);

    tester.testAllPublicStaticMethods(TableBuilder.class);
    tester.testAllPublicInstanceMethods(TableBuilder.hashRowKeys());
    tester.testAllPublicInstanceMethods(TableBuilder.treeRowKeys());
    tester.testAllPublicInstanceMethods(TableBuilder.hashRowKeys().hashColumnKeys());
    tester.testAllPublicInstanceMethods(TableBuilder.treeRowKeys().hashColumnKeys());
  }

  @GwtIncompatible
  @J2ktIncompatible
  public void testSerialization() {
    for (TableBuilderWithRowKeys<? super RoundingMode> rowBuilder :
        ImmutableList.<TableBuilderWithRowKeys<? super RoundingMode>>of(
            TableBuilder.hashRowKeys(),
            TableBuilder.linkedHashRowKeys(),
            TableBuilder.treeRowKeys(),
            TableBuilder.treeRowKeys(Ordering.<RoundingMode>natural().reverse()),
            TableBuilder.enumRowKeys(RoundingMode.class))) {
      for (TableBuilder<? super RoundingMode, ? super RoundingMode> builder :
          ImmutableList.<TableBuilder<? super RoundingMode, ? super RoundingMode>>of(
              rowBuilder.hashColumnKeys(),
              rowBuilder.linkedHashColumnKeys(),
              rowBuilder.treeColumnKeys(),
              rowBuilder.treeColumnKeys(Ordering.<RoundingMode>natural().reverse()),
              rowBuilder.enumColumnKeys(RoundingMode.class))) {
        Table<RoundingMode, RoundingMode, String> empty = builder.build();
        reserializeAndAssert(empty);

        Table<RoundingMode, RoundingMode, String> populated = builder.build();
        populated.put(RoundingMode.HALF_UP, RoundingMode.DOWN, "a");
        populated.put(RoundingMode.UP, RoundingMode.CEILING, "b");
        Table<RoundingMode, RoundingMode, String> copy = reserializeAndAssert(populated);
        copy.put(RoundingMode.FLOOR, RoundingMode.FLOOR, "c");
        assertThat(copy.get(RoundingMode.FLOOR, RoundingMode.FLOOR)).isEqualTo("c");
      }
    }
  }

  // The rawtypeToWildcard overloads exist because J2kt cannot translate the Comparable rawtype in a
  // usable way (it becomes Comparable<Object>, but types are typically only Comparable to
  // themselves). The casts are safe because a builder's type arguments are only upper bounds on the
  // key types of the tables it builds; the builders never store instances of those types.
  @SuppressWarnings({"rawtypes", "unchecked"})
  private static RowSortedTableBuilderWithRowKeys<Comparable<?>> rawtypeToWildcard(
      RowSortedTableBuilderWithRowKeys<Comparable> treeRowKeys) {
    return (RowSortedTableBuilderWithRowKeys) treeRowKeys;
  }

  // Safe for the same reason as the overload above: only an upper bound changes.
  @SuppressWarnings({"rawtypes", "unchecked"})
  private static <R> TableBuilder<R, Comparable<?>> rawtypeToWildcard(
      TableBuilder<R, Comparable> tableBuilder) {
    return (TableBuilder) tableBuilder;
  }

  // Safe for the same reason as the overload above: only an upper bound changes.
  @SuppressWarnings({"rawtypes", "unchecked"})
  private static <R> RowSortedTableBuilder<R, Comparable<?>> rawtypeToWildcard(
      RowSortedTableBuilder<R, Comparable> tableBuilder) {
    return (RowSortedTableBuilder) tableBuilder;
  }
}
