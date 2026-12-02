/*
 * Copyright (C) 2026 The Guava Authors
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

package com.google.common.util.concurrent;

import static com.google.common.truth.Truth.assertThat;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import junit.framework.TestCase;
import org.jspecify.annotations.NullUnmarked;

/**
 * A simple test of basic {@link AtomicDouble} functionality, suitable for running even in a test
 * binary that has been optimized by a tool like R8.
 */
@NullUnmarked
@GwtIncompatible
@J2ktIncompatible
public class AtomicDoublePreliminaryTest extends TestCase {
  public void testConstructorsAndBasicAccessors() {
    AtomicDouble defaultAtomic = new AtomicDouble();
    assertThat(Double.doubleToRawLongBits(defaultAtomic.get()))
        .isEqualTo(Double.doubleToRawLongBits(0.0));

    AtomicDouble a = new AtomicDouble(1.0);
    assertThat(a.get()).isEqualTo(1.0);

    a.set(2.5);
    assertThat(a.get()).isEqualTo(2.5);

    a.lazySet(3.5);
    assertThat(a.get()).isEqualTo(3.5);

    assertThat(a.getAndSet(4.5)).isEqualTo(3.5);
    assertThat(a.get()).isEqualTo(4.5);
  }

  public void testCompareAndSet() {
    // Avoid a `-0.0` literal, which some bytecode optimizers fold into `+0.0` (b/592154388).
    double negZero = Double.parseDouble("-0.0");

    AtomicDouble a = new AtomicDouble(1.0);
    assertThat(a.compareAndSet(2.0, 3.0)).isFalse();
    assertThat(a.get()).isEqualTo(1.0);

    assertThat(a.compareAndSet(1.0, 0.0)).isTrue();
    assertThat(Double.doubleToRawLongBits(a.get())).isEqualTo(Double.doubleToRawLongBits(0.0));

    assertThat(a.compareAndSet(negZero, 5.0)).isFalse();
    assertThat(a.compareAndSet(0.0, negZero)).isTrue();
    assertThat(Double.doubleToRawLongBits(a.get())).isEqualTo(Double.doubleToRawLongBits(negZero));

    assertThat(a.weakCompareAndSet(0.0, 5.0)).isFalse();
    for (int i = 0; i < 1000 && !a.weakCompareAndSet(negZero, 5.0); i++) {}
    assertThat(a.get()).isEqualTo(5.0);
  }

  public void testAdd() {
    AtomicDouble a = new AtomicDouble(1.5);
    assertThat(a.getAndAdd(2.25)).isEqualTo(1.5);
    assertThat(a.get()).isEqualTo(3.75);
    assertThat(a.addAndGet(-0.75)).isEqualTo(3.0);
    assertThat(a.get()).isEqualTo(3.0);
  }
}
