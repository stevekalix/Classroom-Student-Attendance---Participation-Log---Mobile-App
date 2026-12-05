package com.classtrack.repository;

import com.classtrack.entity.LeaveRequest;
import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface LeaveRequestRepository
    extends JpaRepository<LeaveRequest, Long>, JpaSpecificationExecutor<LeaveRequest> {
  Optional<LeaveRequest> findByIdAndTeacherId(Long id, Long teacherId);

  @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  @Query(
      "select l from LeaveRequest l where l.student.id=:student and l.status='APPROVED'"
          + " and l.id<>:except and l.startDate<=:end and l.endDate>=:start")
  List<LeaveRequest> approvedOverlaps(Long student, Long except, LocalDate start, LocalDate end);
}
