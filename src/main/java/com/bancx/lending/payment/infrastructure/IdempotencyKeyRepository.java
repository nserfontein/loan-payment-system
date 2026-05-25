package com.bancx.lending.payment.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyRecord, String> {}
