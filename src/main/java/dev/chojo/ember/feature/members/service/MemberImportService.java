/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.SystemRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.StationAudienceChanged;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.account.service.AccountInviteService;
import dev.chojo.ember.feature.account.service.SetupMail;
import dev.chojo.ember.feature.accountlink.entity.AccountLinkRequest;
import dev.chojo.ember.feature.accountlink.repository.AccountLinkRepository;
import dev.chojo.ember.feature.members.entity.MemberGroup;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.members.entity.ProfileField;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.MemberGroupRepository;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.question.QuestionCheck;
import dev.chojo.ember.feature.question.QuestionKind;
import dev.chojo.ember.feature.question.QuestionValues;
import dev.chojo.ember.util.CsvParser;
import dev.chojo.ember.util.WrittenDay;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Service for importing members from CSV data with configurable column mappings.
 * Supports creating accounts with invitation emails and assigning groups.
 */
@Singleton
public class MemberImportService {
    private static final Logger log = LoggerFactory.getLogger(MemberImportService.class);

    private final AccountRepository accountRepository;
    private final StationMemberRepository stationMemberRepository;
    private final MemberGroupRepository memberGroupRepository;
    private final GroupMembershipService groupMemberships;
    private final ProfileFieldRepository profileFieldRepository;
    private final StationMemberInviteService inviteService;
    private final AccountLinkRepository linkRepository;

    private final DomainEventBus eventBus;

    @Inject
    public MemberImportService(
            AccountRepository accountRepository,
            StationMemberRepository stationMemberRepository,
            MemberGroupRepository memberGroupRepository,
            GroupMembershipService groupMemberships,
            ProfileFieldRepository profileFieldRepository,
            StationMemberInviteService inviteService,
            AccountLinkRepository linkRepository,
            DomainEventBus eventBus) {
        this.eventBus = eventBus;
        this.accountRepository = accountRepository;
        this.stationMemberRepository = stationMemberRepository;
        this.memberGroupRepository = memberGroupRepository;
        this.groupMemberships = groupMemberships;
        this.profileFieldRepository = profileFieldRepository;
        this.inviteService = inviteService;
        this.linkRepository = linkRepository;
    }

    /**
     * Parses a CSV string into headers and rows using the specified separator.
     *
     * <p>Quoted cells are read as CSV defines them, so a cell may hold the separator or a line break; a
     * spreadsheet's sheet quotes every cell that does. Every row has as many cells as the heading, a short
     * one filled with empty cells, so a column always finds its cell.
     *
     * @param csv       the CSV content
     * @param separator the column separator, of which only the first character counts (defaults to ";")
     * @return the parsed headers and data rows
     */
    public ParseResult parseCsv(String csv, String separator) {
        char sep = separator != null && !separator.isEmpty() ? separator.charAt(0) : ';';
        List<List<String>> records;
        try {
            records = CsvParser.records(csv, sep);
        } catch (IOException e) {
            throw SystemRefusal.CSV_NOT_READ.raise();
        }
        if (records.isEmpty()) return new ParseResult(List.of(), List.of());
        var headers = records.getFirst();
        var rows = new ArrayList<List<String>>();
        for (var record : records.subList(1, records.size())) {
            if (record.stream().allMatch(String::isEmpty)) continue;
            var row = new ArrayList<>(record);
            while (row.size() < headers.size()) row.add("");
            rows.add(row);
        }
        return new ParseResult(headers, rows);
    }

    /**
     * The fields of a station that take an answer, which are the only ones a column can be mapped
     * onto. A heading between fields is not something a spreadsheet has a column for, and an age is
     * counted from a date rather than read from a cell.
     */
    private List<ProfileField> valueFields(int stationId) {
        return profileFieldRepository.findByStation(stationId).stream()
                .filter(field -> field.fieldType().holdsValue())
                .toList();
    }

    /**
     * Generates a preview of what the import would create without persisting anything.
     *
     * @param stationId the target station
     * @param csv       the CSV content
     * @param separator  the column separator
     * @param dateFormat how the days in the file are written
     * @param mappings   the column-to-field mappings
     * @param ignored    the rows the reader has struck out, by their place in the file
     * @return the preview with member entries and warnings
     */
    public PreviewResult preview(
            int stationId,
            String csv,
            String separator,
            WrittenDay.Format dateFormat,
            List<ColumnMapping> mappings,
            List<Integer> ignored) {
        var parsed = parseCsv(csv, separator);
        var profileFields = valueFields(stationId);
        var dayColumns = dayColumns(parsed, mappings, profileFields, dateFormat);
        var struckOut = struckOut(ignored);
        var warnings = new ArrayList<String>();
        var members = new ArrayList<MemberPreview>();

        for (int i = 0; i < parsed.rows().size(); i++) {
            var row = mapRow(parsed.headers(), parsed.rows().get(i));
            var mapped = applyMappings(row, mappings, profileFields, dayColumns);
            if (mapped.firstName().isEmpty() && mapped.lastName().isEmpty()) {
                warnings.add("Zeile " + (i + 2) + ": Kein Name, übersprungen");
                continue;
            }
            warnAboutRefusedCells(mapped, profileFields, i + 2, warnings);
            members.add(mapped.at(i, struckOut.contains(i)));
        }

        return new PreviewResult(members, warnings);
    }

    /**
     * The rows the reader struck out, as a set to ask.
     *
     * <p>A list nobody sent is nobody struck out, which is the ordinary case and must not be read as
     * "every row" or as an error.
     */
    private Set<Integer> struckOut(List<Integer> ignored) {
        return ignored == null ? Set.of() : Set.copyOf(ignored);
    }

    /**
     * Imports members from CSV data, creating accounts, assigning roles and groups,
     * setting profile fields, and linking guardian/manager contacts.
     *
     * <p>A new contact's phone number lands in the station's one mobile number field, the same one its
     * members answer, since a field is defined once for every audience.
     *
     * @param stationId the target station
     * @param csv       the CSV content
     * @param separator  the column separator
     * @param dateFormat how the days in the file are written
     * @param mappings   the column-to-field mappings
     * @param ignored    the rows the reader struck out in the preview, by their place in the file
     * @param setupMail  whether the setup mails leave with the accounts or wait to be sent by hand
     * @return the import result with counts and warnings
     */
    public ImportResult importMembers(
            int stationId,
            String csv,
            String separator,
            WrittenDay.Format dateFormat,
            List<ColumnMapping> mappings,
            List<Integer> ignored,
            SetupMail setupMail) {
        var parsed = parseCsv(csv, separator);
        var struckOut = struckOut(ignored);
        var profileFields = valueFields(stationId);
        var dayColumns = dayColumns(parsed, mappings, profileFields, dateFormat);
        var groups = new ArrayList<>(memberGroupRepository.findByStation(stationId));
        var loginRole = stationMemberRepository
                .findPermissionByName(StationPermission.LOGIN)
                .orElseThrow();
        var memberRole = stationMemberRepository
                .findPermissionByName(StationPermission.USER)
                .orElseThrow();
        var guardianRole = stationMemberRepository
                .findPermissionByName(StationPermission.MEMBER_GUARDIAN)
                .orElseThrow();
        var warnings = new ArrayList<String>();
        var managerCache = new HashMap<String, StationMember>();
        var asked = askedAccounts(stationId);
        int membersCreated = 0, managersCreated = 0, managersLinked = 0, groupsAssigned = 0, profileFieldsSet = 0;

        for (int i = 0; i < parsed.rows().size(); i++) {
            if (struckOut.contains(i)) continue;
            var row = mapRow(parsed.headers(), parsed.rows().get(i));
            var mapped = applyMappings(row, mappings, profileFields, dayColumns);
            if (mapped.firstName().isEmpty() && mapped.lastName().isEmpty()) continue;

            var already = whoIsAlreadyHere(stationId, mapped, asked);
            if (already.isPresent()) {
                warnings.add(
                        "Zeile " + (i + 2) + ": " + already.get() + " ist bereits in der Organisation, übersprungen");
                continue;
            }

            String email = mapped.email().trim();

            StationMember member;
            try {
                member = inviteService.newMember(
                        stationId, email, mapped.firstName(), mapped.lastName(), setupMail, null);
                rememberAsked(member, email, asked);
            } catch (AccountInviteService.EmailInUseException e) {
                warnings.add("Zeile " + (i + 2) + ": " + email + " gehört bereits jemand anderem, übersprungen");
                continue;
            }
            stationMemberRepository.setUserType(member.id(), StationUserType.MEMBER);
            stationMemberRepository.grantPermission(member.id(), memberRole.id());
            membersCreated++;

            if (assignGroup(groups, stationId, member.id(), mapped.group(), i + 2, warnings)) {
                groupsAssigned++;
            }

            profileFieldsSet += storeAnswers(member.id(), mapped, profileFields, i + 2, warnings);
            LocalDate joinDate = mapped.joinDate();
            if (joinDate != null) stationMemberRepository.setJoinDate(member.id(), joinDate);

            for (var contact : mapped.contacts()) {
                if (contact.name().isBlank()) continue;
                String mgrKey =
                        contact.name().toLowerCase() + "|" + contact.email().toLowerCase();
                var manager = managerCache.get(mgrKey);

                if (manager == null && !contact.email().isBlank()) {
                    var existing = accountRepository.findByEmail(contact.email());
                    if (existing.isPresent()) {
                        var existingMember = stationMemberRepository.findByStationAndAccount(
                                stationId, existing.get().id());
                        if (existingMember.isPresent()) manager = existingMember.get();
                    }
                }

                if (manager == null) {
                    String mgrFirst = contact.firstName().isBlank() ? contact.name() : contact.firstName();
                    String mgrLast = contact.lastName().isBlank() ? mapped.lastName() : contact.lastName();
                    String mgrEmail = contact.email().trim();

                    if (!mgrEmail.isBlank()) {
                        var mgrExisting = accountRepository.findByEmail(mgrEmail);
                        if (mgrExisting.isPresent()) {
                            var mgrMember = stationMemberRepository.findByStationAndAccount(
                                    stationId, mgrExisting.get().id());
                            if (mgrMember.isPresent()) manager = mgrMember.get();
                        }
                    }
                    if (manager == null) {
                        manager = stationMemberRepository
                                .findByStationAndName(stationId, mgrFirst, mgrLast)
                                .orElse(null);
                    }

                    if (manager == null) {
                        try {
                            manager = inviteService.newMember(stationId, mgrEmail, mgrFirst, mgrLast, setupMail, null);
                        } catch (AccountInviteService.EmailInUseException e) {
                            warnings.add("Zeile " + (i + 2) + ": " + mgrEmail
                                    + " gehört bereits jemand anderem, Kontaktperson übersprungen");
                            continue;
                        }
                        stationMemberRepository.setUserType(manager.id(), StationUserType.GUARDIAN);
                        stationMemberRepository.grantPermission(manager.id(), loginRole.id());
                        stationMemberRepository.grantPermission(manager.id(), guardianRole.id());
                        managersCreated++;

                        if (!contact.phone().isBlank()) {
                            int mgrId = manager.id();
                            int line = i + 2;
                            profileFields.stream()
                                    .filter(f -> f.name().equals("Mobilnummer"))
                                    .findFirst()
                                    .ifPresent(f -> storeAnswer(mgrId, f, contact.phone(), line, warnings));
                        }
                    }
                    managerCache.put(mgrKey, manager);
                }

                stationMemberRepository.addManager(manager.id(), member.id());
                Integer managedAccount = member.accountId();
                if (managedAccount != null) eventBus.publish(StationAudienceChanged.ofAccount(managedAccount));
                managersLinked++;
            }
        }

        log.info(
                "Member import completed: station={}, membersCreated={}, managersCreated={}, managersLinked={}, "
                        + "groupsAssigned={}, profileFieldsSet={}, warnings={}",
                stationId,
                membersCreated,
                managersCreated,
                managersLinked,
                groupsAssigned,
                profileFieldsSet,
                warnings.size());
        eventBus.publish(StationAudienceChanged.at(stationId));
        return new ImportResult(
                membersCreated, managersCreated, managersLinked, groupsAssigned, profileFieldsSet, warnings);
    }

    /**
     * Imports team members (adults) from CSV data with TEAM role instead of MEMBER role.
     *
     * @param stationId the target station
     * @param csv       the CSV content
     * @param separator  the column separator
     * @param dateFormat how the days in the file are written
     * @param mappings   the column-to-field mappings
     * @param setupMail  whether the setup mails leave with the accounts or wait to be sent by hand
     * @return the team import result with counts and warnings
     */
    public TeamImportResult importTeamMembers(
            int stationId,
            String csv,
            String separator,
            WrittenDay.Format dateFormat,
            List<ColumnMapping> mappings,
            List<Integer> ignored,
            SetupMail setupMail) {
        var parsed = parseCsv(csv, separator);
        var profileFields = valueFields(stationId);
        var dayColumns = dayColumns(parsed, mappings, profileFields, dateFormat);
        var struckOut = struckOut(ignored);
        var groups = new ArrayList<>(memberGroupRepository.findByStation(stationId));
        var loginRole = stationMemberRepository
                .findPermissionByName(StationPermission.LOGIN)
                .orElseThrow();
        var warnings = new ArrayList<String>();
        var asked = askedAccounts(stationId);
        int membersCreated = 0, groupsAssigned = 0, profileFieldsSet = 0;

        for (int i = 0; i < parsed.rows().size(); i++) {
            if (struckOut.contains(i)) continue;
            var row = mapRow(parsed.headers(), parsed.rows().get(i));
            var mapped = applyMappings(row, mappings, profileFields, dayColumns);
            if (mapped.firstName().isEmpty() && mapped.lastName().isEmpty()) continue;

            var already = whoIsAlreadyHere(stationId, mapped, asked);
            if (already.isPresent()) {
                warnings.add(
                        "Zeile " + (i + 2) + ": " + already.get() + " ist bereits in der Organisation, übersprungen");
                continue;
            }

            String email = mapped.email().trim();

            StationMember member;
            try {
                member = inviteService.newMember(
                        stationId, email, mapped.firstName(), mapped.lastName(), setupMail, null);
                rememberAsked(member, email, asked);
            } catch (AccountInviteService.EmailInUseException e) {
                warnings.add("Zeile " + (i + 2) + ": " + email + " gehört bereits jemand anderem, übersprungen");
                continue;
            }
            stationMemberRepository.setUserType(member.id(), StationUserType.TEAM);
            stationMemberRepository.grantPermission(member.id(), loginRole.id());
            membersCreated++;

            if (assignGroup(groups, stationId, member.id(), mapped.group(), i + 2, warnings)) {
                groupsAssigned++;
            }

            profileFieldsSet += storeAnswers(member.id(), mapped, profileFields, i + 2, warnings);
            LocalDate joinDate = mapped.joinDate();
            if (joinDate != null) stationMemberRepository.setJoinDate(member.id(), joinDate);
        }

        log.info(
                "Team member import completed: station={}, membersCreated={}, groupsAssigned={}, "
                        + "profileFieldsSet={}, warnings={}",
                stationId,
                membersCreated,
                groupsAssigned,
                profileFieldsSet,
                warnings.size());
        eventBus.publish(StationAudienceChanged.at(stationId));
        return new TeamImportResult(membersCreated, groupsAssigned, profileFieldsSet, warnings);
    }

    /** The mappings by the target they fill, each target's columns in the order they are merged. */
    private static Map<String, List<ColumnMapping>> byTarget(List<ColumnMapping> mappings) {
        var byTarget = new LinkedHashMap<String, List<ColumnMapping>>();
        for (var m : mappings) {
            if ("skip".equals(m.target())) continue;
            byTarget.computeIfAbsent(m.target(), _ -> new ArrayList<>()).add(m);
        }
        byTarget.values().forEach(list -> list.sort(Comparator.comparingInt(ColumnMapping::mergeOrder)));
        return byTarget;
    }

    /**
     * How the days of each target holding them are read: in the format picked for the file, or where
     * that is automatic, in the one detected over every row of the target.
     */
    private Map<String, WrittenDay.Column> dayColumns(
            ParseResult parsed, List<ColumnMapping> mappings, List<ProfileField> fields, WrittenDay.Format picked) {
        var columns = new HashMap<String, WrittenDay.Column>();
        for (var entry : byTarget(mappings).entrySet()) {
            if (!holdsDays(entry.getKey(), fields)) continue;
            var values = parsed.rows().stream()
                    .map(cells -> buildMergedValue(mapRow(parsed.headers(), cells), entry.getValue()))
                    .toList();
            columns.put(entry.getKey(), WrittenDay.Column.of(values, picked, WrittenDay.TwoDigitYears.PAST));
        }
        return columns;
    }

    private static boolean holdsDays(String target, List<ProfileField> fields) {
        return "joinDate".equals(target) || target.startsWith("field:") && asksForDay(fields, target.substring(6));
    }

    /**
     * What one row of the file shows about one member, read through the reader's mappings.
     *
     * <p>A day, whether the join date or the answer to a date question, is read in its target's format
     * and kept as an ISO date. A cell no day reads stays as written, so the date question refuses it
     * with a warning naming the cell.
     */
    private MemberPreview applyMappings(
            Map<String, String> row,
            List<ColumnMapping> mappings,
            List<ProfileField> fields,
            Map<String, WrittenDay.Column> dayColumns) {
        var byTarget = byTarget(mappings);

        String firstName = "", lastName = "", email = "", group = "";
        LocalDate joinDate = null;
        var profileFieldValues = new LinkedHashMap<String, String>();
        var managerData = new HashMap<Integer, String[]>();

        for (var entry : byTarget.entrySet()) {
            String target = entry.getKey();
            String val = buildMergedValue(row, entry.getValue());
            if (val.isEmpty()) continue;

            switch (target) {
                case "firstName" -> firstName = val;
                case "lastName" -> lastName = val;
                case "email" -> email = val;
                case "group" -> group = val;
                case "joinDate" ->
                    joinDate = columnOf(dayColumns, target).read(val).orElse(null);
                default -> {
                    if (target.startsWith("field:")) {
                        profileFieldValues.put(
                                target.substring(6),
                                holdsDays(target, fields) ? asIsoDate(val, columnOf(dayColumns, target)) : val);
                    } else if (target.startsWith("manager:")) {
                        var parts = target.split(":", 3);
                        if (parts.length == 3) {
                            int idx = Integer.parseInt(parts[1]);
                            var arr = managerData.computeIfAbsent(idx, _ -> new String[] {"", "", "", ""});
                            switch (parts[2]) {
                                case "firstName" -> arr[0] = val;
                                case "lastName" -> arr[1] = val;
                                case "phone" -> arr[2] = val;
                                case "email" -> arr[3] = val;
                            }
                        }
                    }
                }
            }
        }

        var contacts = new ArrayList<ContactPreview>();
        managerData.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            String[] named = splitContactName(entry.getValue()[0], entry.getValue()[1]);
            String mgrPhone = entry.getValue()[2];
            String mgrEmail = entry.getValue()[3];
            String mgrName = (named[0] + " " + named[1]).trim();
            if (!mgrName.isBlank()) {
                contacts.add(new ContactPreview(mgrName, named[0], named[1], mgrPhone, mgrEmail));
            }
        });

        return new MemberPreview(firstName, lastName, email, group, joinDate, profileFieldValues, contacts);
    }

    /**
     * The given name and surname of a contact, out of however many columns the file spends on them.
     *
     * <p>A youth list usually spends one column on a whole name, which the wizard points at the given
     * name; its last word is read as the surname, or the child's surname would stand in for it. Two
     * columns, or a name of one word, are left as they are.
     *
     * @param first what was pointed at the given name
     * @param last  what was pointed at the surname, often nothing
     * @return the given name and the surname, in that order
     */
    private String[] splitContactName(String first, String last) {
        if (!last.isBlank()) return new String[] {first, last};
        int lastSpace = first.trim().lastIndexOf(' ');
        if (lastSpace < 0) return new String[] {first, last};
        return new String[] {
            first.trim().substring(0, lastSpace).trim(), first.trim().substring(lastSpace + 1)
        };
    }

    /**
     * Joins the columns mapped onto one target, each split and value-mapped as its mapping defines. A
     * negative split index counts from the end.
     */
    private String buildMergedValue(Map<String, String> row, List<ColumnMapping> mappingsForTarget) {
        var parts = new ArrayList<String>();
        String separator = " ";
        for (var m : mappingsForTarget) {
            String raw = row.getOrDefault(m.csvColumn(), "").trim();
            if (raw.isEmpty()) continue;

            if (m.splitChar() != null && !m.splitChar().isEmpty()) {
                String[] splitParts = raw.split(Pattern.quote(m.splitChar()), -1);
                int idx = m.splitIndex();
                if (idx < 0) idx = splitParts.length + idx;
                if (idx >= 0 && idx < splitParts.length) {
                    raw = splitParts[idx].trim();
                } else {
                    raw = "";
                }
                if (raw.isEmpty()) continue;
            }

            if (m.valueMap() != null && !m.valueMap().isEmpty()) {
                String mapped = m.valueMap().get(raw);
                if (mapped == null) {
                    for (var e : m.valueMap().entrySet()) {
                        if (e.getKey().equalsIgnoreCase(raw)) {
                            mapped = e.getValue();
                            break;
                        }
                    }
                }
                if (mapped != null) raw = mapped;
            }

            parts.add(raw);
            if (m.mergeSeparator() != null && !m.mergeSeparator().isEmpty()) {
                separator = m.mergeSeparator();
            }
        }
        return String.join(separator, parts);
    }

    /** One row keyed by its headers, a repeated header numbered so it does not overwrite the first. */
    private Map<String, String> mapRow(List<String> headers, List<String> cols) {
        var map = new LinkedHashMap<String, String>();
        for (int i = 0; i < headers.size() && i < cols.size(); i++) {
            String header = headers.get(i);
            if (map.containsKey(header)) {
                int suffix = 2;
                while (map.containsKey(header + " (" + suffix + ")")) suffix++;
                header = header + " (" + suffix + ")";
            }
            map.put(header, cols.get(i));
        }
        return map;
    }

    /**
     * Whether this row is about somebody the station already has, and what to call them if so.
     *
     * <p>The address decides where the row carries one, because that is the one thing about a person
     * that is theirs alone. An account carrying it counts as here when it is a member of this station or
     * when a member here has asked to link it; an account known only to other stations is somebody new
     * to this one, who is taken in and asked to link. Where it carries none, the name decides, and only within this station:
     * two people of that name here cannot be distinguished by anything in the row, and the same list
     * imported twice should leave one of each rather than a second copy of everybody.
     *
     * <p>Trimmed and without regard to case on both sides, so a stray space in a spreadsheet does not
     * read as a different person.
     *
     * <p>Contact persons are matched the same way, for the same reason: one with no address of their
     * own is the one of that name here, or a list read twice leaves two of them.
     *
     * @param stationId the station being imported into
     * @param mapped    the row as the mappings read it
     * @param asked     the accounts members of this station have asked to link
     * @return what to call the person already here, or empty where this row is new
     */
    private Optional<String> whoIsAlreadyHere(int stationId, MemberPreview mapped, Set<Integer> asked) {
        if (!mapped.email().isBlank()) {
            String email = mapped.email().trim();
            var account = accountRepository.findByEmail(email);
            if (account.isPresent() && isHere(stationId, account.get().id(), asked)) return Optional.of(email);
        }
        return stationMemberRepository
                .findByStationAndName(stationId, mapped.firstName(), mapped.lastName())
                .map(member ->
                        NameParts.of(mapped.firstName(), mapped.lastName()).official());
    }

    private boolean isHere(int stationId, int accountId, Set<Integer> asked) {
        return asked.contains(accountId)
                || stationMemberRepository
                        .findByStationAndAccount(stationId, accountId)
                        .isPresent();
    }

    /** The accounts members of this station have asked to link, whether or not the owner answered yet. */
    private Set<Integer> askedAccounts(int stationId) {
        return linkRepository.findLatestByStation(stationId).values().stream()
                .map(AccountLinkRequest::accountId)
                .collect(Collectors.toCollection(HashSet::new));
    }

    /**
     * Notes the account a member made from a row waits for, so a second row with the same address is
     * known to be here.
     */
    private void rememberAsked(StationMember member, String email, Set<Integer> asked) {
        if (member.accountId() != null || email.isBlank()) return;
        accountRepository.findByEmail(email).ifPresent(account -> asked.add(account.id()));
    }

    /**
     * The cells of a row that answer one of the station's questions, each with its question, leaving
     * out empty cells and columns pointed at a question the station no longer has.
     */
    private static Map<ProfileField, String> answeredCells(MemberPreview mapped, List<ProfileField> fields) {
        var cells = new LinkedHashMap<ProfileField, String>();
        for (var entry : mapped.profileFields().entrySet()) {
            if (entry.getValue().isBlank()) continue;
            fields.stream()
                    .filter(field -> String.valueOf(field.id()).equals(entry.getKey()))
                    .findFirst()
                    .ifPresent(field -> cells.put(field, entry.getValue()));
        }
        return cells;
    }

    /**
     * Writes the answers of one row into a person's profile.
     *
     * @return how many answers were stored
     */
    private int storeAnswers(
            int memberId, MemberPreview mapped, List<ProfileField> fields, int line, List<String> warnings) {
        int stored = 0;
        for (var cell : answeredCells(mapped, fields).entrySet()) {
            if (storeAnswer(memberId, cell.getKey(), cell.getValue(), line, warnings)) stored++;
        }
        return stored;
    }

    /**
     * Warns about every cell of a row its question will not take, so the preview shows it before the
     * import leaves it out.
     */
    private static void warnAboutRefusedCells(
            MemberPreview mapped, List<ProfileField> fields, int line, List<String> warnings) {
        for (var cell : answeredCells(mapped, fields).entrySet()) {
            if (acceptedAnswer(cell.getKey(), cell.getValue()).isEmpty()) {
                warnings.add(refusedCell(line, cell.getKey(), cell.getValue()));
            }
        }
    }

    /**
     * Writes one cell of the file into the answer a person gives to one of the station's questions.
     *
     * <p>The one way the import stores an answer, and it exists to be the only one. An answer is held
     * as JSON, so a cell never reaches the database as it stands: a telephone number reads as a
     * number with a leading zero, which JSON does not have, and the database refuses the entire
     * reading over the one cell. That went unnoticed twice because two places wrote answers.
     *
     * <p>The cell is measured against the question as an answer typed on the profile would be, and
     * kept in the same shape.
     *
     * @param memberId the person the answer belongs to, who may be the member or a guardian of theirs
     * @param field    the question being answered
     * @param cell     the cell as it stands in the file
     * @param line     the cell's line in the file, for the warning
     * @param warnings where a cell the question does not take is reported
     * @return whether an answer was stored
     */
    private boolean storeAnswer(int memberId, ProfileField field, String cell, int line, List<String> warnings) {
        var answer = acceptedAnswer(field, cell);
        if (answer.isEmpty()) {
            warnings.add(refusedCell(line, field, cell));
            return false;
        }
        JsonNode kept = QuestionValues.write(field.fieldType(), answer.get());
        if (kept == null) return false;
        profileFieldRepository.setValue(memberId, field.id(), kept);
        return true;
    }

    /**
     * The answer a cell gives, where the question takes it.
     *
     * <p>A cell the question does not take is left out rather than kept as text under a question that
     * cannot read it: a shirt size the station does not offer or a day that is not a day would sit
     * on the profile looking answered, and the row's warning is the one place it gets noticed.
     *
     * @param field the question the cell answers
     * @param cell  the cell as it stands in the file
     * @return the answer as plain text, or nothing where the question refuses it
     */
    private static Optional<String> acceptedAnswer(ProfileField field, String cell) {
        String answer = asAnswer(cell.trim(), field.fieldType());
        boolean refused = field.question()
                .flatMap(question -> QuestionCheck.answerIfGiven(question, answer))
                .isPresent();
        return refused ? Optional.empty() : Optional.of(answer);
    }

    /** What a row's warning shows about a cell its question does not take. */
    private static String refusedCell(int line, ProfileField field, String cell) {
        return "Zeile " + line + ": \"" + cell.trim() + "\" passt nicht zum Feld " + field.name()
                + ", nicht übernommen";
    }

    /**
     * Turns a cell into the answer a question of its kind reads.
     *
     * <p>A spreadsheet writes yes and no in words, which are turned into what the question takes. A
     * day was already read when the row was mapped. Everything else already is the answer, and what still does not read
     * as one is refused by the check rather than guessed at here.
     *
     * @param value     the cell, already trimmed
     * @param fieldType the kind of question it answers
     * @return the answer as plain text
     */
    private static String asAnswer(String value, FieldType fieldType) {
        var kind = fieldType.kind().orElse(null);
        if (kind == QuestionKind.BOOLEAN) return asBoolean(value);
        return value;
    }

    private static WrittenDay.Column columnOf(Map<String, WrittenDay.Column> dayColumns, String target) {
        return dayColumns.getOrDefault(
                target, new WrittenDay.Column(WrittenDay.Format.AUTO, true, WrittenDay.TwoDigitYears.PAST));
    }

    /** A day as an ISO date, or the cell unchanged where it names none. */
    private static String asIsoDate(String value, WrittenDay.Column column) {
        return column.read(value).map(LocalDate::toString).orElse(value);
    }

    private static boolean asksForDay(List<ProfileField> fields, String fieldId) {
        return fields.stream()
                .filter(field -> String.valueOf(field.id()).equals(fieldId))
                .anyMatch(field -> field.fieldType().kind().orElse(null) == QuestionKind.DATE);
    }

    /** The words a spreadsheet uses for yes and no, in both languages a station is likely to use. */
    private static String asBoolean(String value) {
        String said = value.toLowerCase();
        if (Set.of("ja", "yes", "true", "wahr", "x", "1").contains(said)) return "true";
        if (Set.of("nein", "no", "false", "falsch", "0").contains(said)) return "false";
        return value;
    }

    /**
     * Puts an imported member into the group their row names, creating the group where the station
     * has none by that name. A group that does not take them, because of its binding or its set, or that
     * takes its members from a rule, is left out with a warning on the row rather than failing the import.
     *
     * @return {@code true} where the member is in the group afterwards
     */
    private boolean assignGroup(
            List<MemberGroup> groups, int stationId, int memberId, String groupName, int line, List<String> warnings) {
        if (groupName.isBlank()) return false;
        var group = findOrCreateGroup(groups, stationId, groupName);
        if (groupMemberships.joinAutomatically(group.id(), memberId)) return true;
        warnings.add("Zeile " + line + ": Die Gruppe " + group.name()
                + " nimmt dieses Mitglied nicht auf, nicht zugeordnet");
        return false;
    }

    private MemberGroup findOrCreateGroup(List<MemberGroup> groups, int stationId, String name) {
        for (var g : groups) {
            if (g.name().equalsIgnoreCase(name)) return g;
        }
        var created = memberGroupRepository.create(stationId, name);
        groups.add(created);
        return created;
    }

    /**
     * Maps a CSV column to a target field with optional value transformation, merging, and splitting.
     *
     * <p>What a column can be pointed at: {@code skip}, {@code firstName}, {@code lastName},
     * {@code email}, {@code group}, {@code field:<fieldId>} for one of the station's questions, and
     * {@code manager:<n>:firstName|lastName|phone|email} for the nth guardian on the row.
     */
    public record ColumnMapping(
            String csvColumn,
            String target,
            int mergeOrder,
            String mergeSeparator,
            Map<String, String> valueMap,
            String splitChar,
            int splitIndex) {}

    /**
     * Result of parsing CSV content into headers and data rows.
     */
    public record ParseResult(List<String> headers, List<List<String>> rows) {}

    /**
     * Preview of a single member to be imported, including mapped profile fields and contacts.
     */
    public record MemberPreview(
            String firstName,
            String lastName,
            String email,
            String group,
            /**
             * The day the member joined the station, or nothing where the file names none or names it
             * in a way no date reads, in which case the member joins on the day of the import.
             */
            @Nullable LocalDate joinDate,
            /**
             * The answers this row carries, by the identifier of the question they answer. By
             * identifier and not by name, because the import writes them and looks the question up by
             * that: keyed by name, every mapped column was quietly dropped on the way in.
             */
            Map<String, String> profileFields,
            List<ContactPreview> contacts,
            /** Where this came from in the file, so a reader can strike out that one row. */
            int row,
            /** Whether the reader has struck it out, in which case the import walks past it. */
            boolean ignored) {
        public MemberPreview(
                String firstName,
                String lastName,
                String email,
                String group,
                @Nullable LocalDate joinDate,
                Map<String, String> profileFields,
                List<ContactPreview> contacts) {
            this(firstName, lastName, email, group, joinDate, profileFields, contacts, -1, false);
        }

        /** The same row, given where it came from and whether it was struck out. */
        public MemberPreview at(int row, boolean ignored) {
            return new MemberPreview(
                    firstName, lastName, email, group, joinDate, profileFields, contacts, row, ignored);
        }
    }

    /**
     * Preview of a guardian/contact extracted from the CSV row.
     */
    public record ContactPreview(String name, String firstName, String lastName, String phone, String email) {}

    /**
     * Result of a member import preview with member entries and any warnings.
     */
    public record PreviewResult(List<MemberPreview> members, List<String> warnings) {}

    /**
     * Result of a member import operation with counts and warnings.
     */
    public record ImportResult(
            int membersCreated,
            int managersCreated,
            int managersLinked,
            int groupsAssigned,
            int profileFieldsSet,
            List<String> warnings) {}

    /**
     * Result of a team member import operation with counts and warnings.
     */
    public record TeamImportResult(
            int membersCreated, int groupsAssigned, int profileFieldsSet, List<String> warnings) {}
}
