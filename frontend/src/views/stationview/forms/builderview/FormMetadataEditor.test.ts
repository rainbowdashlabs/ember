/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import {FormPurpose, FormVisibility} from '@/api/generated/schema'
import FormMetadataEditor from './FormMetadataEditor.vue'

/** The period of a form keeps its length when only its start is moved, in the builder and the wizard alike. */
describe('FormMetadataEditor', () => {
    it('moves the end along with a moved start', async () => {
        const wrapper = mount(FormMetadataEditor, {
            props: {
                purpose: FormPurpose.INTERNAL, title: '', description: '', shuffleQuestions: false, allowEdit: true, forced: false,
                visibility: FormVisibility.PUBLIC, startAt: '2027-03-01T10:00', endAt: '2027-03-01T12:00',
                'onUpdate:startAt': (value: string) => wrapper.setProps({startAt: value}),
                'onUpdate:endAt': (value: string) => wrapper.setProps({endAt: value}),
            },
            global: {stubs: {MarkdownEditor: true}},
        })

        await wrapper.findAll('[data-moment] input').at(0)?.setValue('2027-03-05')

        expect(wrapper.props('startAt')).toBe('2027-03-05T10:00')
        expect(wrapper.props('endAt')).toBe('2027-03-05T12:00')
    })
})
