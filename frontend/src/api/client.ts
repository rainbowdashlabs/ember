/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import axios, {type AxiosError, type InternalAxiosRequestConfig} from 'axios'
import {forgetTabPlaces, tabClusterId, tabStationId} from '@/util/tabPlace'
import {CSRF_HEADER, csrfToken} from './sessionCookie'
import {showToast} from '@/util/toast'
import {countsMayHaveChanged} from '@/util/countRefreshState'
import {reportApiError} from '@/util/devErrorReporter'
import {requestStepUp, StepUpCancelledError} from '@/util/stepUp'
import {StepUpProof, type StepUpCategory} from './generated/schema'
import type {ApiErrorBody} from '@/util/apiError'
import {getActingStation} from '@/util/actingStationState'
import {isPublicRoute} from '@/util/publicRoute'
import {translator} from '@/util/translatorState'
import {browserShallowRef} from '@/util/browserState'

declare module 'axios' {
    export interface InternalAxiosRequestConfig {
        _startTime?: number
        _stepUpAttempts?: number
        _carriedSession?: boolean
    }
}

/** The methods that change something, which are the ones that have to prove they came from this page. */
const UNSAFE_METHODS: ReadonlySet<string> = new Set(['post', 'put', 'patch', 'delete'])

/**
 * How often one request may be sent back through the step-up prompt. One answered challenge that
 * the server still refuses is worth asking about again, because the reader can plausibly fix it by
 * answering with a different factor. Past that it is the instance refusing, not the answer being
 * wrong, and asking a third time would only loop.
 */
const MAX_STEP_UP_ATTEMPTS = 2

/**
 * The refusals that show the sign-in itself is gone: no session at all, none on the route, or one that
 * has ended. Any other named 401 is about a single confirmation and leaves the reader where they are.
 */
const SIGNED_OUT_CODES: ReadonlySet<string> = new Set(['G-017', 'G-019', 'G-020'])

/** Whether a 401 means the session is over rather than one confirmation being wrong. */
function signedOut(body: ApiErrorBody | undefined): boolean {
    return !body?.code || SIGNED_OUT_CODES.has(body.code)
}

const STEP_UP_CATEGORIES: readonly StepUpCategory[] = [
    'ACCOUNT_SECURITY',
    'FEDERATION',
    'INSTANCE_CONFIG',
    'ROLE_CHANGE',
    'WITNESS_SIGNING',
]

/**
 * Reads the category off a step-up refusal, from the body or the header it is repeated in. An
 * unknown or missing value still opens the prompt: the challenge is the same one either way, and
 * only the sentence naming what is being confirmed is lost.
 */
function stepUpCategoryOf(body: ApiErrorBody | undefined, header: unknown): StepUpCategory | null {
    const raw = body?.category ?? (typeof header === 'string' ? header : undefined)
    return STEP_UP_CATEGORIES.find((known) => known === raw) ?? null
}

/** The proofs the refusal named, filtered to the ones this client knows how to offer. */
function stepUpProofsOf(body: ApiErrorBody | undefined): StepUpProof[] | null {
    if (!body?.proofs) return null
    const known = Object.values(StepUpProof)
    return body.proofs.filter((proof): proof is StepUpProof => (known as string[]).includes(proof))
}

/** One request as a problem report lists it. */
export interface RequestHistoryEntry {
    method: string
    url: string
    status: number | null
    duration: number
    timestamp: string
    error?: string
}

const MAX_HISTORY = 20

/** The last requests this browser sent, newest last, for the problem report. */
const requestHistory = browserShallowRef<readonly RequestHistoryEntry[]>([])

export function getRequestHistory(): RequestHistoryEntry[] {
    return [...requestHistory.value]
}

/**
 * Notes a request that has been answered or has failed, keeping the last {@link MAX_HISTORY}.
 *
 * @param config the request as it went out
 * @param status the status it was answered with, or null where no answer came
 * @param error  what went wrong, where something did
 */
function recordRequest(config: InternalAxiosRequestConfig, status: number | null, error?: string): void {
    const start = config._startTime
    const entry: RequestHistoryEntry = {
        method: (config.method ?? 'GET').toUpperCase(),
        url: config.url ?? '',
        status,
        duration: start ? Date.now() - start : 0,
        timestamp: new Date().toISOString(),
        ...(error === undefined ? {} : {error}),
    }
    requestHistory.value = [...requestHistory.value, entry].slice(-MAX_HISTORY)
}

/**
 * How long any request waits before giving up. Without it a server that accepts the connection and
 * then sends nothing, as a backend still starting up does, leaves a spinner that never stops. The few
 * calls that legitimately take longer set their own deadline.
 */
const REQUEST_DEADLINE_MS = 60_000

const client = axios.create({
    baseURL: '/api/v1',
    timeout: REQUEST_DEADLINE_MS,
    headers: {
        'Content-Type': 'application/json',
    },
})

/**
 * Adds what a request carries besides the session cookie, which the browser sends on its own: the
 * token proving a change came from this page, and the station and cluster it acts for.
 *
 * <p>A screen that edits an association's own content acts at the station the association owns,
 * whether or not the reader has a station of their own selected. Station and cluster may both be
 * sent, since one person can manage a cluster and belong to one of its stations.
 */
function applyAuthHeaders(config: InternalAxiosRequestConfig) {
    const csrf = csrfToken()
    config._carriedSession = csrf !== null
    if (csrf && UNSAFE_METHODS.has((config.method ?? 'get').toLowerCase())) {
        config.headers[CSRF_HEADER] = csrf
    }
    const stationId = getActingStation() ?? tabStationId()
    if (stationId) {
        config.headers['X-Station-Id'] = stationId
    }
    const clusterId = tabClusterId()
    if (clusterId) {
        config.headers['X-Cluster-Id'] = clusterId
    }
}

/**
 * Stops a request whose step-up prompt has been answered as often as it may be. Answering again
 * cannot help, so the toast shows why the action stopped rather than leave the caller to show a bare
 * failure with no prompt in sight.
 */
function rejectExhaustedStepUp(error: AxiosError): Promise<never> {
    showToast(translator.t('twoFactor.stepUp.stillRequired'), 'error')
    return Promise.reject(error)
}

/**
 * Lets the reader know a request was refused for want of rights. Rights are the station's to give, so the
 * toast points there rather than at a bug report.
 */
function toastDenied(said: string | undefined): void {
    showToast(said?.trim() ? said : translator.t('failure.DENIED.message'), 'error')
}

const WRITE_METHODS: ReadonlySet<string> = new Set(['post', 'put', 'patch', 'delete'])

/** Whether a request of this method writes, after which the sidebar counters may have moved. */
function changesSomething(method: string | undefined): boolean {
    return method != null && WRITE_METHODS.has(method.toLowerCase())
}

client.interceptors.request.use((config) => {
    config._startTime = Date.now()
    applyAuthHeaders(config)
    return config
})

client.interceptors.response.use(
    (response) => {
        recordRequest(response.config, response.status)
        if (changesSomething(response.config.method)) countsMayHaveChanged()
        return response
    },
    (error) => {
        const config = error?.config
        if (config) {
            recordRequest(config, error?.response?.status ?? null, error?.response?.data?.message ?? error?.message)
        }
        const status = error?.response?.status
        if (status && status !== 401 && status !== 403) {
            reportApiError(
                config?.method ?? 'GET',
                config?.url ?? '',
                status,
                error?.response?.data?.message ?? error?.message ?? '',
            )
        }
        if (error.response?.status === 401) {
            const body = error.response?.data as ApiErrorBody | undefined
            const isStepUp = body?.error === 'step_up_required'
                || error.response?.headers?.['x-stepup-required'] != null
            if (isStepUp && config) {
                const attempts = config._stepUpAttempts ?? 0
                if (attempts >= MAX_STEP_UP_ATTEMPTS) {
                    return rejectExhaustedStepUp(error as AxiosError)
                }
                config._stepUpAttempts = attempts + 1
                const category = stepUpCategoryOf(body, error.response?.headers?.['x-stepup-required'])
                return requestStepUp(category, stepUpProofsOf(body))
                    .then(() => client.request(config))
                    .catch((stepUpErr) => Promise.reject(
                        stepUpErr instanceof StepUpCancelledError ? (error as AxiosError) : stepUpErr,
                    ))
            }
            if (config?._carriedSession && signedOut(body)) {
                forgetTabPlaces()
                const currentPath = window.location.pathname
                if (!isPublicRoute(currentPath)) {
                    const fullPath = currentPath + window.location.search
                    window.location.href = '/login?redirect=' + encodeURIComponent(fullPath)
                }
            }
        }
        if (error.response?.status === 403) {
            toastDenied(error.response?.data?.message)
        }
        return Promise.reject(error)
    },
)

export default client
