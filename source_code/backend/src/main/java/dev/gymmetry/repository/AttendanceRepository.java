package dev.gymmetry.repository;

import dev.gymmetry.domain.AttendanceRecord;
import dev.gymmetry.domain.Member;
import dev.gymmetry.domain.Session;
import dev.gymmetry.domain.Trainer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Persistence contract for attendance data; services depend on this, not on JDBC. */
public interface AttendanceRepository {
    void save(AttendanceRecord a);
    List<AttendanceRecord> findAll();
    AttendanceRecord findBySession(int sessionId);
    boolean existsBySession(int sessionId);
    void deleteBySession(int sessionId);
}
