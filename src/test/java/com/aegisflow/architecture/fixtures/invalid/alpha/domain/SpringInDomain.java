package com.aegisflow.architecture.fixtures.invalid.alpha.domain;

import org.springframework.context.ApplicationContext;

/** INTENTIONALLY INVALID: domain depends on Spring. */
public class SpringInDomain {

    private ApplicationContext context;
}