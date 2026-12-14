package dev.gymmetry.repository;

import dev.gymmetry.domain.Member;
import dev.gymmetry.domain.Session;
import dev.gymmetry.domain.Trainer;
import dev.gymmetry.enums.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Persistence contract for session data; services depend on this, not on JDBC. */
public interface SessionRepository {
    Session save(Session s);
    void update(Session s);
    Session findById(int id);
    List<Session> findAll();
}
