package org.philimone.hds.forms.model;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;

public class FormValidationError {
    private String errorCode;
    private String messageKey;
    private Object[] messageArgs;
    private FormValidationResult.Severity severity;
    private String sheetName;
    private int row;
    private int column;

    public FormValidationError(FormValidationResult.Severity severity, String messageKey, String errorCode, Object[] messageArgs) {
        this.severity = severity;
        this.messageKey = messageKey;
        this.errorCode = errorCode;
        this.messageArgs = messageArgs;
    }

    public FormValidationError(FormValidationResult.Severity severity, String sheetName, int row, int column, String messageKey, String errorCode, Object[] messageArgs) {
        this(severity, messageKey, errorCode, messageArgs);
        this.sheetName = sheetName;
        this.row = row;
        this.column = column;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public FormValidationResult.Severity getSeverity() {
        return severity;
    }

    public String getSheetName() {
        return sheetName;
    }

    public int getRow() {
        return row;
    }

    public int getColumn() {
        return column;
    }

    public String getLocalizedMessage(Locale locale) {
        try {
            ResourceBundle bundle = ResourceBundle.getBundle("i18n/messages", locale);
            String pattern = bundle.getString(messageKey);
            return MessageFormat.format(pattern, messageArgs);
        } catch (Exception e) {
            return "Error: " + messageKey + " (missing translation)";
        }
    }
}
