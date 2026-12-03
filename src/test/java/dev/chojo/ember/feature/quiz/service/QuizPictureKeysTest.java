/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuestionConfig.ImageLabel.LabelTerm;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig.ImageMatch;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig.ImageMatch.MatchItem;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * A copied question names its copied pictures, and never one of its source.
 */
class QuizPictureKeysTest {

    @Test
    void everyPictureKeyIsRenamedAndOneWithoutACopyIsDropped() {
        UUID copied = UUID.randomUUID();
        UUID copy = UUID.randomUUID();
        UUID lost = UUID.randomUUID();
        var config = new ImageMatch(
                List.of(new MatchItem("i1", copied.toString(), "t1"), new MatchItem("i2", lost.toString(), "t2")),
                List.of(new LabelTerm("t1", "Hydrant"), new LabelTerm("t2", "Verteiler")),
                1);

        var renamed = (ImageMatch) QuizPictureKeys.rename(QuizQuestionType.IMAGE_MATCH, config, Map.of(copied, copy));

        assertEquals(copy.toString(), renamed.items().get(0).pictureKey());
        assertNull(renamed.items().get(1).pictureKey());
        assertEquals("t1", renamed.items().get(0).termId());
    }
}
