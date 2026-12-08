/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {inject, provide, type InjectionKey} from 'vue'

const MARK_AI_EDITED: InjectionKey<() => void> = Symbol('quizMarkAiEdited')

/**
 * Lets the question editors inside a page note that an AI filled part of the open question, so the page saves it
 * as an unchecked AI question that a person checks again.
 */
export function provideAiEditMark(mark: () => void): void {
    provide(MARK_AI_EDITED, mark)
}

/** Notes that an AI filled part of the open question; outside a page that saves questions it does nothing. */
export function useAiEditMark(): () => void {
    return inject(MARK_AI_EDITED, () => {})
}
