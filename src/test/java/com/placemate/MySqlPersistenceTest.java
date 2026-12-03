package com.placemate;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * ENVIRONMENT: the REAL MySQL server configured by the DB_* environment variables
 * (see application.yml). Skipped automatically when DB_PASSWORD is not set.
 * Runs the exact same assertions as H2PersistenceTest. Every test rolls back, so no data is left behind.
 */
@EnabledIfEnvironmentVariable(named = "DB_PASSWORD", matches = ".+")
class MySqlPersistenceTest extends AbstractPersistenceTest {
}
