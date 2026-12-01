package io.quarkus.ts.vertx.sql.handlers;

import io.quarkus.test.bootstrap.MySqlService;
import io.quarkus.test.bootstrap.RestService;
import io.quarkus.test.scenarios.QuarkusScenario;
import io.quarkus.test.scenarios.annotations.DisabledOnSemeruJdk;
import io.quarkus.test.services.Container;
import io.quarkus.test.services.QuarkusApplication;

@QuarkusScenario
@DisabledOnSemeruJdk(reason = "OpenJ9 condy bug breaks Quarkus 4 app startup, see https://github.com/eclipse-openj9/openj9/issues/25187")
public class MysqlHandlerIT extends CommonTestCases {
    private static final String DATABASE = "amadeus";

    @Container(image = "${mysql.image}", port = 3306, expectedLog = "ready for connections.* port: 3306")
    static MySqlService mysql = new MySqlService()
            .with("test", "test", DATABASE);

    @QuarkusApplication
    static final RestService app = new RestService()
            .withProperty("quarkus.datasource.mysql.username", mysql.getUser())
            .withProperty("quarkus.datasource.mysql.password", mysql.getPassword())
            .withProperty("quarkus.datasource.mysql.jdbc.url", mysql::getJdbcUrl)
            .withProperty("quarkus.datasource.mysql.reactive.url", mysql::getReactiveUrl)
            .withProperty("app.selected.db", "mysql")
            // Enable Flyway for MySQL
            .withProperty("quarkus.flyway.mysql.migrate-at-start", "true");
}
