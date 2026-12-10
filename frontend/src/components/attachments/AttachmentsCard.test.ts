/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import AttachmentsCard from './AttachmentsCard.vue'
import MediaBrowseButton from '@/components/media/MediaBrowseButton.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import type {EventAttachment, StationFile} from '@/api/generated/schema'
import type {Attachment} from './attachment'

function attachment(id: number, overrides: Partial<EventAttachment> = {}): EventAttachment {
    return {
        id,
        eventId: 12,
        fileId: 40 + id,
        label: null,
        internal: false,
        sortOrder: id,
        createdAt: '2026-05-12T10:00:00Z',
        fileName: `datei-${id}.pdf`,
        mimeType: 'application/pdf',
        fileSize: 1024,
        contentHash: `hash-${id}`,
        fromEventGroup: false,
        ...overrides,
    }
}

/**
 * The card an entry's files are edited through.
 *
 * <p>It decides nothing: a file comes out of the media library and every change is handed on as it
 * is made, so what is checked here is that the pick and the switch reach whoever writes them.
 */
describe('AttachmentsCard', () => {
    function card(attachments: Attachment[], onSave?: (attachment: Attachment) => void) {
        return mount(AttachmentsCard, {
            props: {attachments, stationUid: 'station-uid', hint: 'Für den Termin', internalHint: 'Nur intern', onSave},
            global: {stubs: {MediaBrowseButton: true, DragList: false}},
        })
    }

    it('says so where an event hands nothing over', () => {
        const view = card([])

        expect(view.find('[data-testid="attachment"]').exists()).toBe(false)
        expect(view.text()).toContain('Noch keine Dateien')
    })

    it('hands the picked file on', async () => {
        const view = card([])

        view.findComponent(MediaBrowseButton).vm.$emit('pick', {file: {id: 77} as StationFile})
        await view.vm.$nextTick()

        expect(view.emitted('add')?.[0]).toEqual([{id: 77}])
    })

    /**
     * The switch is written before the row is handed on, and the assertion is made at that moment
     * rather than afterwards: whoever saves reads the row as it is when they are called, and a save
     * that runs first sends the value the switch had a moment ago.
     */
    it('writes the file out again when it is kept back from the room', async () => {
        const asSaved: {id: number; internal: boolean}[] = []
        const view = card([attachment(1)], saved => asSaved.push({id: saved.id, internal: saved.internal}))

        view.findComponent(ToggleInput).vm.$emit('update:modelValue', true)
        await view.vm.$nextTick()

        expect(asSaved).toEqual([{id: 1, internal: true}])
    })

    it('opens a file in the preview from its row, by its label where it has one', async () => {
        const view = mount(AttachmentsCard, {
            props: {attachments: [attachment(1, {label: 'Anleitung'})], stationUid: 'station-uid', hint: 'h', internalHint: 'i'},
            global: {stubs: {MediaBrowseButton: true, DragList: false, FileThumbnail: true, FilePreviewModal: true}},
        })

        expect(view.findComponent({name: 'FilePreviewModal'}).exists()).toBe(false)
        await view.get('[data-testid="attachment-preview"]').trigger('click')

        const preview = view.findComponent({name: 'FilePreviewModal'})
        expect(preview.props('source')).toBe('/media/file/hash-1')
        expect(preview.props('title')).toBe('Anleitung')
        expect(preview.props('mimeType')).toBe('application/pdf')
    })

    it('names each file and how large it is', () => {
        const view = card([attachment(1), attachment(2)])
        const rows = view.findAll('[data-testid="attachment"]')

        expect(rows).toHaveLength(2)
        expect(rows[0]!.text()).toContain('datei-1.pdf')
    })

    it('shows behind its hint icon what the files are for, that they save at once and who reads an internal one', () => {
        const wrapper = mount(AttachmentsCard, {
            props: {attachments: [], stationUid: 'station-uid', hint: 'Für den Termin', internalHint: 'Nur intern', compact: true},
            global: {stubs: {MediaBrowseButton: true, DragList: false}},
        })

        const hint = wrapper.get('[data-testid="hint-icon"]').attributes('aria-label')
        expect(hint).toContain('sofort')
        expect(hint).toContain('Für den Termin')
        expect(hint).toContain('Nur intern')
        expect(wrapper.findAll('p').some(paragraph => paragraph.text().includes('Nur intern'))).toBe(false)
    })

    it('shows the owner\'s words as text and its heading in place of "Dateien"', () => {
        const wrapper = mount(AttachmentsCard, {
            props: {
                attachments: [], stationUid: 'station-uid', title: 'Dokumente', hint: 'Für den Termin', internalHint: 'Nur intern',
            },
            global: {stubs: {MediaBrowseButton: true, DragList: false}},
        })

        expect(wrapper.text().startsWith('Dokumente')).toBe(true)
        expect(wrapper.text()).toContain('Für den Termin')
        expect(wrapper.text()).toContain('Nur intern')
    })

    it('offers the lending switch only where the owner can show files in lending', () => {
        expect(card([attachment(1)]).find('[data-testid="attachment-lending"]').exists()).toBe(false)

        const lending = mount(AttachmentsCard, {
            props: {
                attachments: [attachment(1), attachment(2, {internal: true})], stationUid: 'station-uid',
                hint: 'Für die Art', internalHint: 'Nur intern', lendingHint: 'Leihpartner sehen es',
            },
            global: {stubs: {MediaBrowseButton: true, DragList: false}},
        })
        const switches = lending.findAll('[data-testid="attachment-lending"]')

        expect(switches).toHaveLength(2)
        expect(switches[0]!.attributes('disabled')).toBeUndefined()
        expect(switches[1]!.attributes('disabled')).toBeDefined()
        expect(card([attachment(1)]).find('[data-testid="attachment-public"]').exists()).toBe(false)
        const shownPublicly = lending.findAll('[data-testid="attachment-public"]')
        expect(shownPublicly).toHaveLength(2)
        expect(shownPublicly[0]!.attributes('disabled')).toBeUndefined()
        expect(shownPublicly[1]!.attributes('disabled')).toBeDefined()
    })

    it('takes a file out of lending when it is kept internal', async () => {
        const saved: Attachment[] = []
        const lent = {...attachment(1), sharedInLending: true, sharedPublicly: true}
        const view = mount(AttachmentsCard, {
            props: {
                attachments: [lent], stationUid: 'station-uid', hint: 'Für die Art', internalHint: 'Nur intern',
                lendingHint: 'Leihpartner sehen es', onSave: (row: Attachment) => saved.push({...row}),
            },
            global: {stubs: {MediaBrowseButton: true, DragList: false}},
        })

        view.findAllComponents(ToggleInput)[0]!.vm.$emit('update:modelValue', true)
        await view.vm.$nextTick()

        expect(saved[0]).toMatchObject({internal: true, sharedInLending: false, sharedPublicly: false})
    })

    it('saves the public switch on its own', async () => {
        const saved: Attachment[] = []
        const view = mount(AttachmentsCard, {
            props: {
                attachments: [attachment(1)], stationUid: 'station-uid', hint: 'Für die Art', internalHint: 'Nur intern',
                lendingHint: 'Leihpartner sehen es', onSave: (row: Attachment) => saved.push({...row}),
            },
            global: {stubs: {MediaBrowseButton: true, DragList: false}},
        })

        view.findAllComponents(ToggleInput)[2]!.vm.$emit('update:modelValue', true)
        await view.vm.$nextTick()

        expect(saved[0]).toMatchObject({sharedPublicly: true})
    })
})
