/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {test, expect, stationOf} from './fixtures/auth'

test.describe('Addresses from before the organisation rename', () => {
    test('the server answers an old address with a permanent redirect to the new one', async ({page}) => {
        const answer = await page.request.get('/helpcenter/station/events/upcoming?tab=2#top', {maxRedirects: 0})
        expect(answer.status()).toBe(301)
        expect(answer.headers()['location']).toMatch(/\/helpcenter\/org\/events\/upcoming\?tab=2$/)
    })

    test('an old link from a mail opens the same page of the same organisation', async ({memberPage: page}) => {
        await page.goto('/org/dashboard/overview')
        await expect(page).toHaveURL(/[?&]org=/)
        const station = await stationOf(page)
        expect(station).toBeTruthy()
        await page.goto(`/station/events/upcoming?station=${station}`)
        await expect(page).toHaveURL(new RegExp(`/org/events/upcoming\\?org=${station}`))
    })
})
