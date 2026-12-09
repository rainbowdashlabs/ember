/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref, type Ref} from 'vue'
import {ai, quiz} from '@/api'
import type {QuizQuestion, RegenerationResult} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import type {FailedRegeneration, ReviewedProposal} from '../regenerationreview/regenerationReview'

/**
 * The review of the questions the AI wrote again in batches: the proposals, taken by default, and the questions it
 * failed on. A later batch joins the review, a newer proposal for a question replacing the older one. Taking them
 * saves each accepted proposal onto the question as it is now, as written by an AI; a question deleted meanwhile is
 * listed as failed, and one that cannot be saved stays in the review. Discarding or taking ends the review, the
 * rejected proposals are dropped with it.
 *
 * @param questions the catalog's questions as they are now
 * @param saved     called whenever proposals were saved, to read the catalog again
 * @param gone      what a question deleted meanwhile is listed with among the failures
 * @param catalogDifficulty the level a taken proposal gets when it carries none of its own, the catalog's single
 *                  level; the question keeps its own when the catalog has none
 */
export function useRegenerationReview(
    questions: Ref<QuizQuestion[]>,
    saved: () => void,
    gone = '',
    catalogDifficulty: Ref<number | null> = ref(null),
) {
    const items = ref<ReviewedProposal[]>([])
    const failures = ref<FailedRegeneration[]>([])
    const showReview = ref(false)

    function current(questionId: number): QuizQuestion | undefined {
        return questions.value.find(question => question.id === questionId)
    }

    /**
     * Adds what a batch wrote to the review.
     *
     * @param reportIds the reports each proposal answers, by question id, for a batch started from reports
     */
    function receive(results: RegenerationResult[], reportIds: ReadonlyMap<number, number[]> = new Map()) {
        for (const result of results) {
            const question = current(result.questionId)
            const title = question?.title ?? `#${result.questionId}`
            if (!question || !result.proposal) {
                failures.value = [...failures.value, {questionId: result.questionId, title, reason: result.failure ?? gone}]
                continue
            }
            const proposal = result.proposal
            failures.value = failures.value.filter(failed => failed.questionId !== question.id)
            items.value = [
                ...items.value.filter(item => item.question.id !== question.id),
                {
                    question,
                    proposal,
                    accepted: true,
                    reportIds: reportIds.get(question.id) ?? [],
                    explanation: proposal.explanation ?? '',
                    takeExplanation: Boolean(proposal.explanation),
                },
            ]
        }
        showReview.value = items.value.length > 0 || failures.value.length > 0
    }

    function discard() {
        items.value = []
        failures.value = []
        showReview.value = false
    }

    /**
     * Takes one proposal out of the review, to open it in the editor instead, beside the question as it is now.
     *
     * @return the proposal with the current question, or nothing when the question was deleted meanwhile
     */
    function takeOut(item: ReviewedProposal): ReviewedProposal | null {
        items.value = items.value.filter(entry => entry !== item)
        showReview.value = false
        const question = current(item.question.id)
        if (!question) {
            failures.value = [...failures.value, {questionId: item.question.id, title: item.question.title, reason: gone}]
            return null
        }
        return {...item, question}
    }

    async function save(item: ReviewedProposal, question: QuizQuestion) {
        const {proposal} = item
        await quiz.updateQuestion(question.id, {
            title: proposal.title,
            description: question.description,
            categoryId: question.categoryId,
            imageUrl: question.imageUrl,
            quizQuestionType: proposal.quizQuestionType,
            points: question.points,
            autoPoints: question.autoPoints,
            config: ai.generatedConfig(proposal.config),
            rewrittenByAi: true,
            resolvesReports: item.reportIds.length > 0 ? item.reportIds : null,
            difficulty: proposal.difficulty ?? catalogDifficulty.value,
            explanation: item.takeExplanation && item.explanation.trim() ? item.explanation.trim() : null,
        })
    }

    const {running: saving, failure, run} = useAsyncAction(async () => {
        let savedAny = false
        try {
            for (const item of items.value.filter(entry => entry.accepted)) {
                const question = current(item.question.id)
                items.value = items.value.filter(entry => entry !== item)
                if (!question) {
                    failures.value = [...failures.value, {questionId: item.question.id, title: item.question.title, reason: gone}]
                    continue
                }
                try {
                    await save(item, question)
                } catch (e) {
                    items.value = [item, ...items.value]
                    throw e
                }
                savedAny = true
            }
        } finally {
            if (savedAny) saved()
        }
        items.value = []
        showReview.value = failures.value.length > 0
        if (failures.value.length === 0) discard()
        return true
    })

    return {items, failures, showReview, saving, failure, receive, discard, takeOut, apply: run}
}
