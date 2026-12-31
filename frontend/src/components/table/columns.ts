/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
export interface ColumnPickerOption {
    key: string | number
    label: string
    /** A few words beside the label, such as whom a question is asked of. */
    hint?: string
    visible: boolean
}
