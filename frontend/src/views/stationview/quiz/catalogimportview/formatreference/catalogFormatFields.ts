/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {QuizQuestionType} from '@/api/generated/schema'

/**
 * One entry of the format reference. The wizard and the help centre render the same list, so what
 * a field means is written down once.
 *
 * @property key the field or column as it appears in a file
 * @property i18n the key under `quiz.format.fields` holding the sentence explaining it
 * @property required whether a file without it is refused
 */
export interface FormatField {
    key: string
    i18n: string
    required: boolean
}

/** The columns a sheet may carry. Everything but the question text is optional. */
export const CSV_COLUMNS: FormatField[] = [
    {key: 'Frage', i18n: 'question', required: true},
    {key: 'Antwort', i18n: 'answer', required: false},
    {key: 'Falsch', i18n: 'distractors', required: false},
    {key: 'Kategorie', i18n: 'category', required: false},
    {key: 'Typ', i18n: 'type', required: false},
    {key: 'Punkte', i18n: 'points', required: false},
    {key: 'Hinweis', i18n: 'description', required: false},
    {key: 'Bild', i18n: 'image', required: false},
    {key: 'ProAntwort', i18n: 'pointsPerCorrect', required: false},
    {key: 'Anzahl', i18n: 'requiredCount', required: false},
    {key: 'Geordnet', i18n: 'orderedRequired', required: false},
]

/** The catalog block of a catalog file. */
export const JSON_CATALOG_FIELDS: FormatField[] = [
    {key: 'name', i18n: 'catalogName', required: true},
    {key: 'description', i18n: 'catalogDescription', required: false},
    {key: 'trainingEnabled', i18n: 'trainingEnabled', required: false},
    {key: 'aiDifficulty', i18n: 'aiDifficulty', required: false},
    {key: 'metadata.language', i18n: 'language', required: false},
    {key: 'metadata.source', i18n: 'source', required: false},
    {key: 'metadata.author', i18n: 'author', required: false},
    {key: 'metadata.license', i18n: 'license', required: false},
]

/** One entry of the categories list. */
export const JSON_CATEGORY_FIELDS: FormatField[] = [
    {key: 'key', i18n: 'categoryKey', required: true},
    {key: 'name', i18n: 'categoryName', required: true},
    {key: 'description', i18n: 'categoryDescription', required: false},
    {key: 'position', i18n: 'categoryPosition', required: false},
]

/** One entry of the questions list. */
export const JSON_QUESTION_FIELDS: FormatField[] = [
    {key: 'title', i18n: 'title', required: true},
    {key: 'quizQuestionType', i18n: 'questionType', required: true},
    {key: 'config', i18n: 'config', required: true},
    {key: 'categoryKey', i18n: 'questionCategoryKey', required: false},
    {key: 'description', i18n: 'description', required: false},
    {key: 'imageUrl', i18n: 'image', required: false},
    {key: 'image', i18n: 'archiveImage', required: false},
    {key: 'pictures', i18n: 'pictures', required: false},
    {key: 'points', i18n: 'points', required: false},
    {key: 'autoPoints', i18n: 'autoPoints', required: false},
    {key: 'position', i18n: 'position', required: false},
    {key: 'difficulty', i18n: 'questionDifficulty', required: false},
]

/**
 * What each question type expects, as the answers look in a sheet and as the config looks in a
 * catalog file. Every type Ember has appears here, and a test keeps the list complete.
 *
 * @property csvAnswer the answer cell in a sheet, null for a type only a catalog file can carry
 */
export interface QuestionTypeFormat {
    type: QuizQuestionType
    spellings: string
    csvAnswer: string | null
    config: string
}

export const QUESTION_TYPE_FORMATS: QuestionTypeFormat[] = [
    {
        type: QuizQuestionType.MULTIPLE_CHOICE,
        spellings: 'MC, Multiple Choice, multiple_choice',
        csvAnswer: 'Brandklasse F',
        config: '{"options": [{"text": "Brandklasse F", "correct": true}], "pointsPerCorrect": 2}',
    },
    {
        type: QuizQuestionType.TRUE_FALSE,
        spellings: 'TF, wahr-falsch, true_false',
        csvAnswer: 'ja / nein',
        config: '{"correctAnswer": false}',
    },
    {
        type: QuizQuestionType.FREE_ANSWER,
        spellings: 'Freitext, FREE, free_answer',
        csvAnswer: 'Unfallverhütungsvorschrift',
        config: '{"answers": ["Unfallverhütungsvorschrift"], "lines": 3}',
    },
    {
        type: QuizQuestionType.FILL_IN_THE_BLANK,
        spellings: 'Lückentext, fill_blank',
        csvAnswer: '15 Meter',
        config: '{"text": "Ein C-Schlauch ist [15 Meter] lang.", "distractors": ["20 Meter"]}',
    },
    {
        type: QuizQuestionType.CONNECT,
        spellings: 'Zuordnung, connect',
        csvAnswer: 'LF=Löschgruppenfahrzeug;DLK=Drehleiter mit Korb',
        config: '{"pairs": [{"left": "LF", "right": "Löschgruppenfahrzeug"}]}',
    },
    {
        type: QuizQuestionType.ORDERING,
        spellings: 'Reihenfolge, ordering',
        csvAnswer: 'Absichern;Notruf;Erste Hilfe',
        config: '{"items": ["Absichern", "Notruf", "Erste Hilfe"]}',
    },
    {
        type: QuizQuestionType.ENUMERATION,
        spellings: 'Aufzählung, enumeration',
        csvAnswer: 'Sauerstoff;Wärme;brennbarer Stoff',
        config: '{"answers": ["Sauerstoff", "Wärme"], "requiredCount": 3, "orderedRequired": false}',
    },
    {
        type: QuizQuestionType.IMAGE_TEXT,
        spellings: 'IMAGE_TEXT',
        csvAnswer: 'Verteiler',
        config: '{"imageUrl": "https://…/verteiler.png", "answer": "Verteiler"}',
    },
    {
        type: QuizQuestionType.IMAGE_LABEL,
        spellings: 'IMAGE_LABEL',
        csvAnswer: null,
        config: '{"mode": "MARKERS", "places": [{"id": "p1", "x": 0.15, "y": 0.5, "termId": "t1"}], "terms": [{"id": "t1", "text": "Eingang"}, {"id": "t2", "text": "Saugkorb"}]}',
    },
    {
        type: QuizQuestionType.IMAGE_MATCH,
        spellings: 'IMAGE_MATCH',
        csvAnswer: null,
        config: '{"items": [{"id": "i1", "pictureKey": "…", "termId": "t1"}], "terms": [{"id": "t1", "text": "Hydrant"}, {"id": "t2", "text": "Verbotszeichen"}]}',
    },
]
