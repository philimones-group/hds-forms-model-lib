package org.philimone.hds.forms.model.enums;

import java.util.HashMap;
import java.util.Map;

/**
 *
 */
public enum ColumnDisplayStyle {

    SELECTED_ONLY ("selected_only"),
    PHONE_NUMBER ("phone_number");

    /* others will be added as we need them */

    private String code;

    ColumnDisplayStyle(String code){
        this.code = code;
    }

    public String getCode() {
        return code;
    }

    /* Finding entity by code */
    private static final Map<String, ColumnDisplayStyle> TYPES = new HashMap<>();

    static {
        for (ColumnDisplayStyle e: values()) {
            TYPES.put(e.code, e);
        }
    }

    public static ColumnDisplayStyle getFrom(String code) {
        return TYPES.get(code);
    }

}
