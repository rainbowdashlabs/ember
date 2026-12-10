/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {apiHeaders, expect, test} from './fixtures/auth'

/**
 * A station shows its rental inside a frame on its own website. An embedded page leaves out `X-Frame-Options`, which
 * knows no list of sites, and names who may frame it in its `frame-ancestors`: this site, and the sites the station
 * allows once its rental is open.
 *
 * <p>No demo station can send mail, and a rental opens only for a station that can, so the stories here see a closed
 * rental, which allows this site alone. The sites a station allows are read into the policy by the page server's
 * lookup, which its own tests cover with an allowlist.
 */
test.describe('Rental embed', () => {
    test('an embedded rental page names who may frame it and is drawn without the station shell', async ({managerPage: page}) => {
        const stationUid = (await apiHeaders(page))['X-Station-Id']
        expect(stationUid, 'the manager works at a station').toBeTruthy()

        for (const path of [`/embed/station/${stationUid}/rental`, `/embed/station/${stationUid}/rental/manage/abc`]) {
            const framed = await page.request.get(path)
            expect(framed.headers()['content-security-policy'], `${path} names who may frame it`)
                .toMatch(/frame-ancestors 'self'$/)
            expect(framed.headers()['x-frame-options'], `${path} sends no header that would refuse every site`)
                .toBeUndefined()
            expect(framed.headers()['referrer-policy'], `${path} leaves no referrer`).toBe('no-referrer')
        }

        const ordinary = await page.request.get(`/public/station/${stationUid}/rental`)
        expect(ordinary.headers()['x-frame-options'], 'the full public page stays framed by this site only').toBe('SAMEORIGIN')

        await page.goto(`/embed/station/${stationUid}/rental`)
        await expect(page.getByTestId('embed-shell'), 'the page is drawn in the bare frame layout').toBeVisible()
        await expect(page.locator('aside'), 'without the sidebar of the station shell').toHaveCount(0)
    })
})
