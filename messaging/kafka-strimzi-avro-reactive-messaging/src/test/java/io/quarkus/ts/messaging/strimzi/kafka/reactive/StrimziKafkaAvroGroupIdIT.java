package io.quarkus.ts.messaging.strimzi.kafka.reactive;

import org.junit.jupiter.api.Tag;

import io.quarkus.test.bootstrap.KafkaService;
import io.quarkus.test.bootstrap.RestService;
import io.quarkus.test.scenarios.QuarkusScenario;
import io.quarkus.test.scenarios.annotations.DisabledOnNative;
import io.quarkus.test.services.KafkaContainer;
import io.quarkus.test.services.QuarkusApplication;
import io.quarkus.test.services.containers.model.KafkaVendor;

@Tag("QUARKUS-1089")
@QuarkusScenario
@DisabledOnNative(reason = "https://github.com/quarkusio/quarkus/issues/57243") //todo enable when fixed
public class StrimziKafkaAvroGroupIdIT extends BaseKafkaAvroGroupIdIT {

    @KafkaContainer(vendor = KafkaVendor.STRIMZI_CLUSTER, withRegistry = true, registryPath = "/apis/registry/v3")
    static KafkaService kafka = new KafkaService();

    @QuarkusApplication
    static RestService appGroupIdA = new RestService()
            .withProperties("strimzi-application.properties")
            .withProperty("cron.expr", "disabled")
            .withProperty("kafka.bootstrap.servers", kafka::getBootstrapUrl)
            .withProperty("kafka.registry.url", kafka::getRegistryUrl)
            .withProperty("mp.messaging.incoming.channel-stock-price.group.id", "groupA");

    @QuarkusApplication
    static RestService appGroupIdB = new RestService()
            .withProperties("strimzi-application.properties")
            .withProperty("cron.expr", "disabled")
            .withProperty("kafka.bootstrap.servers", kafka::getBootstrapUrl)
            .withProperty("kafka.registry.url", kafka::getRegistryUrl)
            .withProperty("mp.messaging.incoming.channel-stock-price.group.id", "groupB");

    @Override
    public RestService getAppA() {
        return appGroupIdA;
    }

    @Override
    public RestService getAppB() {
        return appGroupIdB;
    }
}
