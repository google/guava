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

package com.google.common.util.concurrent;

import static com.google.common.testing.GcFinalization.awaitClear;
import static com.google.common.testing.GcFinalization.awaitFullGc;
import static com.google.common.truth.Truth.assertThat;
import static com.google.common.util.concurrent.Futures.immediateFailedFuture;
import static com.google.common.util.concurrent.Futures.immediateFuture;
import static com.google.common.util.concurrent.MoreExecutors.directExecutor;
import static java.util.logging.Level.SEVERE;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.testing.TestLogHandler;
import com.google.common.util.concurrent.AbstractClosingFutureTest.TestCloseable;
import com.google.common.util.concurrent.ForwardingListenableFuture.SimpleForwardingListenableFuture;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import junit.framework.TestCase;
import org.jspecify.annotations.NullUnmarked;

/** Tests for {@link ClosingFuture} leaks. */
@NullUnmarked
@GwtIncompatible
@J2ktIncompatible
public class ClosingFutureLeakTest extends TestCase {
  public void testLeak() {
    TestCloseable closeable = new TestCloseable("closeable");
    awaitClear(leakClosingFuture(closeable, ""));
    assertThat(closeable.awaitClosed()).isTrue();
  }

  public void testFailedDeriveDoesNotLeak() {
    TestLogHandler logHandler = new TestLogHandler();
    Logger logger = Logger.getLogger(ClosingFuture.class.getName());
    logger.addHandler(logHandler);
    try {
      deriveFromFinishedAndThrow();
      deriveFromSubsumedAndThrow();

      /*
       * Run a full GC and then wait for ClosingFuture's own Finalizer thread to process two
       * intentionally leaked ClosingFutures in sequence, so any leaked ClosingFuture from the
       * failed derive() calls above would have logged by now (even if ReferenceQueue is LIFO).
       */
      awaitFullGc();
      leakAndAwaitClosed("canary1", new CanaryResult());
      leakAndAwaitClosed("canary2", new CanaryResult());

      List<String> severeLogParameters = new ArrayList<>();
      for (LogRecord record : logHandler.getStoredLogRecords()) {
        if (record.getLevel().equals(SEVERE) && record.getParameters() != null) {
          for (Object parameter : record.getParameters()) {
            severeLogParameters.add(String.valueOf(parameter));
          }
        }
      }
      assertThat(severeLogParameters.toString()).contains(CanaryResult.class.getName());
      assertThat(severeLogParameters.toString())
          .doesNotContain(DerivedFromFinishedResult.class.getName());
      assertThat(severeLogParameters.toString())
          .doesNotContain(DerivedFromSubsumedResult.class.getName());
    } finally {
      logger.removeHandler(logHandler);
    }
  }

  private static void deriveFromFinishedAndThrow() {
    ClosingFuture<String> finished = ClosingFuture.from(immediateFuture("value"));
    FluentFuture<String> unused = finished.finishToFuture();
    Executor directExecutor = directExecutor();
    assertThrows(
        IllegalStateException.class,
        () ->
            finished.transform((closer, value) -> new DerivedFromFinishedResult(), directExecutor));
  }

  private static void deriveFromSubsumedAndThrow() {
    ClosingFuture<String> subsumed = ClosingFuture.from(immediateFuture("value"));
    FluentFuture<String> unused =
        subsumed.transform((closer, value) -> value, directExecutor()).finishToFuture();
    Executor directExecutor = directExecutor();
    assertThrows(
        IllegalStateException.class,
        () ->
            subsumed.transform((closer, value) -> new DerivedFromSubsumedResult(), directExecutor));
  }

  private static void leakAndAwaitClosed(String name, Object result) {
    TestCloseable closeable = new TestCloseable(name);
    awaitClear(leakClosingFuture(closeable, result));
    assertThat(closeable.awaitClosed()).isTrue();
  }

  public void testFinishToFuture_unregistersFinalizableReference() {
    SettableFuture<String> settable = SettableFuture.create();
    ClosingFuture<String> future = ClosingFuture.from(settable);
    assertThat(future.isRegisteredForFinalization()).isTrue();

    FluentFuture<String> unused = future.finishToFuture();

    // TODO(b/598309782): should be false
    assertThat(future.isRegisteredForFinalization()).isTrue();
    settable.set("value");
    // TODO(b/598309782): should be false
    assertThat(future.isRegisteredForFinalization()).isTrue();
  }

  public void testFinishToValueAndCloser_unregistersFinalizableReference() {
    SettableFuture<String> settable = SettableFuture.create();
    ClosingFuture<String> future = ClosingFuture.from(settable);
    assertThat(future.isRegisteredForFinalization()).isTrue();

    future.finishToValueAndCloser(ClosingFuture.ValueAndCloser::closeAsync, directExecutor());

    // TODO(b/598309782): should be false
    assertThat(future.isRegisteredForFinalization()).isTrue();
    settable.set("value");
    // TODO(b/598309782): should be false
    assertThat(future.isRegisteredForFinalization()).isTrue();
  }

  public void testFinishToValueAndCloser_nullConsumer_keepsFinalizableReferenceRegistered() {
    ClosingFuture<String> future = ClosingFuture.from(immediateFuture("value"));
    assertThat(future.isRegisteredForFinalization()).isTrue();

    // extracted to a variable to satisfy AssertThrowsMinimizer
    Executor directExecutor = directExecutor();
    assertThrows(
        NullPointerException.class, () -> future.finishToValueAndCloser(null, directExecutor));
    assertThat(future.isRegisteredForFinalization()).isTrue();

    FluentFuture<String> unused = future.finishToFuture();
    // TODO(b/598309782): should be false
    assertThat(future.isRegisteredForFinalization()).isTrue();
  }

  public void testFinishToFuture_throwingAddListener_unregistersFinalizableReference() {
    ListenableFuture<String> throwingFuture =
        new SimpleForwardingListenableFuture<String>(immediateFuture("value")) {
          @Override
          public void addListener(Runnable listener, Executor executor) {
            throw new RuntimeException("addListener failed");
          }
        };
    ClosingFuture<String> future = ClosingFuture.from(throwingFuture);
    assertThat(future.isRegisteredForFinalization()).isTrue();

    assertThrows(RuntimeException.class, future::finishToFuture);

    // TODO(b/598309782): should be false
    assertThat(future.isRegisteredForFinalization()).isTrue();
  }

  public void testTransform_unregistersInputFinalizableReference() {
    ClosingFuture<String> input = ClosingFuture.from(immediateFuture("value"));
    assertThat(input.isRegisteredForFinalization()).isTrue();

    ClosingFuture<String> derived = input.transform((closer, value) -> value, directExecutor());

    // TODO(b/598309782): should be false
    assertThat(input.isRegisteredForFinalization()).isTrue();
    assertThat(derived.isRegisteredForFinalization()).isTrue();

    FluentFuture<String> unused = derived.finishToFuture();
    // TODO(b/598309782): should be false
    assertThat(derived.isRegisteredForFinalization()).isTrue();
  }

  public void testTransformAsync_unregistersInnerFinalizableReference() {
    AtomicReference<ClosingFuture<String>> innerRef = new AtomicReference<>();
    ClosingFuture<String> input = ClosingFuture.from(immediateFuture("value"));

    ClosingFuture<String> derived =
        input.transformAsync(
            (closer, value) -> {
              ClosingFuture<String> inner = ClosingFuture.from(immediateFuture(value));
              innerRef.set(inner);
              return inner;
            },
            directExecutor());
    FluentFuture<String> unused = derived.finishToFuture();

    // TODO(b/598309782): should be false
    assertThat(input.isRegisteredForFinalization()).isTrue();
    // TODO(b/598309782): should be false
    assertThat(innerRef.get().isRegisteredForFinalization()).isTrue();
    // TODO(b/598309782): should be false
    assertThat(derived.isRegisteredForFinalization()).isTrue();
  }

  public void testCatchingAsync_unregistersInputAndInnerFinalizableReferences() {
    AtomicReference<ClosingFuture<String>> innerRef = new AtomicReference<>();
    ClosingFuture<String> input =
        ClosingFuture.from(immediateFailedFuture(new IllegalArgumentException()));

    ClosingFuture<String> derived =
        input.catchingAsync(
            IllegalArgumentException.class,
            (closer, exception) -> {
              ClosingFuture<String> inner = ClosingFuture.from(immediateFuture("recovered"));
              innerRef.set(inner);
              return inner;
            },
            directExecutor());
    FluentFuture<String> unused = derived.finishToFuture();

    // TODO(b/598309782): should be false
    assertThat(input.isRegisteredForFinalization()).isTrue();
    // TODO(b/598309782): should be false
    assertThat(innerRef.get().isRegisteredForFinalization()).isTrue();
    // TODO(b/598309782): should be false
    assertThat(derived.isRegisteredForFinalization()).isTrue();
  }

  public void testSubmitAsync_unregistersInnerFinalizableReference() {
    AtomicReference<ClosingFuture<String>> innerRef = new AtomicReference<>();

    ClosingFuture<String> outer =
        ClosingFuture.submitAsync(
            closer -> {
              ClosingFuture<String> inner = ClosingFuture.from(immediateFuture("value"));
              innerRef.set(inner);
              return inner;
            },
            directExecutor());
    FluentFuture<String> unused = outer.finishToFuture();

    // TODO(b/598309782): should be false
    assertThat(innerRef.get().isRegisteredForFinalization()).isTrue();
    // TODO(b/598309782): should be false
    assertThat(outer.isRegisteredForFinalization()).isTrue();
  }

  public void testWhenAllSucceed_unregistersInputAndInnerFinalizableReferences() {
    ClosingFuture<String> input1 = ClosingFuture.from(immediateFuture("a"));
    ClosingFuture<String> input2 = ClosingFuture.from(immediateFuture("b"));
    AtomicReference<ClosingFuture<String>> innerRef = new AtomicReference<>();

    ClosingFuture<String> combined =
        ClosingFuture.whenAllSucceed(input1, input2)
            .callAsync(
                (closer, value1, value2) -> {
                  ClosingFuture<String> inner =
                      ClosingFuture.from(immediateFuture(value1 + value2));
                  innerRef.set(inner);
                  return inner;
                },
                directExecutor());
    // TODO(b/598309782): should be false
    assertThat(input1.isRegisteredForFinalization()).isTrue();
    // TODO(b/598309782): should be false
    assertThat(input2.isRegisteredForFinalization()).isTrue();
    // TODO(b/598309782): should be false
    assertThat(innerRef.get().isRegisteredForFinalization()).isTrue();
    assertThat(combined.isRegisteredForFinalization()).isTrue();

    FluentFuture<String> unused = combined.finishToFuture();
    // TODO(b/598309782): should be false
    assertThat(combined.isRegisteredForFinalization()).isTrue();
  }

  public void testCancel_keepsFinalizableReferenceRegisteredUntilFinished() {
    SettableFuture<String> settable = SettableFuture.create();
    ClosingFuture<String> future = ClosingFuture.from(settable);
    assertThat(future.cancel(false)).isTrue();
    assertThat(future.isRegisteredForFinalization()).isTrue();

    FluentFuture<String> unused = future.finishToFuture();
    // TODO(b/598309782): should be false
    assertThat(future.isRegisteredForFinalization()).isTrue();
  }

  private static <T> WeakReference<ClosingFuture<T>> leakClosingFuture(
      TestCloseable closeable, T result) {
    ClosingFuture<T> willCloseCloseable =
        ClosingFuture.submit(
            closer -> {
              closer.eventuallyClose(closeable, directExecutor());
              return result;
            },
            directExecutor());
    return new WeakReference<>(willCloseCloseable);
  }

  private static final class CanaryResult {}

  private static final class DerivedFromFinishedResult {}

  private static final class DerivedFromSubsumedResult {}
}
