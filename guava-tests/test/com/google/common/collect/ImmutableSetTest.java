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
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Unit test for {@link ImmutableSet}.
 *
 * @author Kevin Bourrillion
 * @author Jared Levy
 * @author Nick Kralevich
 */
@GwtCompatible
@NullMarked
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
    assertTrue(set instanceof SingletonImmutableSet);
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

  public void testCreation_arrayOfArray() {
    String[] array = new String[] {"a"};
    Set<String[]> set = ImmutableSet.of(array);
    assertEquals(singleton(array), set);
  }

  @GwtIncompatible // ImmutableSet.chooseTableSize
  public void testChooseTableSize() {
    assertEquals(8, ImmutableSet.chooseTableSize(3));
    assertEquals(8, ImmutableSet.chooseTableSize(4));

    assertEquals(1 << 29, ImmutableSet.chooseTableSize(1 << 28));
    assertEquals(1 << 29, ImmutableSet.chooseTableSize((1 << 29) * 3 / 5));

    // Now we hit the cap
    assertEquals(1 << 30, ImmutableSet.chooseTableSize(1 << 29));
    assertEquals(1 << 30, ImmutableSet.chooseTableSize((1 << 30) - 1));

    // Now we've gone too far
    assertThrows(IllegalArgumentException.class, () -> ImmutableSet.chooseTableSize(1 << 30));
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testResizeTable() {
    // Up to 8 distinct elements stay inline with table == null.
    verifyTableLength(100, 2, -1);
    verifyTableLength(100, 8, -1);
    // 9..14 distinct elements -> 2 groups * 2 longs (Tier 1) = 4 longs.
    verifyTableLength(100, 9, 4);
    verifyTableLength(100, 14, 4);
    // 15..28 -> 4 groups * 2 longs = 8 longs; 29..56 -> 8 groups * 2 longs = 16 longs.
    verifyTableLength(100, 15, 8);
    verifyTableLength(100, 28, 8);
    verifyTableLength(100, 33, 16);
    verifyTableLength(17, 17, 8);
    verifyTableLength(17, 16, 8);
    verifyTableLength(17, 15, 8);
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  private static void verifyTableLength(int inputSize, int setSize, int expectedTableLength) {
    ImmutableSet.Builder<Integer> builder = ImmutableSet.builder();
    for (int i = 0; i < inputSize; i++) {
      builder.add(i % setSize);
    }
    ImmutableSet<Integer> set = builder.build();
    assertThat(set).isInstanceOf(RegularImmutableSet.class);
    long[] table = ((RegularImmutableSet<Integer>) set).table;
    if (expectedTableLength < 0) {
      assertWithMessage("Input size %s and set size %s", inputSize, setSize).that(table).isNull();
    } else {
      assertWithMessage("Input size %s and set size %s", inputSize, setSize)
          .that(table)
          .isNotNull();
      assertWithMessage("Input size %s and set size %s", inputSize, setSize)
          .that(requireNonNull(table).length)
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
  public void testSwarMatchExhaustiveNoFalseNegativesOrEmptyFalsePositives() {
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

    @Nullable Object[] probesByH2 = new @Nullable Object[128];
    int remaining = 128;
    for (int candidate = 0; remaining > 0; candidate++) {
      Integer key = candidate;
      int idx = SwarTables.h2(Hashing.smearedHash(key)) - 0x80;
      if (probesByH2[idx] == null) {
        probesByH2[idx] = key;
        remaining--;
      }
    }

    Object[] elements = {
      emptyLaneTrap,
      emptyLaneTrap,
      emptyLaneTrap,
      emptyLaneTrap,
      emptyLaneTrap,
      emptyLaneTrap,
      emptyLaneTrap,
      emptyLaneTrap
    };
    for (int lane = 0; lane < 8; lane++) {
      for (int i = 0; i < 8; i++) {
        elements[i] = emptyLaneTrap;
      }
      if (lane > 0) {
        elements[lane - 1] = nonMatching;
      }
      for (int h2 = 0x80; h2 <= 0xFF; h2++) {
        Object probe = requireNonNull(probesByH2[h2 - 0x80]);
        // Test empty lane alongside every possible adjacent preceding byte (including exact match
        // at lane - 1, which borrows 1 during SWAR subtraction).
        for (int prevByte = 0; prevByte <= 0xFF; prevByte++) {
          long ctrl = (lane == 0) ? 0L : (((long) prevByte) << ((lane - 1) << 3));
          elements[lane] = emptyLaneTrap;
          RegularImmutableSet<Object> emptyLaneSet =
              new RegularImmutableSet<>(elements, 0, null, ctrl);
          assertWithMessage("empty lane %s matched with prevByte=%s, h2=%s", lane, prevByte, h2)
              .that(emptyLaneSet.contains(probe))
              .isFalse();

          long matchCtrl = ctrl | (((long) h2) << (lane << 3));
          elements[lane] = probe;
          RegularImmutableSet<Object> occupiedLaneSet =
              new RegularImmutableSet<>(elements, 0, null, matchCtrl);
          assertWithMessage(
                  "occupied match failed at lane %s, prevByte=%s, h2=%s", lane, prevByte, h2)
              .that(occupiedLaneSet.contains(probe))
              .isTrue();
        }
      }
    }
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testTierBoundaries() {
    // Spot-check Tier 1, Tier 2, and Tier 3 boundaries (inline, Tier 1 max 256, Tier 2 max 65536).
    int noTable = -1;
    int[] sizes = {
      0, 1, 2, 7, 8, 9, 14, 15, 28, 29, 224, 225, 255, 256, 257, 448, 449, 65_535, 65_536, 65_537
    };
    int[] expectedLengths = {
      noTable, // EMPTY (table == null)
      noTable, // SingletonImmutableSet
      noTable,
      noTable,
      noTable, // inline RegularImmutableSet (table == null)
      4,
      4, // 2 groups * 2
      8,
      8, // 4 groups * 2
      16, // 8 groups * 2
      64, // 32 groups * 2
      128,
      128,
      128, // 64 groups * 2
      192,
      192, // Tier 2: 64 groups * 3
      384, // Tier 2: 128 groups * 3
      49_152,
      49_152, // Tier 2: 16384 groups * 3
      65_536 // Tier 3: 16384 groups * 4
    };
    for (int k = 0; k < sizes.length; k++) {
      int n = sizes[k];
      ImmutableSet.Builder<Integer> unsized = ImmutableSet.builder();
      ImmutableSet.Builder<Integer> exact = ImmutableSet.builderWithExpectedSize(n);
      for (int i = 0; i < n; i++) {
        unsized.add(i);
        exact.add(i);
      }
      ImmutableSet<Integer> s1 = unsized.build();
      ImmutableSet<Integer> s2 = exact.build();
      assertThat(s1).hasSize(n);
      assertThat(s1).isEqualTo(s2);
      assertThat(s1.asList()).isEqualTo(s2.asList());
      assertThat(s1.contains(0)).isEqualTo(n > 0);
      if (n > 0) {
        assertThat(s1).contains(n - 1);
      }
      assertThat(s1).doesNotContain(n);
      assertThat(s1).doesNotContain(-1);
      if (n == 1) {
        assertWithMessage("n=%s", n).that(s1).isInstanceOf(SingletonImmutableSet.class);
        assertWithMessage("n=%s", n).that(s2).isInstanceOf(SingletonImmutableSet.class);
      } else {
        assertWithMessage("n=%s", n).that(s1).isInstanceOf(RegularImmutableSet.class);
        assertWithMessage("n=%s", n).that(s2).isInstanceOf(RegularImmutableSet.class);
        long[] t1 = ((RegularImmutableSet<Integer>) s1).table;
        long[] t2 = ((RegularImmutableSet<Integer>) s2).table;
        if (expectedLengths[k] == noTable) {
          assertWithMessage("n=%s", n).that(t1).isNull();
          assertWithMessage("n=%s", n).that(t2).isNull();
        } else {
          assertWithMessage("n=%s", n).that(t1).isNotNull();
          assertWithMessage("n=%s", n).that(t2).isNotNull();
          assertWithMessage("n=%s", n)
              .that(requireNonNull(t1).length)
              .isEqualTo(expectedLengths[k]);
          assertWithMessage("n=%s", n)
              .that(requireNonNull(t2).length)
              .isEqualTo(expectedLengths[k]);
        }
      }
    }
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testTier3DeduplicatesIndexAtOrAbove65536() {
    int fillerCount = 65_536;
    int totalSize = fillerCount + 8;
    int groupMask = 16_384 - 1;
    ImmutableSet.Builder<Integer> builder = ImmutableSet.builderWithExpectedSize(totalSize);

    // Fill indices 0..65_535 while keeping group 0 empty so the next 8 group-0 keys
    // deterministically populate all 8 lanes in Tier 3's split-plane 24-bit layout (high byte in
    // word 1, low 16-bit word in words 2..3).
    int candidate = 0;
    int added = 0;
    while (added < fillerCount) {
      int key = candidate++;
      if ((Hashing.smear(key) & groupMask) >= 1024) {
        builder.add(key);
        added++;
      }
    }

    int[] groupZeroKeys = new int[8];
    int found = 0;
    while (found < 8) {
      int key = candidate++;
      if ((Hashing.smear(key) & groupMask) == 0) {
        groupZeroKeys[found++] = key;
        builder.add(key);
      }
    }
    int missingGroupZeroKey;
    while (true) {
      int key = candidate++;
      if ((Hashing.smear(key) & groupMask) == 0) {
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
    long[] table = ((RegularImmutableSet<Integer>) set).table;
    assertThat(table).isNotNull();
    assertThat(requireNonNull(table).length).isEqualTo(65_536);
    assertThat(SwarTables.hasEmptyLane(requireNonNull(table)[0])).isFalse();
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testShrinkingFromTier2ToTier1() {
    ImmutableSet.Builder<Integer> oversizedToTier1 = ImmutableSet.builderWithExpectedSize(300);
    for (int i = 0; i < 256; i++) {
      oversizedToTier1.add(i);
    }
    ImmutableSet<Integer> shrunkTier1 = oversizedToTier1.build();
    assertThat(shrunkTier1).hasSize(256);
    long[] table = ((RegularImmutableSet<Integer>) shrunkTier1).table;
    assertThat(table).isNotNull();
    assertThat(requireNonNull(table).length).isEqualTo(128);
  }

  @GwtIncompatible // RegularImmutableSet.table not in emulation
  public void testShrinkingFromLargeBuilderToSmallTier1() {
    // Oversized builder with 15 elements shrinks to 4 groups (table.length = 8).
    ImmutableSet.Builder<Integer> oversizedToSmall = ImmutableSet.builderWithExpectedSize(500);
    for (int i = 0; i < 15; i++) {
      oversizedToSmall.add(i);
    }
    ImmutableSet<Integer> shrunkSmall = oversizedToSmall.build();
    assertThat(shrunkSmall).hasSize(15);
    long[] table = ((RegularImmutableSet<Integer>) shrunkSmall).table;
    assertThat(table).isNotNull();
    assertThat(requireNonNull(table).length).isEqualTo(8);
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
    for (int i = 9; i < 256; i++) {
      builder.add(i);
    }
    // s256 shrinks from Tier 2 (cap 300) to Tier 1 (256); adding 256 promotes back to Tier 2.
    ImmutableSet<Integer> s256 = builder.build();
    ImmutableSet<Integer> s257 = builder.add(256).build();

    assertThat(s0).isEmpty();
    assertThat(s1).hasSize(1);
    assertThat(s2).hasSize(2);
    assertThat(s8).hasSize(8);
    assertThat(s9).hasSize(9);
    assertThat(s256).hasSize(256);
    assertThat(s257).hasSize(257);
    assertThat(s8).doesNotContain(8);
    assertThat(s256).doesNotContain(256);
    assertThat(s257).contains(256);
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
  @GwtIncompatible // tests post-build Swiss-table flooding detector directly via package internals
  public void testPostBuildSwarFloodingDetectionForTriangularChains() {
    // Place 8 elements (with diverse h2 tags so MAX_TAG_MATCHES never trips) into each of
    // `maxProbes` groups along the triangular probe sequence starting at group 0 (g = k*(k+1)/2 &
    // 31) in reverse group order so every insert lands directly in its home group in 1 step
    // (bypassing online probing limits), leaving an adversarially long probe chain caught only by
    // SwarTables.hasLongFullGroupChain in review().
    int numGroups = 32; // threshold = 224 elements, maxProbes = 20 groups (= 160 elements <= 224)
    int groupMask = numGroups - 1;
    int maxProbes = 20;
    int[] targetGroups = new int[maxProbes];
    int cur = 0;
    for (int step = 0; step < maxProbes; step++) {
      cur = (cur + step) & groupMask;
      targetGroups[step] = cur;
    }

    // Search integers whose smear(h) & 31 == g.
    ImmutableSet.Builder<CraftedHash> builder = ImmutableSet.builderWithExpectedSize(200);
    int candidate = 0;
    List<CraftedHash> group0Probe = new ArrayList<>();
    for (int idx = maxProbes - 1; idx >= 0; idx--) {
      int g = targetGroups[idx];
      int found = 0;
      while (found < 8) {
        int h = candidate++;
        if ((Hashing.smear(h) & groupMask) == g) {
          CraftedHash obj = new CraftedHash(h);
          builder.add(obj);
          if (idx == 0) {
            group0Probe.add(obj);
          }
          found++;
        }
      }
    }
    ImmutableSet<CraftedHash> built = builder.build();
    assertThat(built).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(built).contains(group0Probe.get(0));
  }

  @J2ktIncompatible
  @GwtIncompatible // JdkBackedImmutableSet
  public void testOnlineSwarFloodingDetection_identicalHashTagMatchCap() {
    final class CollidingKey {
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

    // Tier 1 (expectedSize = 200 -> 32 groups, stride 2): 12 distinct identical-hash elements stay
    // in RegularImmutableSet, re-adding an existing duplicate on the 12th colliding element does
    // NOT falsely trigger fallback, and adding a 13th distinct colliding element triggers fallback
    // to JdkBackedImmutableSet via SwarTables.MAX_TAG_MATCHES.
    ImmutableSet.Builder<CollidingKey> tier1Builder = ImmutableSet.builderWithExpectedSize(200);
    CollidingKey twelfth = new CollidingKey(11);
    for (int i = 0; i < 11; i++) {
      tier1Builder.add(new CollidingKey(i));
    }
    tier1Builder.add(twelfth);

    // Re-add duplicate of the 12th colliding element (and the 1st): must stay RegularImmutableSet.
    tier1Builder.add(new CollidingKey(11));
    tier1Builder.add(new CollidingKey(0));
    ImmutableSet<CollidingKey> twelveSet = tier1Builder.build();
    assertThat(twelveSet).isInstanceOf(RegularImmutableSet.class);
    assertThat(twelveSet).hasSize(12);
    assertSame(twelfth, twelveSet.asList().get(11));

    // Adding the 13th distinct colliding element must fall back cleanly to JdkBackedImmutableSet.
    tier1Builder.add(new CollidingKey(12));
    ImmutableSet<CollidingKey> thirteenSet = tier1Builder.build();
    assertThat(thirteenSet).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(thirteenSet).hasSize(13);
    assertSame(twelfth, thirteenSet.asList().get(11));
    assertThat(thirteenSet).contains(new CollidingKey(12));

    // Tier 2 (expectedSize = 300 -> 64 groups, stride 3): add 260 non-colliding filler objects so
    // the set stays in Tier 2 across build(), then verify the exact same 12 / duplicate / 13
    // boundary in insertLargeTable.
    ImmutableSet.Builder<Object> tier2Builder = ImmutableSet.builderWithExpectedSize(300);
    for (int i = 0; i < 260; i++) {
      tier2Builder.add("filler-" + i);
    }
    for (int i = 0; i < 11; i++) {
      tier2Builder.add(new CollidingKey(i));
    }
    tier2Builder.add(twelfth);
    tier2Builder.add(new CollidingKey(11));
    ImmutableSet<Object> tier2Twelve = tier2Builder.build();
    assertThat(tier2Twelve).isInstanceOf(RegularImmutableSet.class);
    assertThat(tier2Twelve).hasSize(272);
    assertSame(twelfth, tier2Twelve.asList().get(271));

    tier2Builder.add(new CollidingKey(12));
    ImmutableSet<Object> tier2Thirteen = tier2Builder.build();
    assertThat(tier2Thirteen).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(tier2Thirteen).hasSize(273);
    assertThat(tier2Thirteen).contains(new CollidingKey(12));
    assertThat(tier2Thirteen).contains("filler-0");
  }

  @J2ktIncompatible
  @GwtIncompatible // JdkBackedImmutableSet
  public void testOnlineSwarFloodingDetection_distinctHashProbeChain() {
    // Tier 1 (expectedSize = 200 -> 32 groups, maxProbes = 20): 20 * 8 + 1 = 161 distinct keys all
    // landing in group 0 mod 32 with <= 2 keys per h2 tag (so MAX_TAG_MATCHES = 12 never trips)
    // exceed maxProbes during insertTier1 and trigger online fallbackToJdk.
    ImmutableSet.Builder<CraftedHash> tier1Builder = ImmutableSet.builderWithExpectedSize(200);
    int[] tier1H2Counts = new int[128];
    int candidate = 0;
    CraftedHash lastTier1 = new CraftedHash(0);
    for (int added = 0; added < 161; ) {
      int h = candidate++;
      int smeared = Hashing.smear(h);
      int h2Bucket = SwarTables.h2(smeared) - 0x80;
      if ((smeared & 31) == 0 && tier1H2Counts[h2Bucket] < 2) {
        tier1H2Counts[h2Bucket]++;
        lastTier1 = new CraftedHash(h);
        tier1Builder.add(lastTier1);
        added++;
      }
    }
    ImmutableSet<CraftedHash> tier1Set = tier1Builder.build();
    assertThat(tier1Set).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(tier1Set).hasSize(161);
    assertThat(tier1Set).contains(lastTier1);

    // Tier 2 (expectedSize = 300 -> 64 groups, maxProbes = 24): 24 * 8 + 1 = 193 distinct keys all
    // landing in group 0 mod 64 with <= 2 keys per h2 tag exceed maxProbes during insertLargeTable
    // and trigger online fallbackToJdk.
    ImmutableSet.Builder<CraftedHash> tier2Builder = ImmutableSet.builderWithExpectedSize(300);
    int[] tier2H2Counts = new int[128];
    CraftedHash lastTier2 = new CraftedHash(0);
    for (int added = 0; added < 193; ) {
      int h = candidate++;
      int smeared = Hashing.smear(h);
      int h2Bucket = SwarTables.h2(smeared) - 0x80;
      if ((smeared & 63) == 0 && tier2H2Counts[h2Bucket] < 2) {
        tier2H2Counts[h2Bucket]++;
        lastTier2 = new CraftedHash(h);
        tier2Builder.add(lastTier2);
        added++;
      }
    }
    ImmutableSet<CraftedHash> tier2Set = tier2Builder.build();
    assertThat(tier2Set).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(tier2Set).hasSize(193);
    assertThat(tier2Set).contains(lastTier2);
  }

  @J2ktIncompatible
  @GwtIncompatible // JdkBackedImmutableSet
  public void testOversizedShrinkSwarFloodingDetection() {
    // expectedSize = 4_000 allocates 1024 groups (Tier 2). Insert 161 elements (targetGroups = 32,
    // maxProbes = 20) with <= 2 per h2 tag distributed across 21 distinct groups `32 * k` in the
    // 1024-group table (<= 8 per group so every online insert lands in step == 0), all aliasing to
    // group 0 mod 32 when review() shrinks the table via rebuildSwissTable.
    ImmutableSet.Builder<CraftedHash> builder = ImmutableSet.builderWithExpectedSize(4_000);
    int[] h2Counts = new int[128];
    int candidate = 0;
    CraftedHash last = new CraftedHash(0);
    for (int bucket = 0; bucket < 21; bucket++) {
      int countInBucket = (bucket < 20) ? 8 : 1;
      int targetGroup1024 = bucket * 32;
      int found = 0;
      while (found < countInBucket) {
        int h = candidate++;
        int smeared = Hashing.smear(h);
        int h2Bucket = SwarTables.h2(smeared) - 0x80;
        if ((smeared & 1023) == targetGroup1024 && h2Counts[h2Bucket] < 2) {
          h2Counts[h2Bucket]++;
          last = new CraftedHash(h);
          builder.add(last);
          found++;
        }
      }
    }
    ImmutableSet<CraftedHash> built = builder.build();
    assertThat(built).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(built).hasSize(161);
    assertThat(built).contains(last);
  }

  @J2ktIncompatible
  @GwtIncompatible // JdkBackedImmutableSet
  public void testOversizedShrinkSwarTagMatchFloodingDetection() {
    // expectedSize = 4_000 allocates 1024 groups (Tier 2). Place distinct elements with identical
    // h2 tag (0x80) into distinct even groups `32 * k` mod 1024 (zero tag matches during online
    // insertion), all aliasing to group 0 mod 2 when review() shrinks via rebuildSwissTable.
    int candidate = 0;
    CraftedHash[] crafted = new CraftedHash[13];
    for (int k = 0; k < 13; k++) {
      int targetGroup1024 = k * 32;
      while (true) {
        int h = candidate++;
        int smeared = Hashing.smear(h);
        if ((smeared & 1023) == targetGroup1024 && SwarTables.h2(smeared) == 0x80) {
          crafted[k] = new CraftedHash(h);
          break;
        }
      }
    }

    // 12 such elements shrink cleanly via rebuildSwissTable into RegularImmutableSet.
    ImmutableSet.Builder<CraftedHash> twelveBuilder = ImmutableSet.builderWithExpectedSize(4_000);
    for (int k = 0; k < 12; k++) {
      twelveBuilder.add(crafted[k]);
    }
    ImmutableSet<CraftedHash> twelveSet = twelveBuilder.build();
    assertThat(twelveSet).isInstanceOf(RegularImmutableSet.class);
    assertThat(twelveSet).hasSize(12);

    // 13 such elements land in 13 distinct groups mod 1024 (zero online tag matches), then alias
    // to group 0 mod 2 when review() shrinks via rebuildSwissTable, tripping MAX_TAG_MATCHES.
    ImmutableSet.Builder<CraftedHash> thirteenBuilder = ImmutableSet.builderWithExpectedSize(4_000);
    for (int k = 0; k < 13; k++) {
      thirteenBuilder.add(crafted[k]);
    }
    ImmutableSet<CraftedHash> thirteenSet = thirteenBuilder.build();
    assertThat(thirteenSet).isInstanceOf(JdkBackedImmutableSet.class);
    assertThat(thirteenSet).hasSize(13);
    assertThat(thirteenSet).contains(crafted[12]);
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

  public void testBuilder_singletonFastPathPreservesFirstAndReuses() {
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

    ImmutableSet<String> twoElements = builder.add("b").build();
    assertThat(twoElements).containsExactly("a", "b").inOrder();
    assertSame(first, twoElements.iterator().next());
    assertThat(singleton).containsExactly("a");
  }

  public void testBuilder_combineEmptyAndSingleton() {
    ImmutableSet.Builder<String> empty = ImmutableSet.builder();
    ImmutableSet.Builder<String> singleton = ImmutableSet.<String>builder().add("a");
    ImmutableSet.Builder<String> target = ImmutableSet.builder();

    target.combine(empty);
    assertThat(target.build()).isEmpty();

    target.combine(singleton);
    ImmutableSet<String> afterSingleton = target.build();
    assertThat(afterSingleton).containsExactly("a");

    target.combine(ImmutableSet.<String>builder().add("b").add("c"));
    assertThat(target.build()).containsExactly("a", "b", "c").inOrder();
    assertThat(afterSingleton).containsExactly("a");
  }

  @GwtIncompatible // Builder.forceJdk
  public void testBuilder_forceJdkAtZeroAndOneElement() {
    ImmutableSet.Builder<String> emptyJdk = ImmutableSet.builder();
    emptyJdk.forceJdk();
    assertThat(emptyJdk.build()).isEmpty();
    assertThat(emptyJdk.add("x").build()).containsExactly("x");
    assertThat(emptyJdk.add("y").build()).containsExactly("x", "y").inOrder();

    ImmutableSet.Builder<String> singleJdk =
        ImmutableSet.<String>builderWithExpectedSize(6).add("a");
    singleJdk.forceJdk();
    ImmutableSet<String> singleton = singleJdk.build();
    assertThat(singleton).containsExactly("a");

    ImmutableSet.Builder<String> combined = ImmutableSet.<String>builder().combine(singleJdk);
    assertThat(combined.build()).containsExactly("a");

    ImmutableSet<String> two = singleJdk.add("b").build();
    assertThat(two).containsExactly("a", "b").inOrder();
    assertThat(singleton).containsExactly("a");
  }
}
