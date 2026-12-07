/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.feature.generator.entity.LetterContent;
import dev.chojo.ember.feature.generator.entity.LetterPage;
import dev.chojo.ember.feature.generator.repository.LetterPageDefaultRepository;
import dev.chojo.ember.feature.generator.service.font.FontLibrary;
import dev.chojo.ember.owner.Owner;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.List;

import static org.slf4j.LoggerFactory.getLogger;

/**
 * The page a new letter template of a station or an association starts with: its margins, the space to its
 * header and footer, its text size and its fonts. An owner that keeps none starts with the fixed defaults.
 * Changing it changes no template already written.
 *
 * <p>A font is checked against what the owner reaches when the page is kept. One the owner no longer reaches
 * later, because it was deleted or the station left its association, is left out when the page is read, so a
 * new template never starts with a font it cannot print in, and the page that sets it shows which ones.
 */
@Singleton
public class LetterPageDefaultService {
    private static final Logger log = getLogger(LetterPageDefaultService.class);

    private final LetterPageDefaultRepository defaults;
    private final FontLibrary fonts;

    @Inject
    public LetterPageDefaultService(LetterPageDefaultRepository defaults, FontLibrary fonts) {
        this.defaults = defaults;
        this.fonts = fonts;
    }

    /**
     * @param owner the station or the association
     * @return the page its new templates start with, without the fonts it no longer reaches, and those fonts
     */
    public LetterPageDefault pageOf(Owner owner) {
        var page = defaults.find(owner).orElse(LetterPage.defaults());
        var unreachable = fonts.outOfReach(owner, new LetterContent(List.of(), List.of(), List.of(), page));
        if (unreachable.isEmpty()) return new LetterPageDefault(page, List.of());
        return new LetterPageDefault(
                new LetterPage(
                        page.marginTopMm(),
                        page.marginBottomMm(),
                        page.marginLeftMm(),
                        page.marginRightMm(),
                        page.fontSizePt(),
                        reached(page.bodyFont(), unreachable),
                        reached(page.headerFont(), unreachable),
                        reached(page.footerFont(), unreachable),
                        page.headerGapMm(),
                        page.footerGapMm()),
                unreachable);
    }

    /**
     * Keeps the page an owner's new templates start with.
     *
     * @param owner    the station or the association
     * @param sent     the page as the editor sent it
     * @param authorId the account that changes it
     * @return the page as kept
     */
    public LetterPageDefault save(Owner owner, LetterPage sent, int authorId) {
        var page = sent.tidied();
        if (!page.withinBounds()) throw DocumentRefusal.DOCUMENT_TEMPLATE_PAGE_OUT_OF_BOUNDS.raise();
        fonts.requireReachable(owner, new LetterContent(List.of(), List.of(), List.of(), page));
        defaults.save(owner, page);
        log.info("Page for new letter templates of {} changed by account {}", owner, authorId);
        return new LetterPageDefault(page, List.of());
    }

    private static @Nullable String reached(@Nullable String family, List<String> unreachable) {
        return family == null || unreachable.contains(family) ? null : family;
    }

    /**
     * The page new templates start with, as the page that sets it shows it.
     *
     * @param page        the page, without the fonts the owner no longer reaches
     * @param unreachable the fonts in the kept page that the owner no longer reaches, which new templates
     *                    start without
     */
    public record LetterPageDefault(LetterPage page, List<String> unreachable) {
        public LetterPageDefault {
            unreachable = List.copyOf(unreachable);
        }
    }
}
