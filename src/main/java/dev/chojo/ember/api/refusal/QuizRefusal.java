/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.api.refusal;

import io.javalin.http.HttpStatus;

/**
 * The named refusals of {@link Refusal.Area#QUIZZES}: quizzes.
 *
 * <p>A new refusal of this area goes at the end with the next free number, which is one above
 * the highest number here and in {@link RetiredRefusals}.
 */
public enum QuizRefusal implements Refusal {
    /** An answer written on a paper that is no longer being sat. */
    QUIZ_ALREADY_HANDED_IN(
            1,
            HttpStatus.CONFLICT,
            "This paper has already been handed in, so the answer was not saved. "
                    + "Reload the page to see it as it stands"),

    /** A paper handed in that was not still being written, whether already in or out of time. */
    QUIZ_NOT_HANDED_IN(
            2,
            HttpStatus.CONFLICT,
            "This paper could not be handed in: it is already in, or the time for it has run out. "
                    + "Reload the page to see where it stands"),

    /** A paper that went between being handed in and being read back. */
    QUIZ_ATTEMPT_NOT_HERE_AFTER_HANDING_IN(3, HttpStatus.NOT_FOUND, Sentences.QUIZ_ATTEMPT_NOT_HERE),

    /** A question that is gone, or belongs to another station's catalog. */
    QUIZ_QUESTION_NOT_HERE(4, HttpStatus.NOT_FOUND, Sentences.NOT_HERE_OR_NOT_YOURS),

    /** An attempt that is gone, asked for by a route that then checks whose test it was. */
    QUIZ_ATTEMPT_NOT_HERE(5, HttpStatus.NOT_FOUND, Sentences.QUIZ_ATTEMPT_NOT_HERE),

    /** An attempt that is gone, asked for by the member sitting it. */
    QUIZ_ATTEMPT_NOT_HERE_FOR_MEMBER(6, HttpStatus.NOT_FOUND, Sentences.QUIZ_ATTEMPT_NOT_HERE),

    /** A test attempt that belongs to somebody else. */
    QUIZ_ATTEMPT_NOT_YOURS(7, HttpStatus.FORBIDDEN, "That attempt is somebody else's"),

    /** A catalog that went before the change to it could be written. */
    QUIZ_CATALOG_NOT_CHANGED(9, HttpStatus.NOT_FOUND, Sentences.QUIZ_CATALOG_NOT_HERE),

    /** A catalog that went between being changed and being read back. */
    QUIZ_CATALOG_NOT_HERE_AFTER_CHANGE(10, HttpStatus.NOT_FOUND, Sentences.QUIZ_CATALOG_NOT_HERE),

    /** A catalog that was already gone when its deletion was asked for. */
    QUIZ_CATALOG_NOT_DELETED(11, HttpStatus.NOT_FOUND, Sentences.QUIZ_CATALOG_NOT_HERE),

    /** A grouping of questions that went before the change to it could be written. */
    QUIZ_CATEGORY_NOT_CHANGED(12, HttpStatus.NOT_FOUND, Sentences.QUIZ_CATEGORY_NOT_HERE),

    /** A grouping of questions that was already gone when its deletion was asked for. */
    QUIZ_CATEGORY_NOT_DELETED(13, HttpStatus.NOT_FOUND, Sentences.QUIZ_CATEGORY_NOT_HERE),

    /** An example file asked for in a format there is no example in. */
    QUIZ_TEMPLATE_FORMAT_UNKNOWN(14, HttpStatus.NOT_FOUND, "There is no example file in that format"),

    /** A test that went before the change to it could be written. */
    QUIZ_TEST_NOT_CHANGED(15, HttpStatus.NOT_FOUND, Sentences.QUIZ_TEST_NOT_HERE),

    /** A test that went between being changed and being read back. */
    QUIZ_TEST_NOT_HERE_AFTER_CHANGE(16, HttpStatus.NOT_FOUND, Sentences.QUIZ_TEST_NOT_HERE),

    /** A test that was already gone when its deletion was asked for. */
    QUIZ_TEST_NOT_DELETED(17, HttpStatus.NOT_FOUND, Sentences.QUIZ_TEST_NOT_HERE),

    /** A test that went between being started and being read back. */
    QUIZ_TEST_NOT_HERE_AFTER_ACTIVATION(18, HttpStatus.NOT_FOUND, Sentences.QUIZ_TEST_NOT_HERE),

    /** A test that went before it could be closed. */
    QUIZ_TEST_NOT_CLOSED(19, HttpStatus.NOT_FOUND, Sentences.QUIZ_TEST_NOT_HERE),

    /** A test that went between being closed and being read back. */
    QUIZ_TEST_NOT_HERE_AFTER_CLOSING(20, HttpStatus.NOT_FOUND, Sentences.QUIZ_TEST_NOT_HERE),

    /** A catalog named in a public teaser link by something that is not a number. */
    PUBLIC_QUIZ_CATALOG_NOT_A_NUMBER(
            21, HttpStatus.BAD_REQUEST, "The catalogs in that link must each be named by a number"),

    /**
     * A station named in a public teaser link by something that is not an identifier. It shares its
     * sentence with the miss below on purpose: the reader is a stranger on the open internet and is
     * owed nothing about whether a station answers to the identifier they hold.
     */
    PUBLIC_QUIZ_STATION_LINK_NOT_GOOD(22, HttpStatus.BAD_REQUEST, Sentences.PUBLIC_QUIZ_STATION_NOT_REACHED),

    /** A public teaser link naming a station that is not here. */
    PUBLIC_QUIZ_STATION_NOT_HERE(23, HttpStatus.NOT_FOUND, Sentences.PUBLIC_QUIZ_STATION_NOT_REACHED),

    /** A public teaser asking for a question without indicating which catalogs to draw it from. */
    PUBLIC_QUIZ_CATALOGS_NOT_NAMED(24, HttpStatus.BAD_REQUEST, Sentences.PUBLIC_QUIZ_CATALOGS_NOT_NAMED),

    /** A public teaser naming catalogs that come to nothing once read. */
    PUBLIC_QUIZ_CATALOGS_EMPTY(25, HttpStatus.BAD_REQUEST, Sentences.PUBLIC_QUIZ_CATALOGS_NOT_NAMED),

    /** No public question in any of the catalogs a teaser asked for. */
    PUBLIC_QUIZ_NO_QUESTION_HERE(26, HttpStatus.NOT_FOUND, "There is no question here to show from those catalogs"),

    /** A test whose questions or sections were being changed while it was being sat. */
    QUIZ_TEST_RUNNING_CANNOT_CHANGE(27, HttpStatus.BAD_REQUEST, "This test is running, so nothing was changed"),

    /** A catalog written down without a name. */
    QUIZ_CATALOG_NEEDS_A_NAME(29, HttpStatus.BAD_REQUEST, "A catalog needs a name, so nothing was saved"),

    /** A category written down without a name. */
    QUIZ_CATEGORY_NEEDS_A_NAME(30, HttpStatus.BAD_REQUEST, "A category needs a name, so nothing was saved"),

    /** Training asked for on a catalog that is not handed out for training. */
    QUIZ_CATALOG_NOT_FOR_TRAINING(31, HttpStatus.FORBIDDEN, "This catalog is not open for training"),

    /** A sheet sent to be read into questions with nothing in it. */
    QUIZ_SHEET_EMPTY(32, HttpStatus.BAD_REQUEST, "The sheet arrived empty, so nothing was read from it"),

    /** A sheet sent to be read into questions without indicating which column holds what. */
    QUIZ_SHEET_COLUMNS_NOT_MAPPED(
            33, HttpStatus.BAD_REQUEST, "Say which column holds what, so nothing was read from it"),

    /** A note about a question that is gone, or belongs to another station's catalog. */
    QUIZ_QUESTION_NOTE_NOT_HERE(34, HttpStatus.NOT_FOUND, Sentences.QUIZ_QUESTION_NOTE_NOT_HERE),

    /** A note about a question that was already gone when it was marked as dealt with. */
    QUIZ_QUESTION_NOTE_NOT_CLEARED(35, HttpStatus.NOT_FOUND, Sentences.QUIZ_QUESTION_NOTE_NOT_HERE),

    /** A question written down without a title. */
    QUIZ_QUESTION_NEEDS_A_TITLE(36, HttpStatus.BAD_REQUEST, "A question needs a title, so nothing was saved"),

    /** A question written down without indicating what kind of question it is. */
    QUIZ_QUESTION_NEEDS_A_KIND(37, HttpStatus.BAD_REQUEST, "A question needs a kind, so nothing was saved"),

    /** A question that went before the change to it could be written. */
    QUIZ_QUESTION_NOT_CHANGED(38, HttpStatus.NOT_FOUND, Sentences.QUIZ_QUESTION_NOT_HERE_ON_WRITE),

    /** A question that went between being changed and being read back, with the change already in. */
    QUIZ_QUESTION_NOT_HERE_AFTER_CHANGE(
            39,
            HttpStatus.NOT_FOUND,
            "The change to that question was saved, but it could not be read back. "
                    + "Reload the page to see it as it stands"),

    /** A question that was already gone when its deletion was asked for. */
    QUIZ_QUESTION_NOT_DELETED(40, HttpStatus.NOT_FOUND, Sentences.QUIZ_QUESTION_NOT_HERE_ON_WRITE),

    /** A picture asked for on a question that carries none. */
    QUIZ_QUESTION_PICTURE_NOT_HERE(41, HttpStatus.NOT_FOUND, "That question has no picture"),

    /** A picture for a question sent without the picture in it. */
    QUIZ_PICTURE_UPLOAD_WITHOUT_FILE(42, HttpStatus.BAD_REQUEST, Sentences.UPLOAD_MISSING_FILE),

    /** A picture for a question sent in a format that is not taken here. */
    QUIZ_PICTURE_KIND_NOT_TAKEN(43, HttpStatus.BAD_REQUEST, Sentences.KB_PICTURE_KIND_NOT_TAKEN),

    /** A picture for a question that could not be taken as it was sent. */
    QUIZ_PICTURE_NOT_SAVED(
            44, HttpStatus.BAD_REQUEST, "That picture could not be saved, so the question keeps the one it had"),

    /** A picture for a question that could not be worked through at all. */
    QUIZ_PICTURE_NOT_PROCESSED(45, HttpStatus.INTERNAL_SERVER_ERROR, Sentences.UPLOAD_NOT_PROCESSED),

    /** A test started by somebody it is not open to, whether by time or by who may sit it. */
    QUIZ_TEST_NOT_OPEN_TO_YOU(47, HttpStatus.FORBIDDEN, "This test is not open to you now, so no attempt was started"),

    /** An answer on a paper that is gone, reached for by somebody marking it. */
    QUIZ_ANSWER_NOT_HERE(49, HttpStatus.NOT_FOUND, "That answer is not here any more"),

    /** A mark given for an answer without indicating how many points it is worth. */
    QUIZ_GRADE_NEEDS_POINTS(50, HttpStatus.BAD_REQUEST, "Give the points for this answer, so no mark was saved"),

    /** A paper that went between its marks being written and being read back, with the marks in. */
    QUIZ_ATTEMPT_NOT_HERE_AFTER_GRADING(
            52,
            HttpStatus.NOT_FOUND,
            "The marks were saved, but that attempt could not be read back. "
                    + "Reload the page to see it as it stands"),

    /** A test written down without a title. */
    QUIZ_TEST_NEEDS_A_TITLE(54, HttpStatus.BAD_REQUEST, "A test needs a title, so nothing was saved"),

    /** A test started that was not waiting to be started. */
    QUIZ_TEST_NOT_A_DRAFT(55, HttpStatus.BAD_REQUEST, "This test has already been started, so nothing was changed"),

    /** Questions drawn again for a test that is being sat. */
    QUIZ_TEST_RUNNING_CANNOT_REDRAW(
            56, HttpStatus.BAD_REQUEST, "This test is running, so its questions cannot be drawn again"),

    /** A test opened for somebody without indicating who. */
    QUIZ_TEST_ACCESS_NEEDS_A_MEMBER(
            57, HttpStatus.BAD_REQUEST, "Name the member to open this test for, so nothing was saved"),

    /** A test that could not be made into a question sheet. */
    QUIZ_TEST_PDF_NOT_MADE(
            58, HttpStatus.INTERNAL_SERVER_ERROR, "That test could not be made into a PDF. Trying again may work"),

    /** A test that could not be made into an answer sheet. */
    QUIZ_TEST_SOLUTION_PDF_NOT_MADE(
            59,
            HttpStatus.INTERNAL_SERVER_ERROR,
            "The answer sheet could not be made into a PDF. Trying again may work"),

    /** A provider for generated questions written down without a key. */
    AI_PROVIDER_NEEDS_A_KEY(60, HttpStatus.BAD_REQUEST, "Give the key for this provider, so nothing was saved"),

    /** A provider that turned the key or the request away when its models were asked for. */
    AI_MODELS_NOT_LISTED_KEY_NOT_GOOD(
            61, HttpStatus.BAD_REQUEST, "The models could not be listed: check the key and the provider"),

    /** A provider that could not be reached at all when its models were asked for. */
    AI_MODELS_NOT_LISTED(62, HttpStatus.BAD_REQUEST, "The models could not be listed. Trying again may work"),

    /** Answers asked to be generated without the question they belong to. */
    AI_GENERATION_NEEDS_A_QUESTION(
            63, HttpStatus.BAD_REQUEST, "Give the question to work from, so nothing was generated"),

    /** Answers asked to be generated without the right answer to work around. */
    AI_GENERATION_NEEDS_THE_RIGHT_ANSWER(
            64, HttpStatus.BAD_REQUEST, "Give the right answer to work from, so nothing was generated"),

    /** A provider that turned the key, the model or the request away while generating. */
    AI_GENERATION_REFUSED(
            65,
            HttpStatus.BAD_REQUEST,
            "Nothing could be generated from that: check the key, the model and what was asked for"),

    /** A provider that could not be reached at all while generating. */
    AI_GENERATION_FAILED(66, HttpStatus.BAD_REQUEST, "Nothing could be generated this time. Trying again may work"),

    /** Questions asked to be generated without indicating what to generate. */
    AI_GENERATION_NEEDS_ENTRIES(
            67, HttpStatus.BAD_REQUEST, "Say what to generate and how much, so nothing was generated"),

    /** A generation whose results were already collected, or that another station started. */
    AI_GENERATION_NOT_HERE(
            68, HttpStatus.NOT_FOUND, "That generation is no longer here, so its questions cannot be collected"),

    /**
     * A catalog asked for by a paired instance that is not here, belongs to a third station or is
     * not among the ones shared with the asker. One code deliberately: distinguishing the three
     * would let a partner count its way through a question bank it was never given.
     */
    REMOTE_QUIZ_CATALOG_NOT_SHARED(69, HttpStatus.NOT_FOUND, "No catalog here is shared with you under that number"),

    /** An AI provider named in an address that is none this instance can call. */
    AI_KEY_PROVIDER_UNKNOWN(70, HttpStatus.BAD_REQUEST, "That AI provider is not one this instance can use"),

    /**
     * A personal AI setting saved without a key, where none is stored for that provider to keep: the
     * first save, a change of provider, or a stored key that no longer opens.
     */
    AI_KEY_MISSING(71, HttpStatus.BAD_REQUEST, "Enter the key for this provider, so nothing was saved"),

    /** A personal AI key that was saved and then could not be read back to answer with. */
    AI_KEY_NOT_READ_BACK(72, HttpStatus.INTERNAL_SERVER_ERROR, Sentences.CHANGE_SAVED_BUT_NOT_READ_BACK),

    /** A catalog to generate questions or answers for that is gone or belongs to another station. */
    AI_GENERATION_CATALOG_NOT_HERE(73, HttpStatus.NOT_FOUND, Sentences.QUIZ_CATALOG_NOT_HERE),

    /** The example catalog sheet Ember ships, missing from the build. Ours to look into. */
    QUIZ_CATALOG_EXAMPLE_MISSING(74, HttpStatus.INTERNAL_SERVER_ERROR, Sentences.QUIZ_CATALOG_EXAMPLE_NOT_READ),

    /** The example catalog sheet Ember ships, found but not read. Ours to look into. */
    QUIZ_CATALOG_EXAMPLE_NOT_READ(75, HttpStatus.INTERNAL_SERVER_ERROR, Sentences.QUIZ_CATALOG_EXAMPLE_NOT_READ),

    /** A catalog file uploaded that is not a single object at all. */
    QUIZ_CATALOG_FILE_NOT_AN_OBJECT(76, HttpStatus.BAD_REQUEST, Sentences.QUIZ_CATALOG_FILE_NOT_ONE),

    /** A catalog file uploaded that is neither the current kind nor the one earlier versions wrote. */
    QUIZ_CATALOG_FILE_NOT_RECOGNISED(77, HttpStatus.BAD_REQUEST, Sentences.QUIZ_CATALOG_FILE_NOT_ONE),

    /** A catalog file of the current kind whose contents do not fit it. */
    QUIZ_CATALOG_FILE_NOT_READ(78, HttpStatus.BAD_REQUEST, Sentences.QUIZ_CATALOG_FILE_NOT_ONE),

    /** A note about a question with nothing written in it. */
    QUIZ_QUESTION_NOTE_EMPTY(79, HttpStatus.BAD_REQUEST, "Say what is wrong with the question, so nothing was sent"),

    /** A sheet of questions to import that could not be read as a table. */
    QUIZ_IMPORT_SHEET_NOT_READ(
            80, HttpStatus.BAD_REQUEST, "The sheet could not be read as a table, so nothing was imported"),

    /** A row of a sheet to import naming a kind of question Ember does not know. */
    QUIZ_IMPORT_QUESTION_TYPE_UNKNOWN(
            81, HttpStatus.BAD_REQUEST, "A row names a kind of question Ember does not know, so nothing was imported"),

    /** A sheet to import without the column chosen to carry the questions. */
    QUIZ_IMPORT_QUESTION_COLUMN_MISSING(
            82,
            HttpStatus.BAD_REQUEST,
            "The sheet has no column with the name chosen for the questions, so nothing was imported"),

    /** A picture whose row exists but whose file is missing. */
    QUIZ_PICTURE_NOT_HERE(83, HttpStatus.NOT_FOUND, "That picture is not here"),

    /** A further picture for a question that could not be taken as it was sent. */
    QUIZ_EXTRA_PICTURE_NOT_SAVED(84, HttpStatus.BAD_REQUEST, "That picture could not be saved"),

    /** A picture asked for by a partner that is not one of a question in a catalog shared with it. */
    REMOTE_QUIZ_PICTURE_NOT_SHARED(85, HttpStatus.NOT_FOUND, "No picture here is shared with you under that name"),

    /** An import naming pictures that wait for another station, or waited too long and are gone. */
    QUIZ_IMPORT_STAGING_GONE(
            86, HttpStatus.NOT_FOUND, "The pictures of this import are no longer kept, upload the archive again"),

    /** A catalog archive that could not be unpacked, or holds no catalog file. */
    QUIZ_ARCHIVE_NOT_READ(
            87, HttpStatus.BAD_REQUEST, "The archive could not be read as a catalog, nothing was imported"),

    /** A catalog archive with a picture that is no picture taken here, or is too large. */
    QUIZ_ARCHIVE_PICTURE_NOT_TAKEN(
            88,
            HttpStatus.BAD_REQUEST,
            "A picture in the archive is too large or of a kind not taken, nothing was imported"),

    /** A catalog archive that unpacks to far more than any catalog needs. */
    QUIZ_ARCHIVE_TOO_LARGE(
            89, HttpStatus.BAD_REQUEST, "The archive unpacks to more than a catalog may hold, nothing was imported"),

    /** A row of a sheet naming a kind of question that needs pictures, which a sheet cannot carry. */
    QUIZ_IMPORT_TYPE_NEEDS_PICTURES(
            90,
            HttpStatus.BAD_REQUEST,
            "A row holds a kind of question with pictures, which a sheet cannot carry, so nothing was imported"),

    /** A picture to label whose places and terms do not fit together. */
    QUIZ_IMAGE_LABEL_DOES_NOT_FIT(
            91, HttpStatus.BAD_REQUEST, "The places and terms of a picture do not fit together, so nothing was saved"),

    /** Questions asked of an AI provider of a kind it cannot write, such as one built around a picture. */
    AI_GENERATION_TYPE_NOT_WRITTEN(
            92,
            HttpStatus.BAD_REQUEST,
            "Questions with pictures cannot be written by an AI provider, nothing was started"),

    /** Pictures to match whose terms do not fit together, or that name a picture of another question. */
    QUIZ_IMAGE_MATCH_DOES_NOT_FIT(
            93, HttpStatus.BAD_REQUEST, "The pictures and terms to match do not fit together, so nothing was saved"),

    /** A print of a test that has no questions drawn yet. */
    QUIZ_PAPER_NOTHING_TO_PRINT(
            94, HttpStatus.BAD_REQUEST, "The test has no questions to print yet, activate it first"),

    /** A print asking for no sheets or for more than one print may hold. */
    QUIZ_PAPER_COUNT_OUT_OF_RANGE(95, HttpStatus.BAD_REQUEST, "Between 1 and 100 sheets can be printed at once"),

    /** A print for a person who is not a member of the test's station. */
    QUIZ_PAPER_PERSON_NOT_HERE(96, HttpStatus.NOT_FOUND, "A person chosen is not a member here, nothing was printed"),

    /** A sheet code that leads to no sheet of this station. */
    QUIZ_PAPER_SHEET_NOT_HERE(97, HttpStatus.NOT_FOUND, "No sheet of this station has that code"),

    /** Answers entered for a sheet that was voided. */
    QUIZ_PAPER_SHEET_VOIDED(98, HttpStatus.CONFLICT, "That sheet was voided, so nothing was entered"),

    /** Answers entered a second time for the same sheet, or a sheet voided after its answers were entered. */
    QUIZ_PAPER_SHEET_ENTERED(99, HttpStatus.CONFLICT, "The answers of that sheet were entered already"),

    /** Answers of a sheet for a person who already has an attempt at the test. */
    QUIZ_PAPER_PERSON_HAS_AN_ATTEMPT(
            100, HttpStatus.CONFLICT, "That person already has an attempt at this test, so nothing was entered"),

    /** Answers of a blank sheet without the person who wrote them. */
    QUIZ_PAPER_PERSON_MISSING(101, HttpStatus.BAD_REQUEST, "Choose who wrote the sheet, so nothing was entered"),

    /** A pass threshold for a test's two parts outside 0 to 100 percent. */
    QUIZ_PRACTICAL_THRESHOLD_OUT_OF_RANGE(
            102, HttpStatus.BAD_REQUEST, "A pass threshold lies between 0 and 100 percent, nothing was saved"),

    /** A protocol run named as a test's practical part that is not one of the station's. */
    QUIZ_PRACTICAL_RUN_NOT_HERE(103, HttpStatus.NOT_FOUND, "That protocol run is not here, nothing was saved"),

    /** A closed protocol run named as a test's practical part. */
    QUIZ_PRACTICAL_RUN_CLOSED(
            104, HttpStatus.CONFLICT, "That protocol run is closed and takes nobody new, nothing was saved"),

    /** A run entry counted into an attempt that is not the person's own entry in the test's run. */
    QUIZ_PRACTICAL_ENTRY_NOT_HERE(
            105, HttpStatus.NOT_FOUND, "That entry of the protocol run is not this person's, nothing was taken over"),

    /** A run entry another attempt already counts. */
    QUIZ_PRACTICAL_ENTRY_TAKEN(
            106, HttpStatus.CONFLICT, "That entry of the protocol run already counts for another attempt"),

    /** A gap text without a gap in square brackets, or with a gap whose brackets hold nothing or only [?]. */
    QUIZ_GAP_TEXT_DOES_NOT_FIT(
            107,
            HttpStatus.BAD_REQUEST,
            "Write every answer of the gap text in square brackets where it belongs and replace every [?] with its word, nothing was saved"),

    /** A question written by an AI set to a person's question, or a person's question set to an AI one. */
    QUIZ_QUESTION_SOURCE_FIXED(
            108,
            HttpStatus.BAD_REQUEST,
            "Only a question written by an AI can be switched between checked and unchecked, nothing was saved"),

    /** A question given another type while a test, an attempt or a printed sheet holds it as it is. */
    QUIZ_QUESTION_IN_USE(
            109,
            HttpStatus.CONFLICT,
            "This question is part of a test, an attempt or a printed sheet and keeps its type, nothing was changed"),

    /** A question given another type with answers that do not fit that type. */
    QUIZ_QUESTION_TYPE_DOES_NOT_FIT(
            110, HttpStatus.BAD_REQUEST, "The answers do not fit the new question type, nothing was changed"),

    /** A question source of a test asks for more questions than its catalog and categories hold. */
    QUIZ_SOURCE_ASKS_FOR_TOO_MANY(
            111,
            HttpStatus.BAD_REQUEST,
            "A source asks for more questions than its catalog and categories hold, nothing was saved"),

    /** A test link that does not exist or was renewed or switched off since. */
    QUIZ_LINK_NOT_HERE(112, HttpStatus.NOT_FOUND, "This test link is not valid (any more)"),

    /** A test link opened while its test is not running. */
    QUIZ_LINK_TEST_NOT_OPEN(113, HttpStatus.CONFLICT, "This test is not open right now"),

    /** A name picked on a test link that is not among the people the test is meant for. */
    QUIZ_LINK_NAME_NOT_HERE(114, HttpStatus.NOT_FOUND, "This name cannot take the test"),

    /** A name picked on a test link whose attempt runs on another phone already. */
    QUIZ_LINK_NAME_TAKEN(115, HttpStatus.CONFLICT, "This name is taking the test on another device already"),

    /** A name picked on a test link whose attempt was handed in already. */
    QUIZ_LINK_ALREADY_HANDED_IN(116, HttpStatus.CONFLICT, "This name has handed in the test already"),

    /** A phone's attempt token that belongs to no running attempt of the test. */
    QUIZ_LINK_ATTEMPT_NOT_HERE(117, HttpStatus.NOT_FOUND, "This device holds no attempt at this test"),

    /** A difficulty for a catalog or a question outside the scale of 1 to 10. */
    QUIZ_DIFFICULTY_OUT_OF_RANGE(118, HttpStatus.BAD_REQUEST, "The difficulty runs from 1 to 10, so nothing was saved"),

    /** A batch for the AI to work through that names no question. */
    AI_BATCH_NEEDS_QUESTIONS(119, HttpStatus.BAD_REQUEST, "Choose at least one question, so nothing was started"),

    /** A free answer in training sent without the member saying whether they knew it. */
    QUIZ_TRAINING_NEEDS_OWN_WORD(
            120, HttpStatus.BAD_REQUEST, "Say whether you knew the answer, so nothing was counted"),

    /** A range of difficulty for a test source or a catalog whose lower bound lies above its upper one. */
    QUIZ_DIFFICULTY_RANGE_REVERSED(
            121, HttpStatus.BAD_REQUEST, "The lowest difficulty lies above the highest, so nothing was saved"),

    /** Questions to move or copy into the catalog they are in already. */
    QUIZ_QUESTIONS_SAME_CATALOG(
            122, HttpStatus.BAD_REQUEST, "Choose another catalog than the one the questions are in"),

    /**
     * An answer to take into a question's solution that it cannot take this way: a type without such a list, an
     * enumeration counted in order, a gap that does not exist, or a word that cannot stand in a gap.
     */
    QUIZ_SAMPLE_ANSWER_NOT_TAKEN(
            123,
            HttpStatus.BAD_REQUEST,
            "This question takes no answer into its solution this way, so nothing was added"),

    /** Parts asked of the AI for a question type that cannot be written: a range turned round or beyond the type. */
    AI_GENERATION_SHAPE_UNFIT(
            124, HttpStatus.BAD_REQUEST, "The numbers chosen for a question type do not fit, so nothing was started"),

    /** An attempt to open again that is still being written. */
    QUIZ_ATTEMPT_STILL_OPEN(
            125, HttpStatus.CONFLICT, "This attempt is still being written, so there is nothing to open again"),

    /** A live quiz code or id that leads to no running session, because it never existed or has ended. */
    QUIZ_LIVE_NOT_HERE(126, HttpStatus.NOT_FOUND, "This live quiz does not exist or has ended"),

    /** A name picked to join a live quiz that is no current member of its station. */
    QUIZ_LIVE_NAME_NOT_HERE(127, HttpStatus.NOT_FOUND, "This name cannot join the live quiz"),

    /** A name picked to join a live quiz that another device joined with already. */
    QUIZ_LIVE_NAME_TAKEN(128, HttpStatus.CONFLICT, "This name has joined the live quiz on another device already"),

    /** A participant token that belongs to nobody in the live quiz named. */
    QUIZ_LIVE_PARTICIPANT_NOT_HERE(129, HttpStatus.NOT_FOUND, "This device has not joined this live quiz"),

    /** A live quiz started from questions of which none can be graded on its own. */
    QUIZ_LIVE_NO_QUESTIONS(
            130,
            HttpStatus.BAD_REQUEST,
            "None of the chosen questions can be graded on its own, so nothing was started"),

    /** A live quiz whose time per question lies outside the range it takes. */
    QUIZ_LIVE_SECONDS_OUT_OF_RANGE(
            131, HttpStatus.BAD_REQUEST, "A question runs for 5 to 300 seconds, so nothing was started"),

    /** An answer to a live quiz question that is not open any more, or that this phone answered already. */
    QUIZ_LIVE_ANSWER_NOT_TAKEN(
            132, HttpStatus.CONFLICT, "This question is closed or was answered on this device already"),

    /** A test result asked for while its attempt is not graded, or was opened again. */
    QUIZ_RESULT_NOT_GRADED(133, HttpStatus.CONFLICT, "This attempt is not graded yet, so it has no result to show"),

    /** A test result of a member who is neither the reader nor in their care. */
    QUIZ_RESULT_NOT_YOURS(134, HttpStatus.FORBIDDEN, "This result belongs to nobody you look after"),

    /** A member named for a test who is no current member of the test's station. */
    QUIZ_MEMBER_NOT_HERE(135, HttpStatus.NOT_FOUND, Sentences.MEMBER_NOT_HERE),

    /** A test grant that waives the practical part, asked by somebody who may not waive it. */
    QUIZ_EXEMPTION_NEEDS_TEST_MANAGER(
            136,
            HttpStatus.FORBIDDEN,
            "Only those who manage tests can waive the practical part, so nothing was granted"),

    /** A run entry to count into an attempt whose person the practical part is waived for. */
    QUIZ_PRACTICAL_WAIVED(
            137, HttpStatus.CONFLICT, "The practical part is waived for this person, so no run entry counts"),

    /** A closing time for the make-up writers that would end a grant some of them hold sooner. */
    QUIZ_MAKE_UP_SHORTENS(
            138,
            HttpStatus.BAD_REQUEST,
            "Some make-up writers are let in for longer already, so the closing time was not changed"),

    /** A closing time for the make-up writers that has passed already. */
    QUIZ_MAKE_UP_IN_THE_PAST(139, HttpStatus.BAD_REQUEST, "The closing time has passed already, so nobody was let in"),

    /** Make-up writers asked for on a test that is not running. */
    QUIZ_MAKE_UP_TEST_NOT_ACTIVE(
            140, HttpStatus.CONFLICT, "Only a running test takes make-up writers, so nobody was let in"),

    /** A test written or read for a member who is neither the reader nor in their care. */
    QUIZ_NOT_IN_YOUR_CARE(141, HttpStatus.FORBIDDEN, "That member is not in your care"),

    /**
     * A source of a question that names neither one document of the station nor one of a partner, has no title or
     * passage, or comes in greater number or length than a question keeps.
     */
    QUIZ_SOURCE_NOT_FITTING(
            142,
            HttpStatus.BAD_REQUEST,
            "A source names one wiki document with its title and a passage of at most 600 characters, and a question"
                    + " keeps at most 10"),

    /** A source naming a wiki document that is not the station's own. */
    QUIZ_SOURCE_DOCUMENT_NOT_HERE(143, HttpStatus.NOT_FOUND, "A wiki document a source names is not here");

    private final Definition definition;

    QuizRefusal(int number, HttpStatus status, String message) {
        this.definition = new Definition(Area.QUIZZES, number, status, message);
    }

    @Override
    public Definition definition() {
        return definition;
    }
}
