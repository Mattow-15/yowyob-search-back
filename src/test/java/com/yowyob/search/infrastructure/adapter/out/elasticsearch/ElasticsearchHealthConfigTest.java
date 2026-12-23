package com.yowyob.search.infrastructure.adapter.out.elasticsearch;

import static org.assertj.core.api.Assertions.assertThat;

import co.elastic.clients.elasticsearch.cat.health.HealthRecord;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.Status;

class ElasticsearchHealthConfigTest {

    @Test
    void onlyRedClusterIsOutOfService() {
        assertThat(statusFor("green")).isEqualTo(Status.UP);
        assertThat(statusFor("yellow")).isEqualTo(Status.UP);
        assertThat(statusFor("red")).isEqualTo(Status.OUT_OF_SERVICE);
    }

    private static Status statusFor(String clusterStatus) {
        return ElasticsearchHealthConfig.toHealth(
                List.of(HealthRecord.of(r -> r.status(clusterStatus)))).getStatus();
    }
}
