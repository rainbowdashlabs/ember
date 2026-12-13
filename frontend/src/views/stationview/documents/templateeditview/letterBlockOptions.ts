/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {h, type FunctionalComponent} from 'vue'
import type {Content} from '@tiptap/vue-3'
import {CellContentType, type FontFamilyOption, type LetterPart, type LetterPartRules, type Placeholder, type SignatureRole} from '@/api/generated/schema'
import type {BlockEditorOptions, BlockRestrictionChoices} from '@/composables/useBlockEditorOptions'
import {placeholderContent, placeholderTokens, type PlaceholderLabels} from '@/components/input/markdowneditor/placeholderChip'
import type {PlaceholderChoice} from './placeholderpicker/placeholderKey'
import PlaceholderPicker from './placeholderpicker/PlaceholderPicker.vue'
import PlaceholderPopover from './placeholderpicker/PlaceholderPopover.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import {ifSourceOf} from './placeholderpicker/useIfDialog'

/**
 * How the blocks of a letter take a text picked by a condition: a button above every text puts a new one in,
 * and a click on such a chip opens it again.
 *
 * @property open  opens the dialog for an `if` (its source, or null for a new one) and where to put the saved one
 * @property label what the button above every text reads
 */
export interface LetterConditionals {
    open: (source: string | null, put: (token: string) => void) => void
    label: string
}

/** What the block editor of a letter knows of the station. */
export interface LetterCatalogue {
    placeholders: Placeholder[]
    labels: PlaceholderLabels
    legal: boolean
    /** Whether the template draws invoices, the one kind of document whose letter lists positions. */
    invoice?: boolean
    /** Whether the template draws rental agreements, the one kind of document whose letter lists a loan's items. */
    rentalAgreement?: boolean
    /** The signers a signature line offers, which the kind of template decides; every member signer where left out. */
    signers?: readonly SignatureRole[]
    choices: BlockRestrictionChoices
    /** The font families the template reaches: the instance's, the association's and the station's. */
    fonts: readonly FontFamilyOption[]
    /** What each part of a letter holds, as the server checks it. */
    parts: readonly LetterPartRules[]
}

/**
 * The block editor as a letter uses it: the blocks and the columns the part takes, as the server names
 * them, with lines between the columns where a row asks for them, placeholders as chips with their
 * picker above every text and beside the statement of a signature line, a font for selected words from the families the template reaches, a
 * visibility on every block that may also depend on a second guardian, and the station logo as a
 * picture. Until the server has named them, a part offers no block and a single column. The table of an invoice's
 * positions is offered only while the template draws invoices, the table of a loan's items only while it draws
 * rental agreements, and a signature line offers the signers the kind of
 * template takes.
 *
 * @param catalogue    what the station's letters can name and restrict blocks to
 * @param part         the part of the letter being written
 * @param conditionals how texts picked by a condition are put in and opened, or nothing where they are not
 */
export function letterBlockOptions(
    catalogue: LetterCatalogue, part: LetterPart, conditionals?: LetterConditionals): Partial<BlockEditorOptions> {
    const chipOf = (token: string) => placeholderContent(token, catalogue.labels.get(token) ?? token)
    const tools: FunctionalComponent<{insert: (content: Content) => void}> = props => h('div', {class: 'space-y-2'}, [
        h(PlaceholderPicker, {
            placeholders: catalogue.placeholders,
            legal: catalogue.legal,
            onPick: (choice: PlaceholderChoice) => props.insert(placeholderContent(choice.key, choice.label)),
        }),
        conditionals
            ? h(SecondaryButton, {
                icon: ['fas', 'code-branch'],
                'data-testid': 'letter-if-insert',
                onClick: () => conditionals.open(null, token => props.insert(chipOf(token))),
            }, () => conditionals.label)
            : null,
    ])
    tools.props = ['insert']
    const textTools: FunctionalComponent<{append: (key: string) => void}> = props => h(PlaceholderPopover, {
        placeholders: catalogue.placeholders,
        legal: catalogue.legal,
        onPick: (choice: PlaceholderChoice) => props.append(choice.key),
    })
    textTools.props = ['append']
    const rules = catalogue.parts.find(candidate => candidate.part === part)
    return {
        allowedKinds: (rules?.kinds ?? [])
            .filter(kind => catalogue.invoice || kind !== CellContentType.FINANCE_POSITIONS)
            .filter(kind => catalogue.rentalAgreement || kind !== CellContentType.LOAN_LINES),
        maxColumns: rules?.maxColumns ?? 1,
        tokens: placeholderTokens(catalogue.labels, conditionals ? (token, replace) => {
            const source = ifSourceOf(token)
            if (source !== null) conditionals.open(source, replace)
        } : undefined),
        markdownTools: tools,
        textTools,
        textFonts: catalogue.fonts,
        restrictable: catalogue.choices,
        guardianCondition: true,
        columnLines: true,
        verticalDivider: true,
        stationLogo: true,
        signers: catalogue.signers,
    }
}
