/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {renamedAddress} from '~/util/renamedAddress'

/**
 * Sends an address from before the organisation rename to the one that replaced it, permanently,
 * before any other gate sees it. It runs on the server for an address opened from outside and in
 * the browser for a link followed inside the app, such as one written into a news post.
 */
export default defineNuxtRouteMiddleware((to) => {
    const target = renamedAddress(to.fullPath)
    if (target === null) return
    return navigateTo(target, {replace: true, redirectCode: 301})
})
