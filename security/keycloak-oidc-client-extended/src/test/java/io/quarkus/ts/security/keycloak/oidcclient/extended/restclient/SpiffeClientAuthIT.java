package io.quarkus.ts.security.keycloak.oidcclient.extended.restclient;

import static io.quarkus.test.bootstrap.KeycloakService.DEFAULT_REALM;
import static io.quarkus.test.bootstrap.KeycloakService.DEFAULT_REALM_BASE_PATH;
import static io.quarkus.test.bootstrap.KeycloakService.DEFAULT_REALM_FILE;

import org.junit.jupiter.api.BeforeAll;
import org.testcontainers.Testcontainers;

import io.quarkus.test.bootstrap.KeycloakService;
import io.quarkus.test.bootstrap.Protocol;
import io.quarkus.test.scenarios.QuarkusScenario;
import io.quarkus.test.services.KeycloakContainer;

@QuarkusScenario
public class SpiffeClientAuthIT extends AbstractSpiffeClientAuthIT {

    // Keycloak must fetch the SPIFFE bundle from the application running on the host. Resolving the host from inside
    // the container is platform specific (e.g. on Windows host.docker.internal points to the Podman VM, not Windows),
    // so we use the Testcontainers SSH tunnel. The tunnel container must be running before Keycloak is created,
    // otherwise Keycloak does not get the host.testcontainers.internal hosts entry. The port here is a placeholder.
    static {
        Testcontainers.exposeHostPorts(65000);
    }

    @KeycloakContainer(runKeycloakInProdMode = true, command = { "start", "--import-realm",
            "--hostname-strict=false", "--features=client-auth-federated,spiffe" })
    static KeycloakService keycloak = new KeycloakService(DEFAULT_REALM_FILE, DEFAULT_REALM, DEFAULT_REALM_BASE_PATH);

    @BeforeAll
    public static void setup() {
        int appPort = app.getURI(Protocol.HTTP).getPort();
        Testcontainers.exposeHostPorts(appPort);
        String bundleUrl = "http://host.testcontainers.internal:" + appPort + "/spiffe-test/bundle";
        createSpiffeIdentityProvider(bundleUrl);
    }
}