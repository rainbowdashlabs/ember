/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, beforeEach, describe, expect, it} from 'vitest'
import {defineComponent, h, nextTick} from 'vue'
import {enableAutoUnmount, mount} from '@vue/test-utils'
import CreationWizardFrame from './CreationWizardFrame.vue'
import WizardSummary from './WizardSummary.vue'
import {useWizard, type Wizard} from './useWizard'

interface Answers {
    name: string
}

function mountFrame(draftKey: string | null = null, props: Record<string, unknown> = {}) {
    let wizard: Wizard<Answers> | undefined
    const Host = defineComponent({
        emits: ['cancel', 'finish'],
        setup(_, {emit}) {
            const own = useWizard<Answers>({
                draftKey,
                initial: () => ({name: ''}),
                steps: [
                    {id: 'name', label: 'Name', title: 'Wie heißt es?', explanation: 'Der Name steht überall.', valid: a => a.name !== ''},
                    {id: 'note', label: 'Notiz', optional: true},
                    {id: 'summary', label: 'Übersicht'},
                ],
            })
            wizard = own
            return () => h(CreationWizardFrame<Answers>, {
                wizard: own,
                ...props,
                onCancel: () => emit('cancel'),
                onFinish: () => emit('finish'),
            }, {
                name: () => h('p', {'data-testid': 'name-step'}, 'Namensfeld'),
                note: () => h('p', 'Notizfeld'),
                summary: () => h(WizardSummary, {
                    rows: [
                        {stepId: 'name', label: 'Name', value: own.answers.value.name},
                        {stepId: 'note', label: 'Notiz', value: null},
                        {stepId: 'name', id: 'length', label: 'Länge', value: null},
                    ],
                    onEdit: (id: string) => own.goTo(id),
                }, {
                    'value-length': ({row}: {row: {label: string}}) => h('strong', {'data-testid': 'own-display'}, `${row.label}: ${own.answers.value.name.length}`),
                }),
            })
        },
    })
    const wrapper = mount(Host, {attachTo: document.body})
    if (!wizard) throw new Error('wizard not set up')
    return {wrapper, wizard}
}

describe('CreationWizardFrame', () => {
    enableAutoUnmount(afterEach)

    beforeEach(() => {
        localStorage.clear()
        localStorage.setItem('storage_consent', 'accepted')
    })

    it('shows where the reader stands, the heading and what the step asks', () => {
        const {wrapper} = mountFrame()

        expect(wrapper.get('[data-testid="wizard-progress"]').text()).toBe('Schritt 1 von 3')
        expect(wrapper.get('[data-testid="wizard-step-title"]').text()).toBe('Wie heißt es?')
        expect(wrapper.text()).toContain('Der Name steht überall.')
        expect(wrapper.find('[data-testid="name-step"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="wizard-optional"]').exists()).toBe(false)
    })

    it('offers cancelling on the first step and going on once it is valid', async () => {
        const {wrapper, wizard} = mountFrame()

        await wrapper.get('[data-testid="wizard-cancel"]').trigger('click')
        expect(wrapper.emitted('cancel')).toHaveLength(1)
        expect(wrapper.get('[data-testid="wizard-next"]').attributes('disabled')).toBeDefined()

        wizard.answers.value.name = 'Jacken'
        await nextTick()
        await wrapper.get('[data-testid="wizard-next"]').trigger('click')

        expect(wrapper.get('[data-testid="wizard-step-title"]').text()).toBe('Notiz')
        expect(wrapper.find('[data-testid="wizard-optional"]').exists()).toBe(true)
        expect(document.activeElement).toBe(wrapper.get('[data-testid="wizard-step-title"]').element)

        await wrapper.get('[data-testid="wizard-back"]').trigger('click')
        expect(wrapper.get('[data-testid="wizard-step-title"]').text()).toBe('Wie heißt es?')
    })

    it('finishes from the summary, which leads back to a step', async () => {
        const {wrapper, wizard} = mountFrame(null, {finishLabel: 'Inventar erstellen'})
        wizard.answers.value.name = 'Jacken'
        wizard.next()
        wizard.next()
        await nextTick()

        expect(wrapper.get('[data-testid="wizard-summary-name"]').text()).toContain('Jacken')
        expect(wrapper.get('[data-testid="wizard-summary-note"]').text()).toContain('Nicht angegeben')
        const finish = wrapper.get('[data-testid="wizard-finish"]')
        expect(finish.text()).toBe('Inventar erstellen')
        await finish.trigger('click')
        expect(wrapper.emitted('finish')).toHaveLength(1)

        await wrapper.get('[data-testid="wizard-summary-name"] button').trigger('click')
        expect(wrapper.get('[data-testid="wizard-step-title"]').text()).toBe('Wie heißt es?')
    })

    it('holds finishing, going back and the step bar while busy', async () => {
        const {wrapper, wizard} = mountFrame(null, {busy: true})
        wizard.answers.value.name = 'Jacken'
        wizard.next()
        wizard.next()
        await nextTick()

        expect(wrapper.get('[data-testid="wizard-finish"]').text()).toBe('Erstellen')
        expect(wrapper.get('[data-testid="wizard-finish"]').attributes('disabled')).toBeDefined()
        expect(wrapper.get('[data-testid="wizard-back"]').attributes('disabled')).toBeDefined()
        await wrapper.findAll('[role="button"]').at(0)?.trigger('click')
        expect(wizard.current.value.id).toBe('summary')
    })

    it('shows an answer through the display a wizard gives it', async () => {
        const {wrapper, wizard} = mountFrame()
        wizard.answers.value.name = 'Jacken'
        wizard.next()
        wizard.next()
        await nextTick()

        expect(wrapper.get('[data-testid="own-display"]').text()).toBe('Länge: 6')
        expect(wrapper.get('[data-testid="wizard-summary-note"]').text()).toContain('Nicht angegeben')
    })

    it('jumps through the step bar only to steps already reached', async () => {
        const {wrapper, wizard} = mountFrame()
        const bar = () => wrapper.findAll('[role="button"]')

        await bar().at(2)?.trigger('click')
        expect(wizard.current.value.id).toBe('name')

        wizard.answers.value.name = 'Jacken'
        wizard.next()
        await nextTick()
        await bar().at(0)?.trigger('click')
        expect(wizard.current.value.id).toBe('name')
    })

    it('offers a draft before the steps and continues or starts over', async () => {
        const first = mountFrame('test:1')
        await nextTick()
        first.wizard.answers.value.name = 'Jacken'
        await nextTick()
        first.wrapper.unmount()

        const second = mountFrame('test:1')
        await nextTick()
        expect(second.wrapper.find('[data-testid="wizard-draft"]').exists()).toBe(true)
        expect(second.wrapper.find('[data-testid="name-step"]').exists()).toBe(false)
        await second.wrapper.get('[data-testid="wizard-draft-resume"]').trigger('click')
        expect(second.wizard.answers.value.name).toBe('Jacken')
        second.wrapper.unmount()

        const third = mountFrame('test:1')
        await nextTick()
        await third.wrapper.get('[data-testid="wizard-draft-restart"]').trigger('click')
        expect(third.wizard.answers.value.name).toBe('')
        expect(third.wrapper.find('[data-testid="name-step"]').exists()).toBe(true)
    })
})
