package dev.gymmetry.service;

import dev.gymmetry.domain.Trainer;

/**
 * Decides how many members a trainer can take in one booking slot.
 * New capacity rules are added by writing a new implementation, not by editing the services.
 */
public interface SlotCapacityPolicy {
    int capacityFor(Trainer trainer);
}
