package com.classtrack.entity;

import jakarta.persistence.*;
import java.time.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "teacher_feedback")
public class TeacherFeedback extends BaseEntity {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  private Teacher teacher;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  private Student student;

  @ManyToOne(fetch = FetchType.LAZY)
  private Subject subject;

  @Column(length = 50)
  private String category;

  @Column(length = 200)
  private String title;

  @Column(columnDefinition = "TEXT")
  private String description;

  private Integer rating;
  private LocalDate feedbackDate;
}
