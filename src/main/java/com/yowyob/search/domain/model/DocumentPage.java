package com.yowyob.search.domain.model;

import java.util.List;

/** Page de documents et nombre total de documents correspondants. */
public record DocumentPage(long total, List<SearchDocument> documents) {
}
