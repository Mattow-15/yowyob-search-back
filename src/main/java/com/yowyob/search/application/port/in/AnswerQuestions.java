package com.yowyob.search.application.port.in;

import com.yowyob.search.domain.model.Answer;
import com.yowyob.search.domain.model.Faq;
import com.yowyob.search.domain.model.SearchQuery;
import reactor.core.publisher.Mono;

/** Répondre en langage naturel à partir des documents trouvés. */
public interface AnswerQuestions {

    Mono<Answer> answer(SearchQuery query);

    Mono<Faq> faq(SearchQuery query);
}
