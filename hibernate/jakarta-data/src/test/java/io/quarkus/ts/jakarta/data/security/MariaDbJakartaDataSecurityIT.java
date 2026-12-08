package io.quarkus.ts.jakarta.data.security;

import io.quarkus.test.bootstrap.MariaDbService;
import io.quarkus.test.bootstrap.RestService;
import io.quarkus.test.scenarios.QuarkusScenario;
import io.quarkus.test.scenarios.annotations.DisabledOnSemeruJdk;
import io.quarkus.test.services.Container;
import io.quarkus.test.services.QuarkusApplication;

@QuarkusScenario
// TODO: enable when Semeru with condy bug fix is shipped, expected to land in Jan 2027
@DisabledOnSemeruJdk(reason = "OpenJ9 condy bug breaks Quarkus 4 app startup, see https://github.com/eclipse-openj9/openj9/issues/25187")
public class MariaDbJakartaDataSecurityIT extends AbstractJakartaDataSecurityIT {

    @Container(image = "${mariadb.12.image}", port = 3306, expectedLog = "socket: '.*sock'  port: 3306")
    static final MariaDbService database = new MariaDbService();

    @QuarkusApplication(properties = "maria.properties")
    static final RestService app = createApp(database, "mariadb");
}
