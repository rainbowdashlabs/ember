/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/**
 * The largest invoice file the upload takes, the server's default limit for one uploaded file. The
 * server decides in the end; this only spares the reader a refused upload of a file it would refuse.
 */
export const INVOICE_MAX_BYTES = 50 * 1024 * 1024

/** The largest invoice file that crosses to a partner station, on an account it shares. */
export const PARTNER_INVOICE_MAX_BYTES = 10 * 1024 * 1024
