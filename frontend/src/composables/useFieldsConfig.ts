/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, inject, provide, ref, type InjectionKey, type Ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {
    DATE_FIELD_TYPES, parseFieldConfig,
    type AssignmentTarget, type EditableField, type EditableFieldRequest, type FieldSettings,
    type FieldSwitchName,
} from '@/api/profileFields'
import {OfferedFieldTypes} from '@/api/fieldTypes'
import {
    FieldType, type AssignmentRequest, type Caretaker, type FieldSet, type FieldSetRequest, type MemberGroup,
    type ProfileFieldAssignment, type ProfileFieldScope, type StationGroupResponse,
} from '@/api/generated/schema'
import {
    asAsked, isConditionType, keepSetsTogether, membersOfSet, placeForm, regroupForms, reorderedSets, withSetOrders,
} from '@/util/profileFields'
import {moveWithin} from '@/util/reorder'
import {describeFailure, FailureKind} from '@/util/failure'

/** What one switch on a question changes, written into the list at once and sent with the rest. */
type FieldPatch = Partial<Pick<EditableField, 'required' | 'readonly' | 'keepOnArchive' | 'stationReadonly' | 'config'>>

/**
 * Where a set of profile fields lives, and which choices whoever owns them may make.
 *
 * <p>A station declares questions asked of its own members. An association declares questions asked of
 * the members of all its stations, kept in its own table and merged into a station's profile when it is
 * read. The screens are the same screens, so the difference between the two is expressed here as data
 * rather than as a branch inside a panel.
 */
export interface FieldsPort {
    /** The questions themselves, without reference to who is asked them. */
    list(): Promise<EditableField[]>
    /** Who each question is asked of. Read separately because one question has many audiences. */
    listAssignments(): Promise<ProfileFieldAssignment[]>
    create(field: EditableFieldRequest): Promise<EditableField>
    /**
     * Changes a question. With `unlinkDependents`, the questions shown only under it are shown
     * unconditionally first, which a yes/no question needs before it can take another type.
     */
    update(id: number, field: EditableFieldRequest, unlinkDependents: boolean): Promise<unknown>
    /** Deletes a question, unlinking the questions shown only under it first where asked to. */
    remove(id: number, unlinkDependents: boolean): Promise<unknown>
    /** Puts a question to an audience, or changes how it is put to them. */
    assign(fieldId: number, assignment: AssignmentRequest): Promise<unknown>
    /** Stops asking an audience. The question and its answers stay. */
    unassign(fieldId: number, target: AssignmentTarget): Promise<unknown>
    /** Writes a whole form's order at once, because dragging one question moves every one below it. */
    reorder(role: ProfileFieldScope, fieldIds: number[]): Promise<unknown>
    /** The groups this owner keeps its questions in. */
    listSets(): Promise<FieldSet[]>
    createSet(data: FieldSetRequest): Promise<FieldSet>
    updateSet(id: number, data: FieldSetRequest): Promise<unknown>
    /** Dissolves a group. Its questions stay, on their own. */
    dissolveSet(id: number): Promise<unknown>
    /** The kinds of member this owner may ask, in the order the forms are listed. */
    roles: readonly ProfileFieldScope[]
    /**
     * Which field types this owner may choose, in the order the type picker offers them. A template
     * naming any other does not offer itself.
     */
    types: readonly FieldType[]
    /** The groups a question can be pointed at. An association has none: a group belongs to one station. */
    listGroups?: () => Promise<MemberGroup[]>
    /** The station groups a question can be pointed at, when this owner files its stations at all. */
    listStationGroups?: () => Promise<StationGroupResponse[]>
    /**
     * Whether this owner has a third party to lock out. An association does, and offers the three way
     * choice of who may change an answer; a station does not, and keeps its single member toggle.
     */
    stationReadonly: boolean
    /**
     * Writes which member groups look after a question. Only a station has groups to look after its
     * questions; an association leaves it out.
     */
    setCaretakers?: (fieldId: number, caretakers: Caretaker[]) => Promise<unknown>
    /** Whether members may suggest answers to this owner's read-only questions, which only a station's take. */
    suggestions?: boolean
}

/**
 * The kinds of member a station asks, in the order their forms are listed.
 *
 * <p>A group is not one of these. It is a target of its own, because a station names its own groups and
 * no two stations name the same ones.
 */
export const STATION_ROLES = ['TRIAL', 'MEMBER', 'GUARDIAN', 'TEAM', 'MANAGER'] as const

/**
 * Who may change the answer to a question.
 *
 * <p>Two flags on the question carry this between them: {@code readonly} keeps it to the member
 * management, and {@code stationReadonly} keeps it to the association that asked. Their combinations
 * are a ladder with one rung that is nonsense, where a member may write an answer their own station
 * may not, and naming the rungs is what makes that one unreachable.
 *
 * <p>Both are the question's, for everybody asked it, which is why this takes no assignment.
 */
export const Writability = {
    /** Member, station and association alike. */
    EVERYONE: 'EVERYONE',
    /** The station and the association, but not the member. */
    NOT_MEMBER: 'NOT_MEMBER',
    /** Only the association that asked. */
    OWNER_ONLY: 'OWNER_ONLY',
} as const

export type WritabilityName = (typeof Writability)[keyof typeof Writability]

/** Reads the pair of flags as the rung it sits on. */
export function writabilityOf(field: EditableField): WritabilityName {
    if (!field.readonly) return Writability.EVERYONE
    return field.stationReadonly ? Writability.OWNER_ONLY : Writability.NOT_MEMBER
}

/** Writes a rung back as the pair of flags, so the nonsense combination is never produced. */
export function writabilityFlags(level: WritabilityName): {readonly: boolean; stationReadonly: boolean} {
    return {
        readonly: level !== Writability.EVERYONE,
        stationReadonly: level === Writability.OWNER_ONLY,
    }
}

/**
 * One audience a question is put to, as the panel beside it draws one.
 *
 * @param label what to call this audience on screen
 */
export interface Audience {
    target: AssignmentTarget
    assignment: ProfileFieldAssignment
    label: string
}

/**
 * A question together with how it is put to the audience whose form is being shown.
 *
 * <p>Used by the preview and by anything that lays a form out, where position, width and readonly are
 * the audience's answer rather than the question's.
 */
export interface FormEntry {
    field: EditableField
    assignment: ProfileFieldAssignment
}

/**
 * What the panels below the editor may draw, which follows from who owns the fields.
 *
 * <p>Injected rather than handed down through four components that have no use for it themselves. The
 * same trick the news and events screens use to learn where a click lands.
 */
export interface FieldsCapabilities {
    /** Whether to offer the three way choice of who may change an answer in place of one toggle. */
    writability: boolean
    /**
     * The types this owner may choose, in the order the type picker offers them. A template naming any
     * other does not offer itself.
     */
    types: readonly FieldType[]
    /** Whether a question here can be put to a group of members, which only a station's can. */
    groups: boolean
    /** Whether members may suggest answers to a read-only question here, which only a station's take. */
    suggestions: boolean
}

const FIELDS_CAPABILITIES: InjectionKey<FieldsCapabilities> = Symbol('fieldsCapabilities')

/** What a station may draw, which is the answer for anything mounted outside one of these screens. */
const STATION_CAPABILITIES: FieldsCapabilities = {
    writability: false,
    types: OfferedFieldTypes.PROFILE,
    groups: true,
    suggestions: true,
}

export function useFieldsCapabilities(): FieldsCapabilities {
    return inject(FIELDS_CAPABILITIES, STATION_CAPABILITIES)
}

/**
 * The profile field editor, without its markup.
 *
 * <p>The screen it drives has two halves, and they are the two halves of the model. On one side the
 * questions a station asks, each written once. On the other, for whichever question is selected, the
 * audiences it is put to and how it is put to each of them.
 *
 * <p>It used to have one half, a tab per kind of member, and a question belonged to the tab it was
 * created in. Asking two kinds the same thing meant writing it twice, which is what put the same
 * question on a manager's profile twice and let the two copies collect different answers.
 *
 * @param port where the questions live and what may be chosen
 */
export function useFieldsConfig(port: FieldsPort) {
    const {t} = useI18n()

    provide(FIELDS_CAPABILITIES, {
        writability: port.stationReadonly,
        types: port.types,
        groups: !!port.listGroups,
        suggestions: !!port.suggestions,
    })

    const allFields = ref<EditableField[]>([])
    const allAssignments = ref<ProfileFieldAssignment[]>([])
    const availableGroups = ref<MemberGroup[]>([])
    const availableStationGroups = ref<StationGroupResponse[]>([])
    const sets = ref<FieldSet[]>([])

    /** The question whose audiences the right hand panel is showing. */
    const selectedFieldId = ref<number | null>(null)
    /** Whose form the preview draws, which is one of the roles rather than a group. */
    const previewRole = ref<ProfileFieldScope>(port.roles[0] ?? 'MEMBER')
    /**
     * Which station group's questions the screen is showing, {@code null} for the ones asked of every
     * station. An association's axis, and nothing to do with a station's member groups.
     */
    const selectedStationGroupId = ref<number | null>(null)

    const showFieldModal = ref(false)
    const editingField = ref<EditableField | null>(null)

    async function fetchAll() {
        const [fields, assignments, groups, stationGroups, loadedSets] = await Promise.all([
            port.list(),
            port.listAssignments(),
            port.listGroups ? port.listGroups() : Promise.resolve([] as MemberGroup[]),
            port.listStationGroups ? port.listStationGroups() : Promise.resolve([] as StationGroupResponse[]),
            port.listSets(),
        ])
        allFields.value = fields
        allAssignments.value = assignments
        availableGroups.value = groups
        availableStationGroups.value = stationGroups
        sets.value = loadedSets
        if (selectedFieldId.value !== null && !fields.some(f => f.id === selectedFieldId.value)) {
            selectedFieldId.value = null
        }
    }

    const {loading, failure, reload} = useAsyncLoader(fetchAll)

    /**
     * Records what went wrong, with a sentence of its own where this screen has a better one.
     *
     * <p>Every write here used to write "that did not work" over the failure, so a question refused
     * for a name already in use, a type the server does not know or a permission the reader does not
     * have all read the same. The server names which it was and that name is now what is shown.
     */
    function record(e: unknown, message?: string) {
        const described = describeFailure(e, t)
        failure.value = message ? {...described, message} : described
    }

    /**
     * Fetches everything back after a write that already succeeded.
     *
     * <p>A failure here is the screen falling behind, not the write being refused, and the message shows that.
     * The two used to share one `catch`: a question that was created and a list that then failed to
     * come back reported a refused creation, and the reader writes the question a second time.
     */
    async function reloadAfterWrite() {
        await reload()
        if (failure.value) failure.value = {...failure.value, message: t('failure.staleAfterAction')}
    }

    /**
     * Reads everything back without putting the screen through its loading state.
     *
     * <p>For the writes made from the panels themselves. {@link reload} unmounts both of them while it
     * runs, which drops the reader at the top of the page; on a long form that means finding your
     * place again after every switch you flick. The modal's writes still use the loud one, because
     * there the screen is behind a dialog and the list genuinely changes underneath.
     */
    async function refresh(staleMessage?: string) {
        try {
            await fetchAll()
        } catch (e) {
            record(e, staleMessage)
        }
    }

    /**
     * Reads the questions back after a refused write, quietly.
     *
     * A refusal for questions depending on this one means somebody linked one after the screen loaded.
     * Without catching up, the dialogs keep offering the plain write and are refused the same way again.
     */
    async function catchUpOnRefusal() {
        try {
            await fetchAll()
        } catch {
            return
        }
    }

    /** The questions this screen is about, by name. An association's are filed by group of stations. */
    const questions = computed(() => {
        const list = port.listStationGroups
            ? allFields.value.filter(f => (f.stationGroupId ?? null) === selectedStationGroupId.value)
            : allFields.value
        return [...list].sort((a, b) => (a.name ?? '').localeCompare(b.name ?? ''))
    })

    const selectedField = computed(() =>
        allFields.value.find(f => f.id === selectedFieldId.value) ?? null)

    function assignmentsOf(fieldId: number): ProfileFieldAssignment[] {
        return allAssignments.value.filter(a => a.fieldId === fieldId)
    }

    function labelOf(assignment: ProfileFieldAssignment): string {
        if (assignment.targetKind === 'GROUP') {
            const group = availableGroups.value.find(g => g.id === assignment.groupId)
            return group?.name ?? t('membersConfig.audiences.unknownGroup')
        }
        return t(`membersConfig.roles.${assignment.role}`)
    }

    function targetOf(assignment: ProfileFieldAssignment): AssignmentTarget {
        return assignment.targetKind === 'GROUP'
            ? {groupId: assignment.groupId ?? undefined}
            : {role: assignment.role ?? undefined}
    }

    /** Who the selected question is put to, roles first and then groups, each named for the screen. */
    const audiences = computed<Audience[]>(() => {
        if (selectedFieldId.value === null) return []
        return assignmentsOf(selectedFieldId.value)
            .map(assignment => ({target: targetOf(assignment), assignment, label: labelOf(assignment)}))
            .sort((a, b) => a.assignment.targetKind.localeCompare(b.assignment.targetKind)
                || a.label.localeCompare(b.label))
    })

    /** The roles the selected question is not yet put to, which is what the add control offers. */
    const unaskedRoles = computed(() => {
        if (selectedFieldId.value === null) return []
        const asked = new Set(assignmentsOf(selectedFieldId.value)
            .filter(a => a.targetKind === 'ROLE')
            .map(a => a.role))
        return port.roles.filter(role => !asked.has(role))
    })

    /** The groups the selected question is not yet put to. */
    const unaskedGroups = computed(() => {
        if (selectedFieldId.value === null) return []
        const asked = new Set(assignmentsOf(selectedFieldId.value)
            .filter(a => a.targetKind === 'GROUP')
            .map(a => a.groupId))
        return availableGroups.value.filter(group => !asked.has(group.id))
    })

    /**
     * A question nobody is asked. Legal and sometimes wanted while one is being written, but it reaches
     * no profile until an audience is named, so the screen points this out rather than leaving it to be noticed.
     */
    const askedOfNobody = computed(() =>
        questions.value.filter(f => assignmentsOf(f.id).length === 0))

    /** One audience's form, in the order that audience sees it. */
    function formFor(role: ProfileFieldScope): FormEntry[] {
        return allAssignments.value
            .filter(a => a.targetKind === 'ROLE' && a.role === role)
            .map(a => ({field: allFields.value.find(f => f.id === a.fieldId), assignment: a}))
            .filter((entry): entry is FormEntry => entry.field !== undefined)
            .filter(entry => !port.listStationGroups
                || (entry.field.stationGroupId ?? null) === selectedStationGroupId.value)
            .sort((a, b) => a.assignment.position - b.assignment.position)
    }

    const previewForm = computed(() => formFor(previewRole.value))

    /** The same form with every override resolved, which is what the preview and the order list draw. */
    const previewFields = computed(() =>
        previewForm.value.map(entry => asAsked(entry.field, entry.assignment)))

    const dateFields = computed(() =>
        questions.value.filter(f => DATE_FIELD_TYPES.includes(f.fieldType ?? '')))

    /** The questions of this owner another question can be shown behind: yes/no, choice and text. */
    const conditionFields = computed(() => questions.value.filter(f => isConditionType(f.fieldType)))

    /**
     * The names of the questions shown only under this one, read from every question of the owner and
     * not only the ones the screen is filtered to, because the server counts them all.
     */
    function dependentsOf(field: EditableField | null): string[] {
        if (!field) return []
        return allFields.value.filter(f => f.shownIfFieldId === field.id).map(f => f.name)
    }

    /**
     * The station's date of birth, which decides whether another may be added.
     *
     * <p>One per station now, whoever is asked it. There used to be one per kind of member and a rule
     * about which could coexist; a question written once and assigned to everybody who is asked it needs
     * no such rule, and a second is a duplicate rather than a different question.
     */
    const birthDateField = computed(() =>
        allFields.value.find(f => f.fieldType === FieldType.BIRTH_DATE) ?? null)

    /**
     * The owner's gender field, which decides whether another may be added. The server also refuses one
     * where the association already asks it, which this list does not show.
     */
    const genderField = computed(() =>
        allFields.value.find(f => f.fieldType === FieldType.GENDER) ?? null)

    function select(fieldId: number | null) {
        selectedFieldId.value = fieldId
    }

    function openAddField() {
        editingField.value = null
        showFieldModal.value = true
    }

    function openEditField(field: EditableField) {
        editingField.value = field
        showFieldModal.value = true
    }

    /**
     * A question is asked of whichever station group the screen is showing. A port that files no station
     * groups never sends the key, because its endpoint neither expects nor reads it.
     */
    function withTarget<T extends EditableFieldRequest>(data: T): T {
        if (!port.listStationGroups) return data
        return {...data, stationGroupId: selectedStationGroupId.value}
    }

    /**
     * Writes a question, and selects it where it is new, then the groups looking after it where they changed.
     *
     * <p>A new question is the one being edited from the moment it exists, so saving again after the groups
     * could not be written changes it rather than creating it twice.
     *
     * <p>A new one is put to nobody yet: naming the audiences is the next thing the screen asks for, and
     * guessing one here is how a question ends up on a form nobody meant it to be on.
     */
    async function saveField(data: EditableFieldRequest, caretakers?: Caretaker[]) {
        failure.value = null
        try {
            let fieldId: number | null
            if (editingField.value) {
                const losesYesNo = editingField.value.fieldType === FieldType.BOOLEAN && data.fieldType !== FieldType.BOOLEAN
                const unlink = losesYesNo && dependentsOf(editingField.value).length > 0
                await port.update(editingField.value.id, withTarget(data), unlink)
                fieldId = editingField.value.id
            } else {
                const created = await port.create(withTarget(data))
                fieldId = created?.id ?? null
                selectedFieldId.value = fieldId
                if (created) editingField.value = created
            }
            if (caretakers && fieldId !== null && port.setCaretakers) await port.setCaretakers(fieldId, caretakers)
            showFieldModal.value = false
        } catch (e) {
            await catchUpOnRefusal()
            record(e)
            return
        }
        await reloadAfterWrite()
    }

    async function toggleKeepOnArchive(field: EditableField, value: boolean) {
        await writeField(field, {keepOnArchive: value})
    }

    async function toggleRequired(field: EditableField, value: boolean) {
        await writeField(field, {required: value})
    }

    /** Whether only the member management may write the answer, which holds for everybody asked it. */
    async function toggleReadonly(field: EditableField, value: boolean) {
        await writeField(field, {readonly: value})
    }

    async function toggleFieldConfig(field: EditableField, key: FieldSwitchName, value: boolean) {
        await writeField(field, {config: {...parseFieldConfig(field.config), [key]: value}})
    }

    /** The whole question as the API wants it back, with one part replaced. */
    function requestFor(field: EditableField, patch: FieldPatch = {}): EditableFieldRequest {
        return {
            name: field.name,
            fieldType: field.fieldType,
            config: parseFieldConfig(field.config),
            required: field.required,
            readonly: field.readonly,
            width: field.width,
            keepOnArchive: field.keepOnArchive,
            stationReadonly: field.stationReadonly,
            shownIfFieldId: field.shownIfFieldId ?? null,
            fieldSetId: field.fieldSetId ?? null,
            ...(port.listStationGroups ? {stationGroupId: field.stationGroupId} : {}),
            ...patch,
        }
    }

    async function writeField(field: EditableField, patch: FieldPatch) {
        allFields.value = allFields.value.map(f => f.id === field.id ? {...f, ...patch} : f)
        try {
            await port.update(field.id, requestFor(field, patch), false)
        } catch (e) {
            await reload()
            record(e)
        }
    }

    /** Puts the selected question to one more audience, at the end of that audience's form. */
    async function addAudience(target: AssignmentTarget) {
        if (selectedFieldId.value === null) return
        const role = target.role
        const position = role ? formFor(role).length : audiences.value.length
        await writeAssignment(selectedFieldId.value, {...target, position})
    }

    /** Stops asking one audience. The question stays, and so do the answers already given. */
    async function removeAudience(target: AssignmentTarget) {
        if (selectedFieldId.value === null) return
        failure.value = null
        try {
            await port.unassign(selectedFieldId.value, target)
        } catch (e) {
            record(e)
            return
        }
        await refresh(t('failure.staleAfterAction'))
    }

    /** Changes how the selected question is put to one audience. */
    async function setAudience(audience: Audience, patch: Partial<AssignmentRequest>) {
        if (selectedFieldId.value === null) return
        await writeAssignment(selectedFieldId.value, {
            ...audience.target,
            position: audience.assignment.position,
            widthOverride: audience.assignment.widthOverride,
            readonlyOverride: audience.assignment.readonlyOverride,
            requiredOverride: audience.assignment.requiredOverride,
            suggestableOverride: audience.assignment.suggestableOverride,
            ...patch,
        })
    }

    /**
     * Moves one question to a rung of the writability ladder.
     *
     * <p>Both halves are the question's, so this is one write. An association sets the second half as
     * well; a station has nobody below it and leaves it alone.
     */
    async function setWritability(field: EditableField, level: WritabilityName) {
        const flags = writabilityFlags(level)
        await writeField(field, port.stationReadonly
            ? {readonly: flags.readonly, stationReadonly: flags.stationReadonly}
            : {readonly: flags.readonly})
    }

    async function writeAssignment(fieldId: number, assignment: AssignmentRequest) {
        failure.value = null
        try {
            await port.assign(fieldId, assignment)
        } catch (e) {
            record(e)
            return
        }
        await refresh(t('failure.staleAfterAction'))
    }

    const {
        show: showDeleteModal,
        target: deleteTarget,
        requestDelete,
        confirm: confirmDelete,
    } = useConfirmDelete<EditableField>({
        onDelete: async (field) => {
            try {
                await port.remove(field.id, dependentsOf(field).length > 0)
            } catch (e) {
                await catchUpOnRefusal()
                throw e
            }
        },
        onSuccess: () => reload(),
        failure,
    })

    /**
     * Reorders one audience's form, which leaves every other form where it was unless a question moved
     * within its group: the group then takes the dragged order, and every form asking it follows.
     *
     * <p>The new order is written into the lists held here before the request goes, and nothing is
     * loaded again when it succeeds. Reloading put the whole screen back through its loading state,
     * which unmounts the panels and drops the reader at the top of the page: one drag near the
     * bottom of a long form and they had to find their place again. The server receives the same
     * order it is being shown and works out the groups the same way, so there is nothing to fetch
     * back; a refusal puts the old order back and reports it.
     */
    async function onReorder(role: ProfileFieldScope, fromIndex: number, toIndex: number) {
        const ordered = keepSetsTogether(
            moveWithin(formFor(role), fromIndex, toIndex).map(entry => entry.field.id), allFields.value)
        const setOrders = reorderedSets(ordered, allFields.value)
        const fieldsBefore = allFields.value
        const assignmentsBefore = allAssignments.value
        allFields.value = withSetOrders(allFields.value, setOrders)
        const placed = placeForm(allAssignments.value, role, ordered)
        allAssignments.value = setOrders.size > 0 ? regroupForms(placed, allFields.value) : placed
        try {
            await port.reorder(role, ordered)
        } catch (e) {
            allFields.value = fieldsBefore
            allAssignments.value = assignmentsBefore
            record(e)
        }
    }

    /**
     * The questions ticked for putting to somebody all at once.
     *
     * <p>Apart from the one selected question, which is a different act: that one decides whose panel is
     * being shown, these set what the next assignment is about. A station writing down fifteen
     * questions and putting the same twelve to three kinds of member should not have to do that
     * thirty-six times.
     */
    const checkedIds = ref<Set<number>>(new Set())

    /**
     * Ticks a question, or unticks it. A question of a group is never put to anybody on its own, so the
     * whole group is ticked or unticked with it.
     */
    function toggleChecked(fieldId: number) {
        tickAll(membersOfSetOf(fieldId), !checkedIds.value.has(fieldId))
    }

    /**
     * Ticks every question of a group, which is what the group's own box does, or unticks them all where
     * every one of them is ticked already.
     */
    function toggleSetChecked(setId: number) {
        const members = idsInSet(setId)
        tickAll(members, !members.every(id => checkedIds.value.has(id)))
    }

    function tickAll(fieldIds: readonly number[], tick: boolean) {
        const next = new Set(checkedIds.value)
        for (const id of fieldIds) {
            if (tick) next.add(id)
            else next.delete(id)
        }
        checkedIds.value = next
    }

    /** The question and every other question of its group, or the question alone. */
    function membersOfSetOf(fieldId: number): number[] {
        const setId = allFields.value.find(f => f.id === fieldId)?.fieldSetId
        return setId == null ? [fieldId] : idsInSet(setId)
    }

    /** Every question of a group, by id. */
    function idsInSet(setId: number): number[] {
        return allFields.value.filter(f => f.fieldSetId === setId).map(f => f.id)
    }

    /** The group the selected question belongs to, with its questions in the group's order, or nothing. */
    const selectedSet = computed(() => {
        const setId = selectedField.value?.fieldSetId
        if (setId == null) return null
        const set = sets.value.find(s => s.id === setId)
        if (!set) return null
        return {set, members: membersOfSet(allFields.value, setId)}
    })

    function clearChecked() {
        checkedIds.value = new Set()
    }

    /** Ticks every question the panel is currently showing, or unticks them when they all are. */
    function toggleAllChecked() {
        const shown = questions.value.map(field => field.id)
        checkedIds.value = shown.every(id => checkedIds.value.has(id)) ? new Set() : new Set(shown)
    }

    /**
     * Puts every ticked question to one audience, each at the end of that audience's form.
     *
     * <p>One request per question, because putting a question to somebody is what the server offers
     * and a handful of them is not worth an endpoint of its own. The list is read back once at the
     * end rather than after each, so the screen settles once.
     */
    async function assignCheckedTo(target: AssignmentTarget) {
        if (checkedIds.value.size === 0) return
        failure.value = null
        const role = target.role
        let position = role ? formFor(role).length : 0
        const groupsDone = new Set<number>()
        try {
            for (const fieldId of checkedIds.value) {
                const setId = allFields.value.find(f => f.id === fieldId)?.fieldSetId
                if (setId != null) {
                    if (groupsDone.has(setId)) continue
                    groupsDone.add(setId)
                }
                position += 1
                await port.assign(fieldId, {...target, position})
            }
            clearChecked()
        } catch (e) {
            await refresh()
            record(e)
            return
        }
        await refresh(t('failure.staleAfterAction'))
    }

    /**
     * Makes one question wider or narrower on the form being arranged.
     *
     * <p>The form is one audience's, so this is that audience's override and no other form moves. The
     * width the question carries is its default, set where the question itself is written.
     */
    async function setPreviewWidth(field: EditableField, width: string) {
        const assignment = allAssignments.value.find(a =>
            a.fieldId === field.id && a.targetKind === 'ROLE' && a.role === previewRole.value)
        if (!assignment) return
        await writeAssignment(field.id, {
            role: previewRole.value,
            position: assignment.position,
            widthOverride: width,
            readonlyOverride: assignment.readonlyOverride,
            requiredOverride: assignment.requiredOverride,
            suggestableOverride: assignment.suggestableOverride,
        })
    }

    /**
     * Writes a template's questions without putting them to anybody.
     *
     * <p>Which audiences a question is asked of is the station's own decision, made per question; a
     * template only saves writing the questions. They stand among the questions asked of nobody until
     * they are put to an audience.
     *
     * <p>Whether an answer is expected and whether only the member management may write it travel on
     * the field, beside its settings, which name neither.
     */
    /**
     * Writes a template's questions down. A template of several questions bundles them into a group named
     * after it, with its name as the heading, since that is what makes them one thing on the form.
     *
     * <p>A template naming a question the owner already has is refused before anything is written, so it
     * leaves no group behind. Where a question is refused for another reason before any was written, the
     * group made for them is dissolved again.
     */
    async function applyTemplate(
        template: {name: string; fields: Array<{
            name: string
            fieldType: FieldType
            config: FieldSettings
            required?: boolean
            readonly?: boolean
            shownIf?: string
            width?: string
        }>},
    ) {
        failure.value = null
        const taken = template.fields
            .map(f => f.name)
            .filter(name => allFields.value.some(existing => existing.name.toLowerCase() === name.toLowerCase()))
        if (taken.length > 0) {
            failure.value = {
                kind: FailureKind.CONFLICT,
                message: t('membersConfig.templateNamesTaken', {names: taken.join(', ')}),
                guidance: t('membersConfig.templateNamesTakenGuidance'),
                reportable: false,
            }
            return
        }
        let set: FieldSet | null = null
        const created = new Map<string, number>()
        try {
            if (template.fields.length > 1) set = await port.createSet({name: template.name, nameAsSection: true})
            for (const f of template.fields) {
                const field = await port.create(withTarget({
                    name: f.name,
                    fieldType: f.fieldType,
                    config: f.config,
                    required: f.required ?? false,
                    readonly: f.readonly ?? false,
                    width: f.width ?? null,
                    shownIfFieldId: f.shownIf ? created.get(f.shownIf) ?? null : null,
                    fieldSetId: set?.id ?? null,
                }))
                created.set(f.name, field.id)
            }
        } catch (e) {
            record(e)
            if (set && created.size === 0) await port.dissolveSet(set.id).catch(() => undefined)
            await refresh()
            return
        }
        await reloadAfterWrite()
    }

    /** Writes a new, empty group down. */
    async function createSet(name: string, nameAsSection: boolean) {
        await writeSets(() => port.createSet({name, nameAsSection}))
    }

    /** Renames a group, or changes whether its name stands above its questions. */
    async function updateSet(set: FieldSet, patch: Partial<FieldSetRequest>) {
        await writeSets(() => port.updateSet(set.id, {name: set.name, nameAsSection: set.nameAsSection, ...patch}))
    }

    /** Dissolves a group. Its questions stay where they stand, on their own. */
    async function dissolveSet(set: FieldSet) {
        await writeSets(() => port.dissolveSet(set.id))
    }

    async function writeSets(write: () => Promise<unknown>) {
        failure.value = null
        try {
            await write()
        } catch (e) {
            record(e)
            return
        }
        await refresh(t('failure.staleAfterAction'))
    }

    return {
        allFields: allFields as Ref<EditableField[]>,
        allAssignments: allAssignments as Ref<ProfileFieldAssignment[]>,
        availableGroups,
        availableStationGroups,
        selectedStationGroupId,
        questions,
        selectedFieldId,
        selectedField,
        audiences,
        unaskedRoles,
        unaskedGroups,
        askedOfNobody,
        previewRole,
        previewForm,
        previewFields,
        formFor,
        dateFields,
        conditionFields,
        dependentsOf,
        birthDateField,
        genderField,
        showFieldModal,
        editingField,
        loading,
        failure,
        reload,
        select,
        openAddField,
        openEditField,
        saveField,
        toggleFieldConfig,
        toggleKeepOnArchive,
        toggleRequired,
        toggleReadonly,
        addAudience,
        removeAudience,
        setAudience,
        setWritability,
        showDeleteModal,
        deleteTarget,
        requestDelete,
        confirmDelete,
        onReorder,
        setPreviewWidth,
        checkedIds,
        toggleChecked,
        toggleSetChecked,
        toggleAllChecked,
        clearChecked,
        assignCheckedTo,
        applyTemplate,
        sets,
        selectedSet,
        createSet,
        updateSet,
        dissolveSet,
    }
}
