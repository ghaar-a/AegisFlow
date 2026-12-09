package com.aegisflow.architecture.fixtures.valid.alpha.domain;

/** Valid fixture: framework-free domain object. */
public final class AlphaEntity {

    private final String name;

    public AlphaEntity(String name) {
        this.name = name;
    }

    public String name() {
        return name;
    }
}