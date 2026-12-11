/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {Browser, Page} from '@playwright/test'
import {expect} from './auth'

/** The password a story chooses on the first sign-in with a one-time password. */
export const CHOSEN_PASSWORD = 'Selbst-Gewaehlt-2026!'

/**
 * The access details the one-time password dialog shows, read off it the way a person reads them off the screen.
 *
 * @param page the page that shows the dialog
 * @return the login name and the one-time password
 */
export async function handedOver(page: Page): Promise<{loginName: string; password: string}> {
    const dialog = page.getByTestId('one-time-password-dialog')
    await expect(dialog).toBeVisible({timeout: 15_000})
    const values = dialog.locator('dd')
    const loginName = (await values.nth(0).textContent())?.trim() ?? ''
    const password = (await values.nth(1).textContent())?.trim() ?? ''
    expect(password, 'the password comes in four groups of four').toMatch(/^[a-z2-9]{4}(-[a-z2-9]{4}){3}$/)
    return {loginName, password}
}

/**
 * The first sign-in with a one-time password, in a browser that knows nobody: it is sent to choose a password of
 * its own and lands in the application once it has.
 *
 * @param browser the browser to open a fresh context in
 * @param loginName the login name the dialog showed
 * @param password the one-time password the dialog showed
 * @return the signed-in page, whose context the caller closes
 */
export async function firstSignIn(browser: Browser, loginName: string, password: string): Promise<Page> {
    const context = await browser.newContext()
    const page = await context.newPage()
    await page.addInitScript(() => window.localStorage.setItem('storage_consent', 'accepted'))
    await page.goto('/login')
    await page.getByPlaceholder('E-Mail oder Benutzername').fill(loginName)
    await page.getByPlaceholder('Passwort', {exact: true}).fill(password)
    await page.getByRole('button', {name: 'Anmelden', exact: true}).click()

    await expect(page, 'the one-time password asks for a new one first').toHaveURL(/\/set-password/, {timeout: 15_000})
    await page.getByPlaceholder('Neues Passwort').fill(CHOSEN_PASSWORD)
    await page.getByPlaceholder('Passwort bestätigen').fill(CHOSEN_PASSWORD)
    await page.getByRole('button', {name: 'Passwort festlegen'}).click()

    await expect(page, 'a password of their own lets them in').not.toHaveURL(/\/set-password|\/login/, {timeout: 15_000})
    return page
}
