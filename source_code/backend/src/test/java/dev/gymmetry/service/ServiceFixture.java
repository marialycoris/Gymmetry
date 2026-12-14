package dev.gymmetry.service;

import dev.gymmetry.domain.*;
import dev.gymmetry.support.InMemoryRepositories;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Wires the real services to in-memory repositories, the same way ApplicationConfig does. */
class ServiceFixture {

    final InMemoryRepositories.Members members = new InMemoryRepositories.Members();
    final InMemoryRepositories.Trainers trainers = new InMemoryRepositories.Trainers();
    final InMemoryRepositories.Sessions sessions = new InMemoryRepositories.Sessions();
    final InMemoryRepositories.Payments payments = new InMemoryRepositories.Payments();
    final InMemoryRepositories.Attendance attendance = new InMemoryRepositories.Attendance();
    final InMemoryRepositories.Waitlist waitlist = new InMemoryRepositories.Waitlist();
    final InMemoryRepositories.Users users = new InMemoryRepositories.Users();

    final AuthService auth = new AuthService(users);
    final MemberService memberService = new MemberService(members, auth);
    final TrainerService trainerService = new TrainerService(trainers, auth);
    final PaymentService paymentService = new PaymentService(payments, memberService);
    final AttendanceService attendanceService = new AttendanceService(attendance);
    final ReportService reportService = new ReportService(payments, sessions, members);

    final SlotAvailabilityService slots;
    final WaitlistOfferService offers;
    final SessionService sessionService;
    final WaitlistService waitlistService;

    ServiceFixture() { this(new SpecializationCapacityPolicy()); }

    ServiceFixture(SlotCapacityPolicy policy) {
        slots = new SlotAvailabilityService(sessions, waitlist, trainerService, policy);
        offers = new WaitlistOfferService(waitlist, slots);
        sessionService = new SessionService(sessions, memberService, trainerService, slots, offers, attendanceService);
        waitlistService = new WaitlistService(waitlist, memberService, trainerService, sessionService, slots, offers);
    }

    Member activeMember(int id) {
        Member m = new Member(id, "Member " + id, "m" + id + "@mail.com", new BasicPlan());
        m.activate(LocalDate.now());
        members.save(m);
        return m;
    }

    Trainer trainer(int id) {
        Trainer t = new Trainer(id, "Trainer " + id, "t" + id + "@mail.com");
        trainers.save(t);
        return t;
    }

    /** A 10:00 slot several days away, so the 48-hour member rules are satisfied. */
    static LocalDateTime inDays(int days) {
        return LocalDate.now().plusDays(days).atTime(LocalTime.of(10, 0));
    }
}
