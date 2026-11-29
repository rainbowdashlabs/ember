/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {statSync} from 'node:fs'
import type {Locator} from '@playwright/test'
import {test, expect, apiHeaders, type Page} from './fixtures/auth'
import {unique} from './fixtures/unique'
import {stationDay} from './fixtures/stationDay'
import {ownMember} from './fixtures/ownMember'
import {fillMoment} from './fixtures/moment'

/** Where half a row stands on the width slider, counted from its narrowest stop. */
const HALF_STOP = '2'

/**
 * Acknowledges step after step until the swap stands on the one that puts the piece into the
 * member's hands, naming the replacement at the step that asks for it.
 *
 * <p>How many steps that takes depends on the chain, and whose gear it is decides the chain, so the
 * story walks until it is there rather than counting.
 */
async function walkUntilTheHandOver(
    page: Page,
    headers: Record<string, string>,
    movementId: number,
    replacementId: number,
): Promise<boolean> {
    for (let walked = 0; walked < 6; walked++) {
        const detail = await page.request
            .get(`/api/v1/movements/${movementId}`, {headers})
            .then(r => r.json())
        const standing = detail.steps.find((step: {current: boolean}) => step.current)
        if (!standing) return false
        if (standing.subject === 'INCOMING' && standing.custodyAfter === 'WITH_MEMBER') return true

        const answered = await page.request.post(`/api/v1/movements/${movementId}/acknowledge`, {
            headers,
            data: {stepId: standing.id, note: '', pickedItemId: standing.picksItem ? replacementId : null},
        })
        if (!answered.ok()) return false
    }
    return false
}

/**
 * Opens what stands beside a member's name on the sheet, which a row keeps folded away.
 *
 * <p>A station of forty people with a swap each would otherwise turn the sheet into a page of
 * errands, so a row shows only how many there are until it is asked.
 *
 * @param page   the sheet
 * @param rows   the rows to open, or every row that has anything when none is named
 */
async function openNotes(page: Page, rows?: Locator) {
    const toggles = (rows ?? page.locator('body')).getByTestId('member-notes-toggle')
    await expect(toggles.first(), 'a row says there is something to see').toBeVisible()
    for (let index = 0; index < (await toggles.count()); index++) {
        const toggle = toggles.nth(index)
        if ((await toggle.getAttribute('aria-expanded')) !== 'true') await toggle.click()
    }
}

/**
 * Raises a swap on a piece somebody holds and walks it to the point where the replacement is at the
 * station, which is the one state that means "hand this over now".
 *
 * <p>Built by the story rather than borrowed from the demo, because handing a swap over uses it up.
 * Only pieces with a size qualify, since without one no replacement is set aside and the handover
 * fails for want of a piece; the replacement is named as a free piece of the same inventory.
 *
 * <p>With `walk` set to false the swap is left where it was raised, the piece still with the member
 * and nothing changed hands, which is the only swap the sheet offers to call off.
 */
async function raiseSwapAwaitingHandover(
    page: Page,
    headers: Record<string, string>,
    onTheSheet: number[],
    walk = true,
) {
    for (const memberId of onTheSheet) {
        const member = {id: memberId}
        const items = await page.request
            .get(`/api/v1/station-members/${member.id}/inventory-items`, {headers})
            .then(r => r.json())
        for (const item of Array.isArray(items) ? items : []) {
            if (!item.inventoryHomogeneous || item.sizeId == null) continue
            const created = await page.request.post('/api/v1/movements', {
                headers,
                data: {
                    purpose: 'EXCHANGE',
                    memberId: member.id,
                    outgoingItemId: item.id,
                    inventoryId: item.inventoryId,
                    oldSizeId: item.sizeId,
                    newSizeId: item.sizeId,
                    reason: 'Von der Story angelegt',
                },
            })
            if (!created.ok()) continue

            const swap = (await created.json()).movement
            if (!walk) return {...swap, memberId}

            const spare = await page.request
                .get(`/api/v1/inventories/${item.inventoryId}/items`, {headers})
                .then(r => r.json())
                .then((all: {id: number; memberId?: number | null}[]) =>
                    (Array.isArray(all) ? all : []).find(candidate =>
                        candidate.id !== item.id && !candidate.memberId))
            if (!spare) continue

            if (await walkUntilTheHandOver(page, headers, swap.id, spare.id)) {
                return {...swap, memberId, replacementItemId: spare.id}
            }
        }
    }
    throw new Error('no piece was free to raise a swap on')
}

/** A moment as a date and time field holds it, on the clock the browser is reading. */
function asLocalInput(moment: Date): string {
    const pad = (value: number) => String(value).padStart(2, '0')
    return `${moment.getFullYear()}-${pad(moment.getMonth() + 1)}-${pad(moment.getDate())}`
        + `T${pad(moment.getHours())}:${pad(moment.getMinutes())}`
}

/**
 * Presses the export, wherever the toolbar is keeping it, until the dialog is actually open.
 *
 * <p>A sheet with names still to check offers the check as its button and puts the export in the
 * menu beside it; a sheet with nothing left to check offers the export itself. A story that opened
 * a sheet a moment ago cannot know which of the two it is looking at.
 *
 * <p>Nor is one press enough. The sheet settles after it is first drawn, and the toolbar it drew on
 * the way is replaced when it does: the press lands on a button that is no longer in the page, and
 * the story then waits a minute for a dialog nothing opened. Pressing again is the answer, because
 * which of the two shapes the toolbar has taken is only settled by then.
 */
async function openExport(page: Page) {
    await expect(async () => {
        const button = page.getByRole('button', {name: 'PDF Export'})
        if (await button.count() > 0) {
            await button.first().click({timeout: 5_000})
        } else {
            await page.getByTestId('session-actions-trigger').click({timeout: 5_000})
            await page.getByTestId('session-actions').getByText('PDF Export').click({timeout: 5_000})
        }
        await expect(page.getByTestId('export-sheet-modal')).toBeVisible({timeout: 5_000})
    }).toPass({timeout: 30_000})
}

/**
 * Opens a sheet from the first template offered, answering the step that asks when it runs.
 *
 * <p>The step is prefilled with the current time and the length the template last ran for, so the
 * ordinary appointment is one further click and nothing has to be typed here.
 */
async function openSheetFromTemplate(page: Page) {
    await page.getByRole('button', {name: 'Erstellen'}).first().click()
    await page.getByTestId('attendance-audience-confirm').click()
    await page.getByTestId('new-session-create').click()
    await page.waitForURL(/\/station\/attendance\/session\/\d+/)
}

test.describe('Attendance', () => {
    /**
     * A sheet for people no template describes, which is what took the empty template away.
     *
     * <p>The story asks for one member type and nothing else, so what lands on the sheet can be
     * checked against what the station lists as its members. A template still lends its fields, and
     * its own groups must not come with them.
     */
    test('a sheet started without a template enters the types and groups it was told', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)

        await page.goto('/station/attendance/new')
        await expect(page.getByTestId('app-shell')).toBeVisible()

        await page.getByTestId('attendance-start-empty').click()
        await expect(page.getByTestId('attendance-audience-step')).toBeVisible()

        await page.getByTestId('attendance-type-TEAM').setChecked(true)
        await page.getByTestId('attendance-audience-confirm').click()
        await page.getByTestId('new-session-create').click()
        await page.waitForURL(/\/station\/attendance\/session\/\d+/)

        const sessionId = Number(page.url().match(/\/session\/(\d+)/)![1])
        const detail = await page.request
            .get(`/api/v1/attendance/sessions/${sessionId}`, {headers})
            .then(response => response.json())
        const entered: number[] = (detail.entries ?? []).map((entry: {memberId: number}) => entry.memberId)
        expect(entered.length, 'the sheet is filled rather than empty').toBeGreaterThan(0)

        const members = await page.request
            .get('/api/v1/station-members/rich', {headers})
            .then(response => response.json())
        const team = new Set(members
            .filter((member: {userType: string; formerAt: string | null}) => member.userType === 'TEAM')
            .map((member: {id: number}) => member.id))
        expect(
            entered.every(id => team.has(id)),
            'only the type that was chosen reached the sheet',
        ).toBeTruthy()
    })


    /**
     * Recording who was there is the whole of attendance. The story opens a past session, marks
     * someone present and reloads: a mark that does not survive a reload never reached the server.
     *
     * Which session it lands in is not fixed, so it takes one the list shows somebody was away
     * from: those are the members whose "present" button is still there to be pressed, and a
     * session nobody was ever entered in offers no buttons at all.
     *
     * A sheet closes on its own once it is older than the span the instance allows, and the seeded
     * dates with absences sit at that edge: which side of it they are on depends on the hour the
     * suite happens to run. So the sheet is opened again where it has frozen, which is what a
     * manager correcting an old sheet does anyway, rather than the story passing before dinner
     * and failing after it.
     */
    test('a member is marked present in a session', async ({managerPage: page}) => {
        const sessions = page.getByTestId('attendance-session')

        await page.goto('/station/attendance/past')
        await expect(sessions.first()).toBeVisible()

        const withAbsences = sessions.filter({hasText: /[1-9]\d* Abwesend/}).first()
        await expect(withAbsences).toBeVisible()
        await withAbsences.click()
        await page.waitForURL(/\/station\/attendance\/session\/\d+/)

        const reopen = page.getByTestId('unlock-session')
        const marks = page.locator('button[aria-label="Anwesend"]')
        await expect(reopen.or(marks.first()).first()).toBeVisible()
        if (await reopen.count() > 0) await reopen.click()

        const unmarked = page.locator('button[aria-label="Anwesend"]:not([disabled])').first()
        await expect(unmarked).toBeVisible()
        await unmarked.click()

        await page.reload()
        await expect(page.locator('button[aria-label="Anwesend"][disabled]').first()).toBeVisible()
    })

    /**
     * The notes beside a name are what makes the check the moment to deal with what is outstanding,
     * so the story asks the endpoint that feeds them rather than hunting for a member who happens to
     * have something open in the demo data.
     *
     * <p>What matters is that the shape is the one the screen reads and that it is answered to
     * whoever takes the attendance, since everything inside it is filtered by rights of its own. No
     * count of outstanding notes is asserted: the stories beside this one hand pieces over and sign
     * finds off, so a count would race them.
     */
    test('the sheet says what is outstanding for its members', async ({managerPage: page}) => {
        await page.goto('/station/attendance/new')
        await openSheetFromTemplate(page)
        const sessionId = Number(page.url().match(/\/session\/(\d+)/)![1])

        const response = await page.request.get(`/api/v1/attendance/sessions/${sessionId}/member-notes`, {
            headers: await apiHeaders(page),
        })
        expect(response.status(), `the notes are answered (${await response.text()})`).toBe(200)

        const notes = await response.json()
        expect(Array.isArray(notes)).toBe(true)
        for (const note of notes) {
            expect(typeof note.memberId).toBe('number')
            expect(Array.isArray(note.swaps)).toBe(true)
            expect(Array.isArray(note.foundItems)).toBe(true)
        }

        expect(
            notes.some((note: {swaps: unknown[]}) => note.swaps.length > 0),
            'the demo leaves somebody with a swap running',
        ).toBe(true)
    })

    /**
     * A field that attends by itself names people who were there, and an appointment can answer it
     * before it starts. Opening the sheet has to put them on it as present: they stood in
     * the field with no row at all until somebody pressed the button that fills the sheet in from
     * its appointment, which is not something anybody does before taking an attendance.
     *
     * The appointment names the template because the tie that carries the answer onto the sheet only
     * survives on a question of the appointment the sheet is taken on.
     */
    test('the people an appointment names in a self-attending field open the sheet as present', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)

        const template = await page.request
            .post('/api/v1/attendance/templates', {headers, data: {name: unique('Storybogen')}})
            .then(response => response.json())
        const field = await page.request
            .post(`/api/v1/attendance/templates/${template.id}/fields`, {
                headers,
                data: {
                    name: 'Betreuung',
                    fieldType: 'MEMBER_LIST',
                    config: {required: false, autoAttend: true},
                    position: 0,
                },
            })
            .then(response => response.json())
            .then((fields: {id: number; name: string}[]) => fields.find(entry => entry.name === 'Betreuung')!)

        const start = new Date(Date.now() + 86400000)
        const event = await page.request
            .post('/api/v1/events', {
                headers,
                data: {
                    name: unique('Storyabend'),
                    description: 'Von der Story angelegt',
                    eventType: 'ONE_TIME',
                    startTime: start.toISOString(),
                    endTime: new Date(start.getTime() + 3600000).toISOString(),
                    templateId: template.id,
                },
            })
            .then(response => response.json())

        const own = await page.request
            .get('/api/v1/session', {headers})
            .then(response => response.json())
            .then(session => session?.member?.id)

        const tied = await page.request.put(`/api/v1/events/${event.id}/fields`, {
            headers,
            data: {
                fields: [{
                    name: 'Betreuung',
                    fieldType: 'MEMBER_LIST',
                    value: `[${own}]`,
                    attendanceFieldId: field.id,
                }],
            },
        })
        expect(tied.ok(), `the question is tied to the sheet field (${await tied.text()})`).toBeTruthy()
        const tiedFields = await tied.json()
        expect(
            tiedFields[0]?.attendanceFieldId,
            'the tie survives, which is what carries the answer onto the sheet',
        ).toBe(field.id)

        const created = await page.request.post(`/api/v1/attendance/templates/${template.id}/sessions`, {
            headers,
            data: {eventId: event.id},
        })
        expect(created.status(), `the sheet is opened from the appointment (${await created.text()})`).toBe(201)
        const sessionId = (await created.json()).id

        const sheet = await page.request
            .get(`/api/v1/attendance/sessions/${sessionId}`, {headers})
            .then(response => response.json())
        expect(
            (sheet.entries ?? []).find((entry: {memberId: number}) => entry.memberId === own),
            'the person the appointment named is on the sheet',
        ).toMatchObject({status: 'PRESENT'})

        await page.goto(`/station/attendance/session/${sessionId}`)
        const row = page.getByTestId(`member-row-${own}`)
        await expect(row, 'the person the appointment named stands on the sheet').toBeVisible()
        await expect(
            row.locator('button[aria-label="Anwesend"][disabled]'),
            'and stands there as present, without anybody marking them',
        ).toBeVisible()

        await page.request.delete(`/api/v1/events/${event.id}`, {headers})
        await page.request.delete(`/api/v1/attendance/templates/${template.id}`, {headers})
    })

    /**
     * A swap whose replacement is at the station is handed over from the sheet itself, which is the
     * point of being informed about it there.
     *
     * <p>The story raises its own swap rather than spending the one the demo leaves: handing that one
     * over consumes it, and a story that eats its own fixture passes once and fails every time after.
     * Its owner is somebody the sheet lists, or the note would be correct and nowhere to be seen, and
     * the handover is reached through the note of this very swap, since the same member may be
     * waiting on several that other stories stand on.
     */
    test('a swap waiting to be handed over is handed over from the sheet', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)

        await page.goto('/station/attendance/new')
        await openSheetFromTemplate(page)
        const sessionId = Number(page.url().match(/\/session\/(\d+)/)![1])

        const detail = await page.request
            .get(`/api/v1/attendance/sessions/${sessionId}`, {headers})
            .then(response => response.json())
        const onTheSheet = (detail.entries ?? []).map((entry: {memberId: number}) => entry.memberId)
        const waiting = await raiseSwapAwaitingHandover(page, headers, onTheSheet)
        await page.reload()

        const row = page.getByTestId(`member-row-${waiting.memberId}`)
        await openNotes(page, row)
        const handOver = row
            .locator(`[data-testid="note-swap"][data-swap="${waiting.id}"]`)
            .getByTestId('note-swap-step')
        await expect(handOver, 'our swap is waiting to be handed over').toBeVisible()

        const handed = page.waitForResponse(
            response => response.request().method() === 'POST' && response.url().includes('/acknowledge'),
        )
        await handOver.click()
        expect((await handed).status()).toBe(200)

        await expect(handOver).toHaveCount(0)

        const replacement = await page.request
            .get(`/api/v1/inventory-items/${waiting.replacementItemId}`, {headers})
            .then(response => response.json())
        expect(replacement.custody, 'the piece is in the member\'s hands, not merely hidden')
            .toBe('WITH_MEMBER')
    })

    /**
     * A swap nobody wants any more is called off from the sheet, with the member standing there to
     * say so. Nothing has changed hands while it waits there, so there is nothing to put back.
     */
    test('a swap that is no longer wanted is called off from the sheet', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)

        await page.goto('/station/attendance/new')
        await openSheetFromTemplate(page)
        const sessionId = Number(page.url().match(/\/session\/(\d+)/)![1])

        const detail = await page.request
            .get(`/api/v1/attendance/sessions/${sessionId}`, {headers})
            .then(response => response.json())
        const waiting = await raiseSwapAwaitingHandover(
            page,
            headers,
            (detail.entries ?? []).map((entry: {memberId: number}) => entry.memberId),
            false,
        )
        await page.reload()

        const row = page.getByTestId(`member-row-${waiting.memberId}`)
        await openNotes(page, row)
        const drop = row
            .locator(`[data-testid="note-swap"][data-swap="${waiting.id}"]`)
            .getByTestId('note-swap-drop')
        await expect(drop, 'our swap can be called off').toBeVisible()

        const dropped = page.waitForResponse(
            response => response.request().method() === 'DELETE' && response.url().includes('/movements/'),
        )
        await drop.click()
        await page.locator('[data-confirm]').click()
        expect((await dropped).status()).toBe(204)

        const left = await page.request
            .get('/api/v1/movements', {headers})
            .then(response => response.json())
        expect(
            left.some((entry: {id: number}) => entry.id === waiting.id),
            'the swap is gone rather than merely hidden',
        ).toBe(false)
    })

    /**
     * A found item is signed over from the sheet and stops being outstanding. The member claims it for
     * themselves, which is who a claim may be made for, and which puts the note on a row the sheet
     * lists: the templates cover the members and not the team. Only this story's find is signed
     * over, since the demo leaves a claimed find another spec stands on.
     */
    test('a claimed find is signed over from the sheet', async ({managerPage: page, memberPage}) => {
        const headers = await apiHeaders(page)
        const memberHeaders = await apiHeaders(memberPage)

        const description = unique('Fundstueck')
        const found = await page.request
            .post('/api/v1/lost-and-found', {
                headers,
                data: {description, foundAt: stationDay()},
            })
            .then(response => response.json())
        const claimed = await memberPage.request.post(`/api/v1/lost-and-found/${found.id}/claim`, {
            headers: memberHeaders,
            data: {},
        })
        expect(claimed.ok(), `the member claims it for themselves (${await claimed.text()})`).toBeTruthy()

        await page.goto('/station/attendance/new')
        await openSheetFromTemplate(page)

        await openNotes(page)
        const signOff = page
            .getByTestId('note-found')
            .filter({hasText: description})
            .getByTestId('note-found-sign-off')
        await expect(signOff.first(), 'a find of ours is waiting to be collected').toBeVisible()
        const before = await signOff.count()

        const handed = page.waitForResponse(
            response => response.request().method() === 'POST' && response.url().includes('/provided'),
        )
        await signOff.first().click()
        await handed

        await expect(signOff).toHaveCount(before - 1)
    })

    /**
     * The notes are what the check is for, so one has to be readable where the walk puts it. The
     * story raises a swap of its own rather than the demo's, which the story beside it hands over.
     * The button names the step the chain walks rather than carrying a word of its own.
     */
    test('a member owed a piece is told so on the sheet', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)

        await page.goto('/station/attendance/new')
        await openSheetFromTemplate(page)
        const sessionId = Number(page.url().match(/\/session\/(\d+)/)![1])

        const detail = await page.request
            .get(`/api/v1/attendance/sessions/${sessionId}`, {headers})
            .then(response => response.json())
        await raiseSwapAwaitingHandover(
            page,
            headers,
            (detail.entries ?? []).map((entry: {memberId: number}) => entry.memberId),
        )
        await page.reload()

        await openNotes(page)
        await expect(page.getByTestId('member-check-notes').first()).toBeVisible()
        await expect(page.getByTestId('note-swap').first()).toBeVisible()

        const step = page.getByTestId('note-swap-step').first()
        await expect(step).toBeVisible()
        expect((await step.innerText()).trim(), 'the step is named on the button').not.toBe('')
    })

    /**
     * A sheet that anybody may still change months later is not a record of the appointment. Age closes
     * one on its own, which a story cannot wait for, so this walks the other way in: whoever manages
     * attendance closes it on purpose, which is the same state by a different route.
     *
     * The reload is the point. Closing that only greys the buttons out until the next visit protects
     * nothing, so the story reloads and expects the sheet still shut, then opens it again and
     * expects the marking to come back.
     */
    test('a closed attendance sheet refuses marking until it is opened again', async ({managerPage: page}) => {
        await page.goto('/station/attendance/new')
        await openSheetFromTemplate(page)
        await expect(page.locator('button[aria-label="Anwesend"]').first()).toBeVisible()

        await page.getByTestId('session-actions-trigger').click()
        await page.getByTestId('lock-session').click()

        await expect(page.getByTestId('unlock-session')).toBeVisible()
        await expect(page.locator('button[aria-label="Anwesend"]')).toHaveCount(0)

        await page.reload()
        await expect(page.getByTestId('unlock-session')).toBeVisible()
        await expect(page.locator('button[aria-label="Anwesend"]')).toHaveCount(0)

        await page.getByTestId('unlock-session').click()
        await expect(page.locator('button[aria-label="Anwesend"]').first()).toBeVisible()
    })

    /**
     * An appointment starts by opening a session from the template it belongs to, and what it has to
     * bring with it is the people: a session listing nobody cannot record anybody.
     */
    test('a session is opened from a template and lists its members', async ({managerPage: page}) => {
        await page.goto('/station/attendance/new')

        await openSheetFromTemplate(page)

        await expect(page.locator('button[aria-label="Anwesend"]').first()).toBeVisible()
    })

    /**
     * Sessions are not closed by hand - an appointment simply ends, and what makes it findable
     * afterwards is the past list. The story opens one and looks for it there by its number, since
     * the stories beside it push it down the list.
     */
    test('a session that was opened is found again among the past ones', async ({managerPage: page}) => {
        await page.goto('/station/attendance/new')

        await openSheetFromTemplate(page)
        const sessionUrl = page.url()
        const id = sessionUrl.match(/\/session\/(\d+)/)?.[1]

        await page.goto('/station/attendance/past')

        const entry = page.locator(`[data-testid="attendance-session"][data-session="${id}"]`)
        await expect(entry).toBeVisible()

        const search = page.getByTestId('attendance-past-search').locator('input')
        await search.fill('Kein solcher Bogen')
        await expect(page.getByText('Keine Anwesenheit passt zur Suche.'), 'a search that matches nothing says so')
            .toBeVisible()
        await expect(entry).toHaveCount(0)
        const title = (await page.request.get(`/api/v1/attendance/sessions/${id}`, {headers: await apiHeaders(page)})
            .then(answer => answer.json())).session.title as string
        await search.fill(title)
        await expect(entry, 'the sheet is found by its title').toBeVisible()

        await entry.click()
        await expect(page).toHaveURL(sessionUrl)
    })

    /**
     * A camp runs from a Friday evening to a Sunday afternoon and has no appointment behind it, and
     * until the sheet was asked when it runs there was no way to write one down at all: a sheet made
     * from a template began and ended at the moment it was made.
     *
     * It starts tomorrow, since a sheet closes itself a week after its end. Over several days a
     * member's times carry their day, because a time alone would name two moments.
     */
    test('a sheet is opened over several days without an appointment', async ({managerPage: page}) => {
        const start = new Date(Date.now() + 86400000)
        start.setHours(18, 0, 0, 0)
        const end = new Date(start.getTime() + 44 * 3600000)

        await page.goto('/station/attendance/new')
        await page.getByRole('button', {name: 'Erstellen'}).first().click()
        await page.getByTestId('attendance-audience-confirm').click()

        await page.getByTestId('new-session-title').fill(unique('Zeltlager'))
        await fillMoment(page.getByTestId('new-session-start'), asLocalInput(start))
        await fillMoment(page.getByTestId('new-session-end'), asLocalInput(end))
        await page.getByTestId('new-session-create').click()
        await page.waitForURL(/\/station\/attendance\/session\/\d+/)

        const sessionId = Number(page.url().match(/\/session\/(\d+)/)![1])
        const sheet = await page.request
            .get(`/api/v1/attendance/sessions/${sessionId}`, {headers: await apiHeaders(page)})
            .then(r => r.json())

        const spanHours =
            (new Date(sheet.session.endTime).getTime() - new Date(sheet.session.startTime).getTime()) / 3_600_000
        expect(spanHours).toBe(44)

        await page.locator('button[aria-label="Anwesend"]:not([disabled])').first().click()
        const memberMoment = page.locator('[data-testid^="member-row-"] [data-moment]').first()
        await expect(memberMoment).toBeVisible()
        expect(await memberMoment.locator('input[type="date"]').inputValue()).toBe(asLocalInput(start).slice(0, 10))
        expect(await memberMoment.locator('input[type="time"]').inputValue()).toBe(asLocalInput(start).slice(11, 16))
    })

    /**
     * The hours the report adds up are what a station pays against, and the clock is not always the
     * number that is owed. The sheet keeps its times and shows what a presence at it is worth.
     */
    test('what a sheet counts as is kept and reaches the report', async ({managerPage: page}) => {
        await page.goto('/station/attendance/new')
        await openSheetFromTemplate(page)
        const sessionId = Number(page.url().match(/\/session\/(\d+)/)![1])

        const counted = page.getByTestId('session-counted-hours')
        await counted.fill('3')
        await counted.blur()

        await expect.poll(async () => {
            const sheet = await page.request
                .get(`/api/v1/attendance/sessions/${sessionId}`, {headers: await apiHeaders(page)})
                .then(r => r.json())
            return sheet.session.countedMinutes
        }).toBe(180)

        await page.reload()
        await expect(page.getByTestId('session-counted-hours')).toHaveValue('3')
    })

    /**
     * Somebody who prepares an evening is credited with it: the template names who, the sheet copies
     * the rule and shows that beside their name, and the report counts the minutes. Marked as not having
     * done it, the person counts their presence alone.
     */
    test('preparation and follow-up reach the sheet and the report', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const {memberId} = await ownMember(page, 'Vorbereitung')
        const weekAgo = new Date(Date.now() - 7 * 86_400_000).toISOString().slice(0, 10)
        const backdated = await page.request.put(`/api/v1/station-members/${memberId}/join-date`, {
            headers,
            data: {joinDate: weekAgo},
        })
        expect(backdated.ok(), `the member joined before the sheet, whatever the hour (${await backdated.text()})`).toBeTruthy()
        const group = await page.request.post('/api/v1/groups', {headers, data: {name: unique('Jugendwarte')}})
        expect(group.ok(), `the story keeps a group of its own (${await group.text()})`).toBeTruthy()
        const groupId: number = (await group.json()).id
        let templateId: number | null = null
        let sessionId: number | null = null

        try {
            const joined = await page.request.put(`/api/v1/groups/${groupId}/members`, {
                headers,
                data: {memberIds: [memberId], move: false},
            })
            expect(joined.ok(), `the member joins the group (${await joined.text()})`).toBeTruthy()

            const template = await page.request.post('/api/v1/attendance/templates', {
                headers,
                data: {name: unique('Gruppenstunde')},
            })
            expect(template.ok(), `the story keeps a template of its own (${await template.text()})`).toBeTruthy()
            templateId = (await template.json()).id as number
            const rules = await page.request.put(`/api/v1/attendance/templates/${templateId}/time-rules`, {
                headers,
                data: {rules: [{
                    label: 'Jugendwart',
                    preparationMinutes: 30,
                    followUpMinutes: 15,
                    audience: {userTypes: [], groupIds: [groupId], tagIds: [], memberIds: [], mode: 'OR'},
                }]},
            })
            expect(rules.ok(), `the template takes the rule (${await rules.text()})`).toBeTruthy()

            const start = new Date(Date.now() - 2 * 3_600_000)
            const end = new Date(start.getTime() + 90 * 60_000)
            const sheet = await page.request.post(`/api/v1/attendance/templates/${templateId}/sessions`, {
                headers,
                data: {title: unique('Abend'), startTime: start.toISOString(), endTime: end.toISOString()},
            })
            expect(sheet.ok(), `the sheet is opened (${await sheet.text()})`).toBeTruthy()
            sessionId = (await sheet.json()).id as number
            const entered = await page.request.post(`/api/v1/attendance/sessions/${sessionId}/entries`, {
                headers,
                data: {memberId, source: 'EXTRA'},
            })
            expect(entered.ok(), `the member is on the sheet (${await entered.text()})`).toBeTruthy()
            const entryId: number = (await entered.json())
                .find((entry: {memberId: number}) => entry.memberId === memberId).id
            const present = await page.request.put(`/api/v1/attendance/entries/${entryId}/status`, {
                headers,
                data: {status: 'PRESENT'},
            })
            expect(present.ok(), `the member is marked present (${await present.text()})`).toBeTruthy()

            await page.goto(`/station/attendance/session/${sessionId}`)
            const note = page.getByTestId(`member-row-${memberId}`).getByTestId('extra-time-note')
            await expect(note).toContainText('+30 Min. Vorbereitung, +15 Min. Nachbereitung')

            const hoursInReport = async (): Promise<number | undefined> => {
                const params = new URLSearchParams({
                    groupIds: String(groupId),
                    from: new Date(start.getTime() - 3_600_000).toISOString(),
                    to: new Date(end.getTime() + 3_600_000).toISOString(),
                    rounding: 'exact',
                })
                const preview = await page.request.get(`/api/v1/attendance/report/preview?${params}`, {headers})
                expect(preview.ok(), `the report is built (${await preview.text()})`).toBeTruthy()
                const line = (await preview.json()).sessions
                    .find((s: {sessionId: number}) => s.sessionId === sessionId)
                expect(line, 'the sheet is in the report').toBeDefined()
                return line?.entries.find((e: {memberId: number}) => e.memberId === memberId)?.hours
            }
            expect(await hoursInReport(), 'an hour and a half plus 45 minutes').toBe(2.25)

            await note.getByTestId('extra-time-toggle').click()
            await expect(note.getByTestId('extra-time-toggle')).toHaveText('Doch gemacht')
            expect(await hoursInReport(), 'the presence alone').toBe(1.5)
        } finally {
            if (sessionId !== null) await page.request.delete(`/api/v1/attendance/sessions/${sessionId}`, {headers})
            if (templateId !== null) await page.request.delete(`/api/v1/attendance/templates/${templateId}`, {headers})
            await page.request.delete(`/api/v1/groups/${groupId}`, {headers})
        }
    })

    test('past sessions are listed', async ({managerPage: page}) => {
        await page.goto('/station/attendance/past')

        await expect(page.getByTestId('app-shell')).toBeVisible()
    })

    test('the attendance report is reachable', async ({managerPage: page}) => {
        await page.goto('/station/attendance/report')

        await expect(page.getByTestId('app-shell')).toBeVisible()
    })

    /**
     * A report exists to leave the application. The story picks a year and every member type,
     * previews it and takes the export: the file that arrives has to carry bytes, because an
     * empty download looks exactly like a successful one to everyone but the person opening it.
     */
    test('the report exports a file for the chosen period', async ({managerPage: page}) => {
        await page.goto('/station/attendance/report')

        await page.locator('select:has(option:text-is("Jahr"))').first().selectOption('year')

        await page.getByRole('button', {name: 'Typen wählen'}).click()
        await page.getByRole('button', {name: 'Alle auswählen'}).click()
        await page.getByText('Filter', {exact: true}).first().click()

        await page.getByRole('button', {name: 'Vorschau'}).click()

        const exportButton = page.getByTestId('attendance-report-export')
        await expect(exportButton).toBeVisible()
        await exportButton.click()

        await page.getByTestId('export-format-pdf').check()
        const download = page.waitForEvent('download')
        await page.getByTestId('export-format-submit').click()

        const file = await (await download).path()
        expect(file).toBeTruthy()
        expect(statSync(file!).size).toBeGreaterThan(0)
    })

    /**
     * A saved filter is a question asked again. The story saves one with two member types and two
     * groups, and it has to be accepted, listed under everything it selects, and restore all of it
     * once the page is opened afresh. Saving answered a general error for several releases because
     * the page and the server disagreed on what a filter is called, which only the two together show.
     */
    test('a saved filter comes back with every member type and group', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const groupNames = [unique('Bericht A'), unique('Bericht B')]
        const groupIds: number[] = []
        for (const name of groupNames) {
            const made = await page.request.post('/api/v1/groups', {headers, data: {name}})
            expect(made.ok(), `the group ${name} was made`).toBeTruthy()
            groupIds.push((await made.json()).id)
        }
        const presetName = unique('Filter')

        try {
            await page.goto('/station/attendance/report')

            const userTypes = page.getByTestId('attendance-report-user-types')
            await userTypes.getByRole('button', {name: 'Typen wählen'}).click()
            await page.getByRole('option', {name: 'Mitglied', exact: true}).click()
            await page.getByRole('option', {name: 'Team', exact: true}).click()
            await page.getByText('Filter', {exact: true}).first().click()

            const groups = page.getByTestId('attendance-report-groups')
            await groups.getByRole('button', {name: 'Gruppen wählen'}).click()
            for (const name of groupNames) await page.getByRole('option', {name, exact: true}).click()
            await page.getByText('Filter', {exact: true}).first().click()

            await page.getByRole('button', {name: 'Filter speichern'}).click()
            await page.getByPlaceholder('Name der Vorlage').fill(presetName)
            await page.getByRole('button', {name: 'Speichern', exact: true}).click()

            const listed = page.getByRole('button', {name: new RegExp(presetName)})
            await expect(listed).toBeVisible()
            for (const part of ['Mitglied', 'Team', ...groupNames]) await expect(listed).toContainText(part)

            const saved = await page.request.get('/api/v1/attendance/report/presets', {headers})
                .then(r => r.json())
                .then((presets: {name: string; userTypes: string[]; groupIds: number[]}[]) =>
                    presets.find(p => p.name === presetName))
            expect(saved?.userTypes).toEqual(['MEMBER', 'TEAM'])
            expect([...(saved?.groupIds ?? [])].sort()).toEqual([...groupIds].sort())

            await page.reload()
            await expect(userTypes.getByRole('button', {name: 'Typen wählen'})).toBeVisible()
            await page.getByRole('button', {name: new RegExp(presetName)}).click()

            await expect(userTypes.getByRole('button', {name: 'Mitglied, Team', exact: true})).toBeVisible()
            const bothGroups = groups.getByRole('button').first()
            for (const name of groupNames) await expect(bothGroups).toContainText(name)
        } finally {
            const presets = await page.request.get('/api/v1/attendance/report/presets', {headers})
                .then(r => r.json()) as {id: number; name: string}[]
            for (const preset of presets.filter(p => p.name === presetName)) {
                await page.request.delete(`/api/v1/attendance/report/presets/${preset.id}`, {headers})
            }
            for (const id of groupIds) await page.request.delete(`/api/v1/groups/${id}`, {headers})
        }
    })

    /**
     * A sheet handed out to be signed. The story opens one of its own, asks for the signature column
     * and room for people nobody expected, and takes the file: an export that renders nothing is a
     * download of no bytes, which is what the size shows.
     */
    test('a sheet is printed to be signed by hand', async ({managerPage: page}) => {
        await page.goto('/station/attendance/new')
        await openSheetFromTemplate(page)

        await expect(page.getByTestId('modal'), 'the dialog that opened the sheet has faded and no longer swallows presses')
            .toHaveCount(0)
        await openExport(page)

        const dialog = page.getByTestId('export-sheet-modal')
        await expect(dialog).toBeVisible()
        await dialog.getByTestId('export-signature-toggle').getByRole('switch').click()
        await dialog.getByTestId('export-status-toggle').getByRole('switch').click()
        await dialog.getByRole('spinbutton').fill('4')

        const exported = page.waitForRequest(request => request.url().includes('/export?'))
        const download = page.waitForEvent('download')
        await dialog.getByTestId('export-submit').click()

        expect((await exported).url(), 'the sheet to sign carries the status').toContain('status=true')
        const file = await (await download).path()
        expect(file).toBeTruthy()
        expect(statSync(file!).size, 'the sheet carries bytes').toBeGreaterThan(0)
    })

    test('a member does not record attendance', async ({memberPage: page}) => {
        await page.goto('/station/attendance/new')

        await expect(page.getByRole('button', {name: /Speichern|Starten/})).toHaveCount(0)
    })

    /**
     * What the sheet a station configures will look like when it is filled in.
     *
     * <p>The questions are configured as a column of rows whatever width they are given, so the
     * choice is unanswerable without seeing it drawn, and a sheet of thirty short questions was
     * thirty lines long.
     */
    test.describe('Configuration', () => {
        /** Opens the first configured sheet for editing, which is where its questions live. */
        async function openConfig(page: Page) {
            await page.goto('/station/attendance/config')
            await page.getByLabel('Bearbeiten').first().click()
            await page.waitForURL(/\/station\/attendance\/config\/edit\/\d+/)
            await page.getByTestId('attendance-field-row').first().waitFor()
        }

        test('the questions are drawn as they will be asked', async ({managerPage: page}) => {
            await openConfig(page)

            await expect(page.getByTestId('field-layout-preview')).toBeVisible()
        })

        /**
         * The questions are written in the list itself and saved together, so the width is set in
         * the question's own card, opened from its line, and read back there after a reload.
         */
        test('a question set to half a row keeps that width', async ({managerPage: page}) => {
            await openConfig(page)

            const row = page.getByTestId('attendance-field-row').first()
            const name = await row.getByTestId('question-row-name').inputValue()

            await row.getByTestId('question-row-open').click()
            await row.getByTestId('field-width').getByRole('slider').fill(HALF_STOP)
            const readBack = page.waitForResponse(response =>
                response.url().includes('/fields') && response.request().method() === 'GET')
            await page.getByRole('button', {name: 'Felder speichern'}).click()
            await readBack

            await page.reload()
            const first = page.getByTestId('attendance-field-row').first()
            await first.waitFor()

            await expect(first.getByTestId('question-row-name')).toHaveValue(name)
            await first.getByTestId('question-row-open').click()
            await expect(first.getByTestId('field-width').getByRole('slider')).toHaveValue(HALF_STOP)
        })

        /**
         * Deleting a question of a sheet only archives it. The story answers it on a closed sheet
         * first, deletes it in the configuration and then opens that sheet again, where the answer
         * has to stand under the question's name as before.
         */
        test('a deleted question keeps its answer on the sheets that gave one', async ({managerPage: page}) => {
            const headers = await apiHeaders(page)
            const topic = unique('Thema')
            const answer = unique('Knoten')

            const template = await page.request
                .post('/api/v1/attendance/templates', {headers, data: {name: unique('Archivbogen')}})
                .then(response => response.json())
            const field = await page.request
                .post(`/api/v1/attendance/templates/${template.id}/fields`, {
                    headers,
                    data: {name: topic, fieldType: 'TEXT', config: {}, position: 0},
                })
                .then(response => response.json())
                .then((fields: {id: number; name: string}[]) => fields.find(entry => entry.name === topic)!)
            const created = await page.request.post(`/api/v1/attendance/templates/${template.id}/sessions`, {
                headers,
                data: {title: unique('Archivabend')},
            })
            expect(created.status(), `the sheet is opened (${await created.text()})`).toBe(201)
            const sessionId = (await created.json()).id
            const answered = await page.request.put(`/api/v1/attendance/sessions/${sessionId}/fields`, {
                headers,
                data: {fields: [{fieldId: field.id, value: JSON.stringify(answer)}]},
            })
            expect(answered.ok(), `the question is answered (${await answered.text()})`).toBeTruthy()
            await page.request.post(`/api/v1/attendance/sessions/${sessionId}/lock`, {headers})

            await page.goto(`/station/attendance/config/edit/${template.id}`)
            const row = page.getByTestId('attendance-field-row').first()
            await expect(row.getByTestId('question-row-name'), 'the sheet asks the one question').toHaveValue(topic)
            await row.getByLabel('Löschen').click()
            const confirm = page.getByTestId('modal')
            await expect(confirm, 'the question says it is archived').toContainText('archiviert')
            await confirm.locator('[data-confirm]').click()
            await expect(page.getByTestId('attendance-field-row'), 'the question is gone from the configuration')
                .toHaveCount(0)

            await page.goto(`/station/attendance/session/${sessionId}`)
            await expect(page.getByText(topic), 'the sheet still names the question').toBeVisible()
            await expect(page.getByText(answer), 'and still shows its answer').toBeVisible()

            await page.request.delete(`/api/v1/attendance/templates/${template.id}`, {headers})
        })
    })
})
