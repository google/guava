/*
 * Copyright (C) 2012 The Guava Authors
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

package com.google.common.io;

import static com.google.common.base.Throwables.throwIfInstanceOf;
import static com.google.common.base.Throwables.throwIfUnchecked;
import static com.google.common.truth.Truth.assertThat;

import com.google.common.collect.ImmutableSet;
import java.io.Closeable;
import java.io.IOException;
import junit.framework.TestCase;
import org.jspecify.annotations.NullUnmarked;
import org.jspecify.annotations.Nullable;

/**
 * Tests for {@link Closer}.
 *
 * @author Colin Decker
 */
@NullUnmarked
public class CloserTest extends TestCase {

  public void testNoExceptionsThrown() throws IOException {
    Closer closer = Closer.create();

    TestCloseable c1 = closer.register(TestCloseable.normal());
    TestCloseable c2 = closer.register(TestCloseable.normal());
    TestCloseable c3 = closer.register(TestCloseable.normal());

    assertFalse(c1.isClosed());
    assertFalse(c2.isClosed());
    assertFalse(c3.isClosed());

    closer.close();

    assertTrue(c1.isClosed());
    assertTrue(c2.isClosed());
    assertTrue(c3.isClosed());
  }

  public void testExceptionThrown_fromTryBlock() {
    Closer closer = Closer.create();

    TestCloseable c1 = closer.register(TestCloseable.normal());
    TestCloseable c2 = closer.register(TestCloseable.normal());

    IOException exception = new IOException();

    try {
      try {
        throw exception;
      } catch (Throwable e) {
        throw closer.rethrow(e);
      } finally {
        closer.close();
      }
    } catch (Throwable caught) {
      assertThat(caught).isEqualTo(exception);
    }

    assertTrue(c1.isClosed());
    assertTrue(c2.isClosed());
    assertThat(exception.getSuppressed()).isEmpty();
  }

  public void testExceptionThrown_whenCreatingCloseables() {
    Closer closer = Closer.create();

    TestCloseable c1 = null;
    TestCloseable c2 = null;
    TestCloseable c3 = null;
    try {
      try {
        c1 = closer.register(TestCloseable.normal());
        c2 = closer.register(TestCloseable.normal());
        c3 = closer.register(TestCloseable.throwsOnCreate());
      } catch (Throwable e) {
        throw closer.rethrow(e);
      } finally {
        closer.close();
      }
    } catch (Throwable caught) {
      assertThat(caught).isInstanceOf(IOException.class);
      assertThat(caught.getSuppressed()).isEmpty();
    }

    assertTrue(c1.isClosed());
    assertTrue(c2.isClosed());
    assertThat(c3).isNull();
  }

  public void testExceptionThrown_whileClosingLastCloseable() {
    Closer closer = Closer.create();

    IOException exception = new IOException();

    // c1 is added first, closed last
    TestCloseable c1 = closer.register(TestCloseable.throwsOnClose(exception));
    TestCloseable c2 = closer.register(TestCloseable.normal());

    try {
      closer.close();
    } catch (Throwable caught) {
      assertThat(caught).isEqualTo(exception);
    }

    assertTrue(c1.isClosed());
    assertTrue(c2.isClosed());
    assertThat(exception.getSuppressed()).isEmpty();
  }

  public void testExceptionThrown_whileClosingFirstCloseable() {
    Closer closer = Closer.create();

    IOException exception = new IOException();

    // c2 is added last, closed first
    TestCloseable c1 = closer.register(TestCloseable.normal());
    TestCloseable c2 = closer.register(TestCloseable.throwsOnClose(exception));

    try {
      closer.close();
    } catch (Throwable caught) {
      assertThat(caught).isEqualTo(exception);
    }

    assertTrue(c1.isClosed());
    assertTrue(c2.isClosed());
    assertThat(exception.getSuppressed()).isEmpty();
  }

  public void testCloseExceptionsSuppressed_whenExceptionThrownFromTryBlock() {
    Closer closer = Closer.create();

    IOException tryException = new IOException();
    IOException c1Exception = new IOException();
    IOException c2Exception = new IOException();

    TestCloseable c1 = closer.register(TestCloseable.throwsOnClose(c1Exception));
    TestCloseable c2 = closer.register(TestCloseable.throwsOnClose(c2Exception));

    try {
      try {
        throw tryException;
      } catch (Throwable e) {
        throw closer.rethrow(e);
      } finally {
        closer.close();
      }
    } catch (Throwable caught) {
      assertThat(caught).isEqualTo(tryException);
    }

    assertTrue(c1.isClosed());
    assertTrue(c2.isClosed());
    assertThat(tryException.getSuppressed())
        .asList()
        .containsExactly(c2Exception, c1Exception)
        .inOrder();
  }

  public void testCloseExceptionsSuppressed_whenExceptionThrownClosingFirstCloseable() {
    Closer closer = Closer.create();

    IOException c1Exception = new IOException();
    IOException c2Exception = new IOException();
    IOException c3Exception = new IOException();

    TestCloseable c1 = closer.register(TestCloseable.throwsOnClose(c1Exception));
    TestCloseable c2 = closer.register(TestCloseable.throwsOnClose(c2Exception));
    TestCloseable c3 = closer.register(TestCloseable.throwsOnClose(c3Exception));

    try {
      closer.close();
    } catch (Throwable caught) {
      assertThat(caught).isEqualTo(c3Exception);
    }

    assertTrue(c1.isClosed());
    assertTrue(c2.isClosed());
    assertTrue(c3.isClosed());
    assertThat(c3Exception.getSuppressed())
        .asList()
        .containsExactly(c2Exception, c1Exception)
        .inOrder();
  }

  public void testRuntimeExceptions() {
    Closer closer = Closer.create();

    RuntimeException tryException = new RuntimeException();
    RuntimeException c1Exception = new RuntimeException();
    RuntimeException c2Exception = new RuntimeException();

    TestCloseable c1 = closer.register(TestCloseable.throwsOnClose(c1Exception));
    TestCloseable c2 = closer.register(TestCloseable.throwsOnClose(c2Exception));

    try {
      try {
        throw tryException;
      } catch (Throwable e) {
        throw closer.rethrow(e);
      } finally {
        closer.close();
      }
    } catch (Throwable caught) {
      assertThat(caught).isEqualTo(tryException);
    }

    assertTrue(c1.isClosed());
    assertTrue(c2.isClosed());
    assertThat(tryException.getSuppressed())
        .asList()
        .containsExactly(c2Exception, c1Exception)
        .inOrder();
  }

  public void testErrors() {
    Closer closer = Closer.create();

    Error c1Exception = new Error();
    Error c2Exception = new Error();
    Error c3Exception = new Error();

    TestCloseable c1 = closer.register(TestCloseable.throwsOnClose(c1Exception));
    TestCloseable c2 = closer.register(TestCloseable.throwsOnClose(c2Exception));
    TestCloseable c3 = closer.register(TestCloseable.throwsOnClose(c3Exception));

    try {
      closer.close();
    } catch (Throwable caught) {
      assertThat(caught).isEqualTo(c3Exception);
    }

    assertTrue(c1.isClosed());
    assertTrue(c2.isClosed());
    assertTrue(c3.isClosed());
    assertThat(c3Exception.getSuppressed())
        .asList()
        .containsExactly(c2Exception, c1Exception)
        .inOrder();
  }

  public void testSuppressingSuppressor() {
    Closer closer = Closer.create();

    IOException thrownException = new IOException();
    IOException c1Exception = new IOException();
    RuntimeException c2Exception = new RuntimeException();

    TestCloseable c1 = closer.register(TestCloseable.throwsOnClose(c1Exception));
    TestCloseable c2 = closer.register(TestCloseable.throwsOnClose(c2Exception));
    try {
      try {
        throw thrownException;
      } catch (Throwable e) {
        throw closer.rethrow(thrownException, IOException.class);
      } finally {
        assertThat(thrownException.getSuppressed()).isEmpty();
        closer.close();
      }
    } catch (IOException caught) {
      assertThat(caught).isEqualTo(thrownException);
    }

    assertTrue(c1.isClosed());
    assertTrue(c2.isClosed());

    ImmutableSet<Throwable> suppressed = ImmutableSet.copyOf(thrownException.getSuppressed());
    assertEquals(2, suppressed.size());

    assertEquals(ImmutableSet.of(c1Exception, c2Exception), suppressed);
  }

  public void testNullCloseable() throws IOException {
    Closer closer = Closer.create();
    closer.register(null);
    closer.close();
  }

  private static class TestCloseable implements Closeable {

    private final @Nullable Throwable throwOnClose;
    private boolean closed;

    static TestCloseable normal() {
      return new TestCloseable(null);
    }

    static TestCloseable throwsOnClose(Throwable throwOnClose) {
      return new TestCloseable(throwOnClose);
    }

    static TestCloseable throwsOnCreate() throws IOException {
      throw new IOException();
    }

    private TestCloseable(@Nullable Throwable throwOnClose) {
      this.throwOnClose = throwOnClose;
    }

    boolean isClosed() {
      return closed;
    }

    @Override
    public void close() throws IOException {
      closed = true;
      if (throwOnClose != null) {
        throwIfInstanceOf(throwOnClose, IOException.class);
        throwIfUnchecked(throwOnClose);
        throw new AssertionError(throwOnClose);
      }
    }
  }
}
