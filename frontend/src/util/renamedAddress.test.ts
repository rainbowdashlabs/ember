/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {renamedAddress} from './renamedAddress'

describe('an address from before the rename', () => {
    it('leads to the organisation area with the rest of the path, the query and the fragment', () => {
        expect(renamedAddress('/station/events/7?tab=signups#top')).toBe('/org/events/7?tab=signups#top')
        expect(renamedAddress('/station')).toBe('/org')
    })

    it('leads the settings of the public site from federation to pages', () => {
        expect(renamedAddress('/org/federate/settings?org=s1')).toBe('/org/pages/settings?org=s1')
        expect(renamedAddress('/station/federate/settings?station=s1')).toBe('/org/pages/settings?org=s1')
        expect(renamedAddress('/helpcenter/org/federate/settings')).toBe('/helpcenter/org/pages/settings')
        expect(renamedAddress('/org/federate/groups')).toBeNull()
    })

    it('names the organisation as org instead of station', () => {
        expect(renamedAddress('/station/events/7?station=s1&tab=2')).toBe('/org/events/7?tab=2&org=s1')
        expect(renamedAddress('/org/dashboard/overview?station=s1')).toBe('/org/dashboard/overview?org=s1')
    })

    it('keeps an org the address names already', () => {
        expect(renamedAddress('/org/news?station=s1&org=s2')).toBe('/org/news?org=s2')
    })

    it('moves the help centre, the public pages, the picker and the cross-organisation dashboard', () => {
        expect(renamedAddress('/helpcenter/station/events/upcoming')).toBe('/helpcenter/org/events/upcoming')
        expect(renamedAddress('/public/station/musterstadt/blog/3')).toBe('/public/org/musterstadt/blog/3')
        expect(renamedAddress('/station-select?redirect=%2Forg%2Fnews')).toBe('/org-select?redirect=%2Forg%2Fnews')
        expect(renamedAddress('/cross-station')).toBe('/cross-org')
    })
})

describe('a current address', () => {
    it('stays as it is', () => {
        expect(renamedAddress('/org/events/7?org=s1')).toBeNull()
        expect(renamedAddress('/stations')).toBeNull()
        expect(renamedAddress('/helpcenter/organisation')).toBeNull()
    })

    it('keeps a station parameter outside the organisation area, where it means something else', () => {
        expect(renamedAddress('/discovery?station=s1')).toBeNull()
    })
})
