package dev.gymmetry.ui;

import dev.gymmetry.service.*;

/** The services the legacy console menus need, passed in as one parameter object. */
public record ConsoleServices(MemberService members, TrainerService trainers,
                              PaymentService payments, SessionService sessions,
                              AttendanceService attendance, SlotAvailabilityService slots,
                              ReportService reports, AuthService auth) {}
