/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {defineComponent, nextTick, ref} from 'vue'
import {mount, type VueWrapper} from '@vue/test-utils'
import {useWizard, type Wizard, type WizardOptions} from './useWizard'
import {DRAFT_QUIET_MS} from '@/util/browserDrafts'

interface Answers {
    name: string
    sized: boolean
    sizes: string[]
}

const options = (draftKey: string | null = null): WizardOptions<Answers> => ({
    draftKey,
    initial: () => ({name: '', sized: false, sizes: []}),
    steps: [
        {id: 'name', label: 'Name', valid: a => a.name.trim() !== ''},
        {id: 'sizes', label: 'Größen', applies: a => a.sized, optional: true},
        {id: 'summary', label: 'Übersicht'},
    ],
})

const mounted: VueWrapper[] = []

function mountWizard(draftKey: string | null = null, prefill?: (wizard: Wizard<Answers>) => void): Wizard<Answers> {
    let wizard: Wizard<Answers> | undefined
    mounted.push(mount(defineComponent({
        setup() {
            wizard = useWizard(options(draftKey))
            prefill?.(wizard)
            return () => null
        },
    })))
    if (!wizard) throw new Error('wizard not set up')
    return wizard
}

/** Lets a change reach the watcher and the quiet period pass, so a draft is written. */
async function settle() {
    await nextTick()
    vi.advanceTimersByTime(DRAFT_QUIET_MS)
}

/** The draft a freshly opened wizard of that key offers. */
async function offeredFor(draftKey: string) {
    const wizard = mountWizard(draftKey)
    await nextTick()
    return wizard.pendingDraft.value
}

describe('useWizard', () => {
    beforeEach(() => {
        localStorage.clear()
        localStorage.setItem('storage_consent', 'accepted')
        vi.useFakeTimers()
    })

    afterEach(() => {
        mounted.splice(0).forEach(wrapper => wrapper.unmount())
        vi.useRealTimers()
    })

    it('leaves out a step with nothing to ask and counts only those that apply', () => {
        const wizard = mountWizard()

        expect(wizard.steps.value.map(s => s.id)).toEqual(['name', 'summary'])
        expect(wizard.total.value).toBe(2)

        wizard.answers.value.sized = true

        expect(wizard.steps.value.map(s => s.id)).toEqual(['name', 'sizes', 'summary'])
    })

    it('starts on a step that appears in front before the reader moved on, and not once they did', async () => {
        const offered = ref(false)
        let wizard: Wizard<Answers> | undefined
        mounted.push(mount(defineComponent({
            setup() {
                wizard = useWizard<Answers>({
                    initial: () => ({name: '', sized: false, sizes: []}),
                    steps: [
                        {id: 'template', label: 'Vorlage', applies: () => offered.value},
                        {id: 'name', label: 'Name'},
                        {id: 'summary', label: 'Übersicht'},
                    ],
                })
                return () => null
            },
        })))
        if (!wizard) throw new Error('wizard not set up')
        expect(wizard.current.value.id).toBe('name')

        offered.value = true
        await nextTick()
        expect(wizard.current.value.id).toBe('template')

        wizard.next()
        offered.value = false
        await nextTick()
        offered.value = true
        await nextTick()
        expect(wizard.current.value.id).toBe('name')
    })

    it('goes on only from a valid step and not past the last', () => {
        const wizard = mountWizard()

        wizard.next()
        expect(wizard.current.value.id).toBe('name')

        wizard.answers.value.name = 'Jacken'
        wizard.next()
        expect(wizard.current.value.id).toBe('summary')
        expect(wizard.isLast.value).toBe(true)

        wizard.next()
        expect(wizard.current.value.id).toBe('summary')
        wizard.back()
        expect(wizard.position.value).toBe(1)
        wizard.back()
        expect(wizard.position.value).toBe(1)
    })

    it('jumps only to steps already reached', () => {
        const wizard = mountWizard()

        wizard.goTo('summary')
        expect(wizard.current.value.id).toBe('name')

        wizard.answers.value.name = 'Jacken'
        wizard.next()
        wizard.goTo('name')
        expect(wizard.current.value.id).toBe('name')
        expect(wizard.visited('summary')).toBe(true)
        expect(wizard.visited('sizes')).toBe(false)
    })

    it('falls back to the step before when the current one stops applying', () => {
        const wizard = mountWizard()
        wizard.answers.value = {name: 'Jacken', sized: true, sizes: []}
        wizard.next()
        expect(wizard.current.value.id).toBe('sizes')

        wizard.answers.value.sized = false

        expect(wizard.current.value.id).toBe('name')
        wizard.next()
        expect(wizard.current.value.id).toBe('summary')
    })

    it('is complete only when every applying step is valid', () => {
        const wizard = mountWizard()
        expect(wizard.complete.value).toBe(false)

        wizard.answers.value.name = 'Jacken'

        expect(wizard.complete.value).toBe(true)
    })

    it('reads step texts that follow the answers', () => {
        const wizard = mountWizard()
        const step = {id: 'kind', label: (a: Answers) => (a.sized ? 'Größen' : 'Arten'), explanation: 'Fest'}

        expect(wizard.labelOf(step)).toBe('Arten')
        expect(wizard.titleOf(step)).toBe('Arten')
        expect(wizard.explanationOf(step)).toBe('Fest')
        expect(wizard.explanationOf({id: 'x', label: 'X'})).toBeNull()

        wizard.answers.value.sized = true

        expect(wizard.titleOf(step)).toBe('Größen')
        expect(wizard.titleOf({...step, title: 'Titel'})).toBe('Titel')
    })

    it('keeps changed answers once the changes pause and offers them again', async () => {
        const first = mountWizard('inventory:1')
        await nextTick()
        first.answers.value.name = 'Jacken'
        first.next()
        await nextTick()
        expect(localStorage.getItem('creation_wizard_drafts')).toBeNull()
        vi.advanceTimersByTime(DRAFT_QUIET_MS)

        const second = mountWizard('inventory:1')
        await nextTick()
        expect(second.pendingDraft.value).not.toBeNull()
        expect(second.answers.value.name).toBe('')

        second.resumeDraft()

        expect(second.pendingDraft.value).toBeNull()
        expect(second.answers.value.name).toBe('Jacken')
        expect(second.current.value.id).toBe('summary')
        expect(second.visited('name')).toBe(true)
    })

    it('hands the resumed answers to the wizard that keeps state of its own', async () => {
        const first = mountWizard('inventory:1')
        await nextTick()
        first.answers.value.name = 'Jacken'
        await settle()

        const resumed: string[] = []
        let wizard: Wizard<Answers> | undefined
        mounted.push(mount(defineComponent({
            setup() {
                wizard = useWizard({...options('inventory:1'), onResume: answers => {
                    resumed.push(answers.name)
                }})
                return () => null
            },
        })))
        await nextTick()
        wizard?.resumeDraft()

        expect(resumed).toEqual(['Jacken'])
    })

    it('writes a waiting draft when the wizard is left', async () => {
        const first = mountWizard('inventory:1')
        await nextTick()
        first.answers.value.name = 'Jacken'
        await nextTick()

        mounted.splice(0).forEach(wrapper => wrapper.unmount())

        expect((await offeredFor('inventory:1'))?.answers).toMatchObject({name: 'Jacken'})
    })

    it('forgets the draft once the answers are back at the start, and keeps none for another key', async () => {
        const first = mountWizard('inventory:1')
        await nextTick()
        first.answers.value.name = 'Jacken'
        await settle()
        expect(await offeredFor('inventory:2')).toBeNull()

        first.answers.value.name = ''
        await settle()

        expect(await offeredFor('inventory:1')).toBeNull()
    })

    it('does not take a prefill written before the draft was read for the reader\'s draft', async () => {
        const first = mountWizard('inventory:1')
        await nextTick()
        first.answers.value.name = 'Jacken'
        await settle()

        const second = mountWizard('inventory:1', wizard => {
            wizard.answers.value.name = 'Vorlage'
        })
        await settle()

        expect(second.pendingDraft.value?.answers).toMatchObject({name: 'Jacken'})
    })

    it('forgets the draft when started over', async () => {
        const first = mountWizard('inventory:1')
        await nextTick()
        first.answers.value.name = 'Jacken'
        await settle()

        const second = mountWizard('inventory:1')
        await nextTick()
        second.dropDraft()

        expect(second.pendingDraft.value).toBeNull()
        expect(await offeredFor('inventory:1')).toBeNull()
    })

    it('keeps no draft once the thing is created, even when the answers change after', async () => {
        const wizard = mountWizard('inventory:1')
        await nextTick()
        wizard.answers.value.name = 'Jacken'
        await nextTick()

        wizard.finish()
        wizard.answers.value.name = 'Hosen'
        await settle()
        mounted.splice(0).forEach(wrapper => wrapper.unmount())

        expect(await offeredFor('inventory:1')).toBeNull()
    })

    it('keeps nothing without a draft key', async () => {
        const wizard = mountWizard()
        await nextTick()
        wizard.answers.value.name = 'Jacken'
        await settle()

        expect(localStorage.getItem('creation_wizard_drafts')).toBeNull()
        wizard.resumeDraft()
        wizard.dropDraft()
        wizard.finish()
        expect(wizard.answers.value.name).toBe('Jacken')
    })

    it('does not overwrite an offered draft before it is resumed or dropped', async () => {
        const first = mountWizard('inventory:1')
        await nextTick()
        first.answers.value.name = 'Jacken'
        await settle()

        const second = mountWizard('inventory:1')
        await nextTick()
        second.answers.value.name = 'Hosen'
        await settle()

        const third = mountWizard('inventory:1')
        await nextTick()
        third.resumeDraft()
        expect(third.answers.value.name).toBe('Jacken')
    })
})
