/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, onMounted, ref, watch, type Ref} from 'vue'
import {useI18n} from 'vue-i18n'
import client from '@/api/client'
import {memberGroups as memberGroupsApi, profileFields as profileFieldsApi} from '@/api'
import {parseFieldConfig} from '@/api/profileFields'
import {valueFields} from '@/components/profilefields/fieldLayout'
import {FieldType, type MemberGroup, type ProfileField, type RowAction} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import {useCsvImport, type ParsedCsv} from '@/composables/useCsvImport'
import {useFieldAudiences} from '@/composables/useFieldAudiences'
import {fieldTypeLabel, isChoiceType} from '@/api/fieldTypes'
import type {CsvDateFormat} from '@/util/csvDate'
import {createColumnMapping, MATCH_NAME_TARGET, SKIP_TARGET, type ColumnMapping, type PreviewResult, type UpdateFields} from './memberImport'
import {choicesOf, keepFitting, openRows, settleOpen, type RowDraft, type RowDrafts} from './rowChoices'

/** One answer a target allows: what is stored, and what the reader picks it by. */
export interface TargetValue {
    value: string
    label: string
}

export interface MemberCsvImportOptions {
    /** Backend route the mapped CSV is previewed against. */
    previewPath: string
    /** Backend route the mapped CSV is imported through. */
    importPath: string
    /** The kind of member this import writes, which is whose questions are offered first. */
    defaultScope: string
    /** Label of the option group holding the core fields of the imported entity. */
    primaryGroup: () => string
    /** Number of contact persons offered as mapping targets. Zero for flows without contacts. */
    managerCount?: Ref<number>
    /**
     * What an import of values may write for the reader. Given, the import creates nobody: it offers the name to match,
     * the fields the reader writes and, for whoever edits members, the join date and the group, and nothing else.
     */
    values?: Ref<UpdateFields | null>
}

/**
 * Shared member CSV import wiring: parses through the member import endpoint, offers the profile
 * fields of the station as mapping targets and hands preview and import over to the flow specific
 * routes. Member and team imports differ only in those routes, their group label and whether
 * contact persons can be mapped.
 */
export function useMemberCsvImport<TResult>(options: MemberCsvImportOptions) {
    const {t} = useI18n()
    const {loaded} = useSession()

    const fields = ref<ProfileField[]>([])
    const groups = ref<MemberGroup[]>([])
    const managerCount = options.managerCount ?? ref(0)
    const audiences = useFieldAudiences()

    /**
     * The rows struck out in the preview, by where they came from in the file.
     *
     * <p>A list always holds somebody who does not belong in this import: the person who left, the
     * duplicate line, the row that is really a heading. Striking that one out beats editing the file
     * and starting again.
     */
    const ignoredRows = ref<number[]>([])

    /**
     * Whether the setup mails leave with the accounts this import writes. A list is often read in
     * long before anybody is meant to hear about it, and the mails are then sent from the member
     * list, one at a time, when the station is ready to be asked about them.
     */
    const sendSetupMail = ref(true)

    /**
     * How the days in the file are written. Left automatic, the server works the format out for each
     * date column from all of its values.
     */
    const dateFormat = ref<CsvDateFormat>('auto')

    /**
     * What the importer picked for each row the preview could not decide on its own, or decided otherwise than
     * the preview would have, by the row's place in the file.
     */
    const drafts = ref<RowDrafts>({})

    /**
     * Whether an update writes over answers a member already has. Off, it only fills what is empty, so a list
     * read in again never undoes what was put right on the member's own page since.
     */
    const overwrite = ref(false)

    /** The preview the drafts belong to, as the server returned it last. */
    const shown = ref<PreviewResult | null>(null)

    function decide(row: number, draft: RowDraft) {
        drafts.value = {...drafts.value, [row]: draft}
    }

    function settleOpenRows(action: RowAction) {
        if (!shown.value) return
        drafts.value = settleOpen(shown.value.members, drafts.value, action)
    }

    const waiting = computed(() => shown.value ? openRows(shown.value.members, drafts.value) : [])

    async function toggleRow(row: number) {
        ignoredRows.value = ignoredRows.value.includes(row)
            ? ignoredRows.value.filter(candidate => candidate !== row)
            : [...ignoredRows.value, row]
        await importer.showPreview()
    }

    const importer = useCsvImport<ColumnMapping[], PreviewResult, TResult>({
        parse: async ({text, separator}) => {
            const [parsed, loadedFields] = await Promise.all([
                client.post<ParsedCsv>('/members/import/parse', {csv: text, separator}),
                profileFieldsApi.listFields(),
                audiences.load(),
            ])
            fields.value = loadedFields
            drafts.value = {}
            shown.value = null
            return parsed.data
        },
        createMapping: headers => headers.map((header, index) => createColumnMapping(header, guessTarget(header), index)),
        loadPreview: async ({text, separator, mapping}) => {
            const response = await client.post<PreviewResult>(options.previewPath,
                {csv: text, separator, dateFormat: dateFormat.value, mappings: mapping, ignoredRows: ignoredRows.value})
            drafts.value = keepFitting(response.data.members, drafts.value)
            shown.value = response.data
            return response.data
        },
        commit: async ({text, separator, mapping}) => {
            const response = await client.post<TResult>(options.importPath, {
                csv: text,
                separator,
                dateFormat: dateFormat.value,
                mappings: mapping,
                ignoredRows: ignoredRows.value,
                sendSetupMail: options.values ? false : sendSetupMail.value,
                rows: shown.value ? choicesOf(shown.value.members, drafts.value) : [],
                overwrite: overwrite.value,
            })
            return response.data
        },
    })

    /**
     * Which heading a question is offered under.
     *
     * <p>A question is put to as many audiences as the station meant it for, so it no longer belongs to
     * one heading of its own. What a reader of this screen wants is which questions the people in this
     * list will actually be asked, and everything else below that.
     */
    function scopeLabel(field: ProfileField): string {
        return audiences.isAskedOf(field.id, options.defaultScope)
            ? t('memberImport.scopeAsked')
            : t('memberImport.scopeOther')
    }

    /** The fields the import offers as targets: every field, or in an import of values those the reader writes. */
    const offeredFields = computed(() => {
        const all = valueFields(fields.value)
        if (!options.values) return all
        const writable = new Set(options.values.value?.fieldIds ?? [])
        return all.filter(field => writable.has(field.id))
    })

    function valueTargets(group: string): {value: string; label: string; group?: string}[] {
        const result: {value: string; label: string; group?: string}[] = [
            {value: SKIP_TARGET, label: t('memberImport.targetSkip')},
            {value: MATCH_NAME_TARGET, label: t('memberImport.targetMatchName'), group},
            {value: 'firstName', label: t('memberImport.targetFirstName'), group},
            {value: 'lastName', label: t('memberImport.targetLastName'), group},
        ]
        if (options.values?.value?.editsMembers) {
            result.push({value: 'joinDate', label: t('memberImport.targetJoinDate'), group})
            result.push({value: 'group', label: t('memberImport.targetGroup'), group})
        }
        return result
    }

    const targetOptions = computed(() => {
        const group = options.primaryGroup()
        if (options.values) return [...valueTargets(group), ...fieldTargets()]
        const result: {value: string; label: string; group?: string}[] = [
            {value: SKIP_TARGET, label: t('memberImport.targetSkip')},
            {value: 'firstName', label: t('memberImport.targetFirstName'), group},
            {value: 'lastName', label: t('memberImport.targetLastName'), group},
            {value: 'email', label: t('memberImport.targetEmail'), group},
            {value: 'group', label: t('memberImport.targetGroup'), group},
            {value: 'joinDate', label: t('memberImport.targetJoinDate'), group},
        ]
        for (let manager = 1; manager <= managerCount.value; manager++) {
            const managerGroup = t('memberImport.groupManager', {n: manager})
            result.push({value: `manager:${manager}:firstName`, label: t('memberImport.managerFirstName'), group: managerGroup})
            result.push({value: `manager:${manager}:lastName`, label: t('memberImport.managerLastName'), group: managerGroup})
            result.push({value: `manager:${manager}:phone`, label: t('memberImport.managerPhone'), group: managerGroup})
            result.push({value: `manager:${manager}:email`, label: t('memberImport.managerEmail'), group: managerGroup})
        }
        return [...result, ...fieldTargets()]
    })

    function fieldTargets(): {value: string; label: string; group?: string}[] {
        return offeredFields.value.map(field => {
            const kind = field.fieldType ? ` (${fieldTypeLabel(t, field.fieldType)})` : ''
            return {value: `field:${field.id}`, label: `${field.name}${kind}`, group: scopeLabel(field)}
        })
    }

    const fieldScopeGroups = computed(() => [...new Set(offeredFields.value.map(scopeLabel))])

    /** The target a heading most likely means, among those this import offers. */
    function guessTarget(header: string): string {
        const guessed = guessAnyTarget(header)
        return targetOptions.value.some(option => option.value === guessed) ? guessed : SKIP_TARGET
    }

    function guessAnyTarget(header: string): string {
        const name = header.toLowerCase().trim()
        if (options.values && ['name', 'mitglied', 'teilnehmer'].includes(name)) return MATCH_NAME_TARGET
        if (name === 'vorname' || name === 'first name' || name === 'firstname') return 'firstName'
        if (name === 'name' || name === 'nachname' || name === 'last name' || name === 'lastname') return 'lastName'
        if (name === 'email' || name === 'e-mail') return 'email'
        if (name === 'gruppe' || name === 'group') return 'group'
        if (['eintritt', 'eintrittsdatum', 'beigetreten', 'beigetreten am', 'mitglied seit', 'join date'].includes(name)) return 'joinDate'
        for (let manager = 1; manager <= managerCount.value; manager++) {
            if (name.includes(`kontakt ${manager}`) || name.includes(`contact ${manager}`)) return `manager:${manager}:firstName`
            if (name === `email ${manager}`) return `manager:${manager}:email`
        }
        const phoneDigit = name.match(/(?:telefon|phone).*?(\d)/)?.[1]
        if (phoneDigit) {
            const manager = parseInt(phoneDigit)
            if (manager >= 1 && manager <= managerCount.value) return `manager:${manager}:phone`
        }
        const field = offeredFields.value.find(candidate => candidate.name?.toLowerCase() === name)
        return field ? `field:${field.id}` : SKIP_TARGET
    }

    /**
     * Whether a column is worth translating value by value.
     *
     * <p>Everything with a fixed set of answers is: a yes-or-no question, an enumeration, and the
     * group column, where the file reads "JF 1" and the station calls it "Jugendfeuerwehr". Without
     * the group in that list, a file whose names differ from the station's silently created a second
     * set of groups beside the ones that were already there.
     */
    function needsValueMap(mapping: ColumnMapping): boolean {
        if (mapping.target === 'group') return true
        if (!mapping.target.startsWith('field:')) return false
        const fieldId = parseInt(mapping.target.substring(6))
        const field = fields.value.find(candidate => candidate.id === fieldId)
        return field?.fieldType === FieldType.BOOLEAN || isChoiceType(field?.fieldType)
    }

    /**
     * The answers a target allows, for the editor that shows what a value in the file becomes.
     *
     * <p>A yes-or-no question allows exactly those two, an enumeration the options it was written
     * with, and a group column the groups the station keeps. Offering them beats typing them: a
     * target spelled even slightly differently matches no answer, and the value then arrives as it
     * stood in the file with nothing to show why. Everything else allows anything at all.
     */
    function valuesForTarget(target: string): TargetValue[] {
        if (target === 'group') {
            return groups.value
                .filter(group => !!group.name)
                .map(group => ({value: String(group.name), label: String(group.name)}))
        }
        if (!target.startsWith('field:')) return []
        const field = fields.value.find(candidate => candidate.id === parseInt(target.substring(6)))
        if (field?.fieldType === FieldType.BOOLEAN) {
            return [
                {value: 'true', label: t('memberImport.valueYes')},
                {value: 'false', label: t('memberImport.valueNo')},
            ]
        }
        if (!field || !isChoiceType(field.fieldType)) return []
        const options = parseFieldConfig(field.config).options
        return Array.isArray(options) ? options.map(option => ({value: String(option), label: String(option)})) : []
    }

    /** What a question is called, for the preview, which carries identifiers rather than names. */
    function fieldLabel(fieldId: string): string {
        const field = fields.value.find(candidate => String(candidate.id) === fieldId)
        return field?.name ?? `#${fieldId}`
    }

    async function loadFields() {
        const [loadedFields, loadedGroups] = await Promise.all([
            profileFieldsApi.listFields(),
            memberGroupsApi.listGroups(),
        ])
        fields.value = loadedFields
        groups.value = loadedGroups
    }

    onMounted(() => {
        if (loaded.value) loadFields()
    })

    watch(loaded, isLoaded => {
        if (isLoaded) loadFields()
    })

    return {
        importer,
        targetOptions,
        fieldScopeGroups,
        needsValueMap,
        valuesForTarget,
        ignoredRows,
        toggleRow,
        fieldLabel,
        sendSetupMail,
        dateFormat,
        drafts,
        decide,
        settleOpenRows,
        waiting,
        overwrite,
    }
}
