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

import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.math.IntMath;
import java.util.Arrays;
import org.jspecify.annotations.NullMarked;
import org.junit.Test;

/** Unit tests for {@link LinearTables}. */
@GwtIncompatible
@NullMarked
public class LinearTablesTest {

  @Test
  public void testChooseTableSize_tierBoundaries() {
    assertThat(LinearTables.chooseTableSize(1)).isEqualTo(2);
    assertThat(LinearTables.chooseTableSize(2)).isEqualTo(4);
    assertThat(LinearTables.chooseTableSize(3)).isEqualTo(8);
    assertThat(LinearTables.chooseTableSize(4)).isEqualTo(8);
    assertThat(LinearTables.chooseTableSize(5)).isEqualTo(16);
    assertThat(LinearTables.chooseTableSize(8)).isEqualTo(16);
    assertThat(LinearTables.chooseTableSize(9)).isEqualTo(32);
    assertThat(LinearTables.chooseTableSize(16)).isEqualTo(32);
    assertThat(LinearTables.chooseTableSize(17)).isEqualTo(64);
    assertThat(LinearTables.chooseTableSize(32)).isEqualTo(64);
    assertThat(LinearTables.chooseTableSize(33)).isEqualTo(128);
    assertThat(LinearTables.chooseTableSize(64)).isEqualTo(128);
    assertThat(LinearTables.chooseTableSize(65)).isEqualTo(256);
    assertThat(LinearTables.chooseTableSize(128)).isEqualTo(256);
    assertThat(LinearTables.chooseTableSize(129)).isEqualTo(512);
    assertThat(LinearTables.chooseTableSize(255)).isEqualTo(512);
  }

  @Test
  public void testChooseTableSize_matchesCeilingPowerOfTwoAcrossTier1Range() {
    for (int size = 1; size <= 255; size++) {
      assertWithMessage("size=%s", size)
          .that(LinearTables.chooseTableSize(size))
          .isEqualTo(IntMath.ceilingPowerOfTwo(2 * size));
    }
  }

  @Test
  public void testMaxProbes() {
    assertThat(LinearTables.maxProbes(2)).isEqualTo(17);
    assertThat(LinearTables.maxProbes(4)).isEqualTo(17);
    assertThat(LinearTables.maxProbes(8)).isEqualTo(17);
    assertThat(LinearTables.maxProbes(16)).isEqualTo(17);
    assertThat(LinearTables.maxProbes(32)).isEqualTo(17);
    assertThat(LinearTables.maxProbes(64)).isEqualTo(21);
    assertThat(LinearTables.maxProbes(128)).isEqualTo(27);
    assertThat(LinearTables.maxProbes(256)).isEqualTo(33);
    assertThat(LinearTables.maxProbes(512)).isEqualTo(39);
  }

  @Test
  public void testReachedProbeLimit() {
    assertThat(LinearTables.reachedProbeLimit(16, 32)).isFalse();
    assertThat(LinearTables.reachedProbeLimit(17, 32)).isTrue();
    assertThat(LinearTables.reachedProbeLimit(20, 64)).isFalse();
    assertThat(LinearTables.reachedProbeLimit(21, 64)).isTrue();
    assertThat(LinearTables.reachedProbeLimit(26, 128)).isFalse();
    assertThat(LinearTables.reachedProbeLimit(27, 128)).isTrue();
    assertThat(LinearTables.reachedProbeLimit(32, 256)).isFalse();
    assertThat(LinearTables.reachedProbeLimit(33, 256)).isTrue();
    assertThat(LinearTables.reachedProbeLimit(38, 512)).isFalse();
    assertThat(LinearTables.reachedProbeLimit(39, 512)).isTrue();
  }

  @Test
  public void testMaxRunLength() {
    assertThat(LinearTables.maxRunLength(2)).isEqualTo(24);
    assertThat(LinearTables.maxRunLength(4)).isEqualTo(24);
    assertThat(LinearTables.maxRunLength(8)).isEqualTo(24);
    assertThat(LinearTables.maxRunLength(16)).isEqualTo(24);
    assertThat(LinearTables.maxRunLength(32)).isEqualTo(24);
    assertThat(LinearTables.maxRunLength(64)).isEqualTo(24);
    assertThat(LinearTables.maxRunLength(128)).isEqualTo(34);
    assertThat(LinearTables.maxRunLength(256)).isEqualTo(42);
    assertThat(LinearTables.maxRunLength(512)).isEqualTo(46);
  }

  @Test
  public void testHashFloodingDetected_skipsTablesOfAtMost32Slots() {
    for (int tableSize : new int[] {2, 4, 8, 16, 32}) {
      byte[] allOccupied = new byte[tableSize];
      Arrays.fill(allOccupied, (byte) 1);
      assertWithMessage("tableSize=%s", tableSize)
          .that(LinearTables.hashFloodingDetected(allOccupied))
          .isFalse();
    }
  }

  @Test
  public void testHashFloodingDetected_emptyTablesReturnFalse() {
    for (int tableSize : new int[] {64, 128, 256, 512}) {
      assertWithMessage("tableSize=%s", tableSize)
          .that(LinearTables.hashFloodingDetected(new byte[tableSize]))
          .isFalse();
    }
  }

  @Test
  public void testHashFloodingDetected_allOccupiedTablesReturnTrue() {
    for (int tableSize : new int[] {64, 128, 256, 512}) {
      byte[] allOccupied = new byte[tableSize];
      Arrays.fill(allOccupied, (byte) 1);
      assertWithMessage("tableSize=%s", tableSize)
          .that(LinearTables.hashFloodingDetected(allOccupied))
          .isTrue();
    }
  }

  @Test
  public void testHashFloodingDetected_treatsNegativeBytesAsOccupied() {
    int tableSize = 64;
    int maxRun = LinearTables.maxRunLength(tableSize);
    byte[] table = new byte[tableSize];
    for (int k = 0; k < maxRun; k++) {
      table[(50 + k) % tableSize] = (byte) 0xFF;
    }
    assertThat(LinearTables.hashFloodingDetected(table)).isFalse();
    table[(50 + maxRun) % tableSize] = (byte) 0x80;
    assertThat(LinearTables.hashFloodingDetected(table)).isTrue();
  }

  @Test
  public void testHashFloodingDetected_exactBoundaryRuns() {
    int[][] configs = {{64, 24}, {128, 34}, {256, 42}, {512, 46}};
    for (int[] cfg : configs) {
      int tableSize = cfg[0];
      int maxRun = cfg[1];
      byte[] table = new byte[tableSize];
      for (int start = 0; start < tableSize; start++) {
        Arrays.fill(table, (byte) 0);
        for (int k = 0; k < maxRun; k++) {
          table[(start + k) % tableSize] = 1;
        }
        assertWithMessage("tableSize=%s start=%s len=%s", tableSize, start, maxRun)
            .that(LinearTables.hashFloodingDetected(table))
            .isFalse();
        table[(start + maxRun) % tableSize] = 1;
        assertWithMessage("tableSize=%s start=%s len=%s", tableSize, start, maxRun + 1)
            .that(LinearTables.hashFloodingDetected(table))
            .isTrue();
      }
    }
  }
}
