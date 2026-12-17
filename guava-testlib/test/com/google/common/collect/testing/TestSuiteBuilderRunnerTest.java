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

package com.google.common.collect.testing;

import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static java.util.Collections.singletonList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.common.collect.testing.features.CollectionFeature;
import com.google.errorprone.annotations.DoNotCall;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.NullMarked;
import org.junit.Ignore;
import org.junit.Test;
import org.junit.internal.builders.AllDefaultPossibilitiesBuilder;
import org.junit.internal.builders.AnnotatedBuilder;
import org.junit.runner.Description;
import org.junit.runner.JUnitCore;
import org.junit.runner.Result;
import org.junit.runner.RunWith;
import org.junit.runner.Runner;
import org.junit.runner.manipulation.Filter;
import org.junit.runner.manipulation.NoTestsRemainException;
import org.junit.runner.manipulation.Ordering;
import org.junit.runner.manipulation.Sorter;
import org.junit.runners.model.InitializationError;

/** Unit tests for {@link TestSuiteBuilderRunner}. */
@AndroidIncompatible // test-suite builders
public class TestSuiteBuilderRunnerTest {
  private static final class SingleTesterBuilder
      extends FeatureSpecificTestSuiteBuilder<SingleTesterBuilder, String> {
    @SuppressWarnings("rawtypes") // class literals
    @Override
    protected List<Class<? extends AbstractTester>> getTesters() {
      return singletonList(MyTester.class);
    }
  }

  private static SingleTesterBuilder newBuilder(String name) {
    return new SingleTesterBuilder()
        .usingGenerator(name)
        .named(name)
        .withFeatures(CollectionFeature.NONE);
  }

  static final class SuiteReturningRunnerFixture {
    private SuiteReturningRunnerFixture() {}

    public static Runner suite() {
      return TestSuiteBuilderRunner.fromBuilder(newBuilder("runner"));
    }
  }

  static final class SuiteRunnerMethodFixture {
    private SuiteRunnerMethodFixture() {}

    public static Runner suiteRunner() {
      return TestSuiteBuilderRunner.fromBuilder(newBuilder("suiteRunner"));
    }
  }

  static final class SuiteRunnerPreferredOverSuiteFixture {
    private SuiteRunnerPreferredOverSuiteFixture() {}

    public static Runner suiteRunner() {
      return TestSuiteBuilderRunner.fromBuilder(newBuilder("preferredSuiteRunner"));
    }

    @DoNotCall("Only declared to verify suiteRunner() takes precedence over suite()")
    public static String suite() {
      throw new AssertionError("suite() should not be called when suiteRunner() exists");
    }
  }

  static final class DuplicateDescriptionsFixture {
    private DuplicateDescriptionsFixture() {}

    public static List<Runner> suite() {
      return asList(
          TestSuiteBuilderRunner.fromBuilder(newBuilder("dup")),
          TestSuiteBuilderRunner.fromBuilder(newBuilder("dup")));
    }
  }

  static final class SuiteReturningBuilderFixture {
    private SuiteReturningBuilderFixture() {}

    public static FeatureSpecificTestSuiteBuilder<?, ?> suite() {
      return newBuilder("builder");
    }
  }

  static final class SuiteReturningIterableFixture {
    private SuiteReturningIterableFixture() {}

    public static List<FeatureSpecificTestSuiteBuilder<?, ?>> suite() {
      return asList(newBuilder("first"), newBuilder("second"));
    }
  }

  static final class NonStaticSuiteFixture {
    public Runner suite() {
      return TestSuiteBuilderRunner.fromBuilder(newBuilder("nonStatic"));
    }
  }

  static final class UnsupportedReturnTypeFixture {
    private UnsupportedReturnTypeFixture() {}

    public static String suiteRunner() {
      return "not a runner";
    }
  }

  static final class NullReturnFixture {
    private NullReturnFixture() {}

    public static Runner suite() {
      return null;
    }
  }

  static final class EmptySuiteFixture {
    private EmptySuiteFixture() {}

    public static List<Runner> suite() {
      return emptyList();
    }
  }

  static final class MisconfiguredBuilderFixture {
    private MisconfiguredBuilderFixture() {}

    public static FeatureSpecificTestSuiteBuilder<?, ?> suite() {
      return new SingleTesterBuilder();
    }
  }

  static final class MissingSuiteMethodFixture {}

  static final class ThrowingSuiteFixture {
    private ThrowingSuiteFixture() {}

    @DoNotCall("Only invoked reflectively by TestSuiteBuilderRunner")
    public static Runner suite() {
      throw new IllegalStateException("boom");
    }
  }

  @Ignore
  static final class MixedWithAtTestFixture {
    public static Runner suite() {
      return TestSuiteBuilderRunner.fromBuilder(newBuilder("mixed"));
    }

    @Test
    public void strayTestMethod() {}
  }

  @Ignore
  @RunWith(TestSuiteBuilderRunner.class)
  public static final class AnnotatedSuiteRunnerFixture {
    public static Runner suiteRunner() {
      return TestSuiteBuilderRunner.fromBuilder(newBuilder("annotatedFixture"));
    }
  }

  @Test
  public void runsSuiteReturningRunner() throws Exception {
    int before = MyTester.timesTestClassWasRun;
    Result result =
        new JUnitCore().run(new TestSuiteBuilderRunner(SuiteReturningRunnerFixture.class));
    assertTrue(result.wasSuccessful());
    assertEquals(1, result.getRunCount());
    assertEquals(before + 1, MyTester.timesTestClassWasRun);
  }

  @Test
  public void runsSuiteRunnerMethod() throws Exception {
    int before = MyTester.timesTestClassWasRun;
    Result result = new JUnitCore().run(new TestSuiteBuilderRunner(SuiteRunnerMethodFixture.class));
    assertTrue(result.wasSuccessful());
    assertEquals(1, result.getRunCount());
    assertEquals(before + 1, MyTester.timesTestClassWasRun);
  }

  @Test
  public void runsSuiteReturningBuilder() throws Exception {
    int before = MyTester.timesTestClassWasRun;
    Result result =
        new JUnitCore().run(new TestSuiteBuilderRunner(SuiteReturningBuilderFixture.class));
    assertTrue(result.wasSuccessful());
    assertEquals(1, result.getRunCount());
    assertEquals(before + 1, MyTester.timesTestClassWasRun);
  }

  @Test
  public void runsSuiteReturningIterable() throws Exception {
    int before = MyTester.timesTestClassWasRun;
    Result result =
        new JUnitCore().run(new TestSuiteBuilderRunner(SuiteReturningIterableFixture.class));
    assertTrue(result.wasSuccessful());
    assertEquals(2, result.getRunCount());
    assertEquals(before + 2, MyTester.timesTestClassWasRun);
  }

  @Test
  public void rejectsNonStaticSuiteMethod() {
    assertThrows(
        InitializationError.class, () -> new TestSuiteBuilderRunner(NonStaticSuiteFixture.class));
  }

  @Test
  public void rejectsUnsupportedReturnTypeWithMethodNameInMessage() {
    InitializationError error =
        assertThrows(
            InitializationError.class,
            () -> new TestSuiteBuilderRunner(UnsupportedReturnTypeFixture.class));
    assertTrue(error.getCauses().get(0).getMessage().contains(".suiteRunner()"));
  }

  @Test
  public void rejectsNullReturnFromSuiteMethod() {
    assertThrows(
        InitializationError.class, () -> new TestSuiteBuilderRunner(NullReturnFixture.class));
  }

  @Test
  public void rejectsEmptySuite() {
    assertThrows(
        InitializationError.class, () -> new TestSuiteBuilderRunner(EmptySuiteFixture.class));
  }

  @Test
  public void wrapsBuilderRuntimeExceptionInInitializationError() {
    assertThrows(
        InitializationError.class,
        () -> new TestSuiteBuilderRunner(MisconfiguredBuilderFixture.class));
  }

  @Test
  public void rejectsClassWithoutSuiteMethod() {
    assertThrows(
        InitializationError.class,
        () -> new TestSuiteBuilderRunner(MissingSuiteMethodFixture.class));
  }

  @Test
  public void wrapsSuiteInvocationExceptionInInitializationError() {
    assertThrows(
        InitializationError.class, () -> new TestSuiteBuilderRunner(ThrowingSuiteFixture.class));
  }

  @Test
  public void rejectsClassDeclaringAtTestMethods() {
    assertThrows(
        InitializationError.class, () -> new TestSuiteBuilderRunner(MixedWithAtTestFixture.class));
  }

  @Test
  public void filterInvalidatesCachedDescription() throws Exception {
    TestSuiteBuilderRunner runner = new TestSuiteBuilderRunner(SuiteReturningIterableFixture.class);
    assertEquals(2, runner.getDescription().testCount());
    runner.filter(
        new Filter() {
          @Override
          public boolean shouldRun(Description description) {
            return description.isSuite() || description.getDisplayName().contains("[first]");
          }

          @Override
          public String describe() {
            return "only first";
          }
        });
    assertEquals(1, runner.getDescription().testCount());
  }

  @Test
  public void filterRejectingAllTestsThrowsNoTestsRemainException() throws Exception {
    TestSuiteBuilderRunner runner = new TestSuiteBuilderRunner(SuiteReturningIterableFixture.class);
    assertEquals(2, runner.getDescription().testCount());
    assertThrows(
        NoTestsRemainException.class,
        () ->
            runner.filter(
                new Filter() {
                  @Override
                  public boolean shouldRun(Description description) {
                    return false;
                  }

                  @Override
                  public String describe() {
                    return "none";
                  }
                }));
    assertEquals(0, runner.testCount());
  }

  @Test
  public void sortInvalidatesCachedDescription() throws Exception {
    TestSuiteBuilderRunner runner = new TestSuiteBuilderRunner(SuiteReturningIterableFixture.class);
    Description before = runner.getDescription();
    assertTrue(before.getChildren().get(0).getDisplayName().contains("[first]"));
    runner.sort(new Sorter(Comparator.comparing(Description::getDisplayName).reversed()));
    Description after = runner.getDescription();
    assertTrue(after.getChildren().get(0).getDisplayName().contains("[second]"));
  }

  @Test
  public void prefersSuiteRunnerOverSuite() throws Exception {
    TestSuiteBuilderRunner runner =
        new TestSuiteBuilderRunner(SuiteRunnerPreferredOverSuiteFixture.class);
    assertEquals(1, runner.testCount());
    assertTrue(
        runner
            .getDescription()
            .getChildren()
            .get(0)
            .getDisplayName()
            .contains("[preferredSuiteRunner]"));
  }

  @Test
  public void rejectsDuplicateChildDescriptions() {
    assertThrows(
        InitializationError.class,
        () -> new TestSuiteBuilderRunner(DuplicateDescriptionsFixture.class));
  }

  @Test
  public void orderInvalidatesCachedDescription() throws Exception {
    TestSuiteBuilderRunner runner = new TestSuiteBuilderRunner(SuiteReturningIterableFixture.class);
    Description before = runner.getDescription();
    assertTrue(before.getChildren().get(0).getDisplayName().contains("[first]"));
    Ordering reverseOrdering =
        new Ordering() {
          @Override
          protected List<Description> orderItems(Collection<Description> descriptions) {
            List<Description> reversed = new ArrayList<>(descriptions);
            Collections.reverse(reversed);
            return reversed;
          }
        };
    reverseOrdering.apply(runner);
    Description after = runner.getDescription();
    assertTrue(after.getChildren().get(0).getDisplayName().contains("[second]"));
  }

  @Test
  public void runsClassAnnotatedWithTestSuiteBuilderRunner() throws Throwable {
    int before = MyTester.timesTestClassWasRun;
    Runner runner =
        new AnnotatedBuilder(new AllDefaultPossibilitiesBuilder())
            .runnerForClass(AnnotatedSuiteRunnerFixture.class);
    assertTrue(runner instanceof TestSuiteBuilderRunner);
    Result result = new JUnitCore().run(runner);
    assertTrue(result.wasSuccessful());
    assertEquals(1, result.getRunCount());
    assertEquals(before + 1, MyTester.timesTestClassWasRun);
  }

  @Test
  public void fromBuildersVarargsRunsAllBuilders() {
    int before = MyTester.timesTestClassWasRun;
    Runner combined =
        TestSuiteBuilderRunner.fromBuilders(
            "combinedVarargs", newBuilder("varargsFirst"), newBuilder("varargsSecond"));
    Result result = new JUnitCore().run(combined);
    assertTrue(result.wasSuccessful());
    assertEquals(2, result.getRunCount());
    assertEquals(before + 2, MyTester.timesTestClassWasRun);
  }

  @Test
  public void fromBuildersIterableRunsAllBuilders() {
    Iterable<SingleTesterBuilder> builders =
        () -> asList(newBuilder("iterFirst"), newBuilder("iterSecond")).iterator();
    Runner combined = TestSuiteBuilderRunner.fromBuilders("combinedIterable", builders);
    assertEquals(2, combined.testCount());
  }

  @Test
  public void fromBuildersRejectsDuplicateDescriptions() {
    SingleTesterBuilder first = newBuilder("dup");
    SingleTesterBuilder second = newBuilder("dup");
    assertThrows(
        IllegalArgumentException.class,
        () -> TestSuiteBuilderRunner.fromBuilders("dupContainer", first, second));
  }

  @Test
  public void fromBuildersEmptyReportsZeroTestCount() {
    Runner empty = TestSuiteBuilderRunner.fromBuilders("emptyBuilders", emptyList());
    assertEquals(0, empty.testCount());
  }

  @Ignore
  @NullMarked
  @SuppressWarnings(
      "JUnitAmbiguousTestClass") // Fixture extends AbstractTester (TestCase) with @Test.
  public static final class NullMarkedTester extends AbstractTester<String> {
    static final AtomicInteger timesRun = new AtomicInteger();

    @NullMarked
    @Test
    public void testWorks() {
      timesRun.incrementAndGet();
    }
  }

  private static final class NullMarkedTesterBuilder
      extends FeatureSpecificTestSuiteBuilder<NullMarkedTesterBuilder, String> {
    @SuppressWarnings("rawtypes") // class literals
    @Override
    protected List<Class<? extends AbstractTester>> getTesters() {
      return singletonList(NullMarkedTester.class);
    }
  }

  @Ignore
  @NullMarked
  @RunWith(TestSuiteBuilderRunner.class)
  public static final class NullMarkedSuiteFixture {
    public static Runner suite() {
      return TestSuiteBuilderRunner.fromBuilder(
          new NullMarkedTesterBuilder().named("nullMarked").usingGenerator("g"));
    }
  }

  @Test
  public void nullMarkedSuiteAndTesterRun() throws Exception {
    int before = NullMarkedTester.timesRun.get();
    Runner runner = new TestSuiteBuilderRunner(NullMarkedSuiteFixture.class);
    Result result = new JUnitCore().run(runner);
    assertTrue(result.wasSuccessful());
    assertEquals(1, result.getRunCount());
    assertEquals(before + 1, NullMarkedTester.timesRun.get());
  }
}
