/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import { computed, ref, watch, type Ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useSession } from '@/composables/useSession'
import { useStationNav } from '@/composables/useStationNav'
import { useAdminNav } from '@/composables/useAdminNav'
import { useClusterNav } from '@/composables/useClusterNav'
import type { QuickSearchScope } from '@/composables/useQuickSearch'
import type { NavNode } from '@/data/sidebar/navTypes'
import { navPages } from '@/util/navTree'
import { FinanceSearchKind, StationModule, StationPermission } from '@/api/generated/schema'
import type { PersonIdentity } from '@/util/personIdentity'
import { listCompletions } from '@/api/stationMembers'
import { search as searchKb } from '@/api/knowledgeBase'
import { listUpcomingOccurrences } from '@/api/events'
import { listSessionSummaries } from '@/api/attendance'
import { formatDate } from '@/util/format'
import type {
  FinanceSearchHit,
  Inventory,
  MemberCompletion,
  SearchResultResponse as KbSearchResult,
  SessionSummary,
  UpcomingEventOccurrence,
} from '@/api/generated/schema'
import { listInventories } from '@/api/inventory'
import { searchFinances } from '@/api/financeSearch'
import { matchesWords } from '@/util/listSearch'

const MAX_PER_SECTION = 8
const SEARCH_DEBOUNCE_MS = 200
const MIN_KB_QUERY_LENGTH = 2
const MIN_FINANCE_QUERY_LENGTH = 2
/** How many past attendance sheets the palette names, newest first, once something is typed. */
const MAX_ATTENDANCE_RESULTS = 5

/** The icon each kind of finance hit shows with. */
const FINANCE_ICONS: Readonly<Record<FinanceSearchKind, string>> = {
  [FinanceSearchKind.INVOICE]: 'file-invoice-dollar',
  [FinanceSearchKind.DUES]: 'money-check',
  [FinanceSearchKind.PARTNER_DUES]: 'handshake',
  [FinanceSearchKind.BOOKING]: 'book',
  [FinanceSearchKind.RECEIPT]: 'receipt',
}

/**
 * The query an account opens with for a hit: at the hit's fund where the reader reads that fund only, since the
 * whole account is not theirs to open.
 */
function atFund(hit: FinanceSearchHit, query: Record<string, string | number>): {query?: Record<string, string | number>} {
  const withFund = hit.fundId == null ? query : {...query, fund: hit.fundId}
  return Object.keys(withFund).length > 0 ? {query: withFund} : {}
}

/**
 * The hits of every kind, taken in turns, so a long list of one kind does not crowd out the others.
 *
 * @param hits the hits as the server sent them, grouped by kind
 * @param max  how many at most
 */
function inTurns(hits: FinanceSearchHit[], max: number): FinanceSearchHit[] {
  const byKind = new Map<FinanceSearchKind, FinanceSearchHit[]>()
  for (const hit of hits) byKind.set(hit.kind, [...byKind.get(hit.kind) ?? [], hit])
  const queues = [...byKind.values()]
  const taken: FinanceSearchHit[] = []
  for (let round = 0; taken.length < max && queues.some(queue => queue.length > round); round++) {
    for (const queue of queues) {
      const hit = queue[round]
      if (hit && taken.length < max) taken.push(hit)
    }
  }
  return taken
}

/**
 * Where a finance hit opens: an invoice its page, dues their plan, a partner's dues the account they
 * are paid into, a booking its account at that booking, a receipt the issued documents.
 */
function financeTarget(hit: FinanceSearchHit): PaletteResult['to'] {
  switch (hit.kind) {
    case FinanceSearchKind.INVOICE:
      return {name: 'finance-invoice', params: {id: hit.id}}
    case FinanceSearchKind.DUES:
      return {name: 'finance-dues-plan', params: {id: hit.id}}
    case FinanceSearchKind.PARTNER_DUES:
      return {name: 'finance-account', params: {id: hit.id}, ...atFund(hit, {})}
    case FinanceSearchKind.BOOKING:
      return {
        name: 'finance-account',
        params: {id: hit.accountId ?? 0},
        ...atFund(hit, hit.year == null ? {booking: hit.id} : {booking: hit.id, year: hit.year}),
      }
    case FinanceSearchKind.RECEIPT:
      return {name: 'finance-documents'}
  }
}

export interface PaletteResult {
  kind: 'page' | 'member' | 'kb' | 'event' | 'inventory' | 'attendance' | 'finance'
  label: string
  sublabel?: string
  icon: string
  identity?: PersonIdentity
  to: { name?: string; path?: string; params?: Record<string, string | number>; query?: Record<string, string | number> }
}

export interface PaletteSection {
  key: string
  title: string
  items: PaletteResult[]
}

/**
 * What the quick-search palette offers for the current query.
 *
 * Pages are filtered in the browser from the scope's sidebar, so the palette offers exactly what the
 * sidebar shows the reader plus the few pages reached from inside others, and the inventories are filtered the same way and for the same reason. Members, knowledge
 * base files, events, past attendance sheets and the finances' invoices, payment references, bookings
 * and receipts come from the server: members and inventories once per opening, the others debounced per
 * keystroke, the attendance sheets and the finances only once something is typed. Every source is capped and every failure degrades to an empty
 * section, so one unavailable module cannot stop the palette from answering.
 *
 * @param query the current search text
 * @param scope which route set applies - the station palette or the admin one
 */
export function useQuickSearchResults(query: Ref<string>, scope: Ref<string>) {
  const { t } = useI18n()
  const { hasPermission, isModuleEnabled } = useSession()

  const members = ref<MemberCompletion[]>([])
  const inventories = ref<Inventory[]>([])
  const kbResults = ref<KbSearchResult[]>([])
  const eventResults = ref<UpcomingEventOccurrence[]>([])
  const attendanceResults = ref<SessionSummary[]>([])
  const financeResults = ref<FinanceSearchHit[]>([])
  const dataLoading = ref(false)

  let kbDebounce: ReturnType<typeof setTimeout> | null = null
  let eventDebounce: ReturnType<typeof setTimeout> | null = null
  let attendanceDebounce: ReturnType<typeof setTimeout> | null = null
  let financeDebounce: ReturnType<typeof setTimeout> | null = null
  /** Counts the finance searches asked, so an answer to an older one never replaces a newer one. */
  let financeAsked = 0
  /** Whether the inventories of this opening are in hand, so a lost request is asked for again. */
  let inventoriesLoaded = false

  const inStation = computed(() => scope.value === 'station')
  const normalisedQuery = computed(() => query.value.trim().toLowerCase())

  const navs: Record<QuickSearchScope, Ref<NavNode[]>> = {
    station: useStationNav().nodes,
    admin: useAdminNav().nodes,
    cluster: useClusterNav().nodes,
  }

  const pageResults = computed<PaletteResult[]>(() =>
    navPages(navs[scope.value as QuickSearchScope]?.value ?? [])
      .filter(({label}) => !normalisedQuery.value || label.toLowerCase().includes(normalisedQuery.value))
      .slice(0, MAX_PER_SECTION)
      .map(page => ({
        kind: 'page' as const,
        label: page.label,
        sublabel: page.to,
        icon: page.icon,
        to: {path: page.to},
      })),
  )

  const memberResults = computed<PaletteResult[]>(() => {
    if (!inStation.value || !normalisedQuery.value) return []
    return members.value
      .filter(m => m.name.toLowerCase().includes(normalisedQuery.value))
      .slice(0, MAX_PER_SECTION)
      .map(m => ({
        kind: 'member' as const,
        label: m.name,
        sublabel: m.displayTag?.name ?? undefined,
        icon: 'user',
        identity: {
          stationUid: m.stationUid,
          memberUid: m.memberUid,
          name: m.name,
          nameColor: m.nameColor ?? null,
          displayTag: m.displayTag ?? null,
        },
        to: {name: 'members-detail', params: {id: m.id}},
      }))
  })

  const inventoryResults = computed<PaletteResult[]>(() => {
    if (!inStation.value || !normalisedQuery.value) return []
    return inventories.value
      .filter(entry => matchesWords(entry.name ?? '', normalisedQuery.value))
      .slice(0, MAX_PER_SECTION)
      .map(entry => ({
        kind: 'inventory' as const,
        label: entry.name ?? String(entry.id),
        sublabel: t(entry.homogeneous ? 'inventory.manage.kindStockName' : 'inventory.manage.kindCollectionName'),
        icon: 'warehouse',
        to: {name: 'inventory-detail', params: {id: entry.id}},
      }))
  })

  const kbResultEntries = computed<PaletteResult[]>(() => {
    if (!inStation.value) return []
    return kbResults.value.slice(0, MAX_PER_SECTION).map(r => ({
      kind: 'kb' as const,
      label: r.file.name,
      sublabel: r.folderPath || r.snippet,
      icon: 'book-open',
      to: {name: 'kb-file', params: {id: r.file.id}},
    }))
  })

  const eventResultEntries = computed<PaletteResult[]>(() => {
    if (!inStation.value) return []
    return eventResults.value.slice(0, MAX_PER_SECTION).map(({event, date}) => ({
      kind: 'event' as const,
      label: event.name,
      sublabel: date,
      icon: 'calendar-days',
      to: {name: 'event-detail', params: {id: event.id}},
    }))
  })

  const attendanceResultEntries = computed<PaletteResult[]>(() =>
    attendanceResults.value.map(sheet => ({
      kind: 'attendance' as const,
      label: sheet.title || t('attendancePast.untitled'),
      sublabel: formatDate(sheet.startTime),
      icon: 'clipboard-user',
      to: {name: 'attendance-session', params: {id: sheet.id}},
    })),
  )

  const financeResultEntries = computed<PaletteResult[]>(() =>
    inTurns(financeResults.value, MAX_PER_SECTION).map(hit => ({
      kind: 'finance' as const,
      label: hit.reference,
      sublabel: hit.label ? `${t(`quickSearch.financeKind.${hit.kind}`)} · ${hit.label}` : t(`quickSearch.financeKind.${hit.kind}`),
      icon: FINANCE_ICONS[hit.kind],
      to: financeTarget(hit),
    })),
  )

  const sections = computed<PaletteSection[]>(() => [
    {key: 'pages', title: t('quickSearch.sectionPages'), items: pageResults.value},
    {key: 'members', title: t('quickSearch.sectionMembers'), items: memberResults.value},
    {key: 'events', title: t('quickSearch.sectionEvents'), items: eventResultEntries.value},
    {key: 'attendance', title: t('quickSearch.sectionAttendance'), items: attendanceResultEntries.value},
    {key: 'inventories', title: t('quickSearch.sectionInventories'), items: inventoryResults.value},
    {key: 'kb', title: t('quickSearch.sectionKnowledge'), items: kbResultEntries.value},
    {key: 'finance', title: t('quickSearch.sectionFinance'), items: financeResultEntries.value},
  ].filter(section => section.items.length > 0))

  const flatResults = computed<PaletteResult[]>(() => sections.value.flatMap(s => s.items))

  async function loadMembers() {
    if (!inStation.value || !hasPermission(StationPermission.MEMBER_READ)) return
    try {
      members.value = await listCompletions()
    } catch {
      members.value = []
    }
  }

  /**
   * The inventories the palette filters, fetched once per opening.
   *
   * <p>A request that does not arrive leaves the section silently absent, which reads exactly like a
   * station that owns nothing, so a failed fetch is tried again on the next keystroke rather than
   * being the answer for as long as the palette stays open.
   */
  async function loadInventories() {
    if (inventoriesLoaded) return
    if (!inStation.value || !isModuleEnabled(StationModule.INVENTORY) || !hasPermission(StationPermission.INVENTORY_READ)) {
      inventories.value = []
      return
    }
    try {
      inventories.value = await listInventories()
      inventoriesLoaded = true
    } catch {
      inventories.value = []
    }
  }

  async function runKbSearch(q: string) {
    if (!inStation.value || !isModuleEnabled(StationModule.KNOWLEDGE_BASE) || q.length < MIN_KB_QUERY_LENGTH) {
      kbResults.value = []
      return
    }
    try {
      kbResults.value = await searchKb(q)
    } catch {
      kbResults.value = []
    }
  }

  async function runEventSearch(q: string) {
    if (!inStation.value || !isModuleEnabled(StationModule.EVENTS)) {
      eventResults.value = []
      return
    }
    try {
      eventResults.value = await listUpcomingOccurrences({search: q || undefined, limit: MAX_PER_SECTION})
    } catch {
      eventResults.value = []
    }
  }

  /**
   * The past attendance sheets whose title or template holds what was typed. Nothing is listed
   * before anything is typed: unlike the coming appointments, a station's latest sheets are not
   * what somebody opening the palette is usually after.
   */
  async function runAttendanceSearch(q: string) {
    if (!q || !inStation.value || !isModuleEnabled(StationModule.ATTENDANCE)
        || !hasPermission(StationPermission.ATTENDANCE_READ)) {
      attendanceResults.value = []
      return
    }
    try {
      attendanceResults.value = await listSessionSummaries({search: q, limit: MAX_ATTENDANCE_RESULTS})
    } catch {
      attendanceResults.value = []
    }
  }

  /**
   * The finances' invoices, payment references, bookings and donation receipts holding what was typed,
   * as far as the reader reaches them. Nothing is asked before two characters are typed.
   */
  async function runFinanceSearch(q: string) {
    const asked = ++financeAsked
    if (!inStation.value || !isModuleEnabled(StationModule.FINANCE) || q.length < MIN_FINANCE_QUERY_LENGTH) {
      financeResults.value = []
      return
    }
    let hits: FinanceSearchHit[]
    try {
      hits = await searchFinances(q)
    } catch {
      hits = []
    }
    if (asked === financeAsked) financeResults.value = hits
  }

  watch(query, (q) => {
    if (kbDebounce) clearTimeout(kbDebounce)
    if (eventDebounce) clearTimeout(eventDebounce)
    kbDebounce = setTimeout(() => runKbSearch(q.trim()), SEARCH_DEBOUNCE_MS)
    eventDebounce = setTimeout(() => runEventSearch(q.trim()), SEARCH_DEBOUNCE_MS)
    if (attendanceDebounce) clearTimeout(attendanceDebounce)
    attendanceDebounce = setTimeout(() => runAttendanceSearch(q.trim()), SEARCH_DEBOUNCE_MS)
    if (financeDebounce) clearTimeout(financeDebounce)
    financeDebounce = setTimeout(() => runFinanceSearch(q.trim()), SEARCH_DEBOUNCE_MS)
    loadInventories()
  })

  /**
   * Loads what the palette needs on opening: the member and inventory lists it filters locally, and
   * the upcoming events shown before anything is typed.
   */
  async function loadForOpen() {
    dataLoading.value = true
    inventoriesLoaded = false
    await Promise.all([loadMembers(), loadInventories(), runEventSearch('')])
    dataLoading.value = false
  }

  return {dataLoading, sections, flatResults, loadForOpen}
}
