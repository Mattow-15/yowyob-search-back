package com.yowyob.search.infrastructure.adapter.in.web;

import org.springframework.web.server.ServerWebExchange;

/** Adresse IP réelle de l'appelant (derrière Traefik), pour « près de moi ». */
final class ClientIp {

    private ClientIp() {
    }

    static String of(ServerWebExchange exchange) {
        String forwarded = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return exchange.getRequest().getRemoteAddress() != null
                ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress()
                : null;
    }
}
