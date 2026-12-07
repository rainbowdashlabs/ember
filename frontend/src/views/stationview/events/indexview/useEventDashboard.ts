/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, onMounted, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {attendance, events} from '@/api'
import {EventKinds, type EventKindName, type EventPageParams} from '@/api/events'
import {StationPermission, type AttendanceTemplate, type DatedEvent, type EventBreak, type EventCategory, type AppointmentField} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {usePagedList, PAGE_SIZE} from '@/composables/usePagedList'
import {useSession} from '@/composables/useSession'
import {useEventListFilters} from '@/composables/useEventListFilters'
import {useEventRoutes} from '@/composables/useEventRoutes'
import {describeFailure, saying} from '@/util/failure'

/**
 * A station's series are counted in dozens, so one request holds them all and the button offering
 * more never appears in practice. It is still a page and not an unbounded list, because a station
 * that does have more of them should see them rather than silently lose the tail.
 */
const SERIES_PAGE_SIZE = 50

/** The tab of the overview that lists the event groups instead of the appointments. */
export const EVENT_GROUPS_TAB = 'groups'

/**
 * Everything the events dashboard shows, and the filters that decide which part of it. It lists the appointments
 * the reader runs: every one for whoever edits every appointment, a category manager's only theirs.
 *
 * <p>Two lists, not one. One-time appointments are points in time and read as a run of dates,
 * soonest first while they are still coming and newest first once they have passed. A series is not
 * a point in time, so it sits in a block of its own rather than being wedged between two one-off
 * appointments by the date it happens to fall on next. Each is asked for separately, so a page of
 * ten dates is ten dates rather than whatever is left after the series in it were taken out.
 *
 * <p>The breaks and the attendance templates belong to the current tab and are loaded once. Attendance templates are asked for on their own and only by whoever may record
 * attendance: asking for them alongside the appointments sank the whole page for everybody else,
 * because one refused call beside the others left a member with an error instead of the list.
 *
 * <p>Nothing is fetched while the tab of event groups is open, which shows none of it. The first
 * switch to a tab of appointments fetches it then.
 */
export function useEventDashboard() {
    const {t} = useI18n()
    const {hasPermission} = useSession()

    const breaks = ref<EventBreak[]>([])
    const categories = ref<EventCategory[]>([])
    const templates = ref<AttendanceTemplate[]>([])
    const overviewFields = ref<Record<number, AppointmentField[]>>({})

    const {tab, state, isPast, searchInput, categoryId, from, to} = useEventListFilters(() => refilter())
    const eventRoutes = useEventRoutes()
    const showsAppointments = computed(() => tab.value !== EVENT_GROUPS_TAB || !eventRoutes.eventGroupCreate)
    let loadedOnce = false

    function pageParams(offset: number, kind: EventKindName, limit: number): EventPageParams {
        return {
            state: state.value,
            kind,
            categoryId: categoryId.value ? Number(categoryId.value) : undefined,
            search: searchInput.value.trim() || undefined,
            from: from.value || undefined,
            to: to.value || undefined,
            limit,
            offset,
            managed: true,
        }
    }

    const dates = usePagedList<DatedEvent>(
        offset => events.listPagedEvents(pageParams(offset, EventKinds.ONE_TIME, PAGE_SIZE)))
    const series = usePagedList<DatedEvent>(
        offset => events.listPagedEvents(pageParams(offset, EventKinds.REPEATING, SERIES_PAGE_SIZE)),
        SERIES_PAGE_SIZE)

    const isEmpty = computed(() => dates.items.value.length === 0 && series.items.value.length === 0)

    const {loading, failure, reload} = useAsyncLoader(async () => {
        const [brs, cats, ovFields] = await Promise.all([
            events.listBreaks(),
            events.listCategories(),
            events.getOverviewFields(),
            dates.load(),
            series.load(),
        ])
        breaks.value = brs
        categories.value = cats
        overviewFields.value = ovFields

        templates.value = hasPermission(StationPermission.ATTENDANCE_EDIT)
            ? await attendance.listTemplates().catch(() => [])
            : []
        loadedOnce = true
    }, {autoLoad: false})
    loading.value = showsAppointments.value

    onMounted(() => {
        if (showsAppointments.value) reload()
    })

    watch(showsAppointments, shows => {
        if (shows && !loadedOnce && !loading.value) reload()
    })

    /**
     * Fetches both lists again after a filter, a search or the tab changed.
     *
     * <p>It shows what could not be read and that the rows on screen are now out of date, because
     * they are still drawn: a reader who sees no hint reads them as the answer to the filter they
     * just set.
     */
    async function refilter() {
        if (loading.value || !loadedOnce || !showsAppointments.value) return
        try {
            await Promise.all([dates.load(), series.load()])
        } catch (e) {
            failure.value = saying(describeFailure(e, t), t('events.listNotLoaded'))
        }
    }

    /** Asks for the next page of one of the two lists, named by the kind of appointment it holds. */
    async function loadMore(kind: EventKindName) {
        try {
            await (kind === EventKinds.REPEATING ? series : dates).loadMore()
        } catch (e) {
            failure.value = saying(describeFailure(e, t), t('events.moreNotLoaded'))
        }
    }

    return {
        tab,
        showsAppointments,
        isPast,
        searchInput,
        categoryId,
        from,
        to,
        breaks,
        categories,
        templates,
        overviewFields,
        dates: dates.view,
        series: series.view,
        isEmpty,
        loading,
        failure,
        reload,
        loadMore,
    }
}
