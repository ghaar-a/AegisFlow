package com.aegisflow.architecture.fixtures.invalid.beta.api;

import com.aegisflow.architecture.fixtures.invalid.alpha.api.AlphaApi;

/** INTENTIONALLY INVALID: closes the dependency cycle with AlphaApi. */
public interface BetaApi {

    AlphaApi alpha();
}