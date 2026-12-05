package com.classtrack.entity;

import jakarta.persistence.*;
import java.time.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "classrooms")
public class Classroom extends BaseEntity {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  private Teacher teacher;

  @Column(nullable = false, length = 100)
  private String name;

  @Column(length = 100)
  private String department;

  @Column(length = 50)
  private String section;

  @Column(length = 30)
  private String academicYear;

  @Column(length = 30)
  private String semester;

  @Column(columnDefinition = "TEXT")
  private String description;

  private boolean active = true;
}
