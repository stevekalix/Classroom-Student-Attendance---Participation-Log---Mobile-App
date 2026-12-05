package com.classtrack.repository;

import com.classtrack.entity.ClassroomMembership;
import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface ClassroomMembershipRepository
    extends JpaRepository<ClassroomMembership, Long>,
        JpaSpecificationExecutor<ClassroomMembership> {
  Optional<ClassroomMembership> findByIdAndTeacherId(Long id, Long teacherId);

  List<ClassroomMembership> findByStudentIdAndEndDateIsNull(Long studentId);

  boolean existsByStudentIdAndClassroomIdAndStartDateLessThanEqualAndEndDateIsNull(
      Long studentId, Long classroomId, LocalDate date);
}
