/*
 * Copyright (C) 2008 The Guava Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */

package com.google.common.primitives;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkElementIndex;
import static com.google.common.base.Preconditions.checkNotNull;
import static com.google.common.base.Preconditions.checkPositionIndexes;
import static java.lang.Math.floorMod;
import static java.lang.System.arraycopy;
import static java.util.Collections.emptyList;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.errorprone.annotations.InlineMe;
import com.google.errorprone.annotations.InlineMeValidationDisabled;
import com.google.j2objc.annotations.J2ObjCIncompatible;
import java.io.Serializable;
import java.util.AbstractList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.RandomAccess;
import org.jspecify.annotations.Nullable;

/**
 * Static utility methods pertaining to {@code byte} primitives, that are not already found in
 * either {@link Byte} or {@link Arrays}, <i>and interpret bytes as neither signed nor unsigned</i>.
 * The methods which specifically treat bytes as signed or unsigned are found in {@link SignedBytes}
 * and {@link UnsignedBytes}.
 *
 * <p>See the Guava User Guide article on <a
 * href="https://github.com/google/guava/wiki/PrimitivesExplained">primitive utilities</a>.
 *
 * @author Kevin Bourrillion
 * @since 1.0
 */
// TODO(kevinb): how to prevent warning on UnsignedBytes when building GWT
// javadoc?
@GwtCompatible
public final class Bytes {
  private Bytes() {}

  /**
   * Returns a hash code for {@code value}; obsolete alternative to {@link Byte#hashCode(byte)}.
   *
   * @param value a primitive {@code byte} value
   * @return a hash code for the value
   */
  @InlineMe(replacement = "Byte.hashCode(value)")
  @InlineMeValidationDisabled(
      "The hash code of a byte is the int version of the byte itself, so it's simplest to return"
          + " that.")
  public static int hashCode(byte value) {
    return value;
  }

  /**
   * Returns {@code true} if {@code target} is present as an element anywhere in {@code array}.
   *
   * @param array an array of {@code byte} values, possibly empty
   * @param target a primitive {@code byte} value
   * @return {@code true} if {@code array[i] == target} for some value of {@code i}
   */
  public static boolean contains(byte[] array, byte target) {
    for (byte value : array) {
      if (value == target) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns the index of the first appearance of the value {@code target} in {@code array}.
   *
   * @param array an array of {@code byte} values, possibly empty
   * @param target a primitive {@code byte} value
   * @return the least index {@code i} for which {@code array[i] == target}, or {@code -1} if no
   *     such index exists.
   */
  public static int indexOf(byte[] array, byte target) {
    return indexOf(array, target, 0, array.length);
  }

  /**
   * Returns the index of the first appearance of the value {@code target} in {@code array} between
   * {@code fromIndex} inclusive and {@code toIndex} exclusive.
   *
   * @return the least index {@code i} in {@code [fromIndex, toIndex)} for which {@code array[i] ==
   *     target}, or {@code -1} if no such index exists.
   * @throws IndexOutOfBoundsException if {@code fromIndex < 0}, {@code toIndex > array.length}, or
   *     {@code fromIndex > toIndex}
   * @since NEXT
   */
  public static int indexOf(byte[] array, byte target, int fromIndex, int toIndex) {
    checkNotNull(array);
    checkPositionIndexes(fromIndex, toIndex, array.length);
    return indexOfByte(array, target, fromIndex, toIndex);
  }

  /**
   * Returns the start position of the first occurrence of the specified {@code target} within
   * {@code array}, or {@code -1} if there is no such occurrence.
   *
   * <p>More formally, returns the lowest index {@code i} such that {@code Arrays.copyOfRange(array,
   * i, i + target.length)} contains exactly the same elements as {@code target}.
   *
   * <p>This method runs in worst-case {@code O(array.length + target.length)} time and {@code O(1)}
   * auxiliary space.
   *
   * @param array the array to search for the sequence {@code target}
   * @param target the array to search for as a sub-sequence of {@code array}
   */
  public static int indexOf(byte[] array, byte[] target) {
    return indexOf(array, target, 0, array.length);
  }

  /**
   * Returns the start position of the first occurrence of the specified {@code target} within
   * {@code array} between {@code fromIndex} inclusive and {@code toIndex} exclusive, or {@code -1}
   * if there is no such occurrence.
   *
   * <p>More formally, returns the lowest index {@code i} such that {@code i >= fromIndex}, {@code i
   * + target.length <= toIndex}, and {@code Arrays.copyOfRange(array, i, i + target.length)}
   * contains exactly the same elements as {@code target}.
   *
   * <p>This method runs in worst-case {@code O((toIndex - fromIndex) + target.length)} time and
   * {@code O(1)} auxiliary space.
   *
   * @throws IndexOutOfBoundsException if {@code fromIndex < 0}, {@code toIndex > array.length}, or
   *     {@code fromIndex > toIndex}
   * @since NEXT
   */
  public static int indexOf(byte[] array, byte[] target, int fromIndex, int toIndex) {
    checkNotNull(array, "array");
    checkNotNull(target, "target");
    checkPositionIndexes(fromIndex, toIndex, array.length);
    int m = target.length;
    if (m == 0) {
      return fromIndex;
    } else if (m > SHORT_NEEDLE_MAX_LENGTH || (toIndex - fromIndex) - m >= LARGE_SEARCH_THRESHOLD) {
      return indexOfArrayLarge(array, target, fromIndex, toIndex);
    }
    outer:
    for (int i = fromIndex; i < toIndex - m + 1; i++) {
      for (int j = 0; j < m; j++) {
        if (array[i + j] != target[j]) {
          continue outer;
        }
      }
      return i;
    }
    return -1;
  }

  /**
   * Returns the index of the last appearance of the value {@code target} in {@code array}.
   *
   * @param array an array of {@code byte} values, possibly empty
   * @param target a primitive {@code byte} value
   * @return the greatest index {@code i} for which {@code array[i] == target}, or {@code -1} if no
   *     such index exists.
   */
  public static int lastIndexOf(byte[] array, byte target) {
    return lastIndexOf(array, target, 0, array.length);
  }

  /**
   * Returns the index of the last appearance of the value {@code target} in {@code array} between
   * {@code fromIndex} inclusive and {@code toIndex} exclusive.
   *
   * @return the greatest index {@code i} in {@code [fromIndex, toIndex)} for which {@code array[i]
   *     == target}, or {@code -1} if no such index exists.
   * @throws IndexOutOfBoundsException if {@code fromIndex < 0}, {@code toIndex > array.length}, or
   *     {@code fromIndex > toIndex}
   * @since NEXT
   */
  public static int lastIndexOf(byte[] array, byte target, int fromIndex, int toIndex) {
    checkNotNull(array);
    checkPositionIndexes(fromIndex, toIndex, array.length);
    for (int i = toIndex - 1; i >= fromIndex; i--) {
      if (array[i] == target) {
        return i;
      }
    }
    return -1;
  }

  /**
   * Returns the values from each provided array combined into a single array. For example, {@code
   * concat(new byte[] {a, b}, new byte[] {}, new byte[] {c}} returns the array {@code {a, b, c}}.
   *
   * @param arrays zero or more {@code byte} arrays
   * @return a single array containing all the values from the source arrays, in order
   * @throws IllegalArgumentException if the total number of elements in {@code arrays} does not fit
   *     in an {@code int}
   */
  public static byte[] concat(byte[]... arrays) {
    long length = 0;
    for (byte[] array : arrays) {
      length += array.length;
    }
    byte[] result = new byte[checkNoOverflow(length)];
    int pos = 0;
    for (byte[] array : arrays) {
      arraycopy(array, 0, result, pos, array.length);
      pos += array.length;
    }
    return result;
  }

  private static int checkNoOverflow(long result) {
    checkArgument(
        result == (int) result,
        "the total number of elements (%s) in the arrays must fit in an int",
        result);
    return (int) result;
  }

  /**
   * Returns an array containing the same values as {@code array}, but guaranteed to be of a
   * specified minimum length. If {@code array} already has a length of at least {@code minLength},
   * it is returned directly. Otherwise, a new array of size {@code minLength + padding} is
   * returned, containing the values of {@code array}, and zeroes in the remaining places.
   *
   * @param array the source array
   * @param minLength the minimum length the returned array must guarantee
   * @param padding an extra amount to "grow" the array by if growth is necessary
   * @throws IllegalArgumentException if {@code minLength} or {@code padding} is negative
   * @return an array containing the values of {@code array}, with guaranteed minimum length {@code
   *     minLength}
   */
  public static byte[] ensureCapacity(byte[] array, int minLength, int padding) {
    checkArgument(minLength >= 0, "Invalid minLength: %s", minLength);
    checkArgument(padding >= 0, "Invalid padding: %s", padding);
    return (array.length < minLength) ? Arrays.copyOf(array, minLength + padding) : array;
  }

  /**
   * Returns an array containing each value of {@code collection}, converted to a {@code byte} value
   * in the manner of {@link Number#byteValue}.
   *
   * <p>Elements are copied from the argument collection as if by {@code collection.toArray()}.
   * Calling this method is as thread-safe as calling that method.
   *
   * @param collection a collection of {@code Number} instances
   * @return an array containing the same values as {@code collection}, in the same order, converted
   *     to primitives
   * @throws NullPointerException if {@code collection} or any of its elements is null
   * @since 1.0 (parameter was {@code Collection<Byte>} before 12.0)
   */
  public static byte[] toArray(Collection<? extends Number> collection) {
    if (collection instanceof ByteArrayAsList) {
      return ((ByteArrayAsList) collection).toByteArray();
    }

    Object[] boxedArray = collection.toArray();
    int len = boxedArray.length;
    byte[] array = new byte[len];
    for (int i = 0; i < len; i++) {
      // checkNotNull for GWT (do not optimize)
      array[i] = ((Number) checkNotNull(boxedArray[i])).byteValue();
    }
    return array;
  }

  /**
   * Returns a fixed-size list backed by the specified array, similar to {@link
   * Arrays#asList(Object[])}. The list supports {@link List#set(int, Object)}, but any attempt to
   * set a value to {@code null} will result in a {@link NullPointerException}.
   *
   * <p>The returned list maintains the values, but not the identities, of {@code Byte} objects
   * written to or read from it. For example, whether {@code list.get(0) == list.get(0)} is true for
   * the returned list is unspecified.
   *
   * <p>The returned list is serializable.
   *
   * @param backingArray the array to back the list
   * @return a list view of the array
   */
  public static List<Byte> asList(byte... backingArray) {
    if (backingArray.length == 0) {
      return emptyList();
    }
    return new ByteArrayAsList(backingArray);
  }

  private static final class ByteArrayAsList extends AbstractList<Byte>
      implements RandomAccess, Serializable {
    final byte[] array;
    final int start;
    final int end;

    ByteArrayAsList(byte[] array) {
      this(array, 0, array.length);
    }

    ByteArrayAsList(byte[] array, int start, int end) {
      this.array = array;
      this.start = start;
      this.end = end;
    }

    @Override
    public int size() {
      return end - start;
    }

    @Override
    public boolean isEmpty() {
      return false;
    }

    @Override
    public Byte get(int index) {
      checkElementIndex(index, size());
      return array[start + index];
    }

    @Override
    public boolean contains(@Nullable Object target) {
      // Overridden to prevent a ton of boxing
      return (target instanceof Byte) && Bytes.indexOf(array, (Byte) target, start, end) != -1;
    }

    @Override
    public int indexOf(@Nullable Object target) {
      // Overridden to prevent a ton of boxing
      if (target instanceof Byte) {
        int i = Bytes.indexOf(array, (Byte) target, start, end);
        if (i >= 0) {
          return i - start;
        }
      }
      return -1;
    }

    @Override
    public int lastIndexOf(@Nullable Object target) {
      // Overridden to prevent a ton of boxing
      if (target instanceof Byte) {
        int i = Bytes.lastIndexOf(array, (Byte) target, start, end);
        if (i >= 0) {
          return i - start;
        }
      }
      return -1;
    }

    @Override
    public Byte set(int index, Byte element) {
      checkElementIndex(index, size());
      byte oldValue = array[start + index];
      // checkNotNull for GWT (do not optimize)
      array[start + index] = checkNotNull(element);
      return oldValue;
    }

    @Override
    public List<Byte> subList(int fromIndex, int toIndex) {
      int size = size();
      checkPositionIndexes(fromIndex, toIndex, size);
      if (fromIndex == toIndex) {
        return emptyList();
      }
      return new ByteArrayAsList(array, start + fromIndex, start + toIndex);
    }

    @Override
    public boolean equals(@Nullable Object object) {
      if (object == this) {
        return true;
      }
      if (object instanceof ByteArrayAsList) {
        ByteArrayAsList that = (ByteArrayAsList) object;
        int size = size();
        if (that.size() != size) {
          return false;
        }
        for (int i = 0; i < size; i++) {
          if (array[start + i] != that.array[that.start + i]) {
            return false;
          }
        }
        return true;
      }
      return super.equals(object);
    }

    @Override
    public int hashCode() {
      int result = 1;
      for (int i = start; i < end; i++) {
        result = 31 * result + Byte.hashCode(array[i]);
      }
      return result;
    }

    @Override
    public String toString() {
      StringBuilder builder = new StringBuilder(size() * 5);
      builder.append('[').append(array[start]);
      for (int i = start + 1; i < end; i++) {
        builder.append(", ").append(array[i]);
      }
      return builder.append(']').toString();
    }

    byte[] toByteArray() {
      return Arrays.copyOfRange(array, start, end);
    }

    @GwtIncompatible @J2ktIncompatible private static final long serialVersionUID = 0;
  }

  /**
   * Reverses the elements of {@code array}. This is equivalent to {@code
   * Collections.reverse(Bytes.asList(array))}, but is likely to be more efficient.
   *
   * @since 23.1
   */
  public static void reverse(byte[] array) {
    checkNotNull(array);
    reverse(array, 0, array.length);
  }

  /**
   * Reverses the elements of {@code array} between {@code fromIndex} inclusive and {@code toIndex}
   * exclusive. This is equivalent to {@code
   * Collections.reverse(Bytes.asList(array).subList(fromIndex, toIndex))}, but is likely to be more
   * efficient.
   *
   * @throws IndexOutOfBoundsException if {@code fromIndex < 0}, {@code toIndex > array.length}, or
   *     {@code toIndex > fromIndex}
   * @since 23.1
   */
  public static void reverse(byte[] array, int fromIndex, int toIndex) {
    checkNotNull(array);
    checkPositionIndexes(fromIndex, toIndex, array.length);
    for (int i = fromIndex, j = toIndex - 1; i < j; i++, j--) {
      byte tmp = array[i];
      array[i] = array[j];
      array[j] = tmp;
    }
  }

  /**
   * Performs a right rotation of {@code array} of "distance" places, so that the first element is
   * moved to index "distance", and the element at index {@code i} ends up at index {@code (distance
   * + i) mod array.length}. This is equivalent to {@code Collections.rotate(Bytes.asList(array),
   * distance)}, but is somewhat faster.
   *
   * <p>The provided "distance" may be negative, which will rotate left.
   *
   * @since 32.0.0
   */
  public static void rotate(byte[] array, int distance) {
    rotate(array, distance, 0, array.length);
  }

  /**
   * Performs a right rotation of {@code array} between {@code fromIndex} inclusive and {@code
   * toIndex} exclusive. This is equivalent to {@code
   * Collections.rotate(Bytes.asList(array).subList(fromIndex, toIndex), distance)}, but is somewhat
   * faster.
   *
   * <p>The provided "distance" may be negative, which will rotate left.
   *
   * @throws IndexOutOfBoundsException if {@code fromIndex < 0}, {@code toIndex > array.length}, or
   *     {@code toIndex > fromIndex}
   * @since 32.0.0
   */
  public static void rotate(byte[] array, int distance, int fromIndex, int toIndex) {
    // See Ints.rotate for more details about possible algorithms here.
    checkNotNull(array);
    checkPositionIndexes(fromIndex, toIndex, array.length);
    int length = toIndex - fromIndex;
    if (length <= 1) {
      return;
    }

    // Map the given distance to an equivalent, non-negative value less than "length".
    distance = floorMod(distance, length);
    if (distance == 0) {
      return;
    }
    // The current index of what will become the first element of the rotated section.
    int newFirstIndex = toIndex - distance;

    reverse(array, fromIndex, newFirstIndex);
    reverse(array, newFirstIndex, toIndex);
    reverse(array, fromIndex, toIndex);
  }

  /*
   * Substring search helpers.
   *
   * Short array searches (m <= 16, up to 256 candidate start positions so (toIndex - fromIndex) - m <
   * 256) run a compact inlineable nested loop directly in indexOf (bounded O(1) work so HotSpot C2
   * stays under InlineSmallCode). Larger array searches dispatch directly to Two-Way + BMH when
   * m >= 8 and limit - fromIndex >= max(m, 512), and otherwise scan for target[0] via indexOfByte
   * and escalate to Two-Way + BMH under an amortized linear work budget, guaranteeing O(n + m)
   * worst-case time and O(1) auxiliary space.
   */

  private static final int SHORT_NEEDLE_MAX_LENGTH = 16;
  private static final int LARGE_SEARCH_THRESHOLD = 256;

  private static final int ESCALATE_BUDGET = 256;
  private static final int PAIR_HIT_COST = 8;
  private static final int TWO_WAY_DIRECT_NEEDLE_LENGTH = 8;
  private static final int TWO_WAY_DIRECT_MIN_REMAINING = 512;
  private static final int BMH_MAX_SHIFT = 255;

  private static int indexOfByte(byte[] array, byte target, int fromIndex, int toIndex) {
    for (int i = fromIndex; i < toIndex; i++) {
      if (array[i] == target) {
        return i;
      }
    }
    return -1;
  }

  private static int indexOfArrayLarge(byte[] array, byte[] target, int fromIndex, int toIndex) {
    int m = target.length;
    if (m == 1) {
      return indexOfByte(array, target[0], fromIndex, toIndex);
    }
    int limit = toIndex - m;
    if (limit < fromIndex) {
      return -1;
    }
    if (m >= TWO_WAY_DIRECT_NEEDLE_LENGTH
        && limit - fromIndex >= Math.max(m, TWO_WAY_DIRECT_MIN_REMAINING)) {
      return findTwoWay(array, target, fromIndex, toIndex);
    }

    byte first = target[0];
    int lastOff = m - 1;
    byte last = target[lastOff];
    int i = fromIndex;
    long badWork = 0;
    while (true) {
      int match = indexOfByte(array, first, i, limit + 1);
      if (match < 0) {
        return -1;
      }
      badWork += PAIR_HIT_COST;
      if (array[match + lastOff] == last) {
        if (rangeEquals(array, match + 1, target, 1, m - 2)) {
          return match;
        }
        badWork += m - 2;
      }
      if (match == limit) {
        return -1;
      } else if (badWork > (match - fromIndex) + (long) ESCALATE_BUDGET) {
        return findTwoWay(array, target, match + 1, toIndex);
      }
      i = match + 1;
    }
  }

  /**
   * Crochemore-Perrin Two-Way substring search accelerated with a 256-byte ({@code O(1)})
   * Boyer-Moore-Horspool bad-character shift table, guaranteeing worst-case {@code O((toIndex -
   * fromIndex) + target.length)} time and {@code O(1)} auxiliary space.
   *
   * <p>Preconditions: {@code target.length >= 2} and {@code fromIndex <= toIndex - target.length}.
   */
  private static int findTwoWay(byte[] array, byte[] target, int fromIndex, int toIndex) {
    int m = target.length;
    int lastOff = m - 1;
    int limit = toIndex - m;

    // Build 256-byte BMH bad-character shift table with 0 sentinel for target[m - 1].
    int defaultShift = Math.min(m, BMH_MAX_SHIFT);
    byte[] shift = new byte[256];
    Arrays.fill(shift, (byte) defaultShift);
    int scanStart = lastOff - Math.min(lastOff, BMH_MAX_SHIFT - 1);
    for (int i = scanStart; i < lastOff; i++) {
      shift[target[i] & 0xFF] = (byte) (lastOff - i);
    }
    shift[target[lastOff] & 0xFF] = 0;

    // Crochemore-Perrin critical factorization.
    long s1 = maximalSuffix(target, /* reverseOrder= */ false);
    long s2 = maximalSuffix(target, /* reverseOrder= */ true);
    long factor = ((int) (s1 >>> 32) > (int) (s2 >>> 32)) ? s1 : s2;
    int c = (int) (factor >>> 32);
    int p = (int) factor;
    boolean periodic = rangeEquals(target, 0, target, p, c);
    int twShift = periodic ? p : Math.max(c, m - c) + 1;

    int memory = 0;
    int j = fromIndex;
    while (j <= limit) {
      int skip = shift[array[j + lastOff] & 0xFF] & 0xFF;
      if (skip > 0) {
        // When memory > 0, target has period m - memory and array[j..j+memory) matches
        // target[0..memory). Any match at j + d (0 < d < memory) would force array[j + m - 1] ==
        // target[m - 1], contradicting skip > 0; jumping by max(skip, memory) is safe and O(n).
        j += Math.max(skip, memory);
        memory = 0;
        continue;
      }

      // Byte at m - 1 matched; verify right half [max(c, memory), m - 1).
      int start = Math.max(c, memory);
      int i = start + findMismatch(array, j + start, target, start, lastOff - start);
      if (i < lastOff) {
        j += i - c + 1;
        memory = 0;
        continue;
      }

      // Right half matched; verify unmemorized left half [memory, c).
      if (c <= memory || rangeEquals(array, j + memory, target, memory, c - memory)) {
        return j;
      }
      j += twShift;
      if (periodic) {
        memory = m - twShift;
      }
    }
    return -1;
  }

  /**
   * Computes the lexicographically maximal suffix of {@code needle} under signed byte order (or its
   * reverse) in {@code O(needle.length)} time and {@code O(1)} space. Packs {@code (start << 32) |
   * period} into a {@code long} to avoid allocation.
   */
  private static long maximalSuffix(byte[] needle, boolean reverseOrder) {
    int m = needle.length;
    int maxSuffix = -1;
    int j = 0;
    int k = 1;
    int p = 1;
    while (k < m - j) {
      byte a = needle[j + k];
      byte b = needle[maxSuffix + k];
      boolean less = reverseOrder ? (a > b) : (a < b);
      if (less) {
        j += k;
        k = 1;
        p = j - maxSuffix;
      } else if (a == b) {
        if (k != p) {
          k++;
        } else {
          j += p;
          k = 1;
        }
      } else {
        maxSuffix = j;
        j = maxSuffix + 1;
        k = 1;
        p = 1;
      }
    }
    return (((long) (maxSuffix + 1)) << 32) | (p & 0xFFFF_FFFFL);
  }

  private static boolean rangeEquals(byte[] a, int aOff, byte[] b, int bOff, int len) {
    return findMismatch(a, aOff, b, bOff, len) == len;
  }

  private static int findMismatch(byte[] a, int aOff, byte[] b, int bOff, int len) {
    return ArraysMismatchSupport.INSTANCE.findMismatch(a, aOff, b, bOff, len);
  }

  private static int findMismatchScalar(byte[] a, int aOff, byte[] b, int bOff, int len) {
    for (int i = 0; i < len; i++) {
      if (a[aOff + i] != b[bOff + i]) {
        return i;
      }
    }
    return len;
  }

  private enum ArraysMismatchSupport {
    INSTANCE {
      // Implementation used on JVM and Android APIs where Arrays.mismatch is available.
      @Override
      @GwtIncompatible
      @J2ktIncompatible
      @J2ObjCIncompatible
      int findMismatch(byte[] a, int aOff, byte[] b, int bOff, int len) {
        return ArraysMismatchImpl.findMismatch(a, aOff, b, bOff, len);
      }
    };

    int findMismatch(byte[] a, int aOff, byte[] b, int bOff, int len) {
      return findMismatchScalar(a, aOff, b, bOff, len);
    }
  }

  @GwtIncompatible
  @J2ktIncompatible
  @J2ObjCIncompatible
  private static final class ArraysMismatchImpl {
    private static final boolean IS_SUPPORTED = computeIsSupported();

    // We call Arrays.mismatch only after confirming that it is available at runtime.
    @SuppressWarnings({"Java8ApiChecker", "NewApi"})
    @SuppressMinJavaVersionCheck
    @SuppressMinSdkVersionCheck
    static int findMismatch(byte[] a, int aOff, byte[] b, int bOff, int len) {
      if (IS_SUPPORTED && len > 7) {
        int mismatch = Arrays.mismatch(a, aOff, aOff + len, b, bOff, bOff + len);
        return mismatch < 0 ? len : mismatch;
      }
      return findMismatchScalar(a, aOff, b, bOff, len);
    }

    private static boolean computeIsSupported() {
      try {
        Arrays.class.getMethod(
            "mismatch", byte[].class, int.class, int.class, byte[].class, int.class, int.class);
        return true;
      } catch (NoSuchMethodException beforeJava9OrAndroid33) {
        return false;
      }
    }
  }
}
