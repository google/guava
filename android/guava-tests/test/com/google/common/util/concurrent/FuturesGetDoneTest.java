/*
 * Copyright (C) 2016 The Guava Authors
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
import static com.google.common.util.concurrent.Futures.getDone;
import static com.google.common.util.concurrent.Futures.immediateCancelledFuture;
import static com.google.common.util.concurrent.Futures.immediateFailedFuture;
import static com.google.common.util.concurrent.Futures.immediateFuture;
import static com.google.common.util.concurrent.Futures.immediateVoidFuture;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.util.concurrent.TestExceptions.SomeError;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import junit.framework.TestCase;
import org.jspecify.annotations.NullUnmarked;
import org.jspecify.annotations.Nullable;

/** Unit tests for {@link Futures#getDone}. */
@GwtCompatible
@NullUnmarked
public class FuturesGetDoneTest extends TestCase {
  public void testSuccessful() throws ExecutionException {
    assertThat(getDone(immediateFuture("a"))).isEqualTo("a");
  }

  public void testSuccessfulNull() throws ExecutionException {
    assertThat(getDone(immediateVoidFuture())).isEqualTo(null);
  }

  public void testFailed() {
    Exception failureCause = new Exception();
    ExecutionException expected =
        assertThrows(ExecutionException.class, () -> getDone(immediateFailedFuture(failureCause)));
    assertThat(expected).hasCauseThat().isEqualTo(failureCause);
  }

  public void testCancelled() {
    assertThrows(CancellationException.class, () -> getDone(immediateCancelledFuture()));
  }

  public void testPending() {
    SettableFuture<String> pending = SettableFuture.create();
    IllegalStateException thrown =
        assertThrows(IllegalStateException.class, () -> getDone(pending));
    assertThat(thrown).hasMessageThat().isEqualTo("Future was expected to be done: " + pending);
  }

  @SuppressWarnings("AssignImmediateFuture") // We want to avoid the immediateFuture special case.
  public void testTrustedNullAndError() throws ExecutionException {
    SettableFuture<@Nullable String> nullFuture = SettableFuture.create();
    nullFuture.set(null);
    assertThat(getDone(nullFuture)).isNull();

    SettableFuture<String> errorFuture = SettableFuture.create();
    SomeError error = new SomeError();
    errorFuture.setException(error);
    ExecutionException thrown = assertThrows(ExecutionException.class, () -> getDone(errorFuture));
    assertThat(thrown).hasCauseThat().isSameInstanceAs(error);
  }

  public void testDelegatingTrustedPending() {
    SettableFuture<String> delegating = SettableFuture.create();
    SettableFuture<String> innerPending = SettableFuture.create();
    delegating.setFuture(innerPending);
    IllegalStateException thrown =
        assertThrows(IllegalStateException.class, () -> getDone(delegating));
    assertThat(thrown).hasMessageThat().isEqualTo("Future was expected to be done: " + delegating);
  }

  public void testUntrustedAbstractFutureOverrideIsRespected() throws ExecutionException {
    AbstractFuture<String> custom =
        new AbstractFuture<String>() {
          @Override
          public boolean isDone() {
            return true;
          }

          @Override
          public String get() {
            return "overridden";
          }
        };
    assertThat(getDone(custom)).isEqualTo("overridden");
  }

  @J2ktIncompatible // intentional null argument
  @SuppressWarnings("nullness") // intentionally testing null-argument NPE
  public void testNullFutureThrowsNpe() {
    assertThrows(NullPointerException.class, () -> getDone((Future<String>) null));
  }

  @GwtIncompatible // Thread.interrupt
  @J2ktIncompatible // Thread.interrupt
  @SuppressWarnings("AssignImmediateFuture") // We want to avoid the immediateFuture special case.
  public void testPreservesInterruptFlag() throws ExecutionException {
    SettableFuture<String> doneSettable = SettableFuture.create();
    doneSettable.set("trusted");
    Thread.currentThread().interrupt();
    try {
      assertThat(getDone(immediateFuture("imm"))).isEqualTo("imm");
      assertThat(Thread.currentThread().isInterrupted()).isTrue();
      assertThat(getDone(doneSettable)).isEqualTo("trusted");
      assertThat(Thread.currentThread().isInterrupted()).isTrue();
    } finally {
      Thread.interrupted();
    }
  }
}
