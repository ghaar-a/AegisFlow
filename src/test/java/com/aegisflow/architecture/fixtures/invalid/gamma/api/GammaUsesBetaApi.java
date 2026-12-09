package com.aegisflow.architecture.fixtures.invalid.gamma.api;

import com.aegisflow.architecture.fixtures.invalid.beta.api.BetaApi;

/** INTENTIONALLY INVALID: gamma is not allowed to depend on beta, even through its api. */
public class GammaUsesBetaApi {

    private BetaApi beta;
}