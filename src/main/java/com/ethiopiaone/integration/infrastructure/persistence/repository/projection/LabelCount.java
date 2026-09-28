// infrastructure/persistence/repository/projection/LabelCount.java
package com.ethiopiaone.integration.infrastructure.persistence.repository.projection;

// Spring Data interface projection for "label -> count" aggregate rows.
public interface LabelCount {
    String getLabel();
    long getCount();
}
