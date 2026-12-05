package com.classtrack.service;

import static com.classtrack.service.AcademicAccess.*;

import com.classtrack.dto.request.AcademicRequests.*;
import com.classtrack.dto.response.*;
import com.classtrack.entity.*;
import com.classtrack.mapper.AcademicMapper;
import com.classtrack.repository.*;
import java.math.BigDecimal;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class PreferencesService {
  private final AcademicAccess access;
  private final TeacherPreferencesRepository preferences;
  private final TeacherRepository teachers;
  private final PasswordEncoder passwords;

  public TeacherPreferences current() {
    return preferences
        .findByTeacherId(access.teacherId())
        .orElseGet(
            () -> {
              var p = new TeacherPreferences();
              p.setTeacher(access.teacher());
              return p;
            });
  }

  public Map<String, Object> get() {
    return AcademicMapper.preferences(current());
  }

  public Map<String, Object> save(PreferencesInput r) {
    require(
        r.attendanceWeight().add(r.participationWeight()).compareTo(new BigDecimal("100")) == 0,
        "Weights must total 100 percent");
    require(
        Set.of("EXCLUDE", "ABSENCE", "CREDIT").contains(r.leavePolicy()), "Invalid leave policy");
    require(
        (r.semesterStart() == null) == (r.semesterEnd() == null), "Provide both semester dates");
    if (r.semesterStart() != null) range(r.semesterStart(), r.semesterEnd());
    var p = current();
    p.setMinimumAttendance(r.minimumAttendance());
    p.setAttendanceWeight(r.attendanceWeight());
    p.setParticipationWeight(r.participationWeight());
    p.setMaximumScore(r.maximumScore());
    p.setLeavePolicy(r.leavePolicy());
    p.setSemesterStart(r.semesterStart());
    p.setSemesterEnd(r.semesterEnd());
    return AcademicMapper.preferences(preferences.saveAndFlush(p));
  }

  public TeacherResponse profile(ProfileInput r) {
    var t = access.teacher();
    String email = r.email().strip().toLowerCase(Locale.ROOT);
    require(
        t.getEmail().equals(email),
        "Email is the sign-in identifier; it cannot be changed without verification");
    t.setFullName(r.fullName().strip());
    teachers.saveAndFlush(t);
    return new TeacherResponse(t.getId(), t.getFullName(), t.getEmail());
  }

  public void password(PasswordInput r) {
    var t = access.teacher();
    require(
        r.currentPassword().getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72
            && passwords.matches(r.currentPassword(), t.getPasswordHash()),
        "Current password is incorrect");
    t.setPasswordHash(passwords.encode(r.newPassword()));
    t.setSessionVersion(t.getSessionVersion() + 1);
    teachers.saveAndFlush(t);
  }

  public void logout() {
    var t = access.teacher();
    t.setSessionVersion(t.getSessionVersion() + 1);
    teachers.saveAndFlush(t);
  }
}
