package com.yowyob.search.application.port.out;

import reactor.core.publisher.Mono;

/**
 * Transforme un texte en vecteur qui représente son sens. Le métier ignore d'où vient le modèle :
 * service séparé aujourd'hui, modèle intégré au programme demain.
 */
public interface EmbeddingGenerator {

    /** Vecteur du texte, ou vide si indisponible (la recherche se fait alors par mots seulement). */
    Mono<float[]> embed(String text);
}
