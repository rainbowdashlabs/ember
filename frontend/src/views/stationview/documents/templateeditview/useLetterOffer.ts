/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, shallowRef} from 'vue'
import {
    DocumentLanguage,
    type DocumentFontsResponse,
    type FontFamilyOption,
    type Placeholder,
    type PlaceholderCatalogueResponse,
    type TemplateFinanceKind,
} from '@/api/generated/schema'
import type {PlaceholderLabels} from '@/components/input/markdowneditor/placeholderChip'
import {providePlaceholderLabels} from '@/components/input/placeholdertext/placeholderLabelsContext'
import {provideFontSamples} from '@/composables/useFontSamples'
import {useEditorFonts} from '@/composables/useEditorFonts'
import {placeholdersOfTemplate} from './placeholderpicker/placeholderTree'
import {distinctLabels} from './placeholderpicker/distinctLabels'
import {placeholderLabels, providePlaceholderDates, type PlaceholderDates} from './placeholderpicker/placeholderDates'
import type {TemplateScreens} from '../templateScreens'

/** What decides, beside the owner, what a letter can name and which fonts are loaded for it. */
export interface LetterOfferOptions {
    /** The language the letter prints in, or null for the owner's. */
    language: () => DocumentLanguage | null
    /** Whether the values of an appointment are offered. */
    forAppointments: () => boolean
    /** Placeholders offered beside the owner's, such as the answers to a template's questions. */
    extra: () => Placeholder[]
    /** The font families the letter shows, whose files are loaded while the editor is open. */
    usedFamilies: () => readonly (string | null)[]
    /** Which finance document the letter draws, deciding between finance and member values; none where left out. */
    financeKind?: () => TemplateFinanceKind
}

/**
 * What a letter of an owner can name and print in, for the template editor and the editor of shared
 * headers and footers alike: the placeholders with their labels and date formats, the font families the
 * owner reaches and the default font, and what each part of a letter holds.
 *
 * <p>The font pickers below draw their samples through the owner's font source, which this provides, and
 * the files of the families the letter uses are loaded while the editor is open ({@link useEditorFonts}).
 * The template text inputs below get the labels their chips show. The placeholder pickers below get the date
 * formats and tokens of the catalogue, the owner's check of an
 * own format, and the language their examples are written in. The default font is named as the owner's
 * font list names it; where the list cannot be read, it goes unnamed.
 *
 * @param screens whose letter it is
 * @param options what else decides the offer
 */
export function useLetterOffer(screens: TemplateScreens, options: LetterOfferOptions) {
    const source = screens.source
    const offer = shallowRef<PlaceholderCatalogueResponse>({
        placeholders: [], dateFormats: [], dateTokens: [], letterParts: [], language: DocumentLanguage.DE, purposes: [],
    })
    const catalogue = computed<Placeholder[]>(() => distinctLabels([...offer.value.placeholders, ...options.extra()]))
    const placeholders = computed(() => placeholdersOfTemplate(catalogue.value, options.forAppointments(), options.financeKind?.()))
    const dataPlaceholders = computed(() => placeholdersOfTemplate(offer.value.placeholders, options.forAppointments(), options.financeKind?.()))
    const fontList = shallowRef<DocumentFontsResponse | null>(null)
    const fonts = computed<readonly FontFamilyOption[]>(() => fontList.value?.reachable ?? [])
    provideFontSamples(screens.fonts.sample)
    useEditorFonts(screens.fonts.file, () => fontList.value, options.usedFamilies)

    const dates = computed<PlaceholderDates>(() => {
        const language = options.language() ?? offer.value.language
        return {
            formats: offer.value.dateFormats,
            tokens: offer.value.dateTokens,
            language,
            check: (pattern, clock) => source.checkDateFormat({pattern, language, clock}),
        }
    })
    providePlaceholderDates(dates)

    const labels = computed<PlaceholderLabels>(() => placeholderLabels(catalogue.value, dates.value, offer.value.language))
    const catalogueRead = shallowRef(false)
    providePlaceholderLabels(computed(() => ({labels: labels.value, loaded: catalogueRead.value})))

    /** Reads the owner's catalogue and fonts; fonts that cannot be read leave the list empty. */
    async function load() {
        const [offered, reached] = await Promise.all([source.catalogue(), screens.fonts.list().catch(() => null)])
        offer.value = offered
        catalogueRead.value = true
        fontList.value = reached
    }

    return {
        placeholders,
        dataPlaceholders,
        labels,
        fonts,
        defaultFamily: computed(() => fontList.value?.defaultFamily ?? ''),
        letterParts: computed(() => offer.value.letterParts),
        purposes: computed(() => offer.value.purposes),
        load,
    }
}
