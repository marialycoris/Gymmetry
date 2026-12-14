package dev.gymmetry.service;

import dev.gymmetry.domain.Admin;
import dev.gymmetry.domain.Member;
import dev.gymmetry.domain.Session;
import dev.gymmetry.domain.Trainer;
import dev.gymmetry.enums.SessionStatus;
import dev.gymmetry.enums.TrainerSessionStatus;
import dev.gymmetry.exception.MembershipExpiredException;
import dev.gymmetry.exception.SessionNotFoundException;
import dev.gymmetry.repository.SessionRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Session lifecycle: booking, trainer responses, member reschedule/cancel,
 * admin reassignment/overrides, and the deadline sweep.
 */
public class SessionService {

    private final SessionRepository sessionRepo;
    private final MemberService memberService;
    private final TrainerService trainerService;
    private final SlotAvailabilityService slots;
    private final WaitlistOfferService offers;
    private final AttendanceService attendanceService;

    public SessionService(SessionRepository sessionRepo, MemberService memberService,
                          TrainerService trainerService, SlotAvailabilityService slots,
                          WaitlistOfferService offers, AttendanceService attendanceService) {
        this.sessionRepo = sessionRepo;
        this.memberService = memberService;
        this.trainerService = trainerService;
        this.slots = slots;
        this.offers = offers;
        this.attendanceService = attendanceService;
    }

    // ============================================================
    // BOOKING AND QUERIES
    // ============================================================

    public Session requestSession(int memberId, int trainerId, LocalDateTime when) {
        return book(memberId, trainerId, when, true);
    }

    /** Books the slot that a waitlist offer was already holding, so held offers aren't counted twice. */
    public Session bookFromOffer(int memberId, int trainerId, LocalDateTime when) {
        return book(memberId, trainerId, when, false);
    }

    private Session book(int memberId, int trainerId, LocalDateTime when, boolean reserveOffers) {
        Member member = memberService.findMember(memberId);
        Trainer trainer = trainerService.findTrainer(trainerId);

        member.refreshStatus();
        if (!member.isMembershipValid()) {
            throw new MembershipExpiredException(memberId, member.getExpiryDate());
        }

        if (slots.memberHasConflict(member, when)) {
            throw new IllegalStateException("Member already has a session at that time");
        }
        slots.requireSlotCapacity(trainer, when, -1, reserveOffers);

        Session s = new Session(0, member, trainer, when);
        return sessionRepo.save(s);
    }

    public Session findSession(int id) {
        Session s = sessionRepo.findById(id);
        if (s == null) throw new SessionNotFoundException(id);
        return s;
    }

    public List<Session> getAllSessions() {
        return sessionRepo.findAll();
    }

    public List<Session> getSessionsForMember(int memberId) {
        return sessionRepo.findAll().stream()
                .filter(s -> s.getMember().getId() == memberId)
                .collect(Collectors.toList());
    }

    public List<Session> getSessionsForTrainer(int trainerId) {
        return sessionRepo.findAll().stream()
                .filter(s -> s.getTrainer().getId() == trainerId)
                .filter(s -> s.getStatus() != SessionStatus.REASSIGN_PENDING)
                .collect(Collectors.toList());
    }

    public List<Session> getSessionsByStatus(SessionStatus status) {
        return sessionRepo.findAll().stream()
                .filter(s -> s.getStatus() == status)
                .collect(Collectors.toList());
    }

    // ============================================================
    // TRAINER ACTIONS
    // ============================================================

    public void trainerAccept(int sessionId, Trainer trainer) {
        Session s = findSession(sessionId);
        requireOwnership(s, trainer);
        s.accept();
        sessionRepo.update(s);
    }

    public void trainerDecline(int sessionId, Trainer trainer, String reason) {
        Session s = findSession(sessionId);
        requireOwnership(s, trainer);
        Trainer slotTrainer = s.getTrainer();
        LocalDateTime slotTime = s.getScheduledAt();
        s.decline(reason);
        sessionRepo.update(s);
        offers.offerNextForSlot(slotTrainer.getId(), slotTime);
    }

    public void trainerMarkPresent(int sessionId, Trainer trainer) {
        trainerMarkPresent(sessionId, trainer, null);
    }

    public void trainerMarkPresent(int sessionId, Trainer trainer, String note) {
        Session s = findSession(sessionId);
        requireOwnership(s, trainer);
        s.markMemberPresent(note);
        sessionRepo.update(s);
        attendanceService.recordAttendance(s);
    }

    public void trainerMarkNoShow(int sessionId, Trainer trainer) {
        Session s = findSession(sessionId);
        requireOwnership(s, trainer);
        s.markMemberNoShow();
        sessionRepo.update(s);
    }

    /** API flow: the trainer of the session accepts or declines a request (no login context). */
    public void respondToSession(int sessionId, boolean accept, String reason) {
        Session s = findSession(sessionId);
        Trainer slotTrainer = s.getTrainer();
        LocalDateTime slotTime = s.getScheduledAt();
        if (accept) s.accept();
        else s.decline(reason);
        sessionRepo.update(s);
        if (!accept) offers.offerNextForSlot(slotTrainer.getId(), slotTime);
    }

    /** API flow: the trainer of the session marks it completed with an optional note. */
    public void completeSession(int sessionId, String note) {
        Session s = findSession(sessionId);
        s.markMemberPresent(note);
        sessionRepo.update(s);
        attendanceService.recordAttendance(s);
    }

    public void markNoShow(int sessionId) {
        Session s = findSession(sessionId);
        s.markMemberNoShow();
        sessionRepo.update(s);
    }

    // ============================================================
    // MEMBER ACTIONS
    // ============================================================

    public void memberReschedule(int sessionId, Member member,
                                 LocalDateTime newTime, Trainer newTrainer) {
        Session s = findSession(sessionId);
        if (s.getMember().getId() != member.getId()) {
            throw new IllegalStateException("Not your session");
        }
        if (!memberCanEdit(s)) {
            throw new IllegalStateException("Cannot reschedule — less than 48h remain or session not editable");
        }
        if (newTime == null || newTrainer == null) {
            throw new IllegalArgumentException("New time and trainer required");
        }
        if (!newTime.isAfter(LocalDateTime.now().plusDays(2))) {
            throw new IllegalStateException("New time must be at least 48 hours away");
        }
        if (!trainerService.isTrainerActive(newTrainer)) {
            throw new IllegalStateException("That trainer is not available for booking");
        }
        if (slots.memberHasConflict(s.getMember(), newTime, s.getId())) {
            throw new IllegalStateException("Member already has a session at that time");
        }
        slots.requireSlotCapacity(newTrainer, newTime, s.getId());
        Trainer oldTrainer = s.getTrainer();
        LocalDateTime oldTime = s.getScheduledAt();
        s.reschedule(newTime, newTrainer);
        sessionRepo.update(s);
        offers.offerNextForSlot(oldTrainer.getId(), oldTime);
    }

    public void memberReschedule(int sessionId, int memberId,
                                 LocalDateTime newTime, int newTrainerId) {
        memberReschedule(sessionId, memberService.findMember(memberId), newTime,
                trainerService.findTrainer(newTrainerId));
    }

    public void memberCancel(int sessionId, Member member) {
        Session s = findSession(sessionId);
        if (s.getMember().getId() != member.getId()) {
            throw new IllegalStateException("Not your session");
        }
        if (!memberCanEdit(s)) {
            throw new IllegalStateException("Cannot cancel — less than 48h remain or session not editable");
        }
        Trainer slotTrainer = s.getTrainer();
        LocalDateTime slotTime = s.getScheduledAt();
        s.memberCancel();
        sessionRepo.update(s);
        offers.offerNextForSlot(slotTrainer.getId(), slotTime);
    }

    public void memberCancel(int sessionId, int memberId) {
        memberCancel(sessionId, memberService.findMember(memberId));
    }

    public void respondToReassignment(int sessionId, boolean accept) {
        Session s = findSession(sessionId);
        if (accept) s.confirmReassignment();
        else s.rejectReassignment();
        sessionRepo.update(s);
        if (!accept) offers.offerNextForSlot(s.getTrainer().getId(), s.getScheduledAt());
    }

    // ============================================================
    // ADMIN ACTIONS
    // ============================================================

    /** API flow: an admin reassigns a declined session to another trainer. */
    public void reassignSession(int sessionId, Trainer newTrainer) {
        Session s = findSession(sessionId);
        if (s.getStatus() != SessionStatus.DECLINED) {
            throw new IllegalStateException("Only declined sessions can be reassigned");
        }
        if (newTrainer == null) throw new IllegalArgumentException("New trainer required");
        if (s.getTrainer().getId() == newTrainer.getId()) {
            throw new IllegalStateException("Session is already assigned to this trainer");
        }
        slots.requireSlotCapacity(newTrainer, s.getScheduledAt(), s.getId());
        Trainer oldTrainer = s.getTrainer();
        LocalDateTime slotTime = s.getScheduledAt();
        s.proposeReassignment(newTrainer);
        sessionRepo.update(s);
        offers.offerNextForSlot(oldTrainer.getId(), slotTime);
    }

    public void adminMarkTrainerAbsent(int sessionId, Admin admin, String reason) {
        markTrainerAbsent(sessionId, reason);
    }

    public void markTrainerAbsent(int sessionId, String reason) {
        Session s = findSession(sessionId);
        Trainer slotTrainer = s.getTrainer();
        LocalDateTime slotTime = s.getScheduledAt();
        s.adminMarkTrainerAbsent(reason);
        sessionRepo.update(s);
        offers.offerNextForSlot(slotTrainer.getId(), slotTime);
    }

    public void adminCancel(int sessionId) {
        Session s = findSession(sessionId);
        Trainer slotTrainer = s.getTrainer();
        LocalDateTime slotTime = s.getScheduledAt();
        s.adminCancel();
        sessionRepo.update(s);
        offers.offerNextForSlot(slotTrainer.getId(), slotTime);
    }

    public void adminOverrideTrainerStatus(int sessionId, Admin admin,
                                           TrainerSessionStatus status,
                                           String reason) {
        Session s = findSession(sessionId);
        s.adminOverrideTrainerStatus(status, reason);
        sessionRepo.update(s);
    }

    public void overrideAttendance(int sessionId, SessionStatus outcome) {
        Session s = findSession(sessionId);
        s.adminOverrideAttendance(outcome);
        sessionRepo.update(s);

        if (outcome == SessionStatus.COMPLETED) {
            attendanceService.recordAttendance(s);
        } else {
            attendanceService.removeAttendance(s.getId());
        }
    }

    public int sweepMissedDeadlines() {
        int count = 0;
        for (Session s : sessionRepo.findAll()) {
            if (s.getStatus() == SessionStatus.SCHEDULED && s.isPastDeadline()) {
                s.markNotHeldByDeadline();
                sessionRepo.update(s);
                count++;
            }
        }
        return count;
    }

    // ============================================================
    // RULES
    // ============================================================

    private boolean memberCanEdit(Session s) {
        return (s.getStatus() == SessionStatus.REQUESTED
                || s.getStatus() == SessionStatus.SCHEDULED
                || s.getStatus() == SessionStatus.DECLINED)
                && LocalDateTime.now().plusDays(2).isBefore(s.getScheduledAt());
    }

    private void requireOwnership(Session s, Trainer trainer) {
        if (s.getTrainer().getId() != trainer.getId()) {
            throw new IllegalStateException("This session is not assigned to you");
        }
    }
}
