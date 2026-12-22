/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {
    AgentActionResponse,
    AgentRunDetailResponse,
    AgentRunResponse,
    AgentUsage,
    ConventionResponse,
    QuestionAgentRequest,
    WikiAgentRequest,
} from './generated/schema'

/** Starts the AI agent that reads the wiki and proposes questions for a catalog; the run goes on in the background. */
export async function startQuestionAgent(request: QuestionAgentRequest): Promise<AgentRunResponse> {
    const res = await client.post<AgentRunResponse>('/agent/questions', request)
    return res.data
}

/** Starts the AI agent that drafts a wiki article, new or as an update of one; the draft waits on the run page. */
export async function startWikiAgent(request: WikiAgentRequest): Promise<AgentRunResponse> {
    const res = await client.post<AgentRunResponse>('/agent/wiki', request)
    return res.data
}

/** The station's default convention document for the wiki writer, as far as the caller may read it. */
export async function getWikiConvention(): Promise<ConventionResponse> {
    const res = await client.get<ConventionResponse>('/agent/conventions/wiki')
    return res.data
}

/**
 * Sets the station's default convention document for the wiki writer.
 *
 * @param ref the document as a ref like `wiki:12`, or null to clear the default
 */
export async function setWikiConvention(ref: string | null): Promise<ConventionResponse> {
    const res = await client.put<ConventionResponse>('/agent/conventions/wiki', {ref})
    return res.data
}

/** The caller's latest runs of the AI agent, newest first. */
export async function listRuns(): Promise<AgentRunResponse[]> {
    const res = await client.get<AgentRunResponse[]>('/agent/runs')
    return res.data
}

/**
 * One of the caller's runs with what it was asked and the steps of its trace behind a position, for polling while the
 * run goes on.
 *
 * @param after the last position already held, 0 for every step
 */
export async function getRun(runId: number, after = 0): Promise<AgentRunDetailResponse> {
    const res = await client.get<AgentRunDetailResponse>(`/agent/runs/${runId}`, {params: {after}})
    return res.data
}

/** Asks one of the caller's runs to stop at its next step. */
export async function stopRun(runId: number): Promise<AgentRunResponse> {
    const res = await client.post<AgentRunResponse>(`/agent/runs/${runId}/stop`)
    return res.data
}

/**
 * Carries out a change the agent asked for in one of the caller's runs.
 *
 * @param position the position of the step that holds the change
 * @param payload  the change as the caller edited it, or nothing to carry it out as asked for
 */
export async function confirmAction(runId: number, position: number, payload?: unknown): Promise<AgentActionResponse> {
    const res = await client.post<AgentActionResponse>(
        `/agent/runs/${runId}/actions/${position}/confirm`,
        {payload: payload ?? null},
    )
    return res.data
}

/** Turns down a change the agent asked for in one of the caller's runs; nothing happens. */
export async function rejectAction(runId: number, position: number): Promise<AgentActionResponse> {
    const res = await client.post<AgentActionResponse>(`/agent/runs/${runId}/actions/${position}/reject`)
    return res.data
}

/** What the AI agent used at the station in its latest months, per kind of task and member; for administrators. */
export async function getUsage(): Promise<AgentUsage[]> {
    const res = await client.get<AgentUsage[]>('/agent/usage')
    return res.data
}
