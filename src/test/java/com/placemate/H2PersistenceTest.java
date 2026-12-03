package com.placemate;

import org.springframework.test.context.ActiveProfiles;

/**
 * ENVIRONMENT: in-memory H2 (MySQL compatibility mode). Isolated test, always runs.
 * It proves the mappings, migrations and repositories are consistent, but it is NOT a MySQL test.
 */
@ActiveProfiles("h2")
class H2PersistenceTest extends AbstractPersistenceTest {
}
