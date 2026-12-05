package com.classtrack.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "teacher_preferences")
public class TeacherPreferences extends BaseEntity {
  @OneToOne(fetch = FetchType.LAZY, optional = false)
  private Teacher teacher;

  @Column(precision = 5, scale = 2)
  private BigDecimal minimumAttendance = new BigDecimal("75");

  @Column(precision = 5, scale = 2)
  private BigDecimal attendanceWeight = new BigDecimal("60");

  @Column(precision = 5, scale = 2)
  private BigDecimal participationWeight = new BigDecimal("40");

  @Column(precision = 10, scale = 2)
  private BigDecimal maximumScore = BigDecimal.TEN;

  @Column(length = 20)
  private String leavePolicy = "EXCLUDE";

  private LocalDate semesterStart;
  private LocalDate semesterEnd;
}
