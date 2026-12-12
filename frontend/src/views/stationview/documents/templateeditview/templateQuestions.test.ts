/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {DateKind, DocumentTemplateKind, PdfFieldKind, PlaceholderCategory, TemplateQuestionKind} from '@/api/generated/schema'
import {NO_LIMITS} from '@/components/documents/questionLimits'
import {emptyDraft, type TemplateDraft} from './templateDraft'
import {newField} from './pdfFields'
import {answerPlaceholders, keyFromLabel, limitsFor, namedAnswers, newQuestion, unusedQuestions} from './templateQuestions'

/** The questions of a template: their names, and their answers as placeholders the picker offers. */
describe('template questions', () => {
    it('name a question after its label, umlauts written out, counted on where the name is taken', () => {
        expect(keyFromLabel('Datum der Änderung', [])).toBe('datum_der_aenderung')
        expect(keyFromLabel('Straße', ['strasse'])).toBe('strasse_2')
        expect(keyFromLabel('  ', [])).toBe('abfrage')
        expect(keyFromLabel('', ['abfrage', 'abfrage_2'])).toBe('abfrage_3')
    })

    it('start a new question empty under a free name', () => {
        const first = newQuestion(TemplateQuestionKind.CHECK, [])

        expect(first).toEqual({key: 'abfrage', label: '', kind: TemplateQuestionKind.CHECK, suggestion: '', required: false, limits: NO_LIMITS})
        expect(newQuestion(TemplateQuestionKind.TEXT, [first]).key).toBe('abfrage_2')
    })

    it('start a choice with one entry to write and every other kind without limits', () => {
        expect(limitsFor(TemplateQuestionKind.CHOICE).choices).toEqual([''])
        expect(limitsFor(TemplateQuestionKind.DATE)).toEqual(NO_LIMITS)
    })

    it('offer each answer below the questions, a date with the date formats, and none still without a label', () => {
        const offered = answerPlaceholders([
            {key: 'am', label: 'Ausgetreten am', kind: TemplateQuestionKind.DATE, suggestion: '', required: false, limits: NO_LIMITS},
            {key: 'grund', label: 'Grund', kind: TemplateQuestionKind.TEXT, suggestion: '', required: false, limits: NO_LIMITS},
            {key: 'leer', label: '', kind: TemplateQuestionKind.TEXT, suggestion: '', required: false, limits: NO_LIMITS},
        ], 'Abfragen')

        expect(offered.map(placeholder => placeholder.key)).toEqual(['ask.am', 'ask.grund'])
        expect(offered[0]).toMatchObject({
            category: PlaceholderCategory.QUESTION,
            path: ['Abfragen', 'Ausgetreten am'],
            dateKind: DateKind.DATE,
        })
        expect(offered[1]?.dateKind).toBeNull()
    })

    it('offer the choices of a choice question as the values a check can compare with, and none for other kinds', () => {
        const offered = answerPlaceholders([
            {key: 'size', label: 'Größe', kind: TemplateQuestionKind.CHOICE, suggestion: '', required: false,
                limits: {...NO_LIMITS, choices: ['S', 'M', 'L']}},
            {key: 'grund', label: 'Grund', kind: TemplateQuestionKind.TEXT, suggestion: '', required: false, limits: NO_LIMITS},
        ], 'Abfragen')

        expect(offered[0]?.values).toEqual(['S', 'M', 'L'])
        expect(offered[1]?.values).toEqual([])
    })

    it('count an answer as named in every text of a template, within functions, conditions and with formats', () => {
        const ask = (key: string) => ({...newQuestion(TemplateQuestionKind.TEXT, []), key, label: key})
        const draft: TemplateDraft = {
            ...emptyDraft(DocumentTemplateKind.PDF),
            titlePattern: 'Antrag {{ask.titel}}',
            fileNamePattern: '{{join("-", member.lastName, ask.datei|long)}}',
            body: [{cells: [{content: '{{coalesce(ask.brief, station.city)}}', config: {statement: 'Ich {{ask.erklaerung}}'}}]}] as unknown as TemplateDraft['body'],
            fields: [{
                ...newField(PdfFieldKind.TEXT, 1, {transform: [1, 0, 0, -1, 0, 842], width: 595, height: 842}, []),
                text: '{{ask.feld}}',
                statement: '{{ask.aussage}}',
            }],
            formBindings: [
                {fieldName: 'f', text: '{{ ask.bindung }}', checkCondition: null},
                {fieldName: 'g', text: '', checkCondition: 'ask.bedingung|lang == "ja" && "ask.frei" != ""'},
            ],
            questions: ['titel', 'datei', 'brief', 'erklaerung', 'feld', 'aussage', 'bindung', 'vorschlag', 'selbst', 'frei', 'ort_2', 'bedingung']
                .map(ask),
        }
        draft.questions[0] = {...draft.questions[0]!, suggestion: '{{ask.vorschlag}}'}
        draft.questions[8] = {...draft.questions[8]!, suggestion: '{{ask.selbst}}'}
        draft.questions.push({...ask('ort'), suggestion: ''})
        draft.titlePattern += ' {{ask.ort_2}} {{xask.ort}}'

        expect(namedAnswers(draft)).toEqual([true, true, true, true, true, true, true, true, false, false, true, true, false])
        expect(unusedQuestions(draft).map(question => question.key)).toEqual(['selbst', 'frei', 'ort'])
    })
})
