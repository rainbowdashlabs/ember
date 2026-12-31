/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import { computed, ref, type Ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { StationUserType, type ProfileField, type ProfileFieldAssignment } from '@/api/generated/schema'
import { fieldAudiences } from '@/composables/useFieldAudiences'
import { emptyTableState, type DataTableState } from '@/composables/useDataTable'
import type { RosterMember } from './useMemberData'

const TAB_KEYS = ['ALL', StationUserType.TRIAL, StationUserType.MEMBER, StationUserType.GUARDIAN,
  StationUserType.TEAM, StationUserType.MANAGER] as const

const EVERY_KIND: string[] = [StationUserType.TRIAL, StationUserType.MEMBER, StationUserType.GUARDIAN,
  StationUserType.TEAM, StationUserType.MANAGER]

/** What the tabs read of a member: their kind and their groups. */
type ListedMember = Pick<RosterMember, 'userType' | 'groups'>

/**
 * The member list's tabs and the view state kept for each of them.
 *
 * Filters, sorting and the search are kept per tab rather than shared, because the tabs show
 * different populations with different fields - a filter that makes sense for trial members is
 * meaningless on the manager tab. Switching tabs therefore restores what that tab last looked
 * like instead of carrying the previous tab's narrowing across. The columns follow the tab too,
 * through the table's own memory.
 *
 * @param fields      every profile field, filtered here down to the ones the active tab can show
 * @param assignments who each of those fields is put to, which is what "can show" now means
 * @param members     everybody on the list, whose groups bring a group's fields onto a tab
 */
export function useMemberListTabs(
  fields: Ref<ProfileField[]>, assignments: Ref<ProfileFieldAssignment[]>, members: Ref<ListedMember[]>,
) {
  const { t } = useI18n()
  const audiences = fieldAudiences(assignments)

  const activeTab = ref<string>('ALL')

  const tabStates = ref<Record<string, DataTableState>>(
    Object.fromEntries(TAB_KEYS.map(key => [key, emptyTableState('name')])),
  )

  const currentTabState = computed<DataTableState>(() => tabStates.value[activeTab.value] ?? emptyTableState('name'))

  const tabs = computed(() => [
    { key: 'ALL', label: t('membersList.tabAll') },
    { key: StationUserType.TRIAL, label: t('membersList.tabTrial') },
    { key: StationUserType.MEMBER, label: t('membersList.tabMember') },
    { key: StationUserType.GUARDIAN, label: t('membersList.tabMemberManager') },
    { key: StationUserType.TEAM, label: t('membersList.tabTeam') },
    { key: StationUserType.MANAGER, label: t('membersList.tabManager') },
  ])

  /** The groups the people of each tab are in, each once, which is through what a group's fields reach a tab. */
  const groupsByTab = computed(() => new Map(TAB_KEYS.map(tab => {
    const onTab = members.value.filter(member => tab === 'ALL' || member.userType === tab)
    const groups = new Map(onTab.flatMap(member => member.groups).map(group => [group.id, group]))
    return [tab as string, [...groups.values()].sort((a, b) => a.name.localeCompare(b.name))]
  })))

  function kindsOfTab(tab: string): string[] {
    return tab === 'ALL' ? EVERY_KIND : [tab]
  }

  /**
   * The fields the active tab may show. The "all" tab spans every kind of member; a tab of one kind
   * is limited to what that kind is asked. A field put to a group appears where somebody of the group does.
   */
  const tabScopedFields = computed(() => fieldsOfTab(activeTab.value))

  /** The fields a tab may show, as {@link tabScopedFields} gives them for the active one. */
  function fieldsOfTab(tab: string): ProfileField[] {
    const groups = groupsByTab.value.get(tab) ?? []
    return fields.value.filter(field => audiences.isAskedOfAny(field.id, kindsOfTab(tab))
      || audiences.groupsAsking(field.id, groups).length > 0)
  }

  /** Whom of the active tab a field is asked of, in words: kinds and groups. Nothing for a field all are asked. */
  function audienceOf(fieldId: number): string | undefined {
    const kinds = kindsOfTab(activeTab.value)
    const asked = kinds.filter(kind => audiences.isAskedOf(fieldId, kind))
    if (asked.length === kinds.length) return undefined
    const groups = audiences.groupsAsking(fieldId, groupsByTab.value.get(activeTab.value) ?? [])
    return [...asked.map(kind => t(`membersConfig.roles.${kind}`)), ...groups.map(group => group.name)].join(', ')
  }

  return {
    activeTab,
    tabStates,
    currentTabState,
    tabs,
    tabScopedFields,
    fieldsOfTab,
    audienceOf,
    isAskedOfMember: audiences.isAskedOfMember,
  }
}
