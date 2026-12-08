/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {ai} from '@/api'
import type {QuizQuestion} from '@/api/generated/schema'
import {ensureAiCredentials, type AiCredentials} from '@/util/aiCredentials'
import {showToast} from '@/util/toast'
import {describeFailure, FailureKind, type Failure} from '@/util/failure'

/** What the AI work on one question reports back to the list it runs in. */
export interface SingleQuestionAiHooks {
    /** The AI changed the question, so the catalog is read again. */
    onUpdated: () => void
    onFailed: (failure: Failure) => void
    /** The AI drafted an explanation, which the question's editor is to show unsaved. */
    onExplanation: (question: QuestionWithDraft) => void
}

/** A question with an explanation the AI drafted for it. */
export interface QuestionWithDraft {
    question: QuizQuestion
    explanation: string
}

/**
 * The AI work on a single question of the list: check it, rate it, or draft its explanation. One runs at a time;
 * {@link working} holds the question it runs on.
 */
export function useSingleQuestionAi(hooks: SingleQuestionAiHooks) {
    const {t} = useI18n()
    const working = ref<number | null>(null)

    async function withCredentials(question: QuizQuestion, work: (credentials: AiCredentials) => Promise<void>) {
        if (working.value !== null) return
        working.value = question.id
        try {
            const credentials = await ensureAiCredentials()
            if (!credentials.available) {
                hooks.onFailed({kind: FailureKind.REJECTED, message: t('quiz.ai.noKeyConfigured'), guidance: '', reportable: false})
                return
            }
            await work(credentials)
        } catch (e) {
            hooks.onFailed(describeFailure(e, t))
        } finally {
            working.value = null
        }
    }

    /**
     * Has the AI check or rate one question; findings arrive as notes and the level as the question's difficulty
     * once the catalog is read again.
     */
    function askAbout(question: QuizQuestion, action: 'check' | 'rate') {
        return withCredentials(question, async credentials => {
            const request = {questionId: question.id, provider: credentials.provider, model: credentials.model || null}
            showToast(t(`quiz.${action}.running`), 'info')
            if (action === 'check') {
                const result = await ai.checkQuestion(request)
                showToast(result.findings > 0 ? t('quiz.check.found', {count: result.findings}) : t('quiz.check.clean'), result.findings > 0 ? 'info' : 'success')
            } else {
                const result = await ai.rateQuestion(request)
                showToast(t('quiz.rate.rated', {level: result.difficulty ?? ''}), 'success')
            }
            hooks.onUpdated()
        })
    }

    /** Has the AI draft why the answer of one question is right and hands the draft over, unsaved. */
    function draftExplanation(question: QuizQuestion) {
        return withCredentials(question, async credentials => {
            showToast(t('quiz.explain.running'), 'info')
            const draft = await ai.draftExplanation({questionId: question.id, provider: credentials.provider, model: credentials.model || null})
            if (draft.explanation) hooks.onExplanation({question, explanation: draft.explanation})
        })
    }

    return {working, askAbout, draftExplanation}
}
