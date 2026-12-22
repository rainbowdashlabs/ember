/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {below} from './fixtures/address'
import type {Browser, Page} from '@playwright/test'
import {apiHeaders, pageAsThrowaway, test, expect} from './fixtures/auth'
import {cast} from './fixtures/cast'
import {pickFirstMember, pickMemberByName} from './fixtures/memberMenu'
import {sidebarEntry} from './fixtures/sidebar'
import {unique} from './fixtures/unique'

/**
 * A catalogue of its own, because everything else in the quiz hangs off one: a story that added
 * its category or its question to a seeded catalogue would be reading whatever the story before it
 * left behind.
 */
async function createCatalogue(page: Page): Promise<string> {
    const catalogue = unique('Katalog')

    await page.goto('/org/quiz/catalogs')
    await page.getByRole('button', {name: 'Neuer Katalog'}).click()
    await page.getByRole('textbox').first().fill(catalogue)
    await page.getByRole('button', {name: /Speichern|Erstellen|Anlegen/}).last().click()

    await expect(page.getByText(catalogue).first()).toBeVisible()
    return catalogue
}

/** Opens the catalogue by its name, which is what the list offers to click. */
async function openCatalogue(page: Page, catalogue: string): Promise<void> {
    await page.getByText(catalogue).first().click()
    await page.waitForURL(/\/org\/quiz\/catalogs\/\d+/)
}

/** Both halves of the quiz are open to whoever configures them. */
test.describe('Quiz', () => {
    test('a question catalogue is created', async ({managerPage: page}) => {
        await createCatalogue(page)
    })

    /** A catalogue opens on its categories, which is where its questions live. */
    test('a created catalogue opens', async ({managerPage: page}) => {
        await openCatalogue(page, await createCatalogue(page))

        await expect(page.getByTestId('app-shell')).toBeVisible()
    })

    /**
     * A row that opens a page carries the address of that page, which is what lets a reader open it
     * in a tab of its own, reach it with the keyboard and hear it announced as a link. The story
     * therefore reads the address off the row and goes there directly instead of pressing it. The
     * story above still presses the row and still passes, which is the whole point.
     */
    test('a catalogue row carries the address of the catalogue', async ({managerPage: page}) => {
        const catalogue = await createCatalogue(page)

        const row = page.getByRole('link', {name: new RegExp(catalogue)}).first()
        const address = await row.getAttribute('href')
        expect(address).toMatch(/\/org\/quiz\/catalogs\/\d+/)

        await page.goto(address!)
        await expect(page.getByTestId('app-shell')).toBeVisible()
    })

    /**
     * A catalogue holds its questions in categories. A new category is offered when writing a question, and once a
     * question carries it the catalogue lists it with the number of its questions.
     */
    test('a category is added to a catalogue', async ({managerPage: page}) => {
        const category = unique('Kategorie')
        const question = unique('Frage')

        await openCatalogue(page, await createCatalogue(page))

        await page.getByRole('button', {name: 'Neue Kategorie'}).click()
        await page.getByPlaceholder('Kategoriename').fill(category)
        await page.getByRole('button', {name: /Speichern|Erstellen|Anlegen|Neue Kategorie/}).last().click()

        await page.getByRole('button', {name: 'Neue Frage'}).click()
        await page.getByPlaceholder('Fragetext').fill(question)
        await page.locator('select').filter({has: page.locator('option', {hasText: category})}).selectOption({label: category})
        await page.getByRole('button', {name: 'Speichern'}).last().click()

        await expect(page.getByText(question).first()).toBeVisible()
        const listed = page.getByTestId('catalog-category').filter({hasText: category})
        await expect(listed).toBeVisible()
        await expect(listed).toContainText('1')
    })

    /**
     * A catalogue without questions asks nothing, so this is the story the whole feature rests on.
     * The question is written and the page reloaded: what the editor still shows after a reload is
     * what actually reached the catalogue.
     */
    test('a question is added to a catalogue and stays there', async ({managerPage: page}) => {
        const question = unique('Frage')

        await openCatalogue(page, await createCatalogue(page))

        await page.getByRole('button', {name: 'Neue Frage'}).click()
        await page.getByPlaceholder('Fragetext').fill(question)
        await page.getByRole('button', {name: 'Speichern'}).last().click()

        await expect(page.getByText(question).first()).toBeVisible()

        await page.reload()
        await expect(page.getByText(question).first()).toBeVisible()
    })

    /**
     * A question offering answers to pick from, written one answer to a row of its own, with the
     * right one marked beside it. The rows are the list every choice question in Ember is written
     * in; what is the quiz's own is the mark, and it has to survive being saved. A comma is a character
     * in an answer here, not a separator between two of them.
     */
    test('a multiple choice question keeps its answers and which of them is right', async ({managerPage: page}) => {
        const question = unique('Frage')

        await openCatalogue(page, await createCatalogue(page))

        await page.getByRole('button', {name: 'Neue Frage'}).click()
        await page.getByPlaceholder('Fragetext').fill(question)

        await page.getByTestId('question-option-0').fill('Wasser, Schaum')
        await page.getByTestId('question-option-add').click()
        await page.getByTestId('question-option-1').fill('Sand')

        await page.getByRole('button', {name: 'Richtige Antwort'}).first().click()
        await page.getByRole('button', {name: 'Speichern'}).last().click()

        await expect(page.getByText(question).first()).toBeVisible()

        await page.reload()
        await page.getByText(question).first().click()
        await expect(page.getByTestId('question-option-0'), 'the comma stayed inside the answer')
            .toHaveValue('Wasser, Schaum')
        await expect(page.getByTestId('question-option-1')).toHaveValue('Sand')
    })

    /**
     * A test sheet is assembled rather than written: it defines how many questions to draw from which
     * catalogue, and the questions are picked when somebody sits it. The story builds one section
     * over the catalogue it just filled and finds the sheet again in the list afterwards. A fresh
     * section has no sources yet; the catalogue select is distinguished from the category select beside
     * it by the choice it offers.
     */
    test('a test sheet is assembled from a catalogue', async ({managerPage: page}) => {
        const question = unique('Frage')
        const sheet = unique('Test')
        const section = unique('Abschnitt')

        const catalogue = await createCatalogue(page)
        await openCatalogue(page, catalogue)
        await page.getByRole('button', {name: 'Neue Frage'}).click()
        await page.getByPlaceholder('Fragetext').fill(question)
        await page.getByRole('button', {name: 'Speichern'}).last().click()
        await expect(page.getByText(question).first()).toBeVisible()

        await page.goto('/org/quiz/tests/create')
        await page.getByPlaceholder('Name des Tests').fill(sheet)

        await page.getByRole('button', {name: 'Abschnitt hinzufügen'}).click()
        await page.getByPlaceholder('Titel des Abschnitts').fill(section)

        await page.getByRole('button', {name: 'Quelle hinzufügen'}).click()
        await page.locator('select:has(option:text-is("Katalog wählen"))').first()
            .selectOption({label: catalogue})
        await expect(page.getByText(/höchstens \d+/).first()).toBeVisible()

        await page.getByRole('button', {name: 'Speichern'}).click()

        await page.goto('/org/quiz/tests')
        await expect(page.getByText(sheet).first()).toBeVisible()
    })

    /**
     * A catalogue is often already written down somewhere else, so it can arrive as a file. The
     * story walks the whole wizard - file, columns, preview, import - because each step can refuse
     * on its own, and then looks for the imported question in the catalogue itself. The file uses
     * commas, the separator the wizard offers first.
     */
    test('questions are imported from a file', async ({managerPage: page}) => {
        const question = unique('Importfrage')

        const catalogue = await createCatalogue(page)
        await openCatalogue(page, catalogue)
        await page.goto(below(page.url(), 'import'))

        await page.setInputFiles('input[type="file"]', {
            name: 'fragen.csv',
            mimeType: 'text/csv',
            buffer: Buffer.from(`Frage,Antwort\n${question},Eine Antwort\n`, 'utf-8'),
        })

        await page.getByRole('button', {name: 'Weiter'}).click()

        await page.locator('select:has(option:text-is("Frage"))').first().selectOption({label: 'Frage'})
        await page.getByRole('button', {name: 'Vorschau'}).click()

        await page.getByRole('button', {name: 'Importieren'}).click()

        await expect(page.getByText(/1 Fragen importiert/)).toBeVisible()

        await page.goto('/org/quiz/catalogs')
        await openCatalogue(page, catalogue)
        await expect(page.getByText(question).first()).toBeVisible()
    })

    test('the test sheets are reachable', async ({managerPage: page}) => {
        await page.goto('/org/quiz/tests')

        await expect(page.getByTestId('app-shell')).toBeVisible()
        expect(page.url()).toContain('/org/quiz/tests')
    })

    /**
     * The point of a test sheet is somebody sitting it. The seeded station carries an active one,
     * and a member is offered it directly in the list. Sitting a test is not a link, because the
     * attempt begins with the press, so the row stays a press and carries an identifier for the
     * story to aim at.
     *
     * The paper is handed in unanswered on purpose: what the story holds is that a member can sit
     * a test and give it back, not that they know the answers. Handing in is offered once every
     * question was opened, so the story leafs through them first, and it asks once more, with the
     * same words on the confirming button.
     */
    test('a member sits an active test and hands it in', async ({memberPage: page}) => {
        await page.goto('/org/quiz/tests')

        const row = page.getByTestId('test-entry').first()
        await expect(row).toBeVisible()

        await row.getByRole('button', {name: 'Test schreiben'}).click()

        await page.waitForURL(/\/org\/quiz\/tests\/\d+\/take/)

        const next = page.getByRole('button', {name: 'Weiter', exact: true})
        await expect(next).toBeVisible()
        while (await next.isEnabled()) await next.click()

        await page.getByRole('button', {name: 'Test abgeben'}).first().click()
        await page.getByRole('button', {name: 'Test abgeben'}).last().click()

        await expect(page.getByText('Abgegeben').first()).toBeVisible()
    })

    /** Training asks questions without recording an attempt, so it is open to everyone. */
    test('a member reaches the training', async ({memberPage: page}) => {
        await page.goto('/org/quiz/training')

        await expect(page.getByTestId('app-shell')).toBeVisible()
    })
})

/** What a paper story needs of its test: the test, and the text of the one right answer. */
interface PaperTest {
    id: number
    title: string
    rightAnswer: string
}

/** Asks the backend as the page's person and answers with what it sent back, failing on a refusal. */
async function api<T>(page: Page, method: 'get' | 'post' | 'put', path: string, data?: unknown): Promise<T> {
    const headers = await apiHeaders(page)
    const response = await page.request[method](`/api/v1${path}`, {headers, data})
    expect(response.ok(), `${method.toUpperCase()} ${path} answered ${response.status()}`).toBe(true)
    const text = await response.text()
    return (text ? JSON.parse(text) : undefined) as T
}

/**
 * An active test of one multiple choice question, built through the backend. Printing and entering
 * a sheet are the stories here, not assembling a test, which has a story of its own above. A test of
 * its own also means nobody has an attempt at it yet, so any member can be the writer of its sheet.
 */
async function activeTestOfOne(page: Page): Promise<PaperTest> {
    const rightAnswer = unique('Richtig')
    const catalog = await api<{id: number}>(page, 'post', '/quiz/catalogs', {name: unique('Papierkatalog')})
    const category = await api<{id: number}>(page, 'post', '/quiz/categories', {name: unique('Papierkategorie')})
    await api(page, 'post', `/quiz/catalogs/${catalog.id}/questions`, {
        title: unique('Papierfrage'),
        quizQuestionType: 'MULTIPLE_CHOICE',
        categoryId: category.id,
        points: 1,
        config: {options: [{text: rightAnswer, correct: true}, {text: unique('Falsch'), correct: false}], pointsPerCorrect: 1},
    })
    const title = unique('Papiertest')
    const test = await api<{id: number}>(page, 'post', '/quiz/tests', {title})
    await api(page, 'put', `/quiz/tests/${test.id}/sections`, [
        {title: unique('Teil'), sources: [{catalogId: catalog.id, categoryIds: [category.id], questionCount: 1}]},
    ])
    await api(page, 'post', `/quiz/tests/${test.id}/activate`)
    return {id: test.id, title, rightAnswer}
}

/** Prints one blank sheet of a test as the PDF the dialog hands out, and answers with the sheet's code. */
async function printBlankSheet(page: Page, testId: number): Promise<string> {
    const headers = await apiHeaders(page)
    const response = await page.request.post(`/api/v1/quiz/tests/${testId}/paper-sheets`, {headers, data: {count: 1}})
    expect(response.status()).toBe(200)
    expect(response.headers()['content-type']).toContain('application/pdf')

    const sheets = await api<{code: string}[]>(page, 'get', `/quiz/tests/${testId}/paper-sheets`)
    expect(sheets).toHaveLength(1)
    return sheets[0]!.code
}

/**
 * Takes a fresh protocol as the test's practical part, which starts the test's own run, so entering a sheet also
 * puts the writer on that run. The protocol is made for the story, since a seeded one is shared.
 */
async function withPracticalRun(page: Page, testId: number): Promise<void> {
    const protocol = await api<{id: number}>(page, 'post', '/protocols', {name: unique('Praxisprotokoll')})
    await api(page, 'put', `/quiz/tests/${testId}/practical`, {protocolId: protocol.id, passThreshold: null})
}

/**
 * Enters a blank sheet the way its QR code leads there: the entry page opens by the code, a writer is
 * chosen, the right answer is ticked and the sheet is sent. The grading page of the new attempt opens,
 * and the attempt's id is answered. Without a writer named, the first member offered writes it.
 */
async function enterSheet(page: Page, code: string, rightAnswer: string, writer?: string): Promise<number> {
    await page.goto(`/org/quiz/paper/${code}`)
    await expect(page.getByTestId('paper-entry-form')).toBeVisible()

    if (writer) await pickMemberByName(page.getByTestId('paper-writer'), writer)
    else await pickFirstMember(page.getByTestId('paper-writer'))
    await page.getByLabel(rightAnswer).check()
    await page.getByRole('button', {name: 'Bogen eintragen'}).click()

    await page.waitForURL(/\/org\/quiz\/tests\/\d+\/evaluate\/\d+/)
    return Number(new URL(page.url()).pathname.split('/').pop())
}

/**
 * Tests also go out on paper: sheets are printed with a code each, and what comes back is entered by
 * its code and kept as an attempt like one written on screen.
 */
test.describe('Quiz on paper', () => {
    /**
     * The whole round of one sheet. It is printed, waits in the test's sheet list as open, is entered
     * by its code with a writer chosen for the blank sheet, and then shows as entered. The attempt it
     * became carries the paper mark on its grading page and in the attempt list.
     */
    test('a printed sheet is entered by its code and becomes a marked attempt', async ({managerPage: page}) => {
        const paperTest = await activeTestOfOne(page)
        const code = await printBlankSheet(page, paperTest.id)

        await page.goto(`/org/quiz/tests/${paperTest.id}`)
        await page.getByRole('tab', {name: 'Ergebnisse'}).click()
        const list = page.getByTestId('paper-sheet-list')
        await expect(list.getByTestId('paper-sheet').filter({hasText: code})).toContainText('Offen')

        await enterSheet(page, code, paperTest.rightAnswer)
        await expect(page.getByTestId('paper-attempt-badge')).toBeVisible()

        await page.goto(`/org/quiz/tests/${paperTest.id}`)
        await page.getByRole('tab', {name: 'Ergebnisse'}).click()
        await expect(list.getByTestId('paper-sheet').filter({hasText: code})).toContainText('Eingetragen')
        await expect(page.getByTestId('paper-attempt-badge').first()).toBeVisible()
    })

    /**
     * A test with a practical part puts the writer of an entered sheet on its run, and the grading page
     * then shows the practice as open next to the theory until the run has a result.
     */
    test('an entered sheet of a test with a practical part waits for the practice', async ({managerPage: page}) => {
        const paperTest = await activeTestOfOne(page)
        await withPracticalRun(page, paperTest.id)
        const code = await printBlankSheet(page, paperTest.id)

        await enterSheet(page, code, paperTest.rightAnswer)

        await expect(page.getByTestId('practical-result')).toContainText('Offen')
    })

    /**
     * Somebody who makes a test up at home sits no practical part: a test manager waives it from the attempt's menu,
     * and the attempt list then marks the attempt as one without practical part instead of waiting for the practice.
     */
    test('a waived practical part no longer leaves the attempt waiting for the practice', async ({managerPage: page}) => {
        const paperTest = await activeTestOfOne(page)
        await withPracticalRun(page, paperTest.id)
        const code = await printBlankSheet(page, paperTest.id)
        const attemptId = await enterSheet(page, code, paperTest.rightAnswer)

        await page.goto(`/org/quiz/tests/${paperTest.id}`)
        await page.getByRole('tab', {name: 'Ergebnisse'}).click()
        await expect(page.getByTestId('attempt-result').first()).toContainText('Praxis offen')

        await page.getByTestId(`attempt-actions-${attemptId}-trigger`).click()
        await page.getByTestId('attempt-waive-practical').click()

        await expect(page.getByTestId('attempt-practical-waived').first()).toBeVisible()
        await expect(page.getByTestId('attempt-result').first()).not.toContainText('Praxis offen')
    })
})

/** The id at the end of a catalogue's address. */
function catalogueIdOf(page: Page): number {
    const match = /\/org\/quiz\/catalogs\/(\d+)/.exec(page.url())
    if (!match) throw new Error(`Not on a catalogue page: ${page.url()}`)
    return Number(match[1])
}

/**
 * An active test drawing the one question of a catalogue, built through the backend. The source names
 * no category, so it draws from the whole catalogue, which holds only the question the story wrote.
 */
async function activeTestOver(page: Page, catalogueId: number): Promise<number> {
    const test = await api<{id: number}>(page, 'post', '/quiz/tests', {title: unique('Lückentest')})
    await api(page, 'put', `/quiz/tests/${test.id}/sections`, [
        {title: unique('Teil'), sources: [{catalogId: catalogueId, categoryIds: [], questionCount: 1}]},
    ])
    await api(page, 'post', `/quiz/tests/${test.id}/activate`)
    return test.id
}

/** A gap question is written as one sentence with its answers in brackets. */
test.describe('Quiz gap questions', () => {
    /**
     * The editor reads the answer out of the brackets: the preview shows a numbered blank and the answer
     * below it, and once saved the catalogue lists the question by its sentence rather than by the title
     * every gap question shares. The question is then sat in a test and its gap answered, and the answer
     * is graded right without anybody marking it.
     */
    test('a gap question is written in brackets, listed by its sentence and graded right', async ({managerPage: page}) => {
        const marker = unique('Satz')
        const sentence = `${marker}: Ein C-Schlauch ist [15 Meter] lang.`

        await openCatalogue(page, await createCatalogue(page))
        const catalogueId = catalogueIdOf(page)

        await page.getByRole('button', {name: 'Neue Frage'}).click()
        await page.locator('select:has(option:text-is("Lückentext"))').first().selectOption({label: 'Lückentext'})
        await page.getByRole('textbox', {name: 'Lückentext'}).fill(sentence)

        const preview = page.getByTestId('gap-text-preview')
        await expect(preview.getByTestId('gap-blank')).toHaveText('1')
        await expect(preview.getByTestId('gap-answers')).toHaveText('15 Meter')

        await page.getByRole('button', {name: 'Speichern'}).last().click()

        const row = page.getByTestId('gap-text').filter({hasText: marker}).first()
        await expect(row).toHaveText(`${marker}: Ein C-Schlauch ist 15 Meter lang.`)
        await expect(row.getByTestId('gap-answer')).toHaveText('15 Meter')

        const testId = await activeTestOver(page, catalogueId)
        const attempt = await api<{attempt: {id: number}; questions: {questionId: number}[]}>(page, 'post', `/quiz/tests/${testId}/start`)
        const questionId = attempt.questions[0]!.questionId
        await api(page, 'post', `/quiz/attempts/${attempt.attempt.id}/answer`, {
            questionId,
            answer: JSON.stringify({gaps: {'0': '15 Meter'}}),
        })
        await api(page, 'post', `/quiz/attempts/${attempt.attempt.id}/submit`)

        const graded = await api<{answers: {questionId: number; points: number | null; graded: boolean}[]}>(
            page, 'get', `/quiz/attempts/${attempt.attempt.id}`)
        const answer = graded.answers.find(entry => entry.questionId === questionId)
        expect(answer?.graded).toBe(true)
        expect(answer?.points).toBe(1)
    })

    /**
     * Training is handed the whole question, answers included, so it can show them afterwards. The sentence
     * still reaches the learner with a field where the brackets stood, as a test shows it, and the answer
     * appears nowhere on the page before it is asked for.
     */
    test('training shows a gap question without its answer', async ({managerPage: page}) => {
        const marker = unique('Übungssatz')
        const catalogue = unique('Übungskatalog')
        const created = await api<{id: number}>(page, 'post', '/quiz/catalogs', {name: catalogue, trainingEnabled: true})
        await api(page, 'post', `/quiz/catalogs/${created.id}/questions`, {
            quizQuestionType: 'FILL_IN_THE_BLANK',
            title: marker,
            config: {text: `${marker}: Ein C-Schlauch ist [15 Meter] lang.`, answers: ['15 Meter'], pointsPerCorrect: 1},
        })

        await page.goto('/org/quiz/training')
        await page.getByRole('checkbox', {name: catalogue}).click()
        await page.getByRole('button', {name: 'Training starten'}).click()

        await expect(page.getByTestId('fill-gap-text')).toHaveText(`${marker}: Ein C-Schlauch ist lang.`)
        await expect(page.getByTestId('fill-gap-text').getByTestId('fill-gap-input')).toHaveCount(1)
        await expect(page.getByText('15 Meter')).toHaveCount(0)
    })
})

test.describe('Quiz question list', () => {
    /**
     * The list shows every question with its answers, the wrong ones included, so a catalogue can be read
     * without opening a question. Opening one is a click on its text; its header closes it again.
     */
    test('a question shows its answers in the list and closes by its header', async ({managerPage: page}) => {
        const question = unique('Frage')
        await openCatalogue(page, await createCatalogue(page))
        await api(page, 'post', `/quiz/catalogs/${catalogueIdOf(page)}/questions`, {
            quizQuestionType: 'MULTIPLE_CHOICE',
            title: question,
            config: {options: [{text: 'Metallbrände', correct: true}, {text: 'Brennende Gase', correct: false}], pointsPerCorrect: 1},
        })
        await page.reload()

        await expect(page.getByText('Brennende Gase')).toBeVisible()

        await page.getByText(question).first().click()
        await expect(page.getByTestId('question-editor-close')).toBeVisible()
        await page.getByTestId('question-editor-close').click()
        await expect(page.getByTestId('question-editor-close')).toBeHidden()
        await expect(page.getByText('Brennende Gase')).toBeVisible()
    })

    /**
     * A matching question can carry entries on one side that pair with nothing. The list shows them marked with
     * their side, and the editor keeps them with the side they stand on.
     */
    test('a matching question shows the entries that pair with nothing', async ({managerPage: page}) => {
        const right = unique('Zuordnung rechts')
        const left = unique('Zuordnung links')
        await openCatalogue(page, await createCatalogue(page))
        const pairs = [{left: 'LF', right: 'Löschfahrzeug'}, {left: 'DLK', right: 'Drehleiter'}]
        await api(page, 'post', `/quiz/catalogs/${catalogueIdOf(page)}/questions`, {
            quizQuestionType: 'CONNECT', title: right, config: {pairs, distractors: ['Rüstwagen'], distractorSide: 'RIGHT'},
        })
        await api(page, 'post', `/quiz/catalogs/${catalogueIdOf(page)}/questions`, {
            quizQuestionType: 'CONNECT', title: left, config: {pairs, distractors: ['RW'], distractorSide: 'LEFT'},
        })
        await page.reload()

        const listedRight = page.getByTestId('quiz-question-card').filter({hasText: right}).getByTestId('connect-distractor-list')
        await expect(listedRight).toContainText('Rüstwagen')
        await expect(listedRight).toContainText('Rechts')
        const listedLeft = page.getByTestId('quiz-question-card').filter({hasText: left}).getByTestId('connect-distractor-list')
        await expect(listedLeft).toContainText('RW')
        await expect(listedLeft).toContainText('Links')

        await page.getByText(left).first().click()
        await expect(page.getByTestId('connect-distractors').locator('input').first()).toHaveValue('RW')
    })

    /**
     * A question an AI wrote carries a mark until somebody has checked it; the filter shows the unchecked
     * ones, and marking them as checked in a batch turns the mark green.
     */
    test('an AI question is marked until it is checked', async ({managerPage: page}) => {
        const question = unique('KI-Frage')
        const written = unique('Menschenfrage')
        await openCatalogue(page, await createCatalogue(page))
        const catalogueId = catalogueIdOf(page)
        await api(page, 'post', `/quiz/catalogs/${catalogueId}/questions`, {
            quizQuestionType: 'TRUE_FALSE',
            title: question,
            config: {correctAnswer: true},
            source: 'AI_GENERATED',
        })
        await api(page, 'post', `/quiz/catalogs/${catalogueId}/questions`, {
            quizQuestionType: 'TRUE_FALSE',
            title: written,
            config: {correctAnswer: false},
        })
        await page.reload()

        await expect(page.getByTestId('question-source-badge')).toHaveText(/KI, ungeprüft/)
        await page.getByTestId('quiz-source-filter').selectOption('AI_GENERATED')
        await expect(page.getByText(question).first()).toBeVisible()
        await expect(page.getByText(written)).toBeHidden()

        await page.getByTestId('quiz-question-card').filter({hasText: question}).getByRole('checkbox').check()
        await page.getByTestId('question-batch-actions-trigger').click()
        await page.getByTestId('question-batch-actions').getByText('Als geprüft markieren').click()

        await page.getByTestId('quiz-source-filter').selectOption('AI_GENERATED_VERIFIED')
        await expect(page.getByTestId('question-source-badge')).toHaveText(/KI, geprüft/)
        await page.getByTestId('quiz-source-filter').selectOption('')
        await expect(page.getByText(written).first()).toBeVisible()
    })
})

/**
 * A test taken by link on a phone without a login. The person running it creates the link on the test page;
 * on the phone the name is picked, confirmed, and the sheet is written and handed in. The attempt then shows in
 * the test's list like one written in the app.
 */
test.describe('Quiz by link', () => {
    async function phoneOpening(browser: Browser, url: string): Promise<Page> {
        const phone = await browser.newContext()
        const page = await phone.newPage()
        await page.goto(new URL(url).pathname)
        return page
    }

    /** An active test of one true or false question for the first member, with its link created on the test page. */
    async function linkTestOfOne(page: Page): Promise<{id: number; title: string; url: string}> {
        const catalog = await api<{id: number}>(page, 'post', '/quiz/catalogs', {name: unique('Linkkatalog')})
        await api(page, 'post', `/quiz/catalogs/${catalog.id}/questions`, {
            title: unique('Linkfrage'),
            quizQuestionType: 'TRUE_FALSE',
            points: 1,
            config: {correctAnswer: true},
        })
        const title = unique('Linktest')
        const created = await api<{id: number}>(page, 'post', '/quiz/tests', {title})
        await api(page, 'put', `/quiz/tests/${created.id}/sections`, [
            {title: unique('Teil'), sources: [{catalogId: catalog.id, categoryIds: [], questionCount: 1}]},
        ])
        await api(page, 'post', `/quiz/tests/${created.id}/activate`)
        const members = await api<{id: number}[] | {members: {id: number}[]}>(page, 'get', '/station-members')
        const member = (Array.isArray(members) ? members : members.members)[0]!
        await api(page, 'put', `/quiz/tests/${created.id}/restrictions`, {
            userTypes: [], groupIds: [], tagIds: [], memberIds: [member.id], mode: 'OR',
        })

        await page.goto(`/org/quiz/tests/${created.id}`)
        await page.getByTestId('test-link-create').click()
        const url = await page.getByTestId('test-link-url').textContent()
        await page.getByTestId('test-link-show').click()
        await expect(page.getByTestId('test-link-page-qr')).toBeVisible()
        await expect(page.getByTestId('test-link-page-url')).toHaveText(url!.trim())
        return {id: created.id, title, url: url!.trim()}
    }

    test('a name is picked on the link and the test is written and handed in on the phone', async ({managerPage: page, browser}) => {
        const {id, title, url} = await linkTestOfOne(page)

        const phone = await phoneOpening(browser, url)
        try {
            await expect(phone.getByText(title).first()).toBeVisible()
            await expect(phone.getByTestId('quiz-link-name')).toHaveCount(1)
            await phone.getByTestId('quiz-link-name').click()
            await phone.getByTestId('quiz-link-confirm-yes').click()

            await expect(phone.getByTestId('quiz-link-background-hint')).toBeVisible()
            await phone.getByRole('button', {name: 'Test abgeben'}).first().click()
            await phone.getByRole('button', {name: 'Test abgeben'}).last().click()
            await expect(phone.getByTestId('quiz-link-done')).toBeVisible()
        } finally {
            await phone.context().close()
        }

        await page.goto(`/org/quiz/tests/${id}#results`)
        await expect(page.getByTestId('attempt-row')).toHaveCount(1)
        await expect(page.getByTestId('attempt-row')).toContainText('Abgegeben')
    })

    test('a test begun on one phone goes on on another once the name is picked there again', async ({managerPage: page, browser}) => {
        const {id, url} = await linkTestOfOne(page)

        const first = await phoneOpening(browser, url)
        let second: Page | null = null
        try {
            await first.getByTestId('quiz-link-name').click()
            await first.getByTestId('quiz-link-confirm-yes').click()
            await expect(first.getByTestId('quiz-link-background-hint')).toBeVisible()

            second = await phoneOpening(browser, url)
            await second.getByTestId('quiz-link-name').click()
            await expect(second.getByTestId('quiz-link-take-over')).toBeVisible()
            await second.getByTestId('quiz-link-confirm-yes').click()
            await second.getByRole('button', {name: 'Test abgeben'}).first().click()
            await second.getByRole('button', {name: 'Test abgeben'}).last().click()
            await expect(second.getByTestId('quiz-link-done')).toBeVisible()
        } finally {
            await first.context().close()
            await second?.context().close()
        }

        await page.goto(`/org/quiz/tests/${id}#results`)
        await expect(page.getByTestId('attempt-row')).toHaveCount(1)
        await expect(page.getByTestId('attempt-row')).toContainText('Abgegeben')
    })
})


/**
 * A live quiz from start to podium: the host starts it from a catalog and shows it on the projector page, a phone
 * without a login joins by the code, answers the open question on a tile and sees its result, the projector reveals
 * and ends on the podium, and the phone shows that the quiz is over once the host ends it.
 */
test.describe('Live quiz', () => {
    test('a phone joins by the code, answers on a tile and the quiz ends on the podium', async ({managerPage: page, browser}) => {
        const catalog = await api<{id: number}>(page, 'post', '/quiz/catalogs', {name: unique('Livekatalog')})
        await api(page, 'post', `/quiz/catalogs/${catalog.id}/questions`, {
            title: unique('Livefrage'),
            quizQuestionType: 'TRUE_FALSE',
            points: 1,
            config: {correctAnswer: true},
        })

        await page.goto(`/org/quiz/catalogs/${catalog.id}`)
        await page.getByTestId('live-start-open').click()
        await expect(page.getByTestId('live-start-count')).toBeVisible()
        await page.getByTestId('live-start-go').click()
        await page.waitForURL(/\/org\/quiz\/live\/[0-9a-f-]+/)
        const code = (await page.getByTestId('live-lobby-code').textContent())!.trim()

        const phone = await (await browser.newContext()).newPage()
        try {
            await phone.goto(`/live/${code}`)
            await phone.getByTestId('live-join-name').first().click()
            await phone.getByTestId('live-join-confirm-yes').click()
            await expect(phone.getByTestId('live-join-waiting')).toBeVisible()

            await expect(page.getByTestId('live-lobby-names').locator('li')).toHaveCount(1)
            await page.getByTestId('live-host-go-on').click()
            await expect(page.getByTestId('live-question')).toBeVisible()

            await phone.getByTestId('live-phone-tile').first().click()
            await expect(phone.getByTestId('live-phone-outcome')).toHaveAttribute('data-outcome', 'right')
            await expect(page.getByTestId('live-reveal')).toBeVisible()
            await expect(page.getByTestId('live-ranking-row')).toHaveCount(1)

            await page.getByTestId('live-host-go-on').click()
            await expect(page.getByTestId('live-podium')).toBeVisible()
            await expect(phone.getByTestId('live-phone-place')).toBeVisible()

            await page.getByTestId('live-host-end').click()
            await page.getByTestId('live-host-end-yes').click()
            await page.waitForURL(/\/org\/quiz\/catalogs/)
            await expect(phone.getByTestId('live-phone-ended')).toBeVisible()
        } finally {
            await phone.context().close()
        }
    })
})

/**
 * A member writes a test of its own on screen, picking the right answer, and hands it in. The attempt then waits
 * for a reviewer, who finishes its grading through the backend, since grading is a story of its own.
 */
async function writtenAndGraded(managerPage: Page, memberPage: Page): Promise<PaperTest> {
    const written = await activeTestOfOne(managerPage)
    await memberPage.goto(`/org/quiz/tests/${written.id}/take`)
    await memberPage.getByRole('checkbox', {name: written.rightAnswer}).click()
    await memberPage.getByRole('button', {name: 'Test abgeben'}).first().click()
    await memberPage.getByRole('button', {name: 'Test abgeben'}).last().click()
    await expect(memberPage.getByTestId('result-pending')).toBeVisible()

    const attempts = await api<{id: number}[]>(managerPage, 'get', `/quiz/tests/${written.id}/attempts`)
    expect(attempts).toHaveLength(1)
    await api(managerPage, 'post', `/quiz/attempts/${attempts[0]!.id}/grade`)
    return written
}

/**
 * A test that has ended can still be made up: everybody who has not written it yet is let in at once, and a member
 * among them then writes and hands it in after the end.
 */
test.describe('Quiz make-up writers', () => {
    test('a test past its end is made up by those let in as make-up writers', async ({managerPage, memberPage}) => {
        const ended = await activeTestOfOne(managerPage)
        const dayAgo = new Date(Date.now() - 86_400_000).toISOString()
        const hourAgo = new Date(Date.now() - 3_600_000).toISOString()
        await api(managerPage, 'put', `/quiz/tests/${ended.id}`, {title: ended.title, startAt: dayAgo, endAt: hourAgo})

        await managerPage.goto(`/org/quiz/tests/${ended.id}`)
        await managerPage.getByTestId('make-up-open').click()
        await expect(managerPage.getByTestId('make-up-candidate').first()).toBeVisible()
        await managerPage.getByTestId('make-up-without-end').click()
        await managerPage.getByTestId('make-up-confirm').click()
        await expect(managerPage.getByTestId('make-up-result')).toBeVisible()

        await memberPage.goto(`/org/quiz/tests/${ended.id}/take`)
        await memberPage.getByRole('checkbox', {name: ended.rightAnswer}).click()
        await memberPage.getByRole('button', {name: 'Test abgeben'}).first().click()
        await memberPage.getByRole('button', {name: 'Test abgeben'}).last().click()
        await expect(memberPage.getByTestId('result-pending')).toBeVisible()
    })
})

/**
 * What comes after the grading: reviewers see how the test went as a whole, and the people who wrote it see their
 * result with the solutions, as do the guardians of the members in their care.
 */
test.describe('Quiz results', () => {
    /** The evaluation lists the test's catalog category and its question with the answers counted. */
    test('a graded test shows its evaluation by category and question', async ({managerPage, memberPage}) => {
        const written = await writtenAndGraded(managerPage, memberPage)

        await managerPage.goto(`/org/quiz/tests/${written.id}`)
        await managerPage.getByRole('tab', {name: 'Auswertung'}).click()

        await expect(managerPage.getByTestId('evaluation-question')).toHaveCount(1)
        await expect(managerPage.getByTestId('evaluation-question').getByTestId('share-bar')).toContainText('100 %')
    })

    /** The member finds the result under their own results and opens it with the question and its solution. */
    test('a member opens a graded result with the solution', async ({managerPage, memberPage}) => {
        const written = await writtenAndGraded(managerPage, memberPage)

        await memberPage.goto('/org/quiz/results')
        const row = memberPage.getByTestId('quiz-result-row').filter({hasText: written.title})
        await expect(row).toBeVisible()
        await row.click()

        await memberPage.waitForURL(/\/org\/quiz\/results\/\d+/)
        await expect(memberPage.getByTestId('quiz-result-header')).toContainText('1 / 1 Punkte')
        await expect(memberPage.getByText(written.rightAnswer).first()).toBeVisible()
        await expect(memberPage.getByRole('spinbutton')).toHaveCount(0)
    })

    /**
     * A guardian reaches the results from the sidebar, picks the tab of a member in their care and opens that
     * member's graded result. The attempt is entered from a paper sheet with the ward as writer and then graded,
     * so the guardian only reads; the guardian is the read-only one the sidebar spec signs in as too.
     */
    test('a guardian opens the graded result of a member in their care', async ({browser, request, managerPage}) => {
        const guardianPage = await pageAsThrowaway(browser, request, [], (await cast()).guardians.sidebarSpec)
        const wards = await api<{id: number; name: string}[]>(guardianPage, 'get', '/managed-members')
        expect(wards.length, 'the guardian looks after somebody').toBeGreaterThan(0)
        const ward = wards[0]!

        const written = await activeTestOfOne(managerPage)
        const code = await printBlankSheet(managerPage, written.id)
        const attemptId = await enterSheet(managerPage, code, written.rightAnswer, ward.name)
        await api(managerPage, 'post', `/quiz/attempts/${attemptId}/grade`)

        await guardianPage.goto('/org/quiz/tests')
        await sidebarEntry(guardianPage, 'Meine Ergebnisse').click()
        await guardianPage.getByTestId('reader-person-tabs').getByRole('tab', {name: ward.name}).click()
        const row = guardianPage.getByTestId('quiz-result-row').filter({hasText: written.title})
        await expect(row).toBeVisible()
        await row.click()
        await expect(guardianPage.getByTestId('quiz-result-header')).toContainText('1 / 1 Punkte')

        await guardianPage.context().close()
    })
})

/** A guardian writes a test for a member in their care from that member's tab in the test list. */
test.describe('Quiz for members in one\'s care', () => {
    /** The attempt handed in on the ward's tab belongs to the ward, which the reviewer's attempt list shows. */
    test('a guardian writes and hands in a test for a member in their care', async ({browser, request, managerPage}) => {
        const guardianPage = await pageAsThrowaway(browser, request, [], (await cast()).guardians.sidebarSpec)
        const wards = await api<{id: number; name: string}[]>(guardianPage, 'get', '/managed-members')
        expect(wards.length, 'the guardian looks after somebody').toBeGreaterThan(0)
        const ward = wards[0]!
        const written = await activeTestOfOne(managerPage)

        await guardianPage.goto('/org/quiz/tests')
        await guardianPage.getByTestId('reader-person-tabs').getByRole('tab', {name: ward.name}).click()
        await guardianPage.getByTestId('test-entry').filter({hasText: written.title}).click()
        await guardianPage.waitForURL(new RegExp(`/org/quiz/tests/${written.id}/take\\?member=${ward.id}`))
        await expect(guardianPage.getByTestId('test-written-for')).toContainText(ward.name)
        await guardianPage.getByRole('checkbox', {name: written.rightAnswer}).click()
        await guardianPage.getByRole('button', {name: 'Test abgeben'}).first().click()
        await guardianPage.getByRole('button', {name: 'Test abgeben'}).last().click()
        await expect(guardianPage.getByTestId('result-pending')).toBeVisible()

        const attempts = await api<{memberId: number}[]>(managerPage, 'get', `/quiz/tests/${written.id}/attempts`)
        expect(attempts.map(attempt => attempt.memberId)).toContain(ward.id)

        await guardianPage.context().close()
    })
})

/**
 * The AI agent proposes questions from the wiki. The stack reaches no AI provider, so the agent's own answers are
 * stubbed in the browser: the run it starts and the trace it wrote. Everything after that goes through the server:
 * the reviewed question is saved with the wiki passage it rests on, which links back to the wiki document.
 */
test.describe('Quiz AI agent', () => {
    const RUN = 4242

    function run(status: string) {
        return {
            id: RUN, toolset: 'QUESTIONS', status, limits: [], summary: status === 'FINISHED' ? 'Abgedeckt: Mindestalter.' : '',
            vendor: 'CLAUDE', model: 'claude-test', inputTokens: 1200, outputTokens: 300,
            startedAt: new Date().toISOString(), finishedAt: null,
        }
    }

    async function stubAgent(page: Page, catalogueId: number, document: {id: number, name: string}, title: string) {
        await page.route('**/api/v1/account/ai-credential', route => route.fulfill({
            json: {provider: 'CLAUDE', model: 'claude-test', usable: true, keyEnding: 'test'},
        }))
        await page.route('**/api/v1/agent/questions', route => route.fulfill({status: 201, json: run('RUNNING')}))
        await page.route('**/api/v1/agent/runs', route => route.fulfill({json: []}))
        await page.route(`**/api/v1/agent/runs/${RUN}**`, route => route.fulfill({json: {
            run: run('FINISHED'),
            input: {catalogId: catalogueId, count: 1},
            steps: [
                {position: 1, kind: 'TOOL_RESULT', tool: 'wiki_search', createdAt: '', details: {query: 'Atemschutz', hits: 1}},
                {position: 2, kind: 'TOOL_RESULT', tool: 'wiki_read', createdAt: '', details: {title: document.name, from: 0, to: 60, total: 60}},
                {position: 3, kind: 'PROPOSAL', tool: 'propose_question', createdAt: '', details: {
                    type: 'TRUE_FALSE', title, config: {correctAnswer: false}, difficulty: 3, categoryId: null,
                    generalKnowledge: false,
                    sources: [{
                        ref: `wiki:${document.id}`, fileId: document.id, partnerStationUid: null, partnerFileId: null,
                        title: document.name, version: null, stationName: null,
                        excerpt: 'Atemschutzgeräteträger müssen mindestens 18 Jahre alt sein.',
                    }],
                }},
            ],
            actions: [],
        }}))
    }

    test('a proposal of the agent is reviewed and saved with the wiki passage it rests on', async ({managerPage: page}) => {
        const title = unique('Agentenfrage')
        const document = await api<{id: number, name: string}>(page, 'post', '/kb/files/markdown', {
            name: unique('Merkblatt Atemschutz'),
            content: 'Atemschutzgeräteträger müssen mindestens 18 Jahre alt sein.',
        })
        await openCatalogue(page, await createCatalogue(page))
        const catalogueId = catalogueIdOf(page)
        await stubAgent(page, catalogueId, document, title)

        await page.getByTestId('quiz-agent-open').click()
        await page.waitForURL(/\/org\/quiz\/catalogs\/\d+\/agent/)
        await expect(page.getByTestId('agent-data-hint')).toBeVisible()
        await page.getByTestId('agent-topic').fill('Atemschutz')
        await page.getByTestId('agent-start').click()

        await page.waitForURL(new RegExp(`/org/agent/runs/${RUN}`))
        await expect(page.getByTestId('agent-timeline')).toContainText('Atemschutz')
        await expect(page.getByTestId('agent-run-summary')).toHaveText('Abgedeckt: Mindestalter.')
        await expect(page.getByTestId('question-source-link')).toHaveText(document.name)
        await page.getByRole('button', {name: 'Ausgewählte übernehmen'}).click()

        await page.waitForURL(new RegExp(`/org/quiz/catalogs/${catalogueId}(\\?|$)`))
        await expect(page.getByText(title).first()).toBeVisible()
        const questions = await api<{id: number, title: string}[]>(page, 'get', `/quiz/catalogs/${catalogueId}/questions`)
        const saved = questions.find(question => question.title === title)!
        const {sources, hidden} = await api<{sources: {fileId: number | null, excerpt: string}[], hidden: number}>(
            page, 'get', `/quiz/questions/${saved.id}/sources`)
        expect(sources).toEqual([expect.objectContaining({
            fileId: document.id,
            excerpt: 'Atemschutzgeräteträger müssen mindestens 18 Jahre alt sein.',
        })])
        expect(hidden).toBe(0)
    })
})
