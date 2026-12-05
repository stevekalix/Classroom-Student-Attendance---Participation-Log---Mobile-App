package com.classtrack.entity;

import jakarta.persistence.*;
import java.time.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "attendance_sessions")
public class AttendanceSession extends BaseEntity {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  private Teacher teacher;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  private Classroom classroom;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  private Subject subject;

  private LocalDate sessionDate;

  @Column(length = 50)
  private String period;
}
