/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {
    CatalogProgress,
    CategoryStatistics,
    FrozenQuestionDetail,
    QuizCatalog,
    QuizQuestion,
    QuizResultDetail,
    QuizSectionDetail,
    QuizTest,
    QuizTestAnswer,
    QuizTestAttempt,
    TrainingVerdict,
} from '@/api/generated/schema'
import type {TrainingFilter} from '@/api/quiz'
import type {MemberLike} from '@/components/input/select/memberOption'
import {QuizQuestionSource, TrainingOutcome} from '@/api/generated/schema'

const STATION_ID = '00000000-0000-0000-0000-000000000000'
const CREATED_AT = '2026-03-02T18:00:00Z'

function test(id: number, title: string, description: string, status: QuizTest['status']): QuizTest {
    return {
        id,
        title,
        description,
        status,
        stationId: STATION_ID,
        createdAt: CREATED_AT,
        updatedAt: CREATED_AT,
        createdBy: 1,
        startAt: null,
        endAt: null,
        forced: false,
        restricted: false,
        restrictionMode: 'AND',
        shuffle: true,
        timeLimit: 30,
    }
}

function question(id: number, title: string, quizQuestionType: QuizQuestion['quizQuestionType'], points: number,
                  config: QuizQuestion['config']): QuizQuestion {
    return {
        id,
        title,
        quizQuestionType,
        points,
        config,
        description: '',
        explanation: '',
        catalogId: 1,
        categoryId: null,
        position: id,
        autoPoints: true,
        imageUrl: null,
        createdAt: CREATED_AT,
        updatedAt: CREATED_AT,
        source: QuizQuestionSource.HUMAN, difficulty: null,
    }
}

/** A question as the catalog list shows it: written by an AI and not checked yet, its answers open. */
export const sampleListQuestion: QuizQuestion = {
    ...question(4, 'Was kann man mit Sand löschen?', 'MULTIPLE_CHOICE', 1, {
        options: [{text: 'Metallbrände', correct: true}, {text: 'Brennende Gase', correct: false}],
        pointsPerCorrect: 1,
    }),
    source: QuizQuestionSource.AI_GENERATED,
}

/** An active test, a draft and a closed one that the reader already sat. */
export const sampleTests: QuizTest[] = [
    test(1, 'Brandschutz-Prüfung', 'Prüfung zum Thema Brandschutz', 'ACTIVE'),
    test(2, 'Erste-Hilfe-Test', 'Entwurf für den nächsten Übungsabend', 'DRAFT'),
    test(3, 'Knoten-Quiz', 'Abgeschlossener Test', 'CLOSED'),
]

/** The closed test is the one the reader has already handed in. */
export function sampleSubmitted(entry: QuizTest): boolean {
    return entry.status === 'CLOSED'
}

/** The test whose detail page the article walks through, still a draft so its questions can be swapped. */
export const sampleDraftTest: QuizTest = sampleTests[1]!

export const sampleCatalogs: QuizCatalog[] = [{
    id: 1,
    name: 'Brandschutz-Katalog',
    description: 'Grundlagen des vorbeugenden Brandschutzes',
    stationId: STATION_ID,
    metadata: {author: null, language: 'de', license: null, source: null},
    aiDifficulty: {min: 3, max: 5},
    publicRender: false,
    trainingEnabled: true,
    createdAt: CREATED_AT,
    updatedAt: CREATED_AT,
}]

/** The catalog name a section source shows. */
export function sampleCatalogName(catalogId: number): string {
    return sampleCatalogs.find(catalog => catalog.id === catalogId)?.name ?? `#${catalogId}`
}

export const sampleSections: QuizSectionDetail[] = [{
    id: 1,
    testId: 2,
    position: 0,
    title: 'Grundwissen',
    description: 'Fragen zu den Grundlagen',
    sources: [{id: 1, sectionId: 1, catalogId: 1, categoryIds: [], questionCount: 5, minDifficulty: null, maxDifficulty: null}],
}]

/** One section as the test builder holds it while it is being written. */
export const sampleSectionDrafts = [{
    key: 'section-1',
    title: 'Grundwissen Brandschutz',
    description: 'Fragen zu den Grundlagen',
    sources: [{key: 'source-1', catalogId: 1, categoryIds: [], questionCount: 10, minDifficulty: null, maxDifficulty: null}],
}]

const freeAnswerQuestion = question(3, 'Womit löscht man einen Holzbrand?', 'FREE_ANSWER', 2,
    {answers: ['Wasser', 'Schaum'], lines: 2, pointsPerCorrect: 1})

export const sampleFrozenQuestions: FrozenQuestionDetail[] = [
    {position: 0, sectionId: 1, question: question(1, 'Was ist die Hauptaufgabe der Feuerwehr?', 'MULTIPLE_CHOICE', 2, {options: null, pointsPerCorrect: 1})},
    {position: 1, sectionId: 1, question: question(2, 'Die Feuerwehr ist nur für Brände zuständig.', 'TRUE_FALSE', 1, {correctAnswer: false})},
    {position: 2, sectionId: 1, question: freeAnswerQuestion},
]

export const sampleMembers: MemberLike[] = [
    {id: 1, name: 'Max Mustermann'},
    {id: 2, name: 'Lisa Beispiel'},
]

export const sampleAttempts: QuizTestAttempt[] = [
    {
        id: 1, testId: 1, memberId: 2, status: 'SUBMITTED',
        startedAt: '2026-03-05T18:00:00Z', submittedAt: '2026-03-05T18:24:00Z',
        gradedAt: null, gradedBy: null, totalPoints: 0, maxPoints: 10, onPaper: false, backgroundCount: 0, linkBound: false,
    },
    {
        id: 2, testId: 1, memberId: 1, status: 'GRADED',
        startedAt: '2026-03-05T18:02:00Z', submittedAt: '2026-03-05T18:21:00Z',
        gradedAt: '2026-03-06T09:00:00Z', gradedBy: 1, totalPoints: 8, maxPoints: 10, onPaper: true, backgroundCount: 0, linkBound: false,
    },
]

/** The catalog categories of a test's evaluation, the weakest first. */
export const sampleEvaluationCategories: CategoryStatistics[] = [
    {categoryId: 2, name: 'Fahrzeugkunde', questions: 4, gradedAnswers: 24, shareRight: 0.42, outcomes: {right: 8, partly: 4, wrong: 12}},
    {categoryId: 1, name: 'Brandlehre', questions: 6, gradedAnswers: 36, shareRight: 0.78, outcomes: {right: 26, partly: 4, wrong: 6}},
    {categoryId: null, name: null, questions: 2, gradedAnswers: 12, shareRight: 0.95, outcomes: {right: 11, partly: 1, wrong: 0}},
]

/** A graded result as its member sees it, with one question changed since the hand-in. */
export const sampleQuizResult: QuizResultDetail = {
    attempt: sampleAttempts[1]!,
    testTitle: 'Grundlehrgang Brandschutz',
    result: {
        theory: 8, theoryMax: 10, theoryGraded: true, practical: null, practicalMax: null, total: null, max: null,
        practicalOpen: false, passed: true, offeredEntry: null, practicalExempt: false,
    },
    places: [],
    answers: [],
    questions: [],
    orders: [],
    changedQuestionIds: [3],
}

/** A free answer waiting for a grader, with the catalog's sample answers beside it. */
export const sampleReviewQuestion: QuizQuestion = freeAnswerQuestion

export const sampleReviewAnswer: QuizTestAnswer = {
    aiPoints: null,
    aiReason: null,
    aiBeyondSamples: false,
    aiProposedAt: null,
    aiParts: null,
    id: 1,
    attemptId: 1,
    questionId: 3,
    sectionId: 1,
    position: 2,
    answer: JSON.stringify({text: 'Wasser'}),
    graded: false,
    points: null,
}

/** The fire safety catalog and a first aid one, both open for training. */
export const sampleTrainingCatalogs: QuizCatalog[] = [
    sampleCatalogs[0]!,
    {...sampleCatalogs[0]!, id: 2, name: 'Erste Hilfe', description: 'Helfen, bis der Rettungsdienst da ist'},
]

/** How far the reader has got in each training catalog, with the categories the fire safety catalog offers. */
export const sampleTrainingProgress: CatalogProgress[] = [
    {
        catalogId: 1, unseen: 6, boxes: [4, 5, 3, 2, 4], due: 7, levels: [2, 3, 4, 5, 6, 8],
        categories: [{id: 1, name: 'Löschmittel', questions: 9}, {id: 2, name: 'Brandklassen', questions: 7}],
    },
    {catalogId: 2, unseen: 12, boxes: [2, 1, 0, 0, 0], due: 13, levels: [], categories: []},
]

/** One category and the levels 3 to 6 picked, questions without a difficulty still taken along. */
export const sampleTrainingFilter: TrainingFilter = {categoryIds: [1], minDifficulty: 3, maxDifficulty: 6, ratedOnly: false}

/** A choice question with an explanation, as training shows it before and after the answer. */
export const sampleTrainingQuestion: QuizQuestion = {
    ...question(5, 'Welche Löschmittel eignen sich für einen Holzbrand?', 'MULTIPLE_CHOICE', 2, {
        options: [
            {text: 'Wasser', correct: true},
            {text: 'Schaum', correct: true},
            {text: 'Kohlendioxid', correct: false},
        ],
        pointsPerCorrect: 1,
    }),
    explanation: 'Holz brennt mit Glut. Wasser kühlt die Glut, Schaum deckt sie ab. Kohlendioxid verdrängt den Sauerstoff nur kurz, danach flammt die Glut wieder auf.',
}

/** The answer was partly right, so the question stays in its box. */
export const sampleTrainingVerdict: TrainingVerdict = {outcome: TrainingOutcome.PARTLY, share: 0.5, boxBefore: 2, boxAfter: 2, waitDays: 3}

/** How a whole training session went: answers right, partly right and wrong. */
export const sampleTrainingVerdicts: TrainingVerdict[] = [
    {outcome: TrainingOutcome.RIGHT, share: 1, boxBefore: 1, boxAfter: 2, waitDays: 3},
    {outcome: TrainingOutcome.RIGHT, share: 1, boxBefore: 3, boxAfter: 4, waitDays: 14},
    {outcome: TrainingOutcome.RIGHT, share: 1, boxBefore: 2, boxAfter: 3, waitDays: 7},
    {outcome: TrainingOutcome.PARTLY, share: 0.5, boxBefore: 2, boxAfter: 2, waitDays: 3},
    {outcome: TrainingOutcome.WRONG, share: 0, boxBefore: 4, boxAfter: 1, waitDays: 0},
]

/** The free answer question with an explanation, shown after the reveal in training and above the answer in a review. */
export const sampleExplainedFreeQuestion: QuizQuestion = {
    ...freeAnswerQuestion,
    explanation: 'Holz bildet Glut. Wasser kühlt sie unter die Zündtemperatur, Schaum deckt sie zusätzlich ab.',
}

/** A free answer the AI looked at: it proposes full points and found the answer right, though it is no sample answer. */
export const sampleAiProposedAnswer: QuizTestAnswer = {
    ...sampleReviewAnswer,
    id: 2,
    answer: JSON.stringify({text: 'Mit Sprühstrahl'}),
    aiPoints: 2,
    aiReason: 'Ein Sprühstrahl ist Wasser und kühlt die Glut gut ab.',
    aiBeyondSamples: true,
    aiProposedAt: '2026-03-06T08:30:00Z',
    aiParts: null,
}

/** A section whose source draws only questions of the levels 3 to 6. */
export const sampleRangedSectionDrafts = [{
    key: 'section-1',
    title: 'Grundwissen Brandschutz',
    description: 'Fragen zu den Grundlagen',
    sources: [{key: 'source-1', catalogId: 1, categoryIds: [], questionCount: 10, minDifficulty: 3, maxDifficulty: 6}],
}]
