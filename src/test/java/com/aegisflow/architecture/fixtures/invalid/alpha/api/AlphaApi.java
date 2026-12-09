package com.aegisflow.architecture.fixtures.invalid.alpha.api;

import com.aegisflow.architecture.fixtures.invalid.beta.api.BetaApi;

/** INTENTIONALLY INVALID: forms a dependency cycle with BetaApi (alpha depends on beta). */
public interface AlphaApi {

    BetaApi beta();
}