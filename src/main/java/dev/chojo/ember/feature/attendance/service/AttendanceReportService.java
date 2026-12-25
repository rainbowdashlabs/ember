/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.attendance.service;

import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.AttendanceRefusal;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.attendance.entity.AttendanceEntry;
import dev.chojo.ember.feature.attendance.entity.AttendanceReportPreset;
import dev.chojo.ember.feature.attendance.entity.AttendanceSession;
import dev.chojo.ember.feature.attendance.entity.CaregiverKey;
import dev.chojo.ember.feature.attendance.entity.ExtraTime;
import dev.chojo.ember.feature.attendance.entity.TimeRule;
import dev.chojo.ember.feature.attendance.repository.AttendanceRepository;
import dev.chojo.ember.feature.attendance.repository.AttendanceTimeRuleRepository;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.members.entity.MemberGroup;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.MemberGroupRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.restriction.RestrictionMember;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.StationLogoService;
import dev.chojo.ember.util.CsvWriter;
import dev.chojo.ember.util.DocumentName;
import dev.chojo.ember.util.DocumentPeriod;
import dev.chojo.ember.util.DocumentWord;
import dev.chojo.ember.util.ExportedDocument;
import dev.chojo.ember.util.TypstCompiler;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static org.slf4j.LoggerFactory.getLogger;

/**
 * Service for building attendance reports, managing report presets, and exporting reports as PDF.
 * Supports filtering by date range, groups, and members, with monthly aggregation.
 */
@Singleton
public class AttendanceReportService {
    private static final Logger log = getLogger(AttendanceReportService.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter SHEET_DAY_FMT = DateTimeFormatter.ofPattern("dd.MM.");
    private static final DateTimeFormatter SHEET_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private final AttendanceRepository attendanceRepository;
    private final StationMemberRepository stationMemberRepository;
    private final AccountRepository accountRepository;
    private final StationRepository stationRepository;
    private final MemberGroupRepository memberGroupRepository;
    private final Api apiConfig;
    private final StationLogoService logoService;
    private final AttendanceTimeRuleRepository timeRuleRepository;
    private final RestrictionService restrictionService;

    @Inject
    public AttendanceReportService(
            AttendanceRepository attendanceRepository,
            StationMemberRepository stationMemberRepository,
            AccountRepository accountRepository,
            StationRepository stationRepository,
            MemberGroupRepository memberGroupRepository,
            Api apiConfig,
            StationLogoService logoService,
            AttendanceTimeRuleRepository timeRuleRepository,
            RestrictionService restrictionService) {
        this.attendanceRepository = attendanceRepository;
        this.stationMemberRepository = stationMemberRepository;
        this.accountRepository = accountRepository;
        this.stationRepository = stationRepository;
        this.memberGroupRepository = memberGroupRepository;
        this.apiConfig = apiConfig;
        this.logoService = logoService;
        this.timeRuleRepository = timeRuleRepository;
        this.restrictionService = restrictionService;
    }

    /**
     * Retrieves all report presets for a station.
     */
    public List<AttendanceReportPreset> findPresets(int stationId) {
        return attendanceRepository.findPresets(stationId);
    }

    /**
     * Creates a new report preset holding every user type and every group the filter selects.
     *
     * <p>A missing list counts as an empty one, but a preset needs at least one user type or at
     * least one group: a filter that selects nobody is not worth saving.
     *
     * <p>A caregiver key, when given, needs at least one user type or group for the children and stands for at
     * least one child per caregiver, as a report billed with it does.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the preset selects neither, a list carries an
     *                                             empty entry, or the caregiver key names no children or fewer
     *                                             than one per caregiver
     */
    public AttendanceReportPreset createPreset(
            int stationId,
            String name,
            List<StationUserType> userTypes,
            List<Integer> groupIds,
            String period,
            String rounding,
            @Nullable CaregiverKey key) {
        var types = presetSelection(userTypes);
        var groups = presetSelection(groupIds);
        if (types.isEmpty() && groups.isEmpty()) {
            throw AttendanceRefusal.ATTENDANCE_REPORT_PRESET_SELECTS_NOBODY.raise();
        }
        CaregiverKey checkedKey = null;
        if (key != null) {
            var childTypes = presetSelection(key.childTypes());
            var childGroups = presetSelection(key.childGroupIds());
            if (childTypes.isEmpty() && childGroups.isEmpty()) {
                throw AttendanceRefusal.ATTENDANCE_BILLING_AUDIENCE_MISSING.raise();
            }
            if (!key.valid()) throw AttendanceRefusal.ATTENDANCE_BILLING_KEY_INVALID.raise();
            checkedKey = new CaregiverKey(
                    childTypes,
                    childGroups,
                    key.childrenPerCaregiver(),
                    key.firstGroupCaregivers(),
                    key.listParticipants());
        }
        var preset = attendanceRepository.createPreset(stationId, name, types, groups, period, rounding, checkedKey);
        log.info("Created attendance report preset {} for station {}", preset.id(), stationId);
        return preset;
    }

    /**
     * Deletes a report preset by its identifier.
     */
    public boolean deletePreset(int id) {
        if (attendanceRepository.deletePreset(id)) {
            log.info("Deleted attendance report preset {}", id);
            return true;
        }
        log.warn("Cannot delete attendance report preset: preset {} not found", id);
        return false;
    }

    private static <T> List<T> presetSelection(List<T> selection) {
        if (selection == null) return List.of();
        if (selection.stream().anyMatch(Objects::isNull)) {
            throw AttendanceRefusal.ATTENDANCE_REPORT_PRESET_EMPTY_ENTRY.raise();
        }
        return selection.stream().distinct().toList();
    }

    /**
     * Builds an attendance report with member summaries, session data, and monthly breakdowns.
     * Filters members by role or group and aggregates hours within the given time range.
     *
     * <p>A member who was at nothing in the period is left out rather than listed with a nought. The
     * monthly tables have always done this; the overall one used to list every member of the chosen
     * groups, so the same report contradicted itself on the same page and a reader scrolled past
     * empty rows to find the people who had actually been there. Preview and printout are built from
     * these same rows, so both show the same thing.
     */
    public ReportData buildReport(
            int stationId,
            List<StationUserType> userTypes,
            List<Integer> groupIds,
            Instant from,
            Instant to,
            String rounding) {
        return buildReport(stationId, userTypes, groupIds, from, to, rounding, null);
    }

    /**
     * Builds the report as {@link #buildReport(int, List, List, Instant, Instant, String)} does, and with a caregiver
     * key also what each listed person can be billed for: the members of the report count as caregivers, the
     * children named by the key are counted per session, the first group of children makes the key's first group
     * caregivers billable and every further started group one more. Where more caregivers were present, each one's
     * hours count by the share of billable caregivers among the present ones. A session marked to bill all caregivers
     * makes every caregiver present billable with all their hours, whatever the number of children.
     *
     * @param key the caregiver key, or {@code null} for the plain report
     */
    public ReportData buildReport(
            int stationId,
            List<StationUserType> userTypes,
            List<Integer> groupIds,
            Instant from,
            Instant to,
            String rounding,
            @Nullable CaregiverKey key) {
        ZoneId zone = resolveTimezone(stationId);
        Locale locale = resolveLocale(stationId);
        DateTimeFormatter monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", locale);
        var rawIdSet = new LinkedHashSet<Integer>();
        var filterLabels = new ArrayList<String>();
        for (var gid : groupIds) {
            rawIdSet.addAll(attendanceRepository.findMemberIdsByGroup(gid));
            var group = memberGroupRepository.findById(gid);
            filterLabels.add(group.map(MemberGroup::name).orElse("Gruppe #" + gid));
        }
        for (var ut : userTypes) {
            rawIdSet.addAll(attendanceRepository.findMemberIdsByUserType(stationId, ut));
            filterLabels.add(DocumentWord.forUserType(ut.name(), locale.getLanguage()));
        }
        String filterLabel = String.join(", ", filterLabels);
        var memberIds = Set.copyOf(rawIdSet);
        var childIds = new LinkedHashSet<Integer>();
        if (key != null) {
            for (var gid : key.childGroupIds()) childIds.addAll(attendanceRepository.findMemberIdsByGroup(gid));
            for (var ut : key.childTypes())
                childIds.addAll(attendanceRepository.findMemberIdsByUserType(stationId, ut));
            childIds.removeAll(memberIds);
        }
        var sessions = attendanceRepository.findSessionsByStationInRange(stationId, from, to);
        var rulesBySession = timeRuleRepository.findSessionRules(
                sessions.stream().map(AttendanceSession::id).toList());
        var restrictionMembers = rulesBySession.isEmpty()
                ? Map.<Integer, RestrictionMember>of()
                : restrictionService.membersOf(memberIds);

        var memberNames = new LinkedHashMap<Integer, String>();
        var memberTotalHours = new LinkedHashMap<Integer, Double>();
        var memberPreparation = new LinkedHashMap<Integer, Integer>();
        var memberFollowUp = new LinkedHashMap<Integer, Integer>();
        var memberSessionCount = new LinkedHashMap<Integer, Integer>();
        var memberPresentCount = new LinkedHashMap<Integer, Integer>();
        var memberBillable = new LinkedHashMap<Integer, Double>();
        var monthlyBillable = new LinkedHashMap<YearMonth, Map<Integer, Double>>();

        var monthlyHours = new LinkedHashMap<YearMonth, Map<Integer, Double>>();
        var monthlySessions = new LinkedHashMap<YearMonth, Map<Integer, Integer>>();
        var monthlyPresent = new LinkedHashMap<YearMonth, Map<Integer, Integer>>();
        var monthlyPreparation = new LinkedHashMap<YearMonth, Map<Integer, Integer>>();
        var monthlyFollowUp = new LinkedHashMap<YearMonth, Map<Integer, Integer>>();
        var monthlySessionData = new LinkedHashMap<YearMonth, List<SessionData>>();

        var sessionDataList = new ArrayList<SessionData>();

        for (var session : sessions) {
            var allEntries = attendanceRepository.findEntries(session.id());
            var expectedEntries = allEntries.stream()
                    .filter(e -> e.source() == AttendanceEntry.EntrySource.EXPECTED)
                    .toList();
            int expectedCount = expectedEntries.size();
            int presentCount = (int) expectedEntries.stream()
                    .filter(e -> e.status() == AttendanceEntry.AttendanceStatus.PRESENT)
                    .count();
            var presentEntriesInFilter = allEntries.stream()
                    .filter(e -> memberIds.contains(e.memberId()))
                    .filter(e -> e.status() == AttendanceEntry.AttendanceStatus.PRESENT)
                    .toList();
            if (presentEntriesInFilter.isEmpty()) continue;

            YearMonth ym = session.startTime() != null
                    ? YearMonth.from(session.startTime().atZone(zone))
                    : null;

            var rules = rulesBySession.getOrDefault(session.id(), List.of());
            var presentChildren = key == null
                    ? List.<Integer>of()
                    : allEntries.stream()
                            .filter(e -> childIds.contains(e.memberId()))
                            .filter(e -> e.status() == AttendanceEntry.AttendanceStatus.PRESENT)
                            .map(AttendanceEntry::memberId)
                            .distinct()
                            .toList();
            int billableCaregivers;
            if (key == null) billableCaregivers = 0;
            else if (session.billAllCaregivers()) billableCaregivers = presentEntriesInFilter.size();
            else
                billableCaregivers = CaregiverKey.billableCaregivers(
                        presentChildren.size(), key.childrenPerCaregiver(), key.firstGroupCaregivers());
            double share = CaregiverKey.share(billableCaregivers, presentEntriesInFilter.size());
            var entryDataList = new ArrayList<SessionMemberEntry>();
            for (var entry : presentEntriesInFilter) {
                String name = resolveMemberName(entry.memberId(), memberNames);
                Instant checkIn = entry.shownCheckIn(session.startTime());
                Instant checkOut = entry.shownCheckOut(session.endTime());
                ExtraTime extra = checkIn == null || checkOut == null
                        ? ExtraTime.NONE
                        : extraTimeOf(entry, rules, restrictionMembers);
                double hours = computeHours(entry, checkIn, checkOut, rounding, session, extra);
                Double billable = key == null ? null : hours * share;

                entryDataList.add(new SessionMemberEntry(
                        entry.memberId(),
                        name,
                        entry.status(),
                        checkIn != null ? LocalDateTime.ofInstant(checkIn, zone) : null,
                        checkOut != null ? LocalDateTime.ofInstant(checkOut, zone) : null,
                        hours,
                        extra.preparationMinutes(),
                        extra.followUpMinutes(),
                        billable));

                memberTotalHours.merge(entry.memberId(), hours, Double::sum);
                if (billable != null) memberBillable.merge(entry.memberId(), billable, Double::sum);
                memberPreparation.merge(entry.memberId(), extra.preparationMinutes(), Integer::sum);
                memberFollowUp.merge(entry.memberId(), extra.followUpMinutes(), Integer::sum);
                memberSessionCount.merge(entry.memberId(), 1, Integer::sum);
                if (entry.status() == AttendanceEntry.AttendanceStatus.PRESENT) {
                    memberPresentCount.merge(entry.memberId(), 1, Integer::sum);
                }

                if (ym != null) {
                    monthlyHours
                            .computeIfAbsent(ym, _ -> new LinkedHashMap<>())
                            .merge(entry.memberId(), hours, Double::sum);
                    if (billable != null) {
                        monthlyBillable
                                .computeIfAbsent(ym, _ -> new LinkedHashMap<>())
                                .merge(entry.memberId(), billable, Double::sum);
                    }
                    monthlySessions
                            .computeIfAbsent(ym, _ -> new LinkedHashMap<>())
                            .merge(entry.memberId(), 1, Integer::sum);
                    monthlyPreparation
                            .computeIfAbsent(ym, _ -> new LinkedHashMap<>())
                            .merge(entry.memberId(), extra.preparationMinutes(), Integer::sum);
                    monthlyFollowUp
                            .computeIfAbsent(ym, _ -> new LinkedHashMap<>())
                            .merge(entry.memberId(), extra.followUpMinutes(), Integer::sum);
                    if (entry.status() == AttendanceEntry.AttendanceStatus.PRESENT) {
                        monthlyPresent
                                .computeIfAbsent(ym, _ -> new LinkedHashMap<>())
                                .merge(entry.memberId(), 1, Integer::sum);
                    }
                }
            }

            Integer countedMinutes = session.countedMinutes();
            var sessionData = new SessionData(
                    session.id(),
                    Objects.requireNonNullElse(session.title(), ""),
                    session.startTime() != null
                            ? session.startTime().atZone(zone).toLocalDate()
                            : null,
                    session.endTime() != null ? session.endTime().atZone(zone).toLocalDate() : null,
                    session.startTime() != null
                            ? session.startTime().atZone(zone).toLocalTime()
                            : null,
                    session.endTime() != null ? session.endTime().atZone(zone).toLocalTime() : null,
                    expectedCount,
                    presentCount,
                    countedMinutes != null ? countedMinutes / 60.0 : null,
                    entryDataList,
                    key == null ? null : presentChildren.size(),
                    key == null ? null : billableCaregivers,
                    key == null ? null : share,
                    key == null || !key.listParticipants()
                            ? List.of()
                            : presentChildren.stream()
                                    .map(id -> resolveMemberName(id, memberNames))
                                    .sorted(String::compareToIgnoreCase)
                                    .toList());
            sessionDataList.add(sessionData);
            if (ym != null) {
                monthlySessionData.computeIfAbsent(ym, _ -> new ArrayList<>()).add(sessionData);
            }
        }

        var memberSummaries = new ArrayList<MemberSummary>();
        for (int memberId : memberIds) {
            double hours = memberTotalHours.getOrDefault(memberId, 0.0);
            int attended = memberSessionCount.getOrDefault(memberId, 0);
            if (hours == 0 && attended == 0) continue;
            memberSummaries.add(new MemberSummary(
                    memberId,
                    resolveMemberName(memberId, memberNames),
                    hours,
                    attended,
                    memberPresentCount.getOrDefault(memberId, 0),
                    memberPreparation.getOrDefault(memberId, 0),
                    memberFollowUp.getOrDefault(memberId, 0),
                    key == null ? null : CaregiverKey.fullHours(memberBillable.getOrDefault(memberId, 0.0))));
        }
        memberSummaries.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));

        var monthlySummaryList = new ArrayList<MonthSummary>();
        for (var ym : monthlyHours.keySet()) {
            var monthMembers = new ArrayList<MemberSummary>();
            var hoursMap = monthlyHours.get(ym);
            var sessMap = monthlySessions.getOrDefault(ym, Map.of());
            var presMap = monthlyPresent.getOrDefault(ym, Map.of());
            var prepMap = monthlyPreparation.getOrDefault(ym, Map.of());
            var followMap = monthlyFollowUp.getOrDefault(ym, Map.of());
            var billableMap = monthlyBillable.getOrDefault(ym, Map.of());
            for (int memberId : memberIds) {
                double h = hoursMap.getOrDefault(memberId, 0.0);
                if (h == 0 && sessMap.getOrDefault(memberId, 0) == 0) continue;
                String name = resolveMemberName(memberId, memberNames);
                monthMembers.add(new MemberSummary(
                        memberId,
                        name,
                        h,
                        sessMap.getOrDefault(memberId, 0),
                        presMap.getOrDefault(memberId, 0),
                        prepMap.getOrDefault(memberId, 0),
                        followMap.getOrDefault(memberId, 0),
                        key == null ? null : CaregiverKey.fullHours(billableMap.getOrDefault(memberId, 0.0))));
            }
            monthMembers.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
            var monthSessions = monthlySessionData.getOrDefault(ym, List.of());
            monthlySummaryList.add(
                    new MonthSummary(monthFmt.format(ym.atDay(1).atStartOfDay(zone)), monthMembers, monthSessions));
        }

        return new ReportData(
                filterLabel,
                memberSummaries,
                sessionDataList,
                monthlySummaryList,
                key == null ? null : key.childrenPerCaregiver(),
                key == null ? null : key.firstGroupCaregivers());
    }

    /**
     * Exports an attendance report as a PDF using Typst templates.
     * Includes station logo, member hours, session details, and monthly summaries.
     *
     * @return the PDF bytes, or empty if generation fails
     */
    public Optional<ExportedDocument> exportReportPdf(
            int stationId,
            List<StationUserType> userTypes,
            List<Integer> groupIds,
            Instant from,
            Instant to,
            String rounding,
            String generatedBy,
            String period) {
        return exportReportPdf(stationId, userTypes, groupIds, from, to, rounding, generatedBy, period, null);
    }

    /**
     * Exports the report as a PDF, with a caregiver key also the billable hours, the children and billable
     * caregivers of each session and, when asked for, the children present by name.
     *
     * @param key the caregiver key, or {@code null} for the plain report
     * @return the PDF bytes, or empty if generation fails
     */
    public Optional<ExportedDocument> exportReportPdf(
            int stationId,
            List<StationUserType> userTypes,
            List<Integer> groupIds,
            Instant from,
            Instant to,
            String rounding,
            String generatedBy,
            String period,
            @Nullable CaregiverKey key) {
        var report = buildReport(stationId, userTypes, groupIds, from, to, rounding, key);
        ZoneId zone = resolveTimezone(stationId);
        var station = stationRepository.findById(stationId).orElse(null);
        String language = StationFormat.languageOf(station);

        var data = new LinkedHashMap<String, Object>();
        data.put("from", DATE_FMT.format(from.atZone(zone)));
        data.put("to", DATE_FMT.format(to.atZone(zone)));
        data.put("filterLabel", report.filterLabel());
        data.put("billing", report.childrenPerCaregiver() != null);
        data.put(
                "childrenPerCaregiver",
                report.childrenPerCaregiver() == null ? "" : String.valueOf(report.childrenPerCaregiver()));
        data.put(
                "firstGroupCaregivers",
                report.firstGroupCaregivers() == null ? "" : String.valueOf(report.firstGroupCaregivers()));
        data.put(
                "members",
                report.members().stream()
                        .map(member -> memberToMap(member, language))
                        .toList());
        data.put(
                "monthlySummaries",
                report.monthlySummaries().stream()
                        .map(ms -> {
                            var m = new LinkedHashMap<String, Object>();
                            m.put("month", ms.month());
                            m.put(
                                    "members",
                                    ms.members().stream()
                                            .map(member -> memberToMap(member, language))
                                            .toList());
                            m.put(
                                    "sessions",
                                    ms.sessions().stream()
                                            .map(session -> sessionToMap(session, language))
                                            .toList());
                            return m;
                        })
                        .toList());
        data.put(
                "sessions",
                report.sessions().stream()
                        .map(session -> sessionToMap(session, language))
                        .toList());

        data.put("stationName", station != null ? station.name() : "");
        data.put("generatedBy", generatedBy != null ? generatedBy : "");
        data.put("generatedAt", DATE_FMT.format(Instant.now().atZone(zone)));
        data.put("baseUrl", apiConfig.baseUrl());
        data.put("showInstanceUrl", StationFormat.showsInstanceUrl(station));
        data.put("hasLogo", false);

        try {
            var logo = logoService.original(stationId);
            String templateName = language + "/" + reportTemplate(period);
            String filename = reportFileName(period, from, zone, language, report.filterLabel());
            return Optional.of(new ExportedDocument(renderPdf(data, templateName, logo.orElse(null)), filename));
        } catch (Exception e) {
            log.error("Failed to export attendance report PDF", e);
            return Optional.empty();
        }
    }

    /**
     * The same summary as a spreadsheet, for a reader who has to add the hours up somewhere else.
     *
     * <p>The rows are the ones the preview shows and the printout prints, so the three cannot
     * disagree: a member left out of one is left out of all of them. The per-session detail below the
     * summary is deliberately not here, because what this is for is the total against a name. The
     * preparation and follow-up counted into that total stand beside it in minutes, so a reader can
     * distinguish the time spent at appointments from the time spent around them.
     */
    public Optional<ExportedDocument> exportReportCsv(
            int stationId,
            List<StationUserType> userTypes,
            List<Integer> groupIds,
            Instant from,
            Instant to,
            String rounding,
            String period,
            CsvWriter.Separator separator) {
        return exportReportCsv(stationId, userTypes, groupIds, from, to, rounding, period, separator, null);
    }

    /**
     * The printout a period is laid out as: a year opens with a table of contents and its summary, a quarter with its
     * summary on the first page, and both give every month a page of its own; any other period is one summary
     * followed by its sessions.
     */
    static String reportTemplate(String period) {
        return switch (period) {
            case "year" -> "attendance-report-year.typ";
            case "quarter" -> "attendance-report-quarter.typ";
            default -> "attendance-report-period.typ";
        };
    }

    /**
     * Exports the report as a spreadsheet, with a caregiver key also each person's billable hours.
     *
     * @param key the caregiver key, or {@code null} for the plain report
     */
    public Optional<ExportedDocument> exportReportCsv(
            int stationId,
            List<StationUserType> userTypes,
            List<Integer> groupIds,
            Instant from,
            Instant to,
            String rounding,
            String period,
            CsvWriter.Separator separator,
            @Nullable CaregiverKey key) {
        var report = buildReport(stationId, userTypes, groupIds, from, to, rounding, key);
        boolean billing = report.childrenPerCaregiver() != null;
        var station = stationRepository.findById(stationId).orElse(null);
        String locale = StationFormat.languageOf(station);
        ZoneId zone = resolveTimezone(stationId);

        boolean english = "en".equals(locale);
        var headers = new ArrayList<>(List.of(
                DocumentWord.MEMBERS.in(locale),
                english ? "Sessions" : "Termine",
                english ? "Hours" : "Stunden",
                english ? "Preparation (min)" : "Vorbereitung (Min.)",
                english ? "Follow-up (min)" : "Nachbereitung (Min.)"));
        if (billing) headers.add(english ? "Billable hours" : "Abrechenbare Stunden");
        var rows = report.members().stream()
                .map(member -> {
                    var row = new ArrayList<>(List.of(
                            member.name(),
                            String.valueOf(member.sessionCount()),
                            hoursIn(member.totalHours(), locale),
                            String.valueOf(member.preparationMinutes()),
                            String.valueOf(member.followUpMinutes())));
                    Double billable = member.billableHours();
                    if (billing) row.add(String.valueOf(Math.round(billable == null ? 0 : billable)));
                    return (List<String>) row;
                })
                .toList();

        String filename =
                reportFileName(period, from, zone, locale, report.filterLabel()).replaceAll("\\.pdf$", ".csv");
        return Optional.of(ExportedDocument.ofText(CsvWriter.write(headers, rows, separator), filename));
    }

    /**
     * Hours written the way the station's own language writes a number, to one decimal.
     *
     * <p>Seven and a half is {@code 7,5} in German and {@code 7.5} in English, whatever locale the
     * server runs in. A spreadsheet reads a number it does not recognise as text, which is the
     * difference between a column that adds up and one that does not, and a printed sheet reads the
     * same as the spreadsheet beside it.
     *
     * @param hours    the hours
     * @param language the station's language
     * @return the hours as the station writes them
     */
    static String hoursIn(double hours, String language) {
        Locale numbers = "en".equals(language) ? Locale.ENGLISH : Locale.GERMANY;
        return new DecimalFormat("0.0", DecimalFormatSymbols.getInstance(numbers)).format(hours);
    }

    /**
     * A share of hours cut to two decimals, never rounded up, so the parts a billed total is added up from can be
     * followed and none of them claims more than it is worth. The total itself adds up the exact shares.
     */
    static String exactHoursIn(double hours, String language) {
        Locale numbers = "en".equals(language) ? Locale.ENGLISH : Locale.GERMANY;
        var cut = BigDecimal.valueOf(hours).setScale(2, RoundingMode.DOWN);
        return new DecimalFormat("0.00", DecimalFormatSymbols.getInstance(numbers)).format(cut);
    }

    /**
     * What a reader finds this report called in their downloads folder.
     *
     * <p>Reads {@code Anwesenheit - Jugend - Januar 2026.pdf}: what it is, whose it is, and when it
     * covers. The filter goes in only where it names one thing, because a report covering several
     * groups is about all of them and a name carrying only the first would claim something the document
     * does not.
     */
    static String reportFileName(String period, Instant from, ZoneId zone, String locale, String filterLabel) {
        String oneFilter = filterLabel != null && !filterLabel.contains(",") ? filterLabel : "";
        return DocumentName.of(
                "pdf",
                DocumentWord.ATTENDANCE.in(locale),
                DocumentName.part(DocumentWord.forUserType(oneFilter, locale)),
                DocumentPeriod.of(period, from, zone, locale));
    }

    /**
     * What one entry adds to the hours, rounded the way the report was asked for.
     *
     * <p>How long the presence is worth is the sheet's to decide: a sheet with a number of its own
     * counts a whole presence as that number and a part of one as its share, and a sheet without
     * counts the clock. Preparation and follow-up come on top in full, also on a sheet with a number
     * of its own, since that number shows what the appointment is worth and not the work around it.
     * The rounding comes last, over the whole duty, so the printed number is the one that was added
     * up.
     */
    private double computeHours(
            AttendanceEntry entry,
            @Nullable Instant checkIn,
            @Nullable Instant checkOut,
            String rounding,
            AttendanceSession session,
            ExtraTime extra) {
        if (entry.status() != AttendanceEntry.AttendanceStatus.PRESENT || checkIn == null || checkOut == null) return 0;
        double hours = session.countedHours(checkIn, checkOut) + extra.totalMinutes() / 60.0;
        return switch (rounding) {
            case "ceil" -> Math.ceil(hours);
            case "round" -> Math.round(hours * 2) / 2.0;
            default -> Math.round(hours * 100) / 100.0;
        };
    }

    /**
     * One sheet as the report template reads it.
     *
     * <p>A sheet that runs into another day shows it: its own line carries the second date, and every
     * arrival and departure under it carries the day it happened on, since a time on its own would
     * be two different moments at once. A sheet counted by hand shows that too, so that a reader
     * adding the column up can see why it does not follow the times printed beside it.
     */
    private Map<String, Object> sessionToMap(SessionData s, String language) {
        boolean spansDays = s.endDate() != null && !s.endDate().equals(s.date());
        var m = new LinkedHashMap<String, Object>();
        m.put("title", s.title());
        m.put("expectedCount", s.expectedCount());
        m.put("presentCount", s.presentCount());
        m.put("date", s.date());
        m.put("endDate", spansDays ? s.endDate() : "");
        m.put("startTime", s.startTime());
        m.put("endTime", s.endTime());
        Double countedHours = s.countedHours();
        m.put("countedHours", countedHours != null ? hoursIn(countedHours, language) : "");
        Integer children = s.children();
        Integer billableCaregivers = s.billableCaregivers();
        m.put("children", children == null ? "" : String.valueOf(children));
        m.put("billableCaregivers", billableCaregivers == null ? "" : String.valueOf(billableCaregivers));
        m.put("participants", String.join(", ", s.participants()));
        m.put(
                "entries",
                s.entries().stream()
                        .map(e -> {
                            var em = new LinkedHashMap<String, Object>();
                            em.put("name", e.name());
                            em.put("status", e.status());
                            em.put("checkIn", momentInSheet(e.checkIn(), spansDays));
                            em.put("checkOut", momentInSheet(e.checkOut(), spansDays));
                            em.put("hours", hoursIn(e.hours(), language));
                            em.put("extra", extraTimeText(e.preparationMinutes(), e.followUpMinutes(), language));
                            Double billable = e.billableHours();
                            em.put("billableHours", billable == null ? "" : exactHoursIn(billable, language));
                            return em;
                        })
                        .toList());
        return m;
    }

    /**
     * The preparation and follow-up counted for one person, as the line beside their name reads it,
     * empty where there was none. Only the parts that count are named.
     */
    static String extraTimeText(int preparationMinutes, int followUpMinutes, String language) {
        boolean english = "en".equals(language);
        var parts = new ArrayList<String>();
        if (preparationMinutes > 0) {
            parts.add(
                    english
                            ? "+" + preparationMinutes + " min preparation"
                            : "+" + preparationMinutes + " Min. Vorbereitung");
        }
        if (followUpMinutes > 0) {
            parts.add(
                    english ? "+" + followUpMinutes + " min follow-up" : "+" + followUpMinutes + " Min. Nachbereitung");
        }
        return String.join(", ", parts);
    }

    /**
     * A moment as it is printed inside a sheet: a time, with the day in front of it where the sheet
     * runs over more than one.
     */
    private String momentInSheet(LocalDateTime moment, boolean spansDays) {
        if (moment == null) return "";
        return spansDays
                ? SHEET_DAY_FMT.format(moment) + " " + SHEET_TIME_FMT.format(moment)
                : SHEET_TIME_FMT.format(moment);
    }

    private Map<String, Object> memberToMap(MemberSummary m, String language) {
        var map = new LinkedHashMap<String, Object>();
        map.put("name", m.name());
        map.put("totalHours", hoursIn(m.totalHours(), language));
        map.put("sessionCount", m.sessionCount());
        map.put("presentCount", m.presentCount());
        Double billable = m.billableHours();
        map.put("billableHours", billable == null ? "" : String.valueOf(Math.round(billable)));
        return map;
    }

    /**
     * The preparation and follow-up one present person is credited with on one sheet: nothing where
     * the sheet shows they did not do it, otherwise what the sheet's rules give them.
     */
    private static ExtraTime extraTimeOf(
            AttendanceEntry entry, List<TimeRule> rules, Map<Integer, RestrictionMember> members) {
        if (entry.skipExtraTime() || rules.isEmpty()) return ExtraTime.NONE;
        RestrictionMember member = members.get(entry.memberId());
        return member == null ? ExtraTime.NONE : ExtraTime.of(rules, member);
    }

    /**
     * The name a member without an account is kept under: the one written down for somebody still to link
     * an account, or the one frozen onto the row when they left. Only a row without either shows its number.
     */
    private static String frozenOrNumber(StationMember member) {
        return member.displayName().isBlank() ? "#" + member.id() : member.displayName();
    }

    private String resolveMemberName(int memberId, Map<Integer, String> cache) {
        return cache.computeIfAbsent(memberId, id -> {
            var member = stationMemberRepository.findById(id);
            if (member.isEmpty()) return "#" + id;
            Integer accountId = member.get().accountId();
            if (accountId == null) return frozenOrNumber(member.get());
            var account = accountRepository.findById(accountId);
            if (account.isEmpty()) return "#" + id;
            Account acc = account.get();
            String name = NameParts.of(acc).official();
            return name.isEmpty() ? acc.email() : name;
        });
    }

    private Locale resolveLocale(int stationId) {
        return StationFormat.localeOf(stationRepository.findById(stationId).orElse(null));
    }

    private ZoneId resolveTimezone(int stationId) {
        return StationFormat.timezoneOf(stationRepository.findById(stationId).orElse(null));
    }

    private byte[] renderPdf(Map<String, Object> data, String templateName, MediaContent logo)
            throws IOException, InterruptedException {
        return TypstCompiler.compileTemplate(
                data,
                templateName,
                logo != null ? new TypstCompiler.StationLogo(logo.data(), logo.contentType()) : null);
    }

    /**
     * Aggregated attendance report with filter label, members, sessions, and monthly breakdowns.
     */
    /**
     * @param childrenPerCaregiver the children per caregiver the billing was made with, absent for a plain report
     * @param firstGroupCaregivers the caregivers billed for the first group of children, absent for a plain report
     */
    public record ReportData(
            String filterLabel,
            List<MemberSummary> members,
            List<SessionData> sessions,
            List<MonthSummary> monthlySummaries,
            @Nullable Integer childrenPerCaregiver,
            @Nullable Integer firstGroupCaregivers) {}

    /**
     * Summary of a member's attendance across all sessions in the report period.
     *
     * @param totalHours         the hours counted, preparation and follow-up included
     * @param preparationMinutes the preparation counted into them
     * @param followUpMinutes    the follow-up counted into them
     * @param billableHours      the full hours billable by the caregiver key, the exact shares of all sessions added
     *                           up and rounded up once; absent without a key
     */
    public record MemberSummary(
            int memberId,
            String name,
            double totalHours,
            int sessionCount,
            int presentCount,
            int preparationMinutes,
            int followUpMinutes,
            @Nullable Double billableHours) {}

    /**
     * Data for a single attendance session including per-member entries.
     *
     * @param date         the day it starts on
     * @param endDate      the day it ends on, which is the same day for all but a camp
     * @param countedHours       what a whole presence there was worth, null where its times decided
     * @param children           the children present, absent without a caregiver key
     * @param billableCaregivers the caregivers billable for them, absent without a caregiver key
     * @param share              the share of their hours the present caregivers are billed for, absent without a key
     * @param participants       the names of the children present, empty unless asked for
     */
    public record SessionData(
            int sessionId,
            String title,
            LocalDate date,
            LocalDate endDate,
            LocalTime startTime,
            LocalTime endTime,
            int expectedCount,
            int presentCount,
            @Nullable Double countedHours,
            List<SessionMemberEntry> entries,
            @Nullable Integer children,
            @Nullable Integer billableCaregivers,
            @Nullable Double share,
            List<String> participants) {}

    /**
     * A member's attendance entry within a specific session.
     *
     * <p>The two moments carry their day, because a sheet that runs over a weekend cannot show when
     * somebody arrived with a time alone. Preparation and follow-up are not in the moments: they are
     * counted into the hours and named beside them, so the times still show when somebody was there.
     *
     * @param hours              the hours counted, preparation and follow-up included
     * @param preparationMinutes the preparation counted into them
     * @param followUpMinutes    the follow-up counted into them
     * @param billableHours      the hours billable by the caregiver key, absent without one
     */
    public record SessionMemberEntry(
            int memberId,
            String name,
            AttendanceEntry.AttendanceStatus status,
            @Nullable LocalDateTime checkIn,
            @Nullable LocalDateTime checkOut,
            double hours,
            int preparationMinutes,
            int followUpMinutes,
            @Nullable Double billableHours) {}

    /**
     * Monthly breakdown with per-member summaries and session details.
     */
    public record MonthSummary(String month, List<MemberSummary> members, List<SessionData> sessions) {}
}
