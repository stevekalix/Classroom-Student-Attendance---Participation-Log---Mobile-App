package com.classtrack.repository;

import com.classtrack.entity.Attendance;
import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendanceRepository
    extends JpaRepository<Attendance, Long>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<Attendance> {
  @org.springframework.data.jpa.repository.Query(
      "select a from Attendance a where a.student.id=:id and a.attendanceDate=:date and a.session"
          + " is null")
  Optional<Attendance> findByStudentIdAndAttendanceDate(Long id, LocalDate date);

  List<Attendance> findByStudentIdOrderByAttendanceDateDesc(Long id);

  @org.springframework.data.jpa.repository.Query(
      "select a from Attendance a where a.student.teacher.id=:teacherId and a.attendanceDate=:date"
          + " and a.student.isActive=true and a.session is null")
  List<Attendance> findByStudentTeacherIdAndAttendanceDateAndStudentIsActiveTrue(
      Long teacherId, LocalDate date);

  Optional<Attendance> findByIdAndStudentTeacherId(Long id, Long teacherId);

  Optional<Attendance> findByStudentIdAndSessionId(Long studentId, Long sessionId);
}
