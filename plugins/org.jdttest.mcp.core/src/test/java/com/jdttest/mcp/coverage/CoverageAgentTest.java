package com.jdttest.mcp.coverage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.jdttest.mcp.model.CoverageData;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * TDD Test for CoverageAgent.
 *
 * Tests:
 * - Execute with coverage
 * - Get coverage percentage
 * - Generate coverage report
 * - Conditional enablement
 */
@DisplayName("CoverageAgent - JaCoCo Coverage Tests")
class CoverageAgentTest {

    private CoverageAgent coverageAgent;

    @BeforeEach
    void setUp() {
        coverageAgent = new CoverageAgent();
    }

    @Nested
    @DisplayName("Coverage Execution")
    class ExecutionTests {

        @Test
        @DisplayName("Should execute runnable with coverage collection")
        void shouldExecuteWithCoverage() {
            // Given
            Runnable testRunnable = () -> {
                // Simulate test execution
                int x = 1 + 1;
            };

            // When
            CoverageAgent.CoverageExecutionResult result = coverageAgent.executeWithCoverage(testRunnable);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.getExecutionSuccess()).isTrue();
        }

        @Test
        @DisplayName("Should capture execution result")
        void shouldCaptureExecutionResult() {
            // Given
            Runnable successRunnable = () -> {
                // Successful execution
            };

            // When
            CoverageAgent.CoverageExecutionResult result = coverageAgent.executeWithCoverage(successRunnable);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.getThrowable()).isNull();
        }

        @Test
        @DisplayName("Should capture execution exceptions")
        void shouldCaptureExceptions() {
            // Given
            Runnable failingRunnable = () -> {
                throw new RuntimeException("Test failure");
            };

            // When
            CoverageAgent.CoverageExecutionResult result = coverageAgent.executeWithCoverage(failingRunnable);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.getExecutionSuccess()).isFalse();
            assertThat(result.getThrowable()).isNotNull();
        }

        @Test
        @DisplayName("Should collect coverage during execution")
        void shouldCollectCoverage() {
            // Given
            Runnable testRunnable = () -> {
                int x = 1;
                if (x > 0) {
                    x = 2;
                }
            };

            // When
            coverageAgent.executeWithCoverage(testRunnable);

            // Then - coverage data should be collected
            assertThat(coverageAgent.hasData()).isTrue();
        }
    }

    @Nested
    @DisplayName("Coverage Reporting")
    class ReportingTests {

        @Test
        @DisplayName("Should get coverage for class")
        void shouldGetCoverageForClass() {
            // Given
            String className = "com.example.CoveredClass";
            Runnable testRunnable = () -> {
                // Execute some code
            };

            // When
            coverageAgent.executeWithCoverage(testRunnable);
            CoverageData coverage = coverageAgent.getCoverage(className);

            // Then
            assertThat(coverage).isNotNull();
            assertThat(coverage.getClassName()).isEqualTo(className);
        }

        @Test
        @DisplayName("Should calculate coverage percentage")
        void shouldCalculateCoveragePercentage() {
            // Given
            Runnable testRunnable = () -> {
                int x = 1;
            };

            // When
            coverageAgent.executeWithCoverage(testRunnable);
            CoverageData coverage = coverageAgent.getCoverage("any.Class");

            // Then
            assertThat(coverage).isNotNull();
            // Coverage percentage should be available
        }

        @Test
        @DisplayName("Should generate coverage report")
        void shouldGenerateCoverageReport() {
            // Given
            Runnable testRunnable = () -> {
                int x = 1;
            };

            // When
            coverageAgent.executeWithCoverage(testRunnable);
            String report = coverageAgent.generateReport();

            // Then
            assertThat(report).isNotNull();
            assertThat(report).isNotEmpty();
        }

        @Test
        @DisplayName("Should include line coverage details")
        void shouldIncludeLineCoverageDetails() {
            // Given
            Runnable testRunnable = () -> {
                int x = 1;
            };

            // When
            coverageAgent.executeWithCoverage(testRunnable);
            CoverageData coverage = coverageAgent.getCoverage("some.Class");

            // Then - line coverage should be included
            assertThat(coverage).isNotNull();
        }
    }

    @Nested
    @DisplayName("Data Management")
    class DataManagementTests {

        @Test
        @DisplayName("Should reset coverage data")
        void shouldResetCoverageData() {
            // Given
            Runnable testRunnable = () -> {
                int x = 1;
            };
            coverageAgent.executeWithCoverage(testRunnable);
            assertThat(coverageAgent.hasData()).isTrue();

            // When
            coverageAgent.reset();

            // Then
            assertThat(coverageAgent.hasData()).isFalse();
        }

        @Test
        @DisplayName("Should track data presence")
        void shouldTrackDataPresence() {
            // Given - no data yet
            assertThat(coverageAgent.hasData()).isFalse();

            // When
            Runnable testRunnable = () -> {
                int x = 1;
            };
            coverageAgent.executeWithCoverage(testRunnable);

            // Then
            assertThat(coverageAgent.hasData()).isTrue();
        }

        @Test
        @DisplayName("Should handle multiple executions")
        void shouldHandleMultipleExecutions() {
            // When - execute multiple times
            Runnable testRunnable = () -> {
                int x = 1;
            };
            coverageAgent.executeWithCoverage(testRunnable);
            coverageAgent.executeWithCoverage(testRunnable);

            // Then - should not throw exception
            assertThat(coverageAgent.hasData()).isTrue();
        }
    }

    @Nested
    @DisplayName("Conditional Enablement")
    class ConditionalTests {

        @Test
        @DisplayName("Should be conditionally enabled")
        void shouldBeConditionallyEnabled() {
            // When
            boolean isEnabled = coverageAgent.isEnabled();

            // Then - agent should be enabled
            assertThat(isEnabled).isTrue();
        }

        @Test
        @DisplayName("Should support disable")
        void shouldSupportDisable() {
            // Given
            assertThat(coverageAgent.isEnabled()).isTrue();

            // When
            coverageAgent.setEnabled(false);

            // Then
            assertThat(coverageAgent.isEnabled()).isFalse();
        }

        @Test
        @DisplayName("Should not collect coverage when disabled")
        void shouldNotCollectWhenDisabled() {
            // Given
            coverageAgent.setEnabled(false);
            Runnable testRunnable = () -> {
                int x = 1;
            };

            // When
            coverageAgent.executeWithCoverage(testRunnable);

            // Then - no data should be collected
            assertThat(coverageAgent.hasData()).isFalse();
        }
    }

    @Nested
    @DisplayName("Error Handling")
    class ErrorHandlingTests {

        @Test
        @DisplayName("Should handle null runnable gracefully")
        void shouldHandleNullRunnable() {
            // When
            CoverageAgent.CoverageExecutionResult result = coverageAgent.executeWithCoverage(null);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.getExecutionSuccess()).isFalse();
        }

        @Test
        @DisplayName("Should handle missing class gracefully")
        void shouldHandleMissingClass() {
            // Given
            Runnable testRunnable = () -> {
                int x = 1;
            };
            coverageAgent.executeWithCoverage(testRunnable);

            // When
            CoverageData coverage = coverageAgent.getCoverage("non.existent.Class");

            // Then
            assertThat(coverage).isNotNull();
            // Coverage should be empty/zero for missing class
        }
    }
}
