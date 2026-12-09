package com.aegisflow.architecture.fixtures.valid.alpha.application;

import com.aegisflow.architecture.fixtures.valid.alpha.api.AlphaApi;
import com.aegisflow.architecture.fixtures.valid.alpha.domain.AlphaEntity;

/** Valid fixture: use case that depends on its own domain and implements its own api. */
public class AlphaService implements AlphaApi {

    private final AlphaEntity entity = new AlphaEntity("alpha");

    @Override
    public String name() {
        return entity.name();
    }
}