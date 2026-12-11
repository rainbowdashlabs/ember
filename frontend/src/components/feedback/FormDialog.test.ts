/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it, vi} from 'vitest'
import {defineComponent, nextTick, ref} from 'vue'
import {flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import FormDialog from './FormDialog.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import {useDialogForm} from '@/composables/useDialogForm'

const ModalStub = defineComponent({
    name: 'Modal',
    props: {modelValue: Boolean},
    template: '<div v-if="modelValue"><slot/></div>',
})

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}})

function dialog(props: Record<string, unknown>) {
    return mount(FormDialog, {
        props: {modelValue: true, title: 'Betrag ändern', ...props},
        slots: {default: '<input data-testid="field">'},
        global: {stubs: {Modal: ModalStub}, plugins: [i18n()]},
    })
}

/**
 * One dialog skeleton for taking a few values: its heading, its fields, and an action that waits while it runs or
 * while the caller holds it back.
 *
 * @vitest-environment happy-dom
 */
describe('FormDialog', () => {
    it('shows the fields under the heading and hands the action to the caller', async () => {
        const wrapper = dialog({submitTestid: 'save'})

        expect(wrapper.text()).toContain('Betrag ändern')
        expect(wrapper.find('[data-testid="field"]').exists()).toBe(true)
        await wrapper.get('[data-testid="save"]').trigger('click')
        expect(wrapper.emitted('submit')).toHaveLength(1)
    })

    it('holds the action back while it runs or while the caller holds it back, and wears red for a danger', () => {
        const held = (props: Record<string, unknown>) =>
            dialog({...props, submitTestid: 'save'}).get('[data-testid="save"]').attributes('disabled')
        expect(held({})).toBeUndefined()
        expect(held({running: true})).toBeDefined()
        expect(held({disabled: true})).toBeDefined()
        expect(dialog({}).findComponent(PrimaryButton).exists()).toBe(true)
        expect(dialog({danger: true}).findComponent(ErrorButton).exists()).toBe(true)
    })

    it('leaves the body out until what it works on is there', () => {
        expect(dialog({ready: false}).find('[data-testid="field"]').exists()).toBe(false)
    })
})

/**
 * A dialog form clears what an earlier attempt left on every opening, closes once its action worked and then runs
 * what follows, and stays open where its action holds back.
 *
 * @vitest-environment happy-dom
 */
describe('useDialogForm', () => {
    function form(action: () => Promise<unknown>) {
        const open = ref(false)
        const reset = vi.fn()
        const after = vi.fn()
        const host = mount(defineComponent({
            setup: () => ({attempt: useDialogForm(open, reset, action, after)}),
            template: '<div/>',
        }), {global: {plugins: [i18n()]}})
        return {open, reset, after, attempt: (host.vm as unknown as {attempt: ReturnType<typeof useDialogForm>}).attempt}
    }

    it('fills the fields afresh on every opening', async () => {
        const {open, reset} = form(async () => undefined)

        open.value = true
        await nextTick()
        open.value = false
        await nextTick()
        open.value = true
        await nextTick()
        expect(reset).toHaveBeenCalledTimes(2)
    })

    it('closes and runs what follows once the action worked', async () => {
        const {open, after, attempt} = form(async () => undefined)
        open.value = true
        await nextTick()

        await attempt.run()
        await flushPromises()
        expect(open.value).toBe(false)
        expect(after).toHaveBeenCalledOnce()
    })

    it('stays open where the action holds back or fails', async () => {
        const held = form(async () => false)
        held.open.value = true
        await nextTick()
        await held.attempt.run()
        expect(held.open.value).toBe(true)
        expect(held.after).not.toHaveBeenCalled()

        const failing = form(async () => {
            throw new Error('nope')
        })
        failing.open.value = true
        await nextTick()
        await failing.attempt.run()
        expect(failing.open.value).toBe(true)
        expect(failing.attempt.failure.value).not.toBeNull()
    })
})
