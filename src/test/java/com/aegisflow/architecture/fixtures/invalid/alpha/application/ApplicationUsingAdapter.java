package com.aegisflow.architecture.fixtures.invalid.alpha.application;

import com.aegisflow.architecture.fixtures.invalid.alpha.adapter.out.persistence.AlphaPersistenceAdapter;

/** INTENTIONALLY INVALID: application depends directly on an adapter instead of a port. */
public class ApplicationUsingAdapter {

    private AlphaPersistenceAdapter adapter;
}