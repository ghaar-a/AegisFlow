package com.aegisflow.architecture.fixtures.valid.beta.application;

import com.aegisflow.architecture.fixtures.valid.alpha.api.AlphaApi;

/** Valid fixture: consumes another module only through its api package. */
public class BetaService {

    private final AlphaApi alpha;

    public BetaService(AlphaApi alpha) {
        this.alpha = alpha;
    }

    public String describe() {
        return "beta uses " + alpha.name();
    }
}