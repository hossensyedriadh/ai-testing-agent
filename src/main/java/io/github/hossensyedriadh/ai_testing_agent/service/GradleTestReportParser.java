package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.model.TestMethodExecutionResult;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Service
public class GradleTestReportParser {
    public List<TestMethodExecutionResult> parse(Path reportsDirectory) throws IOException {
        if (reportsDirectory == null) {
            throw new IllegalArgumentException("Test reports directory is required");
        }

        if (!Files.isDirectory(reportsDirectory)) {
            return List.of();
        }

        List<TestMethodExecutionResult> results = new ArrayList<>();

        try (var files = Files.list(reportsDirectory)) {
            for (Path reportFile : files.filter(Files::isRegularFile).filter(path -> path.getFileName().toString().startsWith("TEST-")
                    && path.getFileName().toString().endsWith(".xml")).toList()) {
                results.addAll(this.parseReport(reportFile));
            }
        }

        return List.copyOf(results);
    }

    private List<TestMethodExecutionResult> parseReport(Path reportFile) throws IOException {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);

            var builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler() {
                @Override
                public void warning(org.xml.sax.SAXParseException exception) throws SAXException {
                    throw exception;
                }

                @Override
                public void error(org.xml.sax.SAXParseException exception) throws SAXException {
                    throw exception;
                }
            });

            Document document = builder.parse(reportFile.toFile());
            NodeList testCases = document.getElementsByTagName("testcase");

            List<TestMethodExecutionResult> results = new ArrayList<>();

            for (int i = 0; i < testCases.getLength(); i++) {
                Element testCase = (Element) testCases.item(i);

                Element failure = this.findChild(testCase, "failure");
                Element error = this.findChild(testCase, "error");
                Element skipped = this.findChild(testCase, "skipped");

                Element problem = failure != null ? failure : error;

                String status = problem != null ? "FAILED" : skipped != null ? "SKIPPED" : "PASSED";

                results.add(new TestMethodExecutionResult(testCase.getAttribute("classname"), testCase.getAttribute("name"),
                        status, problem == null ? null : problem.getAttribute("message"), problem == null ? null : problem.getAttribute("type"),
                        problem == null ? null : problem.getTextContent()));
            }

            return results;
        } catch (Exception exception) {
            if (exception instanceof IOException ioException) {
                throw ioException;
            }

            throw new IOException("Failed to parse Gradle test report: " + reportFile, exception);
        }
    }

    private Element findChild(Element parent, String tagName) {
        NodeList children = parent.getChildNodes();

        for (int i = 0; i < children.getLength(); i++) {
            if (children.item(i) instanceof Element element && element.getTagName().equals(tagName)) {
                return element;
            }
        }

        return null;
    }
}