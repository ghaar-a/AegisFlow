package com.aegisflow.architecture.fixtures.invalid.alpha.api;

import com.aegisflow.architecture.fixtures.invalid.alpha.domain.AlphaEntity;
import com.aegisflow.architecture.fixtures.invalid.beta.api.BetaApi;

/**
 * INTENTIONALLY INVALID:
 * - exposes a type from its own domain;
 * - forms a dependency cycle with BetaApi.
 */
public interface AlphaApi {

    AlphaEntity internalEntity();

    BetaApi beta();
}
