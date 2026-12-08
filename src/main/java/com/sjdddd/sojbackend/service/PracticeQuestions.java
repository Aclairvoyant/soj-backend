package com.sjdddd.sojbackend.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sjdddd.sojbackend.model.entity.Question;

/** Public practice scope; contest and management queries use their own authorization. */
public final class PracticeQuestions {
    private PracticeQuestions() {}

    private static final String VISIBLE = "isPublic = 1 AND contestOnly = 0 AND isDelete = 0";
    public static final String IDS = "SELECT id FROM question WHERE " + VISIBLE;

    public static QueryWrapper<Question> scope(QueryWrapper<Question> query) {
        return query.apply(VISIBLE);
    }
}
