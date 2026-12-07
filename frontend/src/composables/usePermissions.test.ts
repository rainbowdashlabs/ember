/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, describe, expect, it} from 'vitest'
import {StationPermission} from '@/api/generated/schema'
import {createSessionInfo} from '@/test/mocks/factories'
import {sessionWriter} from '@/util/sessionState'
import {actingStationState} from '@/util/actingStationState'
import {usePermissions} from './usePermissions'

function signedIn(permissions: string[], managedEventCategoryIds: number[] = []) {
    sessionWriter().setInfo(createSessionInfo({permissions, managedEventCategoryIds}))
    return usePermissions()
}

/**
 * Who runs an appointment or an event group: whoever holds the station-wide right, and the managers of the
 * category it is filed under.
 */
describe('usePermissions for appointments', () => {
    afterEach(() => {
        actingStationState().release('test')
        sessionWriter().setInfo(null)
    })

    it('lets whoever edits every appointment manage any of them, with or without a category', () => {
        const permissions = signedIn([StationPermission.EVENT_EDIT])

        expect(permissions.canManageEvent({categoryId: 4})).toBe(true)
        expect(permissions.canManageEvent({categoryId: null})).toBe(true)
        expect(permissions.canCreateEvents()).toBe(true)
        expect(permissions.canHandleSignUps({categoryId: 4})).toBe(false)
    })

    it('lets a manager of a category run its appointments and event groups, and nothing else', () => {
        const permissions = signedIn([StationPermission.USER], [4])

        expect(permissions.canManageEvent({categoryId: 4})).toBe(true)
        expect(permissions.canHandleSignUps({categoryId: 4})).toBe(true)
        expect(permissions.canManageGroup({categoryId: 4})).toBe(true)
        expect(permissions.canHandleGroupSignUps({categoryId: 4})).toBe(true)
        expect(permissions.canManageEvent({categoryId: 5})).toBe(false)
        expect(permissions.canHandleSignUps({categoryId: 5})).toBe(false)
        expect(permissions.canManageEvent({categoryId: null})).toBe(false)
        expect(permissions.canManageGroup({})).toBe(false)
        expect(permissions.canCreateEvents()).toBe(true)
    })

    it('lets whoever handles every sign-up handle those of any appointment without changing it', () => {
        const permissions = signedIn([StationPermission.EVENT_REGISTRATION])

        expect(permissions.canHandleSignUps({categoryId: null})).toBe(true)
        expect(permissions.canHandleGroupSignUps({categoryId: 7})).toBe(true)
        expect(permissions.canManageEvent({categoryId: 7})).toBe(false)
        expect(permissions.canCreateEvents()).toBe(false)
    })

    it('lets whoever runs every appointment or manages its category sign others up, and not whoever only decides', () => {
        expect(signedIn([StationPermission.EVENT_MANAGER]).canSignUpOthers({categoryId: null})).toBe(true)
        expect(signedIn([StationPermission.USER], [4]).canSignUpOthers({categoryId: 4})).toBe(true)
        expect(signedIn([StationPermission.USER], [4]).canSignUpOthers({categoryId: 5})).toBe(false)
        expect(signedIn([StationPermission.EVENT_REGISTRATION]).canSignUpOthers({categoryId: 4})).toBe(false)
    })

    it('counts no managed category while a screen acts for the association\'s station', () => {
        const permissions = signedIn([StationPermission.USER], [4])
        actingStationState().claim('test', 'association-station')

        expect(permissions.managedEventCategoryIds()).toEqual([])
        expect(permissions.canManageEvent({categoryId: 4})).toBe(false)
        expect(permissions.canCreateEvents()).toBe(false)
    })
})
