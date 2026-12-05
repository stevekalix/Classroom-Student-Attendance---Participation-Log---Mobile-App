package com.classtrack.repository;

import com.classtrack.entity.AttendanceSession;
import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface AttendanceSessionRepository
    extends JpaRepository<AttendanceSession, Long>, JpaSpecificationExecutor<AttendanceSession> {
  Optional<AttendanceSession> findByIdAndTeacherId(Long id, Long teacherId);

  Optional<AttendanceSession> findByClassroomIdAndSessionDateAndPeriod(
      Long id, LocalDate date, String period);
}
