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

import static com.google.common.base.Preconditions.checkNotNull;
import static com.google.common.collect.CollectPreconditions.checkNonnegative;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.base.Supplier;
import java.io.Serializable;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * An immutable builder for {@link Table} instances, letting you independently select the desired
 * behaviors (for example, ordering) of the backing row map and per-row column maps. Example:
 *
 * {@snippet :
 * Table<UserId, MetricName, Double> metricsByUser =
 *     TableBuilder.linkedHashRowKeys().hashColumnKeys().build();
 * RowSortedTable<String, ColumnId, Value> sortedRows =
 *     TableBuilder.treeRowKeys().linkedHashColumnKeys().build();
 * }
 *
 * <p>{@code TableBuilder} instances are immutable. Invoking a configuration method has no effect on
 * the receiving instance; you must store and use the new builder instance it returns instead.
 *
 * <p>The generated tables do not support null row keys, column keys, or values. Lookups by row key
 * are faster than lookups by column key, because the data is stored in a {@code Map<R, Map<C, V>>}.
 * The views returned by {@link Table#column}, {@link Table#columnKeySet}, and {@link
 * Table#columnMap} have iterators that do not support {@code remove()}.
 *
 * <p>The generated tables are serializable if the row key, column key, and value types are
 * serializable, unless stated otherwise in one of the configuration methods.
 *
 * @param <R0> An upper bound on the row key type of the generated table.
 * @param <C0> An upper bound on the column key type of the generated table.
 * @since NEXT
 */
@GwtCompatible
public abstract class TableBuilder<R0, C0> {
  /*
   * Making R0 and C0 upper bounds on the row and column key types, rather than the actual types,
   * allows type parameters to be left implicit more often. MultimapBuilder and CacheBuilder use the
   * same technique.
   */

  private TableBuilder() {}

  private static final int DEFAULT_EXPECTED_ROWS = 8;

  /** Uses a hash table to map row keys to column maps. */
  public static TableBuilderWithRowKeys<Object> hashRowKeys() {
    return hashRowKeys(DEFAULT_EXPECTED_ROWS);
  }

  /**
   * Uses a hash table to map row keys to column maps, initialized to expect the specified number of
   * rows.
   *
   * @throws IllegalArgumentException if {@code expectedRows < 0}
   */
  public static TableBuilderWithRowKeys<Object> hashRowKeys(int expectedRows) {
    checkNonnegative(expectedRows, "expectedRows");
    return new TableBuilderWithRowKeys<Object>() {
      @Override
      <R, C, V> Map<R, Map<C, V>> createMap() {
        return Platform.newHashMapWithExpectedSize(expectedRows);
      }
    };
  }

  /**
   * Uses a linked hash table to map row keys to column maps.
   *
   * <p>The collections returned by {@link Table#rowKeySet()} and {@link Table#rowMap()} will
   * iterate through the row keys in the order that they were first added to the table, save that if
   * all cells associated with a row key are removed and then the row key is added back into the
   * table, that row key will come last in the row iteration order.
   */
  public static TableBuilderWithRowKeys<Object> linkedHashRowKeys() {
    return linkedHashRowKeys(DEFAULT_EXPECTED_ROWS);
  }

  /**
   * Uses a linked hash table to map row keys to column maps, initialized to expect the specified
   * number of rows.
   *
   * <p>The collections returned by {@link Table#rowKeySet()} and {@link Table#rowMap()} will
   * iterate through the row keys in the order that they were first added to the table, save that if
   * all cells associated with a row key are removed and then the row key is added back into the
   * table, that row key will come last in the row iteration order.
   *
   * @throws IllegalArgumentException if {@code expectedRows < 0}
   */
  public static TableBuilderWithRowKeys<Object> linkedHashRowKeys(int expectedRows) {
    checkNonnegative(expectedRows, "expectedRows");
    return new TableBuilderWithRowKeys<Object>() {
      @Override
      <R, C, V> Map<R, Map<C, V>> createMap() {
        return Platform.newLinkedHashMapWithExpectedSize(expectedRows);
      }
    };
  }

  /**
   * Uses a naturally-ordered {@link TreeMap} to map row keys to column maps, producing a {@link
   * RowSortedTable}.
   *
   * <p>The collections returned by {@link RowSortedTable#rowKeySet()} and {@link
   * RowSortedTable#rowMap()} will iterate through the row keys in sorted order.
   */
  @SuppressWarnings("rawtypes") // https://github.com/google/guava/issues/989
  public static RowSortedTableBuilderWithRowKeys<Comparable> treeRowKeys() {
    return treeRowKeys(Ordering.natural());
  }

  /**
   * Uses a {@link TreeMap} sorted by the specified comparator to map row keys to column maps,
   * producing a {@link RowSortedTable}.
   *
   * <p>The collections returned by {@link RowSortedTable#rowKeySet()} and {@link
   * RowSortedTable#rowMap()} will iterate through the row keys in sorted order.
   *
   * <p>Tables generated by the resulting builder will not be serializable if {@code comparator} is
   * not serializable.
   */
  public static <R0> RowSortedTableBuilderWithRowKeys<R0> treeRowKeys(Comparator<R0> comparator) {
    checkNotNull(comparator, "comparator");
    return new RowSortedTableBuilderWithRowKeys<R0>() {
      @Override
      <R extends R0, C, V> SortedMap<R, Map<C, V>> createMap() {
        return new TreeMap<>(comparator);
      }
    };
  }

  /**
   * Uses an {@link EnumMap} to map row keys to column maps.
   *
   * <p>The collections returned by {@link Table#rowKeySet()} and {@link Table#rowMap()} will
   * iterate through the row keys in the order that the enum constants are declared.
   */
  public static <R0 extends Enum<R0>> TableBuilderWithRowKeys<R0> enumRowKeys(
      Class<R0> rowKeyClass) {
    checkNotNull(rowKeyClass, "rowKeyClass");
    return new TableBuilderWithRowKeys<R0>() {
      // R must actually be R0, since enums are effectively final (their subclasses are
      // inaccessible), so an EnumMap keyed by R0 is also a Map keyed by R.
      @SuppressWarnings("unchecked")
      @Override
      <R extends R0, C, V> Map<R, Map<C, V>> createMap() {
        return (Map<R, Map<C, V>>) new EnumMap<R0, Map<C, V>>(rowKeyClass);
      }
    };
  }

  /** Returns a new, empty {@code Table} with the specified implementation. */
  public abstract <R extends R0, C extends C0, V> Table<R, C, V> build();

  /**
   * Returns a {@code Table} with the specified implementation, initialized with the cells of {@code
   * table}.
   *
   * @throws NullPointerException if {@code table} is null, or if any row key, column key, or value
   *     in {@code table} is null
   */
  public <R extends R0, C extends C0, V> Table<R, C, V> build(
      Table<? extends R, ? extends C, ? extends V> table) {
    checkNotNull(table, "table");
    Table<R, C, V> result = build();
    result.putAll(table);
    return result;
  }

  /**
   * An intermediate stage in a {@link TableBuilder} in which the row-map implementation has been
   * specified, but the per-row column-map implementation has not. To create an instance, use one of
   * the static methods on {@link TableBuilder}, such as {@link TableBuilder#hashRowKeys()} or
   * {@link TableBuilder#enumRowKeys(Class)}.
   *
   * @param <R0> An upper bound on the row key type of the generated table.
   * @since NEXT
   */
  public abstract static class TableBuilderWithRowKeys<R0> {
    private static final int DEFAULT_EXPECTED_COLUMNS_PER_ROW = 2;

    TableBuilderWithRowKeys() {}

    abstract <R extends R0, C, V> Map<R, Map<C, V>> createMap();

    /** Uses a hash table to map column keys to values within each row. */
    public TableBuilder<R0, Object> hashColumnKeys() {
      return hashColumnKeys(DEFAULT_EXPECTED_COLUMNS_PER_ROW);
    }

    /**
     * Uses a hash table to map column keys to values within each row, initialized to expect the
     * specified number of columns per row.
     *
     * @throws IllegalArgumentException if {@code expectedColumnsPerRow < 0}
     */
    public TableBuilder<R0, Object> hashColumnKeys(int expectedColumnsPerRow) {
      checkNonnegative(expectedColumnsPerRow, "expectedColumnsPerRow");
      return new TableBuilder<R0, Object>() {
        @Override
        public <R extends R0, C, V> Table<R, C, V> build() {
          return new StandardTable<>(
              TableBuilderWithRowKeys.this.createMap(),
              new HashMapSupplier<C, V>(expectedColumnsPerRow));
        }
      };
    }

    /** Uses an insertion-ordered linked hash table to map column keys to values within each row. */
    public TableBuilder<R0, Object> linkedHashColumnKeys() {
      return linkedHashColumnKeys(DEFAULT_EXPECTED_COLUMNS_PER_ROW);
    }

    /**
     * Uses an insertion-ordered linked hash table to map column keys to values within each row,
     * initialized to expect the specified number of columns per row.
     *
     * @throws IllegalArgumentException if {@code expectedColumnsPerRow < 0}
     */
    public TableBuilder<R0, Object> linkedHashColumnKeys(int expectedColumnsPerRow) {
      checkNonnegative(expectedColumnsPerRow, "expectedColumnsPerRow");
      return new TableBuilder<R0, Object>() {
        @Override
        public <R extends R0, C, V> Table<R, C, V> build() {
          return new StandardTable<>(
              TableBuilderWithRowKeys.this.createMap(),
              new LinkedHashMapSupplier<C, V>(expectedColumnsPerRow));
        }
      };
    }

    /**
     * Uses a naturally-ordered {@link TreeMap} to map column keys to values within each row.
     *
     * <p>Within each row (for example, {@link Table#row(Object)}), column keys iterate in sorted
     * order. However, {@link Table#columnKeySet()} iterates row by row, skipping columns already
     * seen in earlier rows, rather than in globally sorted order, and {@link Table#row(Object)}
     * returns a {@link Map} rather than a {@link SortedMap}. If you need sorted rows, globally
     * sorted {@code columnKeySet()}, and {@code SortedMap} row views, use {@link
     * TreeBasedTable#create()}.
     */
    @SuppressWarnings("rawtypes") // https://github.com/google/guava/issues/989
    public TableBuilder<R0, Comparable> treeColumnKeys() {
      return treeColumnKeys(Ordering.natural());
    }

    /**
     * Uses a {@link TreeMap} ordered by the specified comparator to map column keys to values
     * within each row.
     *
     * <p>Within each row (for example, {@link Table#row(Object)}), column keys iterate in sorted
     * order. However, {@link Table#columnKeySet()} iterates row by row, skipping columns already
     * seen in earlier rows, rather than in globally sorted order, and {@link Table#row(Object)}
     * returns a {@link Map} rather than a {@link SortedMap}. If you need sorted rows, globally
     * sorted {@code columnKeySet()}, and {@code SortedMap} row views, use {@link
     * TreeBasedTable#create(Comparator, Comparator)}.
     *
     * <p>Tables generated by the resulting builder will not be serializable if {@code comparator}
     * is not serializable.
     */
    public <C0> TableBuilder<R0, C0> treeColumnKeys(Comparator<C0> comparator) {
      checkNotNull(comparator, "comparator");
      return new TableBuilder<R0, C0>() {
        @Override
        public <R extends R0, C extends C0, V> Table<R, C, V> build() {
          return new StandardTable<>(
              TableBuilderWithRowKeys.this.createMap(), new TreeMapSupplier<C, V>(comparator));
        }
      };
    }

    /**
     * Uses an {@link EnumMap} to map column keys to values within each row.
     *
     * <p>Within each row, column keys iterate in the order that the enum constants are declared.
     */
    public <C0 extends Enum<C0>> TableBuilder<R0, C0> enumColumnKeys(Class<C0> columnKeyClass) {
      checkNotNull(columnKeyClass, "columnKeyClass");
      return new TableBuilder<R0, C0>() {
        @Override
        public <R extends R0, C extends C0, V> Table<R, C, V> build() {
          // C must actually be C0, since enums are effectively final
          // (their subclasses are inaccessible)
          @SuppressWarnings({"unchecked", "rawtypes"})
          Supplier<Map<C, V>> factory = (Supplier) new EnumMapSupplier<C0, V>(columnKeyClass);
          return new StandardTable<>(TableBuilderWithRowKeys.this.createMap(), factory);
        }
      };
    }
  }

  /**
   * A specialization of {@link TableBuilderWithRowKeys} for sorted row maps that produces {@link
   * RowSortedTableBuilder} instances. To create an instance, call {@link
   * TableBuilder#treeRowKeys()} or {@link TableBuilder#treeRowKeys(Comparator)}.
   *
   * @param <R0> An upper bound on the row key type of the generated table.
   * @since NEXT
   */
  public abstract static class RowSortedTableBuilderWithRowKeys<R0>
      extends TableBuilderWithRowKeys<R0> {
    RowSortedTableBuilderWithRowKeys() {}

    @Override
    abstract <R extends R0, C, V> SortedMap<R, Map<C, V>> createMap();

    @Override
    public final RowSortedTableBuilder<R0, Object> hashColumnKeys() {
      return hashColumnKeys(TableBuilderWithRowKeys.DEFAULT_EXPECTED_COLUMNS_PER_ROW);
    }

    @Override
    public final RowSortedTableBuilder<R0, Object> hashColumnKeys(int expectedColumnsPerRow) {
      checkNonnegative(expectedColumnsPerRow, "expectedColumnsPerRow");
      return new RowSortedTableBuilder<R0, Object>() {
        @Override
        public <R extends R0, C, V> RowSortedTable<R, C, V> build() {
          return new StandardRowSortedTable<>(
              RowSortedTableBuilderWithRowKeys.this.createMap(),
              new HashMapSupplier<C, V>(expectedColumnsPerRow));
        }
      };
    }

    @Override
    public final RowSortedTableBuilder<R0, Object> linkedHashColumnKeys() {
      return linkedHashColumnKeys(TableBuilderWithRowKeys.DEFAULT_EXPECTED_COLUMNS_PER_ROW);
    }

    @Override
    public final RowSortedTableBuilder<R0, Object> linkedHashColumnKeys(int expectedColumnsPerRow) {
      checkNonnegative(expectedColumnsPerRow, "expectedColumnsPerRow");
      return new RowSortedTableBuilder<R0, Object>() {
        @Override
        public <R extends R0, C, V> RowSortedTable<R, C, V> build() {
          return new StandardRowSortedTable<>(
              RowSortedTableBuilderWithRowKeys.this.createMap(),
              new LinkedHashMapSupplier<C, V>(expectedColumnsPerRow));
        }
      };
    }

    @SuppressWarnings("rawtypes") // https://github.com/google/guava/issues/989
    @Override
    public final RowSortedTableBuilder<R0, Comparable> treeColumnKeys() {
      return treeColumnKeys(Ordering.natural());
    }

    @Override
    public final <C0> RowSortedTableBuilder<R0, C0> treeColumnKeys(Comparator<C0> comparator) {
      checkNotNull(comparator, "comparator");
      return new RowSortedTableBuilder<R0, C0>() {
        @Override
        public <R extends R0, C extends C0, V> RowSortedTable<R, C, V> build() {
          return new StandardRowSortedTable<>(
              RowSortedTableBuilderWithRowKeys.this.createMap(),
              new TreeMapSupplier<C, V>(comparator));
        }
      };
    }

    @Override
    public final <C0 extends Enum<C0>> RowSortedTableBuilder<R0, C0> enumColumnKeys(
        Class<C0> columnKeyClass) {
      checkNotNull(columnKeyClass, "columnKeyClass");
      return new RowSortedTableBuilder<R0, C0>() {
        @Override
        public <R extends R0, C extends C0, V> RowSortedTable<R, C, V> build() {
          // C must actually be C0, since enums are effectively final
          // (their subclasses are inaccessible)
          @SuppressWarnings({"unchecked", "rawtypes"})
          Supplier<Map<C, V>> factory = (Supplier) new EnumMapSupplier<C0, V>(columnKeyClass);
          return new StandardRowSortedTable<>(
              RowSortedTableBuilderWithRowKeys.this.createMap(), factory);
        }
      };
    }
  }

  /**
   * A specialization of {@link TableBuilder} that generates {@link RowSortedTable} instances. To
   * create an instance, call a column-key method on a {@link RowSortedTableBuilderWithRowKeys},
   * such as {@code TableBuilder.treeRowKeys().hashColumnKeys()}.
   *
   * @param <R0> An upper bound on the row key type of the generated table.
   * @param <C0> An upper bound on the column key type of the generated table.
   * @since NEXT
   */
  public abstract static class RowSortedTableBuilder<R0, C0> extends TableBuilder<R0, C0> {
    RowSortedTableBuilder() {}

    @Override
    public abstract <R extends R0, C extends C0, V> RowSortedTable<R, C, V> build();

    @Override
    public <R extends R0, C extends C0, V> RowSortedTable<R, C, V> build(
        Table<? extends R, ? extends C, ? extends V> table) {
      return (RowSortedTable<R, C, V>) super.<R, C, V>build(table);
    }
  }

  private static final class HashMapSupplier<C, V> implements Supplier<Map<C, V>>, Serializable {
    private final int expectedColumnsPerRow;

    HashMapSupplier(int expectedColumnsPerRow) {
      this.expectedColumnsPerRow = checkNonnegative(expectedColumnsPerRow, "expectedColumnsPerRow");
    }

    @Override
    public Map<C, V> get() {
      return Platform.newHashMapWithExpectedSize(expectedColumnsPerRow);
    }

    @GwtIncompatible @J2ktIncompatible     private static final long serialVersionUID = 2594173862049182731L;
  }

  private static final class LinkedHashMapSupplier<C, V>
      implements Supplier<Map<C, V>>, Serializable {
    private final int expectedColumnsPerRow;

    LinkedHashMapSupplier(int expectedColumnsPerRow) {
      this.expectedColumnsPerRow = checkNonnegative(expectedColumnsPerRow, "expectedColumnsPerRow");
    }

    @Override
    public Map<C, V> get() {
      return Platform.newLinkedHashMapWithExpectedSize(expectedColumnsPerRow);
    }

    @GwtIncompatible @J2ktIncompatible     private static final long serialVersionUID = -6821495730281946512L;
  }

  private static final class TreeMapSupplier<C, V> implements Supplier<Map<C, V>>, Serializable {
    private final Comparator<? super C> comparator;

    TreeMapSupplier(Comparator<? super C> comparator) {
      this.comparator = checkNotNull(comparator);
    }

    @Override
    public Map<C, V> get() {
      return new TreeMap<>(comparator);
    }

    @GwtIncompatible @J2ktIncompatible     private static final long serialVersionUID = 8473625190482716354L;
  }

  private static final class EnumMapSupplier<C extends Enum<C>, V>
      implements Supplier<Map<C, V>>, Serializable {
    private final Class<C> clazz;

    EnumMapSupplier(Class<C> clazz) {
      this.clazz = checkNotNull(clazz);
    }

    @Override
    public Map<C, V> get() {
      return new EnumMap<>(clazz);
    }

    @GwtIncompatible @J2ktIncompatible     private static final long serialVersionUID = -7291048563928174629L;
  }
}
