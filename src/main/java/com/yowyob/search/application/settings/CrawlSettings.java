package com.yowyob.search.application.settings;

import com.yowyob.search.domain.model.CrawlArea;
import java.util.List;

/** Ce qu'il faut crawler, et où le ranger. */
public record CrawlSettings(String tenantId, String collection, List<CrawlArea> areas, List<String> types) {
}
