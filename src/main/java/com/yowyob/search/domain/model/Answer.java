package com.yowyob.search.domain.model;

import java.util.List;

/** Réponse rédigée à partir des documents trouvés ; {@code sources} = uniquement des documents réels. */
public record Answer(String text, String query, List<SearchDocument> sources) {
}
