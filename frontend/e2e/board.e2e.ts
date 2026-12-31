/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {below} from './fixtures/address'
import type {Page} from '@playwright/test'
import {test, expect, apiHeaders, pageAsThrowaway, stationOf} from './fixtures/auth'
import {groupHolding} from './fixtures/groupHolding'
import {ownMember} from './fixtures/ownMember'
import {unique, uniqueKey} from './fixtures/unique'
import {offeredMembers, openMemberMenu, pickFirstMember} from './fixtures/memberMenu'

/**
 * Every story creates its own board rather than reaching for a seeded one: a ticket is addressed
 * through its board, and two stories sharing a board would be two stories writing into the same
 * lanes.
 */
async function createBoard(page: Page): Promise<string> {
    const board = unique('Board')
    const key = uniqueKey()

    await page.goto('/org/boards/manage')
    await page.getByRole('button', {name: 'Board erstellen'}).click()

    const fields = page.getByRole('textbox')
    await fields.nth(0).fill(board)
    await fields.nth(1).fill(key)
    await page.getByRole('button', {name: 'Erstellen'}).last().click()

    await page.waitForURL(new RegExp(`/org/boards/${key}`, 'i'))
    return key
}

/** A ticket on that board, left open on its own page - which is where creating one lands. */
async function createTicket(page: Page, key: string): Promise<string> {
    const ticket = unique('Ticket')

    await page.goto(`/org/boards/${key}/tickets/new`)
    await page.getByRole('textbox').first().fill(ticket)

    const description = page.locator('[contenteditable="true"]').first()
    await description.click()
    await page.keyboard.type('Von der Story angelegt.')

    await page.getByRole('button', {name: 'Erstellen', exact: true}).click()
    await expect(page.getByText(ticket).first()).toBeVisible()
    return ticket
}

test.describe('Boards', () => {
    test('a board is created and opens', async ({managerPage: page}) => {
        await createBoard(page)

        await expect(page.getByTestId('app-shell')).toBeVisible()
    })

    test('a ticket is created on a board', async ({managerPage: page}) => {
        const key = await createBoard(page)

        await createTicket(page, key)
    })

    /**
     * A ticket carries the conversation about it, which is most of what a board is for. The comment
     * box is a rich text editor, so it is typed into rather than filled.
     */
    test('a ticket takes a comment', async ({managerPage: page}) => {
        const comment = unique('Kommentar')

        const key = await createBoard(page)
        await createTicket(page, key)

        await page.getByRole('tab', {name: /Kommentare/}).click()
        await page.locator('[contenteditable="true"]').last().click()
        await page.keyboard.type(comment)
        await page.getByRole('button', {name: 'Absenden'}).click()

        await expect(page.getByText(comment).first()).toBeVisible()
    })

    /**
     * A ticket comment belongs to whoever wrote it. Its author puts it right and takes it back from
     * the ticket's comments, and the count on the tab follows what is left.
     */
    test('the author changes and removes their ticket comment', async ({managerPage: page}) => {
        const first = unique('Kommentar')
        const second = unique('Korrektur')

        const key = await createBoard(page)
        await createTicket(page, key)

        await page.getByRole('tab', {name: /Kommentare/}).click()
        await page.locator('[contenteditable="true"]').last().click()
        await page.keyboard.type(first)
        await page.getByRole('button', {name: 'Absenden'}).click()

        const written = page.locator('[id^="comment-"]').filter({hasText: first})
        await expect(written).toHaveCount(1)
        const comment = page.locator(`#${await written.getAttribute('id')}`)
        await expect(page.getByRole('tab', {name: 'Kommentare (1)'})).toBeVisible()
        await comment.getByRole('button', {name: 'Bearbeiten', exact: true}).click()
        await comment.locator('[contenteditable="true"]').click()
        await page.keyboard.press('ControlOrMeta+A')
        await page.keyboard.type(second)
        await comment.getByRole('button', {name: 'Speichern', exact: true}).click()

        await expect(comment).toContainText(second)
        await expect(comment).toContainText('bearbeitet')
        await comment.getByRole('button', {name: 'Löschen', exact: true}).click()
        await expect(page.locator('[id^="comment-"]').filter({hasText: second})).toHaveCount(0)
        await expect(page.getByRole('tab', {name: 'Kommentare (0)'})).toBeVisible()
    })

    /**
     * Work moving along is what a board is. The lane is changed from the ticket rather than by
     * dragging its card: the same call sits behind both, and a story that drags would be measuring
     * the mouse.
     */
    test('a ticket moves to another lane and stays there', async ({managerPage: page}) => {
        const key = await createBoard(page)
        await createTicket(page, key)

        await page.getByText('Offen', {exact: true}).first().click()
        await page.getByText('In Arbeit', {exact: true}).first().click()

        await expect(page.getByText('In Arbeit', {exact: true}).first()).toBeVisible()

        await page.reload()
        await expect(page.getByText('In Arbeit', {exact: true}).first()).toBeVisible()
        await expect(page.getByText('Offen', {exact: true})).toHaveCount(0)
    })

    /**
     * A ticket nobody owns is a ticket nobody does. Assigning it is one click on the line that shows
     * so, and the name it then carries is what the board shows on the card.
     *
     * The save is awaited before the reload, which would otherwise tear the request down before it
     * leaves. Whoever the menu offers first is taken, since the station's people change as other
     * stories run, and the board is given longer than the default wait to draw from its requests.
     */
    test('a ticket is assigned to a member', async ({managerPage: page}) => {
        const key = await createBoard(page)
        await createTicket(page, key)

        await page.getByText('Nicht zugewiesen').first().click()

        const assignee = page.getByTestId('ticket-assignee')

        const saved = page.waitForResponse(
            response => response.request().method() === 'PUT'
                && /\/tickets\/\d+$/.test(new URL(response.url()).pathname),
        )
        const name = await pickFirstMember(assignee)
        expect((await saved).status()).toBe(200)

        await page.reload()
        await expect(page.getByTestId('app-shell')).toBeVisible()
        await expect(page.getByText(name).first()).toBeVisible({timeout: 30000})
        await expect(page.getByText('Nicht zugewiesen')).toHaveCount(0)
    })

    /**
     * The one member menu, driven the way somebody in a hurry drives it.
     *
     * <p>Every place the product asks which member is this menu, and the ticket's assignee is where
     * it does the most: it opens by itself, it may be emptied, and picking somebody saves at once. The
     * rules it has to keep are that there is always a search, that the rows come in first-name order,
     * that the keyboard reaches them, and that Escape leaves without choosing anybody.
     *
     * <p>Nobody in particular is picked. Who belongs to the seeded station changes as the other
     * stories create people, so the story reads a name off the menu and then types part of it back.
     * The menu opens with the empty answer highlighted, so one press down reaches that person.
     */
    test('a member is found by typing and taken with the keyboard', async ({managerPage: page}) => {
        const key = await createBoard(page)
        await createTicket(page, key)

        await page.getByText('Nicht zugewiesen').first().click()
        const assignee = page.getByTestId('ticket-assignee')
        await openMemberMenu(assignee)

        const search = page.getByTestId('member-select-search').getByRole('searchbox')
        await expect(search, 'a member menu always offers a search').toBeVisible()

        await expect(page.getByTestId('member-select-empty'),
            'a ticket may be left unassigned, so this menu offers the empty answer').toBeVisible()

        const people = await offeredMembers(assignee)
        expect(people.length, 'the station has somebody to hand the ticket to').toBeGreaterThan(0)
        expect(people, 'the menu lists people by their first name')
            .toEqual([...people].sort((one, other) => one.localeCompare(other, 'de', {sensitivity: 'base'})))

        await search.press('Escape')
        await expect(page.getByTestId('member-select-panel')).toBeHidden()
        await expect(page.getByText('Nicht zugewiesen').first(), 'Escape leaves the ticket as it was').toBeVisible()

        const wanted = people[0]!
        await page.getByText('Nicht zugewiesen').first().click()
        await openMemberMenu(assignee)
        await search.fill(wanted.split(' ')[0]!)
        await expect(page.getByTestId('member-select-option').first()).toContainText(wanted)

        const saved = page.waitForResponse(
            response => response.request().method() === 'PUT'
                && /\/tickets\/\d+$/.test(new URL(response.url()).pathname),
        )
        await search.press('ArrowDown')
        await search.press('Enter')
        expect((await saved).status()).toBe(200)

        await page.reload()
        await expect(page.getByTestId('app-shell')).toBeVisible()
        await expect(page.getByText(wanted).first()).toBeVisible({timeout: 30000})
        await expect(page.getByText('Nicht zugewiesen')).toHaveCount(0)
    })

    /**
     * A ticket often needs a list of its own, and the point of ticking one is that the tick is
     * still there tomorrow.
     */
    test('a ticket carries a checklist whose ticks are kept', async ({managerPage: page}) => {
        const item = unique('Punkt')

        const key = await createBoard(page)
        await createTicket(page, key)

        await page.getByRole('button', {name: 'Zum Ticket hinzufügen', exact: true}).click()
        await page.getByText('Checkliste').last().click()

        await page.getByPlaceholder('Punkt hinzufügen').fill(item)
        await page.getByRole('button', {name: 'Hinzufügen', exact: true}).first().click()
        await expect(page.getByText(item)).toBeVisible()

        await page.getByRole('checkbox').first().click()

        await page.reload()
        await expect(page.getByRole('checkbox').first()).toBeChecked()
    })

    /**
     * The backlog is where work waits that nobody has planned yet. It is switched on per board, and
     * a ticket put there leaves the lanes and is found on the backlog page.
     */
    test('a ticket put in the backlog leaves the board and is found there', async ({managerPage: page}) => {
        const key = await createBoard(page)
        const ticket = await createTicket(page, key)

        await page.goto(`/org/boards/${key}/settings`)
        await page.getByText('Backlog', {exact: true}).locator('xpath=following-sibling::button').click()
        await expect(page.getByText('Gespeichert')).toBeVisible()

        await page.goto(`/org/boards/${key}`)
        await page.getByText(ticket).first().click()
        await page.waitForURL(/\/tickets\/[\w-]+/i)

        await page.getByText('Offen', {exact: true}).first().click()
        await page.getByText('Backlog', {exact: true}).last().click()

        await page.goto(`/org/boards/${key}/backlog`)
        await expect(page.getByText(ticket).first()).toBeVisible()

        await page.goto(`/org/boards/${key}`)
        await expect(page.getByText(ticket)).toHaveCount(0)
    })

    /**
     * Nothing archives a ticket by hand: the archive holds whatever has sat in the last lane longer
     * than the board's own number of days. So the story reads it on a seeded board, whose tickets
     * the seeder ages for exactly this, and holds it to listing them under the board's name.
     */
    test('the archive of a board lists what has been done for a while', async ({managerPage: page}) => {
        await page.goto('/org/boards')

        const board = page.locator('main [class*="cursor-pointer"]').first()
        await expect(board).toBeVisible()
        await board.click()
        await page.waitForURL(/\/org\/boards\/[^/]+(\?[^#]*)?$/)

        await page.goto(below(page.url(), 'archived'))
        await expect(page.getByText(/archiviert/).first()).toBeVisible()
    })

    /**
     * A ticket is addressed by its board and its number, so a notice about a mention in one of its
     * comments has to name both. The story presses the notice instead of reading its address: a
     * link that names the ticket by its id alone leaves the address unbuildable, and that is only
     * visible on the press. Whoever is mentioned is a member of the story's own who may use boards, since
     * the ticket's page opens to nobody else. Where the press lands is then opened by the organiser, which
     * is what shows the address really is the ticket's own.
     */
    test('a mention in a ticket comment leads to the ticket', async ({browser, request, managerPage}) => {
        const managerHeaders = await apiHeaders(managerPage)
        const mentioned = await ownMember(managerPage, 'Boardmitglied')
        const groupId = await groupHolding(managerPage, managerHeaders, 'BOARD_USE', mentioned.memberId)
        const stationId = await stationOf(managerPage) ?? undefined
        const memberPage = await pageAsThrowaway(browser, request, [], {email: mentioned.email, stationId})

        try {
            const memberHeaders = await apiHeaders(memberPage)
            const session = await memberPage.request.get('/api/v1/session', {headers: memberHeaders})
            expect(session.ok(), `the member has a session to be named by (${await session.text()})`).toBeTruthy()
            const reader = await session.json()
            const mention = `@[${reader.stationId}/${reader.member.uid}:Mitglied]`

            const key = await createBoard(managerPage)
            const ticket = await createTicket(managerPage, key)
            await managerPage.waitForURL(/\/tickets\/\d+/)
            const ticketNumber = Number(managerPage.url().match(/\/tickets\/(\d+)/)![1])

            const written = await managerPage.request.post(`/api/v1/boards/${key}/tickets/${ticketNumber}/comments`, {
                headers: managerHeaders,
                data: {parentId: null, content: `${mention} sieh dir das an`},
            })
            expect(written.ok(), `the organiser wrote a comment (${await written.text()})`).toBeTruthy()
            const commentId = (await written.json()).id

            await memberPage.goto('/org/dashboard/overview')
            const notice = memberPage.getByTestId('notification-entry').filter({hasText: `${key}-${ticketNumber}`})
            await expect(notice).toHaveCount(1, {timeout: 15000})

            await notice.click()
            await memberPage.waitForURL(
                new RegExp(`/org/boards/${key}/tickets/${ticketNumber}\\?.*comment=${commentId}`, 'i'))

            await managerPage.goto(memberPage.url())
            await expect(managerPage.getByText(ticket).first()).toBeVisible({timeout: 30000})
        } finally {
            await memberPage.context().close()
            await managerPage.request.delete(`/api/v1/groups/${groupId}`, {headers: managerHeaders})
        }
    })

    /** Boards are not open to everyone: whoever may not use them is offered none. */
    test('a member without the right reaches no board', async ({memberPage: page}) => {
        await page.goto('/org/boards')

        await page.waitForURL(/\/org\/dashboard\/overview/)
        await expect(page.getByRole('button', {name: 'Board erstellen'})).toHaveCount(0)
    })
})
