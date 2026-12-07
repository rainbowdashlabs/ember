/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */

/** One kind of thing a page can create, and the ways to start it. */
export interface CreateOption {
    /** Names the option in test ids. */
    key: string
    icon: string[]
    label: string
    /** One line on what the kind is. */
    description: string
    /** Starts the form with every field at once. */
    manual: () => void
    /** Starts the wizard, where the kind has one. */
    wizard?: () => void
    /** The onboarding mark on the option, for a walk that points at it. */
    onboarding?: string
    /** The onboarding mark on the option's wizard choice. */
    wizardOnboarding?: string
}
