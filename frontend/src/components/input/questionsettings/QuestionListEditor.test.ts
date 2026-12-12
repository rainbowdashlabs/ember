/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {defineComponent, h, ref} from 'vue'
import {createI18n} from 'vue-i18n'
import {describe, expect, it} from 'vitest'
import {FieldType} from '@/api/generated/schema'
import SaveButton from '@/components/button/SaveButton.vue'
import QuestionListEditor from './QuestionListEditor.vue'
import {blankQuestion, questionCoreOf, questionDraftOf, type QuestionDraft} from './questionDraft'

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

/** A list holding its questions and drawing each row as a button that renames or removes it. */
function editor(start: QuestionDraft[]) {
    const fields = ref(start)
    const deleted: number[] = []
    const wrapper = mount(defineComponent({
        setup: () => () => h(QuestionListEditor<QuestionDraft>, {
            modelValue: fields.value,
            'onUpdate:modelValue': (next: QuestionDraft[]) => { fields.value = next },
            onDelete: (index: number) => deleted.push(index),
            title: 'Fragen', hint: '', emptyText: 'Keine', addLabel: 'Neu', saveLabel: 'Speichern',
            create: blankQuestion, saveFields: async () => {}, rowTestId: 'row',
        }, {
            row: ({field, update, remove}: {field: QuestionDraft, update: (field: QuestionDraft) => void, remove: () => void}) => [
                h('button', {class: 'rename', onClick: () => update({...field, name: `${field.name}!`})}, field.name),
                h('button', {class: 'remove', onClick: remove}),
            ],
        }),
    }), {global: {plugins: [i18n]}})
    return {wrapper, fields, deleted}
}

/** The list of questions the waiting list and the rental edit alike. */
describe('QuestionListEditor', () => {
    it('adds a question as the feature starts one, and changes a row through the slot', async () => {
        const {wrapper, fields} = editor([{...blankQuestion(), id: 1, name: 'Anschrift'}])

        await wrapper.find('[data-testid="question-list-add"]').trigger('click')
        expect(fields.value.map(field => field.id)).toEqual([1, null])

        await wrapper.find('.rename').trigger('click')
        expect(fields.value[0]?.name).toBe('Anschrift!')
    })

    it('hands a removal to the feature and saves only while every question has a name', async () => {
        const {wrapper, deleted} = editor([{...blankQuestion(), id: 1, name: 'Anschrift'}, blankQuestion()])

        await wrapper.findAll('.remove')[1]!.trigger('click')
        expect(deleted).toEqual([1])
        expect(wrapper.findComponent(SaveButton).props('disabled')).toBe(true)
    })
})

describe('questionDraft', () => {
    it('reads a stored question and writes its trimmed core, answers only for a choice', () => {
        const draft = questionDraftOf({id: 4, name: ' Größe ', fieldType: FieldType.CHOICE, required: true, config: {options: ['S', ' ', 'M']}})

        expect(questionCoreOf(draft)).toEqual({name: 'Größe', fieldType: FieldType.CHOICE, required: true, options: ['S', 'M']})
        expect(questionCoreOf({...draft, fieldType: FieldType.TEXT}).options).toBeNull()
    })
})
