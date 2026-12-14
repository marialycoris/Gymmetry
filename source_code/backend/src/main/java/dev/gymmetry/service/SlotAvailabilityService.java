package dev.gymmetry.service;

import dev.gymmetry.domain.Member;
import dev.gymmetry.domain.Trainer;
import dev.gymmetry.enums.SessionStatus;
import dev.gymmetry.enums.WaitlistStatus;
import dev.gymmetry.repository.SessionRepository;
import dev.gymmetry.repository.WaitlistRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Answers "is this slot free?": capacity checks, open slots, member scheduling conflicts,
 * and alternative suggestions. Capacity rules come from an injected {@link SlotCapacityPolicy}.
 */
public class SlotAvailabilityService {

    public static final List<LocalTime> BOOKING_SLOTS = List.of(
            LocalTime.of(6, 0), LocalTime.of(8, 0), LocalTime.of(10, 0),
            LocalTime.of(16, 0), LocalTime.of(18, 0), LocalTime.of(20, 0));

    public record SlotAvailability(LocalTime time, boolean available, int capacity,
                                   int booked, int remaining) {}

    public record AlternativeSlot(int trainerId, String trainerName, String specialty,
                                  LocalDate date, LocalTime time, String kind) {}

    private final SessionRepository sessionRepo;
    private final WaitlistRepository waitlistRepo;
    private final TrainerService trainerService;
    private final SlotCapacityPolicy capacityPolicy;

    public SlotAvailabilityService(SessionRepository sessionRepo, WaitlistRepository waitlistRepo,
                                   TrainerService trainerService, SlotCapacityPolicy capacityPolicy) {
        this.sessionRepo = sessionRepo;
        this.waitlistRepo = waitlistRepo;
        this.trainerService = trainerService;
        this.capacityPolicy = capacityPolicy;
    }

    // ---------- queries used by controllers ----------

    public boolean isSlotAvailable(int trainerId, LocalDateTime when) {
        Trainer trainer = trainerService.findTrainer(trainerId);
        return hasSlotCapacity(trainer, when, -1, true);
    }

    public List<Trainer> getAvailableTrainers(LocalDateTime when) {
        return trainerService.getAllTrainers().stream()
                .filter(t -> hasSlotCapacity(t, when, -1, true))
                .collect(Collectors.toList());
    }

    public List<SlotAvailability> getOpenSlots(int trainerId, LocalDate date) {
        Trainer trainer = trainerService.findTrainer(trainerId);
        LocalDateTime now = LocalDateTime.now();
        List<SlotAvailability> slots = new ArrayList<>();
        for (LocalTime time : BOOKING_SLOTS) {
            LocalDateTime when = date.atTime(time);
            int capacity = capacityPolicy.capacityFor(trainer);
            int booked = (int) occupiedSlots(trainerId, when, -1, true);
            slots.add(new SlotAvailability(time, when.isAfter(now) && booked < capacity,
                    capacity, booked, Math.max(0, capacity - booked)));
        }
        return slots;
    }

    public List<AlternativeSlot> getAlternatives(int trainerId, LocalDate date, LocalTime time) {
        Trainer requested = trainerService.findTrainer(trainerId);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime requestedWhen = date.atTime(time);
        List<AlternativeSlot> result = new ArrayList<>();

        for (LocalTime slot : BOOKING_SLOTS) {
            if (slot.equals(time)) continue;
            LocalDateTime when = date.atTime(slot);
            if (when.isAfter(now) && isSlotAvailable(trainerId, when)) {
                result.add(alternative(requested, date, slot, "SAME_TRAINER"));
            }
        }
        for (Trainer t : trainerService.getAllTrainers()) {
            if (t.getId() == trainerId || !trainerService.isTrainerActive(t)) continue;
            if (requestedWhen.isAfter(now) && isSlotAvailable(t.getId(), requestedWhen)) {
                result.add(alternative(t, date, time, "OTHER_TRAINER"));
            }
        }
        for (Trainer t : trainerService.getAllTrainers()) {
            if (t.getId() == trainerId || !trainerService.isTrainerActive(t)) continue;
            for (LocalTime slot : BOOKING_SLOTS) {
                if (slot.equals(time)) continue;
                LocalDateTime when = date.atTime(slot);
                if (when.isAfter(now) && isSlotAvailable(t.getId(), when)) {
                    result.add(alternative(t, date, slot, "OTHER_TRAINER"));
                }
            }
        }
        return result.stream().limit(8).toList();
    }

    // ---------- rules used by the booking and waitlist services ----------

    public int capacityOf(Trainer trainer) {
        return capacityPolicy.capacityFor(trainer);
    }

    public int occupied(int trainerId, LocalDateTime when) {
        return (int) occupiedSlots(trainerId, when, -1, true);
    }

    public boolean memberHasConflict(Member m, LocalDateTime when) {
        return memberHasConflict(m, when, -1);
    }

    public boolean memberHasConflict(Member m, LocalDateTime when, int excludeSessionId) {
        return sessionRepo.findAll().stream().anyMatch(s ->
                s.getMember().getId() == m.getId()
                        && s.getId() != excludeSessionId
                        && s.getScheduledAt().equals(when)
                        && isActive(s.getStatus()));
    }

    public void requireSlotCapacity(Trainer trainer, LocalDateTime when, int excludeSessionId) {
        requireSlotCapacity(trainer, when, excludeSessionId, true);
    }

    public void requireSlotCapacity(Trainer trainer, LocalDateTime when, int excludeSessionId,
                                    boolean reserveOffers) {
        if (hasSlotCapacity(trainer, when, excludeSessionId, reserveOffers)) return;
        String specialty = trainer.getPrimarySpecialty();
        String label = specialty.isEmpty() ? "this trainer" : specialty;
        throw new IllegalStateException("This time slot is fully booked for " + label
                + ". Join the waitlist to get the next opening.");
    }

    // ---------- internals ----------

    private boolean hasSlotCapacity(Trainer trainer, LocalDateTime when, int excludeSessionId,
                                    boolean reserveOffers) {
        return occupiedSlots(trainer.getId(), when, excludeSessionId, reserveOffers)
                < capacityPolicy.capacityFor(trainer);
    }

    private long occupiedSlots(int trainerId, LocalDateTime when, int excludeSessionId,
                               boolean includeOffers) {
        long sessions = activeSessionsForSlot(trainerId, when, excludeSessionId);
        return includeOffers ? sessions + activeOffersForSlot(trainerId, when) : sessions;
    }

    private long activeSessionsForSlot(int trainerId, LocalDateTime when, int excludeSessionId) {
        return sessionRepo.findAll().stream()
                .filter(s -> s.getId() != excludeSessionId)
                .filter(s -> s.getTrainer().getId() == trainerId)
                .filter(s -> s.getScheduledAt().equals(when))
                .filter(s -> isActive(s.getStatus()))
                .count();
    }

    private long activeOffersForSlot(int trainerId, LocalDateTime when) {
        return waitlistRepo.findActiveBySlot(trainerId, when).stream()
                .filter(e -> e.getStatus() == WaitlistStatus.OFFERED && !e.isOfferExpired())
                .count();
    }

    /** A session holds a slot while it is requested, awaiting reassignment, or scheduled. */
    private boolean isActive(SessionStatus status) {
        return status == SessionStatus.REQUESTED
                || status == SessionStatus.REASSIGN_PENDING
                || status == SessionStatus.SCHEDULED;
    }

    private AlternativeSlot alternative(Trainer trainer, LocalDate date, LocalTime time, String kind) {
        return new AlternativeSlot(trainer.getId(), trainer.getName(),
                trainer.getPrimarySpecialty(), date, time, kind);
    }
}
