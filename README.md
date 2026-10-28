# HDS Forms Model Library (hds-forms-model-lib)

The **HDS Forms Model Library** is a pure Java library (JAR) that serves as the cross-platform core of the HForm system. It provides the essential data models, logic evaluation engine, and parsing utilities required to define and process longitudinal surveillance forms.

By decoupling form logic from the Android UI framework, this library ensures total consistency between the **HDS-Explorer Tablet** application and the **HDS-Explorer Server**.

## Key Features

*   **Platform-Agnostic Data Models**: Contains the core definitions for `HForm`, `ColumnGroup`, `ColumnModel`, and `ColumnValue`, optimized for both mobile and server environments.
*   **Centralized Logic Engine**: Implements the `FormExpressionEvaluator` using **Apache Commons JEXL**. This ensures that validation, calculations, and skip logic run identically on the tablet and the server.
*   **HForm Definition Parsing**: Pure Java implementation for parsing Excel-based (`.xlsx`) form definitions using Apache POI.
*   **XML Instance Serialization**: Handles the reading and result mapping of HForm XML instances.
*   **Multilingual Support Architecture**: Provides the underlying structures for localized labels and validation messages.
*   **Agnostic Utilities**: Includes optimized utilities for date conversion (including the **Ethiopian calendar**) and string manipulation without Android framework dependencies.

## Ecosystem Integration

1.  **hds-forms-model-lib (JAR)**: The foundation. Shared by all components.
2.  **hds-forms-lib (AAR)**: The Android-specific UI library. It depends on the model library to render native Android widgets.
3.  **hds-explorer-tablet**: The mobile application. Consumes the forms library to collect data in the field.
4.  **hds-explorer-server**: The backend surveillance server. Consumes the model library to validate incoming form submissions and manage form definitions.

## Usage in Gradle

To include the model library in another Java or Android project:

```gradle
dependencies {
    implementation 'org.philimone.hds.forms:hds-forms-model-lib:1.0.5'
}
```

## Logic and Expressions

This library evaluates JavaScript-style expressions for:
*   **Calculations**: Automatic field value generation.
*   **Validation**: Constraints to ensure data quality (e.g., `${age} >= 0`).
*   **Visibility**: Dynamic skip logic for fields and groups.

Variables are referenced using the `${variable_name}` syntax, and the engine supports cross-field dependencies and self-referencing.
