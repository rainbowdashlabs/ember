/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {DOMWrapper, flushPromises, type VueWrapper} from '@vue/test-utils'

/**
 * Opens a row's `ActionsMenu`.
 *
 * @param wrapper the mounted component holding the menu
 * @param menu the test id of the menu, without `-trigger`
 */
export async function openMenu(wrapper: VueWrapper, menu: string): Promise<void> {
    await wrapper.get(`[data-testid="${menu}-trigger"]`).trigger('click')
    await flushPromises()
}

/**
 * Opens a row's `ActionsMenu` and returns one of its entries.
 *
 * <p>The menu's panel is rendered at the end of the page rather than inside the component, so the entry is looked
 * for on the whole page. Unmount the component after each test, or one test's open panel is still there in the next.
 *
 * @param wrapper the mounted component holding the menu
 * @param menu the test id of the menu, without `-trigger`
 * @param entry the test id of the entry
 * @returns the entry, to click or read
 */
export async function menuEntry(wrapper: VueWrapper, menu: string, entry: string): Promise<DOMWrapper<Element>> {
    await openMenu(wrapper, menu)
    return new DOMWrapper(document.body).find(`[data-testid="${entry}"]`)
}
