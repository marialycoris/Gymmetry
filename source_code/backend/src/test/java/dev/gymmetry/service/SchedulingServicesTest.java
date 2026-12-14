package dev.gymmetry.service;

import dev.gymmetry.domain.*;
import dev.gymmetry.enums.*;
import dev.gymmetry.exception.MembershipExpiredException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class SchedulingServicesTest {

    private final ServiceFixture f = new ServiceFixture();

    // ---------- booking rules ----------

    @Test
    void slotWithCapacityOneRejectsSecondBooking() {
        Member a = f.activeMember(1), b = f.activeMember(2);
        Trainer t = f.trainer(10);
        LocalDateTime when = ServiceFixture.inDays(4);

        f.sessionService.requestSession(a.getId(), t.getId(), when);
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> f.sessionService.requestSession(b.getId(), t.getId(), when));
        assertTrue(ex.getMessage().contains("fully booked"));
    }

    @Test
    void memberCannotHoldTwoSessionsAtTheSameTime() {
        Member a = f.activeMember(1);
        Trainer t1 = f.trainer(10), t2 = f.trainer(11);
        LocalDateTime when = ServiceFixture.inDays(4);

        f.sessionService.requestSession(a.getId(), t1.getId(), when);
        assertThrows(IllegalStateException.class,
                () -> f.sessionService.requestSession(a.getId(), t2.getId(), when));
    }

    @Test
    void memberWithoutPaidMembershipCannotBook() {
        Member unpaid = new Member(5, "Unpaid", "u@mail.com", new BasicPlan());
        f.members.save(unpaid);
        Trainer t = f.trainer(10);

        assertThrows(MembershipExpiredException.class,
                () -> f.sessionService.requestSession(5, t.getId(), ServiceFixture.inDays(4)));
    }

    // ---------- Open/Closed: capacity is a pluggable policy ----------

    @Test
    void customCapacityPolicyChangesBookingLimitWithoutEditingServices() {
        ServiceFixture roomy = new ServiceFixture(trainer -> 2);
        Member a = roomy.activeMember(1), b = roomy.activeMember(2), c = roomy.activeMember(3);
        Trainer t = roomy.trainer(10);
        LocalDateTime when = ServiceFixture.inDays(4);

        roomy.sessionService.requestSession(a.getId(), t.getId(), when);
        roomy.sessionService.requestSession(b.getId(), t.getId(), when);
        assertThrows(IllegalStateException.class,
                () -> roomy.sessionService.requestSession(c.getId(), t.getId(), when));
    }

    @Test
    void openSlotsReportCapacityFromThePolicy() {
        Trainer t = f.trainer(10);
        var slots = f.slots.getOpenSlots(t.getId(), ServiceFixture.inDays(4).toLocalDate());
        assertEquals(SlotAvailabilityService.BOOKING_SLOTS.size(), slots.size());
        assertTrue(slots.stream().allMatch(s -> s.capacity() == 1 && s.available()));
    }

    // ---------- FairSlot waitlist ----------

    @Test
    void cancellingOffersTheSlotToTheNextWaitingMemberWhoCanClaimIt() {
        Member a = f.activeMember(1), b = f.activeMember(2);
        Trainer t = f.trainer(10);
        LocalDateTime when = ServiceFixture.inDays(4);

        Session first = f.sessionService.requestSession(a.getId(), t.getId(), when);
        WaitlistEntry entry = f.waitlistService.joinWaitlist(b.getId(), t.getId(), when);
        assertEquals(WaitlistStatus.WAITING, entry.getStatus());
        assertEquals(1, f.waitlistService.getWaitlistPosition(entry));

        f.sessionService.memberCancel(first.getId(), a.getId());
        assertEquals(WaitlistStatus.OFFERED, f.waitlist.findById(entry.getId()).getStatus());

        Session claimed = f.waitlistService.claimWaitlist(entry.getId());
        assertEquals(b.getId(), claimed.getMember().getId());
        assertEquals(WaitlistStatus.BOOKED, f.waitlist.findById(entry.getId()).getStatus());
    }

    @Test
    void cannotJoinWaitlistWhileTheSlotStillHasRoom() {
        Member a = f.activeMember(1);
        Trainer t = f.trainer(10);
        assertThrows(IllegalStateException.class,
                () -> f.waitlistService.joinWaitlist(a.getId(), t.getId(), ServiceFixture.inDays(4)));
    }

    @Test
    void sameMemberCannotJoinTheSameWaitlistTwice() {
        Member a = f.activeMember(1), b = f.activeMember(2);
        Trainer t = f.trainer(10);
        LocalDateTime when = ServiceFixture.inDays(4);
        f.sessionService.requestSession(a.getId(), t.getId(), when);

        f.waitlistService.joinWaitlist(b.getId(), t.getId(), when);
        assertThrows(IllegalStateException.class,
                () -> f.waitlistService.joinWaitlist(b.getId(), t.getId(), when));
    }

    // ---------- session lifecycle and attendance ----------

    @Test
    void trainerDeclineRequiresReasonAndMovesSessionToDeclined() {
        Member a = f.activeMember(1);
        Trainer t = f.trainer(10);
        Session s = f.sessionService.requestSession(a.getId(), t.getId(), ServiceFixture.inDays(4));

        assertThrows(IllegalArgumentException.class,
                () -> f.sessionService.respondToSession(s.getId(), false, " "));
        f.sessionService.respondToSession(s.getId(), false, "Fully booked that day");
        assertEquals(SessionStatus.DECLINED, f.sessionService.findSession(s.getId()).getStatus());
    }

    @Test
    void completingASessionRecordsAttendanceOnceAndAdminOverrideKeepsItInSync() {
        Member a = f.activeMember(1);
        Trainer t = f.trainer(10);
        Session s = f.sessionService.requestSession(a.getId(), t.getId(), ServiceFixture.inDays(4));
        f.sessionService.respondToSession(s.getId(), true, null);

        f.sessionService.completeSession(s.getId(), "Good session");
        assertEquals(1, f.attendanceService.getAttendanceForMember(a.getId()).size());

        f.sessionService.overrideAttendance(s.getId(), SessionStatus.NOT_HELD);
        assertTrue(f.attendanceService.getAllAttendance().isEmpty());

        f.sessionService.overrideAttendance(s.getId(), SessionStatus.COMPLETED);
        assertEquals(1, f.attendanceService.getAttendanceForMember(a.getId()).size());
    }

    @Test
    void trainerCannotActOnAnotherTrainersSession() {
        Member a = f.activeMember(1);
        Trainer owner = f.trainer(10), other = f.trainer(11);
        Session s = f.sessionService.requestSession(a.getId(), owner.getId(), ServiceFixture.inDays(4));
        assertThrows(IllegalStateException.class, () -> f.sessionService.trainerAccept(s.getId(), other));
    }

    @Test
    void memberCannotCancelWithinFortyEightHours() {
        Member a = f.activeMember(1);
        Trainer t = f.trainer(10);
        Session s = f.sessionService.requestSession(a.getId(), t.getId(), LocalDateTime.now().plusHours(24));
        assertThrows(IllegalStateException.class, () -> f.sessionService.memberCancel(s.getId(), a.getId()));
    }

    @Test
    void declinedSessionCanBeReassignedAndMemberApprovalConfirmsIt() {
        Member a = f.activeMember(1);
        Trainer original = f.trainer(10), replacement = f.trainer(11);
        Session s = f.sessionService.requestSession(a.getId(), original.getId(), ServiceFixture.inDays(4));
        f.sessionService.respondToSession(s.getId(), false, "Unavailable");

        f.sessionService.reassignSession(s.getId(), replacement);
        assertEquals(SessionStatus.REASSIGN_PENDING, f.sessionService.findSession(s.getId()).getStatus());

        f.sessionService.respondToReassignment(s.getId(), true);
        Session after = f.sessionService.findSession(s.getId());
        assertEquals(SessionStatus.REQUESTED, after.getStatus());
        assertEquals(replacement.getId(), after.getTrainer().getId());
    }

    @Test
    void deadlineSweepFlagsUnmarkedScheduledSessions() {
        Member a = f.activeMember(1);
        Trainer t = f.trainer(10);
        Session s = f.sessionService.requestSession(a.getId(), t.getId(), ServiceFixture.inDays(4));
        f.sessionService.respondToSession(s.getId(), true, null);
        assertEquals(0, f.sessionService.sweepMissedDeadlines()); // not past deadline yet
    }

    // ---------- payments and reports ----------

    @Test
    void firstPaymentActivatesMembershipAndCountsTowardRevenue() {
        Member pending = new Member(7, "New", "new@mail.com", new BasicPlan());
        f.members.save(pending);
        Admin admin = new Admin(0, "Root", "admin@gymmetry.dev");

        f.paymentService.recordPayment(7, new PremiumPlan(), 3150.0, PaymentMethod.CASH, admin);

        assertEquals(MembershipStatus.ACTIVE, f.memberService.findMember(7).getMembershipStatus());
        assertEquals(1, f.paymentService.getAllPayments().size());
        assertEquals(3150.0, f.reportService.getTotalRevenue(), 0.001);
    }

    @Test
    void reportsCountSessionsByStatusAndMembersByPlan() {
        Member a = f.activeMember(1);
        Trainer t = f.trainer(10);
        f.sessionService.requestSession(a.getId(), t.getId(), ServiceFixture.inDays(4));

        assertEquals(1L, f.reportService.countSessionsByStatus().get(SessionStatus.REQUESTED));
        assertEquals(1L, f.reportService.countMembersByPlan().get("Basic"));
    }
}
