/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEvent;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.ClusterItemIssued;
import dev.chojo.ember.event.events.MovementAdvanced;
import dev.chojo.ember.event.events.MovementCancelled;
import dev.chojo.ember.event.events.MovementDeclined;
import dev.chojo.ember.event.events.MovementStarted;
import dev.chojo.ember.feature.cluster.entity.Cluster;
import dev.chojo.ember.feature.cluster.repository.ClusterRepository;
import dev.chojo.ember.feature.inventory.entity.AckKind;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.ItemCustody;
import dev.chojo.ember.feature.inventory.entity.ItemMovement;
import dev.chojo.ember.feature.inventory.entity.ItemMovementLog;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.entity.MovementFlow;
import dev.chojo.ember.feature.inventory.entity.MovementFlowStep;
import dev.chojo.ember.feature.inventory.entity.MovementPurpose;
import dev.chojo.ember.feature.inventory.entity.MovementStanding;
import dev.chojo.ember.feature.inventory.entity.MovementState;
import dev.chojo.ember.feature.inventory.entity.OldPieceWhereabouts;
import dev.chojo.ember.feature.inventory.entity.StepActor;
import dev.chojo.ember.feature.inventory.entity.StepSubject;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.repository.ItemMovementItemRepository;
import dev.chojo.ember.feature.inventory.repository.ItemMovementRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;

/**
 * Movements between parties: starting one, acknowledging its steps, and the three ways out of one
 * that is going nowhere.
 *
 * <p>Acknowledging a step is the whole machine. The step names the party whose turn it is, the item
 * it is about and the custody that item lands in, and this service checks the turn, applies the
 * custody through {@link ItemCustodyService} and moves on. Nothing here knows what "collect", "send"
 * or "hand over" mean, because those are labels rather than behaviour.
 */
@Singleton
public class ItemMovementService {
    private static final Logger log = LoggerFactory.getLogger(ItemMovementService.class);

    private final ItemMovementRepository movementRepository;
    private final MovementFlowService flowService;
    private final InventoryRepository inventoryRepository;
    private final ItemCustodyService custodyService;
    private final ClusterRepository clusterRepository;
    private final ItemMovementItemRepository carriedRepository;
    private final MovementTargeting targeting;
    private final DomainEventBus eventBus;

    @Inject
    public ItemMovementService(
            ItemMovementRepository movementRepository,
            MovementFlowService flowService,
            InventoryRepository inventoryRepository,
            ItemCustodyService custodyService,
            ClusterRepository clusterRepository,
            ItemMovementItemRepository carriedRepository,
            MovementTargeting targeting,
            DomainEventBus eventBus) {
        this.movementRepository = movementRepository;
        this.flowService = flowService;
        this.inventoryRepository = inventoryRepository;
        this.custodyService = custodyService;
        this.clusterRepository = clusterRepository;
        this.carriedRepository = carriedRepository;
        this.targeting = targeting;
        this.eventBus = eventBus;
    }

    /**
     * Lets the rest of the application know about a movement once what it reports has been written. Outside
     * a transaction that is at once; inside one, after the commit, so a refused call-off that rolls back
     * never announces a way back that does not exist.
     *
     * @param event what happened
     */
    private void announce(DomainEvent event) {
        Transactions.afterCommit(() -> eventBus.publish(event));
    }

    /**
     * Records the further pieces a movement carries on one of its legs.
     *
     * <p>A dispatch sends a station twenty jackets and the station confirms one arrival. The movement names
     * one of them, the rest are recorded here, and every step that moves the named one moves these with it.
     *
     * @param movementId the movement
     * @param subject    which leg they are on
     * @param itemIds    the pieces beyond the one the movement names
     */
    public void carry(int movementId, StepSubject subject, List<Integer> itemIds) {
        carriedRepository.add(movementId, subject, itemIds);
    }

    /**
     * The further pieces a movement carries on one leg, the one it names excluded.
     *
     * @param movementId the movement
     * @param subject    which leg to read
     * @return the item ids
     */
    public List<Integer> carried(int movementId, StepSubject subject) {
        return carriedRepository.findItems(movementId, subject);
    }

    /**
     * Who is asking, in the terms the service needs: which member they are, and which parties they
     * may act as. Which of those matters depends on the step the movement is standing on, which is
     * why the check lives here rather than on the route.
     *
     * <p>The two rights are separate because a step can be answered by the party it belongs to or
     * merely covered by somebody standing in for them, and the record has to be able to distinguish those
     * two. Nobody signs in on the owner's side yet, so {@code ownerRights} is false everywhere
     * today and the station covers every owner step.
     *
     * @param memberId      the member acting
     * @param stationRights whether they may act on the station's behalf
     * @param ownerRights   whether they may act on behalf of the body above the station
     */
    public record Actor(int memberId, boolean stationRights, boolean ownerRights) {
        /**
         * Somebody acting for the station and nobody else, which is every caller today.
         *
         * @param memberId      the member acting
         * @param stationRights whether they may act on the station's behalf
         */
        public Actor(int memberId, boolean stationRights) {
            this(memberId, stationRights, false);
        }

        /**
         * The member to write into the record, which may be nobody.
         *
         * <p>Somebody acting for a cluster need not be at any station, and the log names a station's
         * member. The entry still shows what was acknowledged, when, and whether it was confirmed or
         * asserted; what it cannot show is which of the station's people did it, because none of them did.
         *
         * @return the member id, or {@code null} when the actor belongs to no station
         */
        public @Nullable Integer memberIdOrNull() {
            return memberId > 0 ? memberId : null;
        }
    }

    /**
     * Starts a movement and acknowledges its first step, because starting one is that step: a member
     * announcing an exchange has announced it, and a station starting a return has decided on it.
     *
     * <p>Naming a member is what makes this a movement to or from a person rather than to or from a
     * shelf, and those are two different chains with two different sets of steps.
     *
     * @param stationId    the station running the movement
     * @param purpose      what the movement is for
     * @param memberId     the member it concerns, or {@code null} for one with no member at either end
     * @param memberName   that member's name, carried to the notification rather than looked up again
     * @param outgoingItemId the item leaving, or {@code null}
     * @param inventoryId  the inventory it is about
     * @param oldSizeId    the size being replaced, or {@code null}
     * @param newSizeId    the size asked for, or {@code null}
     * @param reason       why it was started
     * @param actor        who is starting it
     * @param pickedItemId the arriving item, when the first step is the one that names it
     * @return the movement, standing on whatever step follows the first
     */
    public ItemMovement create(
            int stationId,
            MovementPurpose purpose,
            @Nullable Integer memberId,
            @Nullable String memberName,
            @Nullable Integer outgoingItemId,
            @Nullable Integer inventoryId,
            @Nullable Integer oldSizeId,
            @Nullable Integer newSizeId,
            String reason,
            Actor actor,
            @Nullable Integer pickedItemId) {
        return create(
                stationId,
                purpose,
                memberId,
                memberName,
                outgoingItemId,
                inventoryId,
                oldSizeId,
                newSizeId,
                reason,
                actor,
                pickedItemId,
                false);
    }

    /**
     * Starts a movement, marking whether it is a report that the outgoing item is gone.
     *
     * @param lostReport whether the item being replaced is missing rather than coming back
     * @see #create(int, MovementPurpose, Integer, String, Integer, Integer, Integer, Integer, String, Actor, Integer)
     */
    public ItemMovement create(
            int stationId,
            MovementPurpose purpose,
            @Nullable Integer memberId,
            @Nullable String memberName,
            @Nullable Integer outgoingItemId,
            @Nullable Integer inventoryId,
            @Nullable Integer oldSizeId,
            @Nullable Integer newSizeId,
            String reason,
            Actor actor,
            @Nullable Integer pickedItemId,
            boolean lostReport) {
        return create(
                stationId,
                purpose,
                memberId,
                memberName,
                outgoingItemId,
                inventoryId,
                oldSizeId,
                newSizeId,
                reason,
                actor,
                pickedItemId,
                lostReport,
                List.of());
    }

    /**
     * Asks a member for everything they hold back, each piece on the chain that fits it.
     *
     * <p>One movement per piece rather than one for the lot, because the pieces go different ways:
     * what the station owns goes back on its shelf and what the body above it owns goes into the
     * post. A single movement would have to be in two places at the end.
     *
     * <p>A piece that is already on a chain of its own is passed over rather than refused. Somebody
     * leaving usually has an exchange or two still running, and the whole request failing because of
     * one of them would leave the station with nothing asked back at all. Every chain counts, the
     * further pieces of a dispatch included, and the movements are started in one transaction, so the
     * request is made for all of them or for none.
     *
     * @param stationId  the station asking
     * @param memberId   the member holding the gear
     * @param memberName their name, for what the member is shown
     * @param actor      who is asking
     * @return the movements that were started, one per piece
     */
    public List<ItemMovement> requestEverythingBack(int stationId, int memberId, String memberName, Actor actor) {
        var held = inventoryRepository.findItemsByMember(memberId).stream()
                .filter(item -> item.custody() == ItemCustody.WITH_MEMBER)
                .filter(item -> !movementRepository.isOnAMovement(item.id()))
                .toList();

        var started = Transactions.call(() -> askBack(stationId, memberId, memberName, actor, held));
        log.info("Station {} asked member {} for {} piece(s) back", stationId, memberId, started.size());
        return started;
    }

    /**
     * Starts one return per piece, which the caller runs in one transaction.
     *
     * @return the movements started
     */
    private List<ItemMovement> askBack(
            int stationId, int memberId, String memberName, Actor actor, List<InventoryItem> held) {
        var started = new ArrayList<ItemMovement>();
        for (InventoryItem item : held) {
            started.add(create(
                    stationId,
                    MovementPurpose.RETURN,
                    memberId,
                    memberName,
                    item.id(),
                    item.inventoryId(),
                    item.sizeId(),
                    null,
                    "",
                    actor,
                    null));
        }
        return started;
    }

    /**
     * Starts a movement carrying more than the one piece it names.
     *
     * <p>The rest of the load is recorded before the first step is walked, because that step moves the whole
     * consignment. A piece picked before the step that names it is written on the movement at once as a
     * promise, so nothing else can promise it. An actor speaking for a body above the station is recorded
     * without a member, since none of the station's people did it. A piece reported missing sets out only
     * on a loss report: an ordinary chain would have to move a thing nobody can find. A piece on loan to a
     * member or a guest sets out on nothing: the loan is where it comes back from.
     *
     * @param carriedIncoming the further arriving pieces this movement carries
     * @see #create(int, MovementPurpose, Integer, String, Integer, Integer, Integer, Integer, String, Actor, Integer)
     */
    public ItemMovement create(
            int stationId,
            MovementPurpose purpose,
            @Nullable Integer memberId,
            @Nullable String memberName,
            @Nullable Integer outgoingItemId,
            @Nullable Integer inventoryId,
            @Nullable Integer oldSizeId,
            @Nullable Integer newSizeId,
            String reason,
            Actor actor,
            @Nullable Integer pickedItemId,
            boolean lostReport,
            List<Integer> carriedIncoming) {
        requireThePiecesExist(outgoingItemId, pickedItemId);
        if (!lostReport && outgoingItemId != null && isMissing(outgoingItemId)) {
            throw InventoryRefusal.CUSTODY_PIECE_LOST.raise();
        }
        if (outgoingItemId != null && isOnLoan(outgoingItemId)) {
            throw InventoryRefusal.CUSTODY_PIECE_SET_ASIDE_FOR_A_LOAN.raise();
        }
        requireItIsNotAlreadyOnItsWay(outgoingItemId, pickedItemId);
        carriedIncoming.forEach(this::requireFree);
        if (pickedItemId != null) requireWhole(pickedItemId);
        carriedIncoming.forEach(this::requireWhole);
        requireSomethingToSwapFor(purpose, inventoryId);
        requireSomebodyToAsk(stationId, purpose);
        var target = targeting.resolve(stationId, purpose, memberId, outgoingItemId, pickedItemId, inventoryId);
        ItemOwner ownerKind = target.ownerKind();
        Integer ownerClusterId = target.ownerClusterId();
        int flowId = target.flowId();
        List<MovementFlowStep> steps = walkable(flowService.findActiveSteps(flowId), lostReport);
        if (steps.isEmpty()) throw InventoryRefusal.MOVEMENT_FLOW_HAS_NO_STEPS.raise();

        MovementFlowStep first = steps.getFirst();
        Integer promised = namesIncomingItem(first) ? null : pickedItemId;
        ItemMovement movement = movementRepository.create(
                stationId,
                purpose,
                flowId,
                first.id(),
                memberId,
                outgoingItemId,
                promised,
                inventoryId,
                oldSizeId,
                newSizeId,
                reason,
                actor.memberIdOrNull(),
                lostReport);
        carry(movement.id(), StepSubject.INCOMING, carriedIncoming);
        log.info(
                "Started {} movement {} on flow {} for {} gear (station={}, member={}, item={})",
                purpose,
                movement.id(),
                flowId,
                ownerKind,
                stationId,
                memberId,
                outgoingItemId);
        ItemMovement started = acknowledge(movement.id(), first.id(), actor, "", pickedItemId);
        announce(new MovementStarted(
                stationId,
                started.id(),
                memberId,
                memberName,
                inventoryId,
                inventoryName(inventoryId),
                started.reason(),
                actor.memberId(),
                actorOfCurrentStep(started),
                ownerKind == ItemOwner.CLUSTER ? ownerClusterId : null));
        announceIssue(purpose, ownerKind, ownerClusterId, stationId, started);
        return started;
    }

    /**
     * What a correction is to make true of the world, rather than which step it pretends was walked.
     *
     * @param outgoing     the custody the piece that set out is to be in, or {@code null} to leave it
     * @param incoming     the custody the arriving piece is to be in, or {@code null} to leave it
     * @param detachArrival whether the arriving piece is to be unhooked from the movement, which is what
     *                      putting an exchange back before the replacement was named means
     * @param closeAs      the state to close the movement in, or {@code null} to leave it open and put it
     *                      back on whichever step the corrected world has not reached yet
     */
    public record Correction(
            @Nullable ItemCustody outgoing,
            @Nullable ItemCustody incoming,
            boolean detachArrival,
            @Nullable MovementState closeAs) {}

    /**
     * Puts a movement where somebody says it should have been, without pretending anybody walked it there.
     *
     * <p>Silent by design. Nothing is published, so nobody is notified that a record was tidied up: a member
     * who did nothing wrong should not be sent a notice because an administrator corrected a row. The log
     * carries the correction instead, marked as such, with the person and the reason, so the history stays
     * honest without anybody being disturbed.
     *
     * <p>Where the movement is left standing follows from the world rather than from a step number: the last
     * step whose custody the pieces already match has happened, so the movement stands on the one after it.
     * A movement whose whole chain is satisfied has nothing left to walk and closes.
     *
     * @param movementId the movement to correct
     * @param correction what is to become true
     * @param actor      who is correcting it
     * @param reason     why, which is mandatory and goes into the log
     * @return the corrected movement
     * @throws RefusalResponse when the reason is missing or the movement's flow is gone
     */
    public ItemMovement correct(int movementId, Correction correction, Actor actor, String reason) {
        if (reason == null || reason.isBlank()) {
            throw InventoryRefusal.MOVEMENT_CORRECTION_NEEDS_A_REASON.raise();
        }
        ItemMovement movement = movementRepository
                .findById(movementId)
                .orElseThrow(InventoryRefusal.MOVEMENT_NOT_HERE_TO_CORRECT::raise);
        if (movement.flowId() == null) throw InventoryRefusal.MOVEMENT_FLOW_GONE_BEFORE_CORRECTION.raise();
        requireItsPiecesAreStillItsOwn(movement, correction);

        if (correction.detachArrival()) movementRepository.setIncomingItem(movementId, null);
        applyCorrectedCustody(movement, StepSubject.OUTGOING, correction.outgoing());
        if (!correction.detachArrival()) {
            applyCorrectedCustody(movement, StepSubject.INCOMING, correction.incoming());
        }

        ItemMovement moved = movementRepository.findById(movementId).orElseThrow();
        MovementState closeAs = correction.closeAs();
        if (closeAs != null) {
            movementRepository.close(movementId, closeAs, reason);
        } else {
            movementRepository.reopen(movementId);
            MovementFlowStep standing = stepTheWorldHasNotReached(moved);
            if (standing == null) movementRepository.close(movementId, MovementState.DONE, reason);
            else movementRepository.moveToStep(movementId, standing.id());
        }

        ItemMovement corrected = movementRepository.findById(movementId).orElseThrow();
        MovementFlowStep standing = currentStep(corrected);
        movementRepository.createLog(
                movementId,
                standing != null ? standing.id() : null,
                standing != null ? standing.label() : "",
                AckKind.CORRECTED,
                actor.memberIdOrNull(),
                reason);
        log.info(
                "Movement {} corrected by member {} to state {} ({})",
                movementId,
                actor.memberId(),
                corrected.state(),
                reason);
        confirmReceiptsThatDoNotWait(movementId);
        return movementRepository.findById(movementId).orElseThrow();
    }

    /**
     * Refuses a correction that would move or reopen a movement on a piece another open movement has
     * taken up since.
     *
     * <p>A movement that was closed may be put right long after, and its pieces may be walking another
     * chain by then. Writing their custody, or reopening this one around them, would have two chains
     * read each other's work again. A correction that only closes the movement and moves nothing is left
     * alone, since it claims nothing about the pieces.
     *
     * @param movement   the movement as it stands
     * @param correction what is to be made true
     * @throws RefusalResponse when another open movement carries a piece the correction touches
     */
    private void requireItsPiecesAreStillItsOwn(ItemMovement movement, Correction correction) {
        boolean reopens = correction.closeAs() == null;
        Integer outgoing = movement.outgoingItemId();
        if (outgoing != null && (reopens || correction.outgoing() != null)) {
            requireNoOtherMovementCarries(outgoing, movement.id());
        }
        Integer incoming = movement.incomingItemId();
        if (incoming != null && !correction.detachArrival() && (reopens || correction.incoming() != null)) {
            requireNoOtherMovementCarries(incoming, movement.id());
        }
        if (!reopens) return;
        for (StepSubject subject : StepSubject.values()) {
            for (int carried : carried(movement.id(), subject)) {
                requireNoOtherMovementCarries(carried, movement.id());
            }
        }
    }

    /**
     * Writes the custody a correction names onto one side of a movement: the piece it names and every
     * further piece it carries on that side, since a batch is in one place or another as a whole.
     */
    private void applyCorrectedCustody(ItemMovement movement, StepSubject subject, @Nullable ItemCustody custody) {
        if (custody == null) return;
        Integer itemId = movement.itemFor(subject);
        if (itemId == null) return;
        custodyService.applyStepCustody(itemId, custody, movement.memberId(), movement.id(), movement.stationId());
        for (int carriedId : carried(movement.id(), subject)) {
            custodyService.applyStepCustody(
                    carriedId, custody, movement.memberId(), movement.id(), movement.stationId());
        }
    }

    /**
     * The first step of the chain that the corrected world has not made true, which is where the movement
     * now stands. Empty when every step is satisfied, and the chain is therefore over.
     *
     * <p>A promised piece still sits where it always sat, which may be where a later step would put it, so
     * its steps never count as satisfied before it is named.
     */
    private @Nullable MovementFlowStep stepTheWorldHasNotReached(ItemMovement movement) {
        List<MovementFlowStep> steps = stepsOf(movement);
        if (steps.isEmpty()) return null;
        int satisfied = -1;
        for (int index = 0; index < steps.size(); index++) {
            MovementFlowStep step = steps.get(index);
            Integer itemId = movement.itemFor(step.subject());
            if (itemId == null) continue;
            if (step.subject() == StepSubject.INCOMING && promisedButNotYetNamed(movement, step)) continue;
            ItemCustody now = inventoryRepository
                    .findItemById(itemId)
                    .map(InventoryItem::custody)
                    .orElse(null);
            if (now == step.custodyAfter()) satisfied = index;
        }
        return satisfied + 1 < steps.size() ? steps.get(satisfied + 1) : null;
    }

    /**
     * Refuses a movement about a piece that is not there any more.
     *
     * <p>A screen holds a list of pieces from the moment it was opened, and one of them can be written
     * off or replaced while it is open. Naming it then reached the database and came back as a broken
     * key, which is a fault report for something that is nobody's mistake: the piece is simply gone,
     * and saying so is the answer.
     *
     * @param outgoingItemId the piece leaving, or {@code null}
     * @param incomingItemId the piece arriving, or {@code null}
     */
    private void requireThePiecesExist(@Nullable Integer outgoingItemId, @Nullable Integer incomingItemId) {
        requireItIsStillThere(outgoingItemId);
        requireItIsStillThere(incomingItemId);
    }

    private void requireItIsStillThere(@Nullable Integer itemId) {
        if (itemId == null) return;
        if (inventoryRepository.findItemById(itemId).isEmpty()) {
            throw InventoryRefusal.MOVEMENT_PIECE_NOT_HERE.raise();
        }
    }

    /**
     * Refuses a piece that another open movement is already about, on either of its ends.
     *
     * <p>A piece can only be in one place, and every chain records where it is by moving it. Two chains on
     * one piece therefore read each other's work: a step walked on one shifts custody, and the other
     * reports itself further along without anybody having touched it. Both ends are checked, because a
     * piece can be spoken for in two ways: it is on its way somewhere, or it has been promised to
     * somebody. Checking only what leaves let two planned hand-outs promise one jacket to two people.
     *
     * @param outgoingItemId the piece leaving, or {@code null}
     * @param incomingItemId the piece arriving, or {@code null}
     * @throws RefusalResponse when another movement already has one of them
     */
    private void requireItIsNotAlreadyOnItsWay(@Nullable Integer outgoingItemId, @Nullable Integer incomingItemId) {
        requireFree(outgoingItemId);
        requireFree(incomingItemId);
    }

    /**
     * Whether an open movement already carries this piece, setting out or promised. Such a piece is not
     * free to be offered for anything else, however free its custody looks.
     *
     * @param itemId the piece
     * @return {@code true} when an open movement names it on either side
     */
    public boolean isOnAMovement(int itemId) {
        return movementRepository.isOnAMovement(itemId);
    }

    /**
     * The oldest open movement carrying each of these pieces.
     *
     * @param itemIds the pieces
     * @return the movement per piece, holding only the pieces an open movement carries
     */
    public Map<Integer, Integer> oldestOpenCarrying(Collection<Integer> itemIds) {
        return movementRepository.oldestOpenCarrying(itemIds);
    }

    private void requireFree(@Nullable Integer itemId) {
        if (itemId == null) return;
        requireNoOtherMovementCarries(itemId, null);
    }

    /**
     * Refuses a piece that an open movement other than the given one carries: promised, setting out, or
     * among the further pieces of a dispatch.
     *
     * <p>The movement asking is left out, because a piece it already names is spoken for by itself and
     * nobody else.
     *
     * @param itemId        the piece
     * @param ownMovementId the movement asking, or {@code null} when there is none yet
     * @throws RefusalResponse when another open movement carries the piece
     */
    /**
     * Refuses a damaged piece as the piece a movement brings to somebody. The piece a movement takes away
     * may be damaged, which is what a swap for a damaged piece is for.
     */
    private void requireWhole(int itemId) {
        if (inventoryRepository.findItemById(itemId).map(InventoryItem::damaged).orElse(false)) {
            throw InventoryRefusal.CUSTODY_PIECE_DAMAGED.raise();
        }
    }

    private void requireNoOtherMovementCarries(int itemId, @Nullable Integer ownMovementId) {
        movementRepository
                .findOpenByIncomingItem(itemId)
                .filter(open -> !Objects.equals(open.id(), ownMovementId))
                .ifPresent(open -> {
                    throw InventoryRefusal.MOVEMENT_PIECE_ALREADY_PROMISED.raise();
                });
        if (movementRepository.findOpenCarrying(itemId).stream()
                .anyMatch(carrying -> !Objects.equals(carrying, ownMovementId))) {
            throw InventoryRefusal.MOVEMENT_PIECE_ALREADY_ON_A_MOVEMENT.raise();
        }
    }

    /**
     * Refuses a swap in a drawer of different things, which has nothing to swap a piece for.
     *
     * <p>The check lived in the exchange service, which served the one screen that could raise one. Every
     * screen raises movements now, so it belongs where they are raised.
     *
     * @param purpose     what the movement is for
     * @param inventoryId the inventory it is about, or {@code null}
     */
    private void requireSomethingToSwapFor(MovementPurpose purpose, @Nullable Integer inventoryId) {
        if (purpose != MovementPurpose.EXCHANGE || inventoryId == null) return;
        inventoryRepository.findById(inventoryId).ifPresent(inventory -> {
            if (!inventory.homogeneous()) {
                throw InventoryRefusal.MOVEMENT_NOTHING_TO_SWAP_FOR.raise(inventory.name());
            }
        });
    }

    /**
     * Refuses a request where the association above does not keep its gear in Ember. It could neither
     * send a piece nor refuse, so the station notes such a request down as a procurement instead.
     *
     * @param stationId the station raising the movement
     * @param purpose   what the movement is for
     */
    private void requireSomebodyToAsk(int stationId, MovementPurpose purpose) {
        if (purpose != MovementPurpose.REQUEST) return;
        boolean associationInEmber = clusterRepository
                .findByStation(stationId)
                .filter(Cluster::usesInventory)
                .isPresent();
        if (!associationInEmber) throw InventoryRefusal.MOVEMENT_REQUEST_WITHOUT_ASSOCIATION.raise();
    }

    /**
     * Lets a station know that gear is coming, when the cluster above it is what started the movement.
     *
     * <p>Only an issue is announced this way. A return or an exchange is something the station is part of
     * already, and would be notified twice.
     *
     * @param purpose        what the movement is for
     * @param ownerKind      who owns the gear
     * @param ownerClusterId the owning cluster, when one on this instance owns it
     * @param stationId      the station receiving it
     * @param movement       the movement carrying it
     */
    private void announceIssue(
            MovementPurpose purpose,
            ItemOwner ownerKind,
            @Nullable Integer ownerClusterId,
            int stationId,
            ItemMovement movement) {
        if (purpose != MovementPurpose.ISSUE || ownerKind != ItemOwner.CLUSTER || ownerClusterId == null) return;
        String clusterName =
                clusterRepository.findById(ownerClusterId).map(Cluster::name).orElse("");
        String itemName = movement.outgoingItemId() == null
                ? ""
                : inventoryRepository
                        .findItemById(movement.outgoingItemId())
                        .map(InventoryItem::name)
                        .orElse("");
        announce(new ClusterItemIssued(stationId, movement.id(), clusterName, itemName));
    }

    public Optional<ItemMovement> findById(int id) {
        return movementRepository.findById(id);
    }

    public List<ItemMovement> findByStation(int stationId) {
        return movementRepository.findByStation(stationId);
    }

    /**
     * The movements of a station that are still running.
     *
     * @param stationId the station
     * @return its open movements, newest first
     */
    public List<ItemMovement> findOpenByStation(int stationId) {
        return movementRepository.findOpenByStation(stationId);
    }

    /**
     * The movements of a station that stand at the member they are for: the piece is on that member
     * now, or the step the chain is on is the one that hands them a piece.
     *
     * <p>Every other step happens where the member is not. A piece on the station's shelf or in the post
     * moves without them, so naming those to whoever has the member in front of them names work that
     * nobody in the room can do.
     *
     * @param stationId the station
     * @return the movements waiting on their member
     */
    public List<ItemMovement> findAtMemberByStation(int stationId) {
        return findByStation(stationId).stream()
                .filter(movement -> movement.memberId() != null && movement.state() == MovementState.OPEN)
                .filter(movement -> stillHeldBy(movement) || handsOverNext(movement))
                .toList();
    }

    public List<ItemMovement> findByMember(int memberId) {
        return movementRepository.findByMember(memberId);
    }

    public List<ItemMovementLog> findLogs(int movementId) {
        return movementRepository.findLogs(movementId);
    }

    public int countOpenByStation(int stationId) {
        return movementRepository.countOpenByStation(stationId);
    }

    /**
     * The steps a movement walks, retired ones included so a chain that passed through one still
     * renders whole.
     *
     * @param movement the movement
     * @return its steps in order, or an empty list when its flow is gone
     */
    public List<MovementFlowStep> stepsOf(ItemMovement movement) {
        if (movement.flowId() == null) return List.of();
        return walkable(flowService.findAllSteps(movement.flowId()), movement.lostReport());
    }

    /**
     * Where a movement stands, worded the way its own row in the queue words it, for a screen that
     * shows it on the piece of gear it runs on.
     *
     * @param movementId the movement
     * @return where it stands, or empty when it is gone
     */
    public Optional<MovementStanding> standingOf(int movementId) {
        return movementRepository.findById(movementId).map(this::standingOf);
    }

    private MovementStanding standingOf(ItemMovement movement) {
        List<MovementFlowStep> steps = stepsOf(movement);
        MovementFlowStep current = steps.stream()
                .filter(step -> Objects.equals(step.id(), movement.currentStepId()))
                .findFirst()
                .orElse(null);
        var target = targeting.belongsOn(movement);
        String ownerName = targeting.owningCluster(target).map(Cluster::name).orElse(null);
        return MovementStanding.of(movement, steps, current, target.ownerKind(), ownerName);
    }

    /**
     * Acknowledges the step a movement is standing on and advances it.
     *
     * @param movementId   the movement
     * @param stepId       the step being acknowledged, which must be the one it stands on
     * @param actor        who is acknowledging
     * @param note         what they wrote alongside
     * @param pickedItemId the arriving item, when this is the step that names it
     * @return the movement after the step, standing on the next one or closed
     */
    public ItemMovement acknowledge(
            int movementId, int stepId, Actor actor, @Nullable String note, @Nullable Integer pickedItemId) {
        return applyStep(movementId, stepId, actor, note, pickedItemId, false);
    }

    /**
     * Acknowledges a step on behalf of a party that could have answered and has not. The note is
     * mandatory and the log records that the step was forced for good, because an unresponsive counterparty
     * must not be able to freeze an item in the post forever.
     *
     * @throws RefusalResponse when the note is missing, or when the step is the station's own and
     *                         can simply be acknowledged
     */
    public ItemMovement force(
            int movementId, int stepId, Actor actor, @Nullable String note, @Nullable Integer pickedItemId) {
        if (note == null || note.isBlank()) {
            throw InventoryRefusal.MOVEMENT_FORCE_NEEDS_A_NOTE.raise();
        }
        return applyStep(movementId, stepId, actor, note, pickedItemId, true);
    }

    /**
     * Walks the step a movement stands on and moves its pieces.
     *
     * <p>A step reporting a loss leaves the missing piece where it is. The naming step confirms a promised
     * piece, though another may be named instead, as long as no other open movement carries that one; before
     * it, the promised piece stays with whoever holds it. Everything the movement carries on this leg goes
     * where the named piece goes, since a batch arrives whole or not at all.
     */
    private ItemMovement applyStep(
            int movementId,
            int stepId,
            Actor actor,
            @Nullable String note,
            @Nullable Integer pickedItemId,
            boolean forced) {
        ItemMovement movement = requireOpen(movementId);
        if (movement.currentStepId() == null || movement.currentStepId() != stepId) {
            throw InventoryRefusal.MOVEMENT_NOT_ON_THAT_STEP.raise();
        }
        MovementFlowStep step = flowService.findAllSteps(movement.flowId()).stream()
                .filter(s -> s.id() == stepId)
                .findFirst()
                .orElseThrow(InventoryRefusal.MOVEMENT_STEP_GONE::raise);

        AckKind ackKind = forced ? AckKind.FORCED : requireTurn(movement, step, actor);
        if (forced && step.actor() == StepActor.STATION) {
            throw InventoryRefusal.MOVEMENT_STATION_STEP_NOT_FORCED.raise();
        }

        walk(movement, step, ackKind, actor.memberIdOrNull(), note, pickedItemId);
        log.info(
                "Step '{}' of movement {} acknowledged by member {} as {}",
                step.label(),
                movementId,
                actor.memberId(),
                ackKind);
        confirmReceiptsThatDoNotWait(movementId);
        ItemMovement walked = movementRepository.findById(movementId).orElseThrow();
        announce(new MovementAdvanced(
                walked.stationId(),
                walked.id(),
                walked.memberId(),
                walked.inventoryId(),
                inventoryName(walked.inventoryId()),
                step.label(),
                actor.memberId(),
                actorOfCurrentStep(walked),
                owningCluster(walked)));
        return walked;
    }

    /**
     * Moves the pieces a step is about, writes it into the log and puts the movement on the step after it,
     * or closes it where there is none.
     *
     * @param movement     the movement as it stood before the step
     * @param step         the step being walked, which is the one it stands on
     * @param ackKind      how the step came to be acknowledged
     * @param changedBy    the member the log names, or {@code null}
     * @param note         what was written alongside
     * @param pickedItemId the arriving item, when this is the step that names it
     */
    private void walk(
            ItemMovement movement,
            MovementFlowStep step,
            AckKind ackKind,
            @Nullable Integer changedBy,
            @Nullable String note,
            @Nullable Integer pickedItemId) {
        int movementId = movement.id();
        Integer subjectItemId = movement.itemFor(step.subject());
        if (movement.lostReport() && step.subject() == StepSubject.OUTGOING) subjectItemId = null;
        if (step.picksItem()) {
            if (movementRepository.findOpenOrderId(movementId).isPresent()) {
                throw InventoryRefusal.MOVEMENT_WAITS_FOR_AN_ORDER.raise();
            }
            Integer named = pickedItemId != null ? pickedItemId : movement.incomingItemId();
            if (named == null) throw InventoryRefusal.MOVEMENT_STEP_NEEDS_THE_ARRIVING_PIECE.raise();
            if (!named.equals(movement.incomingItemId())) {
                requireNoOtherMovementCarries(named, movementId);
                requireWhole(named);
            }
            movementRepository.setIncomingItem(movementId, named);
            subjectItemId = named;
        } else if (step.subject() == StepSubject.INCOMING && promisedButNotYetNamed(movement, step)) {
            subjectItemId = null;
        }

        if (subjectItemId != null) {
            custodyService.applyStepCustody(
                    subjectItemId, step.custodyAfter(), movement.memberId(), movementId, movement.stationId());
            for (int carriedId : carried(movementId, step.subject())) {
                custodyService.applyStepCustody(
                        carriedId, step.custodyAfter(), movement.memberId(), movementId, movement.stationId());
            }
        }

        movementRepository.createLog(movementId, step.id(), step.label(), ackKind, changedBy, note);

        MovementFlowStep next = nextStepAfter(movement, step.position());
        if (next == null) {
            ItemMovement finished = movementRepository.findById(movementId).orElseThrow();
            settleInTransit(finished);
            dropGearGoneForGood(finished);
            movementRepository.close(movementId, MovementState.DONE, null);
            log.info("Movement {} reached the end of its flow", movementId);
        } else {
            movementRepository.moveToStep(movementId, next.id());
        }
    }

    /**
     * Confirms the member's receipt for them wherever the movement now stands on one its chain does not wait
     * for, and keeps going while the step after it is another.
     *
     * <p>Called wherever a movement arrives on a step: after a step is walked, after a correction and after it
     * is moved onto another chain or a chain written again. The confirmation is written in the member's name
     * and marked as automatic. Nothing is announced for it, so the member is never asked to confirm a step that
     * has already confirmed itself; whoever hears about the step before it learns where the movement stands
     * now.
     *
     * @param movementId the movement
     */
    private void confirmReceiptsThatDoNotWait(int movementId) {
        ItemMovement movement = movementRepository.findById(movementId).orElseThrow();
        MovementFlowStep step = currentStep(movement);
        while (movement.state() == MovementState.OPEN && step != null && confirmsItself(movement, step)) {
            walk(movement, step, AckKind.AUTO_CONFIRMED, movement.memberId(), null, null);
            log.info(
                    "Step '{}' of movement {} confirmed for member {} automatically",
                    step.label(),
                    movementId,
                    movement.memberId());
            movement = movementRepository.findById(movementId).orElseThrow();
            step = currentStep(movement);
        }
    }

    /**
     * Whether a step is the member confirming a piece they received, on a chain that does not wait for that.
     *
     * <p>A receipt is the member's own step that leaves the piece with them. The step a chain opens with is
     * never one, even where it reads the same: it is the member asking for something, which a movement is only
     * ever put back on and never reaches. One that names the arriving piece still waits while nobody has named
     * it, because confirming it would have to invent which piece arrived.
     *
     * @param movement the movement
     * @param step     the step it stands on
     * @return whether the step is confirmed for the member as soon as it is reached
     */
    private boolean confirmsItself(ItemMovement movement, MovementFlowStep step) {
        if (movement.memberId() == null || movement.flowId() == null) return false;
        if (step.actor() != StepActor.MEMBER || step.custodyAfter() != ItemCustody.WITH_MEMBER) return false;
        if (opensTheChain(step)) return false;
        if (step.picksItem() && movement.incomingItemId() == null) return false;
        return flowService
                .findFlow(movement.flowId())
                .map(MovementFlow::skipMemberReceipt)
                .orElse(false);
    }

    /**
     * Refuses the step whose turn it is. The movement closes and the outgoing item goes back to
     * whoever had it before, which an owner with no replacement in stock needs.
     */
    public ItemMovement decline(int movementId, Actor actor, @Nullable String reason) {
        ItemMovement movement = requireOpen(movementId);
        MovementFlowStep step = currentStep(movement);
        if (step != null) requireTurn(movement, step, actor);
        ItemMovement declined = close(movement, MovementState.DECLINED, reason, true);
        announce(new MovementDeclined(
                declined.stationId(),
                declined.id(),
                declined.memberId(),
                declined.inventoryId(),
                inventoryName(declined.inventoryId()),
                reason,
                actor.memberId()));
        return declined;
    }

    /**
     * What calling off a movement does with the piece it sent out, as the caller chose.
     *
     * @param giveBack    whether a piece still at the station goes back into the member's hands, which
     *                    is the default; a broken one stays on the shelf
     * @param planWayBack whether a piece that has already left is brought back to the member by a
     *                    hand-out of its own
     */
    public record CallOff(boolean giveBack, boolean planWayBack) {
        /** The answer nobody was asked for: give back what is here, plan nothing for what is away. */
        public static final CallOff AS_ASKED_BEFORE = new CallOff(true, false);
    }

    /**
     * Calls off a movement with the default answer for its piece.
     *
     * @see #cancel(int, Actor, String, CallOff, String)
     */
    public ItemMovement cancel(int movementId, Actor actor, @Nullable String reason) {
        return cancel(movementId, actor, reason, CallOff.AS_ASKED_BEFORE, "");
    }

    /**
     * Calls off a movement that is still on the caller's side of the chain.
     *
     * <p>What happens to the piece that set out follows from where it is. A piece the member still
     * holds stays with them. One at the station goes back to the member unless the caller keeps it,
     * which is what a broken piece needs. One that has already left stays where it is, and the caller
     * may plan its way back: a hand-out to the member naming that very piece, on the chain the station
     * binds for such hand-outs. Closing and starting the way back are one transaction: where the way
     * back is refused, for want of a chain or for any other reason, the movement stays as it was, and
     * nobody is notified about either until both have been written.
     *
     * <p>Whoever is at the wheel may call it off, and so may a member who is still holding the piece
     * the movement is about. Somebody who asks for a bigger jacket and finds the next morning that it
     * fits after all should be able to take that back themselves rather than ask the station to do it
     * for them. The line is the handover: what is in the member's hands is their business, and from
     * the moment the station has taken it, it is the station's.
     *
     * @param movementId the movement
     * @param actor      who is calling it off
     * @param reason     what to record, for whoever reads it later
     * @param callOff    what to do with the piece that set out
     * @param memberName the member's name, which a way back is announced with
     * @return the closed movement
     * @throws RefusalResponse when the caller may not call it off, or a way back is asked for and no
     *                         chain is bound for it
     */
    public ItemMovement cancel(
            int movementId, Actor actor, @Nullable String reason, CallOff callOff, String memberName) {
        ItemMovement movement = requireOpen(movementId);
        MovementFlowStep step = currentStep(movement);
        if (step != null && !mayAct(movement, step, actor) && !stillHoldsIt(movement, actor)) {
            throw InventoryRefusal.MOVEMENT_NOT_YOURS_TO_CANCEL.raise();
        }
        String itemName = itemName(movement.outgoingItemId());
        OldPieceWhereabouts where = whereTheOldPieceIs(movement);
        boolean forMember = movement.memberId() != null;
        boolean wayBack = callOff.planWayBack() && forMember && where == OldPieceWhereabouts.AWAY;
        if (wayBack) requireAWayBack(movement);
        boolean restore =
                switch (where) {
                    case AT_STATION -> !forMember || callOff.giveBack();
                    case AWAY -> false;
                    case NONE, WITH_MEMBER -> true;
                };
        ItemMovement cancelled = Transactions.call(() -> {
            ItemMovement closed = close(movement, MovementState.CANCELLED, reason, restore);
            if (wayBack) planWayBack(closed, actor, reason, memberName);
            return closed;
        });
        boolean away = where == OldPieceWhereabouts.AWAY;
        announce(new MovementCancelled(
                cancelled.stationId(),
                cancelled.id(),
                cancelled.memberId(),
                cancelled.inventoryId(),
                inventoryName(cancelled.inventoryId()),
                itemName,
                reason,
                away,
                actor.memberId()));
        return cancelled;
    }

    /**
     * Whether the piece a movement is about is still on the member it concerns.
     *
     * <p>Which is what decides whether they may call it off themselves, and therefore whether their
     * own pages offer them the button.
     *
     * @param movement the movement
     * @return true while the member holds it
     */
    public boolean stillHeldBy(ItemMovement movement) {
        return movement.memberId() != null && stillHoldsIt(movement, new Actor(movement.memberId(), false));
    }

    /**
     * Whether the step a movement stands on is the station handing its piece to the member.
     *
     * <p>Which is what shows that somebody at a counter is about to give it to them, as opposed to a piece
     * moving between a shelf and the post with nothing for either of them to do.
     *
     * <p>The step has to be the station's own. The step after a hand-over is usually the member saying
     * they have it, and that one leaves the piece with the member too: reading it as another hand-over
     * offered whoever was ticking off names a button that answered for the member.
     *
     * @param movement the movement
     * @return true when acknowledging the step it stands on puts the piece into the member's hands
     */
    public boolean handsOverNext(ItemMovement movement) {
        if (movement.memberId() == null) return false;
        MovementFlowStep step = currentStep(movement);
        return step != null && step.actor() == StepActor.STATION && step.custodyAfter() == ItemCustody.WITH_MEMBER;
    }

    /**
     * Whether the step a movement stands on is one that happens with the member in the room.
     *
     * <p>Two are: the station putting a piece into their hands, and the station taking back what is
     * still on them. Everything else happens where the member is not, a piece moving between a shelf
     * and the post or a chain waiting on the body that owns the gear, and naming that beside their
     * name reads as work for somebody standing there when there is none to do.
     *
     * <p>A step of the member's own is left out for the same reason, though they are standing there:
     * it is theirs to answer and nobody at the sheet may press it.
     *
     * <p>Read at the step rather than at the movement: a piece can sit on a member while the chain
     * waits on somebody else entirely, and that wait is nothing to report to the member holding it.
     *
     * @param movement the movement
     * @return whether whoever has the member in front of them has something to do about it
     */
    public boolean involvesMemberNext(ItemMovement movement) {
        if (movement.memberId() == null) return false;
        MovementFlowStep step = currentStep(movement);
        if (step == null || step.actor() != StepActor.STATION) return false;
        return step.custodyAfter() == ItemCustody.WITH_MEMBER || stillHeldBy(movement);
    }

    /**
     * Whether the member calling this off is the one the movement is for and still has the piece.
     *
     * <p>Read off the item rather than off the step: the member walked their own step when they asked
     * for the exchange, so by the letter of the chain it is no longer their turn, while the jacket is
     * demonstrably still on them.
     */
    private boolean stillHoldsIt(ItemMovement movement, Actor actor) {
        if (movement.memberId() == null || movement.memberId() != actor.memberId()) return false;
        Integer itemId = movement.outgoingItemId();
        if (itemId == null) return false;
        return inventoryRepository
                .findItemById(itemId)
                .filter(item -> item.custody() == ItemCustody.WITH_MEMBER)
                .filter(item -> Objects.equals(item.assignedTo(), actor.memberId()))
                .isPresent();
    }

    /**
     * Where the piece a movement sent out is, which is what calling it off has to ask about.
     *
     * <p>The store of whoever owns a piece is away only where that owner is not the station. For the
     * station's own gear it is the shelf, and reading it as away left a piece taken back for an exchange
     * on the shelf when the exchange was called off, with the member holding nothing.
     *
     * @param movement the movement
     * @return where its outgoing piece is
     */
    public OldPieceWhereabouts whereTheOldPieceIs(ItemMovement movement) {
        Integer itemId = movement.outgoingItemId();
        if (itemId == null || movement.lostReport()) return OldPieceWhereabouts.NONE;
        return inventoryRepository
                .findItemById(itemId)
                .map(item -> switch (item.custody()) {
                    case WITH_MEMBER -> OldPieceWhereabouts.WITH_MEMBER;
                    case AT_STATION -> OldPieceWhereabouts.AT_STATION;
                    case WITH_OWNER ->
                        item.ownerKind() == ItemOwner.STATION
                                ? OldPieceWhereabouts.AT_STATION
                                : OldPieceWhereabouts.AWAY;
                    case IN_TRANSIT -> OldPieceWhereabouts.AWAY;
                    case WITH_PARTNER, ON_LOAN, LOST -> OldPieceWhereabouts.NONE;
                })
                .orElse(OldPieceWhereabouts.NONE);
    }

    /**
     * Refuses a way back that has no chain to walk, before anything about the movement is changed.
     *
     * @param movement the movement being called off
     * @throws RefusalResponse when the station binds no chain for handing that piece to a member
     */
    private void requireAWayBack(ItemMovement movement) {
        targeting.resolve(
                movement.stationId(),
                MovementPurpose.ISSUE,
                movement.memberId(),
                null,
                movement.outgoingItemId(),
                movement.inventoryId());
    }

    /**
     * Starts the hand-out that brings the piece of a called-off movement back to its member.
     *
     * <p>The piece is named as the arriving one, so it is promised to the member from the start and walks
     * from wherever it is now to the station and on to them. Nothing shows the member holding it before
     * the step that hands it over.
     *
     * @param cancelled the movement just called off
     * @param actor     who called it off, and so starts the way back
     * @param reason     the reason it was called off, which the way back carries on
     * @param memberName the member's name, which the new movement is announced with
     * @return the new movement
     */
    private ItemMovement planWayBack(ItemMovement cancelled, Actor actor, @Nullable String reason, String memberName) {
        Integer memberId = Objects.requireNonNull(cancelled.memberId(), "a way back is planned only for a member");
        ItemMovement wayBack = create(
                cancelled.stationId(),
                MovementPurpose.ISSUE,
                memberId,
                memberName,
                null,
                cancelled.inventoryId(),
                null,
                null,
                Objects.requireNonNullElse(reason, ""),
                actor,
                cancelled.outgoingItemId());
        log.info(
                "Movement {} was called off with its piece away; movement {} plans the way back to member {}",
                cancelled.id(),
                wayBack.id(),
                memberId);
        return wayBack;
    }

    private String itemName(Integer itemId) {
        if (itemId == null) return "";
        return inventoryRepository.findItemById(itemId).map(InventoryItem::name).orElse("");
    }

    /**
     * Calls off a movement because the ground it stood on is gone.
     *
     * <p>Unlike {@link #cancel(int, Actor, String)} there is nobody whose turn it is to check: a station that
     * has left its cluster cannot finish a chain the cluster was one end of, and leaving the movement open
     * would leave the item in transit to a party that is no longer there.
     *
     * @param movementId the movement
     * @param reason     what to record, for whoever reads it later
     * @return the closed movement
     */
    public ItemMovement abandon(int movementId, String reason) {
        return close(requireOpen(movementId), MovementState.CANCELLED, reason, true);
    }

    /**
     * Closes the open movements of a member who is leaving, leaving their pieces where they are.
     *
     * <p>Deleting them took the record of where the pieces went with them, and left a piece in the post
     * pointing at a movement that no longer existed. Closing keeps the record. Nothing is put back on the
     * member, who holds nothing any more; whatever is in the post settles with its owner, and a promised
     * piece is free again. Each one is announced as called off, so the station team learns that it ended,
     * with the reason and nobody named as having done it. The leaving member is not among those notified: they
     * are leaving, or being erased.
     *
     * @param memberId the member leaving
     * @param reason   what the closed movements record
     * @return how many were closed
     */
    public int closeForALeavingMember(int memberId, String reason) {
        int closed = 0;
        for (ItemMovement movement : movementRepository.findByMember(memberId)) {
            if (movement.state() != MovementState.OPEN) continue;
            String itemName = itemName(movement.outgoingItemId());
            boolean away = whereTheOldPieceIs(movement) == OldPieceWhereabouts.AWAY;
            ItemMovement cancelled = close(movement, MovementState.CANCELLED, reason, false);
            announce(new MovementCancelled(
                    cancelled.stationId(),
                    cancelled.id(),
                    null,
                    cancelled.inventoryId(),
                    inventoryName(cancelled.inventoryId()),
                    itemName,
                    reason,
                    away,
                    0));
            closed++;
        }
        if (closed > 0) log.info("Closed {} open movement(s) of leaving member {}", closed, memberId);
        return closed;
    }

    /**
     * Reads a movement and holds it until the transaction ends, so nothing closes or walks it while the
     * caller decides on it.
     *
     * @param id the movement
     * @return the movement, or empty
     */
    public Optional<ItemMovement> findByIdForUpdate(int id) {
        return movementRepository.findByIdForUpdate(id);
    }

    /**
     * The order a swap waits for to bring its replacement, while it waits for one.
     *
     * <p>An order is linked only while the swap stands on the step that names its arriving piece: closing
     * the swap, or moving it to another step or chain, lets go of the order.
     *
     * @param movementId the swap
     * @return the order's id, or empty
     */
    public Optional<Integer> openOrderOf(int movementId) {
        return movementRepository.findOpenOrderId(movementId);
    }

    /**
     * Whether a movement has walked any step past the one that opened it, which is when its pieces may
     * have changed hands.
     *
     * <p>Read off its log: opening a movement writes the one entry, and every step walked after it, a
     * correction included, writes another.
     *
     * @param movementId the movement
     * @return {@code true} once anything past its opening has happened
     */
    public boolean piecesMayHaveMoved(int movementId) {
        return movementRepository.findLogs(movementId).size() > 1;
    }

    /**
     * Deletes a movement outright, which is what the old exchange list called cancelling.
     *
     * <p>Only while nothing has changed hands: an open movement whose pieces may have moved is called off
     * instead, since deleting it would leave its pieces where it moved them with no record of how.
     *
     * @throws RefusalResponse when the movement is open and has walked past its opening
     */
    public boolean delete(int movementId) {
        movementRepository
                .findById(movementId)
                .filter(movement -> movement.state() == MovementState.OPEN)
                .filter(movement -> piecesMayHaveMoved(movement.id()))
                .ifPresent(movement -> {
                    throw InventoryRefusal.MOVEMENT_ALREADY_MOVED_ITS_PIECES.raise();
                });
        boolean deleted = movementRepository.delete(movementId);
        if (deleted) log.info("Deleted movement {}", movementId);
        else log.warn("Delete for movement {} affected zero rows", movementId);
        return deleted;
    }

    /**
     * Closes a movement and settles its pieces.
     *
     * @param restore whether the piece that set out is put back with whoever sent it. A refusal comes
     *                from the far end and settles the whole journey, so it does. Calling off decides by
     *                where the piece is and what the caller chose: it ends the plan, not the post.
     */
    private ItemMovement close(ItemMovement movement, MovementState state, @Nullable String reason, boolean restore) {
        if (restore) {
            restoreOutgoingItem(movement);
        } else {
            log.info(
                    "Movement {} was closed as {} and item {} stays where it is",
                    movement.id(),
                    state,
                    movement.outgoingItemId());
        }
        settleInTransit(movementRepository.findById(movement.id()).orElseThrow());
        movementRepository.close(movement.id(), state, reason);
        log.info("Movement {} closed as {} ({})", movement.id(), state, reason);
        return movementRepository.findById(movement.id()).orElseThrow();
    }

    /**
     * Puts the outgoing item back where it was before the movement started.
     *
     * <p>That place follows from the purpose rather than needing to be remembered: a movement with a
     * member is one the member's own gear set out on, so it goes back to them, and one without a
     * member set out from a store, so it goes back to the store it rests in.
     *
     * <p>A report that the item is gone has nowhere to put it back: it was missing before the report and it
     * is missing after, whether the owner sent a replacement or refused one. The loss is recorded either way.
     * The same holds for a piece reported missing while an ordinary movement was under way: it stays missing
     * on whoever's record it is, and the movement closes all the same, since only finding it ends a loss.
     */
    private void restoreOutgoingItem(ItemMovement movement) {
        if (movement.outgoingItemId() == null || movement.lostReport()) return;
        if (isMissing(movement.outgoingItemId())) {
            log.info(
                    "Movement {} closes while its item {} is reported missing, so the item stays missing",
                    movement.id(),
                    movement.outgoingItemId());
            return;
        }
        if (movement.memberId() != null) {
            custodyService.applyStepCustody(
                    movement.outgoingItemId(), ItemCustody.WITH_MEMBER, movement.memberId(), null);
        } else {
            custodyService.takeBack(
                    movement.outgoingItemId(), ItemCustodyService.Allowance.walking(movement.id(), false));
        }
    }

    /** Whether a piece is out on a loan to a member or a guest, which no movement may set out with. */
    private boolean isOnLoan(int itemId) {
        return inventoryRepository
                .findItemById(itemId)
                .filter(item -> item.custody() == ItemCustody.ON_LOAN)
                .isPresent();
    }

    /** Whether a piece is reported missing, which no closing movement may write over. */
    private boolean isMissing(int itemId) {
        return inventoryRepository
                .findItemById(itemId)
                .filter(item -> item.custody() == ItemCustody.LOST || item.lostAt() != null)
                .isPresent();
    }

    /**
     * Removes the piece that has gone back to a body Ember cannot see.
     *
     * <p>Gear that left for an owner on this instance stays on the books: the owner still has a row
     * for it and may send it here again. Gear that went back to a body outside Ember is gone in
     * every sense that matters here. Nobody can identify it again, nothing will name it, and it
     * will not come back. Keeping the row would fill the inventory with pieces that concern nobody,
     * and every list, count and check would have to learn to ignore them.
     *
     * <p>Only the piece that left, and only where something arrived to replace it. A return leaves
     * the row alone, because a return is the whole point of the movement and the station may want to
     * read afterwards what it sent away.
     */
    private void dropGearGoneForGood(ItemMovement movement) {
        if (movement.purpose() != MovementPurpose.EXCHANGE) return;
        Integer gone = movement.outgoingItemId();
        if (gone == null || owningCluster(movement) != null) return;

        inventoryRepository
                .findItemById(gone)
                .filter(item -> item.ownerKind() == ItemOwner.CLUSTER)
                .ifPresent(item -> {
                    inventoryRepository.deleteItem(item.id());
                    log.info(
                            "Item {} left movement {} for an owner outside Ember and was removed from the inventory",
                            item.id(),
                            movement.id());
                });
    }

    /**
     * Settles anything still in the post when a movement ends.
     *
     * <p>An item pointing at a finished movement while claiming to be between two parties is a state
     * nobody can act on, and it is the state a chain without the owner's steps would otherwise leave
     * behind. It settles with its owner, which is the last thing anybody honestly knows about it: the
     * station posted it, never got it back, and is not the one holding it. Every piece the movement carries
     * settles, the further pieces of a dispatch with the one it names.
     *
     * @param movement the movement as it stands at the moment it ends
     */
    private void settleInTransit(ItemMovement movement) {
        for (StepSubject subject : StepSubject.values()) {
            List<Integer> pieces = new ArrayList<>(carried(movement.id(), subject));
            Integer named = movement.itemFor(subject);
            if (named != null) pieces.add(named);
            for (int itemId : pieces) {
                inventoryRepository
                        .findItemById(itemId)
                        .filter(item -> item.custody() == ItemCustody.IN_TRANSIT)
                        .ifPresent(
                                item -> custodyService.applyStepCustody(item.id(), ItemCustody.WITH_OWNER, null, null));
            }
        }
    }

    /**
     * The party a movement is now waiting on, or {@code null} once the chain has ended. It is what
     * decides who hears about the step that was just walked.
     */
    private StepActor actorOfCurrentStep(ItemMovement movement) {
        MovementFlowStep step = currentStep(movement);
        return step != null ? step.actor() : null;
    }

    private String inventoryName(@Nullable Integer inventoryId) {
        if (inventoryId == null) return "";
        return inventoryRepository.findById(inventoryId).map(Inventory::name).orElse("");
    }

    private ItemMovement requireOpen(int movementId) {
        ItemMovement movement =
                movementRepository.findById(movementId).orElseThrow(InventoryRefusal.MOVEMENT_NOT_HERE_TO_WALK::raise);
        if (movement.state().closed()) {
            throw InventoryRefusal.MOVEMENT_ALREADY_CLOSED.raise();
        }
        if (movement.flowId() == null) {
            throw InventoryRefusal.MOVEMENT_FLOW_GONE.raise();
        }
        return movement;
    }

    private MovementFlowStep currentStep(ItemMovement movement) {
        if (movement.currentStepId() == null || movement.flowId() == null) return null;
        return flowService.findAllSteps(movement.flowId()).stream()
                .filter(s -> s.id() == movement.currentStepId())
                .findFirst()
                .orElse(null);
    }

    private MovementFlowStep nextStepAfter(ItemMovement movement, int position) {
        return walkable(flowService.findActiveSteps(movement.flowId()), movement.lostReport()).stream()
                .filter(s -> s.position() > position)
                .findFirst()
                .orElse(null);
    }

    /**
     * The steps this movement actually walks.
     *
     * <p>An exchange normally walks two legs: the old item back to the owner, the new one out. A report that
     * the old item is gone has nothing to walk back, so the steps about the outgoing item are not steps
     * somebody skipped, they are steps that could never happen. They are left out of the chain entirely
     * rather than waiting for an acknowledgement nobody can honestly give.
     *
     * <p>The first step is the exception, because it is the announcement rather than part of either leg: it
     * is the act of raising the movement, and raising it is exactly what the station has just done.
     *
     * @param steps      the flow's active steps in order
     * @param lostReport whether the outgoing item is missing rather than coming back
     * @return the steps to walk, in order
     */
    private List<MovementFlowStep> walkable(List<MovementFlowStep> steps, boolean lostReport) {
        if (!lostReport || steps.isEmpty()) return steps;
        MovementFlowStep announcement = steps.getFirst();
        return steps.stream()
                .filter(s -> s.id() == announcement.id() || s.subject() != StepSubject.OUTGOING)
                .toList();
    }

    /**
     * Checks that it is the caller's turn and reports how the acknowledgement should be recorded.
     *
     * <p>Confirmed means the party the step belongs to said so itself, so it follows from who
     * pressed the button and never from whether the item names a body above the station. Reading it
     * off the item would stamp an owner's confirmation on a click the station made, which is the one
     * thing this distinction exists to prevent.
     *
     * <p>Nobody signs in on the owner's side yet, so every owner step is covered by the station and
     * asserted. The day a cluster's people can act, they arrive here carrying owner rights and the
     * same steps start reading as confirmed with nothing else changing.
     */
    private AckKind requireTurn(ItemMovement movement, MovementFlowStep step, Actor actor) {
        if (!mayAct(movement, step, actor)) {
            throw InventoryRefusal.MOVEMENT_STEP_NOT_YOUR_TURN.raise();
        }
        return step.actor() == StepActor.OWNER && !actor.ownerRights() ? AckKind.ASSERTED : AckKind.CONFIRMED;
    }

    /**
     * Whether this caller may press this step.
     *
     * <p>The one place that decides it, so the button the screen draws and the answer the service gives
     * cannot disagree.
     *
     * <p>An owner's step is the owner's. The station covers it only where the owner cannot answer at all,
     * which is when the gear belongs to a body that does not run here: then the station stands in and the
     * record shows it asserted rather than confirmed. When the owner is a cluster on this instance it can
     * answer for itself, and the station waiting is the whole point of the step.
     *
     * @param movement the movement
     * @param step     the step in question
     * @param actor    who is asking
     * @return whether they may press it
     */
    public boolean mayAct(ItemMovement movement, MovementFlowStep step, Actor actor) {
        return switch (step.actor()) {
            case MEMBER ->
                movement.memberId() != null
                        && (movement.memberId() == actor.memberId() || (actor.stationRights() && opensTheChain(step)));
            case STATION -> actor.stationRights();
            case OWNER -> actor.ownerRights() || (actor.stationRights() && owningCluster(movement) == null);
        };
    }

    /**
     * Whether this is the step a chain opens with.
     *
     * <p>What it decides is the one thing a station may do in a member's name. Raising the movement is
     * routine and often literal: somebody says at the station that their jacket no longer fits, and
     * the manager writes it down. Saying that they have received something is not that. It is the
     * confirmation the whole chain exists to collect, and a station ticking it for them turns a
     * receipt into a claim.
     *
     * <p>A member who will not answer does not freeze the chain: the step can be forced, with a note,
     * and the record then shows forced rather than confirmed.
     */
    private boolean opensTheChain(MovementFlowStep step) {
        return flowService.findActiveSteps(step.flowId()).stream()
                .findFirst()
                .filter(first -> first.id() == step.id())
                .isPresent();
    }

    /**
     * Whether the body that owns this movement's gear can answer for itself here.
     *
     * <p>What it decides is who names an arriving piece. An owner on this instance names what it
     * sends, and a second row written by the station for the same piece would be one thing with two
     * records. An owner outside Ember names nothing, so the station writes down what turned up.
     *
     * @param movement the movement
     * @return whether the owner is reachable on this instance
     */
    public boolean ownerAnswersHere(ItemMovement movement) {
        return owningCluster(movement) != null;
    }

    /**
     * Who owns a replacement piece written down at the end of this movement.
     *
     * <p>The inventory answers first, because its type is the explicit statement about whose gear
     * it holds: internal gear is the station's and external gear is the body's above it, whatever
     * the piece that left had written on it. That matters exactly when the two disagree, which is
     * the state an inventory switched after its items were created used to leave behind: a
     * replacement inheriting the stale owner was refused by the very inventory it was coming home
     * to. Only a mixed inventory has no opinion, and there the piece that left answers, because a
     * replacement belongs to whoever owned what it replaces.
     *
     * @param movement the movement
     * @return the owner its replacement is recorded under
     */
    public ItemOwner ownerOf(ItemMovement movement) {
        return targeting.ownerOfArrival(movement);
    }

    /**
     * The cluster a movement's gear belongs to, when that cluster is in a position to answer for it.
     *
     * <p>Read off the item rather than off the movement, because ownership lives on the item.
     *
     * <p>Two things have to hold, and leaving either out strands the movement. A body that does not run
     * on this instance has nobody to press its steps, which has always been true. A body that runs here
     * but keeps no gear here has nobody either: it has no store, no queue and no reason to look. In both
     * cases the station stands in and the record shows asserted. Answering with the cluster whenever one
     * merely exists locks the station out of a step that will then never be pressed by anybody.
     *
     * @param movement the movement
     * @return the owning cluster, or {@code null} when nobody on its side can answer here
     */
    private Integer owningCluster(ItemMovement movement) {
        if (movement.outgoingItemId() == null) return null;
        return inventoryRepository
                .findItemById(movement.outgoingItemId())
                .filter(item -> item.ownerKind() == ItemOwner.CLUSTER)
                .map(InventoryItem::ownerClusterId)
                .flatMap(clusterRepository::findById)
                .filter(Cluster::usesInventory)
                .map(Cluster::id)
                .orElse(null);
    }

    /**
     * The custody values a flow step may name. A step moves gear between parties, so it can put an
     * item with its owner, at a station, with a member or in the post, and nothing else: lending is
     * its own flow and losing something is not a step anybody takes.
     *
     * @param custody the custody a step wants to name
     * @return whether a step may name it
     */
    public static boolean legalStepCustody(ItemCustody custody) {
        return custody == ItemCustody.WITH_OWNER
                || custody == ItemCustody.AT_STATION
                || custody == ItemCustody.WITH_MEMBER
                || custody == ItemCustody.IN_TRANSIT;
    }

    /**
     * Whether a step is about the item that has not been named yet, which is how the caller knows to
     * ask for one.
     */
    public static boolean namesIncomingItem(MovementFlowStep step) {
        return step.subject() == StepSubject.INCOMING && step.picksItem();
    }

    /**
     * Whether the arriving piece is one that was promised and whose chain has not reached the step that
     * sends it.
     *
     * <p>A promise is a plan: the piece is named so nothing else can claim it, and it stays where it is
     * until the step that moves it. Every step about it before that one is a decision rather than a
     * movement, so it is recorded and nothing is carried.
     *
     * @param movement the movement
     * @param step     the step being acknowledged
     * @return whether this step is about a piece that is named but not yet on its way
     */
    private boolean promisedButNotYetNamed(ItemMovement movement, MovementFlowStep step) {
        if (movement.incomingItemId() == null) return false;
        return stepsOf(movement).stream()
                .filter(ItemMovementService::namesIncomingItem)
                .anyMatch(naming -> naming.position() > step.position());
    }

    /**
     * The chain this movement would be started on today, and where it would stand on it.
     *
     * <p>A movement keeps the chain it was given when it set out, which is right while that answer
     * was right. Where it was not, the movement walks steps written for somebody else's gear and
     * there is otherwise no way back short of forcing it through or calling it off. This shows what
     * moving it over would come to, without moving anything.
     *
     * @param movementId the movement
     * @return the chain it belongs on and where it would stand
     * @throws RefusalResponse when the movement is not open, or no chain is bound for what it is
     */
    public RechainPlan planRechain(int movementId) {
        ItemMovement movement = openMovement(movementId);
        int belongsOn = chainItBelongsOn(movement);
        var steps = flowService.findActiveSteps(belongsOn);
        MovementFlowStep standing = movement.currentStepId() == null
                ? null
                : flowService.findStep(movement.currentStepId()).orElse(null);
        OptionalInt certain = sameMeaning(standing, steps);
        return new RechainPlan(
                movement.id(),
                movement.flowId(),
                nameOfChain(movement.flowId()),
                standing == null ? null : standing.label(),
                belongsOn,
                nameOfChain(belongsOn),
                movement.flowId() != null && movement.flowId() == belongsOn,
                IntStream.range(0, steps.size())
                        .mapToObj(index -> new RechainStep(
                                index,
                                steps.get(index).label(),
                                steps.get(index).actor(),
                                steps.get(index).subject(),
                                steps.get(index).custodyAfter(),
                                steps.get(index).picksItem()))
                        .toList(),
                certain.isPresent() ? certain.getAsInt() : null,
                certain.isPresent());
    }

    /**
     * Moves a movement onto the chain it belongs on, standing where the caller sets it to stand.
     *
     * <p>The step is named rather than worked out, for the same reason a chain put back asks: the
     * step a movement stood on and the steps of another chain do not line up on their own, and a
     * guess quietly puts somebody's gear a stage further on than it is.
     *
     * @param movementId    the movement
     * @param stepIndex     the step of the new chain it lands on, or {@code null} to take the one
     *                      that means what its own meant, which has to be the only one that does
     * @param actorMemberId who asked, which the entry its log gets names
     * @throws RefusalResponse when the movement is not open, when no chain is bound for what it
     *                         is, or when no step is named and none means the same
     */
    public void rechain(int movementId, @Nullable Integer stepIndex, @Nullable Integer actorMemberId) {
        ItemMovement movement = openMovement(movementId);
        int belongsOn = chainItBelongsOn(movement);
        var steps = flowService.findActiveSteps(belongsOn);
        if (steps.isEmpty()) throw InventoryRefusal.MOVEMENT_RECHAIN_FLOW_HAS_NO_STEPS.raise();

        MovementFlowStep standing = movement.currentStepId() == null
                ? null
                : flowService.findStep(movement.currentStepId()).orElse(null);
        Integer landing = stepIndex;
        if (landing == null) {
            OptionalInt certain = sameMeaning(standing, steps);
            if (certain.isEmpty()) {
                throw InventoryRefusal.MOVEMENT_RECHAIN_LANDING_NOT_CLEAR.raise();
            }
            landing = certain.getAsInt();
        }
        if (landing < 0 || landing >= steps.size()) {
            throw InventoryRefusal.MOVEMENT_RECHAIN_LANDING_OUT_OF_RANGE.raise();
        }

        MovementFlowStep lands = steps.get(landing);
        movementRepository.moveToFlow(movement.id(), belongsOn, lands.id());
        movementRepository.createLog(
                movement.id(),
                lands.id(),
                lands.label(),
                AckKind.CORRECTED,
                actorMemberId,
                standing == null
                        ? "Auf die passende Kette umgehängt, steht jetzt auf '%s'".formatted(lands.label())
                        : "Auf die passende Kette umgehängt, aus '%s' wurde '%s'"
                                .formatted(standing.label(), lands.label()));
        log.info(
                "Movement {} was moved from flow {} onto flow {}, standing on step {} ('{}')",
                movement.id(),
                movement.flowId(),
                belongsOn,
                lands.id(),
                lands.label());
        confirmReceiptsThatDoNotWait(movement.id());
    }

    /**
     * Writes a chain again from its preset, then confirms the receipts the chain does not wait for on the
     * movements it carried across.
     *
     * @param flowId        the chain to write again
     * @param actorMemberId who asked for it
     * @param chosen        where the movements the preset does not answer for are to land
     * @see MovementFlowService#restoreToPreset(int, Integer, List)
     */
    public void restoreChain(int flowId, Integer actorMemberId, List<MovementFlowService.ChosenLanding> chosen) {
        flowService.restoreToPreset(flowId, actorMemberId, chosen);
        for (var open : movementRepository.findOpenOnFlow(flowId)) {
            confirmReceiptsThatDoNotWait(open.id());
        }
    }

    private ItemMovement openMovement(int movementId) {
        ItemMovement movement = movementRepository
                .findById(movementId)
                .orElseThrow(InventoryRefusal.MOVEMENT_NOT_HERE_TO_RECHAIN::raise);
        if (movement.state() != MovementState.OPEN) {
            throw InventoryRefusal.MOVEMENT_FINISHED_BEFORE_RECHAIN.raise();
        }
        return movement;
    }

    /**
     * Which chain a movement would be started on if it were started now, worked out the same way
     * starting one works it out.
     */
    private int chainItBelongsOn(ItemMovement movement) {
        return targeting.of(movement).flowId();
    }

    private String nameOfChain(Integer flowId) {
        return flowId == null
                ? null
                : flowService.findFlow(flowId).map(MovementFlow::name).orElse(null);
    }

    /**
     * The one step of a chain that means what the step a movement stands on meant, if exactly one
     * does. Same piece and same place afterwards, which is the whole of what a step records about where
     * a movement stands.
     */
    private static OptionalInt sameMeaning(MovementFlowStep standing, List<MovementFlowStep> steps) {
        if (standing == null) return OptionalInt.empty();
        var candidates = IntStream.range(0, steps.size())
                .filter(index -> steps.get(index).subject() == standing.subject()
                        && steps.get(index).custodyAfter() == standing.custodyAfter())
                .boxed()
                .toList();
        return candidates.size() == 1 ? OptionalInt.of(candidates.getFirst()) : OptionalInt.empty();
    }

    /**
     * One step of the chain a movement would be moved onto.
     *
     * @param index        where it stands, counted from the front, which is what a landing names
     * @param label        what it shows
     * @param actor        whose turn it is on it
     * @param subject      which of the two pieces it is about
     * @param custodyAfter where that piece is once it has been walked
     * @param picksItem    whether it is the step that names the piece arriving
     */
    public record RechainStep(
            int index,
            String label,
            StepActor actor,
            StepSubject subject,
            ItemCustody custodyAfter,
            boolean picksItem) {}

    /**
     * What moving a movement onto the chain it belongs on would come to.
     *
     * @param movementId       the movement
     * @param currentFlowId    the chain it walks now
     * @param currentFlowName  what that chain is called
     * @param standingOn       the words of the step it stands on, or {@code null} where it stands on
     *                         none
     * @param targetFlowId     the chain it belongs on
     * @param targetFlowName   what that one is called
     * @param alreadyRight     whether the two are the same, in which case there is nothing to do
     * @param steps            the chain it belongs on, in the order it is walked
     * @param suggestedIndex   where it would stand when exactly one step means what its own means,
     *                         and {@code null} otherwise
     * @param certain          whether that answer was found, which decides whether anybody is asked
     */
    public record RechainPlan(
            int movementId,
            @Nullable Integer currentFlowId,
            @Nullable String currentFlowName,
            @Nullable String standingOn,
            int targetFlowId,
            @Nullable String targetFlowName,
            boolean alreadyRight,
            List<RechainStep> steps,
            @Nullable Integer suggestedIndex,
            boolean certain) {}
}
