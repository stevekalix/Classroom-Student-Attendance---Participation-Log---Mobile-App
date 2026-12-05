package com.classtrack.service;

import static com.classtrack.service.AcademicAccess.require;

import com.classtrack.dto.request.AcademicRequests.MembershipInput;
import com.classtrack.dto.response.StudentResponse;
import com.classtrack.entity.*;
import com.classtrack.mapper.StudentMapper;
import com.classtrack.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class StudentLifecycleService {
  private final AcademicAccess access;
  private final StudentRepository students;
  private final ClassroomService classrooms;

  public StudentResponse restore(Long id) {
    var s = access.lockStudent(id);
    if (s.isActive()) return StudentMapper.toResponse(s, "UNMARKED");
    require(
        !students.existsByTeacherIdAndRollIdAndIdNot(access.teacherId(), s.getRollId(), id),
        "Roll number already in use");
    require(
        s.getClassroom() == null || s.getClassroom().isActive(),
        "Restore or change the archived classroom before restoring this student");
    s.setActive(true);
    if (s.getClassroom() != null)
      classrooms.transfer(
          s.getClassroom().getId(), new MembershipInput(id, com.classtrack.util.DateUtils.today()));
    return StudentMapper.toResponse(students.saveAndFlush(s), "UNMARKED");
  }
}
