/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** What the AI is asked to do with one question: write it again as it is or as another type, check it, or rate it. */
export type QuestionAiAction = 'regenerate' | 'convert' | 'check' | 'rate'
