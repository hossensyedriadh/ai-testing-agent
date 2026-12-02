# AI Testing Agent

An AI-powered software testing assistant built with **Java, Spring Boot, Spring AI, and Ollama**.

The project aims to assist software testers and developers throughout the testing lifecycle — from understanding acceptance criteria and generating test scenarios to inspecting source code, generating automated tests, and analyzing execution results.

The initial implementation focuses on transforming natural-language acceptance criteria into structured, traceable test scenarios using a locally running Large Language Model (LLM).

## Overview

Writing test scenarios manually from software requirements can be time-consuming and may result in incomplete test coverage.

AI Testing Agent explores how Large Language Models can assist with this process while keeping deterministic validation and application-level control within the Java backend.

The long-term goal is to build an AI agent capable of interacting with an actual software project through controlled tools rather than merely generating text.

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 25 | Primary programming language |
| Spring Boot | Application framework |
| Spring AI | LLM integration and AI interactions |
| Ollama | Local LLM runtime |
| Qwen3 4B | Language model |
| Gradle Kotlin DSL | Build automation |

## Current Features

- **Acceptance Criteria Analysis:** Analyzes natural-language software requirements.
- **Structured Test Generation:** Generates positive, negative, boundary, validation, and edge-case test scenarios.
- **Requirement Traceability:** Associates generated test scenarios with individual acceptance criteria using identifiers.
- **Uncovered Area Identification:** Highlights missing information and potentially untested requirements.
- **Local LLM Integration:** Uses Ollama to run inference locally without requiring a cloud-based LLM API.

## Architecture

The current application follows a simple layered Spring Boot architecture.

```text
                 Client
                   |
                   v
          RequirementController
                   |
                   v
            RequirementAnalyzer
                   |
                   v
               ChatClient
                   |
                   v
             Spring AI
                   |
                   v
                Ollama
                   |
                   v
               Qwen3 4B
                   |
                   v
          Structured AI Response
                   |
                   v
          RequirementAnalysis
```

The application uses Java records for structured request and response models. Spring AI handles communication with the LLM and maps its structured response into Java objects.

## Getting Started

### Prerequisites

- Java 25 or compatible configured JDK
- Gradle
- Ollama
- Qwen3 4B model

### 1. Install Ollama

Download and install Ollama:

https://ollama.com/

### 2. Download the model

```bash
ollama pull qwen3:4b
```

### 3. Verify the model

```bash
ollama run qwen3:4b
```

### 4. Configure the application

The application uses Ollama as its LLM provider.

Example `application.yml` configuration:

```yaml
spring:
  application:
    name: ai-testing-agent
  ai:
    ollama:
      base-url: http://localhost:11434
      chat:
        options:
          model: qwen3:4b
          temperature: 0.1
          format: json

server:
  port: 8080
```

Ensure Ollama is running before starting the Spring Boot application.

### 5. Run the application

```bash
./gradlew bootRun
```

On Windows:

```powershell
.\gradlew.bat bootRun
```

## API

### Analyze Acceptance Criteria

**Endpoint**

```http
POST /api/v1/requirements/analyze
Content-Type: application/json
```

**Example request**

```json
{
  "acceptanceCriteria": [
    {
      "id": "AC-001",
      "description": "A customer can transfer money between two bank accounts."
    },
    {
      "id": "AC-002",
      "description": "The source account must have sufficient balance."
    },
    {
      "id": "AC-003",
      "description": "The transfer amount must be greater than zero."
    },
    {
      "id": "AC-004",
      "description": "Both accounts must be active."
    }
  ],
  "additionalContext": "Core Banking System using Spring Boot and PostgreSQL"
}
```

**Example response structure**

```json
{
  "requirementSummary": "Customers can transfer money between two active bank accounts.",
  "assumptions": [],
  "testScenarios": [
    {
      "name": "Successful money transfer",
      "scenarioType": "POSITIVE",
      "description": "Customer transfers money between eligible accounts.",
      "priority": "HIGH",
      "preconditions": [
        "Both accounts are active",
        "Source account has sufficient balance"
      ],
      "steps": [
        "Initiate a transfer",
        "Enter a valid transfer amount",
        "Confirm the transfer"
      ],
      "expectedResult": "Transfer completes successfully.",
      "acceptanceCriteriaReferences": [
        "AC-001",
        "AC-002",
        "AC-003",
        "AC-004"
      ]
    }
  ],
  "uncoveredAreas": []
}
```

The response is illustrative. Actual generated scenarios depend on the supplied acceptance criteria and LLM output.

## Development Roadmap

The project is being developed incrementally.

- [x] Spring Boot application setup
- [x] Ollama integration using Spring AI
- [x] Acceptance criteria analysis
- [x] Structured test scenario generation
- [x] Acceptance criteria identifiers and traceability
- [ ] Deterministic validation of generated test scenarios
- [ ] AI tool calling with custom Java tools
- [ ] Project source-code inspection
- [ ] Existing test discovery
- [ ] JUnit test generation
- [ ] Automated Gradle test execution
- [ ] Test execution result analysis
- [ ] Comprehensive testing reports

## Future Vision

The intended outcome is an AI-assisted testing workflow:

1. Understand software acceptance criteria.
2. Inspect the target project's source code and existing tests.
3. Identify relevant classes, methods, and dependencies.
4. Generate appropriate JUnit test cases.
5. Execute tests using Gradle.
6. Analyze test results and identify failures.
7. Produce a report linking requirements to test coverage.

The agent will interact with the target project through explicitly defined Java tools, with controlled access to files and execution capabilities.

## Design Principles

- **AI-assisted, not AI-dependent:** Deterministic application logic should enforce important validation rules.
- **Traceability:** Generated scenarios should reference their corresponding acceptance criteria.
- **Controlled tool execution:** The LLM should only interact with explicitly exposed application capabilities.
- **Local-first inference:** Start with locally hosted models through Ollama.
- **Incremental development:** Introduce agentic capabilities progressively instead of adding unnecessary complexity.

## Project Status

This project is under active development.

The current implementation supports acceptance criteria analysis and structured test scenario generation. Source-code inspection, tool calling, automated test generation, and execution are planned capabilities and have not yet been implemented.
