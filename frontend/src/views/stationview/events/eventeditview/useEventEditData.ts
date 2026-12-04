/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, ref} from 'vue'
import {attendance, events, memberGroups} from '@/api'
import {StationPermission, type AttendanceTemplateField, type EventTemplate, type MemberWithName} from '@/api/generated/schema'
import {useEventEditDeps} from '@/composables/useEventEditDeps'
import {useSession} from '@/composables/useSession'

/**
 * Reference data the event editor offers for selection: categories, event and
 * attendance templates, audiences and the members behind each group.
 */
/**
 * The rights the server reads the members of a group for, any one of them: the gate of
 * `GET /groups/{id}/members` in `MemberGroupRoutes`, which this list follows when that gate changes.
 */
const GROUP_MEMBER_READERS: readonly StationPermission[] = [
  StationPermission.MEMBER_MANAGE_GROUP,
  StationPermission.ATTENDANCE_READ,
  StationPermission.EVENT_EDIT,
  StationPermission.INVENTORY_READ,
]

export function useEventEditData(selectedTemplateId: () => string, answeredFieldIds: () => number[]) {
  const {hasPermission} = useSession()
  const {categories, templates, groups, tags, members: allMembers, reload: reloadDeps} = useEventEditDeps({withMembers: true, autoLoad: false})
  const eventTemplates = ref<EventTemplate[]>([])
  const allTemplateFields = ref<AttendanceTemplateField[]>([])
  const groupMembersMap = ref(new Map<number, MemberWithName[]>())

  /**
   * The fields of the attendance sheet this appointment is taken on, and of no other.
   *
   * <p>What a question of the appointment may be tied to. Every sheet of the station used to be
   * offered at once, with nothing to distinguish two identically named fields of two different sheets,
   * so a question could be tied to a field of a sheet the appointment does not use. Such a
   * tie writes its answer into a sheet nobody opens, where it is never seen again.
   */
  const sheetFields = computed(() => {
    const id = selectedTemplateId()
    if (!id) return []
    return allTemplateFields.value.filter(f => f.templateId === Number(id))
  })

  /**
   * The fields of the chosen attendance sheet that still need a value from the appointment.
   *
   * <p>A question of the appointment can be tied to one of these, and then it is the question that
   * fills it in. Asking for that same field again below, under a heading about prefilling, offered
   * two answers to one field: whichever was set last won, and nothing indicated it. A field answered by a
   * question is not shown here at all.
   */
  const currentTemplateFields = computed(() => {
    const answered = new Set(answeredFieldIds())
    return sheetFields.value.filter(f => !answered.has(f.id))
  })

  async function load() {
    const [, evtTpls] = await Promise.all([
      reloadDeps(),
      events.listTemplates(),
    ])
    eventTemplates.value = evtTpls

    const gMap = new Map<number, MemberWithName[]>()
    if (GROUP_MEMBER_READERS.some(hasPermission)) {
      for (const g of groups.value) {
        gMap.set(g.id, await memberGroups.getGroupMembers(g.id).catch(() => [] as MemberWithName[]))
      }
    }
    groupMembersMap.value = gMap

    const fieldResults = await Promise.all(templates.value.map(t => attendance.listTemplateFields(t.id)))
    allTemplateFields.value = fieldResults.flat()
  }

  const props = computed(() => ({
    eventTemplates: eventTemplates.value,
    categories: categories.value,
    templates: templates.value,
    attendanceFields: sheetFields.value,
    groups: groups.value,
    tags: tags.value,
    allMembers: allMembers.value,
    groupMembers: groupMembersMap.value,
    currentTemplateFields: currentTemplateFields.value,
  }))

  return {props, load}
}
