package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.model.TestMethodExecutionResult;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

class GradleTestReportParserTest {
    @TempDir
    Path reportsDirectory;

    private final GradleTestReportParser reportParser = new GradleTestReportParser();

    @Test
    void parseReturnsEmptyListWhenReportsDirectoryDoesNotExist() throws IOException {
        Path missingDirectory = this.reportsDirectory.resolve("missing");

        Assertions.assertTrue(this.reportParser.parse(missingDirectory).isEmpty());
    }

    @Test
    void parseRejectsNullReportsDirectory() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.reportParser.parse(null));
    }

    @Test
    void parseReturnsEmptyListWhenNoReportsExist() throws IOException {
        Assertions.assertTrue(this.reportParser.parse(this.reportsDirectory).isEmpty());
    }

    @Test
    void parseReturnsPassedFailedAndSkippedTestResults() throws IOException {
        String report = """
                <?xml version="1.0" encoding="UTF-8"?>
                <testsuite name="AccountServiceImplTest" tests="3" failures="1" errors="0" skipped="1">
                    <testcase classname="io.github.cbs.AccountServiceImplTest" name="shouldActivateAccount"/>
                    <testcase classname="io.github.cbs.AccountServiceImplTest" name="shouldDeactivateAccount">
                        <failure message="Expected ACTIVE but was INACTIVE" type="org.opentest4j.AssertionFailedError">
                            Assertion failed
                        </failure>
                    </testcase>
                    <testcase classname="io.github.cbs.AccountServiceImplTest" name="shouldRejectInvalidAccount">
                        <skipped message="Not implemented"/>
                    </testcase>
                </testsuite>
                """;

        Files.writeString(this.reportsDirectory.resolve("TEST-AccountServiceImplTest.xml"), report);

        List<TestMethodExecutionResult> results = this.reportParser.parse(this.reportsDirectory);

        Assertions.assertEquals(3, results.size());

        Assertions.assertEquals(new TestMethodExecutionResult(
                "io.github.cbs.AccountServiceImplTest", "shouldActivateAccount",
                "PASSED", null, null, null
        ), results.get(0));

        Assertions.assertEquals("FAILED", results.get(1).status());
        Assertions.assertEquals("Expected ACTIVE but was INACTIVE", results.get(1).failureMessage());
        Assertions.assertEquals("org.opentest4j.AssertionFailedError", results.get(1).exceptionType());
        Assertions.assertTrue(results.get(1).stackTrace().contains("Assertion failed"));

        Assertions.assertEquals("SKIPPED", results.get(2).status());
        Assertions.assertNull(results.get(2).failureMessage());
    }

    @Test
    void parseReadsMultipleReportFiles() throws IOException {
        String firstReport = """
                <testsuite>
                    <testcase classname="AccountServiceImplTest" name="shouldActivateAccount"/>
                </testsuite>
                """;

        String secondReport = """
                <testsuite>
                    <testcase classname="AccountServiceImplTest" name="shouldDeactivateAccount"/>
                </testsuite>
                """;

        Files.writeString(this.reportsDirectory.resolve("TEST-AccountServiceImplTest.xml"), firstReport);
        Files.writeString(this.reportsDirectory.resolve("TEST-AnotherTest.xml"), secondReport);

        List<TestMethodExecutionResult> results = this.reportParser.parse(this.reportsDirectory);

        Assertions.assertEquals(2, results.size());
        Assertions.assertTrue(results.stream().anyMatch(result -> result.methodName().equals("shouldActivateAccount")));
        Assertions.assertTrue(results.stream().anyMatch(result -> result.methodName().equals("shouldDeactivateAccount")));
    }

    @Test
    void parseIgnoresFilesThatAreNotTestReports() throws IOException {
        Files.writeString(this.reportsDirectory.resolve("report.xml"), """
                <testsuite>
                    <testcase classname="ExampleTest" name="shouldPass"/>
                </testsuite>
                """);

        Files.writeString(this.reportsDirectory.resolve("TEST-not-a-report.txt"), "not XML");

        Assertions.assertTrue(this.reportParser.parse(this.reportsDirectory).isEmpty());
    }

    @Test
    void parseRejectsMalformedXmlReport() throws IOException {
        Files.writeString(this.reportsDirectory.resolve("TEST-MalformedTest.xml"), """
                <testsuite>
                    <testcase classname="ExampleTest" name="shouldPass">
                </testsuite>
                """);

        Assertions.assertThrows(IOException.class, () -> this.reportParser.parse(this.reportsDirectory));
    }

    @Test
    void parseRejectsXmlExternalEntityDeclarations() throws IOException {
        Files.writeString(this.reportsDirectory.resolve("TEST-ExternalEntityTest.xml"), """
                <?xml version="1.0"?>
                <!DOCTYPE testsuite [
                    <!ENTITY external SYSTEM "file:///etc/passwd">
                ]>
                <testsuite>
                    <testcase classname="ExampleTest" name="shouldNotExpand">
                        <failure message="&external;"/>
                    </testcase>
                </testsuite>
                """);

        Assertions.assertThrows(IOException.class, () -> this.reportParser.parse(this.reportsDirectory));
    }
}