/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {AgentStepKind, QuizQuestionType, type AgentStepResponse} from '@/api/generated/schema'
import {proposalsOf, sourcesOf, stepLine} from './agentSteps'

function step(kind: AgentStepKind, tool: string | null, details: unknown, position = 1): AgentStepResponse {
    return {position, kind, tool, details, createdAt: '2026-12-22T10:00:00Z'}
}

/** The trace reads as what the agent did, and its proposals become the review's questions with their sources. */
describe('agentSteps', () => {
    it('words the results of the wiki tools with their values', () => {
        expect(stepLine(step(AgentStepKind.TOOL_RESULT, 'wiki_search', {query: 'Atemschutz', hits: 8})))
            .toEqual({key: 'agent.steps.wikiSearch', params: {query: 'Atemschutz', hits: 8}, tone: 'work'})
        expect(stepLine(step(AgentStepKind.TOOL_RESULT, 'wiki_read', {title: 'DV 7', from: 0, to: 12000, total: 30000}))?.params)
            .toEqual({title: 'DV 7', from: 0, to: 12000, total: 30000})
        expect(stepLine(step(AgentStepKind.TOOL_RESULT, 'wiki_list', {folders: 2, documents: 5}))?.key).toBe('agent.steps.wikiList')
        expect(stepLine(step(AgentStepKind.TOOL_RESULT, 'catalog_overview', {questions: 3}))?.key).toBe('agent.steps.catalogOverview')
        expect(stepLine(step(AgentStepKind.TOOL_RESULT, 'question_types', {}))?.key).toBe('agent.steps.questionTypes')
        expect(stepLine(step(AgentStepKind.TOOL_RESULT, 'finish', {summary: 'x'}))?.key).toBe('agent.steps.finish')
        expect(stepLine(step(AgentStepKind.TOOL_RESULT, 'later_tool', {}))?.key).toBe('agent.steps.toolDone')
    })

    it('leaves out the calls and words failures by where they came from', () => {
        expect(stepLine(step(AgentStepKind.TOOL_CALL, 'wiki_search', {query: 'x'}))).toBeNull()
        expect(stepLine(step(AgentStepKind.ERROR, null, {model: 'timeout'}))?.key).toBe('agent.steps.modelFailure')
        expect(stepLine(step(AgentStepKind.ERROR, null, {internal: true}))?.key).toBe('agent.steps.internalFailure')
        expect(stepLine(step(AgentStepKind.ERROR, 'propose_question', {reason: 'x'}))?.key).toBe('agent.steps.proposalRefused')
        expect(stepLine(step(AgentStepKind.ERROR, 'wiki_read', {reason: 'x'}))?.key).toBe('agent.steps.toolRefused')
        expect(stepLine(step(AgentStepKind.THOUGHT, null, {text: 'Ich lese zuerst.'}))?.params.text).toBe('Ich lese zuerst.')
        expect(stepLine(step(AgentStepKind.PROPOSAL, 'propose_question', {title: 'Frage?'}))?.tone).toBe('proposal')
    })

    it('turns the proposals into review questions with the sources the save takes', () => {
        const proposal = step(AgentStepKind.PROPOSAL, 'propose_question', {
            type: QuizQuestionType.TRUE_FALSE,
            title: 'Frage?',
            config: {correctAnswer: true},
            difficulty: 4,
            categoryId: 7,
            generalKnowledge: false,
            sources: [{ref: 'wiki:12', fileId: 12, partnerStationUid: null, partnerFileId: null, title: 'Merkblatt', version: 3, stationName: null, excerpt: 'Ein Satz.'}],
        }, 4)

        const [preview] = proposalsOf([step(AgentStepKind.THOUGHT, null, {text: 'x'}), proposal])

        expect(preview).toMatchObject({title: 'Frage?', quizQuestionType: QuizQuestionType.TRUE_FALSE, difficulty: 4, categoryId: 7, accepted: true})
        expect(JSON.parse(preview!.config)).toEqual({correctAnswer: true})
        expect(preview!.sources).toEqual([{fileId: 12, partnerStationUid: null, partnerFileId: null, title: 'Merkblatt', version: 3, stationName: null, excerpt: 'Ein Satz.'}])
    })

    it('reads sources that are not a list as none', () => {
        expect(sourcesOf(null)).toEqual([])
        expect(sourcesOf([null, 'x'])).toEqual([])
    })
})
