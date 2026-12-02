package com.peersphere.learning.question;

import org.springframework.data.domain.Sort;

public enum QuestionSort {
    RECENT(Sort.by(Sort.Order.desc("createdAt"))),
    ACTIVE(Sort.by(Sort.Order.desc("lastActivityAt"))),
    /** Most answered first. */
    POPULAR(Sort.by(Sort.Order.desc("answerCount"), Sort.Order.desc("createdAt")));

    private final Sort sort;

    QuestionSort(Sort sort) {
        this.sort = sort;
    }

    Sort sort() {
        return sort;
    }
}
