/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.mail.service;

import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.conf.file.elements.Demo;
import dev.chojo.ember.conf.file.elements.Mailing;
import dev.chojo.ember.feature.mail.entity.MailAttachment;
import dev.chojo.ember.feature.mail.repository.EmailQueueRepository;
import dev.chojo.ember.feature.mail.repository.MailProviderBlockRepository;
import dev.chojo.ember.feature.station.service.StationLogoService;
import dev.chojo.ember.feature.storage.service.StationReadOnlyGuard;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * When mail is dropped instead of queued: during work run without mail, such as seeding the demo, and on a demo
 * instance unless a dev mail server carries its mail.
 */
class EmailSuppressionTest {
    private final EmailQueueRepository queue = mock(EmailQueueRepository.class);
    private final MailChainService chains = mock(MailChainService.class);
    private final Demo demo = mock(Demo.class);

    private EmailService service() {
        return new EmailService(
                mock(Mailing.class),
                mock(Api.class),
                demo,
                queue,
                mock(MailTemplateRenderer.class),
                mock(StationReadOnlyGuard.class),
                chains,
                mock(MailProviderBlockRepository.class),
                mock(MailRetryService.class),
                mock(MailAllowance.class),
                mock(StationLogoService.class));
    }

    private static void sendEveryKind(EmailService service) {
        service.queueStationEmail(1, "a@example.test", "Betreff", "<p></p>");
        service.queueInstanceEmail("a@example.test", "Betreff", "<p></p>");
        service.sendFinanceDocument(
                1,
                "a@example.test",
                "Anna",
                "Kasse",
                "Rechnung",
                "R-1",
                new MailAttachment("r.pdf", MailAttachment.PDF, new byte[0]),
                "de");
    }

    private void verifyNothingQueued() {
        verify(queue, never()).enqueue(anyString(), any(), any(), any());
        verify(queue, never()).enqueueWithAttachments(anyString(), any(), any(), anyList(), anyInt());
    }

    @Test
    void workRunWithoutMailQueuesNothing() {
        var service = service();

        MailSilence.run(() -> sendEveryKind(service));

        verifyNothingQueued();
    }

    @Test
    void aDemoInstanceWithoutADevMailServerQueuesNothing() {
        when(demo.enabled()).thenReturn(true);
        var service = service();

        sendEveryKind(service);

        verifyNothingQueued();
    }

    @Test
    void aDemoInstanceWithAnActiveDevMailServerQueuesItsMail() {
        when(demo.enabled()).thenReturn(true);
        when(chains.devServerActive()).thenReturn(true);
        when(chains.devServerAddress()).thenReturn("mailpit:1025");
        var service = service();

        service.queueStationEmail(1, "a@example.test", "Betreff", "<p></p>");

        verify(queue).enqueue("a@example.test", "Betreff", "<p></p>", 1);
    }

    @Test
    void anIgnoredDevMailServerChangesNothing() {
        when(chains.devServerIgnored()).thenReturn(true);
        when(chains.devServerAddress()).thenReturn("mailpit:1025");
        var service = service();

        service.queueInstanceEmail("a@example.test", "Betreff", "<p></p>");

        verify(queue).enqueue("a@example.test", "Betreff", "<p></p>", null);
    }
}
