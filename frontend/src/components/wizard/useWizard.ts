/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, onMounted, onUnmounted, ref, watch, type ComputedRef, type Ref} from 'vue'
import {createDraftStore, quietWriter, type StoredDraft} from '@/util/browserDrafts'

/** A text of a step, fixed or following the answers so far, such as what a chosen kind rules out. */
export type WizardStepText<A> = string | ((answers: A) => string)

/** One question of a creation wizard. */
export interface WizardStep<A> {
    /** Stable name of the step, which is also the name of the slot that draws it. */
    id: string
    /** The step's name in the step bar and the summary. */
    label: WizardStepText<A>
    /** The heading of the step; its label where there is none. */
    title?: WizardStepText<A>
    /** What the step asks, in a sentence or two, shown below the heading. */
    explanation?: WizardStepText<A>
    /** Whether the step has anything to ask given the answers so far. A step without is left out, not shown empty. */
    applies?: (answers: A) => boolean
    /** Whether the answers this step asks are complete enough to go on. */
    valid?: (answers: A) => boolean
    /** Whether the step may be left as it is, which the wizard shows. */
    optional?: boolean
}

/** How a creation wizard is set up. */
export interface WizardOptions<A> {
    /** Every step in order, the summary last. */
    steps: WizardStep<A>[]
    /**
     * The answers of a wizard nobody has started yet. Whatever the opening page already knows (a template, a
     * place in the setup) belongs in here rather than being written into the answers afterwards, so it is
     * neither taken for the reader's own draft nor kept over it.
     */
    initial: () => A
    /**
     * Where unfinished answers are kept in this browser, or null to keep none. The key holds the wizard and the
     * station, so a draft is offered again only for the same kind of thing in the same station.
     */
    draftKey?: string | null
    /**
     * Runs once a draft is resumed, with the answers it brought back, for a wizard that keeps part of its
     * state outside the answers and has to fill that in again.
     */
    onResume?: (answers: A) => void | Promise<void>
}

/** What is kept of an unfinished wizard. */
interface WizardDraftContent {
    answers: unknown
    stepId: string
    visited: string[]
}

/** A draft that was found in this browser and has not been resumed or dropped yet. */
export type PendingWizardDraft = StoredDraft<WizardDraftContent>

/**
 * Unfinished creation wizards, kept in this browser for two weeks, ten at most. Nothing of them reaches the
 * server before the thing is created.
 */
const wizardDrafts = createDraftStore<WizardDraftContent>({
    storageKey: 'creation_wizard_drafts',
    lifetimeMs: 14 * 24 * 60 * 60 * 1000,
    maxDrafts: 10,
})

/** The state of one creation wizard, as {@link useWizard} returns it. */
export interface Wizard<A> {
    answers: Ref<A>
    /** The steps that apply given the answers so far, in order. */
    steps: ComputedRef<WizardStep<A>[]>
    current: ComputedRef<WizardStep<A>>
    /** The current step, counted from one. */
    position: ComputedRef<number>
    total: ComputedRef<number>
    isLast: ComputedRef<boolean>
    canGoOn: ComputedRef<boolean>
    /** Whether every step that applies is answered well enough to create the thing. */
    complete: ComputedRef<boolean>
    /** A draft found in this browser, offered before the first step until it is resumed or dropped. */
    pendingDraft: Ref<PendingWizardDraft | null>
    /** Whether the step has been reached before, which is when the step bar may jump to it. */
    visited(stepId: string): boolean
    /** The step's name for the answers so far. */
    labelOf(step: WizardStep<A>): string
    /** The step's heading for the answers so far, its name where it has none. */
    titleOf(step: WizardStep<A>): string
    /** What the step asks for the answers so far, or null. */
    explanationOf(step: WizardStep<A>): string | null
    next(): void
    back(): void
    goTo(stepId: string): void
    resumeDraft(): void
    dropDraft(): void
    /** Forgets the draft once the thing is created, and keeps none from then on. */
    finish(): void
}

/**
 * The steps, answers and browser draft of a creation wizard.
 *
 * <p>Which steps there are follows from the answers: a step whose {@link WizardStep.applies} turns false
 * drops out of the bar and the count, and a wizard standing on it falls back to the step before. A step
 * that appears in front while the reader is still on the first step becomes the first step. Going on
 * needs the current step to be valid; the step bar jumps only to steps already reached.
 *
 * <p>The draft is read once the page is in the browser, so the server-drawn page and the first browser
 * frame agree; nothing is kept before it was read. While a found draft is offered nothing is kept, so the
 * offer cannot be overwritten by the empty wizard behind it. Answers back at the initial ones forget the
 * draft rather than keep an emptied one. A draft is written once the changes pause, and a write still
 * waiting when the wizard is left is written then. Once the thing is created nothing is kept any more, so
 * a wizard still open after a part failed cannot offer to create the thing a second time.
 */
export function useWizard<A extends object>(options: WizardOptions<A>): Wizard<A> {
    const first = options.steps[0]
    if (!first) throw new Error('A wizard needs at least one step')
    const draftKey = options.draftKey ?? null
    const initialJson = JSON.stringify(options.initial())
    const answers = ref(options.initial()) as Ref<A>
    const steps = computed(() => options.steps.filter(step => step.applies?.(answers.value) ?? true))
    const currentId = ref(steps.value[0]?.id ?? first.id)
    const visitedIds = ref<string[]>([currentId.value])
    const pendingDraft = ref<PendingWizardDraft | null>(null)
    let draftRead = false
    let finished = false

    const index = computed(() => {
        const found = steps.value.findIndex(step => step.id === currentId.value)
        if (found >= 0) return found
        const order = options.steps.map(step => step.id)
        const wanted = order.indexOf(currentId.value)
        const before = steps.value.filter(step => order.indexOf(step.id) < wanted)
        return Math.max(0, before.length - 1)
    })
    const current = computed(() => steps.value[index.value] ?? first)
    const position = computed(() => index.value + 1)
    const total = computed(() => steps.value.length)
    const isLast = computed(() => index.value === steps.value.length - 1)
    const canGoOn = computed(() => current.value.valid?.(answers.value) ?? true)
    const complete = computed(() => steps.value.every(step => step.valid?.(answers.value) ?? true))

    /**
     * Follows the first step while the reader has not moved on yet. Which steps there are can depend on data
     * that arrives after the wizard is set up, such as templates to start from; a step that appears before the
     * one the wizard opened on is then where it starts.
     */
    watch(() => steps.value[0]?.id, firstId => {
        if (!firstId || visitedIds.value.length !== 1 || firstId === currentId.value) return
        currentId.value = firstId
        visitedIds.value = [firstId]
    })

    function moveTo(stepId: string) {
        currentId.value = stepId
        if (!visitedIds.value.includes(stepId)) visitedIds.value = [...visitedIds.value, stepId]
    }

    function next() {
        const following = steps.value[index.value + 1]
        if (!canGoOn.value || !following) return
        moveTo(following.id)
    }

    function back() {
        const previous = steps.value[index.value - 1]
        if (previous) moveTo(previous.id)
    }

    function visited(stepId: string) {
        return visitedIds.value.includes(stepId)
    }

    function textOf(text: WizardStepText<A>): string {
        return typeof text === 'function' ? text(answers.value) : text
    }

    function labelOf(step: WizardStep<A>) {
        return textOf(step.label)
    }

    function titleOf(step: WizardStep<A>) {
        return textOf(step.title ?? step.label)
    }

    function explanationOf(step: WizardStep<A>) {
        return step.explanation === undefined ? null : textOf(step.explanation)
    }

    function goTo(stepId: string) {
        if (!visited(stepId) || !steps.value.some(step => step.id === stepId)) return
        moveTo(stepId)
    }

    function resumeDraft() {
        const draft = pendingDraft.value
        if (!draft) return
        pendingDraft.value = null
        answers.value = {...options.initial(), ...(draft.answers as Partial<A>)}
        visitedIds.value = draft.visited.length > 0 ? draft.visited : [currentId.value]
        currentId.value = draft.stepId
        void options.onResume?.(answers.value)
    }

    function dropDraft() {
        pendingDraft.value = null
        if (draftKey) wizardDrafts.clear(draftKey)
    }

    function write() {
        if (!draftKey || finished || pendingDraft.value) return
        if (JSON.stringify(answers.value) === initialJson) wizardDrafts.clear(draftKey)
        else wizardDrafts.save(draftKey, {answers: answers.value, stepId: currentId.value, visited: visitedIds.value})
    }

    const writer = quietWriter(write)

    function finish() {
        finished = true
        writer.cancel()
        if (draftKey) wizardDrafts.clear(draftKey)
    }

    onMounted(() => {
        if (draftKey) pendingDraft.value = wizardDrafts.read(draftKey)
        draftRead = true
    })
    onUnmounted(() => writer.flush())
    watch([answers, currentId], () => {
        if (draftKey && draftRead && !finished) writer.schedule()
    }, {deep: true})

    return {
        answers, steps, current, position, total, isLast, canGoOn, complete, pendingDraft,
        visited, labelOf, titleOf, explanationOf, next, back, goTo, resumeDraft, dropDraft, finish,
    }
}
