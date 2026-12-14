package dev.gymmetry.config;

import dev.gymmetry.domain.Admin;
import dev.gymmetry.repository.*;
import dev.gymmetry.service.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Composition root: the only place that chooses concrete implementations.
 * Services depend on repository interfaces, so storage can be swapped without touching them.
 */
@Configuration
public class ApplicationConfig {

    // ---------- persistence ----------

    @Bean
    public MemberRepository memberRepository() {
        return new JdbcMemberRepository();
    }

    @Bean
    public TrainerRepository trainerRepository() {
        return new JdbcTrainerRepository();
    }

    @Bean
    public SessionRepository sessionRepository(MemberRepository members, TrainerRepository trainers) {
        return new JdbcSessionRepository(members, trainers);
    }

    @Bean
    public PaymentRepository paymentRepository(MemberRepository members) {
        return new JdbcPaymentRepository(members);
    }

    @Bean
    public AttendanceRepository attendanceRepository(MemberRepository members,
                                                     TrainerRepository trainers,
                                                     SessionRepository sessions) {
        return new JdbcAttendanceRepository(members, trainers, sessions);
    }

    @Bean
    public WaitlistRepository waitlistRepository(MemberRepository members, TrainerRepository trainers) {
        return new JdbcWaitlistRepository(members, trainers);
    }

    @Bean
    public Admin rootAdmin() {
        return new Admin(0, "Root Admin", "admin@gymmetry.dev");
    }

    @Bean
    public UserRepository userRepository(MemberRepository members, TrainerRepository trainers,
                                         Admin rootAdmin) {
        return new JdbcUserRepository(members, trainers, rootAdmin);
    }

    // ---------- services ----------

    @Bean
    public AuthService authService(UserRepository users) {
        return new AuthService(users);
    }

    @Bean
    public SlotCapacityPolicy slotCapacityPolicy() {
        return new SpecializationCapacityPolicy();
    }

    @Bean
    public MemberService memberService(MemberRepository members, AuthService auth) {
        return new MemberService(members, auth);
    }

    @Bean
    public TrainerService trainerService(TrainerRepository trainers, AuthService auth) {
        return new TrainerService(trainers, auth);
    }

    @Bean
    public PaymentService paymentService(PaymentRepository payments, MemberService members) {
        return new PaymentService(payments, members);
    }

    @Bean
    public AttendanceService attendanceService(AttendanceRepository attendance) {
        return new AttendanceService(attendance);
    }

    @Bean
    public ReportService reportService(PaymentRepository payments, SessionRepository sessions,
                                       MemberRepository members) {
        return new ReportService(payments, sessions, members);
    }

    @Bean
    public SlotAvailabilityService slotAvailabilityService(SessionRepository sessions,
                                                           WaitlistRepository waitlist,
                                                           TrainerService trainers,
                                                           SlotCapacityPolicy policy) {
        return new SlotAvailabilityService(sessions, waitlist, trainers, policy);
    }

    @Bean
    public WaitlistOfferService waitlistOfferService(WaitlistRepository waitlist,
                                                     SlotAvailabilityService slots) {
        return new WaitlistOfferService(waitlist, slots);
    }

    @Bean
    public SessionService sessionService(SessionRepository sessions, MemberService members,
                                         TrainerService trainers, SlotAvailabilityService slots,
                                         WaitlistOfferService offers, AttendanceService attendance) {
        return new SessionService(sessions, members, trainers, slots, offers, attendance);
    }

    @Bean
    public WaitlistService waitlistService(WaitlistRepository waitlist, MemberService members,
                                           TrainerService trainers, SessionService sessions,
                                           SlotAvailabilityService slots, WaitlistOfferService offers) {
        return new WaitlistService(waitlist, members, trainers, sessions, slots, offers);
    }
}
