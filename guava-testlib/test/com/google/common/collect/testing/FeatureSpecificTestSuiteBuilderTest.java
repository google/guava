/*
 * Copyright (C) 2011 The Guava Authors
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

import static java.util.Collections.emptyList;
import static java.util.Collections.singleton;
import static java.util.Collections.singletonList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;
import com.google.common.collect.HashMultimap;
import com.google.common.collect.ImmutableSortedMultiset;
import com.google.common.collect.ListMultimap;
import com.google.common.collect.Multiset;
import com.google.common.collect.SetMultimap;
import com.google.common.collect.TreeMultimap;
import com.google.common.collect.TreeMultiset;
import com.google.common.collect.testing.features.CollectionFeature;
import com.google.common.collect.testing.features.CollectionSize;
import com.google.common.collect.testing.features.Feature;
import com.google.common.collect.testing.features.MapFeature;
import com.google.common.collect.testing.google.BiMapTestSuiteBuilder;
import com.google.common.collect.testing.google.ListMultimapTestSuiteBuilder;
import com.google.common.collect.testing.google.MultisetFeature;
import com.google.common.collect.testing.google.SetMultimapTestSuiteBuilder;
import com.google.common.collect.testing.google.SortedMultisetTestSuiteBuilder;
import com.google.common.collect.testing.google.SortedSetMultimapTestSuiteBuilder;
import com.google.common.collect.testing.google.TestStringBiMapGenerator;
import com.google.common.collect.testing.google.TestStringListMultimapGenerator;
import com.google.common.collect.testing.google.TestStringMultisetGenerator;
import com.google.common.collect.testing.google.TestStringSetMultimapGenerator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map.Entry;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicInteger;
import junit.framework.TestCase;
import junit.framework.TestResult;
import junit.framework.TestSuite;
import org.junit.Ignore;
import org.junit.Test;
import org.junit.runner.Description;
import org.junit.runner.JUnitCore;
import org.junit.runner.Result;
import org.junit.runner.Runner;
import org.junit.runner.manipulation.Filter;
import org.junit.runner.manipulation.Filterable;
import org.junit.runner.manipulation.NoTestsRemainException;
import org.junit.runner.manipulation.Ordering;
import org.junit.runner.manipulation.Sortable;
import org.junit.runner.manipulation.Sorter;
import org.junit.runners.model.InitializationError;

/**
 * @author Max Ross
 */
@AndroidIncompatible // test-suite builders
public class FeatureSpecificTestSuiteBuilderTest {
  private static final class MyTestSuiteBuilder
      extends FeatureSpecificTestSuiteBuilder<MyTestSuiteBuilder, String> {
    @SuppressWarnings("rawtypes") // class literals
    @Override
    protected List<Class<? extends AbstractTester>> getTesters() {
      return singletonList(MyTester.class);
    }
  }

  @Ignore
  public static final class UnannotatedLegacyTester extends AbstractTester<String> {
    static final AtomicInteger runCount = new AtomicInteger();

    public void testLegacyMethod() {
      runCount.incrementAndGet();
    }
  }

  private static final class UnannotatedLegacySuiteBuilder
      extends FeatureSpecificTestSuiteBuilder<UnannotatedLegacySuiteBuilder, String> {
    @SuppressWarnings("rawtypes") // class literals
    @Override
    protected List<Class<? extends AbstractTester>> getTesters() {
      return singletonList(UnannotatedLegacyTester.class);
    }
  }

  @Ignore
  public abstract static class AbstractMethodTester extends AbstractTester<String> {
    public abstract void testAbstractMethod();
  }

  @Ignore
  @SuppressWarnings(
      "JUnitAmbiguousTestClass") // Fixture extends AbstractTester (TestCase) with @Test.
  public static final class ConcreteAnnotatedTester extends AbstractMethodTester {
    @Override
    @Test
    public void testAbstractMethod() {}
  }

  @Ignore
  public static final class ConcreteUnannotatedTester extends AbstractMethodTester {
    @Override
    public void testAbstractMethod() {}
  }

  @Ignore
  @SuppressWarnings(
      "JUnitAmbiguousTestClass") // Fixture extends AbstractTester (TestCase) with @Test.
  public static final class TwoMethodTester extends AbstractTester<String> {
    @Test
    public void testAlpha() {}

    @Test
    public void testBeta() {}
  }

  private static final class SingleTesterSuiteBuilder
      extends FeatureSpecificTestSuiteBuilder<SingleTesterSuiteBuilder, String> {
    @SuppressWarnings("rawtypes") // class literals
    private final Class<? extends AbstractTester> testerClass;

    @SuppressWarnings("rawtypes") // class literals
    SingleTesterSuiteBuilder(Class<? extends AbstractTester> testerClass) {
      this.testerClass = testerClass;
    }

    @SuppressWarnings("rawtypes") // class literals
    @Override
    protected List<Class<? extends AbstractTester>> getTesters() {
      return singletonList(testerClass);
    }
  }

  @Test
  public void testLifecycle() {
    boolean[] setUp = {false};
    Runnable setUpRunnable = () -> setUp[0] = true;

    boolean[] tearDown = {false};
    Runnable tearDownRunnable = () -> tearDown[0] = true;

    MyTestSuiteBuilder builder = new MyTestSuiteBuilder();
    Runner runner =
        TestSuiteBuilderRunner.fromBuilder(
            builder
                .usingGenerator("yam")
                .named("yam")
                .withFeatures(CollectionFeature.NONE)
                .withSetUp(setUpRunnable)
                .withTearDown(tearDownRunnable));
    int timesMyTesterWasRunBeforeSuite = MyTester.timesTestClassWasRun;
    Result result = new JUnitCore().run(runner);
    assertTrue(result.wasSuccessful());
    assertEquals(timesMyTesterWasRunBeforeSuite + 1, MyTester.timesTestClassWasRun);
    assertTrue(setUp[0]);
    assertTrue(tearDown[0]);
  }

  @Test
  public void testLifecycle_legacyJUnit3() {
    boolean[] setUp = {false};
    Runnable setUpRunnable = () -> setUp[0] = true;

    boolean[] tearDown = {false};
    Runnable tearDownRunnable = () -> tearDown[0] = true;

    MyTestSuiteBuilder builder = new MyTestSuiteBuilder();
    junit.framework.Test test =
        builder
            .usingGenerator("yam")
            .named("yam")
            .withFeatures(CollectionFeature.NONE)
            .withSetUp(setUpRunnable)
            .withTearDown(tearDownRunnable)
            .createTestSuite();
    TestResult result = new TestResult();
    int timesMyTesterWasRunBeforeSuite = MyTester.timesTestClassWasRun;
    test.run(result);
    assertTrue(result.wasSuccessful());
    assertEquals(timesMyTesterWasRunBeforeSuite + 1, MyTester.timesTestClassWasRun);
    assertTrue(setUp[0]);
    assertTrue(tearDown[0]);
  }

  @Test
  public void testFromBuilderRejectsUnannotatedTestMethods() {
    UnannotatedLegacySuiteBuilder builder =
        new UnannotatedLegacySuiteBuilder()
            .usingGenerator("yam")
            .named("yam")
            .withFeatures(CollectionFeature.NONE);
    assertThrows(IllegalStateException.class, () -> TestSuiteBuilderRunner.fromBuilder(builder));
  }

  @Test
  public void testCreateTestSuiteStillRunsUnannotatedLegacyTester() {
    UnannotatedLegacySuiteBuilder builder =
        new UnannotatedLegacySuiteBuilder()
            .usingGenerator("yam")
            .named("yam")
            .withFeatures(CollectionFeature.NONE);
    int before = UnannotatedLegacyTester.runCount.get();
    TestResult result = new TestResult();
    builder.createTestSuite().run(result);
    assertTrue(result.wasSuccessful());
    assertEquals(before + 1, UnannotatedLegacyTester.runCount.get());
  }

  @Test
  public void testFromBuilderMatchesCreateTestSuiteTestCountWithDerivedSuites() {
    TestStringListGenerator generator =
        new TestStringListGenerator() {
          @Override
          protected List<String> create(String[] elements) {
            return new ArrayList<>(Arrays.asList(elements));
          }
        };
    Runner runner =
        TestSuiteBuilderRunner.fromBuilder(
            ListTestSuiteBuilder.using(generator)
                .named("parityList")
                .withFeatures(
                    CollectionFeature.SERIALIZABLE,
                    CollectionFeature.ALLOWS_NULL_VALUES,
                    CollectionSize.ONE));
    junit.framework.Test suite =
        ListTestSuiteBuilder.using(generator)
            .named("parityList")
            .withFeatures(
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.ALLOWS_NULL_VALUES,
                CollectionSize.ONE)
            .createTestSuite();
    assertEquals(suite.countTestCases(), runner.testCount());
  }

  @Test
  public void testFromRunnersProducesDistinctTesterSuiteDescriptions() {
    Runner first =
        TestSuiteBuilderRunner.fromBuilder(
            new MyTestSuiteBuilder()
                .usingGenerator("first")
                .named("first")
                .withFeatures(CollectionFeature.NONE));
    Runner second =
        TestSuiteBuilderRunner.fromBuilder(
            new MyTestSuiteBuilder()
                .usingGenerator("second")
                .named("second")
                .withFeatures(CollectionFeature.NONE));
    Runner combined = TestSuiteBuilderRunner.fromRunners("combined", first, second);
    List<Description> children = combined.getDescription().getChildren();
    assertEquals(2, children.size());
    assertNotEquals(children.get(0), children.get(1));
    Set<Description> uniqueLeaves = new HashSet<>();
    for (Description child : children) {
      uniqueLeaves.addAll(child.getChildren());
    }
    assertEquals(2, uniqueLeaves.size());
  }

  @Test
  public void testFromRunnersAcceptsIterable() {
    Runner first =
        TestSuiteBuilderRunner.fromBuilder(
            new MyTestSuiteBuilder()
                .usingGenerator("firstIterable")
                .named("firstIterable")
                .withFeatures(CollectionFeature.NONE));
    Runner second =
        TestSuiteBuilderRunner.fromBuilder(
            new MyTestSuiteBuilder()
                .usingGenerator("secondIterable")
                .named("secondIterable")
                .withFeatures(CollectionFeature.NONE));
    Iterable<Runner> runners = () -> Arrays.asList(first, second).iterator();
    Runner combined = TestSuiteBuilderRunner.fromRunners("combinedIterable", runners);
    assertEquals(2, combined.testCount());
  }

  @Test
  public void testEmptyCombinedRunnerReportsZeroTestCount() {
    Runner empty = TestSuiteBuilderRunner.fromRunners("empty", emptyList());
    assertEquals(0, empty.testCount());
  }

  @Test
  public void testCombinedRunnerFilterAndSortInvalidateCachedDescription() throws Exception {
    Runner first =
        TestSuiteBuilderRunner.fromBuilder(
            new MyTestSuiteBuilder()
                .usingGenerator("first")
                .named("first")
                .withFeatures(CollectionFeature.NONE));
    Runner second =
        TestSuiteBuilderRunner.fromBuilder(
            new MyTestSuiteBuilder()
                .usingGenerator("second")
                .named("second")
                .withFeatures(CollectionFeature.NONE));
    Runner combined = TestSuiteBuilderRunner.fromRunners("combined", first, second);
    assertEquals(2, combined.testCount());
    assertTrue(combined.getDescription().getChildren().get(0).getDisplayName().contains("[first]"));

    ((Sortable) combined)
        .sort(new Sorter(Comparator.comparing(Description::getDisplayName).reversed()));
    assertTrue(
        combined.getDescription().getChildren().get(0).getDisplayName().contains("[second]"));

    ((Filterable) combined)
        .filter(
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
    assertEquals(1, combined.testCount());
  }

  @Test
  public void testSkipsAbstractTesterMethodsAndRejectsUnannotatedConcreteOverrides() {
    Runner valid =
        TestSuiteBuilderRunner.fromBuilder(
            new SingleTesterSuiteBuilder(ConcreteAnnotatedTester.class)
                .usingGenerator("valid")
                .named("valid")
                .withFeatures(CollectionFeature.NONE));
    assertEquals(1, valid.testCount());

    FeatureSpecificTestSuiteBuilder<?, String> invalidBuilder =
        new SingleTesterSuiteBuilder(ConcreteUnannotatedTester.class)
            .usingGenerator("invalid")
            .named("invalid")
            .withFeatures(CollectionFeature.NONE);
    assertThrows(
        IllegalStateException.class, () -> TestSuiteBuilderRunner.fromBuilder(invalidBuilder));
  }

  @Test
  public void testFromRunnersRejectsDuplicateDescriptions() {
    Runner first =
        TestSuiteBuilderRunner.fromBuilder(
            new MyTestSuiteBuilder()
                .usingGenerator("first")
                .named("dup")
                .withFeatures(CollectionFeature.NONE));
    Runner second =
        TestSuiteBuilderRunner.fromBuilder(
            new MyTestSuiteBuilder()
                .usingGenerator("second")
                .named("dup")
                .withFeatures(CollectionFeature.NONE));
    assertThrows(
        IllegalArgumentException.class,
        () -> TestSuiteBuilderRunner.fromRunners("dupContainer", first, second));
  }

  @Test
  public void testFromRunnersPreservesManipulatedNestedSuiteRunner() throws Exception {
    Runner first =
        TestSuiteBuilderRunner.fromBuilder(
            new MyTestSuiteBuilder()
                .usingGenerator("first")
                .named("first")
                .withFeatures(CollectionFeature.NONE));
    Runner second =
        TestSuiteBuilderRunner.fromBuilder(
            new MyTestSuiteBuilder()
                .usingGenerator("second")
                .named("second")
                .withFeatures(CollectionFeature.NONE));
    Runner nested = TestSuiteBuilderRunner.fromRunners("nested", first, second);
    ((Filterable) nested)
        .filter(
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
    Runner outer = TestSuiteBuilderRunner.fromRunners("outer", nested);
    assertEquals(1, outer.testCount());
    assertEquals(1, outer.getDescription().getChildren().size());
    assertEquals("nested", outer.getDescription().getChildren().get(0).getDisplayName());
  }

  @Test
  public void testTesterRunnerFilterSortAndOrderInvalidateCachedDescription() throws Exception {
    Runner runner =
        TestSuiteBuilderRunner.fromBuilder(
            new SingleTesterSuiteBuilder(TwoMethodTester.class)
                .usingGenerator("two")
                .named("two")
                .withFeatures(CollectionFeature.NONE));
    assertEquals(2, runner.testCount());
    Description initialTesterDesc = runner.getDescription().getChildren().get(0);
    assertEquals(2, initialTesterDesc.getChildren().size());
    assertTrue(initialTesterDesc.getChildren().get(0).getDisplayName().startsWith("testAlpha["));

    ((Sortable) runner)
        .sort(new Sorter(Comparator.comparing(Description::getDisplayName).reversed()));
    Description sortedTesterDesc = runner.getDescription().getChildren().get(0);
    assertTrue(sortedTesterDesc.getChildren().get(0).getDisplayName().startsWith("testBeta["));

    Ordering forwardOrdering =
        new Ordering() {
          @Override
          protected List<Description> orderItems(Collection<Description> descriptions) {
            List<Description> sorted = new ArrayList<>(descriptions);
            sorted.sort(Comparator.comparing(Description::getDisplayName));
            return sorted;
          }
        };
    forwardOrdering.apply(runner);
    Description orderedTesterDesc = runner.getDescription().getChildren().get(0);
    assertTrue(orderedTesterDesc.getChildren().get(0).getDisplayName().startsWith("testAlpha["));

    ((Filterable) runner)
        .filter(
            new Filter() {
              @Override
              public boolean shouldRun(Description description) {
                return description.isSuite()
                    || description.getDisplayName().startsWith("testBeta[");
              }

              @Override
              public String describe() {
                return "only testBeta";
              }
            });
    assertEquals(1, runner.testCount());
    Description filteredTesterDesc = runner.getDescription().getChildren().get(0);
    assertEquals(1, filteredTesterDesc.getChildren().size());
    assertTrue(filteredTesterDesc.getChildren().get(0).getDisplayName().startsWith("testBeta["));
  }

  @Test
  public void testEmptyManipulatedNestedSuiteRunnerDoesNotInflateTestCount() {
    Runner empty = TestSuiteBuilderRunner.fromRunners("empty", emptyList());
    ((Sortable) empty).sort(new Sorter(Comparator.comparing(Description::getDisplayName)));
    Runner outer = TestSuiteBuilderRunner.fromRunners("outer", empty);
    assertEquals(0, outer.testCount());
    assertEquals(0, outer.getDescription().getChildren().size());
  }

  private static void assertRunnerMatchesSuiteLifecycle(
      Runner runner,
      junit.framework.Test suite,
      AtomicInteger setUpCount,
      AtomicInteger tearDownCount) {
    assertEquals(suite.countTestCases(), runner.testCount());
    Result result = new JUnitCore().run(runner);
    assertEquals(emptyList(), result.getFailures());
    assertTrue(result.wasSuccessful());
    assertEquals(runner.testCount(), result.getRunCount());
    assertEquals(runner.testCount(), setUpCount.get());
    assertEquals(runner.testCount(), tearDownCount.get());
  }

  @Test
  public void testEmptyFilteredNestedSuiteRunnerDoesNotInflateTestCount() {
    Runner empty =
        TestSuiteBuilderRunner.fromRunners(
            "filteredEmpty",
            TestSuiteBuilderRunner.fromBuilder(
                new MyTestSuiteBuilder()
                    .usingGenerator("filteredEmpty")
                    .named("filteredEmpty")
                    .withFeatures(CollectionFeature.NONE)));
    assertThrows(
        NoTestsRemainException.class,
        () ->
            ((Filterable) empty)
                .filter(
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
    Runner outer = TestSuiteBuilderRunner.fromRunners("outer", empty);
    assertEquals(0, outer.testCount());
    assertEquals(0, outer.getDescription().getChildren().size());
  }

  public static final class InnerBuilderFixture {
    private InnerBuilderFixture() {}

    public static Runner suiteRunner() {
      return TestSuiteBuilderRunner.fromBuilder(
          new MyTestSuiteBuilder()
              .usingGenerator("innerBuilder")
              .named("innerBuilder")
              .withFeatures(CollectionFeature.NONE));
    }
  }

  public static final class EmptyFilteredBuilderFixture {
    private EmptyFilteredBuilderFixture() {}

    public static Runner suiteRunner() {
      Runner runner;
      try {
        runner = new TestSuiteBuilderRunner(InnerBuilderFixture.class);
      } catch (InitializationError e) {
        throw new AssertionError(e);
      }
      try {
        ((Filterable) runner)
            .filter(
                new Filter() {
                  @Override
                  public boolean shouldRun(Description description) {
                    return false;
                  }

                  @Override
                  public String describe() {
                    return "none";
                  }
                });
      } catch (NoTestsRemainException expected) {
        // Leave runner empty after filtering to verify flattening and nesting behavior.
      }
      return runner;
    }
  }

  @Test
  public void testEmptyFilteredTestSuiteBuilderRunnerDoesNotInflateTestCount() {
    Runner empty = EmptyFilteredBuilderFixture.suiteRunner();
    assertTrue(empty.getDescription().getChildren().isEmpty());
    Runner outer = TestSuiteBuilderRunner.fromRunners("outer", empty);
    assertEquals(0, outer.testCount());
    assertEquals(0, outer.getDescription().getChildren().size());
    assertThrows(
        InitializationError.class,
        () -> new TestSuiteBuilderRunner(EmptyFilteredBuilderFixture.class));
  }

  @Test
  public void testSuppressingExcludesTesterMethod() throws Exception {
    Runner runner =
        TestSuiteBuilderRunner.fromBuilder(
            new MyTestSuiteBuilder()
                .usingGenerator("suppressed")
                .named("suppressed")
                .withFeatures(CollectionFeature.NONE)
                .suppressing(MyTester.class.getMethod("testNothing")));
    assertEquals(0, runner.testCount());
    Result result = new JUnitCore().run(runner);
    assertTrue(result.wasSuccessful());
    assertEquals(0, result.getRunCount());
  }

  @Test
  public void testNavigableMapTestSuiteBuilderFromBuilderAndLifecycle() {
    AtomicInteger setUpCount = new AtomicInteger();
    AtomicInteger tearDownCount = new AtomicInteger();
    TestStringSortedMapGenerator generator =
        new TestStringSortedMapGenerator() {
          @Override
          protected SortedMap<String, String> create(Entry<String, String>[] entries) {
            TreeMap<String, String> map = new TreeMap<>();
            for (Entry<String, String> entry : entries) {
              map.put(entry.getKey(), entry.getValue());
            }
            return map;
          }
        };
    Runner runner =
        TestSuiteBuilderRunner.fromBuilder(
            NavigableMapTestSuiteBuilder.using(generator)
                .named("navigableTreeMap")
                .withFeatures(
                    MapFeature.GENERAL_PURPOSE,
                    MapFeature.ALLOWS_NULL_VALUES,
                    MapFeature.FAILS_FAST_ON_CONCURRENT_MODIFICATION,
                    CollectionFeature.SUPPORTS_ITERATOR_REMOVE,
                    CollectionFeature.KNOWN_ORDER,
                    CollectionFeature.SERIALIZABLE,
                    CollectionSize.ONE)
                .withSetUp(setUpCount::incrementAndGet)
                .withTearDown(tearDownCount::incrementAndGet));
    junit.framework.Test suite =
        NavigableMapTestSuiteBuilder.using(generator)
            .named("navigableTreeMap")
            .withFeatures(
                MapFeature.GENERAL_PURPOSE,
                MapFeature.ALLOWS_NULL_VALUES,
                MapFeature.FAILS_FAST_ON_CONCURRENT_MODIFICATION,
                CollectionFeature.SUPPORTS_ITERATOR_REMOVE,
                CollectionFeature.KNOWN_ORDER,
                CollectionFeature.SERIALIZABLE,
                CollectionSize.ONE)
            .createTestSuite();
    assertRunnerMatchesSuiteLifecycle(runner, suite, setUpCount, tearDownCount);
  }

  @Test
  public void testNavigableSetTestSuiteBuilderFromBuilderAndLifecycle() {
    AtomicInteger setUpCount = new AtomicInteger();
    AtomicInteger tearDownCount = new AtomicInteger();
    TestStringSortedSetGenerator generator =
        new TestStringSortedSetGenerator() {
          @Override
          protected SortedSet<String> create(String[] elements) {
            return new TreeSet<>(Arrays.asList(elements));
          }
        };
    Runner runner =
        TestSuiteBuilderRunner.fromBuilder(
            NavigableSetTestSuiteBuilder.using(generator)
                .named("navigableTreeSet")
                .withFeatures(
                    CollectionFeature.GENERAL_PURPOSE,
                    CollectionFeature.KNOWN_ORDER,
                    CollectionFeature.SERIALIZABLE,
                    CollectionSize.ONE)
                .withSetUp(setUpCount::incrementAndGet)
                .withTearDown(tearDownCount::incrementAndGet));
    junit.framework.Test suite =
        NavigableSetTestSuiteBuilder.using(generator)
            .named("navigableTreeSet")
            .withFeatures(
                CollectionFeature.GENERAL_PURPOSE,
                CollectionFeature.KNOWN_ORDER,
                CollectionFeature.SERIALIZABLE,
                CollectionSize.ONE)
            .createTestSuite();
    assertRunnerMatchesSuiteLifecycle(runner, suite, setUpCount, tearDownCount);
  }

  @Test
  public void testSortedMultisetTestSuiteBuilderFromBuilderAndLifecycle() {
    AtomicInteger setUpCount = new AtomicInteger();
    AtomicInteger tearDownCount = new AtomicInteger();
    TestStringMultisetGenerator generator =
        new TestStringMultisetGenerator() {
          @Override
          protected Multiset<String> create(String[] elements) {
            return TreeMultiset.create(Arrays.asList(elements));
          }

          @Override
          public List<String> order(List<String> insertionOrder) {
            List<String> sorted = new ArrayList<>(insertionOrder);
            Collections.sort(sorted);
            return sorted;
          }
        };
    Runner runner =
        TestSuiteBuilderRunner.fromBuilder(
            SortedMultisetTestSuiteBuilder.using(generator)
                .named("sortedTreeMultiset")
                .withFeatures(
                    CollectionFeature.GENERAL_PURPOSE,
                    CollectionFeature.KNOWN_ORDER,
                    CollectionFeature.SERIALIZABLE,
                    CollectionFeature.ALLOWS_NULL_QUERIES,
                    MultisetFeature.ENTRIES_ARE_VIEWS,
                    CollectionSize.ANY)
                .withSetUp(setUpCount::incrementAndGet)
                .withTearDown(tearDownCount::incrementAndGet));
    junit.framework.Test suite =
        SortedMultisetTestSuiteBuilder.using(generator)
            .named("sortedTreeMultiset")
            .withFeatures(
                CollectionFeature.GENERAL_PURPOSE,
                CollectionFeature.KNOWN_ORDER,
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.ALLOWS_NULL_QUERIES,
                MultisetFeature.ENTRIES_ARE_VIEWS,
                CollectionSize.ANY)
            .createTestSuite();
    assertRunnerMatchesSuiteLifecycle(runner, suite, setUpCount, tearDownCount);
  }

  @Test
  public void testBiMapTestSuiteBuilderFromBuilderAndLifecycle() {
    AtomicInteger setUpCount = new AtomicInteger();
    AtomicInteger tearDownCount = new AtomicInteger();
    TestStringBiMapGenerator generator =
        new TestStringBiMapGenerator() {
          @Override
          protected BiMap<String, String> create(Entry<String, String>[] entries) {
            BiMap<String, String> biMap = HashBiMap.create();
            for (Entry<String, String> entry : entries) {
              biMap.put(entry.getKey(), entry.getValue());
            }
            return biMap;
          }
        };
    Runner runner =
        TestSuiteBuilderRunner.fromBuilder(
            BiMapTestSuiteBuilder.using(generator)
                .named("hashBiMap")
                .withFeatures(
                    CollectionFeature.SERIALIZABLE,
                    CollectionFeature.SUPPORTS_ITERATOR_REMOVE,
                    CollectionFeature.KNOWN_ORDER,
                    MapFeature.ALLOWS_NULL_KEYS,
                    MapFeature.ALLOWS_NULL_VALUES,
                    MapFeature.ALLOWS_ANY_NULL_QUERIES,
                    MapFeature.GENERAL_PURPOSE,
                    CollectionSize.ONE)
                .withSetUp(setUpCount::incrementAndGet)
                .withTearDown(tearDownCount::incrementAndGet));
    junit.framework.Test suite =
        BiMapTestSuiteBuilder.using(generator)
            .named("hashBiMap")
            .withFeatures(
                CollectionFeature.SERIALIZABLE,
                CollectionFeature.SUPPORTS_ITERATOR_REMOVE,
                CollectionFeature.KNOWN_ORDER,
                MapFeature.ALLOWS_NULL_KEYS,
                MapFeature.ALLOWS_NULL_VALUES,
                MapFeature.ALLOWS_ANY_NULL_QUERIES,
                MapFeature.GENERAL_PURPOSE,
                CollectionSize.ONE)
            .createTestSuite();
    assertRunnerMatchesSuiteLifecycle(runner, suite, setUpCount, tearDownCount);
  }

  @Test
  public void testSetMultimapTestSuiteBuilderFromBuilderAndLifecycle() {
    AtomicInteger setUpCount = new AtomicInteger();
    AtomicInteger tearDownCount = new AtomicInteger();
    TestStringSetMultimapGenerator generator =
        new TestStringSetMultimapGenerator() {
          @Override
          protected SetMultimap<String, String> create(Entry<String, String>[] entries) {
            SetMultimap<String, String> multimap = HashMultimap.create();
            for (Entry<String, String> entry : entries) {
              multimap.put(entry.getKey(), entry.getValue());
            }
            return multimap;
          }
        };
    Runner runner =
        TestSuiteBuilderRunner.fromBuilder(
            SetMultimapTestSuiteBuilder.using(generator)
                .named("hashMultimap")
                .withFeatures(
                    MapFeature.ALLOWS_NULL_KEYS,
                    MapFeature.ALLOWS_NULL_VALUES,
                    MapFeature.ALLOWS_ANY_NULL_QUERIES,
                    MapFeature.GENERAL_PURPOSE,
                    MapFeature.FAILS_FAST_ON_CONCURRENT_MODIFICATION,
                    CollectionFeature.SUPPORTS_ITERATOR_REMOVE,
                    CollectionFeature.SERIALIZABLE,
                    CollectionSize.ZERO,
                    CollectionSize.ONE)
                .withSetUp(setUpCount::incrementAndGet)
                .withTearDown(tearDownCount::incrementAndGet));
    junit.framework.Test suite =
        SetMultimapTestSuiteBuilder.using(generator)
            .named("hashMultimap")
            .withFeatures(
                MapFeature.ALLOWS_NULL_KEYS,
                MapFeature.ALLOWS_NULL_VALUES,
                MapFeature.ALLOWS_ANY_NULL_QUERIES,
                MapFeature.GENERAL_PURPOSE,
                MapFeature.FAILS_FAST_ON_CONCURRENT_MODIFICATION,
                CollectionFeature.SUPPORTS_ITERATOR_REMOVE,
                CollectionFeature.SERIALIZABLE,
                CollectionSize.ZERO,
                CollectionSize.ONE)
            .createTestSuite();
    assertRunnerMatchesSuiteLifecycle(runner, suite, setUpCount, tearDownCount);
  }

  @Test
  public void testListMultimapTestSuiteBuilderFromBuilderAndLifecycle() {
    AtomicInteger setUpCount = new AtomicInteger();
    AtomicInteger tearDownCount = new AtomicInteger();
    TestStringListMultimapGenerator generator =
        new TestStringListMultimapGenerator() {
          @Override
          protected ListMultimap<String, String> create(Entry<String, String>[] entries) {
            ListMultimap<String, String> multimap = ArrayListMultimap.create();
            for (Entry<String, String> entry : entries) {
              multimap.put(entry.getKey(), entry.getValue());
            }
            return multimap;
          }
        };
    Runner runner =
        TestSuiteBuilderRunner.fromBuilder(
            ListMultimapTestSuiteBuilder.using(generator)
                .named("arrayListMultimap")
                .withFeatures(
                    MapFeature.ALLOWS_NULL_KEYS,
                    MapFeature.ALLOWS_NULL_VALUES,
                    MapFeature.ALLOWS_ANY_NULL_QUERIES,
                    MapFeature.GENERAL_PURPOSE,
                    MapFeature.FAILS_FAST_ON_CONCURRENT_MODIFICATION,
                    CollectionFeature.SUPPORTS_ITERATOR_REMOVE,
                    CollectionFeature.SERIALIZABLE,
                    CollectionSize.ZERO,
                    CollectionSize.ONE)
                .withSetUp(setUpCount::incrementAndGet)
                .withTearDown(tearDownCount::incrementAndGet));
    junit.framework.Test suite =
        ListMultimapTestSuiteBuilder.using(generator)
            .named("arrayListMultimap")
            .withFeatures(
                MapFeature.ALLOWS_NULL_KEYS,
                MapFeature.ALLOWS_NULL_VALUES,
                MapFeature.ALLOWS_ANY_NULL_QUERIES,
                MapFeature.GENERAL_PURPOSE,
                MapFeature.FAILS_FAST_ON_CONCURRENT_MODIFICATION,
                CollectionFeature.SUPPORTS_ITERATOR_REMOVE,
                CollectionFeature.SERIALIZABLE,
                CollectionSize.ZERO,
                CollectionSize.ONE)
            .createTestSuite();
    assertRunnerMatchesSuiteLifecycle(runner, suite, setUpCount, tearDownCount);
  }

  @Test
  public void testSortedSetMultimapTestSuiteBuilderFromBuilderAndLifecycle() {
    AtomicInteger setUpCount = new AtomicInteger();
    AtomicInteger tearDownCount = new AtomicInteger();
    TestStringSetMultimapGenerator generator =
        new TestStringSetMultimapGenerator() {
          @Override
          protected SetMultimap<String, String> create(Entry<String, String>[] entries) {
            SetMultimap<String, String> multimap =
                TreeMultimap.create(
                    com.google.common.collect.Ordering.natural().nullsFirst(),
                    com.google.common.collect.Ordering.natural().nullsFirst());
            for (Entry<String, String> entry : entries) {
              multimap.put(entry.getKey(), entry.getValue());
            }
            return multimap;
          }

          @Override
          public List<Entry<String, String>> order(List<Entry<String, String>> insertionOrder) {
            List<Entry<String, String>> sorted = new ArrayList<>(insertionOrder);
            Collections.sort(
                sorted,
                (left, right) -> {
                  int keyCmp =
                      com.google.common.collect.Ordering.natural()
                          .nullsFirst()
                          .compare(left.getKey(), right.getKey());
                  return keyCmp != 0
                      ? keyCmp
                      : com.google.common.collect.Ordering.natural()
                          .nullsFirst()
                          .compare(left.getValue(), right.getValue());
                });
            return sorted;
          }
        };
    Runner runner =
        TestSuiteBuilderRunner.fromBuilder(
            SortedSetMultimapTestSuiteBuilder.using(generator)
                .named("treeMultimap")
                .withFeatures(
                    MapFeature.ALLOWS_NULL_KEYS,
                    MapFeature.ALLOWS_NULL_VALUES,
                    MapFeature.ALLOWS_ANY_NULL_QUERIES,
                    MapFeature.GENERAL_PURPOSE,
                    MapFeature.FAILS_FAST_ON_CONCURRENT_MODIFICATION,
                    CollectionFeature.SUPPORTS_ITERATOR_REMOVE,
                    CollectionFeature.KNOWN_ORDER,
                    CollectionFeature.SERIALIZABLE,
                    CollectionSize.ZERO,
                    CollectionSize.ONE)
                .withSetUp(setUpCount::incrementAndGet)
                .withTearDown(tearDownCount::incrementAndGet));
    junit.framework.Test suite =
        SortedSetMultimapTestSuiteBuilder.using(generator)
            .named("treeMultimap")
            .withFeatures(
                MapFeature.ALLOWS_NULL_KEYS,
                MapFeature.ALLOWS_NULL_VALUES,
                MapFeature.ALLOWS_ANY_NULL_QUERIES,
                MapFeature.GENERAL_PURPOSE,
                MapFeature.FAILS_FAST_ON_CONCURRENT_MODIFICATION,
                CollectionFeature.SUPPORTS_ITERATOR_REMOVE,
                CollectionFeature.KNOWN_ORDER,
                CollectionFeature.SERIALIZABLE,
                CollectionSize.ZERO,
                CollectionSize.ONE)
            .createTestSuite();
    assertRunnerMatchesSuiteLifecycle(runner, suite, setUpCount, tearDownCount);
  }

  @Test
  public void testPerCollectionSizeLegacyCreateDerivedSuitesFallback() {
    MyPerSizeBuilder builder =
        new MyPerSizeBuilder()
            .usingGenerator(
                new TestStringCollectionGenerator() {
                  @Override
                  protected List<String> create(String[] elements) {
                    return new ArrayList<>(Arrays.asList(elements));
                  }
                })
            .named("legacyDerived")
            .withFeatures(CollectionSize.ZERO);
    Runner runner = TestSuiteBuilderRunner.fromBuilder(builder);
    junit.framework.Test suite = builder.createTestSuite();
    assertEquals(1, runner.testCount());
    assertEquals(2, suite.countTestCases());
  }

  private static final class MyPerSizeBuilder
      extends PerCollectionSizeTestSuiteBuilder<
          MyPerSizeBuilder, TestCollectionGenerator<String>, Collection<String>, String> {
    @SuppressWarnings("rawtypes") // class literals
    @Override
    protected List<Class<? extends AbstractTester>> getTesters() {
      return singletonList(MyTester.class);
    }

    @Override
    protected List<TestSuite> createDerivedSuites(
        FeatureSpecificTestSuiteBuilder<
                ?, ? extends OneSizeTestContainerGenerator<Collection<String>, String>>
            parentBuilder) {
      TestSuite extra = new TestSuite("extraLegacyDerived");
      extra.addTest(
          new TestCase("testLegacy") {
            @Override
            protected void runTest() {}
          });
      return singletonList(extra);
    }
  }

  private static void assertFilteredEmptySubsetRuns(Runner runner) throws Exception {
    ((Filterable) runner)
        .filter(
            new Filter() {
              @Override
              public boolean shouldRun(Description description) {
                return description.isSuite() || description.getDisplayName().contains("empty");
              }

              @Override
              public String describe() {
                return "empty smoke subset";
              }
            });
    Result result = new JUnitCore().run(runner);
    assertTrue(result.wasSuccessful());
    assertTrue(result.getRunCount() > 0);
  }

  @Test
  public void testTestsForJavaUtilAllTestsRunnerCountsMatch() throws Exception {
    TestsForListsInJavaUtil lists = new TestsForListsInJavaUtil();
    Runner listsRunner = lists.allTestsRunner();
    assertEquals(lists.allTests().countTestCases(), listsRunner.testCount());
    assertFilteredEmptySubsetRuns(listsRunner);

    TestsForMapsInJavaUtil maps = new TestsForMapsInJavaUtil();
    Runner mapsRunner = maps.allTestsRunner();
    assertEquals(maps.allTests().countTestCases(), mapsRunner.testCount());
    assertFilteredEmptySubsetRuns(mapsRunner);

    TestsForQueuesInJavaUtil queues = new TestsForQueuesInJavaUtil();
    Runner queuesRunner = queues.allTestsRunner();
    assertEquals(queues.allTests().countTestCases(), queuesRunner.testCount());
    assertFilteredEmptySubsetRuns(queuesRunner);

    TestsForSetsInJavaUtil sets = new TestsForSetsInJavaUtil();
    Runner setsRunner = sets.allTestsRunner();
    assertEquals(sets.allTests().countTestCases(), setsRunner.testCount());
    assertFilteredEmptySubsetRuns(setsRunner);
  }

  private static final class RequiredFeatureBuilder
      extends FeatureSpecificTestSuiteBuilder<RequiredFeatureBuilder, String> {
    @SuppressWarnings("rawtypes") // class literals
    @Override
    protected List<Class<? extends AbstractTester>> getTesters() {
      return singletonList(MyTester.class);
    }

    @Override
    protected Set<Feature<?>> requiredFeatures() {
      return singleton(CollectionFeature.KNOWN_ORDER);
    }
  }

  private static TestStringMultisetGenerator newSortedMultisetGenerator(final boolean immutable) {
    return new TestStringMultisetGenerator() {
      @Override
      protected Multiset<String> create(String[] elements) {
        return immutable
            ? ImmutableSortedMultiset.copyOf(elements)
            : TreeMultiset.create(Arrays.asList(elements));
      }

      @Override
      public List<String> order(List<String> insertionOrder) {
        List<String> sorted = new ArrayList<>(insertionOrder);
        Collections.sort(sorted);
        return sorted;
      }
    };
  }

  @Test
  public void testRequiredFeaturesAppliedInFromBuilder() {
    RequiredFeatureBuilder builder =
        new RequiredFeatureBuilder()
            .usingGenerator("required")
            .named("requiredRunner")
            .withFeatures(CollectionFeature.NONE);
    Runner runner = TestSuiteBuilderRunner.fromBuilder(builder);
    assertTrue(runner.testCount() > 0);
    assertTrue(builder.getFeatures().contains(CollectionFeature.KNOWN_ORDER));
  }

  @Test
  public void testRequiredFeaturesAppliedInCreateTestSuite() {
    RequiredFeatureBuilder builder =
        new RequiredFeatureBuilder()
            .usingGenerator("required")
            .named("requiredSuite")
            .withFeatures(CollectionFeature.NONE);
    junit.framework.Test suite = builder.createTestSuite();
    assertTrue(suite.countTestCases() > 0);
    assertTrue(builder.getFeatures().contains(CollectionFeature.KNOWN_ORDER));
  }

  @Test
  public void testSortedSetTestSuiteBuilderAddsKnownOrderWithoutExplicitFeature() {
    TestStringSortedSetGenerator generator =
        new TestStringSortedSetGenerator() {
          @Override
          protected SortedSet<String> create(String[] elements) {
            return new TreeSet<>(Arrays.asList(elements));
          }
        };
    FeatureSpecificTestSuiteBuilder<?, ?> builder =
        SortedSetTestSuiteBuilder.using(generator)
            .named("sortedSetKnownOrder")
            .withFeatures(CollectionSize.ONE);
    Runner runner = TestSuiteBuilderRunner.fromBuilder(builder);
    assertTrue(runner.testCount() > 0);
    assertTrue(builder.getFeatures().contains(CollectionFeature.KNOWN_ORDER));
  }

  @Test
  public void testSortedMapTestSuiteBuilderAddsKnownOrderWithoutExplicitFeature() {
    TestStringSortedMapGenerator generator =
        new TestStringSortedMapGenerator() {
          @Override
          protected SortedMap<String, String> create(Entry<String, String>[] entries) {
            TreeMap<String, String> map = new TreeMap<>();
            for (Entry<String, String> entry : entries) {
              map.put(entry.getKey(), entry.getValue());
            }
            return map;
          }
        };
    FeatureSpecificTestSuiteBuilder<?, ?> builder =
        SortedMapTestSuiteBuilder.using(generator)
            .named("sortedMapKnownOrder")
            .withFeatures(CollectionSize.ONE);
    Runner runner = TestSuiteBuilderRunner.fromBuilder(builder);
    assertTrue(runner.testCount() > 0);
    assertTrue(builder.getFeatures().contains(CollectionFeature.KNOWN_ORDER));
  }

  @Test
  public void testSortedMultisetTestSuiteBuilderRejectsMissingNameInFromBuilder() {
    FeatureSpecificTestSuiteBuilder<?, ?> builder =
        SortedMultisetTestSuiteBuilder.using(newSortedMultisetGenerator(/* immutable= */ false))
            .withFeatures(CollectionSize.ONE);
    assertThrows(IllegalStateException.class, () -> TestSuiteBuilderRunner.fromBuilder(builder));
  }

  @Test
  public void testSortedMultisetTestSuiteBuilderExpandsImpliedFeatures() {
    FeatureSpecificTestSuiteBuilder<?, ?> builder =
        SortedMultisetTestSuiteBuilder.using(newSortedMultisetGenerator(/* immutable= */ true))
            .named("sortedImplied")
            .withFeatures(CollectionFeature.SERIALIZABLE_INCLUDING_VIEWS, CollectionSize.ONE);
    Runner runner = TestSuiteBuilderRunner.fromBuilder(builder);
    assertTrue(runner.testCount() > 0);
    assertTrue(builder.getFeatures().contains(CollectionFeature.KNOWN_ORDER));
    assertTrue(builder.getFeatures().contains(CollectionFeature.SERIALIZABLE));
    boolean hasReserializedChild = false;
    for (Description child : runner.getDescription().getChildren()) {
      if (child.getDisplayName().contains("sorted reserialized")) {
        hasReserializedChild = true;
        break;
      }
    }
    assertTrue(hasReserializedChild);
  }
}
