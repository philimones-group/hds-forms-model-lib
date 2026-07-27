package org.philimone.hds.forms.model;

import java.util.ArrayList;
import java.util.List;

public class ValidationResult {
    private List<FormValidationError> errors = new ArrayList<>();

    public ValidationResult() {
    }

    public void addError(FormValidationError error) {
        this.errors.add(error);
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    public List<FormValidationError> getErrors() {
        return errors;
    }

    public enum Severity {
        FATAL, ERROR, WARNING
    }
}
