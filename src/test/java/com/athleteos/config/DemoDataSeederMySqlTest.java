package com.athleteos.config;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

/** Same end-to-end assertions against the real V1 MySQL schema in a disposable CI database.
 * The exact local-only URL is required; a Railway/other database URL cannot activate this test. */
@EnabledIfEnvironmentVariable(named = "ATHLETEOS_TEST_MYSQL_URL",
    matches = "jdbc:mysql://127\\.0\\.0\\.1:3307/athleteos_ci\\?sslMode=DISABLED&allowPublicKeyRetrieval=true&serverTimezone=UTC")
@SpringBootTest(properties = {
    "spring.datasource.url=${ATHLETEOS_TEST_MYSQL_URL}",
    "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
    "spring.datasource.username=athleteos_ci",
    "spring.datasource.password=${ATHLETEOS_TEST_MYSQL_PASSWORD}",
    "spring.jpa.hibernate.ddl-auto=validate",
    "spring.flyway.enabled=true",
    "spring.flyway.url=${ATHLETEOS_TEST_MYSQL_URL}",
    "spring.flyway.user=athleteos_ci",
    "spring.flyway.password=${ATHLETEOS_TEST_MYSQL_PASSWORD}",
    "athleteos.demo-seed.enabled=false"
})
@AutoConfigureMockMvc
class DemoDataSeederMySqlTest extends DemoDataSeederTest {
}
