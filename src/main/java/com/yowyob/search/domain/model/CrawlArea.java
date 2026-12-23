package com.yowyob.search.domain.model;

/** Zone à parcourir : une ville, son centre et un rayon. */
public record CrawlArea(String name, double latitude, double longitude, int radiusMeters) {
}
