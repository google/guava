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

import static com.google.common.base.Preconditions.checkNotNull;
import static java.lang.System.arraycopy;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.annotations.VisibleForTesting;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/**
 * Implementation of {@link ImmutableSet} with zero or two or more elements.
 *
 * <p>Three compact storage modes share this single class so {@link ImmutableSet#contains} call
 * sites that mix {@link SingletonImmutableSet} and {@code RegularImmutableSet} stay bimorphic:
 *
 * <ol>
 *   <li>Inline mode ({@code elements.length <= 8}, {@code table == null}): up to 8 occupied {@code
 *       h2} control bytes sit directly in {@code inlineTags}, avoiding any secondary table
 *       allocation or cache miss.
 *   <li>Tier-1 {@code byte[]} linear-probing mode ({@code 9 <= elements.length <= 255}, {@code
 *       table instanceof byte[]}): managed by {@link LinearTables}.
 *   <li>Tiers 2–4 interleaved SWAR {@code long[]} mode ({@code elements.length >= 256}, {@code
 *       table instanceof long[]}): 8-slot groups (not restricted to powers of two) shrunk when
 *       stride decreases or groups exceed {@code 4/3x} target and probed with linear group steps
 *       via {@link SwarTables}.
 * </ol>
 *
 * <p>Omitting {@code CachingAsList} keeps {@code RegularImmutableSet} to four fields (32 bytes with
 * compressed oops).
 *
 * @author Kevin Bourrillion
 */
@GwtIncompatible
@SuppressWarnings("serial") // uses writeReplace(), not default serialization
final class RegularImmutableSet<E> extends ImmutableSet<E> {
  private static final Object[] EMPTY_ARRAY = new Object[0];
  static final RegularImmutableSet<Object> EMPTY =
      new RegularImmutableSet<>(EMPTY_ARRAY, /* hashCode= */ 0, /* inlineTags= */ 0L);

  private final transient Object[] elements;

  /**
   * Backing hash index: {@code null} for {@link #EMPTY} or inline mode ({@code elements.length <=
   * 8}), {@code byte[]} ({@link LinearTables}) for {@code 9 <= elements.length <= 255}, or
   * interleaved SWAR {@code long[]} ({@link SwarTables}) for {@code elements.length >= 256}.
   */
  @VisibleForTesting final transient @Nullable Object table;

  private final transient int hashCode;

  /**
   * Packed {@code h2} control bytes (one per element, each with bit 7 set, so always nonzero) for
   * inline mode ({@code table == null}, {@code 2 <= elements.length <= 8}), or {@code 0L} for
   * {@link #EMPTY} and table-backed sets ({@code table != null}).
   *
   * <p>When {@code table == null}, {@code inlineTags == 0L} holds if and only if this set is empty
   * ({@link #EMPTY}), letting {@link #contains} immediately return {@code false} before calling
   * {@code target.hashCode()}.
   */
  private final transient long inlineTags;

  /** Creates an inline ({@code elements.length <= 8}) or {@link #EMPTY} set. */
  RegularImmutableSet(Object[] elements, int hashCode, long inlineTags) {
    this.elements = elements;
    this.table = null;
    this.hashCode = hashCode;
    this.inlineTags = inlineTags;
  }

  /** Creates a table-backed ({@code elements.length >= 9}) set. */
  RegularImmutableSet(Object[] elements, int hashCode, Object table) {
    this.elements = elements;
    this.table = table;
    this.hashCode = hashCode;
    this.inlineTags = 0L;
  }

  /*
   * contains() probes only the first candidate of inline SWAR (2 <= n <= 8) and Tier-1 byte[]
   * (9 <= n <= 255) sets, loop-free with a single hashCode() and Object.equals() site; collisions
   * and Tiers 2..4 (n >= 256) delegate to containsSlow() so contains() stays small enough for
   * HotSpot C2 to inline (and devirtualize String.equals) at callers.
   */
  @Override
  public boolean contains(@Nullable Object target) {
    Object table = this.table;
    if (target == null || (table == null && inlineTags == 0L)) {
      return false;
    }
    int smearedHash = Hashing.smear(target.hashCode());
    int elementIndex;
    long state;
    if (table == null) {
      long matchMask =
          SwarTables.matchTags(inlineTags, SwarTables.broadcastTag(SwarTables.h2(smearedHash)));
      if (matchMask == 0L) {
        return false;
      }
      elementIndex = SwarTables.firstLane(matchMask);
      state = matchMask & (matchMask - 1);
    } else if (table instanceof byte[]) {
      byte[] byteTable = (byte[]) table;
      int pos = smearedHash & (byteTable.length - 1);
      elementIndex = (byteTable[pos] & 0xFF) - 1;
      if (elementIndex < 0) {
        return false;
      }
      // pos >= 0, so state > 0; a miss below always continues linear probing in containsSlow().
      state = pos + 1L;
    } else {
      return containsSlow(target, smearedHash);
    }
    if (elements[elementIndex].equals(target)) {
      return true;
    }
    return state != 0L && containsSlow(target, state);
  }

  /**
   * Continues a lookup after a first-probe miss: {@code state} is the remaining inline SWAR tag
   * matches ({@code table == null}), the next byte[] probe position ({@code table instanceof
   * byte[]}), or the smeared hash for a Tier 2..4 {@code long[]} table.
   */
  private boolean containsSlow(Object target, long state) {
    Object tableObject = this.table;
    Object[] elements = this.elements;
    if (tableObject instanceof byte[]) {
      byte[] byteTable = (byte[]) tableObject;
      int mask = byteTable.length - 1;
      for (int i = (int) state & mask; ; i = (i + 1) & mask) {
        int elementIndex = (byteTable[i] & 0xFF) - 1;
        if (elementIndex < 0) {
          return false;
        } else if (elements[elementIndex].equals(target)) {
          return true;
        }
      }
    } else if (tableObject == null) {
      // Inline mode (elements.length <= 8): `state` holds the remaining h2 tag-match mask.
      long matchMask = state;
      do {
        if (elements[SwarTables.firstLane(matchMask)].equals(target)) {
          return true;
        }
        matchMask &= matchMask - 1;
      } while (matchMask != 0L);
      return false;
    } else {
      long[] table = (long[]) tableObject;
      int smearedHash = (int) state;
      int n = elements.length;
      long broadcastTag = SwarTables.broadcastTag(SwarTables.h2(smearedHash));
      if (n <= SwarTables.SWAR16_MAX_SIZE) {
        int numGroups = table.length / SwarTables.STRIDE_16;
        int groupBase = SwarTables.fastRange(smearedHash, numGroups) * SwarTables.STRIDE_16;
        while (true) {
          long groupTags = table[groupBase];
          for (long matchMask = SwarTables.matchTags(groupTags, broadcastTag);
              matchMask != 0L;
              matchMask &= matchMask - 1) {
            int elementIndex =
                SwarTables.read16BitIndex(table, groupBase, SwarTables.firstLane(matchMask));
            if (elements[elementIndex].equals(target)) {
              return true;
            }
          }
          if (SwarTables.hasEmptyLane(groupTags)) {
            return false;
          }
          groupBase += SwarTables.STRIDE_16;
          if (groupBase == table.length) {
            groupBase = 0;
          }
        }
      } else if (n <= SwarTables.SWAR24_MAX_SIZE) {
        int numGroups = table.length / SwarTables.STRIDE_24;
        int groupBase = SwarTables.fastRange(smearedHash, numGroups) * SwarTables.STRIDE_24;
        while (true) {
          long groupTags = table[groupBase];
          for (long matchMask = SwarTables.matchTags(groupTags, broadcastTag);
              matchMask != 0L;
              matchMask &= matchMask - 1) {
            int elementIndex =
                SwarTables.read24BitIndex(table, groupBase, SwarTables.firstLane(matchMask));
            if (elements[elementIndex].equals(target)) {
              return true;
            }
          }
          if (SwarTables.hasEmptyLane(groupTags)) {
            return false;
          }
          groupBase += SwarTables.STRIDE_24;
          if (groupBase == table.length) {
            groupBase = 0;
          }
        }
      } else {
        int numGroups = table.length / SwarTables.STRIDE_32;
        int groupBase = SwarTables.fastRange(smearedHash, numGroups) * SwarTables.STRIDE_32;
        while (true) {
          long groupTags = table[groupBase];
          for (long matchMask = SwarTables.matchTags(groupTags, broadcastTag);
              matchMask != 0L;
              matchMask &= matchMask - 1) {
            int elementIndex =
                SwarTables.read32BitIndex(table, groupBase, SwarTables.firstLane(matchMask));
            if (elements[elementIndex].equals(target)) {
              return true;
            }
          }
          if (SwarTables.hasEmptyLane(groupTags)) {
            return false;
          }
          groupBase += SwarTables.STRIDE_32;
          if (groupBase == table.length) {
            groupBase = 0;
          }
        }
      }
    }
  }

  @Override
  public int size() {
    return elements.length;
  }

  // We're careful to put only E instances into the array in the mainline.
  // (In the backport, we don't need this suppression, but we keep it to minimize diffs.)
  @SuppressWarnings({"unchecked", "UnnecessaryJavacSuppressWarnings"})
  @Override
  public UnmodifiableIterator<E> iterator() {
    return (UnmodifiableIterator<E>) Iterators.forArray(elements);
  }

  @Override
  @SuppressWarnings("unchecked") // elements contains only E instances
  public void forEach(Consumer<? super E> action) {
    checkNotNull(action);
    for (Object element : elements) {
      action.accept((E) element);
    }
  }

  @Override
  public Spliterator<E> spliterator() {
    return Spliterators.spliterator(elements, SPLITERATOR_CHARACTERISTICS);
  }

  @Override
  Object[] internalArray() {
    return elements;
  }

  @Override
  int internalArrayStart() {
    return 0;
  }

  @Override
  int internalArrayEnd() {
    return elements.length;
  }

  @Override
  int copyIntoArray(@Nullable Object[] dst, int offset) {
    arraycopy(elements, 0, dst, offset, elements.length);
    return offset + elements.length;
  }

  @Override
  public ImmutableList<E> asList() {
    return (elements.length == 0)
        ? ImmutableList.of()
        : new RegularImmutableAsList<>(this, elements);
  }

  @Override
  boolean isPartialView() {
    return false;
  }

  @Override
  public int hashCode() {
    return hashCode;
  }

  @Override
  boolean isHashCodeFast() {
    return true;
  }

  // redeclare to help optimizers with b/310253115
  @SuppressWarnings("RedundantOverride")
  @Override
  @J2ktIncompatible
    Object writeReplace() {
    return super.writeReplace();
  }
}
