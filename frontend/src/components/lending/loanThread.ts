/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** One message of a loan as a thread shows it, whoever reads the thread. */
export interface ThreadMessage {
    key: string
    /** Whether the reader wrote it, which puts it on the reader's side. */
    mine: boolean
    text: string
    /** Whether the system wrote it, such as a note of a status change. */
    system: boolean
    createdAt: string
}

/** Where a thread's messages come from and where a new one goes. */
export interface ThreadChannel {
    list(): Promise<ThreadMessage[]>
    send(text: string): Promise<unknown>
}
