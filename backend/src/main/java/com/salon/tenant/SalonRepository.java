package com.salon.tenant;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SalonRepository extends JpaRepository<Salon, UUID> {
}
