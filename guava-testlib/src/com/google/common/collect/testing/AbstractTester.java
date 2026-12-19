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

package com.google.common.collect.testing;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import junit.framework.TestCase;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.After;
import org.junit.Before;

/**
 * This abstract base class for testers allows the framework to inject needed information after
 * JUnit constructs the instances.
 *
 * <p>This class is emulated in GWT.
 *
 * @param <G> the type of the test generator required by this tester. An instance of G should
 *     somehow provide an instance of the class under test, plus any other information required to
 *     parameterize the test.
 * @author George van den Driessche
 */
// Note: @Before/@After annotations are deliberate so testers run under JUnit 4 while retaining
// extends TestCase for binary and source compatibility with JUnit 3 callers.
@GwtCompatible
@NullMarked
public class AbstractTester<G> extends TestCase {
  private G subjectGenerator;
  private @Nullable String suiteName;
  private @Nullable Runnable setUp;
  private @Nullable Runnable tearDown;

  @J2ktIncompatible // JUnit 3 execution
  @GwtIncompatible // TestCase.runBare
  @Override
  public void runBare() throws Throwable {
    try {
      super.runBare();
    } catch (AssertionError failure) {
      try {
        @Nullable Object generator = subjectGenerator;
        // Diagnostics must also terminate for wrappers that keep producing fresh generators.
        for (int depth = 0; generator != null && depth < 32; depth++) {
          @Nullable Object inner;
          if (generator instanceof OneSizeTestContainerGenerator) {
            inner = ((OneSizeTestContainerGenerator<?, ?>) generator).getInnerGenerator();
          } else if (generator instanceof DerivedGenerator) {
            inner = ((DerivedGenerator) generator).getInnerGenerator();
          } else {
            break;
          }
          if (inner == null) {
            break;
          }
          generator = inner;
        }
        if (generator != null) {
          failure.addSuppressed(new TestFailureContext(suiteName, generator.getClass().getName()));
        }
      } catch (RuntimeException | Error contextFailure) {
        if (contextFailure instanceof VirtualMachineError
            || contextFailure instanceof ThreadDeath) {
          throw contextFailure;
        }
        if (contextFailure != failure) {
          failure.addSuppressed(contextFailure);
        }
      }
      throw failure;
    }
  }

  @J2ktIncompatible // JUnit 3 execution
  @GwtIncompatible // JUnit 3 execution
  private static final class TestFailureContext extends Throwable {
    private static final long serialVersionUID = 0;

    TestFailureContext(@Nullable String suiteName, String generatorName) {
      super("Test suite '" + suiteName + "' uses generator " + generatorName);
    }

    @Override
    public synchronized Throwable fillInStackTrace() {
      return this;
    }
  }

  // public so that it can be referenced in generated GWT tests.
  @Before
  @Override
  public void setUp() throws Exception {
    if (setUp != null) {
      setUp.run();
    }
  }

  // public so that it can be referenced in generated GWT tests.
  @After
  @Override
  public void tearDown() throws Exception {
    if (tearDown != null) {
      tearDown.run();
    }
  }

  // public so that it can be referenced in generated GWT tests.
  public final void init(
      G subjectGenerator, String suiteName, @Nullable Runnable setUp, @Nullable Runnable tearDown) {
    this.subjectGenerator = subjectGenerator;
    this.suiteName = suiteName;
    this.setUp = setUp;
    this.tearDown = tearDown;
  }

  // public so that it can be referenced in generated GWT tests.
  public final void init(G subjectGenerator, String suiteName) {
    init(subjectGenerator, suiteName, null, null);
  }

  public G getSubjectGenerator() {
    return subjectGenerator;
  }

  /** Returns the name of the test method invoked by this test instance. */
  @J2ktIncompatible
  @GwtIncompatible // not used under GWT, and super.getName() is not available under J2CL
  public final String getTestMethodName() {
    return super.getName();
  }

  @J2ktIncompatible
  @GwtIncompatible // not used under GWT, and super.getName() is not available under J2CL
  @Override
  public String getName() {
    return super.getName() + '[' + suiteName + ']';
  }

  /**
   * Asserts that the given object is null, with a better failure message than {@link
   * TestCase#assertNull(String, Object)}.
   *
   * <p>The {@link TestCase} version (which is from JUnit 3) produces a failure message that does
   * not include the value of the object.
   *
   * @since 33.4.0
   */
  public static void assertNull(String message, @Nullable Object object) {
    assertEquals(message, null, object);
  }
}
