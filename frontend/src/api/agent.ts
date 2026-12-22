/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {
    AgentRunDetailResponse,
    AgentRunResponse,
    AgentUsageMonth,
    QuestionAgentRequest,
} from './generated/schema'

/** Starts the AI agent that reads the wiki and proposes questions for a catalog; the run goes on in the background. */
export async function startQuestionAgent(request: QuestionAgentRequest): Promise<AgentRunResponse> {
    const res = await client.post<AgentRunResponse>('/agent/questions', request)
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

/** What the AI agent used at the station in its latest months, newest first. */
export async function getUsage(): Promise<AgentUsageMonth[]> {
    const res = await client.get<AgentUsageMonth[]>('/agent/usage')
    return res.data
}
