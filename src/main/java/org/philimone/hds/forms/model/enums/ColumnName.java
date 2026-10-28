package org.philimone.hds.forms.model.enums;

public enum ColumnName {
    /* Sheet Names */
    SHEET_COLUMNS("columns"),
    SHEET_OPTIONS("options"),
    SHEET_SETTINGS("settings"),

    /* Common Columns */
    NAME("name"),
    LABEL("label"),
    READONLY("readonly"),
    DISPLAY_CONDITION("display_condition"),
    DISPLAY_STYLE("display_style"),
    HIDDEN("hidden"),

    /* Columns Sheet Specific */
    TYPE("type"),
    GROUP("group"),
    GROUP_LABEL("group_label"),
    REPEAT_COUNT("repeat_count"),
    OPTIONS("options"),
    SENSITIVE_TYPE("sensitive_type"),
    VALIDATION("validation"),
    VALIDATION_MESSAGE("validation_message"),
    DEFAULT_VALUE("default_value"),
    CALCULATION("calculation"),
    REQUIRED("required"),

    /* Options Sheet Specific */
    VALUE("value"),

    /* Settings Sheet Specific */
    FORM_ID("form_id"),
    FORM_NAME("form_name"),
    FORM_VERSION("form_version"),
    REPEAT_NAME("repeat_name"),
    REPEAT_XML_NODE("repeat_xml_node"),

    /* Special Values */
    HEADER("header");

    private final String code;

    ColumnName(String code) {
        this.code = code;
    }

    public String getCode() {
        return code;
    }

    @Override
    public String toString() {
        return code;
    }
}
