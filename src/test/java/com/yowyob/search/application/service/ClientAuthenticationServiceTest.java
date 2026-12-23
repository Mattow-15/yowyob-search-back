package com.yowyob.search.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class ClientAuthenticationServiceTest {

    @Test
    void remembersAcceptedClientsButAlwaysRechecksRefusedOnes() {
        AtomicInteger calls = new AtomicInteger();
        ClientAuthenticationService service = new ClientAuthenticationService((id, key) -> {
            calls.incrementAndGet();
            return Mono.just(key.equals("bonne"));
        }, Duration.ofMinutes(5));

        for (int i = 0; i < 2; i++) {
            StepVerifier.create(service.authenticate("app", "bonne")).expectNext(true).verifyComplete();
            StepVerifier.create(service.authenticate("app", "mauvaise")).expectNext(false).verifyComplete();
        }
        assertThat(calls).hasValue(3);
    }
}
