package io.quarkus.ts.quarkus.cli;

import static io.quarkus.test.utils.MavenUtils.BATCH_MODE;
import static io.quarkus.test.utils.MavenUtils.DISPLAY_ERRORS;
import static io.quarkus.test.utils.MavenUtils.DISPLAY_VERSION;
import static io.quarkus.test.utils.MavenUtils.MVN_REPOSITORY_LOCAL;
import static io.quarkus.test.utils.MavenUtils.PACKAGE_GOAL;
import static io.quarkus.test.utils.MavenUtils.SKIP_PROGRESS;
import static io.quarkus.test.utils.MavenUtils.SKIP_TESTS;
import static io.quarkus.test.utils.MavenUtils.withProperty;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import jakarta.inject.Inject;

import org.apache.maven.model.Model;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.OS;

import io.quarkus.test.bootstrap.QuarkusCliClient;
import io.quarkus.test.bootstrap.QuarkusCliRestService;
import io.quarkus.test.scenarios.QuarkusScenario;
import io.quarkus.test.scenarios.annotations.DisabledOnNative;
import io.quarkus.test.util.QuarkusCLIUtils;
import io.quarkus.test.utils.Command;

@QuarkusScenario
@Tag("quarkus-cli")
@Tag("https://github.com/quarkusio/quarkus/issues/57381")
@DisabledOnNative(reason = "Only for JVM verification")
public class QuarkusCliWorkspaceInterpolationIT {

    // Maven must stay 3.10.0, the only Maven that skips interpolating user and system properties when reading an
    // artifact descriptor. Later versions pass with or without the Quarkus fix.
    // https://github.com/apache/maven/commit/d443a15fb5033a7745f5a73728b3ae672db5a4d6
    private static final String MAVEN_VERSION = "3.10.0";
    private static final String DISTRIBUTION_URL = "https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/"
            + MAVEN_VERSION + "/apache-maven-" + MAVEN_VERSION + "-bin.zip";
    // SHA-256, verified against the published SHA-512 and PGP signature.
    // Update with MAVEN_VERSION
    private static final String ZIP_SHA256 = "1f6d9909266510f039f59aa0e13dcd2c66da85f043e56276e41f2918f8bddaff";
    private static final String MAVEN_WRAPPER_PROPERTIES = ".mvn/wrapper/maven-wrapper.properties";
    private static final String URL_PREFIX = "distributionUrl=";
    private static final String SHA_256_PREFIX = "distributionSha256Sum=";

    private static final String PLATFORM_VERSION_PROPERTY = "quarkus.platform.version";
    // Version that is certain not to resolve, so that the build fails if the POM property is used.
    private static final String UNRESOLVABLE_VERSION = "0.0.0-does-not-exist";

    private static final String WORKSPACE_DISCOVERY = withProperty("quarkus.bootstrap.workspace-discovery", "true");
    private static final String GENERATE_CODE_GOAL = "quarkus:generate-code";
    private static final String REST_EXTENSION = "quarkus-rest";

    @Inject
    static QuarkusCliClient cliClient;

    /**
     * The platform version is not in the POM at all and is passed only on the command line.
     * Without the fix the bootstrap resolves the BOM at the literal '${quarkus.platform.version}'.
     */
    @Test
    public void platformVersionSuppliedOnlyOnCommandLine() throws Exception {
        QuarkusCliRestService app = createAppBuiltWithRestrictedInterpolationMaven("cli-prop-only");
        // read the version the CLI generated before dropping the property that holds it
        String platformVersion = getPlatformVersion(app);

        Model pom = QuarkusCLIUtils.getPom(app);
        pom.getProperties().remove(PLATFORM_VERSION_PROPERTY);
        QuarkusCLIUtils.savePom(app, pom);

        String output = runMaven(app, withProperty(PLATFORM_VERSION_PROPERTY, platformVersion), WORKSPACE_DISCOVERY,
                GENERATE_CODE_GOAL);

        assertFalse(output.contains("${" + PLATFORM_VERSION_PROPERTY + "}"),
                "The platform version passed on the command line was not interpolated in the application POM. Output: "
                        + output);
    }

    /**
     * The POM pins a platform version and the command line overrides it.
     * Maven's own build honors the command line, so without the fix the
     * bootstrap silently keeps resolving the version pinned in the POM.
     */
    @Test
    public void commandLinePropertyOverridesPomProperty() throws Exception {
        QuarkusCliRestService app = createAppBuiltWithRestrictedInterpolationMaven("cli-prop-override");
        // read the version the CLI generated before overwriting the property that holds it
        String platformVersion = getPlatformVersion(app);

        Properties pinnedVersion = new Properties();
        pinnedVersion.setProperty(PLATFORM_VERSION_PROPERTY, UNRESOLVABLE_VERSION);
        QuarkusCLIUtils.changePropertiesInPom(app, pinnedVersion);

        String output = runMaven(app, withProperty(PLATFORM_VERSION_PROPERTY, platformVersion), WORKSPACE_DISCOVERY,
                SKIP_TESTS, PACKAGE_GOAL);

        assertFalse(output.contains(UNRESOLVABLE_VERSION),
                "The platform version pinned in the application POM was used instead of the one passed on the command line."
                        + " Output: " + output);
    }

    private QuarkusCliRestService createAppBuiltWithRestrictedInterpolationMaven(String name) throws Exception {
        QuarkusCliRestService app = cliClient.createApplication(name,
                QuarkusCliClient.CreateApplicationRequest.defaults().withExtensions(REST_EXTENSION));
        pinMavenWrapperDistribution(app);
        return app;
    }

    /**
     * Points the generated application's Maven Wrapper at MAVEN_VERSION
     */
    private static void pinMavenWrapperDistribution(QuarkusCliRestService app) throws Exception {
        Path wrapperProperties = app.getServiceFolder().resolve(MAVEN_WRAPPER_PROPERTIES);
        assertTrue(Files.exists(wrapperProperties),
                "The generated application has no Maven Wrapper, so the Maven version it builds with cannot be controlled."
                        + " Expected " + wrapperProperties);

        List<String> pinned = new ArrayList<>();
        boolean urlPinned = false;
        for (String line : Files.readAllLines(wrapperProperties)) {
            if (line.startsWith(URL_PREFIX)) {
                pinned.add(URL_PREFIX + DISTRIBUTION_URL);
                urlPinned = true;
            } else if (!line.startsWith(SHA_256_PREFIX)) {
                pinned.add(line);
            }
        }
        assertTrue(urlPinned, "No " + URL_PREFIX + " entry found in " + wrapperProperties);
        pinned.add(SHA_256_PREFIX + ZIP_SHA256);

        Files.write(wrapperProperties, pinned);
    }

    private static String getPlatformVersion(QuarkusCliRestService app) throws Exception {
        String platformVersion = QuarkusCLIUtils.getPom(app).getProperties().getProperty(PLATFORM_VERSION_PROPERTY);
        assertTrue(platformVersion != null && !platformVersion.isBlank(),
                "The generated application POM does not define the '" + PLATFORM_VERSION_PROPERTY + "' property");
        return platformVersion;
    }

    /**
     * Runs the application's Maven Wrapper and fails the test with the complete build output when the build does not succeed.
     */
    private static String runMaven(QuarkusCliRestService app, String... args) {
        List<String> command = new ArrayList<>();
        command.add(mavenWrapperOf(app));
        command.addAll(List.of(BATCH_MODE, DISPLAY_ERRORS, DISPLAY_VERSION, SKIP_PROGRESS));
        // the test suite may be run against a user-defined Maven repository, the build under test needs it too
        String localRepository = System.getProperty(MVN_REPOSITORY_LOCAL);
        if (localRepository != null && !localRepository.isBlank()) {
            command.add(withProperty(MVN_REPOSITORY_LOCAL, localRepository));
        }
        command.addAll(List.of(args));

        List<String> lines = new ArrayList<>();
        Exception buildFailure = null;
        try {
            new Command(command).outputToLines(lines).onDirectory(app.getServiceFolder()).runAndWait();
        } catch (Exception e) {
            buildFailure = e;
        }

        String output = String.join(System.lineSeparator(), lines);
        if (buildFailure != null) {
            fail("Maven build failed: " + buildFailure.getMessage() + System.lineSeparator() + output);
        }

        // guards against the wrapper being ignored, which would silently make these tests pass on a Maven
        // version that does not restrict interpolation in the first place
        String expectedBanner = "Apache Maven " + MAVEN_VERSION;
        assertTrue(output.contains(expectedBanner),
                "The build did not run with " + expectedBanner + ". Output: " + output);

        return output;
    }

    private static String mavenWrapperOf(QuarkusCliRestService app) {
        String wrapper = OS.WINDOWS.isCurrentOs() ? "mvnw.cmd" : "mvnw";
        File executable = app.getServiceFolder().resolve(wrapper).toAbsolutePath().toFile();
        assertTrue(executable.isFile(), "The generated application has no " + wrapper + ", expected " + executable);
        return executable.toString();
    }
}
