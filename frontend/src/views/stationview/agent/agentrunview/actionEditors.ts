/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {Component} from 'vue'
import WikiDraftEditor from './WikiDraftEditor.vue'

/**
 * How the run page shows the change of one write tool.
 *
 * The component previews the change and, while it waits, lets the member edit it. It takes the props `payload`
 * (through `v-model:payload`, the change as it will be confirmed), `result` (what carrying it out produced, or null)
 * and `editable` (whether the change still waits).
 */
export interface ActionEditor {
    /** The translation key of what the change is, such as "Wiki-Artikel". */
    label: string
    component: Component
}

/** The editors of the write tools by tool name. A tool without one is confirmed as the agent asked for it. */
export const actionEditors: Readonly<Record<string, ActionEditor>> = {
    wiki_draft_article: {label: 'agent.wiki.draft', component: WikiDraftEditor},
}
