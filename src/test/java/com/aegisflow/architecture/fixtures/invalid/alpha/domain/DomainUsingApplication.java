package com.aegisflow.architecture.fixtures.invalid.alpha.domain;

import com.aegisflow.architecture.fixtures.invalid.alpha.application.ApplicationUsingAdapter;

/** INTENTIONALLY INVALID: domain depends on the application layer. */
public class DomainUsingApplication {

    private ApplicationUsingAdapter application;
}