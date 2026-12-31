/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.RateLimits;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.api.refusal.SystemRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.StationAudienceChanged;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.account.service.AccountInviteService;
import dev.chojo.ember.feature.account.service.SetupMail;
import dev.chojo.ember.feature.accountlink.entity.AccountLinkRequest;
import dev.chojo.ember.feature.accountlink.repository.AccountLinkRepository;
import dev.chojo.ember.feature.members.entity.FieldValueEntry;
import dev.chojo.ember.feature.members.entity.InviteCandidate;
import dev.chojo.ember.feature.members.entity.MemberGroup;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.members.entity.Permission;
import dev.chojo.ember.feature.members.entity.ProfileAuthor;
import dev.chojo.ember.feature.members.entity.ProfileField;
import dev.chojo.ember.feature.members.entity.ProfileWriter;
import dev.chojo.ember.feature.members.entity.RichMember;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.MemberGroupRepository;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.question.QuestionCheck;
import dev.chojo.ember.feature.question.QuestionKind;
import dev.chojo.ember.feature.question.QuestionValues;
import dev.chojo.ember.util.CsvParser;
import dev.chojo.ember.util.Json;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Service for importing members from CSV data with configurable column mappings.
 * Supports creating accounts with invitation emails and assigning groups.
 */
@Singleton
public class MemberImportService {
    private static final Logger log = LoggerFactory.getLogger(MemberImportService.class);

    /** The target of the columns an import of values puts the name to match together from. */
    public static final String MATCH_NAME = "matchName";

    private final AccountRepository accountRepository;
    private final StationMemberRepository stationMemberRepository;
    private final MemberGroupRepository memberGroupRepository;
    private final GroupMembershipService groupMemberships;
    private final ProfileFieldRepository profileFieldRepository;
    private final StationMemberInviteService inviteService;
    private final AccountLinkRepository linkRepository;
    private final ProfileFieldService profileFieldService;
    private final InviteCandidateService inviteCandidates;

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
            ProfileFieldService profileFieldService,
            InviteCandidateService inviteCandidates,
            DomainEventBus eventBus) {
        this.eventBus = eventBus;
        this.accountRepository = accountRepository;
        this.stationMemberRepository = stationMemberRepository;
        this.memberGroupRepository = memberGroupRepository;
        this.groupMemberships = groupMemberships;
        this.profileFieldRepository = profileFieldRepository;
        this.inviteService = inviteService;
        this.linkRepository = linkRepository;
        this.profileFieldService = profileFieldService;
        this.inviteCandidates = inviteCandidates;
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
     * Generates a preview of what the import would do without persisting anything: every row read through the
     * mappings, and where it stands against the people the station already has.
     *
     * @param stationId the target station
     * @param csv       the CSV content
     * @param separator  the column separator
     * @param dateFormat how the days in the file are written
     * @param mappings   the column-to-field mappings
     * @param ignored    the rows the reader has struck out, by their place in the file
     * @param knownBy    the member manager whose reach decides which people outside the station a row nobody here
     *                   fits is looked up among, or null to look up nobody outside
     * @return the preview with member entries and warnings
     * @see MemberImportRows
     */
    public PreviewResult preview(
            int stationId,
            String csv,
            String separator,
            WrittenDay.Format dateFormat,
            List<ColumnMapping> mappings,
            List<Integer> ignored,
            @Nullable StationSession knownBy) {
        return previewWith(stationId, csv, separator, dateFormat, mappings, ignored, knownBy, null);
    }

    private PreviewResult previewWith(
            int stationId,
            String csv,
            String separator,
            WrittenDay.Format dateFormat,
            List<ColumnMapping> mappings,
            List<Integer> ignored,
            @Nullable StationSession knownBy,
            @Nullable UpdateScope scope) {
        var struckOut = struckOut(ignored);
        var warnings = new ArrayList<String>();
        var read = read(stationId, csv, separator, dateFormat, mappings, struckOut, knownBy, false, scope, warnings);
        for (var mapped : read.rows()) warnAboutRefusedCells(mapped, read.fields(), mapped.row() + 2, warnings);

        var members = new ArrayList<MemberPreview>();
        for (int i = 0; i < read.rows().size(); i++) {
            members.add(read.rows().get(i).matched(read.matches().get(i)));
        }
        return new PreviewResult(members, warnings);
    }

    /**
     * The rows of a file read through the mappings and matched against the station.
     *
     * @param fields  the station's questions that take an answer
     * @param rows    every row that names somebody, each knowing its place in the file and whether it is struck out
     * @param matches where each row stands, in the same order
     * @param people  the station's members as the rows were matched against them
     */
    private record ReadRows(
            List<ProfileField> fields,
            List<MemberPreview> rows,
            List<MemberImportRows.RowMatch> matches,
            MemberImportRows people) {}

    /**
     * Matches the rows, and where the manager's reach is given, looks the rows nobody here fits up among the people
     * outside the station the manager may invite by name, by their whole name, and matches them again with those.
     */
    private List<MemberImportRows.RowMatch> match(
            MemberImportRows people,
            List<MemberPreview> rows,
            Set<Integer> struckOut,
            Set<String> fieldIds,
            @Nullable StationSession knownBy,
            boolean invites,
            List<String> warnings) {
        var matches = people.match(rows, struckOut, fieldIds, Map.of());
        if (knownBy == null) return matches;
        var newRows = new ArrayList<Integer>();
        for (int i = 0; i < rows.size(); i++) {
            if (matches.get(i).state() == MemberImportRows.RowState.NEW
                    && !struckOut.contains(rows.get(i).row())) {
                newRows.add(i);
            }
        }
        if (newRows.isEmpty()) return matches;
        var names = newRows.stream()
                .map(i -> rows.get(i).firstName() + " " + rows.get(i).lastName())
                .toList();
        var lookup = inviteCandidates.byWholeName(knownBy, names);
        if (lookup.retryAfter().isPresent()) {
            if (invites) RateLimits.enforce(MemberRefusal.INVITE_SEARCHING_TOO_OFTEN, lookup.retryAfter());
            warnings.add("Bekannte Personen aus anderen Organisationen ließen sich gerade nicht suchen, "
                    + "lade die Vorschau gleich noch einmal");
            return matches;
        }
        if (lookup.incomplete()) {
            warnings.add("Die Liste trifft auf mehr bekannte Personen aus anderen Organisationen, als sich auf einmal "
                    + "abgleichen lassen. Prüfe neu angelegte Zeilen, oder teile die Liste auf");
        }
        var known = new HashMap<Integer, List<MemberImportRows.KnownPerson>>();
        lookup.found()
                .forEach((at, candidates) -> known.put(
                        newRows.get(at),
                        candidates.stream()
                                .map(candidate -> new MemberImportRows.KnownPerson(
                                        candidate.accountUid(),
                                        NameParts.of(candidate.firstName(), candidate.lastName())
                                                .official(),
                                        candidate.because(),
                                        candidate.through(),
                                        inviteCandidates.mayInviteNow(knownBy, candidate)))
                                .toList()));
        return people.match(rows, struckOut, fieldIds, known);
    }

    private ReadRows read(
            int stationId,
            String csv,
            String separator,
            WrittenDay.Format dateFormat,
            List<ColumnMapping> mappings,
            Set<Integer> struckOut,
            @Nullable StationSession knownBy,
            boolean invites,
            @Nullable UpdateScope scope,
            List<String> warnings) {
        var parsed = parseCsv(csv, separator);
        var fields = valueFields(stationId);
        var dayColumns = dayColumns(parsed, mappings, fields, dateFormat);
        var rows = new ArrayList<MemberPreview>();
        for (int i = 0; i < parsed.rows().size(); i++) {
            var row = mapRow(parsed.headers(), parsed.rows().get(i));
            var mapped = applyMappings(row, mappings, fields, dayColumns);
            if (mapped.firstName().isEmpty() && mapped.lastName().isEmpty()) {
                warnings.add("Zeile " + (i + 2) + ": Kein Name, übersprungen");
                continue;
            }
            rows.add(mapped.at(i, struckOut.contains(i)));
        }
        var people = scope == null ? people(stationId) : peopleIn(stationId, scope);
        var matches = match(people, rows, struckOut, filledFieldIds(mappings), knownBy, invites, warnings);
        return new ReadRows(fields, rows, matches, people);
    }

    /** The station's members, former ones and those waiting for their account link included, to match rows on. */
    private MemberImportRows people(int stationId) {
        var members = stationMemberRepository.findRichMembers(stationId, true);
        var waiting = new HashMap<Integer, Integer>();
        var withoutAccount = members.stream()
                .filter(member -> member.accountId() == null)
                .map(RichMember::id)
                .collect(Collectors.toSet());
        for (var request : linkRepository.findLatestByStation(stationId).values()) {
            if (withoutAccount.contains(request.memberId())) waiting.put(request.memberId(), request.accountId());
        }
        var addresses = accountRepository.findByIds(waiting.values()).stream()
                .collect(Collectors.toMap(Account::id, Account::email));
        var pending = new HashMap<Integer, String>();
        waiting.forEach((memberId, accountId) -> {
            String address = addresses.get(accountId);
            if (address != null) pending.put(memberId, address);
        });
        return new MemberImportRows(members, pending, address -> accountRepository
                .findByEmail(address)
                .isPresent());
    }

    /**
     * The members an import of values may write into: every member for whoever edits members, otherwise those the
     * importer's written fields are asked of. Nobody is matched by an address, since an import of values creates
     * nobody and asks nobody.
     *
     * <p>Each carries no more than the importer reads on the member list: without the register no address, join
     * date or former member, and only the answers the import may write. A row is matched among these members
     * alone, so a namesake the importer cannot write into does not make it ambiguous.
     */
    private MemberImportRows peopleIn(int stationId, UpdateScope scope) {
        var members = stationMemberRepository.findRichMembers(stationId, true).stream()
                .filter(member ->
                        scope.editsMembers() || !scope.writesOf(member.id()).isEmpty())
                .filter(member -> scope.readsRegister() || !member.former())
                .map(member -> scope.readsRegister() ? member : member.listedOnly())
                .map(member -> member.withReadableValues(scope.writesOf(member.id())))
                .toList();
        return MemberImportRows.updatingOnly(members);
    }

    /** The questions a mapping fills, by id. */
    private static Set<String> filledFieldIds(List<ColumnMapping> mappings) {
        return byTarget(mappings).keySet().stream()
                .filter(target -> target.startsWith("field:"))
                .map(target -> target.substring(6))
                .collect(Collectors.toCollection(LinkedHashSet::new));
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
     * What one import is asked to do beyond reading the file.
     *
     * @param choices   what was chosen per row in the preview; a row without one takes its default
     * @param overwrite whether an update replaces answers a member already has, or only fills empty ones
     * @param setupMail whether the setup mails leave with the accounts or wait to be sent by hand
     * @param author    who the changes to existing members are recorded against
     * @param writer    who writes those changes, which decides the locks they pass
     * @param knownBy   the member manager who may invite people outside the station by name for rows nobody here
     *                  fits, and who invites them; null to look up nobody outside
     */
    public record ImportOptions(
            List<MemberImportRows.RowChoice> choices,
            boolean overwrite,
            SetupMail setupMail,
            ProfileAuthor author,
            ProfileWriter writer,
            @Nullable StationSession knownBy) {

        /** Options that look up nobody outside the station. */
        public ImportOptions(
                List<MemberImportRows.RowChoice> choices,
                boolean overwrite,
                SetupMail setupMail,
                ProfileAuthor author,
                ProfileWriter writer) {
            this(choices, overwrite, setupMail, author, writer, null);
        }
    }

    /**
     * Imports members from CSV data: creates the rows chosen to be created, with accounts, roles, groups,
     * answers and guardian contacts, and writes the values of the rows chosen to update a member into that
     * member.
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
     * @param options    the choices per row and how updates are written
     * @return the import result with counts and warnings
     * @throws dev.chojo.ember.api.refusal.RefusalResponse the refusals of {@link MemberImportRows#decide} before
     *     anything is written
     */
    public ImportResult importMembers(
            int stationId,
            String csv,
            String separator,
            WrittenDay.Format dateFormat,
            List<ColumnMapping> mappings,
            List<Integer> ignored,
            ImportOptions options) {
        var tally =
                run(stationId, csv, separator, dateFormat, mappings, ignored, options, StationUserType.MEMBER, null);
        log.info(
                "Member import completed: station={}, membersCreated={}, membersUpdated={}, membersInvited={}, "
                        + "rowsSkipped={}, "
                        + "managersCreated={}, managersLinked={}, groupsAssigned={}, profileFieldsSet={}, warnings={}",
                stationId,
                tally.created,
                tally.updated,
                tally.invited,
                tally.skipped,
                tally.managersCreated,
                tally.managersLinked,
                tally.groupsAssigned,
                tally.profileFieldsSet,
                tally.warnings.size());
        return new ImportResult(
                tally.created,
                tally.updated,
                tally.invited,
                tally.skipped,
                tally.managersCreated,
                tally.managersLinked,
                tally.groupsAssigned,
                tally.profileFieldsSet,
                tally.warnings);
    }

    /**
     * Imports team members (adults) from CSV data with TEAM role instead of MEMBER role, and writes the values of
     * the rows chosen to update a member into that member.
     *
     * @param stationId the target station
     * @param csv       the CSV content
     * @param separator  the column separator
     * @param dateFormat how the days in the file are written
     * @param mappings   the column-to-field mappings
     * @param ignored    the rows the reader struck out in the preview, by their place in the file
     * @param options    the choices per row and how updates are written
     * @return the team import result with counts and warnings
     * @throws dev.chojo.ember.api.refusal.RefusalResponse the refusals of {@link MemberImportRows#decide} before
     *     anything is written
     */
    public TeamImportResult importTeamMembers(
            int stationId,
            String csv,
            String separator,
            WrittenDay.Format dateFormat,
            List<ColumnMapping> mappings,
            List<Integer> ignored,
            ImportOptions options) {
        var tally = run(stationId, csv, separator, dateFormat, mappings, ignored, options, StationUserType.TEAM, null);
        log.info(
                "Team member import completed: station={}, membersCreated={}, membersUpdated={}, membersInvited={}, "
                        + "rowsSkipped={}, "
                        + "groupsAssigned={}, profileFieldsSet={}, warnings={}",
                stationId,
                tally.created,
                tally.updated,
                tally.invited,
                tally.skipped,
                tally.groupsAssigned,
                tally.profileFieldsSet,
                tally.warnings.size());
        return new TeamImportResult(
                tally.created,
                tally.updated,
                tally.invited,
                tally.skipped,
                tally.groupsAssigned,
                tally.profileFieldsSet,
                tally.warnings);
    }

    /**
     * What an import of values into existing members may write, as the importer's rights decide it.
     *
     * @param editsMembers  whether the importer edits members, which opens the join date and the group to the import
     * @param readsRegister whether the importer reads the register, and so the addresses, join dates and former
     *                      members the preview shows
     * @param fieldIds      the station's fields the importer writes of other members
     * @param asked         the fields among those each member is asked, by member id; null where the importer writes
     *                      every field of every member
     */
    public record UpdateScope(
            boolean editsMembers,
            boolean readsRegister,
            Set<Integer> fieldIds,
            @Nullable Map<Integer, Set<Integer>> asked) {

        /**
         * The fields the import writes of one member: those the importer writes that the member is asked.
         *
         * @param memberId the member
         * @return the field ids, empty where the import may write nothing of them
         */
        public Set<Integer> writesOf(int memberId) {
            if (asked == null) return fieldIds;
            return asked.getOrDefault(memberId, Set.of()).stream()
                    .filter(fieldIds::contains)
                    .collect(Collectors.toUnmodifiableSet());
        }

        /** Whether the import has anything to write at all: a field, or the join date and group of an editor. */
        private boolean writesAnything() {
            return editsMembers || !fieldIds.isEmpty();
        }
    }

    /**
     * Previews an import of values into members already at the station: every row matched among the members the
     * importer may write into, a row nobody fits skipped, and nobody outside the station looked up.
     *
     * @param stationId  the target station
     * @param csv        the CSV content
     * @param separator  the column separator
     * @param dateFormat how the days in the file are written
     * @param mappings   the column-to-field mappings, where {@code matchName} names the columns the name to match
     *                   is put together from
     * @param ignored    the rows the reader has struck out, by their place in the file
     * @param scope      what the importer may write
     * @return the preview with member entries and warnings
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link MemberRefusal#IMPORT_NOTHING_WRITABLE} for an
     *     importer who writes no field, {@link MemberRefusal#IMPORT_TARGET_NOT_WRITABLE} for a column mapped to
     *     something they do not write
     */
    public PreviewResult previewUpdate(
            int stationId,
            String csv,
            String separator,
            WrittenDay.Format dateFormat,
            List<ColumnMapping> mappings,
            List<Integer> ignored,
            UpdateScope scope) {
        var values = valueMappings(mappings, scope);
        return previewWith(stationId, csv, separator, dateFormat, values, ignored, null, scope);
    }

    /**
     * Writes the values of a list into members already at the station, as decided per row in the preview. Nobody is
     * created, invited or linked to a contact: the import writes the fields the importer writes that each member is
     * asked, and for whoever edits members the join date and the group as well.
     *
     * @param stationId  the target station
     * @param csv        the CSV content
     * @param separator  the column separator
     * @param dateFormat how the days in the file are written
     * @param mappings   the column-to-field mappings, as for {@link #previewUpdate}
     * @param ignored    the rows the reader struck out in the preview, by their place in the file
     * @param options    the choices per row and how updates are written; nobody outside the station is looked up
     * @param scope      what the importer may write
     * @return what the import wrote
     * @throws dev.chojo.ember.api.refusal.RefusalResponse the refusals of {@link #previewUpdate} and of
     *     {@link MemberImportRows#decide}, before anything is written
     */
    public UpdateImportResult importUpdate(
            int stationId,
            String csv,
            String separator,
            WrittenDay.Format dateFormat,
            List<ColumnMapping> mappings,
            List<Integer> ignored,
            ImportOptions options,
            UpdateScope scope) {
        var values = valueMappings(mappings, scope);
        var tally = run(stationId, csv, separator, dateFormat, values, ignored, options, StationUserType.MEMBER, scope);
        log.info(
                "Value import completed: station={}, membersUpdated={}, rowsSkipped={}, groupsAssigned={}, "
                        + "profileFieldsSet={}, warnings={}",
                stationId,
                tally.updated,
                tally.skipped,
                tally.groupsAssigned,
                tally.profileFieldsSet,
                tally.warnings.size());
        return new UpdateImportResult(
                tally.updated, tally.skipped, tally.groupsAssigned, tally.profileFieldsSet, tally.warnings);
    }

    /**
     * The mappings of an import of values, checked against what the importer writes: the name to match, put
     * together from the {@code matchName} columns or from first and last name, the fields they write, and the join
     * date and group for whoever edits members. Nothing else, so no address, contact or field they only read.
     */
    private static List<ColumnMapping> valueMappings(List<ColumnMapping> mappings, UpdateScope scope) {
        if (!scope.writesAnything()) throw MemberRefusal.IMPORT_NOTHING_WRITABLE.raise();
        var checked = new ArrayList<ColumnMapping>();
        for (ColumnMapping mapping : mappings) {
            String target = mapping.target();
            if (!writable(target, scope)) {
                throw MemberRefusal.IMPORT_TARGET_NOT_WRITABLE.raise(RefusalDetail.text(mapping.csvColumn()));
            }
            checked.add(
                    MATCH_NAME.equals(target)
                            ? new ColumnMapping(
                                    mapping.csvColumn(),
                                    "firstName",
                                    mapping.mergeOrder(),
                                    mapping.mergeSeparator(),
                                    mapping.valueMap(),
                                    mapping.splitChar(),
                                    mapping.splitIndex())
                            : mapping);
        }
        return checked;
    }

    private static boolean writable(String target, UpdateScope scope) {
        return switch (target) {
            case "skip", MATCH_NAME, "firstName", "lastName" -> true;
            case "joinDate", "group" -> scope.editsMembers();
            default -> {
                if (!target.startsWith("field:")) yield false;
                try {
                    yield scope.fieldIds().contains(Integer.parseInt(target.substring(6)));
                } catch (NumberFormatException e) {
                    yield false;
                }
            }
        };
    }

    /** What an import did, counted as it goes. */
    private static final class Tally {
        private final List<String> warnings = new ArrayList<>();
        private int created;
        private int updated;
        private int invited;
        private int skipped;
        private int managersCreated;
        private int managersLinked;
        private int groupsAssigned;
        private int profileFieldsSet;
    }

    /**
     * The one import of both kinds: every row decided first, so a refused choice leaves nothing written, then each
     * created, updated or skipped as decided. A member of the team is created with the right to log in and has no
     * contacts; any other member is created as a member, and the contacts of their row are linked as guardians.
     */
    private Tally run(
            int stationId,
            String csv,
            String separator,
            WrittenDay.Format dateFormat,
            List<ColumnMapping> mappings,
            List<Integer> ignored,
            ImportOptions options,
            StationUserType userType,
            @Nullable UpdateScope scope) {
        var struckOut = struckOut(ignored);
        var tally = new Tally();
        boolean invites =
                options.choices().stream().anyMatch(choice -> choice.action() == MemberImportRows.RowAction.ASK_KNOWN);
        var read = read(
                stationId,
                csv,
                separator,
                dateFormat,
                mappings,
                struckOut,
                options.knownBy(),
                invites,
                scope,
                new ArrayList<>());
        var decisions = read.people().decide(read.rows(), read.matches(), struckOut, options.choices());
        var invitable = invitable(read.rows(), decisions, options.knownBy());
        var setup = new Setup(
                stationId,
                read.fields(),
                new ArrayList<>(memberGroupRepository.findByStation(stationId)),
                askedAccounts(stationId),
                new HashMap<>(),
                options,
                scope);

        for (int i = 0; i < read.rows().size(); i++) {
            var mapped = read.rows().get(i);
            var decision = decisions.get(i);
            int line = mapped.row() + 2;
            switch (decision.action()) {
                case SKIP -> tally.skipped++;
                case CREATE -> create(setup, mapped, userType, line, tally);
                case UPDATE -> update(setup, Objects.requireNonNull(decision.member()), mapped, userType, line, tally);
                case ASK_KNOWN -> {
                    var candidate = Objects.requireNonNull(invitable.get(decision.account()));
                    askKnown(
                            setup, Objects.requireNonNull(options.knownBy()), candidate, mapped, userType, line, tally);
                }
            }
        }
        eventBus.publish(StationAudienceChanged.at(stationId));
        return tally;
    }

    /**
     * What every row of one import shares.
     *
     * @param stationId the station imported into
     * @param fields    its questions that take an answer
     * @param groups    its groups, growing as rows name new ones
     * @param asked     the accounts members of the station have asked to link, growing as rows ask more
     * @param managers  the contacts already found or created, by name and address
     * @param options   the choices per row and how updates are written
     * @param scope     what an import of values may write, or null for the member and team import
     */
    private record Setup(
            int stationId,
            List<ProfileField> fields,
            List<MemberGroup> groups,
            Set<Integer> asked,
            Map<String, StationMember> managers,
            ImportOptions options,
            @Nullable UpdateScope scope) {}

    /**
     * The known people the rows invite, each checked again the way an invitation by name is before anything of the
     * import is written: the manager may still find them, they are not here or asked meanwhile, did not decline
     * lately and were not invited by name within the last day. Only once every one of them passes is each counted
     * as an invitation, so a refusal leaves nobody waiting a day for an invitation that never left.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse the refusals of {@link InviteCandidateService#invitable},
     *     with the row's line in the file
     */
    private Map<UUID, InviteCandidate> invitable(
            List<MemberPreview> rows, List<MemberImportRows.Decision> decisions, @Nullable StationSession knownBy) {
        var invitable = new LinkedHashMap<UUID, InviteCandidate>();
        for (int i = 0; i < decisions.size(); i++) {
            UUID account = decisions.get(i).account();
            if (account == null) continue;
            var line = MemberImportRows.line(rows.get(i).row());
            if (knownBy == null) throw MemberRefusal.IMPORT_ROW_CHOICE_NOT_TAKEN.raise(line);
            try {
                invitable.put(account, inviteCandidates.checkedInvitable(knownBy, account));
            } catch (RateLimits.TooManyRequestsException limited) {
                throw limited;
            } catch (RefusalResponse refused) {
                throw refused.refusal().raise(line);
            }
        }
        for (var candidate : invitable.values())
            inviteCandidates.countInvitation(Objects.requireNonNull(knownBy), candidate);
        return invitable;
    }

    /**
     * Invites a known person for a row, the way an invitation by name does, and writes the row's values onto the
     * member that waits for them to link their account. The row's name and address are not used: the member carries
     * the account's name, and the account its own address. Declining removes the member and the values with it.
     */
    private void askKnown(
            Setup setup,
            StationSession knownBy,
            InviteCandidate candidate,
            MemberPreview mapped,
            StationUserType userType,
            int line,
            Tally tally) {
        boolean here = setup.asked().contains(candidate.accountId())
                || stationMemberRepository
                        .findByStationAndAccount(setup.stationId(), candidate.accountId())
                        .isPresent();
        if (here) {
            tally.warnings.add("Zeile " + line + ": "
                    + NameParts.of(candidate.firstName(), candidate.lastName()).official()
                    + " ist durch eine andere Zeile bereits in der Organisation, übersprungen");
            tally.skipped++;
            return;
        }
        var provisioned = inviteService.inviteFound(
                setup.stationId(),
                candidate,
                knownBy.member().id(),
                setup.options().setupMail());
        var member = stationMemberRepository.findById(provisioned.memberId()).orElseThrow();
        setup.asked().add(candidate.accountId());
        tally.invited++;
        fill(setup, member, mapped, userType, line, tally);
    }

    private void create(Setup setup, MemberPreview mapped, StationUserType userType, int line, Tally tally) {
        int stationId = setup.stationId();
        String email = mapped.email().trim();
        if (!email.isBlank() && addressIsHere(stationId, email, setup.asked())) {
            tally.warnings.add("Zeile " + line + ": " + email + " ist bereits in der Organisation, übersprungen");
            tally.skipped++;
            return;
        }

        StationMember member;
        try {
            member = inviteService.newMember(
                    stationId,
                    email,
                    mapped.firstName(),
                    mapped.lastName(),
                    setup.options().setupMail(),
                    null);
            rememberAsked(member, email, setup.asked());
        } catch (AccountInviteService.EmailInUseException e) {
            tally.warnings.add("Zeile " + line + ": " + email + " gehört bereits jemand anderem, übersprungen");
            tally.skipped++;
            return;
        }
        tally.created++;
        fill(setup, member, mapped, userType, line, tally);
    }

    /**
     * Sets up a member a row made: their type and the right it carries, the group, the answers and the join date of
     * the row, and in the member import the row's contacts as guardians.
     */
    private void fill(
            Setup setup, StationMember member, MemberPreview mapped, StationUserType userType, int line, Tally tally) {
        int stationId = setup.stationId();
        stationMemberRepository.setUserType(member.id(), userType);
        var role = userType == StationUserType.TEAM ? StationPermission.LOGIN : StationPermission.USER;
        stationMemberRepository.grantPermission(member.id(), permission(role).id());

        if (assignGroup(setup.groups(), stationId, member.id(), mapped.group(), line, tally.warnings)) {
            tally.groupsAssigned++;
        }
        tally.profileFieldsSet += storeAnswers(member.id(), mapped, setup.fields(), line, tally.warnings);
        LocalDate joinDate = mapped.joinDate();
        if (joinDate != null) stationMemberRepository.setJoinDate(member.id(), joinDate);
        if (userType == StationUserType.MEMBER) linkContacts(setup, member, mapped, line, tally);
    }

    /**
     * Writes the values of a row into a member already at the station.
     *
     * <p>The name and the address are left alone: the name is how the row found the member, and the address
     * belongs to the member's account, which only they change. Answers and the join date are written where the
     * member has none, or over the one they have when the import overwrites. A group is added, never taken away,
     * and in the member import contacts are linked the way a new member's are. A former member gets their answers
     * and nothing else: no group, no join date and no guardians for somebody who has left.
     *
     * <p>Answers go through the profile like any other change by the writer, so the change history records them
     * and the locks the writer has to pass apply. Where the profile refuses them, the row's answers are left out
     * with a warning and the rest of the row is still written.
     */
    private void update(
            Setup setup, RichMember member, MemberPreview mapped, StationUserType userType, int line, Tally tally) {
        var options = setup.options();
        var scope = setup.scope();
        var writes = scope == null ? null : scope.writesOf(member.id());
        var entries = new ArrayList<FieldValueEntry>();
        for (var cell : answeredCells(mapped, setup.fields()).entrySet()) {
            ProfileField field = cell.getKey();
            if (writes != null && !writes.contains(field.id())) continue;
            var answer = acceptedAnswer(field, cell.getValue());
            if (answer.isEmpty()) {
                tally.warnings.add(refusedCell(line, field, cell.getValue()));
                continue;
            }
            String current = currentAnswer(member, field);
            if (!options.overwrite() && !current.isEmpty()) continue;
            JsonNode kept = QuestionValues.write(field.fieldType(), answer.get());
            if (kept == null || QuestionValues.read(kept).equals(current)) continue;
            entries.add(new FieldValueEntry(field.id(), kept.toString()));
        }
        boolean changed = false;
        if (!entries.isEmpty()) {
            try {
                var now = profileFieldService.setValues(member.id(), entries, options.author(), options.writer());
                int landed = written(entries, now);
                tally.profileFieldsSet += landed;
                changed = landed > 0;
            } catch (RefusalResponse refused) {
                log.info("Import left out the answers of member {}: {}", member.id(), refused.getMessage());
                tally.warnings.add("Zeile " + line + ": Die Werte für " + member.name()
                        + " ließen sich nicht übernehmen (" + refused.refusal().code() + ")");
            }
        }

        if (!member.former() && (scope == null || scope.editsMembers())) {
            changed |= updateMembership(setup, member, mapped, line, tally);
        }
        if (scope == null || changed) tally.updated++;
        else tally.skipped++;
        if (member.former() || scope != null) return;
        if (userType == StationUserType.MEMBER) {
            stationMemberRepository
                    .findById(member.id())
                    .ifPresent(row -> linkContacts(setup, row, mapped, line, tally));
        }
    }

    /**
     * Writes the join date and the group a row gives an existing member, the date only where the member has none or
     * the import overwrites.
     *
     * @return whether either changed
     */
    private boolean updateMembership(Setup setup, RichMember member, MemberPreview mapped, int line, Tally tally) {
        boolean changed = false;
        LocalDate joinDate = mapped.joinDate();
        if (joinDate != null
                && !joinDate.equals(member.joinDate())
                && (setup.options().overwrite() || member.joinDate() == null)) {
            stationMemberRepository.setJoinDate(member.id(), joinDate);
            changed = true;
        }
        boolean inGroup =
                member.groups().stream().anyMatch(group -> group.name().equalsIgnoreCase(mapped.group()));
        if (!inGroup
                && assignGroup(setup.groups(), setup.stationId(), member.id(), mapped.group(), line, tally.warnings)) {
            tally.groupsAssigned++;
            changed = true;
        }
        return changed;
    }

    /**
     * How many of the answers sent now stand as sent. The profile leaves out an answer the writer may not give, so
     * only those that landed count.
     */
    private static int written(List<FieldValueEntry> entries, List<ProfileFieldService.MergedValue> now) {
        int written = 0;
        for (var entry : entries) {
            String sent = QuestionValues.read(entry.value());
            boolean landed = now.stream()
                    .anyMatch(value -> value.origin() == entry.origin()
                            && value.fieldId() == entry.fieldId()
                            && QuestionValues.read(value.value()).equals(sent));
            if (landed) written++;
        }
        return written;
    }

    /** A member's answer to one question as plain text, empty where they gave none. */
    private static String currentAnswer(RichMember member, ProfileField field) {
        Object stored = member.profileValues().get(String.valueOf(field.id()));
        return stored == null ? "" : QuestionValues.read(Json.MAPPER.valueToTree(stored));
    }

    private Permission permission(StationPermission permission) {
        return stationMemberRepository.findPermissionByName(permission).orElseThrow();
    }

    /**
     * Links the contacts a row names to a member as guardians: one already at the station by their address or, without
     * one, by their name, otherwise a new guardian, never the same contact twice in one import.
     */
    private void linkContacts(Setup setup, StationMember member, MemberPreview mapped, int line, Tally tally) {
        int stationId = setup.stationId();
        if (mapped.contacts().isEmpty()) return;
        var linked = stationMemberRepository.findManagers(member.id()).stream()
                .map(StationMember::id)
                .collect(Collectors.toSet());
        for (var contact : mapped.contacts()) {
            if (contact.name().isBlank()) continue;
            String mgrKey = contact.name().toLowerCase() + "|" + contact.email().toLowerCase();
            var manager = setup.managers().get(mgrKey);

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
                        manager = inviteService.newMember(
                                stationId,
                                mgrEmail,
                                mgrFirst,
                                mgrLast,
                                setup.options().setupMail(),
                                null);
                    } catch (AccountInviteService.EmailInUseException e) {
                        tally.warnings.add("Zeile " + line + ": " + mgrEmail
                                + " gehört bereits jemand anderem, Kontaktperson übersprungen");
                        continue;
                    }
                    stationMemberRepository.setUserType(manager.id(), StationUserType.GUARDIAN);
                    stationMemberRepository.grantPermission(
                            manager.id(), permission(StationPermission.LOGIN).id());
                    stationMemberRepository.grantPermission(
                            manager.id(),
                            permission(StationPermission.MEMBER_GUARDIAN).id());
                    tally.managersCreated++;

                    if (!contact.phone().isBlank()) {
                        int mgrId = manager.id();
                        setup.fields().stream()
                                .filter(f -> f.name().equals("Mobilnummer"))
                                .findFirst()
                                .ifPresent(f -> storeAnswer(mgrId, f, contact.phone(), line, tally.warnings));
                    }
                }
                setup.managers().put(mgrKey, manager);
            }

            if (!linked.add(manager.id())) continue;
            stationMemberRepository.addManager(manager.id(), member.id());
            Integer managedAccount = member.accountId();
            if (managedAccount != null) eventBus.publish(StationAudienceChanged.ofAccount(managedAccount));
            tally.managersLinked++;
        }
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
     * Whether an address belongs to somebody the station already has: an account that is a member here, or one a
     * member here has asked to link. Asked again for every row created, since a row before it may have taken the
     * address.
     */
    private boolean addressIsHere(int stationId, String email, Set<Integer> asked) {
        var account = accountRepository.findByEmail(email);
        if (account.isEmpty()) return false;
        int accountId = account.get().id();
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
            boolean ignored,
            /** Where the row stands against the people already at the station, and what may be done with it. */
            MemberImportRows.@Nullable RowMatch match) {
        public MemberPreview(
                String firstName,
                String lastName,
                String email,
                String group,
                @Nullable LocalDate joinDate,
                Map<String, String> profileFields,
                List<ContactPreview> contacts) {
            this(firstName, lastName, email, group, joinDate, profileFields, contacts, -1, false, null);
        }

        /** The same row, given where it came from and whether it was struck out. */
        public MemberPreview at(int row, boolean ignored) {
            return new MemberPreview(
                    firstName, lastName, email, group, joinDate, profileFields, contacts, row, ignored, match);
        }

        /** The same row, given where it stands against the people of the station. */
        public MemberPreview matched(MemberImportRows.RowMatch match) {
            return new MemberPreview(
                    firstName, lastName, email, group, joinDate, profileFields, contacts, row, ignored, match);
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
            int membersUpdated,
            int membersInvited,
            int rowsSkipped,
            int managersCreated,
            int managersLinked,
            int groupsAssigned,
            int profileFieldsSet,
            List<String> warnings) {}

    /**
     * Result of an import of values into existing members.
     *
     * @param membersUpdated   the members written into
     * @param rowsSkipped      the rows left alone
     * @param groupsAssigned   the groups members were added to
     * @param profileFieldsSet the answers written
     * @param warnings         what the import points out about single rows
     */
    public record UpdateImportResult(
            int membersUpdated, int rowsSkipped, int groupsAssigned, int profileFieldsSet, List<String> warnings) {}

    /**
     * Result of a team member import operation with counts and warnings.
     */
    public record TeamImportResult(
            int membersCreated,
            int membersUpdated,
            int membersInvited,
            int rowsSkipped,
            int groupsAssigned,
            int profileFieldsSet,
            List<String> warnings) {}
}
