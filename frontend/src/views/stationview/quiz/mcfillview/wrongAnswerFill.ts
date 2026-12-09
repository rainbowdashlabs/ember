/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ai, quiz} from '@/api'
import {QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'
import type {AiCredentials} from '@/util/aiCredentials'
import {distractorSideOf, distractorsOf, type ConnectPair} from '@/components/quiz/connectEntries'
import {missingWrongAnswers, type WrongAnswerMode} from '@/components/quiz/wrongAnswerCount'

/**
 * One question with the wrong answers an AI proposed for it, to be checked before saving: the wrong options of a
 * multiple-choice question, or the distractors of a matching question.
 */
export interface WrongAnswerReview {
    question: QuizQuestion
    /** What the question counts as right: its right options, or its pairs written as "left → right". */
    right: string[]
    /** The wrong answers it already has. */
    wrong: string[]
    newAnswers: string[]
}

/** How many wrong answers to ask for, counted in one of the modes. */
export interface WrongAnswerRequest {
    mode: WrongAnswerMode
    count: number
    catalogId: number
}

type Options = {text: string; correct: boolean}[]

function optionsOf(question: QuizQuestion): Options {
    return ((question.config as Record<string, unknown>).options as Options | undefined) ?? []
}

function filledPairsOf(question: QuizQuestion): ConnectPair[] {
    const pairs = ((question.config as Record<string, unknown>).pairs as ConnectPair[] | undefined) ?? []
    return pairs.filter(pair => pair.left.trim() && pair.right.trim())
}

/** Whether the run can ask for wrong answers for this question at all. */
export function takesWrongAnswers(question: QuizQuestion): boolean {
    if (question.quizQuestionType === QuizQuestionType.MULTIPLE_CHOICE) return optionsOf(question).some(option => option.correct)
    if (question.quizQuestionType === QuizQuestionType.CONNECT) return filledPairsOf(question).length > 0
    return false
}

/**
 * Asks the AI for the wrong answers one question is missing, or null when it needs none or the AI found none: wrong
 * options for a multiple-choice question, distractors on the chosen side for a matching question.
 */
export async function proposeWrongAnswers(
    question: QuizQuestion,
    request: WrongAnswerRequest,
    credentials: AiCredentials,
): Promise<WrongAnswerReview | null> {
    const config = question.config as Record<string, unknown>
    const model = credentials.model || null
    if (question.quizQuestionType === QuizQuestionType.CONNECT) {
        const pairs = filledPairsOf(question)
        const distractors = distractorsOf(config)
        const needed = missingWrongAnswers(request.mode, request.count, pairs.length + distractors.length, distractors.length)
        if (needed <= 0) return null
        const proposed = await ai.connectDistractors({
            provider: credentials.provider, model, title: question.title, pairs, distractors,
            distractorSide: distractorSideOf(config), count: needed, catalogId: request.catalogId,
        })
        if (proposed.length === 0) return null
        return {question, right: pairs.map(pair => `${pair.left} → ${pair.right}`), wrong: distractors, newAnswers: proposed}
    }
    const options = optionsOf(question)
    const right = options.filter(option => option.correct).map(option => option.text)
    const wrong = options.filter(option => !option.correct).map(option => option.text)
    const needed = missingWrongAnswers(request.mode, request.count, options.length, wrong.length)
    if (needed <= 0) return null
    const proposed = await ai.generate({
        provider: credentials.provider, model, question: question.title, correctAnswer: right.join(', '),
        count: needed, catalogId: request.catalogId,
    })
    if (proposed.length === 0) return null
    return {question, right, wrong, newAnswers: proposed}
}

/** The question's config with the checked wrong answers added, as options or as distractors. */
function withNewAnswers(review: WrongAnswerReview): Record<string, unknown> {
    const config = review.question.config as Record<string, unknown>
    const added = review.newAnswers.map(answer => answer.trim()).filter(answer => answer !== '')
    if (review.question.quizQuestionType === QuizQuestionType.CONNECT) {
        return {...config, distractors: [...distractorsOf(config), ...added]}
    }
    return {...config, options: [...optionsOf(review.question), ...added.map(text => ({text, correct: false}))]}
}

/** Saves one question with its checked wrong answers, as an unchecked AI question. */
export async function saveWrongAnswers(review: WrongAnswerReview): Promise<void> {
    const question = review.question
    await quiz.updateQuestion(question.id, {
        title: question.title,
        description: question.description,
        categoryId: question.categoryId,
        imageUrl: question.imageUrl,
        quizQuestionType: question.quizQuestionType,
        points: question.points,
        autoPoints: question.autoPoints,
        config: withNewAnswers(review),
        editedByAi: true,
    })
}
