/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.notifications.service;

import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.notifications.entity.DigestGroup;
import dev.chojo.ember.feature.notifications.entity.LinkHome;
import dev.chojo.ember.feature.notifications.entity.Notification;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.i18n.Localizer;
import dev.chojo.ember.util.Markdown;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Arrays;
import java.util.Currency;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * How a notification reads: its message, its feed title, its category and the address it leads to,
 * in the reader's language.
 *
 * <p>A notification records what happened, not how it reads. The language is only known when it is
 * shown, in the app, in a mail or in a feed, so every one of those asks here and all of them read
 * the same words.
 *
 * <p>The address a link opens comes from {@link NotificationPages}, the one table of pages for
 * stations and associations alike.
 */
@Singleton
public class NotificationText {
    /** Default cap for entity-identifier fragments embedded in feed titles. */
    public static final int TITLE_FRAGMENT_MAX = 80;

    /** Default cap for free-form body snippets (previews, descriptions). */
    public static final int BODY_SNIPPET_MAX = 500;

    private static final Localizer LOCALIZER = new Localizer();

    /** Param keys that drive pluralisation in {@link #resolveMessage}. */
    private static final List<String> COUNT_PARAMS = List.of("count", "days", "daysBefore", "pendingCount");

    /** The kind a notice of dues from before the kind was carried names, a word that fits every kind. */
    private static final String OLDER_DUES_KIND = "DUES";

    private static final List<String> DATE_PARAMS =
            List.of("eventDate", "firstEventDate", "nextDate", "expiresOn", "dueOn");
    private static final Pattern ISO_DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final String AMOUNT_PARAM = "amount";
    private static final Pattern WHOLE_NUMBER = Pattern.compile("-?\\d{1,18}");

    /**
     * Truncates a snippet to {@code maxChars} on a word boundary, appending a Unicode ellipsis
     * when truncation occurs. Multi-byte characters count as one code-unit (Java string length).
     * Returns {@code null} for null input and the original string when shorter than the limit.
     *
     * <p>Centralised here so all feed-bound text (titles, body previews, descriptions, change
     * descriptions) shares the same cap and reader inboxes stay scannable. The cut prefers a line
     * break, so half a list item is not stranded, then the last space, and only then a hard cut.
     */
    public static String truncateSnippet(String text, int maxChars) {
        if (text == null) return null;
        if (maxChars <= 0 || text.length() <= maxChars) return text;
        String head = text.substring(0, maxChars);
        int cut = Math.max(head.lastIndexOf('\n'), head.lastIndexOf(' '));
        if (cut > 0) {
            head = head.substring(0, cut);
        }
        return head + "…";
    }

    /**
     * Normalizes a station locale string ({@code de-DE}, {@code en-US}, …) to the short codes
     * ({@code de}/{@code en}) used by the bundled translation files.
     */
    public String resolveLocale(String stationLocale) {
        return stationLocale != null && stationLocale.startsWith("de") ? "de" : "en";
    }

    /**
     * Returns a localized string from a section of the {@code notifications} bundle, with optional
     * {@code {param}} substitutions. Falls back to {@code key} when no translation is configured.
     */
    public String resolveLocalized(String locale, String section, String key, @Nullable Map<String, String> params) {
        var entries = LOCALIZER.get("notifications", locale, section);
        String value = entries.getOrDefault(key, key);
        if (params != null) {
            for (var e : params.entrySet()) {
                value = value.replace("{" + e.getKey() + "}", e.getValue());
            }
        }
        return value;
    }

    /**
     * Resolves the localized category label for a notification type, e.g. "Neuigkeit" for NEW_NEWS.
     * Falls back to the enum name when no translation is configured.
     */
    public String resolveCategory(String locale, NotificationType type) {
        var labels = LOCALIZER.get("notifications", locale, "category");
        return labels.getOrDefault(type.name(), type.name());
    }

    /**
     * Returns the localised status name + Unicode marker for a status-bearing notification. Marker
     * choice is independent of locale so colour-blind / monochrome readers always have an iconic cue.
     * Falls back to the raw enum name when no translation is configured.
     */
    public String resolveStatusWithSymbol(String locale, String statusName) {
        if (statusName == null) return null;
        var labels = LOCALIZER.get("notifications", locale, "ical");
        String label = labels.getOrDefault("status." + statusName, statusName);
        String symbol = statusSymbol(statusName);
        return symbol.isEmpty() ? label : symbol + " " + label;
    }

    /**
     * The status of a registration as a title shows it, with the place in line of somebody waiting and
     * whether somebody who moved up did so at short notice.
     */
    private String registrationStatusLabel(String locale, NotificationParams.EventRegistrationStatus p) {
        String symbol = statusSymbol(p.movedUp() ? "MOVED_UP" : p.status().name());
        String words = registrationStatusWords(locale, p);
        return symbol.isEmpty() ? words : symbol + " " + words;
    }

    /**
     * The status of a registration in words, as a push or a mail shows it: whoever moved up sees so,
     * at short notice where the start is less than a day away, and whoever waits their place in line.
     */
    private static String registrationStatusWords(String locale, NotificationParams.EventRegistrationStatus p) {
        var labels = LOCALIZER.get("notifications", locale, "ical");
        if (p.movedUp()) {
            String label = labels.getOrDefault("status.MOVED_UP", "MOVED_UP");
            return p.shortNotice() ? label + ", " + labels.getOrDefault("status.SHORT_NOTICE", "short notice") : label;
        }
        String label =
                labels.getOrDefault("status." + p.status().name(), p.status().name());
        Integer position = p.queuePosition();
        if (p.status() != RegistrationStatus.QUEUED || position == null) return label;
        return label + " ("
                + labels.getOrDefault("status.QUEUE_PLACE", "place {position}")
                        .replace("{position}", String.valueOf(position))
                + ")";
    }

    /**
     * Resolves a rich, scannable feed-entry title: {@code "{Category}: {entity identifier}"} or
     * a per-type template carrying status, count, etc. Plural-routing uses the same
     * {@code .one}/{@code .other} convention as {@link #resolveMessage}. Falls back to the bare
     * category when no template is configured or no fragment can be interpolated, so we never
     * render an empty title like "News: ".
     *
     * <p>All string params are truncated to {@link #TITLE_FRAGMENT_MAX} so a 5KB news title
     * doesn't blow past the reader's inbox row width. Placeholders left over from a missing param
     * are stripped, whitespace collapsed and a dangling separator trimmed.
     */
    public String resolveFeedTitle(String locale, Notification n) {
        var templates = LOCALIZER.get("notifications", locale, "feedTitle");
        String typeKey = n.type().name();
        var params = new LinkedHashMap<>(n.data().paramsAsMap());
        augmentTitleParams(locale, n, params);
        localizeDateParams(locale, params);
        localizeModuleParam(locale, params);

        String template = templateFor(templates, typeKey, n, params);
        if (template == null) return resolveCategory(locale, n.type());

        for (var entry : params.entrySet()) {
            entry.setValue(truncateSnippet(entry.getValue(), TITLE_FRAGMENT_MAX));
        }
        String result = template;
        for (var entry : params.entrySet()) {
            if (entry.getValue() == null) continue;
            result = result.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        result = result.replaceAll("\\{[^}]+\\}", "").replaceAll("\\s+", " ").trim();
        result = result.replaceAll("[\\s\\--:,]+$", "").trim();
        if (result.isBlank()) return resolveCategory(locale, n.type());
        return result;
    }

    /**
     * Resolves the localized message body for a notification, substituting any {param} placeholders.
     * Falls back to joining the params with hyphens (or to the locale key) when no template exists.
     * The params are copied first, so rewriting the status to its label leaves the notification's
     * own map untouched.
     */
    public String resolveMessage(String locale, Notification n) {
        var templates = LOCALIZER.get("notifications", locale, "message");
        String localeKey = n.type().localeKey();
        var params = new LinkedHashMap<>(n.data().paramsAsMap());
        if (n.data().params() instanceof NotificationParams.DuesOwed
                || n.data().params() instanceof NotificationParams.DuesPaid) {
            params.putIfAbsent("kind", OLDER_DUES_KIND);
        }
        localizeStatusParam(locale, params);
        if (n.data().params() instanceof NotificationParams.EventRegistrationStatus p) {
            params.put("status", registrationStatusWords(locale, p));
        }
        localizeDateParams(locale, params);
        if (n.type() == NotificationType.FINANCE_DUES_OWED || n.type() == NotificationType.FINANCE_DUES_OVERDUE) {
            localizeAmountParam(locale, params);
        }
        localizeChangedParts(locale, params);

        String template = templateFor(templates, localeKey, n, params);
        if (template == null) {
            if (params.isEmpty()) return localeKey;
            var sb = new StringBuilder();
            for (var entry : params.entrySet()) {
                if (!sb.isEmpty()) sb.append(" - ");
                sb.append(entry.getValue());
            }
            return sb.toString();
        }
        for (var entry : params.entrySet()) {
            template = template.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return template;
    }

    /**
     * Returns a short detail string (e.g. news preview, denial reason) when the notification type carries one,
     * as plain text: an appointment's description is written in markdown and loses its markup here. A blank
     * detail gives {@code null}.
     */
    public @Nullable String resolveDetail(Notification n) {
        var params = n.data().params();
        if (params == null) return null;
        String detail =
                switch (n.type()) {
                    case NEW_NEWS -> params instanceof NotificationParams.NewNews p ? p.preview() : null;
                    case NEWS_COMMENT -> params instanceof NotificationParams.NewsComment p ? p.preview() : null;
                    case EVENT_COMMENT -> params instanceof NotificationParams.EventComment p ? p.preview() : null;
                    case MOVEMENT_ADVANCED ->
                        params instanceof NotificationParams.MovementMoved p ? p.stepLabel() : null;
                    case MOVEMENT_RAISED -> params instanceof NotificationParams.MovementRaised p ? p.reason() : null;
                    case EVENT_REGISTRATION_STATUS ->
                        params instanceof NotificationParams.EventRegistrationStatus p
                                ? plainText(p.eventDescription())
                                : null;
                    case NEW_EVENT ->
                        params instanceof NotificationParams.NewEvent p
                                ? Markdown.toPlainText(p.eventDescription())
                                : null;
                    case WAITLIST_INVITATION_ANSWERED ->
                        params instanceof NotificationParams.WaitlistInvitationAnswered p
                                ? answerDetail(p.appointment(), p.note())
                                : null;
                    default -> null;
                };
        return detail == null || detail.isBlank() ? null : detail;
    }

    /** The picked date and the note of an invitation answer, whichever of the two were given. */
    private static String answerDetail(@Nullable String appointment, @Nullable String note) {
        boolean hasAppointment = appointment != null && !appointment.isBlank();
        boolean hasNote = note != null && !note.isBlank();
        if (hasAppointment && hasNote) return appointment + " - " + note;
        if (hasAppointment) return appointment;
        return hasNote ? note : "";
    }

    private static @Nullable String plainText(@Nullable String markdown) {
        return markdown == null ? null : Markdown.toPlainText(markdown);
    }

    /**
     * Resolves the deep link URL for a notification's target entity, or {@code null} when the
     * notification has no associated link. A route the page table does not know falls back to the
     * start page of the area the link is read in: a station's dashboard, or the association's overview.
     *
     * <p>A link into the area it is read in carries that station's or association's identity as
     * {@code ?station=<uid>} or {@code ?cluster=<uid>}. This survives the login redirect and the
     * pickers, so a reader of several stations or associations lands in the right one.
     *
     * @param baseUrl public base URL of the deployment
     * @param home    the station or association the notification belongs to
     * @param data    the notification's link metadata
     * @return the resolved URL or {@code null} when the notification has no link
     */
    public @Nullable String resolveNotificationUrl(String baseUrl, LinkHome home, NotificationData data) {
        var link = data.link();
        if (link == null) return null;
        return resolveLinkUrl(baseUrl, home, link);
    }

    /**
     * The address a link leads to, the same way {@link #resolveNotificationUrl} reads a notification's,
     * for a mail that links into the app without being a notification.
     *
     * @param baseUrl public base URL of the deployment
     * @param home    the station or association the link belongs to
     * @param link    the link
     * @return the resolved URL
     */
    public String resolveLinkUrl(String baseUrl, LinkHome home, NotificationData.NotificationLink link) {
        return NotificationPages.pathOf(link.route())
                .map(template ->
                        withHome(baseUrl + filled(template, link.routeParams()) + queryString(link.query()), home))
                .orElseGet(() -> landingUrl(baseUrl, home));
    }

    /**
     * The start page of a station or an association, where a mail's main button and a link nobody
     * knows lead.
     *
     * @param baseUrl public base URL of the deployment
     * @param home    the station or association
     * @return the address, carrying its identity where it is known
     */
    public static String landingUrl(String baseUrl, LinkHome home) {
        return withHome(baseUrl + NotificationPages.landingOf(home.kind()), home);
    }

    /**
     * Appends {@code read=<id>} to a link that opens a notification, so the app marks it read once
     * it is opened from a mail or a feed.
     *
     * @param url            the address the notification leads to
     * @param notificationId the notification it opens
     * @return the address carrying the read marker
     */
    public static String withReadMarker(String url, int notificationId) {
        char separator = url.contains("?") ? '&' : '?';
        return url + separator + "read=" + notificationId;
    }

    /**
     * The notification preferences of a station or an association, where a mail's footer leads.
     *
     * @param baseUrl public base URL of the deployment
     * @param home    the station or association
     * @return the address, carrying its identity where it is known
     */
    public static String preferencesUrl(String baseUrl, LinkHome home) {
        return withHome(baseUrl + NotificationPages.preferencesOf(home.kind()), home);
    }

    private static String filled(String template, @Nullable Map<String, Object> routeParams) {
        String path = template;
        if (routeParams != null) {
            for (var entry : routeParams.entrySet()) {
                path = path.replace("{" + entry.getKey() + "}", String.valueOf(entry.getValue()));
            }
        }
        return path;
    }

    /**
     * Iconic marker for known status values, shared across registration / exchange / lending
     * flows. Empty string for statuses without a natural marker so callers can render the label
     * alone.
     */
    private static String statusSymbol(String statusName) {
        return switch (statusName) {
            case "ACCEPTED", "APPROVED", "DONE", "RECEIVED", "RETURNED" -> "✓";
            case "DENIED", "DECLINED", "REJECTED", "CANCELLED" -> "✗";
            case "PENDING", "REQUESTED", "ANNOUNCED" -> "…";
            case "WITHDRAWN" -> "↶";
            case "QUEUED" -> "⧗";
            case "MOVED_UP" -> "✓";
            default -> "";
        };
    }

    /**
     * Replaces the params that carry a raw enum name with the label for it in the reader's
     * language: a status (e.g. {@code "ACCEPTED"}, {@code "DONE"}, {@code "APPROVED"}), the kind of
     * dues a notice is about, the answer somebody gave to a waiting-list invitation and the module a
     * cluster switched off.
     *
     * <p>That lets the message templates use a single {@code {status}} or {@code {answer}}
     * placeholder for every type carrying one. No-op when the param is absent or the bundle has no
     * matching entry.
     */
    private static void localizeStatusParam(String locale, Map<String, String> params) {
        localizeLabelParam(locale, params, "status", "ical", "status.");
        localizeLabelParam(locale, params, "kind", "duesKind", "");
        localizeLabelParam(locale, params, "answer", "waitlistAnswer", "");
        localizeModuleParam(locale, params);
    }

    /**
     * Writes a module a notification names, such as the one a cluster switched off, by the name the
     * reader knows it by rather than the name it is stored by.
     */
    private static void localizeModuleParam(String locale, Map<String, String> params) {
        localizeLabelParam(locale, params, "module", "module", "");
    }

    /**
     * Writes the dates a notification carries the way the reader's language writes them, such as
     * {@code 17.10.2026} in German and {@code Oct 17, 2026} in English, instead of the stored
     * {@code 2026-10-17}. A value that is not a date is left as it is.
     */
    private static void localizeDateParams(String locale, Map<String, String> params) {
        var format = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.forLanguageTag(locale));
        for (String param : DATE_PARAMS) {
            params.computeIfPresent(
                    param,
                    (key, value) -> ISO_DATE.matcher(value).matches()
                            ? LocalDate.parse(value).format(format)
                            : value);
        }
    }

    /**
     * Writes the amount of owed or overdue dues, in euro cents, the way the reader's language writes money, such as
     * {@code 60,00 €} in German and {@code €60.00} in English. A value that is not a whole number is left as it is.
     */
    private static void localizeAmountParam(String locale, Map<String, String> params) {
        params.computeIfPresent(AMOUNT_PARAM, (key, value) -> {
            if (!WHOLE_NUMBER.matcher(value).matches()) return value;
            var format = NumberFormat.getCurrencyInstance(Locale.forLanguageTag(locale));
            format.setCurrency(Currency.getInstance("EUR"));
            return format.format(Long.parseLong(value) / 100.0);
        });
    }

    /**
     * Writes the parts of an appointment a change notice names in the reader's language, joined the
     * way a list is read, in place of the names they are stored by.
     */
    private static void localizeChangedParts(String locale, Map<String, String> params) {
        String names = params.get("changedParts");
        if (names == null || names.isBlank()) return;
        var words = LOCALIZER.get("notifications", locale, "changedPart");
        params.put(
                "changedParts",
                Arrays.stream(names.split(","))
                        .map(name -> words.getOrDefault(name, name))
                        .collect(Collectors.joining(", ")));
    }

    private static void localizeLabelParam(
            String locale, Map<String, String> params, String param, String section, String prefix) {
        String name = params.get(param);
        if (name == null) return;
        String localized = LOCALIZER.get("notifications", locale, section).get(prefix + name);
        if (localized != null) {
            params.put(param, localized);
        }
    }

    /**
     * The template one notification is worded by: the sentence its parameters name as their variant
     * where one is written, otherwise the type's own, each in its plural where a count calls for one.
     *
     * <p>Languages like German and English need different words for one and for several, so a count
     * among the parameters ({@code count}, {@code days}, {@code daysBefore}, {@code pendingCount})
     * prefers the {@code .one} or {@code .other} spelling of a key where it is written.
     *
     * @param templates the section of the bundle the key lives in
     * @param key       the type's key in that section
     * @param n         the notification, whose parameters may name a variant
     * @param params    its parameters as text
     * @return the template, or {@code null} where none is written
     */
    private static String templateFor(
            Map<String, String> templates, String key, Notification n, Map<String, String> params) {
        var typed = n.data().params();
        String variant = typed == null ? null : typed.variant();
        if (variant != null) {
            String chosen = pluralOf(templates, key + "." + variant, params);
            if (chosen != null) return chosen;
        }
        return pluralOf(templates, key, params);
    }

    private static String pluralOf(Map<String, String> templates, String key, Map<String, String> params) {
        Integer count = extractCountParam(params);
        if (count != null) {
            String plural = templates.get(key + (count == 1 ? ".one" : ".other"));
            if (plural != null) return plural;
        }
        return templates.get(key);
    }

    /**
     * Picks the first integer-valued count-like param ({@code count}, {@code days},
     * {@code daysBefore}, {@code pendingCount}) so {@link #resolveMessage} can route to the right
     * plural variant. Returns {@code null} when no recognised count param is present or parseable,
     * trying the next candidate after one that is not a number.
     */
    private static @Nullable Integer extractCountParam(Map<String, String> params) {
        for (String key : COUNT_PARAMS) {
            Integer count = parseCount(params.get(key));
            if (count != null) return count;
        }
        return null;
    }

    private static @Nullable Integer parseCount(String value) {
        if (value == null) return null;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException notACount) {
            return null;
        }
    }

    /**
     * Renders the link's query, which is how a mail or feed entry about a comment opens on that
     * comment rather than on the top of the page it hangs under.
     */
    private static String queryString(@Nullable Map<String, Object> query) {
        if (query == null || query.isEmpty()) return "";
        var rendered = new StringJoiner("&", "?", "");
        for (var entry : query.entrySet()) {
            rendered.add(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8) + "="
                    + URLEncoder.encode(String.valueOf(entry.getValue()), StandardCharsets.UTF_8));
        }
        return rendered.toString();
    }

    /**
     * Appends {@code station=<uid>} or {@code cluster=<uid>} to {@code url} when the home's identity
     * is known and the URL points into the home's own area. A link into another area is left
     * untouched, so a station's mail never names a station on an association's page.
     */
    private static String withHome(String url, LinkHome home) {
        UUID uid = home.uid();
        if (uid == null) return url;
        int pathStart = url.indexOf("/", url.indexOf("://") + 3);
        String path = pathStart < 0 ? "" : url.substring(pathStart);
        String area = home.kind() == DigestGroup.Kind.STATION ? "station" : "cluster";
        if (!path.equals("/" + area) && !path.startsWith("/" + area + "/") && !path.startsWith("/" + area + "?")) {
            return url;
        }
        char separator = url.contains("?") ? '&' : '?';
        return url + separator + area + "=" + uid;
    }

    /**
     * Injects synthetic params used by feed-title templates: status-with-symbol for status-bearing
     * types, etc. Anything that requires a locale or symbol mapping lives here so the template
     * itself stays a simple placeholder string.
     */
    private void augmentTitleParams(String locale, Notification n, Map<String, String> params) {
        var orig = n.data().params();
        if (orig instanceof NotificationParams.EventRegistrationStatus p) {
            params.put("statusLabel", registrationStatusLabel(locale, p));
        } else if (orig instanceof NotificationParams.LendingStatusChange p) {
            params.put("statusLabel", resolveStatusWithSymbol(locale, p.status().name()));
        }
    }
}
