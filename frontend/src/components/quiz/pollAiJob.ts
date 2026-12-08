/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** What one poll of a background job for the AI hands over. */
export interface AiJobPoll<T> {
    results: T[]
    done: boolean
}

/**
 * Polls a background job for the AI until it is done, handing on every batch of results as it comes. A poll that
 * fails is tried again a few times before the failure is passed on, so a short network outage does not end a job
 * whose results were paid for.
 *
 * @param poll      asks the server what the job did since the last poll
 * @param received  takes each batch of results
 * @param waitMillis how long to wait before each poll
 * @param attempts  how often one poll is tried before its failure is passed on
 */
export async function pollAiJob<T>(
    poll: () => Promise<AiJobPoll<T>>,
    received: (results: T[]) => void,
    waitMillis: number,
    attempts = 3,
): Promise<void> {
    const wait = () => new Promise(resolve => setTimeout(resolve, waitMillis))
    for (;;) {
        await wait()
        let answer: AiJobPoll<T> | null = null
        for (let attempt = 1; answer === null; attempt++) {
            try {
                answer = await poll()
            } catch (e) {
                if (attempt >= attempts) throw e
                await wait()
            }
        }
        received(answer.results)
        if (answer.done) return
    }
}
