package dev.gymmetry.service;

import dev.gymmetry.domain.AttendanceRecord;
import dev.gymmetry.domain.Session;
import dev.gymmetry.repository.AttendanceRepository;

import java.util.List;
import java.util.stream.Collectors;

/** Keeps attendance records in sync with session outcomes and answers attendance queries. */
public class AttendanceService {

    private final AttendanceRepository attendanceRepo;

    public AttendanceService(AttendanceRepository attendanceRepo) {
        this.attendanceRepo = attendanceRepo;
    }

    /** Idempotent: creates the attendance record for a completed session only once. */
    public void recordAttendance(Session s) {
        if (!attendanceRepo.existsBySession(s.getId())) {
            attendanceRepo.save(new AttendanceRecord(0, s.getMember(), s.getTrainer(), s));
        }
    }

    public void removeAttendance(int sessionId) {
        attendanceRepo.deleteBySession(sessionId);
    }

    public List<AttendanceRecord> getAttendanceForMember(int memberId) {
        return attendanceRepo.findAll().stream()
                .filter(a -> a.getMember().getId() == memberId)
                .collect(Collectors.toList());
    }

    public List<AttendanceRecord> getAllAttendance() {
        return attendanceRepo.findAll();
    }
}
