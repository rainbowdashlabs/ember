/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, ref, shallowRef, watch, type Ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {documents, stationMembers} from '@/api'
import {audienceLists} from '@/components/documents/generation'
import type {
    DocumentTemplateKind,
    DocumentTemplateResponse,
    LetterEdgeResponse,
    MemberGroup,
    MemberWithName,
    UserTag,
} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {describeFailure, type Failure} from '@/util/failure'
import {draftOf, emptyDraft, requestOf, withDefaultEdges, type TemplateDraft} from './templateDraft'
import {templateFamilies} from './letterFonts'
import {answerPlaceholders} from './templateQuestions'
import {useLetterOffer} from './useLetterOffer'
import type {TemplateScreens} from '../templateScreens'

/** The lists of a station a template's audience, its blocks and its preview choose from. */
interface StationChoices {
    groups: MemberGroup[]
    tags: UserTag[]
    members: MemberWithName[]
    documentTags: string[]
}

/** No lists, which is what an association has. */
function noChoices(): StationChoices {
    return {groups: [], tags: [], members: [], documentTags: []}
}

/**
 * The station's lists, each read where the reader may and left empty where not: they only make
 * choosing easier and are no reason to keep anybody from writing a template.
 */
async function stationChoices(): Promise<StationChoices> {
    const [lists, members, documentTags] = await Promise.all([
        audienceLists(),
        stationMembers.listMembers().catch(() => []),
        documents.listTags().catch(() => []),
    ])
    return {...lists, members: members.filter(member => !member.formerAt), documentTags}
}

/**
 * One template in the editor: the draft being written, what the owner's templates can name, the font
 * families they reach and the default font a text naming none prints in, the lists the audience and the
 * preview choose from, and for a PDF template the PDF it fills.
 *
 * <p>What the template can name and print in comes from {@link useLetterOffer}: the font files of the
 * families the letter or the PDF's text fields use are loaded while the editor is open, and the date
 * examples are written in the template's language, or the owner's until the template names one.
 *
 * <p>The shared headers and footers the template may print are read with it; a new letter starts with
 * the owner's standard variants, where one is set, and on the owner's page for new templates: its margins,
 * spacing, text size and fonts. A list that cannot be read leaves the choice empty and shows why; a page that
 * cannot be read leaves the fixed defaults.
 *
 * <p>An association has no members, groups or document tags of its own, so its lists stay empty; its
 * stations choose the audience of its templates themselves.
 *
 * <p>The values of an appointment are offered only while the template is for appointments, since only
 * a document generated for an appointment fills them. The answers to the template's own questions are
 * offered beside the owner's values, everywhere but in a question's suggestion, which is filled before
 * anybody answers.
 *
 * <p>A new PDF of a PDF template becomes the template's current version and only that: the fields in
 * the draft stay as they are, saved or not, to be checked over the new pages.
 *
 * @param templateId the template being changed, or null for a new one
 * @param newKind    what a new template is made of
 * @param screens    whose template it is
 */
export function useTemplateEditor(
    templateId: Ref<number | null>, newKind: Ref<DocumentTemplateKind>, screens: TemplateScreens) {
    const {t} = useI18n()
    const source = screens.source
    const draft = ref<TemplateDraft>(emptyDraft(newKind.value))
    const saved = ref<DocumentTemplateResponse | null>(null)
    const pdf = shallowRef<Blob | null>(null)
    const answers = computed(() => answerPlaceholders(draft.value.questions, t('documentTemplates.questions.category')))
    const choices = shallowRef<StationChoices>(noChoices())
    const edges = shallowRef<LetterEdgeResponse[]>([])
    const edgesFailure = shallowRef<Failure | null>(null)
    const offer = useLetterOffer(screens, {
        language: () => draft.value.language,
        forAppointments: () => draft.value.forAppointments,
        extra: () => answers.value,
        usedFamilies: () => templateFamilies(draft.value),
        financeKind: () => draft.value.financeKind,
    })

    /** What a letter's blocks can name, set words in and be restricted to. */
    const letterCatalogue = computed(() => ({
        placeholders: offer.placeholders.value,
        labels: offer.labels.value,
        choices: {groups: choices.value.groups, tags: choices.value.tags},
        fonts: offer.fonts.value,
        parts: offer.letterParts.value,
    }))

    const loader = useAsyncLoader(async () => {
        const id = templateId.value
        edgesFailure.value = null
        const [, lists, listed, template, startPage] = await Promise.all([
            offer.load(),
            screens.hasMembers ? stationChoices() : Promise.resolve(noChoices()),
            screens.edges.list().catch((error: unknown) => {
                edgesFailure.value = describeFailure(error, t)
                return []
            }),
            id === null ? Promise.resolve(null) : source.get(id),
            id === null ? screens.pageDefaults.get().then(kept => kept.page).catch(() => null) : Promise.resolve(null),
        ])
        choices.value = lists
        edges.value = listed
        if (!template) {
            const page = startPage ?? draft.value.page
            draft.value = withDefaultEdges({...draft.value, page}, listed)
            return
        }
        saved.value = template
        draft.value = draftOf(template)
    })

    const saving = useAsyncAction(async () => {
        const request = requestOf(draft.value)
        const written = saved.value
            ? await source.update(saved.value.id, request)
            : await source.create(request)
        saved.value = written
        draft.value = draftOf(written)
        return written
    })

    const uploading = useAsyncAction(async (file: File) => {
        if (!saved.value) return null
        saved.value = await source.uploadPdf(saved.value.id, file)
        return saved.value
    })

    const pdfLoader = useAsyncAction(async (id: number) => {
        pdf.value = await source.templatePdf(id)
    })

    watch(() => saved.value?.pdf?.id ?? null, original => {
        pdf.value = null
        if (original !== null && saved.value) void pdfLoader.run(saved.value.id)
    })

    const archiving = useAsyncAction(async (archived: boolean) => {
        if (!saved.value) return null
        const written = archived
            ? await source.archive(saved.value.id)
            : await source.restore(saved.value.id)
        saved.value = written
        return written
    })

    /** Adds a variant written from the editor to the ones the template may print. */
    function edgeCreated(edge: LetterEdgeResponse) {
        edges.value = [...edges.value, edge]
    }

    return {
        draft,
        edges,
        edgesFailure,
        edgeCreated,
        saved,
        pdf,
        pdfLoader,
        uploading,
        placeholders: offer.placeholders,
        dataPlaceholders: offer.dataPlaceholders,
        labels: offer.labels,
        purposes: offer.purposes,
        letterCatalogue,
        groups: computed(() => choices.value.groups),
        tags: computed(() => choices.value.tags),
        members: computed(() => choices.value.members),
        documentTags: computed(() => choices.value.documentTags),
        fonts: offer.fonts,
        defaultFamily: offer.defaultFamily,
        loader,
        saving,
        archiving,
    }
}
