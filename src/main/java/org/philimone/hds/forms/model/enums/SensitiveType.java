package org.philimone.hds.forms.model.enums;

import java.util.HashMap;
import java.util.Map;

public enum SensitiveType {

    PERSON_NAME    ("person_name",    "sensitiveType.personName"),
    PHONE_NUMBER   ("phone_number",   "sensitiveType.phoneNumber"),
    GPS            ("gps",            "sensitiveType.gps"),
    DATE           ("date",           "sensitiveType.date"),
    NOT_APPLICABLE ("not_applicable", "sensitiveType.notApplicable");

    private String code;
    private String name;

    SensitiveType(String code, String name){
        this.code = code;
        this.name = name;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    /* Finding entity by code */
    private static final Map<String, SensitiveType> TYPES = new HashMap<>();

    static {
        for (SensitiveType e: values()) {
            TYPES.put(e.code, e);
        }
    }

    public static SensitiveType getFrom(String code) {
        if (code == null) return NOT_APPLICABLE;
        if (TYPES.containsKey(code)) return TYPES.get(code);
        return NOT_APPLICABLE;
    }
}
