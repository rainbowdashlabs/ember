/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import {createCrudResource, createScopedCrudResource} from './crud'
import {uploadFile} from './upload'
import {downloadAuthed} from '@/util/downloadAuthed'
import {documentFrom, type DocumentFile} from '@/util/documentFile'
import {prepareImageUpload} from '@/util/imageUpload'
import {QuizQuestionType} from './generated/schema'
import type {
    QuestionSources,
    GradePollResponse,
    GradeRequest,
    JobIdResponse,
    MoveResult,
    QuizCopyResponse,
    QuizQuestionTransferRequest,
    QuestionStatistics,
    TestStatistics,
    MakeUpCandidate,
    MakeUpResult,
    QuizMakeUpRequest,
    QuizResultDetail,
    QuizResultSummary,
    QuizTestLink,
    CatalogListResponse,
    CatalogSharing,
    CatalogSharingRequest,
    CatalogTransfer,
    components,
    CsvDraft,
    CsvDraftRequest,
    CsvMappings,
    EnteredSheet,
    FrozenQuestionDetail,
    MyQuizAttempt,
    PaperEntry,
    PaperSheetSummary,
    PracticalNote,
    PracticalRequest,
    PracticalTemplate,
    PracticalSettings,
    AttemptResult,
    CombinedResult,
    RunAttempt,
    PrintSheetsRequest,
    QuestionConfigByType,
    QuizAccessRequest,
    QuizAnswerRequest,
    QuizAttemptDetail,
    QuizAvailableTest,
    QuizCatalog,
    QuizCatalogDetail,
    QuizCatalogRequest,
    QuizCategory,
    QuizCategoryRequest,
    QuizGradeRequest,
    QuizQuestion,
    QuizQuestionPicture,
    QuizQuestionRead,
    QuizQuestionReport,
    QuizQuestionRequest,
    QuizReportRequest,
    QuizSectionRequest,
    QuizSuccessResponse,
    QuizTest,
    QuizTestAttempt,
    QuizTestDetail,
    QuizTestRequest,
    QuizTestRestrictions,
    QuizTestRestrictionsRequest,
    QuizTestSection,
    QuizTestSummary,
    QuizVerifyRequest,
    QuizVerifyResponse,
    Request as PaperEntryRequest,
    RemoteCatalogDetail,
    ReplaceQuestionRequest,
    StagedCatalog,
    CatalogProgress,
    TrainingAnswerRequest,
    TrainingVerdict,
} from './generated/schema'

/** Whether a value names a kind of question, as a picker or a file may hand over any text. */
export function isQuizQuestionType(value: unknown): value is QuizQuestionType {
    return typeof value === 'string' && Object.hasOwn(QuizQuestionType, value)
}

export type QuizTestStatusName = components['schemas']['TestStatus']

export const QuizTestStatus = {
    DRAFT: 'DRAFT',
    ACTIVE: 'ACTIVE',
    CLOSED: 'CLOSED',
} as const satisfies Record<QuizTestStatusName, QuizTestStatusName>

export type QuizAttemptStatusName = components['schemas']['AttemptStatus']

export const QuizAttemptStatus = {
    IN_PROGRESS: 'IN_PROGRESS',
    SUBMITTED: 'SUBMITTED',
    GRADED: 'GRADED',
} as const satisfies Record<QuizAttemptStatusName, QuizAttemptStatusName>

/**
 * A question of one kind, with the settings that kind has. The settings travel beside the kind
 * rather than naming it themselves, so {@link isQuizQuestionOf} is what distinguishes them.
 */
export type QuizQuestionOf<T extends QuizQuestionType> = Omit<QuizQuestion, 'quizQuestionType' | 'config'> & {
    quizQuestionType: T
    config: QuestionConfigByType[T]
}

/**
 * Whether a question is of the given kind, which is what lets a screen drawing one kind read its
 * settings as that kind's.
 */
export function isQuizQuestionOf<T extends QuizQuestionType>(
    question: QuizQuestion,
    type: T,
): question is QuizQuestionOf<T> {
    return question.quizQuestionType === type
}

/**
 * Whether a question came with its answers. Somebody who may not see the catalog gets the question
 * as it is put to them, without them.
 */
export function isFullQuestion(question: QuizQuestionRead): question is QuizQuestion {
    return 'autoPoints' in question
}

/** Whether the member has an attempt at a test; one who never started has none. */
export function hasAttempt(attempt: MyQuizAttempt): attempt is QuizAttemptDetail {
    return 'attempt' in attempt
}

/**
 * Reads a catalog served by a federation partner. The partner is addressed by its station UUID
 * because a catalog id is only unique within the station that owns it.
 */
export async function getFederatedCatalog(stationUid: string, catalogId: number): Promise<RemoteCatalogDetail> {
    const res = await client.get<RemoteCatalogDetail>(`/federated/${stationUid}/quiz/catalogs/${catalogId}`)
    return res.data
}

const catalogs = createCrudResource<
    QuizCatalog,
    QuizCatalogRequest,
    QuizCatalogRequest,
    QuizCatalogDetail
>('/quiz/catalogs')

const categories = createCrudResource<
    QuizCategory,
    QuizCategoryRequest,
    QuizCategoryRequest,
    QuizCategory,
    QuizCategory,
    QuizSuccessResponse
>('/quiz/categories')

const catalogQuestions = createScopedCrudResource<
    QuizQuestion,
    QuizQuestionRequest
>((catalogId: number) => `/quiz/catalogs/${catalogId}/questions`)

const questions = createCrudResource<
    QuizQuestion,
    QuizQuestionRequest,
    QuizQuestionRequest,
    QuizQuestionRead,
    QuizQuestion,
    QuizQuestion
>('/quiz/questions')

const tests = createCrudResource<
    QuizTestSummary,
    QuizTestRequest,
    QuizTestRequest,
    QuizTestDetail,
    QuizTest
>('/quiz/tests')

export async function listCatalogs(): Promise<CatalogListResponse> {
    const res = await client.get<CatalogListResponse>('/quiz/catalogs')
    return res.data
}

/** Which of the station's catalogs its federation partners may see, and who each one goes to. */
export async function getCatalogSharing(): Promise<CatalogSharing> {
    const res = await client.get<CatalogSharing>('/quiz/catalogs/sharing')
    return res.data
}

/** Shares a catalog with every partner, with chosen federation groups and partners, or stops sharing it. */
export async function setCatalogSharing(catalogId: number, request: CatalogSharingRequest): Promise<void> {
    await client.put(`/quiz/catalogs/${catalogId}/sharing`, request)
}

export const getCatalog = catalogs.get
export const createCatalog = catalogs.create
export const updateCatalog = catalogs.update
export const deleteCatalog = catalogs.remove

export const listCategories = categories.list
export const createCategory = categories.create
export const updateCategory = categories.update
export const deleteCategory = categories.remove

export const listQuestions = catalogQuestions.list
export const createQuestion = catalogQuestions.create
export const getQuestion = questions.get
export const updateQuestion = questions.update

/**
 * The wiki passages a question rests on that the caller may open, in their order, and how many others it rests on;
 * none for a question written without the AI agent.
 */
export async function getQuestionSources(questionId: number): Promise<QuestionSources> {
    const res = await client.get<QuestionSources>(`/quiz/questions/${questionId}/sources`)
    return res.data
}

/**
 * Saves why the answer of a question is right and leaves the rest of the question as it is. An explanation an AI
 * wrote makes the question an unchecked AI question, which a person checks again.
 */
export async function saveExplanation(questionId: number, explanation: string, writtenByAi = false): Promise<QuizQuestion> {
    const res = await client.put<QuizQuestion>(`/quiz/questions/${questionId}/explanation`, {explanation, writtenByAi: writtenByAi || null})
    return res.data
}
export const deleteQuestion = questions.remove

/** Marks the unchecked AI questions among the given ones of a catalog as checked and returns how many were marked. */
export async function verifyQuestions(catalogId: number, questionIds: number[]): Promise<number> {
    const res = await client.post<QuizVerifyResponse>(`/quiz/catalogs/${catalogId}/questions/verify`,
        {questionIds} satisfies QuizVerifyRequest)
    return res.data.verified
}

export const listTests = tests.list
export const getTest = tests.get
export const createTest = tests.create
export const updateTest = tests.update
export const deleteTest = tests.remove

/** The query that names a member in the reader's care a test is written for; none for the reader. */
function forMember(memberId?: number | null): {params?: {memberId: number}} {
    return memberId ? {params: {memberId}} : {}
}

/** The tests open to the reader, or to a member in their care. */
export async function listAvailableTests(memberId?: number | null): Promise<QuizAvailableTest[]> {
    const res = await client.get<QuizAvailableTest[]>('/quiz/tests/available', forMember(memberId))
    return res.data
}

export async function activateTest(id: number): Promise<QuizTest> {
    const res = await client.post<QuizTest>(`/quiz/tests/${id}/activate`)
    return res.data
}

export async function closeTest(id: number): Promise<QuizTest> {
    const res = await client.post<QuizTest>(`/quiz/tests/${id}/close`)
    return res.data
}

export async function generateFrozenQuestions(testId: number): Promise<FrozenQuestionDetail[]> {
    const res = await client.post<FrozenQuestionDetail[]>(`/quiz/tests/${testId}/generate-questions`)
    return res.data
}

export async function listFrozenQuestions(testId: number): Promise<FrozenQuestionDetail[]> {
    const res = await client.get<FrozenQuestionDetail[]>(`/quiz/tests/${testId}/frozen-questions`)
    return res.data
}

export async function replaceFrozenQuestion(testId: number, position: number, questionId: number): Promise<FrozenQuestionDetail[]> {
    const request: ReplaceQuestionRequest = {questionId}
    const res = await client.put<FrozenQuestionDetail[]>(`/quiz/tests/${testId}/frozen-questions/${position}`, request)
    return res.data
}

export async function randomReplaceFrozenQuestion(testId: number, position: number): Promise<FrozenQuestionDetail[]> {
    const res = await client.post<FrozenQuestionDetail[]>(`/quiz/tests/${testId}/frozen-questions/${position}/random`)
    return res.data
}

export async function listAvailableReplacements(testId: number): Promise<QuizQuestion[]> {
    const res = await client.get<QuizQuestion[]>(`/quiz/tests/${testId}/available-questions`)
    return res.data
}

export async function replaceSections(testId: number, sections: QuizSectionRequest[]): Promise<QuizTestSection[]> {
    const res = await client.put<QuizTestSection[]>(`/quiz/tests/${testId}/sections`, sections)
    return res.data
}

/** Starts the reader's attempt at a test, or that of a member in their care. */
export async function startAttempt(testId: number, memberId?: number | null): Promise<QuizAttemptDetail> {
    const res = await client.post<QuizAttemptDetail>(`/quiz/tests/${testId}/start`, undefined, forMember(memberId))
    return res.data
}

/** The attempt at a test of the reader or of a member in their care, or nothing where none was started. */
export async function getMyAttempt(testId: number, memberId?: number | null): Promise<MyQuizAttempt> {
    const res = await client.get<MyQuizAttempt>(`/quiz/tests/${testId}/my-attempt`, forMember(memberId))
    return res.data
}

export async function saveAnswer(attemptId: number, questionId: number, answer: string): Promise<void> {
    const request: QuizAnswerRequest = {questionId, answer}
    await client.post(`/quiz/attempts/${attemptId}/answer`, request)
}

export async function submitAttempt(attemptId: number): Promise<QuizTestAttempt> {
    const res = await client.post<QuizTestAttempt>(`/quiz/attempts/${attemptId}/submit`)
    return res.data
}

export async function listAttempts(testId: number): Promise<QuizTestAttempt[]> {
    const res = await client.get<QuizTestAttempt[]>(`/quiz/tests/${testId}/attempts`)
    return res.data
}

export async function getAttemptDetail(attemptId: number): Promise<QuizAttemptDetail> {
    const res = await client.get<QuizAttemptDetail>(`/quiz/attempts/${attemptId}`)
    return res.data
}

export async function gradeAnswer(answerId: number, points: number): Promise<void> {
    const request: QuizGradeRequest = {points}
    await client.post(`/quiz/answers/${answerId}/grade`, request)
}

export async function gradeAttempt(attemptId: number): Promise<QuizTestAttempt> {
    const res = await client.post<QuizTestAttempt>(`/quiz/attempts/${attemptId}/grade`)
    return res.data
}

export async function getRestrictions(testId: number): Promise<QuizTestRestrictions> {
    const res = await client.get<QuizTestRestrictions>(`/quiz/tests/${testId}/restrictions`)
    return res.data
}

/**
 * Replaces whom a test is put to. Every list sent replaces the stored one, so a list the screen does
 * not edit has to be sent back as it was read.
 *
 * @returns the restrictions as stored
 */
export async function setRestrictions(testId: number, data: QuizTestRestrictionsRequest): Promise<QuizTestRestrictions> {
    const res = await client.put<QuizTestRestrictions>(`/quiz/tests/${testId}/restrictions`, data)
    return res.data
}

/** Lets a member into a test, until a time or for good, and waives its practical part for them where asked. */
export async function grantAccess(testId: number, memberId: number, closesAt?: string | null, withoutPractical = false): Promise<void> {
    const request: QuizAccessRequest = {memberId, closesAt, withoutPractical}
    await client.post(`/quiz/tests/${testId}/access`, request)
}

/** The members who could have written a test and have not, with the grant they hold already. */
export async function listMakeUpCandidates(testId: number): Promise<MakeUpCandidate[]> {
    const res = await client.get<MakeUpCandidate[]>(`/quiz/tests/${testId}/access/make-up`)
    return res.data
}

/** Lets every make-up writer of a test in until a time, or moves the end of their grants there. */
export async function admitMakeUp(testId: number, closesAt: string | null, withoutPractical: boolean): Promise<MakeUpResult> {
    const request: QuizMakeUpRequest = {closesAt, withoutPractical}
    const res = await client.post<MakeUpResult>(`/quiz/tests/${testId}/access/make-up`, request)
    return res.data
}

/** Waives a test's practical part for a member, or asks it of them again. */
export async function setPracticalExemption(testId: number, memberId: number, exempt: boolean): Promise<void> {
    const path = `/quiz/tests/${testId}/practical-exemptions/${memberId}`
    if (exempt) await client.put(path)
    else await client.delete(path)
}

/** The link a test is taken by without a login; its address is null while the test has none. */
export async function getTestLink(testId: number): Promise<QuizTestLink> {
    const res = await client.get<QuizTestLink>(`/quiz/tests/${testId}/link`)
    return res.data
}

/** Gives a test a new link; the old one takes no new names, attempts already running go on. */
export async function renewTestLink(testId: number): Promise<QuizTestLink> {
    const res = await client.post<QuizTestLink>(`/quiz/tests/${testId}/link`)
    return res.data
}

/** Switches a test's link off. */
export async function removeTestLink(testId: number): Promise<void> {
    await client.delete(`/quiz/tests/${testId}/link`)
}

/** The QR code of a test's link; the version makes a renewed link load anew. */
export function testLinkQrUrl(testId: number, version: number): string {
    return `/quiz/tests/${testId}/link/qr?v=${version}`
}

/** Opens a handed in attempt again, with a fresh clock and its grades dropped, so its member can change the answers. */
export async function reopenAttempt(attemptId: number): Promise<QuizTestAttempt> {
    const res = await client.post<QuizTestAttempt>(`/quiz/attempts/${attemptId}/reopen`)
    return res.data
}

/** Removes an attempt with its answers, so its member starts the test from the beginning. */
export async function deleteAttempt(attemptId: number): Promise<void> {
    await client.delete(`/quiz/attempts/${attemptId}`)
}

/** Frees a person's attempt from the device it runs on, so they can pick their name on another one. */
export async function releaseLinkAttempt(testId: number, memberId: number): Promise<void> {
    await client.delete(`/quiz/tests/${testId}/link/attempts/${memberId}`)
}

/** Counts that the page of the reader's running attempt went to the background. */
export async function countAttemptBackground(attemptId: number): Promise<void> {
    await client.post(`/quiz/attempts/${attemptId}/background`)
}

export async function revokeAccess(testId: number, memberId: number): Promise<void> {
    await client.delete(`/quiz/tests/${testId}/access/${memberId}`)
}

export async function listTrainingCatalogs(): Promise<QuizCatalog[]> {
    const res = await client.get<QuizCatalog[]>('/quiz/training/catalogs')
    return res.data
}

/** The questions of a training catalog in the order the way of training asks for, the due ones by default. */
export async function getTrainingQuestions(
    catalogId: number,
    mode: TrainingMode = 'DUE',
    filter: TrainingFilter = NO_TRAINING_FILTER,
): Promise<QuizQuestion[]> {
    const params = {
        mode,
        categoryIds: filter.categoryIds.length > 0 ? filter.categoryIds.join(',') : undefined,
        minDifficulty: filter.minDifficulty ?? undefined,
        maxDifficulty: filter.maxDifficulty ?? undefined,
        ratedOnly: filter.ratedOnly || undefined,
    }
    const res = await client.get<QuizQuestion[]>(`/quiz/training/catalogs/${catalogId}/questions`, {params})
    return res.data
}

/**
 * Which questions a training session takes: those of the chosen categories, all when none is chosen, and those whose
 * level lies in the range; questions not rated are left out only on request.
 */
export interface TrainingFilter {
    categoryIds: number[]
    minDifficulty: number | null
    maxDifficulty: number | null
    ratedOnly: boolean
}

/** A filter that keeps every question. */
export const NO_TRAINING_FILTER: Readonly<TrainingFilter> = Object.freeze({categoryIds: [], minDifficulty: null, maxDifficulty: null, ratedOnly: false})

/** The ways to train a catalog: the due questions, only the weak ones, or all of them. */
export type TrainingMode = 'DUE' | 'WEAK' | 'ALL'

/** Grades an answer given in training and moves the question through the reader's boxes. */
export async function answerInTraining(questionId: number, data: TrainingAnswerRequest): Promise<TrainingVerdict> {
    const res = await client.post<TrainingVerdict>(`/quiz/training/questions/${questionId}/answer`, data)
    return res.data
}

/** How far the reader has got in each training catalog. */
export async function getTrainingProgress(): Promise<CatalogProgress[]> {
    const res = await client.get<CatalogProgress[]>('/quiz/training/progress')
    return res.data
}

export function questionImageUrl(questionId: number, size?: number): string {
    const base = `/quiz/questions/${questionId}/image`
    return size ? `${base}?size=${size}` : base
}

/**
 * Sends the picture for a question, redrawn to a format and a size the endpoint takes, so a photo
 * taken on the spot is not refused for being what a camera produces.
 */
export async function uploadQuestionImage(questionId: number, file: File): Promise<void> {
    await uploadFile(`/quiz/questions/${questionId}/image`, {image: await prepareImageUpload(file)})
}

export async function deleteQuestionImage(questionId: number): Promise<void> {
    await client.delete(`/quiz/questions/${questionId}/image`)
}

export async function listQuestionPictures(questionId: number): Promise<QuizQuestionPicture[]> {
    const res = await client.get<QuizQuestionPicture[]>(`/quiz/questions/${questionId}/pictures`)
    return res.data
}

/**
 * Adds a picture to a question besides its main one, redrawn the same way as the main picture.
 */
export async function uploadQuestionPicture(questionId: number, file: File): Promise<QuizQuestionPicture> {
    return uploadFile<QuizQuestionPicture>(`/quiz/questions/${questionId}/pictures`, {
        image: await prepareImageUpload(file),
    })
}

export async function deleteQuestionPicture(pictureKey: string): Promise<void> {
    await client.delete(`/quiz/pictures/${pictureKey}`)
}

export function questionPictureUrl(pictureKey: string, size?: number): string {
    const base = `/quiz/pictures/${pictureKey}`
    return size ? `${base}?size=${size}` : base
}

export async function downloadQuestionPdf(testId: number): Promise<void> {
    await downloadAuthed(`/quiz/tests/${testId}/export/questions`)
}

export async function downloadSolutionPdf(testId: number): Promise<void> {
    await downloadAuthed(`/quiz/tests/${testId}/export/solutions`)
}

/**
 * Prints paper sheets of a test as one PDF: a number of blank sheets, or one sheet for each person
 * named. Every sheet carries a code of its own that leads to the page its answers are entered on.
 */
export async function printPaperSheets(testId: number, request: PrintSheetsRequest): Promise<DocumentFile> {
    const res = await client.post(`/quiz/tests/${testId}/paper-sheets`, request, {responseType: 'blob'})
    return documentFrom(res, 'Bögen.pdf')
}

/** A printed sheet as it was printed, with the answer key of every question, found by the code on it. */
export async function getPaperSheet(code: string): Promise<PaperEntry> {
    const res = await client.get<PaperEntry>(`/quiz/paper/${encodeURIComponent(code)}`)
    return res.data
}

/**
 * Keeps what was written on a returned sheet as a graded attempt of the person who wrote it and answers
 * with that attempt. A blank sheet names the person in the request.
 */
export async function enterPaperSheet(code: string, request: PaperEntryRequest): Promise<EnteredSheet> {
    const res = await client.post<EnteredSheet>(`/quiz/paper/${encodeURIComponent(code)}/entry`, request)
    return res.data
}

/** The sheets printed of a test, oldest first, each with whether it was entered or voided. */
export async function listPaperSheets(testId: number): Promise<PaperSheetSummary[]> {
    const res = await client.get<PaperSheetSummary[]>(`/quiz/tests/${testId}/paper-sheets`)
    return res.data
}

/** Voids a sheet that was not entered, so its code no longer takes answers. */
export async function voidPaperSheet(code: string): Promise<void> {
    await client.post(`/quiz/paper/${encodeURIComponent(code)}/void`)
}

/** The protocol run a test names as its practical part, its pass threshold, and how many attempts count an entry of it. */
export async function getPractical(testId: number): Promise<PracticalSettings> {
    const res = await client.get<PracticalSettings>(`/quiz/tests/${testId}/practical`)
    return res.data
}

/**
 * Names the run that is a test's practical part, or none, with the threshold over both parts. The
 * answer's `linkedAttempts` holds how many attempts let go of the run entry they counted.
 */
export async function setPractical(testId: number, request: PracticalRequest): Promise<PracticalSettings> {
    const res = await client.put<PracticalSettings>(`/quiz/tests/${testId}/practical`, request)
    return res.data
}

/** The station's protocols a test can take its practical part from, by name. */
export async function listPracticalTemplates(): Promise<PracticalTemplate[]> {
    const res = await client.get<PracticalTemplate[]>('/quiz/practical/templates')
    return res.data
}

/** Where the reader, or a member in their care, goes for a test's practical part, or null when the test has none. */
export async function getPracticalNote(testId: number, memberId?: number | null): Promise<PracticalNote | null> {
    const res = await client.get<PracticalNote | ''>(`/quiz/tests/${testId}/practical-note`, forMember(memberId))
    return res.status === 204 || !res.data ? null : res.data
}

/** An attempt's result over theory and practice, with a run entry it could count where it counts none yet. */
export async function getAttemptPractical(attemptId: number): Promise<CombinedResult> {
    const res = await client.get<CombinedResult>(`/quiz/attempts/${attemptId}/practical`)
    return res.data
}

/** Counts a run entry of the person into their attempt. */
export async function takeOverPractical(attemptId: number, runMemberId: number): Promise<void> {
    await client.post(`/quiz/attempts/${attemptId}/practical`, {runMemberId})
}

/** The result over theory and practice of every attempt at a test, in one request. */
export async function listPracticalResults(testId: number): Promise<AttemptResult[]> {
    const res = await client.get<AttemptResult[]>(`/quiz/tests/${testId}/practical-results`)
    return res.data
}

/** The attempts that count entries of a protocol run, for the run's member list. */
export async function listRunAttempts(runId: number): Promise<RunAttempt[]> {
    const res = await client.get<RunAttempt[]>(`/quiz/runs/${runId}/attempts`)
    return res.data
}

/** Saves a catalog as the archive the server packs, its pictures beside the questions, under the server's file name. */
export async function exportCatalog(catalogId: number): Promise<void> {
    await downloadAuthed(`/quiz/catalogs/${catalogId}/export`)
}

/**
 * Hands a picked catalog file, plain JSON or an archive with pictures, to the server to read. The
 * pictures an archive brings wait under the returned staging id until the import picks them up.
 */
export async function stageCatalogFile(file: File): Promise<StagedCatalog> {
    return uploadFile<StagedCatalog>('/quiz/catalogs/import/stage', {file})
}

/** Where a picture waiting in a staged archive is served, for showing it before the import. */
export function stagedPictureUrl(stagingId: string, file: string): string {
    return `/quiz/catalogs/import/stage/${stagingId}/picture?file=${encodeURIComponent(file)}`
}

/** Creates a catalog from a file; a staging id attaches the pictures its archive brought. */
export async function importCatalog(data: CatalogTransfer, stagingId?: string | null): Promise<QuizCatalog> {
    const res = await client.post<QuizCatalog>('/quiz/catalogs/import', data, {params: stagingParams(stagingId)})
    return res.data
}

/** Adds the questions a file carries to a catalog that already exists, behind the ones in it. */
export async function appendToCatalog(
    catalogId: number,
    data: CatalogTransfer,
    stagingId?: string | null,
): Promise<QuizCatalog> {
    const res = await client.post<QuizCatalog>(`/quiz/catalogs/${catalogId}/import`, data, {
        params: stagingParams(stagingId),
    })
    return res.data
}

function stagingParams(stagingId?: string | null): {staging: string} | undefined {
    return stagingId ? {staging: stagingId} : undefined
}

/** Reads a sheet into a draft without writing anything, so the wizard can show what would arrive. */
export async function draftFromCsv(content: string, mappings: CsvMappings): Promise<CsvDraft> {
    const request: CsvDraftRequest = {content, mappings}
    const res = await client.post<CsvDraft>('/quiz/catalogs/csv-draft', request)
    return res.data
}

/** Saves the shipped example of a format, which is a file that already imports as it stands. */
export async function downloadCatalogTemplate(format: 'csv' | 'json'): Promise<void> {
    await downloadAuthed(`/quiz/catalogs/template/${format}`)
}

/** Reports a question from the training view. */
export async function reportQuestion(questionId: number, note: string): Promise<QuizQuestionReport> {
    const request: QuizReportRequest = {note}
    const res = await client.post<QuizQuestionReport>(`/quiz/questions/${questionId}/reports`, request)
    return res.data
}

/** Every open note on the questions of one catalog. */
/** Moves questions of a catalog into another catalog of the station; those an active test draws from stay. */
export async function moveQuestions(catalogId: number, data: QuizQuestionTransferRequest): Promise<MoveResult> {
    const res = await client.post<MoveResult>(`/quiz/catalogs/${catalogId}/questions/move`, data)
    return res.data
}

/** Copies questions of a catalog into another catalog of the station, pictures included. */
export async function copyQuestions(catalogId: number, data: QuizQuestionTransferRequest): Promise<QuizCopyResponse> {
    const res = await client.post<QuizCopyResponse>(`/quiz/catalogs/${catalogId}/questions/copy`, data)
    return res.data
}

/** Starts proposing points for the open free answers of one attempt; collected with {@link pollAiGrading}. */
export async function startAttemptAiGrading(attemptId: number, data: GradeRequest): Promise<string> {
    const res = await client.post<JobIdResponse>(`/quiz/attempts/${attemptId}/ai-grade`, data)
    return res.data.jobId
}

/** Starts proposing points for the open free answers of every handed-in attempt of a test. */
export async function startTestAiGrading(testId: number, data: GradeRequest): Promise<string> {
    const res = await client.post<JobIdResponse>(`/quiz/tests/${testId}/ai-grade`, data)
    return res.data.jobId
}

/** The proposals made since the last poll, and whether the run is done. */
export async function pollAiGrading(jobId: string): Promise<GradePollResponse> {
    const res = await client.get<GradePollResponse>(`/quiz/ai-grade/${jobId}`)
    return res.data
}

/**
 * Takes an answer found right into what a question accepts: a free answer's sample answers, an enumeration's accepted
 * answers, or with a gap index a further variant of that gap.
 */
export async function addSampleAnswer(questionId: number, answer: string, gapIndex: number | null = null): Promise<void> {
    await client.post(`/quiz/questions/${questionId}/sample-answers`, {answer, gapIndex})
}

/** How the questions of a catalog fare in tests and training, each since its content last changed. */
export async function getCatalogStatistics(catalogId: number): Promise<QuestionStatistics[]> {
    const res = await client.get<QuestionStatistics[]>(`/quiz/catalogs/${catalogId}/statistics`)
    return res.data
}

/** The graded test results of a member, the reader's own or those of somebody in their care, the latest first. */
export async function listResults(memberId: number): Promise<QuizResultSummary[]> {
    const res = await client.get<QuizResultSummary[]>('/quiz/results', {params: {memberId}})
    return res.data
}

/** One graded test result with its questions, the answers given and the solutions. */
export async function getResult(attemptId: number): Promise<QuizResultDetail> {
    const res = await client.get<QuizResultDetail>(`/quiz/results/${attemptId}`)
    return res.data
}

/** How a test went over all its handed in attempts, per question and per catalog category. */
export async function getTestStatistics(testId: number): Promise<TestStatistics> {
    const res = await client.get<TestStatistics>(`/quiz/tests/${testId}/statistics`)
    return res.data
}

export async function listCatalogReports(catalogId: number): Promise<QuizQuestionReport[]> {
    const res = await client.get<QuizQuestionReport[]>(`/quiz/catalogs/${catalogId}/reports`)
    return res.data
}

/** Acknowledges a note, which removes it. */
export async function acknowledgeReport(reportId: number): Promise<void> {
    await client.delete(`/quiz/reports/${reportId}`)
}
