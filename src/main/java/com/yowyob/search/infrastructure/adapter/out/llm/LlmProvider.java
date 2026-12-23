package com.yowyob.search.infrastructure.adapter.out.llm;

import reactor.core.publisher.Mono;

/** Un fournisseur d'IA. Ajouter un fournisseur = ajouter une classe, sans toucher au reste. */
interface LlmProvider {

    /** Texte généré, ou vide si le fournisseur n'est pas configuré ou ne répond pas. */
    Mono<String> generate(String prompt);
}
