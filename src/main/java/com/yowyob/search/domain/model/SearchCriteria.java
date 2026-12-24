package com.yowyob.search.domain.model;

import java.util.Set;

/**
 * Critères de recherche résolus par le métier, indépendants du moteur utilisé.
 *
 * @param tenantId           entreprise où chercher, ou null pour toutes (recherche publique :
 *                           les collections publiques de toutes les entreprises).
 * @param collections        collections où chercher (jamais vide).
 * @param text               mots cherchés, sans accents ni mots vides (vide = tout).
 * @param accentedTerms      mots accentués d'origine, cherchés en plus de {@code text}.
 * @param favoredCollection  collection dont les documents remontent en tête.
 * @param center             centre géographique, ou null (filtre par rayon + tri par distance ;
 *                           une fiche sans position n'est pas écartée, elle passe après).
 * @param vector             sens de la requête, ou null (recherche par mots seule).
 */
public record SearchCriteria(
        String tenantId,
        Set<String> collections,
        String text,
        String accentedTerms,
        String favoredCollection,
        GeoPoint center,
        double radiusKm,
        float[] vector,
        int page,
        int size) {
}
