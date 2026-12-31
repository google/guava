/*
 * Copyright (C) 2008 The Guava Authors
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

/*
 * Portions of this file are modified versions of
 * http://gee.cs.oswego.edu/cgi-bin/viewcvs.cgi/jsr166/src/test/tck/AbstractExecutorServiceTest.java?revision=1.30
 * which contained the following notice:
 *
 * Written by Doug Lea with assistance from members of JCP JSR-166
 * Expert Group and released to the public domain, as explained at
 * http://creativecommons.org/publicdomain/zero/1.0/
 * Other contributors include Andrew Wright, Jeffrey Hayes,
 * Pat Fisher, Mike Judd.
 */

package com.google.common.util.concurrent;

import static com.google.common.base.Throwables.getRootCause;
import static com.google.common.collect.Iterables.getOnlyElement;
import static com.google.common.truth.Truth.assertThat;
import static com.google.common.util.concurrent.MoreExecutors.directExecutor;
import static com.google.common.util.concurrent.MoreExecutors.invokeAnyImpl;
import static com.google.common.util.concurrent.MoreExecutors.listeningDecorator;
import static com.google.common.util.concurrent.MoreExecutors.newDirectExecutorService;
import static com.google.common.util.concurrent.MoreExecutors.renamingDecorator;
import static com.google.common.util.concurrent.MoreExecutors.shutdownAndAwaitTermination;
import static com.google.common.util.concurrent.Uninterruptibles.joinUninterruptibly;
import static java.util.Arrays.asList;
import static java.util.Collections.nCopies;
import static java.util.concurrent.TimeUnit.DAYS;
import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.MINUTES;
import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.Assert.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.base.Suppliers;
import com.google.common.collect.ImmutableList;
import com.google.common.testing.ClassSanityTester;
import com.google.common.util.concurrent.MoreExecutors.Application;
import com.google.errorprone.annotations.concurrent.GuardedBy;
import java.lang.Thread.State;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.RunnableFuture;
import java.util.concurrent.RunnableScheduledFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import junit.framework.TestCase;
import org.jspecify.annotations.NullUnmarked;
import org.jspecify.annotations.Nullable;
import org.mockito.InOrder;

/**
 * Tests for MoreExecutors.
 *
 * @author Kyle Littlefield (klittle)
 */
@NullUnmarked
@GwtIncompatible
public class MoreExecutorsTest extends TestCase {
  private static final Runnable EMPTY_RUNNABLE = () -> {};

  @J2ktIncompatible
  public void testDirectExecutorServiceServiceInThreadExecution() throws Exception {
    ListeningExecutorService executor = newDirectExecutorService();
    ThreadLocal<Integer> threadLocalCount =
        new ThreadLocal<Integer>() {
          @Override
          protected Integer initialValue() {
            return 0;
          }
        };
    Runnable incrementTask = () -> threadLocalCount.set(threadLocalCount.get() + 1);

    FutureTask<@Nullable Void> otherTask =
        new FutureTask<>(() -> {
          Future<?> future = executor.submit(incrementTask);
          assertTrue(future.isDone());
          assertEquals(1, threadLocalCount.get().intValue());
          return null;
        });
    new Thread(otherTask).start();

    ListenableFuture<?> future = executor.submit(incrementTask);
    assertTrue(future.isDone());
    assertListenerRunImmediately(future);
    assertEquals(1, threadLocalCount.get().intValue());
    otherTask.get();
  }

  public void testDirectExecutorServiceInvokeAll() throws Exception {
    ExecutorService executor = newDirectExecutorService();
    ThreadLocal<Integer> threadLocalCount =
        new ThreadLocal<Integer>() {
          @Override
          protected Integer initialValue() {
            return 0;
          }
        };

    Callable<Integer> incrementTask =
        () -> {
          int i = threadLocalCount.get();
          threadLocalCount.set(i + 1);
          return i;
        };

    List<Future<Integer>> futures = executor.invokeAll(nCopies(10, incrementTask));

    for (int i = 0; i < 10; i++) {
      Future<Integer> future = futures.get(i);
      assertTrue("Task should have been run before being returned", future.isDone());
      assertEquals(i, future.get().intValue());
    }

    assertEquals(10, threadLocalCount.get().intValue());
  }

  @J2ktIncompatible
  public void testDirectExecutorServiceServiceTermination() throws Exception {
    ExecutorService executor = newDirectExecutorService();
    CyclicBarrier barrier = new CyclicBarrier(2);

    FutureTask<@Nullable Void> otherTask =
        new FutureTask<>(() -> {
          Future<?> future =
              executor.submit(() -> {
                // WAIT #1
                barrier.await(1, SECONDS);

                // WAIT #2
                barrier.await(1, SECONDS);
                assertTrue(executor.isShutdown());
                assertFalse(executor.isTerminated());

                // WAIT #3
                barrier.await(1, SECONDS);
                return null;
              });
          assertTrue(future.isDone());
          assertTrue(executor.isShutdown());
          assertTrue(executor.isTerminated());
          return null;
        });
    new Thread(otherTask).start();

    // WAIT #1
    barrier.await(1, SECONDS);
    assertFalse(executor.isShutdown());
    assertFalse(executor.isTerminated());

    executor.shutdown();
    assertTrue(executor.isShutdown());
    assertThrows(RejectedExecutionException.class, () -> executor.submit(() -> {}));
    assertFalse(executor.isTerminated());

    // WAIT #2
    barrier.await(1, SECONDS);
    assertFalse(executor.awaitTermination(20, MILLISECONDS));

    // WAIT #3
    barrier.await(1, SECONDS);
    assertTrue(executor.awaitTermination(1, SECONDS));
    assertTrue(executor.awaitTermination(0, SECONDS));
    assertTrue(executor.isShutdown());
    assertThrows(RejectedExecutionException.class, () -> executor.submit(() -> {}));
    assertTrue(executor.isTerminated());

    otherTask.get();
  }

  /**
   * Test for a bug where threads weren't getting signaled when shutdown was called, only when tasks
   * completed.
   */
  @J2ktIncompatible
  public void testDirectExecutorService_awaitTermination_missedSignal() {
    ExecutorService service = newDirectExecutorService();
    Thread waiter =
        new Thread() {
          @Override
          public void run() {
            try {
              service.awaitTermination(1, DAYS);
            } catch (InterruptedException e) {
              return;
            }
          }
        };
    waiter.start();
    awaitTimedWaiting(waiter);
    service.shutdown();
    joinUninterruptibly(waiter, 10, SECONDS);
    if (waiter.isAlive()) {
      waiter.interrupt();
      fail("awaitTermination failed to trigger after shutdown()");
    }
  }

  /** Wait for the given thread to reach the {@link State#TIMED_WAITING} thread state. */
  @SuppressWarnings("ThreadPriorityCheck") // TODO(b/175898629): Consider onSpinWait.
  @J2ktIncompatible
  void awaitTimedWaiting(Thread thread) {
    while (true) {
      switch (thread.getState()) {
        case BLOCKED:
        case NEW:
        case RUNNABLE:
        case WAITING:
          Thread.yield();
          break;
        case TIMED_WAITING:
          return;
        case TERMINATED:
          throw new AssertionError();
      }
    }
  }

  public void testDirectExecutorService_shutdownNow() {
    ExecutorService executor = newDirectExecutorService();
    assertEquals(ImmutableList.of(), executor.shutdownNow());
    assertTrue(executor.isShutdown());
  }

  public void testExecuteAfterShutdown() {
    ExecutorService executor = newDirectExecutorService();
    executor.shutdown();
    assertThrows(RejectedExecutionException.class, () -> executor.execute(() -> {}));
  }

  public void testListeningExecutorServiceInvokeAllJavadocCodeCompiles() throws Exception {
    doTestListeningExecutorServiceInvokeAllJavadocCodeCompiles();
  }

  private static <T> void doTestListeningExecutorServiceInvokeAllJavadocCodeCompiles()
      throws Exception {
    ListeningExecutorService executor = newDirectExecutorService();
    List<Callable<T>> tasks = ImmutableList.of();
    List<? extends Future<?>> unused = executor.invokeAll(tasks);
  }

  public void testListeningDecorator() throws Exception {
    ListeningExecutorService service = listeningDecorator(newDirectExecutorService());
    assertThat(listeningDecorator(service)).isSameInstanceAs(service);
    List<Callable<String>> callables = ImmutableList.of(Callables.returning("x"));
    List<Future<String>> results;

    results = service.invokeAll(callables);
    assertThat(getOnlyElement(results)).isInstanceOf(TrustedListenableFutureTask.class);

    results = service.invokeAll(callables, 1, SECONDS);
    assertThat(getOnlyElement(results)).isInstanceOf(TrustedListenableFutureTask.class);

    /*
     * TODO(cpovirk): move ForwardingTestCase somewhere common, and use it to
     * test the forwarded methods
     */
  }

  @AndroidIncompatible // Mocking ExecutorService is forbidden there. TODO(b/218700094): Don't mock.
  @J2ktIncompatible
  public void testListeningDecorator_noWrapExecuteTask() {
    ExecutorService delegate = mock(ExecutorService.class);
    ListeningExecutorService service = listeningDecorator(delegate);
    Runnable task = () -> {};
    service.execute(task);
    verify(delegate).execute(task);
  }

  @J2ktIncompatible
  public void testListeningDecorator_scheduleSuccess() throws Exception {
    CountDownLatch completed = new CountDownLatch(1);
    ScheduledThreadPoolExecutor delegate =
        new ScheduledThreadPoolExecutor(1) {
          @Override
          protected void afterExecute(Runnable r, Throwable t) {
            completed.countDown();
          }
        };
    ListeningScheduledExecutorService service = listeningDecorator(delegate);
    ListenableFuture<Integer> future = service.schedule(Callables.returning(42), 1, MILLISECONDS);

    /*
     * Wait not just until the Future's value is set (as in future.get()) but
     * also until ListeningScheduledExecutorService's wrapper task is done
     * executing listeners, as detected by yielding control to afterExecute.
     */
    completed.await();
    assertTrue(future.isDone());
    assertThat(future.get()).isEqualTo(42);
    assertListenerRunImmediately(future);
    assertEquals(0, delegate.getQueue().size());
  }

  @J2ktIncompatible
  public void testListeningDecorator_scheduleFailure() throws Exception {
    ScheduledThreadPoolExecutor delegate = new ScheduledThreadPoolExecutor(1);
    ListeningScheduledExecutorService service = listeningDecorator(delegate);
    RuntimeException ex = new RuntimeException();
    ListenableFuture<?> future = service.schedule(new ThrowingRunnable(0, ex), 1, MILLISECONDS);
    assertExecutionException(future, ex);
    assertEquals(0, delegate.getQueue().size());
  }

  @J2ktIncompatible
  public void testListeningDecorator_schedulePeriodic() throws Exception {
    ScheduledThreadPoolExecutor delegate = new ScheduledThreadPoolExecutor(1);
    ListeningScheduledExecutorService service = listeningDecorator(delegate);
    RuntimeException ex = new RuntimeException();

    ListenableFuture<?> future;

    ThrowingRunnable runnable = new ThrowingRunnable(5, ex);
    future = service.scheduleAtFixedRate(runnable, 1, 1, MILLISECONDS);
    assertExecutionException(future, ex);
    assertEquals(5, runnable.count);
    assertEquals(0, delegate.getQueue().size());

    runnable = new ThrowingRunnable(5, ex);
    future = service.scheduleWithFixedDelay(runnable, 1, 1, MILLISECONDS);
    assertExecutionException(future, ex);
    assertEquals(5, runnable.count);
    assertEquals(0, delegate.getQueue().size());
  }

  @J2ktIncompatible
  public void testListeningDecorator_cancelled() {
    ScheduledThreadPoolExecutor delegate = new ScheduledThreadPoolExecutor(1);
    BlockingQueue<?> delegateQueue = delegate.getQueue();
    ListeningScheduledExecutorService service = listeningDecorator(delegate);
    ListenableFuture<?> future;
    ScheduledFuture<?> delegateFuture;

    future = service.schedule(() -> {}, 5, MINUTES);
    future.cancel(true);
    assertTrue(future.isCancelled());
    delegateFuture = (ScheduledFuture<?>) delegateQueue.element();
    assertTrue(delegateFuture.isCancelled());

    delegateQueue.clear();

    future = service.scheduleAtFixedRate(() -> {}, 5, 5, MINUTES);
    future.cancel(true);
    assertTrue(future.isCancelled());
    delegateFuture = (ScheduledFuture<?>) delegateQueue.element();
    assertTrue(delegateFuture.isCancelled());

    delegateQueue.clear();

    future = service.scheduleWithFixedDelay(() -> {}, 5, 5, MINUTES);
    future.cancel(true);
    assertTrue(future.isCancelled());
    delegateFuture = (ScheduledFuture<?>) delegateQueue.element();
    assertTrue(delegateFuture.isCancelled());
  }

  @J2ktIncompatible
  public void testListeningDecorator_submitCancellationRemovesQueuedTasks() throws Exception {
    // A thread factory that creates no workers leaves every task in the delegate's queue.
    ScheduledThreadPoolExecutor delegate = new ScheduledThreadPoolExecutor(1, r -> null);
    delegate.setRemoveOnCancelPolicy(true);
    ListeningExecutorService service = listeningDecorator(delegate);
    try {
      List<ListenableFuture<?>> futures =
          ImmutableList.of(
              service.submit(EMPTY_RUNNABLE),
              service.submit(EMPTY_RUNNABLE, 42),
              service.submit(Callables.returning(42)));
      assertEquals(3, delegate.getQueue().size());
      assertTrue(futures.get(0).cancel(false));
      assertTrue(futures.get(1).cancel(true));
      assertTrue(futures.get(2).cancel(false));
      assertFalse(futures.get(0).cancel(true));
      assertListenerRunImmediately(futures.get(0));
      assertThat(delegate.getQueue()).isEmpty();
    } finally {
      delegate.shutdownNow();
      joinPool(delegate);
    }
  }

  @J2ktIncompatible
  public void testListeningDecorator_cancelDoesNotInterruptCleanup() throws Exception {
    CountDownLatch started = new CountDownLatch(1);
    CountDownLatch cleaningUp = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    SettableFuture<Boolean> finishedCleanup = SettableFuture.create();
    Thread caller = Thread.currentThread();
    ExecutorService pool =
        Executors.newSingleThreadExecutor(
            runnable ->
                new Thread(runnable) {
                  @Override
                  public void interrupt() {
                    super.interrupt();
                    if (Thread.currentThread() == caller) {
                      // Deliver the interrupt before letting cancel proceed with the worker in
                      // cleanup.
                      assertTrue(Uninterruptibles.awaitUninterruptibly(cleaningUp, 10, SECONDS));
                    }
                  }
                });
    try {
      Future<?> future =
          listeningDecorator(pool)
              .submit(
                  () -> {
                    started.countDown();
                    try {
                      release.await(10, SECONDS);
                    } catch (InterruptedException expected) {
                      cleaningUp.countDown();
                      try {
                        finishedCleanup.set(release.await(10, SECONDS));
                      } catch (InterruptedException secondInterrupt) {
                        finishedCleanup.set(false);
                      }
                    }
                  });
      assertTrue(started.await(10, SECONDS));
      assertTrue(future.cancel(true));
      release.countDown();
      assertTrue(finishedCleanup.get(10, SECONDS));
    } finally {
      release.countDown();
      joinPool(pool);
    }
  }

  @J2ktIncompatible
  public void testListeningDecorator_afterExecuteSeesCallableFailure() throws Exception {
    SettableFuture<Throwable> observedFailure = SettableFuture.create();
    ThreadPoolExecutor pool =
        new ThreadPoolExecutor(1, 1, 0, SECONDS, new ArrayBlockingQueue<>(1)) {
          @Override
          protected void afterExecute(Runnable r, Throwable t) {
            try {
              ((Future<?>) r).get();
              observedFailure.set(null);
            } catch (ExecutionException e) {
              observedFailure.set(e.getCause());
            } catch (InterruptedException e) {
              observedFailure.setException(e);
            }
          }
        };
    Exception failure = new Exception();
    try {
      Callable<Integer> task =
          () -> {
            throw failure;
          };
      Future<Integer> result = listeningDecorator(pool).submit(task);
      ExecutionException e = assertThrows(ExecutionException.class, () -> result.get(10, SECONDS));
      assertSame(failure, e.getCause());
      Throwable reported = observedFailure.get(10, SECONDS);
      assertNotNull(reported);
      assertSame(failure, getRootCause(reported));
    } finally {
      joinPool(pool);
    }
  }

  @J2ktIncompatible
  public void testListeningDecorator_forkJoinExternalCancelWithoutInterrupt() throws Exception {
    checkForkJoinCancellation(false, false);
  }

  @J2ktIncompatible
  public void testListeningDecorator_forkJoinExternalInterrupt() throws Exception {
    checkForkJoinCancellation(false, true);
  }

  @J2ktIncompatible
  public void testListeningDecorator_forkJoinWorkerCancelWithoutInterrupt() throws Exception {
    checkForkJoinCancellation(true, false);
  }

  @J2ktIncompatible
  public void testListeningDecorator_forkJoinWorkerInterrupt() throws Exception {
    checkForkJoinCancellation(true, true);
  }

  @J2ktIncompatible
  private static void checkForkJoinCancellation(boolean fromWorker, boolean interrupt)
      throws Exception {
    ForkJoinPool pool = new ForkJoinPool(2);
    ListeningExecutorService service = listeningDecorator(pool);
    CountDownLatch started = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    SettableFuture<Boolean> interrupted = SettableFuture.create();
    Runnable body =
        () -> {
          started.countDown();
          try {
            if (!release.await(10, SECONDS)) {
              throw new AssertionError("worker release timed out");
            }
            interrupted.set(Thread.currentThread().isInterrupted());
          } catch (InterruptedException expected) {
            interrupted.set(true);
          }
        };
    try {
      Future<?> result =
          fromWorker
              ? pool.submit(() -> service.submit(body)).get(10, SECONDS)
              : service.submit(body);
      assertTrue(started.await(10, SECONDS));
      assertTrue(result.cancel(interrupt));
      assertFalse(result.cancel(!interrupt));
      release.countDown();
      assertThat(interrupted.get(10, SECONDS)).isEqualTo(interrupt);
    } finally {
      release.countDown();
      joinPool(pool);
    }
  }

  @J2ktIncompatible
  public void testListeningDecorator_wrappedCheckedFailureKeepsWorker() throws Exception {
    checkFailureKeepsWorker(false, new Exception());
  }

  @J2ktIncompatible
  public void testListeningDecorator_wrappedUncheckedFailureKeepsWorker() throws Exception {
    checkFailureKeepsWorker(false, new IllegalArgumentException());
  }

  @J2ktIncompatible
  public void testListeningDecorator_reusedCheckedFailureKeepsWorker() throws Exception {
    checkFailureKeepsWorker(true, new Exception());
  }

  @J2ktIncompatible
  public void testListeningDecorator_reusedUncheckedFailureKeepsWorker() throws Exception {
    checkFailureKeepsWorker(true, new IllegalArgumentException());
  }

  @J2ktIncompatible
  private static void checkFailureKeepsWorker(boolean reuse, Exception failure) throws Exception {
    AtomicReference<Throwable> uncaught = new AtomicReference<>();
    SettableFuture<Thread> originalWorker = SettableFuture.create();
    SettableFuture<Throwable> hookCause = SettableFuture.create();
    AtomicReference<Throwable> hookArgument = new AtomicReference<>();
    ThreadFactory factory =
        runnable -> {
          Thread thread = new Thread(runnable);
          thread.setUncaughtExceptionHandler((unused, thrown) -> uncaught.set(thrown));
          return thread;
        };
    ThreadPoolExecutor pool =
        new ThreadPoolExecutor(1, 1, 0, SECONDS, new ArrayBlockingQueue<>(1), factory) {
          @Override
          public Future<?> submit(Runnable runnable) {
            if (reuse && runnable instanceof RunnableFuture) {
              execute(runnable);
              return (RunnableFuture<?>) runnable;
            }
            return super.submit(runnable);
          }

          @Override
          protected void afterExecute(Runnable runnable, Throwable thrown) {
            if (!hookCause.isDone()) {
              hookArgument.set(thrown);
              try {
                ((Future<?>) runnable).get();
                hookCause.set(null);
              } catch (ExecutionException e) {
                hookCause.set(e.getCause());
              } catch (InterruptedException e) {
                hookCause.setException(e);
              }
            }
          }
        };
    try {
      Callable<Void> body =
          () -> {
            originalWorker.set(Thread.currentThread());
            throw failure;
          };
      Future<?> result = listeningDecorator(pool).submit(body);
      ExecutionException e = assertThrows(ExecutionException.class, () -> result.get(10, SECONDS));
      assertSame(failure, e.getCause());
      Throwable reported = hookCause.get(10, SECONDS);
      assertNotNull(reported);
      assertSame(failure, getRootCause(reported));
      Thread first = originalWorker.get(10, SECONDS);
      Thread next = pool.submit((Callable<Thread>) Thread::currentThread).get(10, SECONDS);
      if (first != next) {
        first.join(SECONDS.toMillis(10));
        assertFalse(first.isAlive());
      }
      assertSame(first, next);
      assertNull(hookArgument.get());
      assertNull(uncaught.get());
    } finally {
      joinPool(pool);
    }
  }

  @J2ktIncompatible
  public void testListeningDecorator_interruptDuringSubmit() throws Exception {
    BlockingQueue<Future<?>> submitted = new ArrayBlockingQueue<>(1);
    CountDownLatch resume = new CountDownLatch(1);
    ScheduledThreadPoolExecutor delegate =
        new ScheduledThreadPoolExecutor(1, r -> null) {
          @Override
          protected <V> RunnableScheduledFuture<V> decorateTask(
              Runnable command, RunnableScheduledFuture<V> task) {
            submitted.add(task);
            assertTrue(Uninterruptibles.awaitUninterruptibly(resume, 10, SECONDS));
            return task;
          }
        };
    delegate.setRemoveOnCancelPolicy(true);
    FutureTask<List<Future<Integer>>> caller =
        new FutureTask<>(
            () ->
                listeningDecorator(delegate).invokeAll(ImmutableList.of(Callables.returning(42))));
    Thread thread = new Thread(caller);
    thread.start();
    try {
      Future<?> handle = submitted.poll(10, SECONDS);
      assertNotNull(handle);
      // Interrupt the bulk caller before its delegate submit has returned the handle.
      thread.interrupt();
      resume.countDown();
      ExecutionException failure =
          assertThrows(ExecutionException.class, () -> caller.get(10, SECONDS));
      assertThat(failure).hasCauseThat().isInstanceOf(InterruptedException.class);
      assertTrue(handle.isCancelled());
      assertThat(delegate.getQueue()).isEmpty();
    } finally {
      resume.countDown();
      delegate.shutdownNow();
      joinPool(delegate);
    }
  }

  @J2ktIncompatible
  public void testListeningDecorator_bulkTimeout() throws Exception {
    ScheduledThreadPoolExecutor delegate = new ScheduledThreadPoolExecutor(1, r -> null);
    delegate.setRemoveOnCancelPolicy(true);
    ListeningExecutorService service = listeningDecorator(delegate);
    List<Callable<Integer>> tasks = nCopies(2, Callables.returning(42));
    try {
      for (long timeout : new long[] {0, 20}) {
        for (Future<Integer> future : service.invokeAll(tasks, timeout, MILLISECONDS)) {
          assertThat(future).isInstanceOf(ListenableFuture.class);
          assertTrue(future.isCancelled());
        }
        assertThat(delegate.getQueue()).isEmpty();
      }
      assertThrows(TimeoutException.class, () -> service.invokeAny(tasks, 0, NANOSECONDS));
      assertThat(delegate.getQueue()).isEmpty();
    } finally {
      delegate.shutdownNow();
      joinPool(delegate);
    }
  }

  @J2ktIncompatible
  public void testListeningDecorator_bulkInterruption() throws Exception {
    ScheduledThreadPoolExecutor delegate = new ScheduledThreadPoolExecutor(1, r -> null);
    delegate.setRemoveOnCancelPolicy(true);
    ListeningExecutorService service = listeningDecorator(delegate);
    try {
      for (Callable<?> call : bulkCalls(service)) {
        Thread.currentThread().interrupt();
        assertThrows(InterruptedException.class, call::call);
        assertThat(delegate.getQueue()).isEmpty();
      }
    } finally {
      Thread.interrupted();
      delegate.shutdownNow();
      joinPool(delegate);
    }
  }

  @J2ktIncompatible
  public void testListeningDecorator_bulkRejection() throws Exception {
    ScheduledThreadPoolExecutor delegate =
        new ScheduledThreadPoolExecutor(1, r -> null) {
          @Override
          protected <V> RunnableScheduledFuture<V> decorateTask(
              Runnable command, RunnableScheduledFuture<V> task) {
            if (!getQueue().isEmpty()) {
              throw new RejectedExecutionException();
            }
            return task;
          }
        };
    delegate.setRemoveOnCancelPolicy(true);
    ListeningExecutorService service = listeningDecorator(delegate);
    try {
      for (Callable<?> call : bulkCalls(service)) {
        assertThrows(RejectedExecutionException.class, call::call);
        assertThat(delegate.getQueue()).isEmpty();
      }
    } finally {
      delegate.shutdownNow();
      joinPool(delegate);
    }
  }

  @J2ktIncompatible
  private static List<Callable<?>> bulkCalls(ListeningExecutorService service) {
    List<Callable<Integer>> tasks = nCopies(2, Callables.returning(42));
    return ImmutableList.of(
        () -> service.invokeAll(tasks),
        () -> service.invokeAll(tasks, 10, SECONDS),
        () -> service.invokeAny(tasks),
        () -> service.invokeAny(tasks, 10, SECONDS));
  }

  @J2ktIncompatible
  public void testListeningDecorator_invokeAnyCancelsLoser() throws Exception {
    ScheduledThreadPoolExecutor delegate = new ScheduledThreadPoolExecutor(1, r -> null);
    ListeningExecutorService service = listeningDecorator(delegate);
    List<Callable<Integer>> tasks =
        ImmutableList.of(Callables.returning(1), Callables.returning(2));
    try {
      for (boolean timed : new boolean[] {false, true}) {
        FutureTask<Integer> caller =
            new FutureTask<>(
                () -> timed ? service.invokeAny(tasks, 10, SECONDS) : service.invokeAny(tasks));
        new Thread(caller).start();
        try {
          Runnable winner = delegate.getQueue().poll(10, SECONDS);
          Runnable loser = delegate.getQueue().poll(10, SECONDS);
          assertNotNull(winner);
          assertNotNull(loser);
          winner.run();
          assertThat(caller.get(10, SECONDS)).isEqualTo(1);
          assertTrue(((Future<?>) loser).isCancelled());
        } finally {
          caller.cancel(true);
        }
      }
    } finally {
      delegate.shutdownNow();
      joinPool(delegate);
    }
  }

  @J2ktIncompatible
  public void testListeningDecorator_inlineCompletion() throws Exception {
    ListeningExecutorService service =
        listeningDecorator(Executors.unconfigurableExecutorService(newDirectExecutorService()));
    RuntimeException failure = new RuntimeException();
    Callable<Integer> fail =
        () -> {
          throw failure;
        };
    List<Callable<Integer>> tasks = ImmutableList.of(fail, Callables.returning(42));
    try {
      ListenableFuture<?> completed = service.submit(EMPTY_RUNNABLE, 42);
      assertThat(completed.get(10, SECONDS)).isEqualTo(42);
      assertFalse(completed.cancel(true));
      assertListenerRunImmediately(completed);
      assertExecutionException(service.submit(fail), failure);
      for (boolean timed : new boolean[] {false, true}) {
        List<Future<Integer>> results =
            timed ? service.invokeAll(tasks, 10, SECONDS) : service.invokeAll(tasks);
        assertExecutionException(results.get(0), failure);
        assertThat(results.get(1)).isInstanceOf(ListenableFuture.class);
        assertThat(results.get(1).get(10, SECONDS)).isEqualTo(42);
        assertThat(timed ? service.invokeAny(tasks, 10, SECONDS) : service.invokeAny(tasks))
            .isEqualTo(42);
      }
      assertThat(service.invokeAll(ImmutableList.of())).isEmpty();
      assertThrows(IllegalArgumentException.class, () -> service.invokeAny(ImmutableList.of()));
      assertThrows(NullPointerException.class, () -> service.invokeAll(tasks, 0, null));
      assertThrows(
          NullPointerException.class, () -> service.invokeAll(asList(null, fail), 0, SECONDS));
    } finally {
      joinPool(service);
    }
  }

  private static final class ThrowingRunnable implements Runnable {
    final int throwAfterCount;
    final RuntimeException thrown;
    int count;

    ThrowingRunnable(int throwAfterCount, RuntimeException thrown) {
      this.throwAfterCount = throwAfterCount;
      this.thrown = thrown;
    }

    @Override
    public void run() {
      if (++count >= throwAfterCount) {
        throw thrown;
      }
    }
  }

  private static void assertExecutionException(Future<?> future, Exception expectedCause)
      throws Exception {
    try {
      future.get();
      fail("Expected ExecutionException");
    } catch (ExecutionException e) {
      assertThat(e).hasCauseThat().isEqualTo(expectedCause);
    }
  }

  /** invokeAny(null) throws NPE */
  @J2ktIncompatible
  public void testInvokeAnyImpl_nullTasks() throws Exception {
    ListeningExecutorService e = newDirectExecutorService();
    try {
      invokeAnyImpl(e, null, false, 0, NANOSECONDS);
      fail();
    } catch (NullPointerException success) {
    } finally {
      joinPool(e);
    }
  }

  /** invokeAny(empty collection) throws IAE */
  @J2ktIncompatible
  public void testInvokeAnyImpl_emptyTasks() throws Exception {
    ListeningExecutorService e = newDirectExecutorService();
    try {
      invokeAnyImpl(e, new ArrayList<Callable<String>>(), false, 0, NANOSECONDS);
      fail();
    } catch (IllegalArgumentException success) {
    } finally {
      joinPool(e);
    }
  }

  /** invokeAny(c) throws NPE if c has null elements */
  @J2ktIncompatible
  public void testInvokeAnyImpl_nullElement() throws Exception {
    ListeningExecutorService e = newDirectExecutorService();
    List<Callable<Integer>> l = new ArrayList<>();
    l.add(() -> {
      throw new ArithmeticException("/ by zero");
    });
    l.add(null);
    try {
      invokeAnyImpl(e, l, false, 0, NANOSECONDS);
      fail();
    } catch (NullPointerException success) {
    } finally {
      joinPool(e);
    }
  }

  /** invokeAny(c) throws ExecutionException if no task in c completes */
  @J2ktIncompatible
  public void testInvokeAnyImpl_noTaskCompletes() throws Exception {
    ListeningExecutorService e = newDirectExecutorService();
    List<Callable<String>> l = new ArrayList<>();
    l.add(() -> {
      throw new NullPointerException();
    });
    try {
      invokeAnyImpl(e, l, false, 0, NANOSECONDS);
      fail();
    } catch (ExecutionException success) {
      assertThat(success).hasCauseThat().isInstanceOf(NullPointerException.class);
    } finally {
      joinPool(e);
    }
  }

  private static final String TEST_STRING = "a test string";

  /** invokeAny(c) returns result of some task in c if at least one completes */
  @J2ktIncompatible
  public void testInvokeAnyImpl() throws Exception {
    ListeningExecutorService e = newDirectExecutorService();
    try {
      List<Callable<String>> l = new ArrayList<>();
      l.add(() -> TEST_STRING);
      l.add(() -> TEST_STRING);
      String result = invokeAnyImpl(e, l, false, 0, NANOSECONDS);
      assertThat(result).isEqualTo(TEST_STRING);
    } finally {
      joinPool(e);
    }
  }

  @J2ktIncompatible
  private static void assertListenerRunImmediately(ListenableFuture<?> future) {
    CountingRunnable listener = new CountingRunnable();
    future.addListener(listener, directExecutor());
    assertEquals(1, listener.count);
  }

  private static final class CountingRunnable implements Runnable {
    int count;

    @Override
    public void run() {
      count++;
    }
  }

  @AndroidIncompatible // Mocking ExecutorService is forbidden there. TODO(b/218700094): Don't mock.
  @J2ktIncompatible
  public void testAddDelayedShutdownHook_success() throws InterruptedException {
    TestApplication application = new TestApplication();
    ExecutorService service = mock(ExecutorService.class);
    application.addDelayedShutdownHook(service, 2, SECONDS);
    verify(service, never()).shutdown();
    application.shutdown();
    InOrder shutdownFirst = inOrder(service);
    shutdownFirst.verify(service).shutdown();
    shutdownFirst.verify(service).awaitTermination(2, SECONDS);
  }

  @AndroidIncompatible // Mocking ExecutorService is forbidden there. TODO(b/218700094): Don't mock.
  @J2ktIncompatible
  public void testAddDelayedShutdownHook_interrupted() throws InterruptedException {
    TestApplication application = new TestApplication();
    ExecutorService service = mock(ExecutorService.class);
    application.addDelayedShutdownHook(service, 2, SECONDS);
    when(service.awaitTermination(2, SECONDS)).thenThrow(new InterruptedException());
    application.shutdown();
    verify(service).shutdown();
  }

  @J2ktIncompatible
  public void testGetExitingExecutorService_executorSetToUseDaemonThreads() {
    TestApplication application = new TestApplication();
    ThreadPoolExecutor executor =
        new ThreadPoolExecutor(1, 2, 3, SECONDS, new ArrayBlockingQueue<Runnable>(1));
    assertThat(application.getExitingExecutorService(executor)).isNotNull();
    assertTrue(executor.getThreadFactory().newThread(() -> {}).isDaemon());
  }

  @AndroidIncompatible // Mocking ExecutorService is forbidden there. TODO(b/218700094): Don't mock.
  @J2ktIncompatible
  public void testGetExitingExecutorService_executorDelegatesToOriginal() {
    TestApplication application = new TestApplication();
    ThreadPoolExecutor executor = mock(ThreadPoolExecutor.class);
    ThreadFactory threadFactory = mock(ThreadFactory.class);
    when(executor.getThreadFactory()).thenReturn(threadFactory);
    application.getExitingExecutorService(executor).execute(EMPTY_RUNNABLE);
    verify(executor).execute(EMPTY_RUNNABLE);
  }

  @AndroidIncompatible // Mocking ExecutorService is forbidden there. TODO(b/218700094): Don't mock.
  @J2ktIncompatible
  public void testGetExitingExecutorService_shutdownHookRegistered() throws InterruptedException {
    TestApplication application = new TestApplication();
    ThreadPoolExecutor executor = mock(ThreadPoolExecutor.class);
    ThreadFactory threadFactory = mock(ThreadFactory.class);
    when(executor.getThreadFactory()).thenReturn(threadFactory);
    ExecutorService unused = application.getExitingExecutorService(executor);
    application.shutdown();
    verify(executor).shutdown();
  }

  @J2ktIncompatible
  public void testGetExitingScheduledExecutorService_executorSetToUseDaemonThreads() {
    TestApplication application = new TestApplication();
    ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1);
    assertThat(application.getExitingScheduledExecutorService(executor)).isNotNull();
    assertTrue(executor.getThreadFactory().newThread(() -> {}).isDaemon());
  }

  @AndroidIncompatible // Mocking ExecutorService is forbidden there. TODO(b/218700094): Don't mock.
  @J2ktIncompatible
  public void testGetExitingScheduledExecutorService_executorDelegatesToOriginal() {
    TestApplication application = new TestApplication();
    ScheduledThreadPoolExecutor executor = mock(ScheduledThreadPoolExecutor.class);
    ThreadFactory threadFactory = mock(ThreadFactory.class);
    when(executor.getThreadFactory()).thenReturn(threadFactory);
    application.getExitingScheduledExecutorService(executor).execute(EMPTY_RUNNABLE);
    verify(executor).execute(EMPTY_RUNNABLE);
  }

  @AndroidIncompatible // Mocking ExecutorService is forbidden there. TODO(b/218700094): Don't mock.
  @J2ktIncompatible
  public void testGetScheduledExitingExecutorService_shutdownHookRegistered()
      throws InterruptedException {
    TestApplication application = new TestApplication();
    ScheduledThreadPoolExecutor executor = mock(ScheduledThreadPoolExecutor.class);
    ThreadFactory threadFactory = mock(ThreadFactory.class);
    when(executor.getThreadFactory()).thenReturn(threadFactory);
    ScheduledExecutorService unused = application.getExitingScheduledExecutorService(executor);
    application.shutdown();
    verify(executor).shutdown();
  }

  @J2ktIncompatible
  public void testPlatformThreadFactory_default() {
    ThreadFactory factory = MoreExecutors.platformThreadFactory();
    assertThat(factory).isNotNull();
    // Executors#defaultThreadFactory() may return a new instance each time.
    assertThat(factory.getClass()).isEqualTo(Executors.defaultThreadFactory().getClass());
  }

  @J2ktIncompatible
  public void testThreadRenaming() {
    Executor renamingExecutor =
        renamingDecorator(newDirectExecutorService(), Suppliers.ofInstance("FooBar"));
    String oldName = Thread.currentThread().getName();
    renamingExecutor.execute(
        () -> assertThat(Thread.currentThread().getName()).isEqualTo("FooBar"));
    assertThat(Thread.currentThread().getName()).isEqualTo(oldName);
  }

  @J2ktIncompatible
  public void testExecutors_nullCheck() throws Exception {
    new ClassSanityTester()
        .setDefault(RateLimiter.class, RateLimiter.create(1.0))
        .forAllPublicStaticMethods(MoreExecutors.class)
        .thatReturn(Executor.class)
        .testNulls();
  }

  @J2ktIncompatible
  private static class TestApplication extends Application {
    @GuardedBy("this")
    private final List<Thread> hooks = new ArrayList<>();

    @Override
    synchronized void addShutdownHook(Thread hook) {
      hooks.add(hook);
    }

    synchronized void shutdown() throws InterruptedException {
      for (Thread hook : hooks) {
        hook.start();
      }
      for (Thread hook : hooks) {
        hook.join();
      }
    }
  }

  /* Half of a 1-second timeout in nanoseconds */
  private static final long HALF_SECOND_NANOS = NANOSECONDS.convert(1L, SECONDS) / 2;

  @J2ktIncompatible
  public void testShutdownAndAwaitTermination_immediateShutdown() {
    ExecutorService service = Executors.newSingleThreadExecutor();
    assertTrue(shutdownAndAwaitTermination(service, 1L, SECONDS));
    assertTrue(service.isTerminated());
  }

  @AndroidIncompatible // Mocking ExecutorService is forbidden there. TODO(b/218700094): Don't mock.
  @J2ktIncompatible
  public void testShutdownAndAwaitTermination_immediateShutdownInternal() throws Exception {
    ExecutorService service = mock(ExecutorService.class);
    when(service.awaitTermination(HALF_SECOND_NANOS, NANOSECONDS)).thenReturn(true);
    when(service.isTerminated()).thenReturn(true);
    assertTrue(shutdownAndAwaitTermination(service, 1L, SECONDS));
    verify(service).shutdown();
    verify(service).awaitTermination(HALF_SECOND_NANOS, NANOSECONDS);
  }

  @AndroidIncompatible // Mocking ExecutorService is forbidden there. TODO(b/218700094): Don't mock.
  @J2ktIncompatible
  public void testShutdownAndAwaitTermination_forcedShutDownInternal() throws Exception {
    ExecutorService service = mock(ExecutorService.class);
    when(service.awaitTermination(HALF_SECOND_NANOS, NANOSECONDS))
        .thenReturn(false)
        .thenReturn(true);
    when(service.isTerminated()).thenReturn(true);
    assertTrue(shutdownAndAwaitTermination(service, 1L, SECONDS));
    verify(service).shutdown();
    verify(service, times(2)).awaitTermination(HALF_SECOND_NANOS, NANOSECONDS);
    verify(service).shutdownNow();
  }

  @AndroidIncompatible // Mocking ExecutorService is forbidden there. TODO(b/218700094): Don't mock.
  @J2ktIncompatible
  public void testShutdownAndAwaitTermination_nonTerminationInternal() throws Exception {
    ExecutorService service = mock(ExecutorService.class);
    when(service.awaitTermination(HALF_SECOND_NANOS, NANOSECONDS))
        .thenReturn(false)
        .thenReturn(false);
    assertFalse(shutdownAndAwaitTermination(service, 1L, SECONDS));
    verify(service).shutdown();
    verify(service, times(2)).awaitTermination(HALF_SECOND_NANOS, NANOSECONDS);
    verify(service).shutdownNow();
  }

  @AndroidIncompatible // Mocking ExecutorService is forbidden there. TODO(b/218700094): Don't mock.
  @J2ktIncompatible
  public void testShutdownAndAwaitTermination_interruptedInternal() throws Exception {
    ExecutorService service = mock(ExecutorService.class);
    when(service.awaitTermination(HALF_SECOND_NANOS, NANOSECONDS))
        .thenThrow(new InterruptedException());

    AtomicBoolean terminated = new AtomicBoolean();
    // we need to keep this in a flag because t.isInterrupted() returns false after t.join()
    AtomicBoolean interrupted = new AtomicBoolean();
    // we need to use another thread because it will be interrupted and thus using
    // the current one, owned by JUnit, would make the test fail
    Thread thread =
        new Thread(() -> {
          terminated.set(shutdownAndAwaitTermination(service, 1L, SECONDS));
          interrupted.set(Thread.currentThread().isInterrupted());
        });
    thread.start();
    thread.join();
    verify(service).shutdown();
    verify(service).awaitTermination(HALF_SECOND_NANOS, NANOSECONDS);
    verify(service).shutdownNow();
    assertTrue(interrupted.get());
    assertFalse(terminated.get());
  }

  @J2ktIncompatible
  private static void joinPool(ExecutorService exec) throws InterruptedException {
    exec.shutdown();
    assertThat(exec.awaitTermination(100, MILLISECONDS)).isTrue();
  }
}
