/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {
    AccountKind,
    RestrictionMode,
    SidebarMode,
    TagVisibility,
    type AccountInfo,
    type AccountSetup,
    type FinanceAccount,
    type FinanceHolder,
    type MemberGroup,
    type MemberIdentity,
    type MemberWithName,
    type RestrictionAudience,
    type SessionInfo,
    type UserTag,
} from '@/api/generated/schema'

/**
 * Typed test data with sensible defaults, so a test states only what it cares about and the rest
 * stays out of the way. Each factory takes an override object shaped like the type it builds.
 *
 * A factory for a feature's own type belongs to that feature's api module by the type co-location
 * rule; only the cross-feature shapes live here.
 */
let nextId = 1

export function resetFactories() {
    nextId = 1
}

export function createIdentity(overrides: Partial<MemberIdentity> = {}): MemberIdentity {
    const id = nextId++
    return {
        stationUid: 'station-uid',
        memberUid: `member-uid-${id}`,
        name: `Member ${id}`,
        stationName: 'Test Station',
        nameColor: null,
        displayTag: null,
        ...overrides,
    }
}

export function createMember(overrides: Partial<MemberWithName> = {}): MemberWithName {
    const id = nextId++
    return {
        id,
        stationId: 'test-station',
        accountId: id,
        name: `Member ${id}`,
        firstName: 'Member',
        lastName: String(id),
        nickname: null,
        email: `member${id}@example.com`,
        username: null,
        userType: 'MEMBER',
        profileComplete: true,
        formerAt: null,
        joinDate: '2020-01-01',
        identity: {
            stationUid: 'station-uid',
            memberUid: `member-uid-${id}`,
            name: `Member ${id}`,
            stationName: 'Test Station',
            nameColor: null,
            displayTag: null,
        },
        ...overrides,
    }
}

export function createGroup(overrides: Partial<MemberGroup> = {}): MemberGroup {
    const id = nextId++
    return {
        id,
        stationId: 'test-station',
        name: `Group ${id}`,
        color: null,
        position: id,
        groupSetId: null,
        userTypes: [],
        ...overrides,
    }
}

/**
 * Somebody signed in at a station as a plain member with no permissions beyond signing in, on an
 * instance that can send mail. A test overrides the account and whatever else its case is about.
 */
export function createSessionInfo(
    overrides: Partial<Omit<SessionInfo, 'account'>> & {account?: Partial<AccountInfo>} = {},
): SessionInfo {
    const id = nextId++
    const {account, ...rest} = overrides
    return {
        account: {
            id,
            uid: `account-uid-${id}`,
            email: `account${id}@example.com`,
            username: null,
            firstName: 'Account',
            lastName: String(id),
            sidebar: SidebarMode.SECTIONS,
            ...account,
        },
        stationId: 'test-station',
        member: null,
        permissions: ['LOGIN'],
        userType: 'MEMBER',
        instanceUserType: 'USER',
        managedMembers: [],
        groups: [],
        tags: [],
        roleIds: [],
        groupIds: [],
        tagIds: [],
        profileComplete: true,
        disabledModules: [],
        theme: {
            instanceDefaultTheme: 'ember',
            instanceDefaultFeel: 'ROUNDED',
            instanceLockFeel: false,
            defaultTheme: 'ember',
            defaultFeel: 'ROUNDED',
            allowUserTheme: true,
            allowUserFeel: true,
            customThemeColors: null,
            userTheme: null,
            userDarkMode: null,
            userFeel: null,
        },
        publicKbMode: null,
        setupCompletedAt: null,
        clusterId: null,
        clusterUserType: null,
        clusterPermissions: [],
        ownStationPermissions: [],
        canSendMail: true,
        messagesEnabled: true,
        pdfHidesInstanceUrl: false,
        stationTimezone: 'UTC',
        ...rest,
    }
}

export function createTag(overrides: Partial<UserTag> = {}): UserTag {
    const id = nextId++
    return {
        id,
        stationId: 'test-station',
        name: `Tag ${id}`,
        color: null,
        visibility: TagVisibility.BADGE,
        position: id,
        ...overrides,
    }
}

/** The party money belongs to, with nothing but its name and address filled in. */
export function createFinanceHolder(overrides: Partial<FinanceHolder> = {}): FinanceHolder {
    const id = nextId++
    return {
        id,
        stationId: 'test-station',
        name: `Holder ${id}`,
        address: 'Hauptstraße 1, 12345 Musterstadt',
        taxNumber: null,
        taxOffice: null,
        exemptionNoticeDate: null,
        exemptPurposes: null,
        signatory: null,
        vatNote: null,
        createdAt: '2026-01-01T00:00:00Z',
        ...overrides,
    }
}

/** A cash box of the first holder, in use. */
export function createFinanceAccount(overrides: Partial<FinanceAccount> = {}): FinanceAccount {
    const id = nextId++
    return {
        id,
        stationId: 'test-station',
        holderId: 1,
        name: `Account ${id}`,
        kind: AccountKind.CASH,
        iban: null,
        bic: null,
        bankName: null,
        archived: false,
        createdAt: '2026-01-01T00:00:00Z',
        ...overrides,
    }
}

/** An audience naming nobody, which on a finance account means nobody reaches it. */
export function createAudience(overrides: Partial<RestrictionAudience> = {}): RestrictionAudience {
    return {userTypes: [], groupIds: [], tagIds: [], memberIds: [], mode: RestrictionMode.AND, ...overrides}
}

/** An account as its setup lists it, naming no bookkeeper and no viewer unless told to. */
export function createAccountSetup(overrides: Partial<AccountSetup> = {}): AccountSetup {
    return {
        account: createFinanceAccount(),
        bookkeepers: createAudience(),
        viewers: createAudience(),
        ...overrides,
    }
}
