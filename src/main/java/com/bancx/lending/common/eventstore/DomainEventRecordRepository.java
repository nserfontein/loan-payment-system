package com.bancx.lending.common.eventstore;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DomainEventRecordRepository extends JpaRepository<DomainEventRecord, String> {

  @Query(
      "SELECT COALESCE(MAX(e.sequenceNumber), -1) FROM DomainEventRecord e WHERE e.aggregateId = :aggregateId")
  long maxSequenceFor(@Param("aggregateId") String aggregateId);

  List<DomainEventRecord> findByAggregateIdOrderBySequenceNumberAsc(String aggregateId);
}
