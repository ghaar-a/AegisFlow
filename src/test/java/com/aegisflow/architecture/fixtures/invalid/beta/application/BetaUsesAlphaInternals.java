package com.aegisflow.architecture.fixtures.invalid.beta.application;

import com.aegisflow.architecture.fixtures.invalid.alpha.domain.AlphaEntity;

/** INTENTIONALLY INVALID: reaches into another module's domain instead of its api. */
public class BetaUsesAlphaInternals {

    private AlphaEntity entity;
}