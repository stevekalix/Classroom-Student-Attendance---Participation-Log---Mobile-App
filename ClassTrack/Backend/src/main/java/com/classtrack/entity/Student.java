package com.classtrack.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "students")
public class Student extends BaseEntity {
  @org.hibernate.annotations.Formula(
      "(select coalesce(100.0 * sum(case when a.status in ('PRESENT','LATE') then 1 else 0 end) /"
          + " nullif(count(*),0),0) from attendance a where a.student_id=id and"
          + " a.attendance_date<=current_date)")
  private Double attendancePercentage;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "teacher_id")
  private Teacher teacher;

  @ManyToOne(fetch = FetchType.LAZY)
  private Classroom classroom;

  @Column(length = 254)
  private String email;

  @Column(length = 30)
  private String phone;

  @Column(length = 100)
  private String department;

  @Column(length = 50)
  private String section;

  @Column(length = 30)
  private String academicYear;

  @Column(length = 100)
  private String photoKey;

  @Column(nullable = false, length = 150)
  private String fullName;

  @Column(nullable = false, length = 50)
  private String rollId;

  @Column(nullable = false, length = 100)
  private String className;

  @Column(nullable = false, length = 100)
  private String subjectGroup;

  @Column(nullable = false)
  private LocalDate enrollmentDate;

  @Column(columnDefinition = "TEXT")
  private String academicNotes;

  @Column(nullable = false)
  private boolean isActive = true;
}
