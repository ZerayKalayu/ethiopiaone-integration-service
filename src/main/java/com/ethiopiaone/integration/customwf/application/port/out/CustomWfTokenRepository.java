package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.enums.CustomWfTokenState;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfToken;

import java.util.List;
import java.util.Optional;

/**
 * Persistence port for custom-engine tokens.
 */
public interface CustomWfTokenRepository {

    CustomWfToken save(CustomWfToken token);

    List<CustomWfToken> findByInstanceKey(Long instanceKey);

    List<CustomWfToken> findByInstanceKeyAndState(Long instanceKey, CustomWfTokenState state);

    Optional<CustomWfToken> findById(Long id);
}