package com.yowyob.search.infrastructure.adapter.out.elasticsearch;

import org.springframework.data.elasticsearch.repository.ReactiveElasticsearchRepository;

public interface SearchDocRepository extends ReactiveElasticsearchRepository<SearchDoc, String> {
}
