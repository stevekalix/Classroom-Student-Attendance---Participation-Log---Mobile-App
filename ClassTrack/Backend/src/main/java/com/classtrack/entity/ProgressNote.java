package com.classtrack.entity;

import com.classtrack.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "progress_notes")
public class ProgressNote extends BaseEntity {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "student_id")
  private Student student;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "teacher_id")
  private Teacher teacher;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 50)
  private NoteCategory category;

  @ManyToOne(fetch = FetchType.LAZY)
  private Classroom classroom;

  @ManyToOne(fetch = FetchType.LAZY)
  private Subject subject;

  @Column(length = 200)
  private String title;

  private java.time.LocalDate activityDate;

  @Column(precision = 12, scale = 2)
  private java.math.BigDecimal marksObtained;

  @Column(precision = 12, scale = 2)
  private java.math.BigDecimal maximumMarks;

  @Column(columnDefinition = "TEXT")
  private String feedback;

  private boolean archived;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String content;
}
