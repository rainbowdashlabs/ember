/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, ref} from 'vue'
import {NO_DIFFICULTY} from '@/components/quiz/difficultyRange'
import {useI18n} from 'vue-i18n'
import {ai, quiz, util} from '@/api'
import {ensureAiCredentials, loadAiCredentials} from '@/util/aiCredentials'
import {
    QuizQuestionSource,
    QuizQuestionType,
    type CatalogMetadata,
    type CatalogTransfer,
    type CatalogTransferCategory,
    type CatalogTransferProblem,
    type DifficultyRange,
} from '@/api/generated/schema'
import {createQuizCsvMapping, type ImportDraft} from '../csvimportview/quizCsvImport'
import {NO_METADATA, isCatalogFile, toTransfer, usedCategories} from './catalogImport'
import {describeFailure, type Failure} from '@/util/failure'
import {useTableFile} from '@/composables/useTableFile'
import {sheetAsFile, SPREADSHEET_SEPARATOR} from '@/util/tableFile'

export type ImportStep = 'source' | 'mapping' | 'preview' | 'done'

/**
 * Drives the import of a catalog file or a sheet, into a new catalog or an existing one.
 *
 * <p>A sheet is read by the backend into the same shape a catalog file has, which is why both
 * sources land in one preview and leave through one commit. Nothing is written until that commit,
 * so every correction made on screen is a correction to what will be created.
 */
export function useCatalogImport(catalogId: () => number | null) {
    const {t} = useI18n()

    const appending = computed(() => catalogId() !== null)

    const step = ref<ImportStep>('source')
    const loading = ref(false)

    /**
     * What the reader can see for themselves: a file that is not a catalog, a column left unmapped,
     * nothing ticked. None of it is a fault in Ember and none of it is offered as one to report.
     */
    const error = ref('')

    /** What went wrong on the way to the server, described, where the reader could not have known. */
    const failure = ref<Failure | null>(null)
    const problems = ref<CatalogTransferProblem[]>([])

    const file = ref<File | null>(null)
    const separator = ref(',')
    const headers = ref<string[]>([])
    const sheetText = ref('')
    const mapping = ref(createQuizCsvMapping([]))

    const drafts = ref<ImportDraft[]>([])

    /**
     * Where the server keeps the pictures of an uploaded archive until the import picks them up.
     * Null for a sheet, a plain JSON file and an archive without pictures.
     */
    const stagingId = ref<string | null>(null)
    const stagedPictures = ref<string[]>([])
    const categories = ref<CatalogTransferCategory[]>([])

    const catalogName = ref('')
    const catalogDescription = ref('')
    const trainingEnabled = ref(false)
    const catalogMetadata = ref<CatalogMetadata>(NO_METADATA)
    const catalogAiDifficulty = ref<DifficultyRange>(NO_DIFFICULTY)

    const generateWrongAnswers = ref(false)
    const wrongAnswerCount = ref(3)
    const aiPrompt = ref('')
    const aiStatus = ref('')

    const hasAiKey = ref(false)
    loadAiCredentials().then(credentials => hasAiKey.value = credentials.available).catch(() => {})
    const isSheet = computed(() => !!file.value && !isCatalogFile(file.value.name))
    const table = useTableFile()
    const includedCount = computed(() => drafts.value.filter(draft => draft.included).length)

    async function loadCatalogName() {
        const id = catalogId()
        if (id === null) return
        catalogName.value = (await quiz.getCatalog(id)).name
    }

    function fail(cause: unknown) {
        const rejected = (cause as {response?: {data?: {problems?: CatalogTransferProblem[]}}})?.response?.data?.problems
        if (Array.isArray(rejected) && rejected.length > 0) {
            problems.value = rejected
            error.value = t('quiz.catalogs.importRejected')
            return
        }
        failure.value = describeFailure(cause, t)
    }

    function clear() {
        error.value = ''
        failure.value = null
    }

    async function selectFile(picked: File) {
        file.value = picked
        forgetStaging()
        clear()
        table.clear()
        problems.value = []
        if (isCatalogFile(picked.name)) return
        loading.value = true
        try {
            await table.load(picked)
        } catch (cause) {
            file.value = null
            fail(cause)
        } finally {
            loading.value = false
        }
    }

    function loadFromFile(transfer: CatalogTransfer) {
        categories.value = transfer.categories ?? []
        drafts.value = (transfer.questions ?? []).map(question => ({
            question,
            rawAnswer: '',
            answerSeparator: ';',
            included: true,
        }))
        if (appending.value) return
        catalogName.value = transfer.catalog?.name ?? ''
        catalogDescription.value = transfer.catalog?.description ?? ''
        trainingEnabled.value = transfer.catalog?.trainingEnabled ?? false
        catalogMetadata.value = transfer.catalog?.metadata ?? NO_METADATA
        catalogAiDifficulty.value = transfer.catalog?.aiDifficulty ?? NO_DIFFICULTY
    }

    async function advanceFromSource() {
        if (!file.value) return
        loading.value = true
        clear()
        try {
            if (!isSheet.value) {
                const staged = await quiz.stageCatalogFile(file.value)
                stagingId.value = staged.stagingId
                stagedPictures.value = staged.pictures
                loadFromFile(staged.catalog)
                step.value = 'preview'
                return
            }
            const spreadsheet = table.spreadsheet.value
            const sheetSeparator = spreadsheet ? SPREADSHEET_SEPARATOR : separator.value
            sheetText.value = spreadsheet ? table.csv.value : await file.value.text()
            const sheetFile = spreadsheet ? sheetAsFile(file.value, sheetText.value) : file.value
            headers.value = (await util.parseCsv(sheetFile, sheetSeparator)).headers
            mapping.value = {...createQuizCsvMapping(headers.value), separator: sheetSeparator}
            step.value = 'mapping'
        } catch (cause) {
            fail(cause)
        } finally {
            loading.value = false
        }
    }

    async function advanceFromMapping() {
        if (!mapping.value.questionColumn) {
            error.value = t('quiz.csv.questionColumnRequired')
            return
        }
        loading.value = true
        clear()
        try {
            const draft = await quiz.draftFromCsv(sheetText.value, mapping.value)
            categories.value = draft.categories
            drafts.value = draft.questions.map(entry => ({...entry, included: true}))
            if (!appending.value && !catalogName.value) {
                catalogName.value = file.value?.name.replace(/\.[^.]+$/, '') ?? ''
            }
            step.value = 'preview'
            await generateMissingAnswers()
        } catch (cause) {
            fail(cause)
        } finally {
            loading.value = false
        }
    }

    /**
     * Fills the wrong answers in before the preview rather than after the import, so what the model
     * invented is looked at and corrected on screen instead of landing unseen in the catalog. A question that
     * received answers is imported as an unchecked AI question.
     */
    async function generateMissingAnswers() {
        if (!generateWrongAnswers.value) return
        const {provider, model, available} = await ensureAiCredentials()
        if (!available) return
        const catalogContext = t('quiz.csv.aiCatalogContext', {name: catalogName.value})
        const context = aiPrompt.value ? `${aiPrompt.value}\n${catalogContext}` : catalogContext
        const targets = drafts.value.filter(
            draft => draft.question.quizQuestionType === QuizQuestionType.MULTIPLE_CHOICE,
        )

        for (const [index, draft] of targets.entries()) {
            aiStatus.value = `${t('quiz.csv.generatingAnswers')} (${index + 1}/${targets.length})`
            try {
                const config = draft.question.config as {options?: {text: string; correct: boolean}[]}
                const options = config.options ?? []
                const wrongAnswers = await ai.generate({
                    provider,
                    model: model || null,
                    question: `${context}\n\n${draft.question.title}`,
                    correctAnswer: options
                        .filter(option => option.correct)
                        .map(option => option.text)
                        .join(', '),
                    count: wrongAnswerCount.value,
                })
                for (const wrong of wrongAnswers) options.push({text: wrong, correct: false})
                config.options = options
                if (wrongAnswers.length > 0) draft.question.source = QuizQuestionSource.AI_GENERATED
            } catch {
                continue
            }
        }
        aiStatus.value = ''
    }

    async function commit() {
        const included = drafts.value.filter(draft => draft.included)
        if (included.length === 0) {
            error.value = t('quiz.csv.noQuestionsSelected')
            return
        }
        if (!appending.value && !catalogName.value.trim()) {
            error.value = t('quiz.catalogs.nameRequired')
            return
        }
        loading.value = true
        clear()
        problems.value = []
        try {
            const transfer = toTransfer(
                {
                    name: catalogName.value.trim(),
                    description: catalogDescription.value,
                    trainingEnabled: trainingEnabled.value,
                    metadata: catalogMetadata.value,
                    aiDifficulty: catalogAiDifficulty.value,
                },
                usedCategories(categories.value, included),
                included,
            )
            const id = catalogId()
            const staging = isSheet.value ? null : stagingId.value
            if (id !== null) await quiz.appendToCatalog(id, transfer, staging)
            else await quiz.importCatalog(transfer, staging)
            step.value = 'done'
        } catch (cause) {
            fail(cause)
        } finally {
            loading.value = false
        }
    }

    function goBack() {
        if (step.value === 'preview') step.value = isSheet.value ? 'mapping' : 'source'
        else if (step.value === 'mapping') step.value = 'source'
    }

    function forgetStaging() {
        stagingId.value = null
        stagedPictures.value = []
    }

    function startOver() {
        file.value = null
        forgetStaging()
        drafts.value = []
        categories.value = []
        problems.value = []
        clear()
        step.value = 'source'
    }

    return {
        appending,
        step,
        loading,
        error,
        failure,
        problems,
        file,
        separator,
        headers,
        mapping,
        drafts,
        categories,
        stagingId,
        stagedPictures,
        catalogName,
        catalogDescription,
        trainingEnabled,
        generateWrongAnswers,
        wrongAnswerCount,
        aiPrompt,
        aiStatus,
        hasAiKey,
        isSheet,
        spreadsheet: table.spreadsheet,
        sheetNames: table.sheetNames,
        sheetName: table.sheetName,
        includedCount,
        loadCatalogName,
        selectFile,
        advanceFromSource,
        advanceFromMapping,
        commit,
        goBack,
        startOver,
    }
}
