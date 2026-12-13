package com.playground;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("test")
@SpringBootTest
class DatabaseConnectionTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void connectsToMySql() {
        String db = jdbc.queryForObject("SELECT DATABASE()", String.class);
        String version = jdbc.queryForObject("SELECT VERSION()", String.class);
        System.out.println("Connected to MySQL " + version + ", database " + db);
        assertThat(db).isEqualTo("sankalan_test");
    }
}
