/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {ref} from 'vue'
import {FederationStatus, ShareScope} from '@/api/generated/schema'
import {useEventFederationShare} from './useEventFederationShare'
import {eventFederationPort, templateFederationPort} from './eventOwnerPorts'

const api = vi.hoisted(() => ({
    federation: {listPartners: vi.fn()},
    federationGroups: {overview: vi.fn()},
    events: {
        getFederationShare: vi.fn(),
        setFederationShare: vi.fn(),
        removeFederationShare: vi.fn(),
        getPartnerPlaces: vi.fn(),
        setPartnerPlaces: vi.fn(),
        getTemplateFederationShare: vi.fn(),
        setTemplateFederationShare: vi.fn(),
        removeTemplateFederationShare: vi.fn(),
    },
}))
vi.mock('@/api', () => api)

/**
 * The share of an event and of an event template with partner stations. Only an event hands
 * partners places, so a template's share never asks for or writes any.
 */
describe('useEventFederationShare', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        api.federation.listPartners.mockResolvedValue([])
        api.events.getFederationShare.mockResolvedValue({shared: true, scope: ShareScope.SPECIFIC, partnerIds: [4]})
        api.events.getPartnerPlaces.mockResolvedValue([{partnerId: 4, partnerConfirms: true, slotBudget: 2}])
        api.events.getTemplateFederationShare.mockResolvedValue({shared: true, scope: ShareScope.SPECIFIC, partnerIds: [6]})
    })

    it('keeps the event share and its partner places as they were', async () => {
        const share = useEventFederationShare(ref(true))

        await share.load(eventFederationPort(12))
        await share.save(eventFederationPort(12))

        expect(api.events.getFederationShare).toHaveBeenCalledWith(12)
        expect(api.events.setFederationShare).toHaveBeenCalledWith(12, ShareScope.SPECIFIC, [4], [])
        expect(api.events.setPartnerPlaces).toHaveBeenCalledWith(12, 4, 2, true)
    })

    /** Places go with the share: only a partner the saved share covers has anything to arrange. */
    it('writes places only for the partners the share covers', async () => {
        api.events.getPartnerPlaces.mockResolvedValue([
            {partnerId: 4, partnerConfirms: true, slotBudget: 2},
            {partnerId: 5, partnerConfirms: true, slotBudget: null},
        ])
        const share = useEventFederationShare(ref(true))
        await share.load(eventFederationPort(12))

        await share.save(eventFederationPort(12))
        expect(api.events.setPartnerPlaces).toHaveBeenCalledTimes(1)
        expect(api.events.setPartnerPlaces).toHaveBeenCalledWith(12, 4, 2, true)

        vi.clearAllMocks()
        share.state.federationScope = ShareScope.ALL_PARTNERS
        await share.save(eventFederationPort(12))
        expect(api.events.setPartnerPlaces).toHaveBeenCalledTimes(2)
        expect(api.events.setPartnerPlaces).toHaveBeenCalledWith(12, 5, null, true)

        vi.clearAllMocks()
        share.state.federationShared = false
        await share.save(eventFederationPort(12))
        expect(api.events.removeFederationShare).toHaveBeenCalledWith(12)
        expect(api.events.setPartnerPlaces).not.toHaveBeenCalled()
    })

    /** A form left at "not shared" would stop the sharing on the next save, so a failed read fails the load. */
    it('fails the load where the share cannot be read', async () => {
        api.events.getFederationShare.mockRejectedValue({response: {status: 500, data: {}}})
        const share = useEventFederationShare(ref(true))

        await expect(share.load(eventFederationPort(12))).rejects.toBeDefined()
        expect(api.events.removeFederationShare).not.toHaveBeenCalled()
    })

    it('reads and writes a template share through the template routes, without places', async () => {
        const share = useEventFederationShare(ref(true))

        await share.load(templateFederationPort(31))
        expect(share.state.federationPartnerIds).toEqual([6])
        await share.save(templateFederationPort(31))

        expect(api.events.getTemplateFederationShare).toHaveBeenCalledWith(31)
        expect(api.events.setTemplateFederationShare).toHaveBeenCalledWith(31, ShareScope.SPECIFIC, [6], [])
        expect(api.events.getPartnerPlaces).not.toHaveBeenCalled()
        expect(api.events.setPartnerPlaces).not.toHaveBeenCalled()
        expect(api.events.setFederationShare).not.toHaveBeenCalled()
    })

    it('writes the chosen federation groups with the partners', async () => {
        api.events.getFederationShare.mockResolvedValue({shared: true, scope: ShareScope.SPECIFIC, partnerIds: [], groupUids: ['g-north']})
        const share = useEventFederationShare(ref(true))

        await share.load(eventFederationPort(12))
        await share.save(eventFederationPort(12))

        expect(api.events.setFederationShare).toHaveBeenCalledWith(12, ShareScope.SPECIFIC, [], ['g-north'])
    })

    /** A group reaches whoever it holds, so a partner it holds is covered and its places are written. */
    it('writes places for a partner a chosen group holds', async () => {
        api.federation.listPartners.mockResolvedValue([
            {partner: {id: 5, status: FederationStatus.ACTIVE}, partnerStationName: 'Wache 5', groups: [{uid: 'g-north', name: 'Nord'}]},
        ])
        api.events.getFederationShare.mockResolvedValue({shared: true, scope: ShareScope.SPECIFIC, partnerIds: [], groupUids: ['g-north']})
        api.events.getPartnerPlaces.mockResolvedValue([{partnerId: 5, partnerConfirms: false, slotBudget: 3}])
        const share = useEventFederationShare(ref(true))

        await share.load(eventFederationPort(12))
        await share.save(eventFederationPort(12))

        expect(api.events.setPartnerPlaces).toHaveBeenCalledWith(12, 5, 3, false)
    })

    it('takes over the groups of a template the station is still in, counting the others as dropped', async () => {
        api.federationGroups.overview.mockResolvedValue({groups: [{uid: 'g-north'}], waiting: []})
        api.events.getTemplateFederationShare.mockResolvedValue({
            shared: true, scope: ShareScope.SPECIFIC, partnerIds: [], groupUids: ['g-north', 'g-left'],
        })
        const share = useEventFederationShare(ref(true))

        expect(await share.takeFrom(templateFederationPort(31))).toEqual({skipped: false, droppedPartners: 1})
        expect(share.state.federationGroupUids).toEqual(['g-north'])
        expect(share.state.federationShared).toBe(true)
    })

    it('takes a template share away when it is switched off', async () => {
        const share = useEventFederationShare(ref(true))
        await share.load(templateFederationPort(31))

        share.state.federationShared = false
        await share.save(templateFederationPort(31))

        expect(api.events.removeTemplateFederationShare).toHaveBeenCalledWith(31)
    })

    it('leaves a template share alone for somebody who may not federate', async () => {
        const share = useEventFederationShare(ref(false))

        await share.load(templateFederationPort(31))
        await share.save(templateFederationPort(31))

        expect(api.events.getTemplateFederationShare).not.toHaveBeenCalled()
        expect(api.events.setTemplateFederationShare).not.toHaveBeenCalled()
        expect(api.events.removeTemplateFederationShare).not.toHaveBeenCalled()
    })

    it('takes a template share over for an event, keeping only known partners', async () => {
        api.federation.listPartners.mockResolvedValue([{partner: {id: 6, status: FederationStatus.ACTIVE}, partnerStationName: 'Wache 6'}])
        api.events.getTemplateFederationShare.mockResolvedValue({shared: true, scope: ShareScope.SPECIFIC, partnerIds: [6, 7]})
        const share = useEventFederationShare(ref(true))

        const taken = await share.takeFrom(templateFederationPort(31))

        expect(taken).toEqual({skipped: false, droppedPartners: 1})
        expect(share.state.federationShared).toBe(true)
        expect(share.state.federationPartnerIds).toEqual([6])
    })

    it('shares nothing where none of the chosen partners is left', async () => {
        api.events.getTemplateFederationShare.mockResolvedValue({shared: true, scope: ShareScope.SPECIFIC, partnerIds: [7]})
        api.federation.listPartners.mockResolvedValue([{partner: {id: 6, status: FederationStatus.ACTIVE}, partnerStationName: 'Wache 6'}])
        const share = useEventFederationShare(ref(true))

        await share.takeFrom(templateFederationPort(31))

        expect(share.state.federationShared).toBe(false)
    })

    it('drops and counts a partner that is not active, the way the picker leaves it out', async () => {
        api.federation.listPartners.mockResolvedValue([
            {partner: {id: 6, status: FederationStatus.ACTIVE}, partnerStationName: 'Wache 6'},
            {partner: {id: 7, status: FederationStatus.SUSPENDED}, partnerStationName: 'Wache 7'},
        ])
        api.events.getTemplateFederationShare.mockResolvedValue({shared: true, scope: ShareScope.SPECIFIC, partnerIds: [6, 7]})
        const share = useEventFederationShare(ref(true))

        expect(await share.takeFrom(templateFederationPort(31))).toEqual({skipped: false, droppedPartners: 1})
        expect(share.state.federationPartnerIds).toEqual([6])
    })

    it('shares nothing where only partners that are not active were chosen', async () => {
        api.federation.listPartners.mockResolvedValue([
            {partner: {id: 7, status: FederationStatus.PENDING}, partnerStationName: 'Wache 7'},
        ])
        api.events.getTemplateFederationShare.mockResolvedValue({shared: true, scope: ShareScope.SPECIFIC, partnerIds: [7]})
        const share = useEventFederationShare(ref(true))

        expect(await share.takeFrom(templateFederationPort(31))).toEqual({skipped: false, droppedPartners: 1})
        expect(share.state.federationShared).toBe(false)
    })

    it('reports a shared template as skipped for somebody who may not federate, changing nothing', async () => {
        const share = useEventFederationShare(ref(false))

        expect(await share.takeFrom(templateFederationPort(31))).toEqual({skipped: true, droppedPartners: 0})
        expect(share.state.federationShared).toBe(false)
        expect(api.federation.listPartners).not.toHaveBeenCalled()
    })

    it('reports nothing skipped where the template shares nothing', async () => {
        api.events.getTemplateFederationShare.mockResolvedValue({shared: false, scope: null, partnerIds: null})
        const share = useEventFederationShare(ref(false))

        expect(await share.takeFrom(templateFederationPort(31))).toEqual({skipped: false, droppedPartners: 0})
    })
})
