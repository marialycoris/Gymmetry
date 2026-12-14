package dev.gymmetry.repository;

import dev.gymmetry.domain.*;
import dev.gymmetry.enums.PaymentMethod;
import dev.gymmetry.enums.PaymentStatus;
import java.util.ArrayList;
import java.util.List;

/** Persistence contract for payment data; services depend on this, not on JDBC. */
public interface PaymentRepository {
    void save(Payment p);
    List<Payment> findAll();
    List<Payment> findByMember(int memberId);
}
