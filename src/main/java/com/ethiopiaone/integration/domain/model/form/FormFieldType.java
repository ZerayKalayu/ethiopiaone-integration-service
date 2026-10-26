// domain/model/form/FormFieldType.java
package com.ethiopiaone.integration.domain.model.form;

/**
 * Supported logical types of a dynamic service form field. These drive both
 * backend validation of submitted form data and (in Phase 2) frontend
 * rendering of the form input control.
 */
public enum FormFieldType {
    TEXT,
    NUMBER,
    BOOLEAN,
    ENUM,
    DATE,
    FILE
}
