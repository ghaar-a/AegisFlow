package com.aegisflow.architecture.fixtures.invalid.alpha.adapter.in.web;

import com.aegisflow.architecture.fixtures.invalid.alpha.adapter.out.persistence.AlphaPersistenceAdapter;

/** INTENTIONALLY INVALID: inbound adapter talks directly to an outbound adapter. */
public class InboundUsingOutbound {

    private AlphaPersistenceAdapter persistence;
}