/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {StationModule} from '@/api/generated/schema'

/** One module a station can switch on or off, as every list of modules shows it. */
export interface StationModuleOption {
    value: StationModule
    /** The i18n key of its name. */
    labelKey: string
    icon: string[]
    /** The i18n key of the sentence describing what it is for. */
    descriptionKey: string
    /** The module this one is a part of, which takes it along when it is switched off. */
    parent?: StationModule
    /** How many modules this one sits under, which lists use to indent it. */
    depth: number
}

type ModuleDetails = Omit<StationModuleOption, 'value' | 'depth'>

/**
 * What each module is called and looks like, in the order the station's own module screen lists
 * them. Keyed by the module, so a module added to {@link StationModule} and forgotten here does not
 * compile rather than silently missing from one of the lists.
 */
const DETAILS: Record<StationModule, ModuleDetails> = {
    [StationModule.INVENTORY]: {labelKey: 'stationManage.moduleInventory', icon: ['fas', 'boxes-stacked'], descriptionKey: 'stationManage.moduleInventoryText'},
    [StationModule.INVENTORY_MOVEMENTS]: {labelKey: 'stationManage.moduleInventoryMovements', icon: ['fas', 'rotate'], descriptionKey: 'stationManage.moduleInventoryMovementsText', parent: StationModule.INVENTORY},
    [StationModule.INVENTORY_LENDING]: {labelKey: 'stationManage.moduleInventoryLending', icon: ['fas', 'handshake'], descriptionKey: 'stationManage.moduleInventoryLendingText', parent: StationModule.INVENTORY},
    [StationModule.INVENTORY_RENTAL]: {labelKey: 'stationManage.moduleInventoryRental', icon: ['fas', 'store'], descriptionKey: 'stationManage.moduleInventoryRentalText', parent: StationModule.INVENTORY_LENDING},
    [StationModule.INVENTORY_PROCUREMENT]: {labelKey: 'stationManage.moduleInventoryProcurement', icon: ['fas', 'folder-plus'], descriptionKey: 'stationManage.moduleInventoryProcurementText', parent: StationModule.INVENTORY},
    [StationModule.INVENTORY_CHECKS]: {labelKey: 'stationManage.moduleInventoryChecks', icon: ['fas', 'clipboard-check'], descriptionKey: 'stationManage.moduleInventoryChecksText', parent: StationModule.INVENTORY},
    [StationModule.INVENTORY_MEMBER_CHECKS]: {labelKey: 'stationManage.moduleInventoryMemberChecks', icon: ['fas', 'user-check'], descriptionKey: 'stationManage.moduleInventoryMemberChecksText', parent: StationModule.INVENTORY_CHECKS},
    [StationModule.INVENTORY_SELF_CHECKS]: {labelKey: 'stationManage.moduleInventorySelfChecks', icon: ['fas', 'user-check'], descriptionKey: 'stationManage.moduleInventorySelfChecksText', parent: StationModule.INVENTORY_MEMBER_CHECKS},
    [StationModule.INVENTORY_CONTAINER_CHECKS]: {labelKey: 'stationManage.moduleInventoryContainerChecks', icon: ['fas', 'box-open'], descriptionKey: 'stationManage.moduleInventoryContainerChecksText', parent: StationModule.INVENTORY_CHECKS},
    [StationModule.NEWS]: {labelKey: 'stationManage.moduleNews', icon: ['fas', 'newspaper'], descriptionKey: 'stationManage.moduleNewsText'},
    [StationModule.EVENTS]: {labelKey: 'stationManage.moduleEvents', icon: ['fas', 'calendar-days'], descriptionKey: 'stationManage.moduleEventsText'},
    [StationModule.ATTENDANCE]: {labelKey: 'stationManage.moduleAttendance', icon: ['fas', 'clipboard-user'], descriptionKey: 'stationManage.moduleAttendanceText'},
    [StationModule.FORMS]: {labelKey: 'stationManage.moduleForms', icon: ['fas', 'square-poll-vertical'], descriptionKey: 'stationManage.moduleFormsText'},
    [StationModule.LOST_AND_FOUND]: {labelKey: 'stationManage.moduleLostAndFound', icon: ['fas', 'box-open'], descriptionKey: 'stationManage.moduleLostAndFoundText'},
    [StationModule.WAITING_LIST]: {labelKey: 'stationManage.moduleWaitingList', icon: ['fas', 'user-clock'], descriptionKey: 'stationManage.moduleWaitingListText'},
    [StationModule.QUIZ]: {labelKey: 'stationManage.moduleQuiz', icon: ['fas', 'graduation-cap'], descriptionKey: 'stationManage.moduleQuizText'},
    [StationModule.TEST_PROTOCOL]: {labelKey: 'stationManage.moduleTestProtocol', icon: ['fas', 'clipboard-list'], descriptionKey: 'stationManage.moduleTestProtocolText'},
    [StationModule.KNOWLEDGE_BASE]: {labelKey: 'stationManage.moduleKnowledgeBase', icon: ['fas', 'book-open'], descriptionKey: 'stationManage.moduleKnowledgeBaseText'},
    [StationModule.BOARDS]: {labelKey: 'stationManage.moduleBoards', icon: ['fas', 'table-columns'], descriptionKey: 'stationManage.moduleBoardsText'},
    [StationModule.PROCEDURES]: {labelKey: 'stationManage.moduleProcedures', icon: ['fas', 'list-check'], descriptionKey: 'stationManage.moduleProceduresText'},
    [StationModule.DOCUMENTS]: {labelKey: 'stationManage.moduleDocuments', icon: ['fas', 'file'], descriptionKey: 'stationManage.moduleDocumentsText'},
    [StationModule.FINANCE]: {labelKey: 'stationManage.moduleFinance', icon: ['fas', 'coins'], descriptionKey: 'stationManage.moduleFinanceText'},
}

/**
 * Every module a station can have. The station's module screen, the setup wizard, the
 * association's module screen and the help pages about them all list exactly these, so none of
 * them can offer fewer modules than the station has.
 */
export const STATION_MODULE_OPTIONS: readonly StationModuleOption[] = Object.entries(DETAILS)
    .map(([value, details]) => ({value: value as StationModule, ...details, depth: ancestors(value as StationModule).length}))

/** The modules the given one sits under, its own parent first. */
function ancestors(module: StationModule): StationModule[] {
    const found: StationModule[] = []
    for (let parent = DETAILS[module].parent; parent !== undefined; parent = DETAILS[parent].parent) found.push(parent)
    return found
}

/**
 * Whether a module is on, given a test for one module on its own: a part of a module is off whenever
 * the module is, so every module above it is asked as well.
 *
 * @param module the module or part asked about
 * @param isOn whether one module, taken alone, is on
 */
export function moduleRuns(module: StationModule, isOn: (module: StationModule) => boolean): boolean {
    return isOn(module) && parentAllows(module, isOn)
}

/**
 * Whether a module's switch can be used: a part of a module that is off stays off and is not offered,
 * and so does a part of such a part.
 *
 * @param module the module or part
 * @param isOn whether one module, taken alone, is on
 */
export function parentAllows(module: StationModule, isOn: (module: StationModule) => boolean): boolean {
    return ancestors(module).every(isOn)
}
