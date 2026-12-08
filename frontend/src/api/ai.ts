/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {
    ConnectDistractorRequest,
    AiCredentialRequest,
    AiCredentialSummary,
    AiGenerateRequest,
    AiGenerateResponse,
    AiPromptRequest,
    AiProviderRequest,
    AiSettingsResponse,
    AiVendor,
    BatchConvertRequest,
    BatchGenerateRequest,
    BatchResult,
    QuestionCheckBatchRequest,
    QuestionCheckPollResponse,
    QuestionCheckRequest,
    QuestionCheckResult,
    ConvertedQuestion,
    ConvertQuestionRequest,
    ExplainBatchRequest,
    ExplainQuestionRequest,
    ExplanationDraft,
    ExplanationPollResponse,
    QuestionRating,
    RateBatchRequest,
    RateQuestionRequest,
    RatingPollResponse,
    RegeneratedQuestion,
    RegenerateBatchRequest,
    RegenerationPollResponse,
    RegenerateQuestionRequest,
    GeneratedQuestionWithMeta,
    GenerateQuestionsRequest,
    GenerationPollResponse,
    JobIdResponse,
    ModelInfo,
    TransientKeyRequest,
} from './generated/schema'

/**
 * What a person may see of their own AI key: never the key itself, only which provider and model it
 * is for and its last four characters. {@code usable} is false where no key is stored, or where the
 * stored one no longer opens and has to be entered again.
 */
export async function getAiCredential(): Promise<AiCredentialSummary> {
    const res = await client.get<AiCredentialSummary>('/account/ai-credential')
    return res.data
}

export async function saveAiCredential(data: AiCredentialRequest): Promise<AiCredentialSummary> {
    const res = await client.put<AiCredentialSummary>('/account/ai-credential', data)
    return res.data
}

export async function deleteAiCredential(): Promise<void> {
    await client.delete('/account/ai-credential')
}

export async function getSettings(): Promise<AiSettingsResponse> {
    const res = await client.get<AiSettingsResponse>('/ai/settings')
    return res.data
}

export async function savePrompt(prompt: string): Promise<void> {
    const request: AiPromptRequest = {prompt}
    await client.put('/ai/settings/prompt', request)
}

export async function saveProvider(provider: AiVendor, apiKey: string, model?: string | null): Promise<void> {
    const request: AiProviderRequest = {apiKey, model}
    await client.put(`/ai/providers/${provider}`, request)
}

export async function deleteProvider(provider: AiVendor): Promise<void> {
    await client.delete(`/ai/providers/${provider}`)
}

export async function fetchModels(provider: AiVendor, apiKey?: string | null): Promise<ModelInfo[]> {
    const request: TransientKeyRequest = {apiKey: apiKey ?? null}
    const res = await client.post<ModelInfo[]>(`/ai/providers/${provider}/models`, request)
    return res.data
}

/** Suggests entries for the distractor side of a matching question as it is being written. */
export async function connectDistractors(data: ConnectDistractorRequest): Promise<string[]> {
    const res = await client.post<AiGenerateResponse>('/ai/connect-distractors', data)
    return res.data.answers
}

export async function generate(data: AiGenerateRequest): Promise<string[]> {
    const res = await client.post<AiGenerateResponse>('/ai/generate', data)
    return res.data.answers
}

export async function startGenerateQuestions(data: GenerateQuestionsRequest): Promise<string> {
    const res = await client.post<JobIdResponse>('/ai/generate-questions', data)
    return res.data.jobId
}

export async function pollGenerateQuestions(jobId: string): Promise<GenerationPollResponse> {
    const res = await client.get<GenerationPollResponse>(`/ai/generate-questions/${jobId}`)
    return res.data
}

export async function generateQuestions(data: GenerateQuestionsRequest): Promise<GeneratedQuestionWithMeta[]> {
    const jobId = await startGenerateQuestions(data)
    const allQuestions: GeneratedQuestionWithMeta[] = []
    while (true) {
        await new Promise(r => setTimeout(r, 2000))
        const poll = await pollGenerateQuestions(jobId)
        allQuestions.push(...poll.questions)
        if (poll.done) break
    }
    return allQuestions
}

/**
 * The settings of a generated question, which the generator hands over as JSON text. Saving a
 * question takes them as an object: sent as text they would be stored as a string and read back as
 * no settings at all.
 */
export function generatedConfig(config: string): Record<string, unknown> {
    try {
        const parsed: unknown = JSON.parse(config)
        return typeof parsed === 'object' && parsed !== null && !Array.isArray(parsed) ? {...parsed} : {}
    } catch {
        return {}
    }
}

export async function batchGenerate(catalogId: number, data: BatchGenerateRequest): Promise<BatchResult> {
    const res = await client.post<BatchResult>(`/ai/batch-generate/${catalogId}`, data)
    return res.data
}

/** Has the AI rewrite one question as another type and hands back the proposal, which is not saved yet. */
export async function convertQuestion(data: ConvertQuestionRequest): Promise<ConvertedQuestion> {
    const res = await client.post<ConvertedQuestion>('/ai/convert', data)
    return res.data
}

/** Has the AI write one question again as its own type, keeping its meaning, and hands back the unsaved proposal. */
export async function regenerateQuestion(data: RegenerateQuestionRequest): Promise<RegeneratedQuestion> {
    const res = await client.post<RegeneratedQuestion>('/ai/regenerate', data)
    return res.data
}

/** Starts writing several questions again; the proposals are collected with {@link pollRegeneration}. */
export async function startRegeneration(data: RegenerateBatchRequest): Promise<string> {
    const res = await client.post<JobIdResponse>('/ai/regenerate-batch', data)
    return res.data.jobId
}

/** What a batch regeneration has written since the last poll, and whether it is done. */
export async function pollRegeneration(jobId: string): Promise<RegenerationPollResponse> {
    const res = await client.get<RegenerationPollResponse>(`/ai/regenerate-batch/${jobId}`)
    return res.data
}

/** Has the AI check one question for flaws, which it files as notes on the question. */
export async function checkQuestion(data: QuestionCheckRequest): Promise<QuestionCheckResult> {
    const res = await client.post<QuestionCheckResult>('/ai/check', data)
    return res.data
}

/** Starts checking several questions; the results are collected with {@link pollCheck}. */
export async function startCheck(data: QuestionCheckBatchRequest): Promise<string> {
    const res = await client.post<JobIdResponse>('/ai/check-batch', data)
    return res.data.jobId
}

/** What a batch check has done since the last poll, and whether it is done. */
export async function pollCheck(jobId: string): Promise<QuestionCheckPollResponse> {
    const res = await client.get<QuestionCheckPollResponse>(`/ai/check-batch/${jobId}`)
    return res.data
}

/** Has the AI rate how hard one question is; the level is kept at once. */
export async function rateQuestion(data: RateQuestionRequest): Promise<QuestionRating> {
    const res = await client.post<QuestionRating>('/ai/rate', data)
    return res.data
}

/** Starts rating several questions; the ratings are collected with {@link pollRating}. */
export async function startRating(data: RateBatchRequest): Promise<string> {
    const res = await client.post<JobIdResponse>('/ai/rate-batch', data)
    return res.data.jobId
}

/** What a batch rating has done since the last poll, and whether it is done. */
export async function pollRating(jobId: string): Promise<RatingPollResponse> {
    const res = await client.get<RatingPollResponse>(`/ai/rate-batch/${jobId}`)
    return res.data
}

/** Has the AI draft why the answer of one question is right, without saving it. */
export async function draftExplanation(data: ExplainQuestionRequest): Promise<ExplanationDraft> {
    const res = await client.post<ExplanationDraft>('/ai/explain', data)
    return res.data
}

/** Starts drafting the explanations of several questions; the drafts are collected with {@link pollExplaining}. */
export async function startExplaining(data: ExplainBatchRequest): Promise<string> {
    const res = await client.post<JobIdResponse>('/ai/explain-batch', data)
    return res.data.jobId
}

/** The explanation drafts written since the last poll, and whether the batch is done. */
export async function pollExplaining(jobId: string): Promise<ExplanationPollResponse> {
    const res = await client.get<ExplanationPollResponse>(`/ai/explain-batch/${jobId}`)
    return res.data
}

/** Has the AI rewrite the given questions of a catalog as another type and saves them. */
export async function batchConvert(catalogId: number, data: BatchConvertRequest): Promise<BatchResult> {
    const res = await client.post<BatchResult>(`/ai/batch-convert/${catalogId}`, data)
    return res.data
}
