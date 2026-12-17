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

import static com.google.common.base.Preconditions.checkNotNull;
import static java.util.Arrays.asList;
import static java.util.Collections.unmodifiableList;

import com.google.common.annotations.GwtIncompatible;
import java.lang.annotation.Annotation;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.Test;
import org.junit.runner.Description;
import org.junit.runner.Runner;
import org.junit.runner.manipulation.Filter;
import org.junit.runner.manipulation.InvalidOrderingException;
import org.junit.runner.manipulation.NoTestsRemainException;
import org.junit.runner.manipulation.Orderer;
import org.junit.runner.manipulation.Sorter;
import org.junit.runner.notification.RunNotifier;
import org.junit.runners.BlockJUnit4ClassRunner;
import org.junit.runners.ParentRunner;
import org.junit.runners.model.Annotatable;
import org.junit.runners.model.FrameworkField;
import org.junit.runners.model.FrameworkMethod;
import org.junit.runners.model.InitializationError;
import org.junit.runners.model.TestClass;
import org.junit.validator.ValidateWith;

/**
 * JUnit 4 {@link Runner} for {@code public} test classes that define a {@code public static}
 * zero-argument {@code suite()} (or {@code suiteRunner()}) method returning a {@link Runner}, a
 * {@link FeatureSpecificTestSuiteBuilder}, or an {@link Iterable} of {@link Runner}s / {@link
 * FeatureSpecificTestSuiteBuilder}s, along with static helpers to build and combine JUnit 4 {@link
 * Runner}s from {@link FeatureSpecificTestSuiteBuilder}s. Contained runners must produce distinct
 * JUnit {@link Description}s (such as distinct {@link
 * FeatureSpecificTestSuiteBuilder#named(String)} suite names across builders sharing a tester
 * class).
 *
 * @since NEXT
 */
@GwtIncompatible
@NullMarked
public final class TestSuiteBuilderRunner extends ParentRunner<Runner> {
  private static final ConcurrentHashMap<Class<?>, TestClass> testClassCache =
      new ConcurrentHashMap<>();
  private static final Set<Class<?>> validatedTesterClasses = ConcurrentHashMap.newKeySet();
  private static final Set<Class<?>> checkedForUnannotatedTests = ConcurrentHashMap.newKeySet();

  private final List<Runner> children;
  private volatile @Nullable Description cachedDescription;

  private static TestClass getTestClass(@Nullable Class<?> testerClass) {
    if (testerClass == null) {
      return new ValidationSafeTestClass(null);
    }
    return testClassCache.computeIfAbsent(testerClass, ValidationSafeTestClass::new);
  }

  public TestSuiteBuilderRunner(Class<?> testClass) throws InitializationError {
    super(getTestClass(testClass));
    if (!getTestClass().getAnnotatedMethods(Test.class).isEmpty()) {
      throw new InitializationError(
          testClass.getName()
              + " is annotated with @RunWith(TestSuiteBuilderRunner.class) and must not also"
              + " declare @Test methods; move @Test methods to a separate JUnit4 test class");
    }
    List<Runner> builtChildren = buildChildren(testClass);
    if (builtChildren.isEmpty()) {
      throw new InitializationError(testClass.getName() + " produced no tests");
    }
    this.children = unmodifiableList(builtChildren);
  }

  /**
   * Creates a runnable JUnit 4 {@link Runner} from {@code builder}.
   *
   * @since NEXT
   */
  public static Runner fromBuilder(FeatureSpecificTestSuiteBuilder<?, ?> builder) {
    checkNotNull(builder);
    List<Runner> childRunners = createTesterRunners(builder);
    return fromRunners(checkNotNull(builder.getName()), childRunners);
  }

  /**
   * Combines multiple {@link FeatureSpecificTestSuiteBuilder}s into a single named suite {@link
   * Runner}.
   *
   * <p>Contained suites must produce distinct JUnit {@link Description}s (for example, distinct
   * {@link FeatureSpecificTestSuiteBuilder#named(String)} suite names across builders that share a
   * tester class).
   *
   * @since NEXT
   */
  public static Runner fromBuilders(
      String name, Iterable<? extends FeatureSpecificTestSuiteBuilder<?, ?>> builders) {
    checkNotNull(name);
    checkNotNull(builders);
    List<Runner> runners = new ArrayList<>();
    for (FeatureSpecificTestSuiteBuilder<?, ?> builder : builders) {
      runners.addAll(createTesterRunners(checkNotNull(builder)));
    }
    return fromRunners(name, runners);
  }

  /**
   * Combines multiple {@link FeatureSpecificTestSuiteBuilder}s into a single named suite {@link
   * Runner}.
   *
   * <p>Contained suites must produce distinct JUnit {@link Description}s (for example, distinct
   * {@link FeatureSpecificTestSuiteBuilder#named(String)} suite names across builders that share a
   * tester class).
   *
   * @since NEXT
   */
  public static Runner fromBuilders(
      String name, FeatureSpecificTestSuiteBuilder<?, ?>... builders) {
    return fromBuilders(name, asList(builders));
  }

  /**
   * Combines multiple JUnit 4 {@link Runner}s into a single named suite {@link Runner}.
   *
   * <p>Child runners must produce distinct JUnit {@link Description}s (for example, distinct {@link
   * FeatureSpecificTestSuiteBuilder#named(String)} suite names across builders that share a tester
   * class).
   *
   * @since NEXT
   */
  public static Runner fromRunners(String name, Iterable<? extends Runner> runners) {
    try {
      return new NamedSuiteRunner(name, runners);
    } catch (InitializationError e) {
      throw new IllegalArgumentException(e);
    }
  }

  /**
   * Combines multiple JUnit 4 {@link Runner}s into a single named suite {@link Runner}.
   *
   * <p>Child runners must produce distinct JUnit {@link Description}s (for example, distinct {@link
   * FeatureSpecificTestSuiteBuilder#named(String)} suite names across builders that share a tester
   * class).
   *
   * @since NEXT
   */
  public static Runner fromRunners(String name, Runner... runners) {
    return fromRunners(name, asList(runners));
  }

  private static List<Runner> createTesterRunners(FeatureSpecificTestSuiteBuilder<?, ?> builder) {
    List<FeatureSpecificTestSuiteBuilder<?, ?>> leafBuilders = builder.expandSuiteBuilders();
    List<Runner> childRunners = new ArrayList<>();
    for (FeatureSpecificTestSuiteBuilder<?, ?> leafBuilder : leafBuilders) {
      addRunnersForLeafBuilder(leafBuilder, childRunners);
    }
    return childRunners;
  }

  private static <G extends @Nullable Object> void addRunnersForLeafBuilder(
      FeatureSpecificTestSuiteBuilder<?, G> leafBuilder, List<Runner> out) {
    String suiteName = checkNotNull(leafBuilder.getName());
    @Nullable G subjectGenerator = leafBuilder.getSubjectGenerator();
    @Nullable Runnable setUp = leafBuilder.getSetUp();
    @Nullable Runnable tearDown = leafBuilder.getTearDown();
    @SuppressWarnings("rawtypes") // class literals
    List<Class<? extends AbstractTester>> testers = leafBuilder.getTesters();
    for (@SuppressWarnings("rawtypes") // class literals
    Class<? extends AbstractTester> testerClass : testers) {
      @SuppressWarnings("unchecked") // getting rid of the raw type, for better or for worse
      Runner testerRunner =
          makeRunnerForTesterClass(
              (Class<? extends AbstractTester<?>>) testerClass,
              leafBuilder,
              subjectGenerator,
              suiteName,
              setUp,
              tearDown);
      if (testerRunner != null) {
        out.add(testerRunner);
      }
    }
  }

  private static void checkNoUnannotatedTestMethods(Class<?> testerClass) {
    if (checkedForUnannotatedTests.contains(testerClass)) {
      return;
    }
    for (Class<?> c = testerClass;
        AbstractTester.class.isAssignableFrom(c);
        c = c.getSuperclass()) {
      for (Method method : c.getDeclaredMethods()) {
        if (Modifier.isPublic(method.getModifiers())
            && !Modifier.isStatic(method.getModifiers())
            && !Modifier.isAbstract(method.getModifiers())
            && !method.isSynthetic()
            && method.getReturnType().equals(Void.TYPE)
            && method.getParameterTypes().length == 0
            && method.getName().startsWith("test")
            && !method.isAnnotationPresent(Test.class)) {
          throw new IllegalStateException(
              "Test method "
                  + c.getName()
                  + "."
                  + method.getName()
                  + "() must be annotated with @org.junit.Test to run under"
                  + " TestSuiteBuilderRunner");
        }
      }
    }
    checkedForUnannotatedTests.add(testerClass);
  }

  private static <G extends @Nullable Object> @Nullable Runner makeRunnerForTesterClass(
      Class<? extends AbstractTester<?>> testerClass,
      FeatureSpecificTestSuiteBuilder<?, ?> leafBuilder,
      @Nullable G subjectGenerator,
      String suiteName,
      @Nullable Runnable setUp,
      @Nullable Runnable tearDown) {
    TestClass testClass = getTestClass(testerClass);
    checkNoUnannotatedTestMethods(testerClass);
    List<FrameworkMethod> candidateMethods = testClass.getAnnotatedMethods(Test.class);
    List<FrameworkMethod> matchingMethods = new ArrayList<>();
    for (FrameworkMethod method : candidateMethods) {
      if (leafBuilder.matches(method.getMethod())) {
        matchingMethods.add(method);
      }
    }
    if (matchingMethods.isEmpty()) {
      return null;
    }
    try {
      return new TesterRunner<>(
          testClass, matchingMethods, subjectGenerator, suiteName, setUp, tearDown);
    } catch (InitializationError e) {
      throw new RuntimeException(e);
    }
  }

  private static List<Runner> buildChildren(Class<?> testClass) throws InitializationError {
    Method suiteMethod = findSuiteMethod(testClass);
    if (!Modifier.isStatic(suiteMethod.getModifiers())) {
      throw new InitializationError(
          testClass.getName()
              + "."
              + suiteMethod.getName()
              + "() must be public static with no parameters");
    }
    Object result;
    try {
      result = suiteMethod.invoke(null);
    } catch (InvocationTargetException e) {
      throw new InitializationError(e.getTargetException());
    } catch (ReflectiveOperationException e) {
      throw new InitializationError(e);
    }
    List<Runner> runners = new ArrayList<>();
    collectRunners(result, runners, testClass, suiteMethod.getName());
    checkNoDuplicateDescriptions(runners);
    return runners;
  }

  private static Method findSuiteMethod(Class<?> testClass) throws InitializationError {
    try {
      return testClass.getMethod("suiteRunner");
    } catch (NoSuchMethodException unused) {
      try {
        return testClass.getMethod("suite");
      } catch (NoSuchMethodException e) {
        throw new InitializationError(e);
      }
    }
  }

  private static void collectRunners(
      @Nullable Object value, List<Runner> out, Class<?> testClass, String methodName)
      throws InitializationError {
    if (value instanceof Runner) {
      flattenRunner((Runner) value, out);
    } else if (value instanceof FeatureSpecificTestSuiteBuilder<?, ?>) {
      Runner runner;
      try {
        runner = fromBuilder((FeatureSpecificTestSuiteBuilder<?, ?>) value);
      } catch (RuntimeException e) {
        throw new InitializationError(e);
      }
      flattenRunner(runner, out);
    } else if (value instanceof Iterable<?>) {
      for (Object element : (Iterable<?>) value) {
        collectRunners(element, out, testClass, methodName);
      }
    } else {
      throw new InitializationError(
          testClass.getName()
              + "."
              + methodName
              + "() returned unsupported type: "
              + (value == null ? "null" : value.getClass().getName()));
    }
  }

  private static void checkNoDuplicateDescriptions(Iterable<? extends Runner> runners)
      throws InitializationError {
    Set<Description> seenChildDescriptions = new HashSet<>();
    Set<Description> seenLeafDescriptions = new HashSet<>();
    for (Runner child : runners) {
      Description childDescription = child.getDescription();
      if (!seenChildDescriptions.add(childDescription)) {
        throw new InitializationError(
            "Duplicate child runner description (use distinct .named(...) suite names): "
                + childDescription);
      }
      collectUniqueLeafDescriptions(childDescription, seenLeafDescriptions);
    }
  }

  private static void collectUniqueLeafDescriptions(
      Description description, Set<Description> seenLeafDescriptions) throws InitializationError {
    if (description.isTest()) {
      if (!seenLeafDescriptions.add(description)) {
        throw new InitializationError(
            "Duplicate test description (use distinct .named(...) suite names): " + description);
      }
    } else {
      for (Description child : description.getChildren()) {
        collectUniqueLeafDescriptions(child, seenLeafDescriptions);
      }
    }
  }

  private static void flattenRunner(Runner runner, List<Runner> out) {
    checkNotNull(runner);
    if (runner instanceof NamedSuiteRunner) {
      NamedSuiteRunner suiteRunner = (NamedSuiteRunner) runner;
      if (suiteRunner.getDescription().getChildren().isEmpty()) {
        return;
      } else if (!suiteRunner.manipulated) {
        out.addAll(suiteRunner.getChildren());
        return;
      }
    } else if (runner instanceof TestSuiteBuilderRunner) {
      TestSuiteBuilderRunner builderRunner = (TestSuiteBuilderRunner) runner;
      if (builderRunner.getDescription().getChildren().isEmpty()) {
        return;
      }
    }
    out.add(runner);
  }

  @Override
  protected List<Runner> getChildren() {
    return children;
  }

  @Override
  protected Description describeChild(Runner child) {
    return child.getDescription();
  }

  @Override
  protected void runChild(Runner child, RunNotifier notifier) {
    child.run(notifier);
  }

  @Override
  public int testCount() {
    Description description = getDescription();
    if (description.getChildren().isEmpty()) {
      return 0;
    }
    return description.testCount();
  }

  @Override
  public Description getDescription() {
    Description description = cachedDescription;
    if (description == null) {
      description = super.getDescription();
      cachedDescription = description;
    }
    return description;
  }

  @Override
  public void filter(Filter filter) throws NoTestsRemainException {
    try {
      super.filter(filter);
    } finally {
      cachedDescription = null;
    }
  }

  @Override
  public void sort(Sorter sorter) {
    try {
      super.sort(sorter);
    } finally {
      cachedDescription = null;
    }
  }

  @Override
  public void order(Orderer orderer) throws InvalidOrderingException {
    try {
      super.order(orderer);
    } finally {
      cachedDescription = null;
    }
  }

  private static final class NamedSuiteRunner extends ParentRunner<Runner> {
    private final String name;
    private final List<Runner> children;
    private volatile boolean manipulated;
    private volatile @Nullable Description cachedDescription;

    NamedSuiteRunner(String name, Iterable<? extends Runner> children) throws InitializationError {
      super((Class<?>) null);
      this.name = checkNotNull(name);
      checkNotNull(children);
      List<Runner> flattened = new ArrayList<>();
      for (Runner child : children) {
        flattenRunner(child, flattened);
      }
      checkNoDuplicateDescriptions(flattened);
      this.children = unmodifiableList(flattened);
    }

    @Override
    protected String getName() {
      return name;
    }

    @Override
    protected List<Runner> getChildren() {
      return children;
    }

    @Override
    protected Description describeChild(Runner child) {
      return child.getDescription();
    }

    @Override
    protected void runChild(Runner child, RunNotifier notifier) {
      child.run(notifier);
    }

    @Override
    public int testCount() {
      Description description = getDescription();
      if (description.getChildren().isEmpty()) {
        return 0;
      }
      return description.testCount();
    }

    @Override
    public Description getDescription() {
      Description description = cachedDescription;
      if (description == null) {
        description = super.getDescription();
        cachedDescription = description;
      }
      return description;
    }

    @Override
    public void filter(Filter filter) throws NoTestsRemainException {
      manipulated = true;
      try {
        super.filter(filter);
      } finally {
        cachedDescription = null;
      }
    }

    @Override
    public void sort(Sorter sorter) {
      manipulated = true;
      try {
        super.sort(sorter);
      } finally {
        cachedDescription = null;
      }
    }

    @Override
    public void order(Orderer orderer) throws InvalidOrderingException {
      manipulated = true;
      try {
        super.order(orderer);
      } finally {
        cachedDescription = null;
      }
    }
  }

  private static final class TesterRunner<G extends @Nullable Object>
      extends BlockJUnit4ClassRunner {
    private final List<FrameworkMethod> filteredMethods;
    private final @Nullable G subjectGenerator;
    private final String suiteName;
    private final @Nullable Runnable setUp;
    private final @Nullable Runnable tearDown;
    private volatile @Nullable Description cachedDescription;

    TesterRunner(
        TestClass testClass,
        List<FrameworkMethod> filteredMethods,
        @Nullable G subjectGenerator,
        String suiteName,
        @Nullable Runnable setUp,
        @Nullable Runnable tearDown)
        throws InitializationError {
      super(testClass);
      this.filteredMethods = unmodifiableList(new ArrayList<>(filteredMethods));
      this.subjectGenerator = subjectGenerator;
      this.suiteName = suiteName;
      this.setUp = setUp;
      this.tearDown = tearDown;
    }

    @Override
    protected void collectInitializationErrors(List<Throwable> errors) {
      if (validatedTesterClasses.contains(getTestClass().getJavaClass())) {
        return;
      }
      super.collectInitializationErrors(errors);
      if (errors.isEmpty()) {
        validatedTesterClasses.add(getTestClass().getJavaClass());
      }
    }

    @Override
    protected String getName() {
      return getTestClass().getName() + '[' + suiteName + ']';
    }

    @Override
    protected List<FrameworkMethod> computeTestMethods() {
      // Called during super(testClass) validation before filteredMethods is initialized.
      if (filteredMethods == null) {
        return super.computeTestMethods();
      }
      return filteredMethods;
    }

    @Override
    protected String testName(FrameworkMethod method) {
      return method.getName() + '[' + suiteName + ']';
    }

    @Override
    public Description getDescription() {
      Description description = cachedDescription;
      if (description == null) {
        description = super.getDescription();
        cachedDescription = description;
      }
      return description;
    }

    @Override
    public void filter(Filter filter) throws NoTestsRemainException {
      try {
        super.filter(filter);
      } finally {
        cachedDescription = null;
      }
    }

    @Override
    public void sort(Sorter sorter) {
      try {
        super.sort(sorter);
      } finally {
        cachedDescription = null;
      }
    }

    @Override
    public void order(Orderer orderer) throws InvalidOrderingException {
      try {
        super.order(orderer);
      } finally {
        cachedDescription = null;
      }
    }

    @Override
    protected Object createTest(FrameworkMethod method) throws Exception {
      return createTester(method);
    }

    @SuppressWarnings(
        "unchecked") // createTest() instantiates AbstractTester<? super G> for testClass.
    AbstractTester<?> createTester(FrameworkMethod method) throws Exception {
      AbstractTester<? super G> tester = (AbstractTester<? super G>) super.createTest();
      tester.init(subjectGenerator, suiteName, setUp, tearDown);
      tester.setName(method.getName());
      return tester;
    }
  }

  /**
   * {@link TestClass} wrapper that hides annotations whose meta-annotations cannot be read by
   * JUnit's {@link org.junit.validator.AnnotationsValidator} on JDK 8 (specifically annotations
   * targeting post-JDK-8 {@link java.lang.annotation.ElementType} constants such as {@code
   * ElementType.MODULE} on JSpecify's {@link NullMarked}).
   */
  private static final class ValidationSafeTestClass extends TestClass {
    ValidationSafeTestClass(@Nullable Class<?> clazz) {
      super(clazz);
    }

    @Override
    public Annotation[] getAnnotations() {
      return filterInspectableAnnotations(super.getAnnotations());
    }

    @Override
    public List<FrameworkMethod> getAnnotatedMethods() {
      return filterMembers(
          super.getAnnotatedMethods(),
          method ->
              new FrameworkMethod(method.getMethod()) {
                @Override
                public Annotation[] getAnnotations() {
                  return filterInspectableAnnotations(super.getAnnotations());
                }
              });
    }

    @Override
    public List<FrameworkField> getAnnotatedFields() {
      return filterMembers(
          super.getAnnotatedFields(),
          field ->
              new FrameworkField(field.getField()) {
                @Override
                public Annotation[] getAnnotations() {
                  return filterInspectableAnnotations(super.getAnnotations());
                }
              });
    }

    private static <T extends Annotatable> List<T> filterMembers(
        List<T> members, UnaryOperator<T> wrapper) {
      @Nullable List<T> result = null;
      for (int i = 0; i < members.size(); i++) {
        T member = members.get(i);
        if (hasUninspectableAnnotation(member.getAnnotations())) {
          if (result == null) {
            result = new ArrayList<>(members.subList(0, i));
          }
          result.add(wrapper.apply(member));
        } else if (result != null) {
          result.add(member);
        }
      }
      return result == null ? members : unmodifiableList(result);
    }

    private static boolean hasUninspectableAnnotation(Annotation[] annotations) {
      for (Annotation annotation : annotations) {
        if (!isInspectableAnnotation(annotation)) {
          return true;
        }
      }
      return false;
    }

    private static Annotation[] filterInspectableAnnotations(Annotation[] annotations) {
      @Nullable List<Annotation> filtered = null;
      for (int i = 0; i < annotations.length; i++) {
        Annotation annotation = annotations[i];
        boolean inspectable = isInspectableAnnotation(annotation);
        if (!inspectable && filtered == null) {
          filtered = new ArrayList<>(annotations.length - 1);
          for (int j = 0; j < i; j++) {
            filtered.add(annotations[j]);
          }
        } else if (inspectable && filtered != null) {
          filtered.add(annotation);
        }
      }
      return filtered == null ? annotations : filtered.toArray(new Annotation[0]);
    }

    private static boolean isInspectableAnnotation(Annotation annotation) {
      try {
        ValidateWith validateWith = annotation.annotationType().getAnnotation(ValidateWith.class);
        // Consume the lookup result identically to JUnit's AnnotationsValidator so JDK 8
        // ArrayStoreException (JDK-7122142) triggers here rather than inside ParentRunner.<init>.
        return validateWith == null || validateWith.value() != null;
      } catch (ArrayStoreException e) {
        return false;
      }
    }
  }
}
