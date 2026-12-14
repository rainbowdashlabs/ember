/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.mail.service;

/**
 * Work during which no mail is queued.
 *
 * <p>Seeding the demo creates accounts, invitations and applications through the same services a person uses,
 * and those services mail as they go. Run inside {@link #run(Runnable)}, the work queues nothing, while mail
 * queued by anybody else at the same time still goes out. The silence is bound to the running thread and does
 * not reach work handed to another one.
 */
public final class MailSilence {
    private static final ScopedValue<Boolean> SILENT = ScopedValue.newInstance();

    private MailSilence() {}

    /**
     * Runs the work without any mail it would queue.
     *
     * @param work what to run
     */
    public static void run(Runnable work) {
        ScopedValue.where(SILENT, true).run(work);
    }

    /**
     * Whether the current thread runs inside {@link #run(Runnable)}.
     */
    public static boolean active() {
        return SILENT.isBound();
    }
}
