/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {AgentStepKind, type AgentStepResponse, type QuizQuestionType, type QuizSourceRef} from '@/api/generated/schema'
import type {GenPreview} from '@/views/stationview/quiz/cataloggenerateview/GenerationReviewPanel.vue'

/** One line of the timeline: the translation key and the values it is worded with. */
export interface StepLine {
    key: string
    params: Record<string, string | number>
    /** How the line is marked: work done, something proposed, a failure, or text of the model. */
    tone: 'work' | 'proposal' | 'failure' | 'thought'
}

type Details = Record<string, unknown>

function detailsOf(step: AgentStepResponse): Details {
    return typeof step.details === 'object' && step.details !== null ? step.details as Details : {}
}

function text(value: unknown): string {
    return typeof value === 'string' ? value : ''
}

function number(value: unknown): number {
    return typeof value === 'number' ? value : 0
}

/**
 * How a step reads on the run page, or null for a step the timeline leaves out. Tool calls are left out, because
 * the result of a call shows what was done; the model's own text is shown as it wrote it.
 */
export function stepLine(step: AgentStepResponse): StepLine | null {
    const details = detailsOf(step)
    switch (step.kind) {
        case AgentStepKind.THOUGHT:
            return {key: 'agent.steps.thought', params: {text: text(details.text)}, tone: 'thought'}
        case AgentStepKind.PROPOSAL:
            return {key: 'agent.steps.proposal', params: {title: text(details.title)}, tone: 'proposal'}
        case AgentStepKind.PENDING_ACTION:
            return {key: 'agent.steps.pendingAction', params: {}, tone: 'proposal'}
        case AgentStepKind.ERROR:
            return {key: failureKey(step, details), params: {}, tone: 'failure'}
        case AgentStepKind.TOOL_RESULT:
            return resultLine(step.tool, details)
        default:
            return null
    }
}

function failureKey(step: AgentStepResponse, details: Details): string {
    if (details.internal === true) return 'agent.steps.internalFailure'
    if (step.tool == null) return 'agent.steps.modelFailure'
    if (step.tool === 'propose_question') return 'agent.steps.proposalRefused'
    return 'agent.steps.toolRefused'
}

function resultLine(tool: string | null, details: Details): StepLine {
    switch (tool) {
        case 'wiki_search':
            return {key: 'agent.steps.wikiSearch', params: {query: text(details.query), hits: number(details.hits)}, tone: 'work'}
        case 'wiki_list':
            return {key: 'agent.steps.wikiList', params: {folders: number(details.folders), documents: number(details.documents)}, tone: 'work'}
        case 'wiki_read':
            return {key: 'agent.steps.wikiRead', params: {
                title: text(details.title),
                from: number(details.from),
                to: number(details.to),
                total: number(details.total),
            }, tone: 'work'}
        case 'catalog_overview':
            return {key: 'agent.steps.catalogOverview', params: {questions: number(details.questions)}, tone: 'work'}
        case 'question_types':
            return {key: 'agent.steps.questionTypes', params: {}, tone: 'work'}
        case 'finish':
            return {key: 'agent.steps.finish', params: {}, tone: 'work'}
        default:
            return {key: 'agent.steps.toolDone', params: {}, tone: 'work'}
    }
}

/** A source of a proposal as the save takes it: the document ids, its title and version, and the passage. */
export function sourcesOf(value: unknown): QuizSourceRef[] {
    if (!Array.isArray(value)) return []
    return value.filter((entry): entry is Details => typeof entry === 'object' && entry !== null).map(entry => ({
        fileId: typeof entry.fileId === 'number' ? entry.fileId : null,
        partnerStationUid: typeof entry.partnerStationUid === 'string' ? entry.partnerStationUid : null,
        partnerFileId: typeof entry.partnerFileId === 'number' ? entry.partnerFileId : null,
        title: text(entry.title),
        version: typeof entry.version === 'number' ? entry.version : null,
        stationName: typeof entry.stationName === 'string' ? entry.stationName : null,
        excerpt: text(entry.excerpt),
    }))
}

/** The questions the run proposed, as the review shows them, each accepted until the reader takes it out. */
export function proposalsOf(steps: readonly AgentStepResponse[]): GenPreview[] {
    return steps.filter(step => step.kind === AgentStepKind.PROPOSAL).map(step => {
        const details = detailsOf(step)
        return {
            title: text(details.title),
            config: JSON.stringify(details.config ?? {}),
            quizQuestionType: details.type as QuizQuestionType,
            categoryId: typeof details.categoryId === 'number' ? details.categoryId : null,
            shape: null,
            difficulty: typeof details.difficulty === 'number' ? details.difficulty : null,
            accepted: true,
            sources: sourcesOf(details.sources),
            generalKnowledge: details.generalKnowledge === true,
        }
    })
}
