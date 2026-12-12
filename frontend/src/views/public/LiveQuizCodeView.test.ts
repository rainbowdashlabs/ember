/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import LiveQuizCodeView from './LiveQuizCodeView.vue'

const router = vi.hoisted(() => ({push: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('vue-router', () => ({useRouter: () => router}))
vi.mock('./SharedLinkShell.vue', () => ({default: {template: '<div><slot/></div>'}}))

/** A typed code leads to the quiz's own page, read in capitals and without spaces. */
describe('LiveQuizCodeView', () => {
    it('opens the quiz of the typed code', async () => {
        const view = mount(LiveQuizCodeView)

        await view.find('input[data-testid="live-code-input"], [data-testid="live-code-input"] input').setValue(' abc 234 ')
        await view.find('form').trigger('submit')

        expect(router.push).toHaveBeenCalledWith({name: 'shared-live-quiz', params: {code: 'ABC234'}})
    })
})
