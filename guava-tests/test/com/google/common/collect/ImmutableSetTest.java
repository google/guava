/*
 * Copyright (C) 2007 The Guava Authors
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

import static com.google.common.collect.ImmutableSet.toImmutableSet;
import static com.google.common.collect.Lists.newArrayList;
import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;
import static java.util.Collections.singleton;
import static java.util.Objects.requireNonNull;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.base.Equivalence;
import com.google.common.collect.ImmutableSet.Builder;
import com.google.common.collect.testing.ListTestSuiteBuilder;
import com.google.common.collect.testing.SetTestSuiteBuilder;
import com.google.common.collect.testing.TestStringSetGenerator;
import com.google.common.collect.testing.features.CollectionFeature;
import com.google.common.collect.testing.features.CollectionSize;
import com.google.common.collect.testing.google.SetGenerators.DegeneratedImmutableSetGenerator;
import com.google.common.collect.testing.google.SetGenerators.ImmutableSetAsListGenerator;
import com.google.common.collect.testing.google.SetGenerators.ImmutableSetCopyOfGenerator;
import com.google.common.collect.testing.google.SetGenerators.ImmutableSetSizedBuilderGenerator;
import com.google.common.collect.testing.google.SetGenerators.ImmutableSetTooBigBuilderGenerator;
import com.google.common.collect.testing.google.SetGenerators.ImmutableSetTooSmallBuilderGenerator;
import com.google.common.collect.testing.google.SetGenerators.ImmutableSetUnsizedBuilderGenerator;
import com.google.common.collect.testing.google.SetGenerators.ImmutableSetWithBadHashesGenerator;
import com.google.common.testing.CollectorTester;
import com.google.common.testing.EqualsTester;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.stream.Collector;
import junit.framework.Test;
import junit.framework.TestSuite;
import org.jspecify.annotations.Nullable;

/**
 * Unit test for {@link ImmutableSet}.
 *
 * @author Kevin Bourrillion
 * @author Jared Levy
 * @author Nick Kralevich
 */
@GwtCompatible
public class ImmutableSetTest extends AbstractImmutableSetTest {

  @J2ktIncompatible
  @GwtIncompatible // suite
  @AndroidIncompatible // test-suite builders
  public static Test suite() {
    TestSuite suite = new TestSuite();

    suite.addTest(
        SetTestSuiteBuilder.using(new ImmutableSetCopyOfGenerator())
            .named(ImmutableSetTest.class.getName())
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.KNOWN_ORDER,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    suite.addTest(
        SetTestSuiteBuilder.using(new ImmutableSetUnsizedBuilderGenerator())
            .named(ImmutableSetTest.class.getName() + ", with unsized builder")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.KNOWN_ORDER,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    suite.addTest(
        SetTestSuiteBuilder.using(
                new TestStringSetGenerator() {
                  @Override
                  protected Set<String> create(String[] elements) {
                    ImmutableSet.Builder<String> builder = ImmutableSet.builder();
                    builder.forceJdk();
                    builder.add(elements);
                    return builder.build();
                  }
                })
            .named(ImmutableSetTest.class.getName() + ", with JDK builder")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.KNOWN_ORDER,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    suite.addTest(
        SetTestSuiteBuilder.using(new ImmutableSetSizedBuilderGenerator())
            .named(ImmutableSetTest.class.getName() + ", with exactly sized builder")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.KNOWN_ORDER,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    suite.addTest(
        SetTestSuiteBuilder.using(new ImmutableSetTooBigBuilderGenerator())
            .named(ImmutableSetTest.class.getName() + ", with oversized builder")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.KNOWN_ORDER,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    suite.addTest(
        SetTestSuiteBuilder.using(new ImmutableSetTooSmallBuilderGenerator())
            .named(ImmutableSetTest.class.getName() + ", with undersized builder")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.KNOWN_ORDER,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    suite.addTest(
        SetTestSuiteBuilder.using(new ImmutableSetWithBadHashesGenerator())
            .named(ImmutableSetTest.class.getName() + ", with bad hashes")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.KNOWN_ORDER,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    suite.addTest(
        SetTestSuiteBuilder.using(new DegeneratedImmutableSetGenerator())
            .named(ImmutableSetTest.class.getName() + ", degenerate")
            .withFeatures(
                CollectionSize.ONE,
                CollectionFeature.KNOWN_ORDER,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    suite.addTest(
        ListTestSuiteBuilder.using(new ImmutableSetAsListGenerator())
            .named("ImmutableSet.asList")
            .withFeatures(
                CollectionSize.ANY,
                CollectionFeature.REJECTS_DUPLICATES_AT_CREATION,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.ALLOWS_NULL_QUERIES)
            .createTestSuite());

    suite.addTestSuite(ImmutableSetTest.class);

    return suite;
  }

  @Override
  <E extends Comparable<? super E>> Set<E> of() {
    return ImmutableSet.of();
  }

  @Override
  <E extends Comparable<? super E>> Set<E> of(E e) {
    return ImmutableSet.of(e);
  }

  @Override
  <E extends Comparable<? super E>> Set<E> of(E e1, E e2) {
    return ImmutableSet.of(e1, e2);
  }

  @Override
  <E extends Comparable<? super E>> Set<E> of(E e1, E e2, E e3) {
    return ImmutableSet.of(e1, e2, e3);
  }

  @Override
  <E extends Comparable<? super E>> Set<E> of(E e1, E e2, E e3, E e4) {
    return ImmutableSet.of(e1, e2, e3, e4);
  }

  @Override
  <E extends Comparable<? super E>> Set<E> of(E e1, E e2, E e3, E e4, E e5) {
    return ImmutableSet.of(e1, e2, e3, e4, e5);
  }

  @Override
  <E extends Comparable<? super E>> Set<E> of(E e1, E e2, E e3, E e4, E e5, E e6, E... rest) {
    return ImmutableSet.of(e1, e2, e3, e4, e5, e6, rest);
  }

  @Override
  <E extends Comparable<? super E>> Set<E> copyOf(E[] elements) {
    return ImmutableSet.copyOf(elements);
  }

  @Override
  <E extends Comparable<? super E>> Set<E> copyOf(Collection<? extends E> elements) {
    return ImmutableSet.copyOf(elements);
  }

  @Override
  <E extends Comparable<? super E>> Set<E> copyOf(Iterable<? extends E> elements) {
    return ImmutableSet.copyOf(elements);
  }

  @Override
  <E extends Comparable<? super E>> Set<E> copyOf(Iterator<? extends E> elements) {
    return ImmutableSet.copyOf(elements);
  }

  public void testCreation_allDuplicates() {
    ImmutableSet<String> set = ImmutableSet.copyOf(newArrayList("a", "a"));
    assertThat(set).isInstanceOf(SingletonImmutableSet.class);
    assertEquals(newArrayList("a"), new ArrayList<>(set));
  }

  public void testCreation_oneDuplicate() {
    // now we'll get the varargs overload
    @SuppressWarnings("DistinctVarargsChecker") // deliberately testing deduplication
    ImmutableSet<String> set =
        ImmutableSet.of("a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k", "l", "m", "a");
    assertEquals(
        newArrayList("a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k", "l", "m"),
        new ArrayList<>(set));
  }

  public void testCreation_manyDuplicates() {
    // now we'll get the varargs overload
    @SuppressWarnings("DistinctVarargsChecker") // deliberately testing deduplication
    ImmutableSet<String> set =
        ImmutableSet.of("a", "b", "c", "c", "c", "c", "b", "b", "a", "a", "c", "c", "c", "a");
    assertThat(set).containsExactly("a", "b", "c").inOrder();
  }

  @SuppressWarnings("UndefinedEquals") // intentional test of handling of arrays as elements
  public void testCreation_arrayOfArray() {
    String[] array = {"a"};
    ImmutableSet<String[]> set = ImmutableSet.of(array);
    assertEquals(singleton(array), set);
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testResizeTable() {
    // Up to 8 distinct elements stay inline with table == null.
    verifyTableLength(100, 2, -1);
    verifyTableLength(100, 8, -1);
    // 9..16 distinct elements -> byte[32] (<= 50% load factor).
    verifyTableLength(100, 9, 32);
    verifyTableLength(100, 14, 32);
    verifyTableLength(100, 15, 32);
    // 17..32 -> byte[64]; 33..64 -> byte[128].
    verifyTableLength(100, 28, 64);
    verifyTableLength(100, 33, 128);
    verifyTableLength(17, 17, 64);
    verifyTableLength(17, 16, 32);
    verifyTableLength(17, 15, 32);
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  private static void verifyTableLength(int inputSize, int setSize, int expectedTableLength) {
    ImmutableSet.Builder<Integer> builder = ImmutableSet.builder();
    for (int i = 0; i < inputSize; i++) {
      builder.add(i % setSize);
    }
    ImmutableSet<Integer> set = builder.build();
    assertThat(set).isInstanceOf(RegularImmutableSet.class);
    Object table = ((RegularImmutableSet<Integer>) set).table;
    if (expectedTableLength < 0) {
      assertWithMessage("Input size %s and set size %s", inputSize, setSize).that(table).isNull();
    } else {
      assertWithMessage("Input size %s and set size %s", inputSize, setSize)
          .that(table)
          .isInstanceOf(byte[].class);
      assertWithMessage("Input size %s and set size %s", inputSize, setSize)
          .that(((byte[]) requireNonNull(table)).length)
          .isEqualTo(expectedTableLength);
    }
  }

  public void testEmptyContainsDoesNotInvokeHashCode() {
    Object badHash =
        new Object() {
          @Override
          public int hashCode() {
            throw new AssertionError("hashCode() should not be called on empty set");
          }
        };
    assertThat(ImmutableSet.of().contains(badHash)).isFalse();
  }

  @GwtIncompatible // RegularImmutableSet / SwarTables internals not in emulation
  private static Object[] probesByH2() {
    @Nullable Object[] probes = new @Nullable Object[128];
    int remaining = 128;
    for (int candidate = 0; remaining > 0; candidate++) {
      Integer key = candidate;
      int tagIndex = SwarTables.h2(Hashing.smearedHash(key)) - 0x80;
      if (probes[tagIndex] == null) {
        probes[tagIndex] = key;
        remaining--;
      }
    }
    Object[] result = new Object[128];
    for (int i = 0; i < 128; i++) {
      result[i] = requireNonNull(probes[i]);
    }
    return result;
  }

  @GwtIncompatible // RegularImmutableSet / SwarTables internals not in emulation
  public void testInlineContains_emptyLaneNeverMatches() {
    Object nonMatching = new Object();
    Object emptyLaneTrap =
        new Object() {
          @Override
          public boolean equals(@Nullable Object other) {
            throw new AssertionError("empty lane falsely matched in SWAR contains()");
          }

          @Override
          public int hashCode() {
            return 0;
          }
        };
    Object[] probesByH2 = probesByH2();
    int[] boundaryH2s = {0x80, 0x81, 0xA5, 0xFE, 0xFF};
    Object[] elements = new Object[8];
    // Lane 0 has no preceding lane; occupy lane 1 with a non-matching tag so inlineTags != 0L.
    for (int i = 0; i < 8; i++) {
      elements[i] = emptyLaneTrap;
    }
    elements[1] = nonMatching;
    for (int h2 : boundaryH2s) {
      Object probe = probesByH2[h2 - 0x80];
      long otherTag = (h2 == 0x80) ? 0x81L : 0x80L;
      RegularImmutableSet<Object> emptyLane0Set =
          new RegularImmutableSet<>(elements, /* hashCode= */ 0, otherTag << 8);
      assertWithMessage("empty lane 0 matched with h2=%s", h2)
          .that(emptyLane0Set.contains(probe))
          .isFalse();
    }

    for (int lane = 1; lane < 8; lane++) {
      for (int i = 0; i < 8; i++) {
        elements[i] = emptyLaneTrap;
      }
      elements[lane - 1] = nonMatching;
      for (int h2 : boundaryH2s) {
        Object probe = probesByH2[h2 - 0x80];
        // Include prevByte == h2 (adjacent match causing a SWAR subtraction borrow into lane).
        int[] prevBytes = {h2, h2 ^ 1, 0x80, 0xFF};
        for (int prevByte : prevBytes) {
          long inlineTags = ((long) prevByte) << ((lane - 1) << 3);
          RegularImmutableSet<Object> emptyLaneSet =
              new RegularImmutableSet<>(elements, /* hashCode= */ 0, inlineTags);
          assertWithMessage("empty lane %s matched with prevByte=%s, h2=%s", lane, prevByte, h2)
              .that(emptyLaneSet.contains(probe))
              .isFalse();
        }
      }
    }
  }

  @GwtIncompatible // RegularImmutableSet / SwarTables internals not in emulation
  public void testInlineContains_occupiedLaneAlwaysMatches() {
    Object nonMatching = new Object();
    Object[] probesByH2 = probesByH2();
    int[] boundaryH2s = {0x80, 0x81, 0xA5, 0xFE, 0xFF};
    Object[] elements = new Object[8];
    for (int i = 0; i < 8; i++) {
      elements[i] = nonMatching;
    }
    for (int h2 : boundaryH2s) {
      Object probe = probesByH2[h2 - 0x80];
      elements[0] = probe;
      RegularImmutableSet<Object> lane0Set =
          new RegularImmutableSet<>(elements, /* hashCode= */ 0, (long) h2);
      assertWithMessage("occupied match failed at lane 0, h2=%s", h2)
          .that(lane0Set.contains(probe))
          .isTrue();
    }
    for (int lane = 1; lane < 8; lane++) {
      for (int i = 0; i < 8; i++) {
        elements[i] = nonMatching;
      }
      for (int h2 : boundaryH2s) {
        Object probe = probesByH2[h2 - 0x80];
        elements[lane] = probe;
        int[] prevBytes = {0, h2, h2 ^ 1, 0x80, 0xFF};
        for (int prevByte : prevBytes) {
          long inlineTags = ((long) prevByte) << ((lane - 1) << 3);
          long matchInlineTags = inlineTags | (((long) h2) << (lane << 3));
          RegularImmutableSet<Object> occupiedLaneSet =
              new RegularImmutableSet<>(elements, /* hashCode= */ 0, matchInlineTags);
          assertWithMessage(
                  "occupied match failed at lane %s, prevByte=%s, h2=%s", lane, prevByte, h2)
              .that(occupiedLaneSet.contains(probe))
              .isTrue();
        }
      }
    }
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testInlineContains_tagMismatchSkipsEquals() {
    Object[] probesByH2 = probesByH2();
    boolean[] trap = {false};
    ImmutableSet.Builder<Object> builder = ImmutableSet.builder();
    for (int i = 0; i < 8; i++) {
      int elementHash = probesByH2[i].hashCode();
      builder.add(
          new Object() {
            @Override
            public int hashCode() {
              return elementHash;
            }

            @Override
            public boolean equals(@Nullable Object other) {
              if (trap[0]) {
                throw new AssertionError("equals() should be skipped when h2 tag mismatches");
              }
              return this == other;
            }
          });
    }
    ImmutableSet<Object> set = builder.build();
    assertThat(((RegularImmutableSet<Object>) set).table).isNull();
    CraftedHash absentTarget = new CraftedHash(probesByH2[8].hashCode());
    trap[0] = true;
    assertThat(set.contains(absentTarget)).isFalse();
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testInlineContains_hitSkipsEqualsOnMismatchedLanes() {
    Object[] probesByH2 = probesByH2();
    boolean[] trap = {false};
    ImmutableSet.Builder<Object> builder = ImmutableSet.builder();
    for (int i = 0; i < 7; i++) {
      int elementHash = probesByH2[i].hashCode();
      builder.add(
          new Object() {
            @Override
            public int hashCode() {
              return elementHash;
            }

            @Override
            public boolean equals(@Nullable Object other) {
              if (trap[0]) {
                throw new AssertionError("equals() should be skipped on mismatched inline lanes");
              }
              return this == other;
            }
          });
    }
    CraftedHash lane7Target = new CraftedHash(probesByH2[7].hashCode());
    builder.add(lane7Target);
    ImmutableSet<Object> set = builder.build();
    assertThat(((RegularImmutableSet<Object>) set).table).isNull();
    trap[0] = true;
    assertThat(set.contains(lane7Target)).isTrue();
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  private static ImmutableSet<Integer> buildUnsizedIntSet(int n) {
    ImmutableSet.Builder<Integer> builder = ImmutableSet.builder();
    for (int i = 0; i < n; i++) {
      builder.add(i);
    }
    return builder.build();
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  private static ImmutableSet<Integer> buildExactIntSet(int n) {
    ImmutableSet.Builder<Integer> builder = ImmutableSet.builderWithExpectedSize(n);
    for (int i = 0; i < n; i++) {
      builder.add(i);
    }
    return builder.build();
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  private static void assertIntSetContents(
      ImmutableSet<Integer> unsized, ImmutableSet<Integer> exact, int n) {
    assertThat(unsized).hasSize(n);
    assertThat(unsized).isEqualTo(exact);
    assertThat(unsized.asList()).isEqualTo(exact.asList());
    assertThat(unsized.contains(0)).isEqualTo(n > 0);
    if (n > 0) {
      assertThat(unsized).contains(n - 1);
    }
    assertThat(unsized).doesNotContain(n);
    assertThat(unsized).doesNotContain(-1);
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testTierBoundaries_empty() {
    ImmutableSet<Integer> emptyUnsized = buildUnsizedIntSet(0);
    ImmutableSet<Integer> emptyExact = buildExactIntSet(0);
    assertIntSetContents(emptyUnsized, emptyExact, 0);
    assertThat(emptyUnsized).isInstanceOf(RegularImmutableSet.class);
    assertThat(emptyExact).isInstanceOf(RegularImmutableSet.class);
    assertThat(((RegularImmutableSet<Integer>) emptyUnsized).table).isNull();
    assertThat(((RegularImmutableSet<Integer>) emptyExact).table).isNull();
  }

  @GwtIncompatible // SingletonImmutableSet not in emulation
  public void testTierBoundaries_singleton() {
    ImmutableSet<Integer> singleUnsized = buildUnsizedIntSet(1);
    ImmutableSet<Integer> singleExact = buildExactIntSet(1);
    assertIntSetContents(singleUnsized, singleExact, 1);
    assertThat(singleUnsized).isInstanceOf(SingletonImmutableSet.class);
    assertThat(singleExact).isInstanceOf(SingletonImmutableSet.class);
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testTierBoundaries_inlineMode() {
    for (int n : new int[] {2, 7, 8}) {
      ImmutableSet<Integer> s1 = buildUnsizedIntSet(n);
      ImmutableSet<Integer> s2 = buildExactIntSet(n);
      assertIntSetContents(s1, s2, n);
      assertWithMessage("n=%s", n).that(s1).isInstanceOf(RegularImmutableSet.class);
      assertWithMessage("n=%s", n).that(s2).isInstanceOf(RegularImmutableSet.class);
      assertWithMessage("n=%s", n).that(((RegularImmutableSet<Integer>) s1).table).isNull();
      assertWithMessage("n=%s", n).that(((RegularImmutableSet<Integer>) s2).table).isNull();
    }
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testTierBoundaries_tier1ByteTable() {
    int[] sizes = {9, 16, 17, 32, 33, 128, 129, 255};
    int[] expectedLengths = {32, 32, 64, 64, 128, 256, 512, 512};
    for (int k = 0; k < sizes.length; k++) {
      int n = sizes[k];
      ImmutableSet<Integer> s1 = buildUnsizedIntSet(n);
      ImmutableSet<Integer> s2 = buildExactIntSet(n);
      assertIntSetContents(s1, s2, n);
      Object t1 = ((RegularImmutableSet<Integer>) s1).table;
      Object t2 = ((RegularImmutableSet<Integer>) s2).table;
      assertWithMessage("n=%s", n).that(t1).isInstanceOf(byte[].class);
      assertWithMessage("n=%s", n).that(t2).isInstanceOf(byte[].class);
      assertWithMessage("n=%s", n)
          .that(((byte[]) requireNonNull(t1)).length)
          .isEqualTo(expectedLengths[k]);
      assertWithMessage("n=%s", n)
          .that(((byte[]) requireNonNull(t2)).length)
          .isEqualTo(expectedLengths[k]);
    }
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testTierBoundaries_tier2Swar16Table() {
    int[] sizes = {256, 257, 409, 410, 65_535, 65_536};
    int[] expectedLengths = {141, 141, 225, 225, 35_748, 35_748};
    for (int k = 0; k < sizes.length; k++) {
      int n = sizes[k];
      ImmutableSet<Integer> s1 = buildUnsizedIntSet(n);
      ImmutableSet<Integer> s2 = buildExactIntSet(n);
      assertIntSetContents(s1, s2, n);
      Object t1 = ((RegularImmutableSet<Integer>) s1).table;
      Object t2 = ((RegularImmutableSet<Integer>) s2).table;
      assertWithMessage("n=%s", n).that(t1).isInstanceOf(long[].class);
      assertWithMessage("n=%s", n).that(t2).isInstanceOf(long[].class);
      int unsizedLen = ((long[]) requireNonNull(t1)).length;
      assertWithMessage("n=%s", n).that(unsizedLen % SwarTables.STRIDE_16).isEqualTo(0);
      assertWithMessage("n=%s", n).that(unsizedLen).isAtLeast(expectedLengths[k]);
      assertWithMessage("n=%s", n).that(unsizedLen).isAtMost((expectedLengths[k] * 4) / 3);
      assertWithMessage("n=%s", n)
          .that(((long[]) requireNonNull(t2)).length)
          .isEqualTo(expectedLengths[k]);
    }
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testTierBoundaries_tier3Swar24Table() {
    int n = 65_537;
    int expectedLength = 43_692; // 10_923 groups * STRIDE_24 (<= 6/8 load)
    ImmutableSet<Integer> s1 = buildUnsizedIntSet(n);
    ImmutableSet<Integer> s2 = buildExactIntSet(n);
    assertIntSetContents(s1, s2, n);
    Object t1 = ((RegularImmutableSet<Integer>) s1).table;
    Object t2 = ((RegularImmutableSet<Integer>) s2).table;
    assertThat(t1).isInstanceOf(long[].class);
    assertThat(t2).isInstanceOf(long[].class);
    int unsizedLen = ((long[]) requireNonNull(t1)).length;
    assertThat(unsizedLen % SwarTables.STRIDE_24).isEqualTo(0);
    assertThat(unsizedLen).isAtLeast(expectedLength);
    assertThat(unsizedLen).isAtMost((expectedLength * 4) / 3);
    assertThat(((long[]) requireNonNull(t2)).length).isEqualTo(expectedLength);
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testTier3DeduplicatesIndexAtOrAbove65536() {
    int fillerCount = 65_536;
    int totalSize = fillerCount + 8;
    int numGroups = SwarTables.chooseNumGroups(totalSize);
    ImmutableSet.Builder<Integer> builder = ImmutableSet.builderWithExpectedSize(totalSize);

    // Fill indices 0..65_535 while keeping group 0 empty so the next 8 group-0 keys
    // deterministically populate all 8 lanes in Tier 3's split-plane 24-bit layout (high byte in
    // word 1, low 16-bit word in words 2..3).
    int candidate = 0;
    int added = 0;
    while (added < fillerCount) {
      int key = candidate++;
      if (SwarTables.fastRange(Hashing.smear(key), numGroups) >= 1024) {
        builder.add(key);
        added++;
      }
    }

    int[] groupZeroKeys = new int[8];
    int found = 0;
    while (found < 8) {
      int key = candidate++;
      if (SwarTables.fastRange(Hashing.smear(key), numGroups) == 0) {
        groupZeroKeys[found++] = key;
        builder.add(key);
      }
    }
    int missingGroupZeroKey;
    while (true) {
      int key = candidate++;
      if (SwarTables.fastRange(Hashing.smear(key), numGroups) == 0) {
        missingGroupZeroKey = key;
        break;
      }
    }

    // Re-adding all 8 keys exercises SwarTables.read24BitIndex across all 8 Tier-3 lanes.
    for (int key : groupZeroKeys) {
      builder.add(key);
    }

    ImmutableSet<Integer> set = builder.build();
    assertThat(set).hasSize(totalSize);
    for (int key : groupZeroKeys) {
      assertThat(set).contains(key);
    }
    assertThat(set).doesNotContain(missingGroupZeroKey);
    long[] table = (long[]) ((RegularImmutableSet<Integer>) set).table;
    assertThat(table).isNotNull();
    assertThat(requireNonNull(table).length).isEqualTo(numGroups * SwarTables.STRIDE_24);
    assertThat(SwarTables.hasEmptyLane(requireNonNull(table)[0])).isFalse();
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testShrinkingFromTier2ToTier1() {
    ImmutableSet.Builder<Integer> oversizedToTier1 = ImmutableSet.builderWithExpectedSize(300);
    for (int i = 0; i < 255; i++) {
      oversizedToTier1.add(i);
    }
    ImmutableSet<Integer> shrunkTier1 = oversizedToTier1.build();
    assertThat(shrunkTier1).hasSize(255);
    byte[] table = (byte[]) ((RegularImmutableSet<Integer>) shrunkTier1).table;
    assertThat(table).isNotNull();
    assertThat(requireNonNull(table).length).isEqualTo(512);
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testShrinkingFromLargeBuilderToSmallTier1() {
    // Oversized builder with 15 elements shrinks to byte[32].
    ImmutableSet.Builder<Integer> oversizedToSmall = ImmutableSet.builderWithExpectedSize(500);
    for (int i = 0; i < 15; i++) {
      oversizedToSmall.add(i);
    }
    ImmutableSet<Integer> shrunkSmall = oversizedToSmall.build();
    assertThat(shrunkSmall).hasSize(15);
    byte[] table = (byte[]) ((RegularImmutableSet<Integer>) shrunkSmall).table;
    assertThat(table).isNotNull();
    assertThat(requireNonNull(table).length).isEqualTo(32);
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testShrinkingOversizedBuilderToInline() {
    // Oversized builder with <= 8 elements never allocates a table.
    ImmutableSet.Builder<Integer> oversizedToInline = ImmutableSet.builderWithExpectedSize(500);
    for (int i = 0; i < 8; i++) {
      oversizedToInline.add(i);
    }
    ImmutableSet<Integer> inlineSet = oversizedToInline.build();
    assertThat(inlineSet).hasSize(8);
    assertThat(((RegularImmutableSet<Integer>) inlineSet).table).isNull();
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testShrinkingFromTier3ToTier2Stride() {
    ImmutableSet.Builder<Integer> builder = ImmutableSet.builderWithExpectedSize(66_000);
    for (int i = 0; i < 65_536; i++) {
      builder.add(i);
    }
    ImmutableSet<Integer> shrunk = builder.build();
    assertThat(shrunk).hasSize(65_536);
    assertThat(shrunk).isInstanceOf(RegularImmutableSet.class);
    long[] table = (long[]) ((RegularImmutableSet<Integer>) shrunk).table;
    assertThat(table).isNotNull();
    assertThat(requireNonNull(table).length).isEqualTo(35_748);
    assertThat(shrunk).contains(0);
    assertThat(shrunk).contains(65_535);
    assertThat(shrunk).doesNotContain(65_536);
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testShrinkingFromTier2ToTier1AndRepromoting() {
    ImmutableSet.Builder<Integer> builder = ImmutableSet.builderWithExpectedSize(300);
    for (int i = 0; i < 255; i++) {
      builder.add(i);
    }
    ImmutableSet<Integer> s255 = builder.build();
    assertThat(s255).hasSize(255);
    byte[] tier1Table = (byte[]) ((RegularImmutableSet<Integer>) s255).table;
    assertThat(tier1Table).isNotNull();
    assertThat(requireNonNull(tier1Table).length).isEqualTo(512);

    ImmutableSet<Integer> s256 = builder.add(255).build();
    assertThat(s256).hasSize(256);
    assertThat(((RegularImmutableSet<Integer>) s256).table).isInstanceOf(long[].class);
    assertThat(s255).doesNotContain(255);
    assertThat(s256).contains(255);
  }

  public void testBuilderReuseAcrossInlinePromoteAndTierBoundary() {
    ImmutableSet.Builder<Integer> builder = ImmutableSet.builderWithExpectedSize(300);
    ImmutableSet<Integer> s0 = builder.build();
    builder.add(0);
    ImmutableSet<Integer> s1 = builder.build();
    builder.add(1);
    ImmutableSet<Integer> s2 = builder.build();
    for (int i = 2; i < 8; i++) {
      builder.add(i);
    }
    ImmutableSet<Integer> s8 = builder.build();
    builder.add(8);
    ImmutableSet<Integer> s9 = builder.build();
    for (int i = 9; i < 255; i++) {
      builder.add(i);
    }
    // s9 already shrank from Tier 2 (cap 300) to Tier 1 byte[32]; adding 9..254 grows within Tier 1
    // to byte[512], and adding 255 promotes back to Tier 2.
    ImmutableSet<Integer> s255 = builder.build();
    ImmutableSet<Integer> s256 = builder.add(255).build();

    assertThat(s0).isEmpty();
    assertThat(s1).hasSize(1);
    assertThat(s2).hasSize(2);
    assertThat(s8).hasSize(8);
    assertThat(s9).hasSize(9);
    assertThat(s255).hasSize(255);
    assertThat(s256).hasSize(256);
    assertThat(s8).doesNotContain(8);
    assertThat(s255).doesNotContain(255);
    assertThat(s256).contains(255);
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testContains_byteTableWrapsAroundEnd() {
    int tableSize = 32;
    int mask = tableSize - 1;
    ImmutableSet.Builder<CraftedHash> builder = ImmutableSet.builderWithExpectedSize(9);
    int candidate = 0;
    CraftedHash[] lastSlotKeys = new CraftedHash[3];
    for (int k = 0; k < 3; k++) {
      while (true) {
        int h = candidate++;
        if ((Hashing.smear(h) & mask) == mask) {
          lastSlotKeys[k] = new CraftedHash(h);
          break;
        }
      }
    }
    builder.add(lastSlotKeys[0]).add(lastSlotKeys[1]);
    int fillers = 0;
    while (fillers < 7) {
      int h = candidate++;
      int slot = Hashing.smear(h) & mask;
      if (slot >= 10 && slot < 25) {
        builder.add(new CraftedHash(h));
        fillers++;
      }
    }
    ImmutableSet<CraftedHash> set = builder.build();
    assertThat(((RegularImmutableSet<CraftedHash>) set).table).isInstanceOf(byte[].class);
    assertThat(set).contains(lastSlotKeys[0]);
    assertThat(set).contains(lastSlotKeys[1]);
    assertThat(set).doesNotContain(lastSlotKeys[2]);
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testContains_byteTableCollisionWithNegativeSignedSlotByte() {
    // 130 elements use byte[512]; element index 129 encodes to stored slot byte (byte) 130 == -126.
    // Place element 0 at slot 0, 128 fillers outside slots 0..2, and element 129 at slot 0 so it
    // lands in slot 1 and must be decoded unsigned inside containsSlow().
    int mask = 511;
    ImmutableSet.Builder<CraftedHash> builder = ImmutableSet.builderWithExpectedSize(130);
    int candidate = 0;
    CraftedHash[] slot0Keys = new CraftedHash[3];
    for (int k = 0; k < 3; k++) {
      while (true) {
        int h = candidate++;
        if ((Hashing.smear(h) & mask) == 0) {
          slot0Keys[k] = new CraftedHash(h);
          break;
        }
      }
    }
    builder.add(slot0Keys[0]);
    int fillers = 0;
    while (fillers < 128) {
      int h = candidate++;
      int slot = Hashing.smear(h) & mask;
      if (slot >= 10 && slot < 400) {
        builder.add(new CraftedHash(h));
        fillers++;
      }
    }
    builder.add(slot0Keys[1]);
    ImmutableSet<CraftedHash> set = builder.build();
    byte[] table = (byte[]) requireNonNull(((RegularImmutableSet<CraftedHash>) set).table);
    assertThat(table[1]).isLessThan((byte) 0);
    assertThat(set).contains(slot0Keys[1]);
    assertThat(set).doesNotContain(slot0Keys[2]);
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testContains_swarTableWrapsAroundEnd() {
    int numGroups = SwarTables.chooseNumGroups(257);
    int lastGroup = numGroups - 1;
    ImmutableSet.Builder<CraftedHash> builder = ImmutableSet.builderWithExpectedSize(257);
    int candidate = 0;
    CraftedHash[] lastGroupKeys = new CraftedHash[10];
    for (int k = 0; k < 10; k++) {
      while (true) {
        int h = candidate++;
        if (SwarTables.fastRange(Hashing.smear(h), numGroups) == lastGroup) {
          lastGroupKeys[k] = new CraftedHash(h);
          break;
        }
      }
    }
    for (int k = 0; k < 9; k++) {
      builder.add(lastGroupKeys[k]);
    }
    int fillers = 0;
    int[] groupCounts = new int[numGroups];
    while (fillers < 248) {
      int h = candidate++;
      int g = SwarTables.fastRange(Hashing.smear(h), numGroups);
      if (g > 0 && g < lastGroup && groupCounts[g] < 6) {
        groupCounts[g]++;
        builder.add(new CraftedHash(h));
        fillers++;
      }
    }
    ImmutableSet<CraftedHash> set = builder.build();
    assertThat(((RegularImmutableSet<CraftedHash>) set).table).isInstanceOf(long[].class);
    assertThat(set).contains(lastGroupKeys[8]);
    assertThat(set).doesNotContain(lastGroupKeys[9]);
  }

  @J2ktIncompatible // null arguments in @NullMarked code
  @SuppressWarnings("nullness")
  public void testForEach_emptyNullActionThrows() {
    assertThrows(NullPointerException.class, () -> ImmutableSet.of().forEach(null));
  }

  @J2ktIncompatible // null arguments in @NullMarked code
  @SuppressWarnings("nullness")
  public void testForEach_inlineNullActionThrows() {
    assertThrows(NullPointerException.class, () -> ImmutableSet.of("a", "b").forEach(null));
  }

  @J2ktIncompatible // null arguments in @NullMarked code
  @SuppressWarnings("nullness")
  public void testForEach_tableBackedNullActionThrows() {
    ImmutableSet<Integer> tier1 = ImmutableSet.of(0, 1, 2, 3, 4, 5, 6, 7, 8, 9);
    assertThrows(NullPointerException.class, () -> tier1.forEach(null));
  }

  public void testHashCode_emptySet() {
    assertThat(ImmutableSet.of().hashCode()).isEqualTo(0);
  }

  public void testHashCode_inlineModeMatchesElementSum() {
    ImmutableSet<Integer> set = ImmutableSet.of(Integer.MAX_VALUE, 10, -5, Integer.MIN_VALUE, 42);
    int expected = Integer.MAX_VALUE + 10 - 5 + Integer.MIN_VALUE + 42;
    assertThat(set.hashCode()).isEqualTo(expected);
  }

  @GwtIncompatible // ImmutableSet.isHashCodeFast not in GWT emulation
  public void testIsHashCodeFast_trueForRegularImmutableSet() {
    assertThat(ImmutableSet.of().isHashCodeFast()).isTrue();
    assertThat(ImmutableSet.of(0, 1, 2, 3, 4, 5, 6, 7).isHashCodeFast()).isTrue();
    assertThat(ImmutableSet.of(0, 1, 2, 3, 4, 5, 6, 7, 8).isHashCodeFast()).isTrue();
  }

  @GwtIncompatible // RegularImmutableSet caches hashCode on JVM/Android
  public void testHashCode_inlineCachesHashCode() {
    int[] hashCalls = {0};
    ImmutableSet.Builder<Object> builder = ImmutableSet.builderWithExpectedSize(4);
    for (int i = 0; i < 4; i++) {
      int code = i + 100;
      builder.add(
          new Object() {
            @Override
            public boolean equals(@Nullable Object other) {
              return this == other;
            }

            @Override
            public int hashCode() {
              hashCalls[0]++;
              return code;
            }
          });
    }
    ImmutableSet<Object> set = builder.build();
    int callsDuringBuild = hashCalls[0];
    int expected = 100 + 101 + 102 + 103;
    int firstHash = set.hashCode();
    int secondHash = set.hashCode();
    assertThat(firstHash).isEqualTo(expected);
    assertThat(secondHash).isEqualTo(expected);
    assertThat(hashCalls[0]).isEqualTo(callsDuringBuild);
  }

  public void testHashCode_tableBackedZeroHashCodeDoesNotBreakContains() {
    ImmutableSet<Integer> zeroHashSet = ImmutableSet.of(0, 1, -1, 2, -2, 3, -3, 4, -4);
    assertThat(zeroHashSet).hasSize(9);
    assertThat(zeroHashSet.hashCode()).isEqualTo(0);
    for (int v : new int[] {0, 1, -1, 2, -2, 3, -3, 4, -4}) {
      assertThat(zeroHashSet).contains(v);
    }
    assertThat(zeroHashSet).doesNotContain(5);
  }

  public void testHashCode_tableBackedPreservesNegativeAndBoundaryHashCodes() {
    int[] targetHashes = {-1, -42, Integer.MIN_VALUE, Integer.MAX_VALUE};
    for (int targetHash : targetHashes) {
      // Distinct pairs +-10..+-40 sum to 0, so adding targetHash yields a 9-element table-backed
      // set with exact hashCode == targetHash.
      ImmutableSet<Integer> set = ImmutableSet.of(10, -10, 20, -20, 30, -30, 40, -40, targetHash);
      assertWithMessage("targetHash=%s", targetHash).that(set).hasSize(9);
      assertWithMessage("targetHash=%s", targetHash).that(set.hashCode()).isEqualTo(targetHash);
      assertWithMessage("targetHash=%s", targetHash).that(set).contains(targetHash);
      assertWithMessage("targetHash=%s", targetHash).that(set).doesNotContain(99);
    }
  }

  @GwtIncompatible // RegularImmutableSet caches hashCode on JVM/Android
  public void testHashCode_tableBackedCachesHashCode() {
    int[] hashCalls = {0};
    ImmutableSet.Builder<Object> builder = ImmutableSet.builderWithExpectedSize(9);
    for (int i = 0; i < 9; i++) {
      int code = i + 100;
      builder.add(
          new Object() {
            @Override
            public boolean equals(@Nullable Object other) {
              return this == other;
            }

            @Override
            public int hashCode() {
              hashCalls[0]++;
              return code;
            }
          });
    }
    ImmutableSet<Object> set = builder.build();
    int callsDuringBuild = hashCalls[0];
    int expected = 100 + 101 + 102 + 103 + 104 + 105 + 106 + 107 + 108;
    int firstHash = set.hashCode();
    int secondHash = set.hashCode();
    assertThat(firstHash).isEqualTo(expected);
    assertThat(secondHash).isEqualTo(expected);
    assertThat(hashCalls[0]).isEqualTo(callsDuringBuild);
  }

  public void testEquals_inlineSetsWithDifferentElements() {
    ImmutableSet<String> first = ImmutableSet.of("a", "b", "c");
    ImmutableSet<String> second = ImmutableSet.of("a", "b", "d");
    assertThat(first).isNotEqualTo(second);
    assertThat(first).isEqualTo(ImmutableSet.of("c", "a", "b"));
  }

  private static final class CollidingKey {
    final int id;

    CollidingKey(int id) {
      this.id = id;
    }

    @Override
    public int hashCode() {
      return 42;
    }

    @Override
    public boolean equals(@Nullable Object other) {
      return other instanceof CollidingKey && ((CollidingKey) other).id == id;
    }
  }

  private static final class CraftedHash {
    final int hash;

    CraftedHash(int hash) {
      this.hash = hash;
    }

    @Override
    public boolean equals(@Nullable Object other) {
      return this == other;
    }

    @Override
    public int hashCode() {
      return hash;
    }
  }

  @J2ktIncompatible
  @GwtIncompatible // tests post-build SWAR flooding detector directly via package internals
  public void testPostBuildSwarFloodingDetectionForTriangularChains() {
    // Tier 2 (expectedSize = 300 -> 55 groups, maxProbes = 24 -> 192 chain elements + 70
    // fillers = 262 >= 256): place 8 elements into each of `maxProbes` consecutive wrap-around
    // groups in reverse order so every insert lands in step == 0, caught only by
    // SwarTables.hasLongFullGroupChain in buildMulti().
    int numGroups = SwarTables.chooseNumGroups(300);
    int maxProbes = SwarTables.maxGroupProbes(numGroups);
    int[] targetGroups = new int[maxProbes];
    boolean[] inChain = new boolean[numGroups];
    for (int step = 0; step < maxProbes; step++) {
      int cur = (45 + step) % numGroups;
      targetGroups[step] = cur;
      inChain[cur] = true;
    }

    ImmutableSet.Builder<CraftedHash> builder = ImmutableSet.builderWithExpectedSize(300);
    int candidate = 0;
    List<CraftedHash> group0Probe = new ArrayList<>();
    for (int step = maxProbes - 1; step >= 0; step--) {
      int g = targetGroups[step];
      int found = 0;
      while (found < 8) {
        int h = candidate++;
        if (SwarTables.fastRange(Hashing.smear(h), numGroups) == g) {
          CraftedHash obj = new CraftedHash(h);
          builder.add(obj);
          if (step == 0) {
            group0Probe.add(obj);
          }
          found++;
        }
      }
    }
    // Add 70 non-chain fillers (distinct groups outside the chain) so distinct = 262 stays Tier 2.
    int fillers = 0;
    int[] fillerGroupCounts = new int[numGroups];
    while (fillers < 70) {
      int h = candidate++;
      int g = SwarTables.fastRange(Hashing.smear(h), numGroups);
      if (!inChain[g] && fillerGroupCounts[g] < 4) {
        fillerGroupCounts[g]++;
        builder.add(new CraftedHash(h));
        fillers++;
      }
    }
    ImmutableSet<CraftedHash> built = builder.build();
    assertThat(built).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(built).hasSize(262);
    assertThat(built).contains(group0Probe.get(0));
  }

  @J2ktIncompatible
  @GwtIncompatible // tests post-build Tier-1 byte[] wrap-around contiguous run flooding detector
  public void testPostBuildLinearFloodingDetectionForContiguousRun() {
    // Tier 1 byte[128] (33..64 elements, maxRunLength = 34): place 35 elements directly at
    // ascending slots wrapping around 0 (115..127, 0..21) so every insert takes 0 probes online,
    // leaving a circular contiguous run of 35 caught by hashFloodingDetected in buildMulti().
    int tableSize = 128;
    int mask = tableSize - 1;
    ImmutableSet.Builder<CraftedHash> builder = ImmutableSet.builderWithExpectedSize(64);
    int candidate = 0;
    CraftedHash first = null;
    for (int i = 0; i < 35; i++) {
      int targetSlot = (115 + i) & mask;
      while (true) {
        int h = candidate++;
        if ((Hashing.smear(h) & mask) == targetSlot) {
          CraftedHash obj = new CraftedHash(h);
          if (first == null) {
            first = obj;
          }
          builder.add(obj);
          break;
        }
      }
    }
    ImmutableSet<CraftedHash> built = builder.build();
    assertThat(built).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(built).hasSize(35);
    assertThat(built).contains(requireNonNull(first));
  }

  @J2ktIncompatible
  @GwtIncompatible // JdkBackedImmutableSet
  public void testOnlineFloodingDetection_tier1AtProbeLimitStaysRegularWithDuplicates() {
    // Tier 1 (byte[32], maxProbes = 17): 16 distinct identical-hash elements stay in
    // RegularImmutableSet and re-adding duplicates does NOT trigger fallback.
    ImmutableSet.Builder<CollidingKey> builder = ImmutableSet.builderWithExpectedSize(16);
    CollidingKey sixteenth = new CollidingKey(15);
    for (int i = 0; i < 15; i++) {
      builder.add(new CollidingKey(i));
    }
    builder.add(sixteenth);
    builder.add(new CollidingKey(15));
    builder.add(new CollidingKey(0));
    ImmutableSet<CollidingKey> set = builder.build();
    assertThat(set).isInstanceOf(RegularImmutableSet.class);
    assertThat(set).hasSize(16);
    assertSame(sixteenth, set.asList().get(15));
  }

  @J2ktIncompatible
  @GwtIncompatible // JdkBackedImmutableSet
  public void testOnlineFloodingDetection_tier1Byte64AtProbeLimitStaysRegular() {
    // Tier 1 (expectedSize = 17 -> byte[64], maxProbes = 21): 21 distinct identical-hash
    // elements (probing up to 21 slots) stay in RegularImmutableSet.
    ImmutableSet.Builder<CollidingKey> builder = ImmutableSet.builderWithExpectedSize(17);
    for (int i = 0; i < 21; i++) {
      builder.add(new CollidingKey(i));
    }
    ImmutableSet<CollidingKey> set = builder.build();
    assertThat(set).isInstanceOf(RegularImmutableSet.class);
    assertThat(set).hasSize(21);
    assertThat(set).contains(new CollidingKey(20));
  }

  @J2ktIncompatible
  @GwtIncompatible // JdkBackedImmutableSet
  public void testOnlineFloodingDetection_tier1ExceedingProbeLimitFallsBackAndIsolatesPriorSet() {
    ImmutableSet.Builder<CollidingKey> builder = ImmutableSet.builderWithExpectedSize(16);
    CollidingKey sixteenth = new CollidingKey(15);
    for (int i = 0; i < 15; i++) {
      builder.add(new CollidingKey(i));
    }
    builder.add(sixteenth);
    ImmutableSet<CollidingKey> sixteenSet = builder.build();

    // Adding the 17th colliding key probes all 16 occupied slots in byte[32] (16 < maxProbes(32))
    // and expands to byte[64] (maxProbes = 21). Elements 17..21 probe 17..21 slots, and the 22nd
    // colliding element (21 occupied slots == maxProbes(64)) triggers JDK fallback without
    // mutating the previously built 16-element set.
    for (int i = 16; i <= 21; i++) {
      builder.add(new CollidingKey(i));
    }
    ImmutableSet<CollidingKey> floodedSet = builder.build();
    assertThat(sixteenSet).isInstanceOf(RegularImmutableSet.class);
    assertThat(sixteenSet).hasSize(16);
    assertThat(sixteenSet).doesNotContain(new CollidingKey(16));
    assertThat(floodedSet).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(floodedSet).hasSize(22);
    assertSame(sixteenth, floodedSet.asList().get(15));
    assertThat(floodedSet).contains(new CollidingKey(21));
  }

  @J2ktIncompatible
  @GwtIncompatible // JdkBackedImmutableSet
  public void testOnlineFloodingDetection_reuseAfterJdkFallbackIsolatesPriorSet() {
    ImmutableSet.Builder<CollidingKey> builder = ImmutableSet.builderWithExpectedSize(16);
    for (int i = 0; i <= 21; i++) {
      builder.add(new CollidingKey(i));
    }
    ImmutableSet<CollidingKey> floodedSet = builder.build();

    // Adding another element after JDK fallback build() must isolate floodedSet via copy().
    builder.add(new CollidingKey(22));
    ImmutableSet<CollidingKey> nextSet = builder.build();
    assertThat(floodedSet).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(floodedSet).hasSize(22);
    assertThat(floodedSet).doesNotContain(new CollidingKey(22));
    assertThat(nextSet).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(nextSet).hasSize(23);
    assertThat(nextSet).contains(new CollidingKey(22));
  }

  @J2ktIncompatible
  @GwtIncompatible // JdkBackedImmutableSet
  public void testOnlineFloodingDetection_tier2AtTagMatchLimitStaysRegularWithDuplicates() {
    // Tier 2 (expectedSize = 300 -> 55 groups, stride 3): 12 colliding elements + duplicate
    // stay in RegularImmutableSet and preserve the first colliding instance.
    CollidingKey twelfth = new CollidingKey(11);
    ImmutableSet.Builder<Object> builder = ImmutableSet.builderWithExpectedSize(300);
    for (int i = 0; i < 260; i++) {
      builder.add("filler-" + i);
    }
    for (int i = 0; i < 11; i++) {
      builder.add(new CollidingKey(i));
    }
    builder.add(twelfth);
    builder.add(new CollidingKey(11));
    ImmutableSet<Object> set = builder.build();
    assertThat(set).isInstanceOf(RegularImmutableSet.class);
    assertThat(set).hasSize(272);
    assertSame(twelfth, set.asList().get(271));
  }

  @J2ktIncompatible
  @GwtIncompatible // JdkBackedImmutableSet
  public void testOnlineFloodingDetection_tier2ExceedingTagMatchLimitFallsBackToJdk() {
    ImmutableSet.Builder<Object> builder = ImmutableSet.builderWithExpectedSize(300);
    for (int i = 0; i < 260; i++) {
      builder.add("filler-" + i);
    }
    for (int i = 0; i < 13; i++) {
      builder.add(new CollidingKey(i));
    }
    ImmutableSet<Object> set = builder.build();
    assertThat(set).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(set).hasSize(273);
    assertThat(set).contains(new CollidingKey(12));
    assertThat(set).contains("filler-0");
  }

  @J2ktIncompatible
  @GwtIncompatible // JdkBackedImmutableSet
  public void testOnlineFloodingDetection_tier1DistinctHashProbeChainFallsBackToJdk() {
    // Tier 1 (expectedSize = 200 -> byte[512], maxProbes = 39): 40 distinct keys all
    // landing in slot 0 mod 512 reach maxProbes (39 occupied slots) during addSlow
    // and trigger online fallbackToJdk.
    ImmutableSet.Builder<CraftedHash> builder = ImmutableSet.builderWithExpectedSize(200);
    int candidate = 0;
    CraftedHash last = new CraftedHash(0);
    for (int added = 0; added < 40; ) {
      int h = candidate++;
      if ((Hashing.smear(h) & 511) == 0) {
        last = new CraftedHash(h);
        builder.add(last);
        added++;
      }
    }
    ImmutableSet<CraftedHash> set = builder.build();
    assertThat(set).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(set).hasSize(40);
    assertThat(set).contains(last);
  }

  @J2ktIncompatible
  @GwtIncompatible // JdkBackedImmutableSet
  public void testOversizedShrinkTier1FloodingDetection() {
    // expectedSize = 200 allocates byte[512]. Place 22 distinct keys at distinct slots mod 512
    // (0, 64, 128, ..., so online probes stay tiny) that all alias to slot 0 mod 64 when
    // buildMulti() shrinks to byte[64] (maxProbes = 21), forcing rebuildByteTable to return
    // null and fall back to JdkBackedImmutableSet.
    ImmutableSet.Builder<CraftedHash> builder = ImmutableSet.builderWithExpectedSize(200);
    int candidate = 0;
    CraftedHash last = new CraftedHash(0);
    for (int i = 0; i < 22; i++) {
      int targetSlot512 = (i & 7) * 64;
      while (true) {
        int h = candidate++;
        if ((Hashing.smear(h) & 511) == targetSlot512) {
          last = new CraftedHash(h);
          builder.add(last);
          break;
        }
      }
    }
    ImmutableSet<CraftedHash> set = builder.build();
    assertThat(set).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(set).hasSize(22);
    assertThat(set).contains(last);
  }

  @J2ktIncompatible
  @GwtIncompatible // JdkBackedImmutableSet
  public void testOnlineFloodingDetection_tier2DistinctHashProbeChainFallsBackToJdk() {
    // Tier 2 (expectedSize = 300 -> 55 groups, maxProbes = 24): 24 * 8 + 1 = 193 distinct
    // keys all landing in group 0 via fastRange with <= 2 keys per h2 tag exceed maxProbes during
    // addSlow and trigger online fallbackToJdk.
    int tier2Groups = SwarTables.chooseNumGroups(300);
    ImmutableSet.Builder<CraftedHash> builder = ImmutableSet.builderWithExpectedSize(300);
    int[] tier2H2Counts = new int[128];
    int candidate = 0;
    CraftedHash last = new CraftedHash(0);
    for (int added = 0; added < 193; ) {
      int h = candidate++;
      int smeared = Hashing.smear(h);
      int h2Bucket = SwarTables.h2(smeared) - 0x80;
      if (SwarTables.fastRange(smeared, tier2Groups) == 0 && tier2H2Counts[h2Bucket] < 2) {
        tier2H2Counts[h2Bucket]++;
        last = new CraftedHash(h);
        builder.add(last);
        added++;
      }
    }
    ImmutableSet<CraftedHash> set = builder.build();
    assertThat(set).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(set).hasSize(193);
    assertThat(set).contains(last);
  }

  @J2ktIncompatible
  @GwtIncompatible // JdkBackedImmutableSet
  public void testOversizedShrinkSwarFloodingDetection() {
    // expectedSize = 8_000 allocates 1,455 groups (Tier 2). Insert 193 elements across 25
    // distinct bigGroups buckets (<= 8 per group so every online insert lands in step == 0) plus
    // 70 fillers (keeping distinct = 263 >= 256 in Tier 2), all aliasing to group 0 of the shrunk
    // 48-group table (maxProbes = 24) when buildMulti() shrinks via rebuildSwarTable.
    int bigGroups = SwarTables.chooseNumGroups(8_000);
    int smallGroups = SwarTables.chooseNumGroups(263);
    ImmutableSet.Builder<CraftedHash> builder = ImmutableSet.builderWithExpectedSize(8_000);
    int[] h2Counts = new int[128];
    int candidate = 0;
    CraftedHash last = new CraftedHash(0);
    for (int bucket = 0; bucket < 25; bucket++) {
      int countInBucket = (bucket < 24) ? 8 : 1;
      int found = 0;
      while (found < countInBucket) {
        int h = candidate++;
        int smeared = Hashing.smear(h);
        int h2Bucket = SwarTables.h2(smeared) - 0x80;
        if (SwarTables.fastRange(smeared, bigGroups) == bucket
            && SwarTables.fastRange(smeared, smallGroups) == 0
            && h2Counts[h2Bucket] < 2) {
          h2Counts[h2Bucket]++;
          last = new CraftedHash(h);
          builder.add(last);
          found++;
        }
      }
    }
    int fillers = 0;
    int[] fillerGroupCounts = new int[smallGroups];
    while (fillers < 70) {
      int h = candidate++;
      int smeared = Hashing.smear(h);
      int gSmall = SwarTables.fastRange(smeared, smallGroups);
      if (gSmall != 0 && fillerGroupCounts[gSmall] < 4) {
        fillerGroupCounts[gSmall]++;
        builder.add(new CraftedHash(h));
        fillers++;
      }
    }
    ImmutableSet<CraftedHash> built = builder.build();
    assertThat(built).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(built).hasSize(263);
    assertThat(built).contains(last);
  }

  @J2ktIncompatible
  @GwtIncompatible // JdkBackedImmutableSet
  private static ImmutableSet<CraftedHash> buildOversizedShrinkTagMatchSet(int collidingCount) {
    // expectedSize = 4_000 allocates 728 groups (Tier 2). Place `collidingCount` distinct
    // elements with identical h2 tag (0x80) into distinct bigGroups buckets (zero tag matches
    // during online insertion) plus 256 non-interfering fillers (keeping distinct = 268/269 in
    // Tier 2, smallGroups = 49) so they all alias to group 0 on shrink via rebuildSwarTable.
    int bigGroups = SwarTables.chooseNumGroups(4_000);
    int smallGroups = SwarTables.chooseNumGroups(256 + collidingCount);
    int candidate = 0;
    ImmutableSet.Builder<CraftedHash> builder = ImmutableSet.builderWithExpectedSize(4_000);
    int[] groupCount = new int[smallGroups];
    int fillers = 0;
    while (fillers < 256) {
      int h = candidate++;
      int smeared = Hashing.smear(h);
      int gSmall = SwarTables.fastRange(smeared, smallGroups);
      if (gSmall != 0 && groupCount[gSmall] < 6 && SwarTables.h2(smeared) != 0x80) {
        groupCount[gSmall]++;
        builder.add(new CraftedHash(h));
        fillers++;
      }
    }
    for (int k = 0; k < collidingCount; k++) {
      while (true) {
        int h = candidate++;
        int smeared = Hashing.smear(h);
        if (SwarTables.fastRange(smeared, bigGroups) == k
            && SwarTables.fastRange(smeared, smallGroups) == 0
            && SwarTables.h2(smeared) == 0x80) {
          builder.add(new CraftedHash(h));
          break;
        }
      }
    }
    return builder.build();
  }

  @J2ktIncompatible
  @GwtIncompatible // JdkBackedImmutableSet
  public void testOversizedShrinkSwarTagMatch_twelveCollidingStaysRegular() {
    ImmutableSet<CraftedHash> set = buildOversizedShrinkTagMatchSet(12);
    assertThat(set).isInstanceOf(RegularImmutableSet.class);
    assertThat(set).hasSize(268);
  }

  @J2ktIncompatible
  @GwtIncompatible // JdkBackedImmutableSet
  public void testOversizedShrinkSwarTagMatch_thirteenCollidingFallsBackToJdk() {
    ImmutableSet<CraftedHash> set = buildOversizedShrinkTagMatchSet(13);
    assertThat(set).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(set).hasSize(269);
  }

  public void testCopyOf_copiesImmutableSortedSet() {
    ImmutableSortedSet<String> sortedSet = ImmutableSortedSet.of("a");
    ImmutableSet<String> copy = ImmutableSet.copyOf(sortedSet);
    assertThat(copy).isNotSameInstanceAs(sortedSet);
  }

  public void testToImmutableSet() {
    Collector<String, ?, ImmutableSet<String>> collector = toImmutableSet();
    Equivalence<ImmutableSet<String>> equivalence =
        Equivalence.equals().onResultOf(ImmutableSet::asList);
    CollectorTester.of(collector, equivalence)
        .expectCollects(ImmutableSet.of("a", "b", "c", "d"), "a", "b", "a", "c", "b", "b", "d");
  }

  public void testToImmutableSet_duplicates() {
    class TypeWithDuplicates {
      final int a;
      final int b;

      TypeWithDuplicates(int a, int b) {
        this.a = a;
        this.b = b;
      }

      @Override
      public int hashCode() {
        return a;
      }

      @Override
      public boolean equals(@Nullable Object obj) {
        return obj instanceof TypeWithDuplicates && ((TypeWithDuplicates) obj).a == a;
      }

      boolean fullEquals(@Nullable TypeWithDuplicates other) {
        return other != null && a == other.a && b == other.b;
      }
    }

    Collector<TypeWithDuplicates, ?, ImmutableSet<TypeWithDuplicates>> collector = toImmutableSet();
    BiPredicate<ImmutableSet<TypeWithDuplicates>, ImmutableSet<TypeWithDuplicates>> equivalence =
        (set1, set2) -> {
          if (!set1.equals(set2)) {
            return false;
          }
          for (int i = 0; i < set1.size(); i++) {
            if (!set1.asList().get(i).fullEquals(set2.asList().get(i))) {
              return false;
            }
          }
          return true;
        };
    TypeWithDuplicates a = new TypeWithDuplicates(1, 1);
    TypeWithDuplicates b1 = new TypeWithDuplicates(2, 1);
    TypeWithDuplicates b2 = new TypeWithDuplicates(2, 2);
    TypeWithDuplicates c = new TypeWithDuplicates(3, 1);
    CollectorTester.of(collector, equivalence)
        .expectCollects(ImmutableSet.of(a, b1, c), a, b1, c, b2);
  }

  @Override
  <E extends Comparable<E>> Builder<E> builder() {
    return ImmutableSet.builder();
  }

  @Override
  int getComplexBuilderSetLastElement() {
    return LAST_COLOR_ADDED;
  }

  @SuppressWarnings("DistinctVarargsChecker") // deliberately testing deduplication
  public void testEquals() {
    new EqualsTester()
        .addEqualityGroup(ImmutableSet.of(), ImmutableSet.of())
        .addEqualityGroup(ImmutableSet.of(1), ImmutableSet.of(1), ImmutableSet.of(1, 1))
        .addEqualityGroup(ImmutableSet.of(1, 2, 1), ImmutableSet.of(2, 1, 1))
        .testEquals();
  }

  /**
   * The maximum allowed probability of falsely detecting a hash flooding attack if the input is
   * randomly generated.
   */
  private static final double HASH_FLOODING_FPP = 0.001;

  public void testReuseBuilderReducingHashTableSizeWithPowerOfTwoTotalElements() {
    ImmutableSet.Builder<Object> builder = ImmutableSet.builderWithExpectedSize(6);
    builder.add(0);
    ImmutableSet<Object> unused = builder.build();
    ImmutableSet<Object> subject = builder.add(1).add(2).add(3).build();
    assertFalse(subject.contains(4));
  }

  public void testBuilder_singletonDuplicatePreservesFirstInstance() {
    String first = new String("a");
    String duplicate = new String("a");
    ImmutableSet.Builder<String> builder = ImmutableSet.builderWithExpectedSize(6);
    builder.add(first).add(duplicate);
    ImmutableSet<String> singleton = builder.build();
    assertEquals(1, singleton.size());
    assertSame(first, singleton.iterator().next());

    ImmutableSet<String> stillSingleton = builder.add(duplicate).build();
    assertEquals(1, stillSingleton.size());
    assertSame(first, stillSingleton.iterator().next());
  }

  public void testBuilder_singletonReuseToTwoElementsIsolatesPreviouslyBuiltSet() {
    String first = new String("a");
    ImmutableSet.Builder<String> builder =
        ImmutableSet.<String>builderWithExpectedSize(6).add(first);
    ImmutableSet<String> singleton = builder.build();

    ImmutableSet<String> twoElements = builder.add("b").build();
    assertThat(twoElements).containsExactly("a", "b").inOrder();
    assertSame(first, twoElements.iterator().next());
    assertThat(singleton).containsExactly("a");
  }

  public void testBuilder_combineEmptyBuilder() {
    ImmutableSet.Builder<String> target = ImmutableSet.builder();
    target.combine(ImmutableSet.builder());
    assertThat(target.build()).isEmpty();
  }

  public void testBuilder_combineEmptyAfterBuildIsolatesSubsequentAdd() {
    // Tier-1 builder with spare byte[32] capacity shares both elements[] and byte[] across build().
    // A no-op combine(empty) must keep forceCopy armed so the subsequent add() clones them.
    ImmutableSet.Builder<Integer> target = ImmutableSet.builderWithExpectedSize(10);
    for (int i = 0; i < 10; i++) {
      target.add(i);
    }
    ImmutableSet<Integer> before = target.build();
    target.combine(ImmutableSet.builder());
    target.add(10);
    ImmutableSet<Integer> after = target.build();
    assertThat(before).hasSize(10);
    assertThat(before).doesNotContain(10);
    assertThat(after).hasSize(11);
    assertThat(after).contains(10);
  }

  public void testBuilder_combineSingletonBuilder() {
    ImmutableSet.Builder<String> target = ImmutableSet.builder();
    target.combine(ImmutableSet.<String>builder().add("a"));
    assertThat(target.build()).containsExactly("a");
  }

  public void testBuilder_combineMultiElementBuilderAfterBuild() {
    ImmutableSet.Builder<String> target = ImmutableSet.<String>builder().add("a");
    ImmutableSet<String> before = target.build();

    target.combine(ImmutableSet.<String>builder().add("b").add("c"));
    assertThat(target.build()).containsExactly("a", "b", "c").inOrder();
    assertThat(before).containsExactly("a");
  }

  @GwtIncompatible // Builder.forceJdk
  public void testBuilder_forceJdkAtZeroElements() {
    ImmutableSet.Builder<String> emptyJdk = ImmutableSet.builder();
    emptyJdk.forceJdk();
    assertThat(emptyJdk.build()).isEmpty();
    assertThat(emptyJdk.add("x").build()).containsExactly("x");
    assertThat(emptyJdk.add("y").build()).containsExactly("x", "y").inOrder();
  }

  @GwtIncompatible // Builder.forceJdk
  public void testBuilder_forceJdkAtOneElement() {
    ImmutableSet.Builder<String> singleJdk =
        ImmutableSet.<String>builderWithExpectedSize(6).add("a");
    singleJdk.forceJdk();
    ImmutableSet<String> singleton = singleJdk.build();
    assertThat(singleton).containsExactly("a");

    ImmutableSet<String> two = singleJdk.add("b").build();
    assertThat(two).containsExactly("a", "b").inOrder();
    assertThat(singleton).containsExactly("a");
  }

  @GwtIncompatible // Builder.forceJdk
  public void testBuilder_combineWithForceJdkSingletonBuilder() {
    ImmutableSet.Builder<String> singleJdk =
        ImmutableSet.<String>builderWithExpectedSize(6).add("a");
    singleJdk.forceJdk();
    ImmutableSet.Builder<String> combined = ImmutableSet.<String>builder().combine(singleJdk);
    assertThat(combined.build()).containsExactly("a");
  }

  @GwtIncompatible // Builder.forceJdk
  public void testBuilder_forceJdkReuseAfterBuildIsolatesPreviouslyBuiltSet() {
    ImmutableSet.Builder<String> jdk = ImmutableSet.<String>builder().add("a", "b");
    jdk.forceJdk();
    ImmutableSet<String> two = jdk.build();

    assertThat(jdk.add("c").build()).containsExactly("a", "b", "c").inOrder();
    assertThat(two).containsExactly("a", "b").inOrder();
    assertFalse(two.contains("c"));
  }

  public void testBuilder_exactSizedInlineReuseIsolatesPreviouslyBuiltSet() {
    ImmutableSet.Builder<String> builder =
        ImmutableSet.<String>builderWithExpectedSize(2).add("a", "b");
    ImmutableSet<String> first = builder.build();
    int firstHash = first.hashCode();
    builder.add("c");
    ImmutableSet<String> second = builder.build();
    assertThat(first).containsExactly("a", "b").inOrder();
    assertThat(first.asList()).containsExactly("a", "b").inOrder();
    assertThat(first.hashCode()).isEqualTo(firstHash);
    assertThat(first.contains("c")).isFalse();
    assertThat(second).containsExactly("a", "b", "c").inOrder();
  }

  public void testBuilder_exactSizedTier1ReuseIsolatesPreviouslyBuiltSet() {
    ImmutableSet.Builder<Integer> builder = ImmutableSet.builderWithExpectedSize(10);
    for (int i = 0; i < 10; i++) {
      builder.add(i);
    }
    ImmutableSet<Integer> first = builder.build();
    int firstHash = first.hashCode();
    builder.add(10);
    ImmutableSet<Integer> second = builder.build();
    assertThat(first).hasSize(10);
    assertThat(first.asList()).hasSize(10);
    assertThat(first.hashCode()).isEqualTo(firstHash);
    assertThat(first.contains(10)).isFalse();
    assertThat(second).hasSize(11);
    assertThat(second.contains(10)).isTrue();
  }

  public void testBuilder_tier2ReuseWithSpareCapacityIsolatesPreviouslyBuiltSet() {
    // expectedSize = 256 allocates 47 Tier-2 groups (expandTableThreshold == 258 > 256), so
    // adding element 256 after build() writes into the existing table capacity and relies on
    // Builder.copy() cloning the long[] table rather than expanding.
    ImmutableSet.Builder<Integer> builder = ImmutableSet.builderWithExpectedSize(256);
    for (int i = 0; i < 256; i++) {
      builder.add(i);
    }
    ImmutableSet<Integer> first = builder.build();
    int firstHash = first.hashCode();
    builder.add(256);
    ImmutableSet<Integer> second = builder.build();
    assertThat(first).hasSize(256);
    assertThat(first.hashCode()).isEqualTo(firstHash);
    assertThat(first.contains(256)).isFalse();
    assertThat(second).hasSize(257);
    assertThat(second.contains(256)).isTrue();
  }

  public void testBuilder_combineInlineIntoTier1IsolatesPreviouslyBuiltSet() {
    ImmutableSet.Builder<Integer> left = ImmutableSet.builder();
    ImmutableSet.Builder<Integer> right = ImmutableSet.builder();
    for (int i = 0; i < 8; i++) {
      left.add(i);
      right.add(i + 8);
    }
    ImmutableSet<Integer> leftBefore = left.build();
    left.combine(right);
    ImmutableSet<Integer> combined = left.build();
    assertThat(leftBefore).containsExactly(0, 1, 2, 3, 4, 5, 6, 7).inOrder();
    assertThat(combined).hasSize(16);
    for (int i = 0; i < 16; i++) {
      assertThat(combined).contains(i);
    }
  }

  @GwtIncompatible // Builder.forceJdk
  public void testBuilder_combineNormalWithForceJdkBuilder() {
    ImmutableSet.Builder<String> normal = ImmutableSet.<String>builder().add("a", "b");
    ImmutableSet.Builder<String> jdk = ImmutableSet.<String>builder().add("b", "c");
    jdk.forceJdk();
    normal.combine(jdk);
    assertThat(normal.build()).containsExactly("a", "b", "c").inOrder();
  }

  @GwtIncompatible // Builder.forceJdk
  public void testBuilder_combineForceJdkWithNormalBuilderAfterBuild() {
    ImmutableSet.Builder<String> jdkFirst = ImmutableSet.<String>builder().add("x", "y");
    jdkFirst.forceJdk();
    ImmutableSet<String> jdkFirstBefore = jdkFirst.build();
    jdkFirst.combine(ImmutableSet.<String>builder().add("y", "z"));
    assertThat(jdkFirstBefore).containsExactly("x", "y").inOrder();
    assertThat(jdkFirst.build()).containsExactly("x", "y", "z").inOrder();
  }

  public void testBuilder_repeatedBuildIdempotenceInline() {
    ImmutableSet.Builder<Integer> inline = ImmutableSet.<Integer>builder().add(1, 2, 3, 4);
    ImmutableSet<Integer> inline1 = inline.build();
    ImmutableSet<Integer> inline2 = inline.build();
    assertThat(inline2).containsExactlyElementsIn(inline1).inOrder();
  }

  public void testBuilder_repeatedBuildIdempotenceShrunkTier1() {
    ImmutableSet.Builder<Integer> shrunkTier1 = ImmutableSet.builderWithExpectedSize(100);
    for (int i = 0; i < 10; i++) {
      shrunkTier1.add(i);
    }
    ImmutableSet<Integer> tier1a = shrunkTier1.build();
    ImmutableSet<Integer> tier1b = shrunkTier1.build();
    assertThat(tier1b).containsExactlyElementsIn(tier1a).inOrder();
  }

  public void testBuilder_repeatedBuildIdempotenceTier2() {
    ImmutableSet.Builder<Integer> tier2 = ImmutableSet.builderWithExpectedSize(300);
    for (int i = 0; i < 300; i++) {
      tier2.add(i);
    }
    ImmutableSet<Integer> tier2a = tier2.build();
    ImmutableSet<Integer> tier2b = tier2.build();
    assertThat(tier2b).containsExactlyElementsIn(tier2a).inOrder();
    assertThat(tier2b.contains(299)).isTrue();
  }

  @GwtIncompatible // Builder.forceJdk
  public void testBuilder_repeatedBuildIdempotenceJdkBacked() {
    ImmutableSet.Builder<Integer> jdk = ImmutableSet.<Integer>builder().add(10, 20, 30);
    jdk.forceJdk();
    ImmutableSet<Integer> jdk1 = jdk.build();
    ImmutableSet<Integer> jdk2 = jdk.build();
    assertThat(jdk2).containsExactlyElementsIn(jdk1).inOrder();
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testTier1ByteTableExpandsAtFiftyPercentLoad() {
    // Tier 1 (byte[], <= 50% LF): 128 fits in byte[256]; 129 expands to byte[512].
    ImmutableSet.Builder<Integer> tier1 = ImmutableSet.builderWithExpectedSize(128);
    for (int i = 0; i < 128; i++) {
      tier1.add(i);
    }
    ImmutableSet<Integer> s128 = tier1.build();
    assertThat((byte[]) requireNonNull(((RegularImmutableSet<Integer>) s128).table)).hasLength(256);
    ImmutableSet<Integer> s129 = tier1.add(128).build();
    assertThat((byte[]) requireNonNull(((RegularImmutableSet<Integer>) s129).table)).hasLength(512);
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testTier2SwarTableExpandsAtElevenSixteenthsLoad() {
    // Tier 2 (<= 11/16 exact): 412 fits in 75 groups (225 longs); 413 expands and settles at 76
    // groups (228 longs).
    ImmutableSet.Builder<Integer> tier2 = ImmutableSet.builderWithExpectedSize(412);
    for (int i = 0; i < 412; i++) {
      tier2.add(i);
    }
    ImmutableSet<Integer> s412 = tier2.build();
    assertThat((long[]) requireNonNull(((RegularImmutableSet<Integer>) s412).table)).hasLength(225);
    ImmutableSet<Integer> s413 = tier2.add(412).build();
    assertThat((long[]) requireNonNull(((RegularImmutableSet<Integer>) s413).table)).hasLength(228);
    assertThat(s412.contains(412)).isFalse();
    assertThat(s413.contains(412)).isTrue();
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testTier2OversizedBuilderShrinksWhenOverFourThirdsTargetGroups() {
    // Oversized Tier-2 builder (expectedSize = 1000 -> 182g) receiving 409 elements shrinks to
    // 75g (225 longs) once currentGroups * 3 > targetGroups * 4.
    ImmutableSet.Builder<Integer> shrinkTier2 = ImmutableSet.builderWithExpectedSize(1000);
    for (int i = 0; i < 409; i++) {
      shrinkTier2.add(i);
    }
    ImmutableSet<Integer> shrunk409 = shrinkTier2.build();
    assertThat((long[]) requireNonNull(((RegularImmutableSet<Integer>) shrunk409).table))
        .hasLength(225);
  }

  private static final class ThrowingEqualsElement {
    private final int hash;

    ThrowingEqualsElement(int hash) {
      this.hash = hash;
    }

    @Override
    public int hashCode() {
      return hash;
    }

    @Override
    public boolean equals(@Nullable Object other) {
      throw new AssertionError("equals should not be called when hashCodes differ");
    }
  }

  public void testBuilder_secondElementWithDifferentHashCodeDoesNotCallEquals() {
    ThrowingEqualsElement first = new ThrowingEqualsElement(1);
    ThrowingEqualsElement second = new ThrowingEqualsElement(2);
    ImmutableSet<ThrowingEqualsElement> set =
        ImmutableSet.<ThrowingEqualsElement>builder().add(first).add(second).build();
    assertThat(set).hasSize(2);
    Iterator<ThrowingEqualsElement> iterator = set.iterator();
    assertThat(iterator.next()).isSameInstanceAs(first);
    assertThat(iterator.next()).isSameInstanceAs(second);
  }

  public void testOf_twoElementsWithDifferentHashCodesDoesNotCallEquals() {
    ThrowingEqualsElement first = new ThrowingEqualsElement(1);
    ThrowingEqualsElement second = new ThrowingEqualsElement(2);
    ImmutableSet<ThrowingEqualsElement> set = ImmutableSet.of(first, second);
    assertThat(set).hasSize(2);
    Iterator<ThrowingEqualsElement> iterator = set.iterator();
    assertThat(iterator.next()).isSameInstanceAs(first);
    assertThat(iterator.next()).isSameInstanceAs(second);
  }
}
