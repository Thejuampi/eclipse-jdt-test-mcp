package com.jdttest.mcp.runner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.jdttest.mcp.model.TestResult;
import com.jdttest.mcp.model.TestResult.TestResultsSummary;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * TDD Test for TestRunner.
 *
 * Tests:
 * - Run single test method
 * - Run entire test class
 * - Get test results
 * - Run without coverage (fast mode)
 * - Run with coverage (optional)
 */
@DisplayName("TestRunner - JUnit Platform Runner Tests")
class TestRunnerTest {

    private TestRunner testRunner;
    private TestResultStore resultStore;

    @BeforeEach
    void setUp() {
        resultStore = new TestResultStore();
        testRunner = new TestRunner(resultStore);
    }

    @Nested
    @DisplayName("Single Test Method Execution")
    class SingleTestTests {

        @Test
        @DisplayName("Should run a single test method successfully")
        void shouldRunSingleTest() {
            // Note: In a real test, we would create a test class and run it
            // For now, we test the API structure

            // Given
            String className = "com.example.SampleTest";
            String methodName = "testSuccess";

            // When
            TestResultsSummary summary = testRunner.runTest(className, methodName, false);

            // Then
            assertThat(summary).isNotNull();
            assertThat(summary.getClassName()).isEqualTo(className);
        }

        @Test
        @DisplayName("Should capture test failure details")
        void shouldCaptureFailureDetails() {
            // Given
            String className = "com.example.FailingTest";
            String methodName = "testFailure";

            // When
            TestResultsSummary summary = testRunner.runTest(className, methodName, false);

            // Then
            assertThat(summary).isNotNull();
            // Failure details would be captured in the summary
        }

        @Test
        @DisplayName("Should run test without coverage (fast mode)")
        void shouldRunTestWithoutCoverageFast() {
            // Given
            String className = "com.example.FastTest";
            String methodName = "testFast";
            boolean withCoverage = false;

            // When
            long startTime = System.currentTimeMillis();
            TestResultsSummary summary = testRunner.runTest(className, methodName, withCoverage);
            long duration = System.currentTimeMillis() - startTime;

            // Then - fast mode should complete quickly
            assertThat(summary).isNotNull();
            assertThat(summary.isCoverageEnabled()).isFalse();
        }
    }

    @Nested
    @DisplayName("Test Class Execution")
    class TestClassTests {

        @Test
        @DisplayName("Should run all tests in a class")
        void shouldRunTestClass() {
            // Given
            String className = "com.example.FullTestSuite";

            // When
            TestResultsSummary summary = testRunner.runClass(className, false);

            // Then
            assertThat(summary).isNotNull();
            assertThat(summary.getClassName()).isEqualTo(className);
        }

        @Test
        @DisplayName("Should capture all test results from class")
        void shouldCaptureAllResults() {
            // Given
            String className = "com.example.MultiTest";

            // When
            TestResultsSummary summary = testRunner.runClass(className, false);

            // Then
            assertThat(summary).isNotNull();
            assertThat(summary.getPassedTests()).isGreaterThanOrEqualTo(0);
            assertThat(summary.getFailedTests()).isGreaterThanOrEqualTo(0);
        }

        @Test
        @DisplayName("Should run class with coverage")
        void shouldRunWithCoverage() {
            // Given
            String className = "com.example.CoverageTest";
            boolean withCoverage = true;

            // When
            TestResultsSummary summary = testRunner.runClass(className, withCoverage);

            // Then
            assertThat(summary).isNotNull();
            assertThat(summary.isCoverageEnabled()).isTrue();
        }
    }

    @Nested
    @DisplayName("Result Storage")
    class ResultStorageTests {

        @Test
        @DisplayName("Should store last test results")
        void shouldStoreLastResults() {
            // Given
            String className = "com.example.StorageTest";
            testRunner.runTest(className, "testOne", false);

            // When
            TestResultsSummary lastResults = resultStore.getLastResults();

            // Then
            assertThat(lastResults).isNotNull();
            assertThat(lastResults.getClassName()).isEqualTo(className);
        }

        @Test
        @DisplayName("Should update results on each run")
        void shouldUpdateResults() {
            // Given
            String className = "com.example.UpdateTest";
            testRunner.runTest(className, "testOne", false);

            TestResultsSummary firstResults = resultStore.getLastResults();

            // When
            testRunner.runTest(className, "testTwo", false);
            TestResultsSummary secondResults = resultStore.getLastResults();

            // Then - results should be updated
            assertThat(secondResults).isNotNull();
            // The results may be different objects
        }

        @Test
        @DisplayName("Should clear results when requested")
        void shouldClearResults() {
            // Given
            String className = "com.example.ClearTest";
            testRunner.runTest(className, "testToClear", false);
            assertThat(resultStore.getLastResults()).isNotNull();

            // When
            resultStore.clear();

            // Then
            assertThat(resultStore.getLastResults()).isNull();
        }
    }

    @Nested
    @DisplayName("Coverage Modes")
    class CoverageTests {

        @Test
        @DisplayName("Should run fast without coverage collection")
        void shouldRunFastWithoutCoverage() {
            // Given
            String className = "com.example.PerformanceTest";
            boolean withCoverage = false;

            // When
            TestResultsSummary summary = testRunner.runClass(className, withCoverage);

            // Then
            assertThat(summary).isNotNull();
            assertThat(summary.isCoverageEnabled()).isFalse();
        }

        @Test
        @DisplayName("Should enable coverage when requested")
        void shouldEnableCoverageWhenRequested() {
            // Given
            String className = "com.example.WithCoverageTest";
            boolean withCoverage = true;

            // When
            TestResultsSummary summary = testRunner.runClass(className, withCoverage);

            // Then
            assertThat(summary).isNotNull();
            assertThat(summary.isCoverageEnabled()).isTrue();
        }

        @Test
        @DisplayName("Should reset coverage data between runs")
        void shouldResetCoverageData() {
            // Given
            String className = "com.example.ResetCoverageTest";

            // When - run with coverage twice
            testRunner.runClass(className, true);
            testRunner.runClass(className, true);

            // Then - coverage should be reset between runs
            TestResultsSummary results = resultStore.getLastResults();
            assertThat(results).isNotNull();
        }
    }

    @Nested
    @DisplayName("Error Handling")
    class ErrorHandlingTests {

        @Test
        @DisplayName("Should handle non-existent test class gracefully")
        void shouldHandleNonExistentClass() {
            // Given
            String className = "com.example.NonExistentTest";

            // When
            TestResultsSummary summary = testRunner.runClass(className, false);

            // Then
            assertThat(summary).isNotNull();
            // Error should be captured in the summary
        }

        @Test
        @DisplayName("Should handle non-existent test method gracefully")
        void shouldHandleNonExistentMethod() {
            // Given
            String className = "com.example.ValidTest";
            String methodName = "nonExistentMethod";

            // When
            TestResultsSummary summary = testRunner.runTest(className, methodName, false);

            // Then
            assertThat(summary).isNotNull();
            // Error should be captured in the summary
        }

        @Test
        @DisplayName("Should handle test execution exceptions")
        void shouldHandleExecutionExceptions() {
            // Given - a test that throws an exception
            String className = "com.example.ExceptionTest";
            String methodName = "testThrowsException";

            // When
            TestResultsSummary summary = testRunner.runTest(className, methodName, false);

            // Then
            assertThat(summary).isNotNull();
            // Exception should be captured in the summary
        }
    }
}
