package com.classtrack.entity;

import jakarta.persistence.*;
import java.time.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "subjects")
public class Subject extends BaseEntity {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  private Teacher teacher;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  private Classroom classroom;

  @Column(nullable = false, length = 150)
  private String name;

  @Column(nullable = false, length = 50)
  private String code;

  @Column(columnDefinition = "TEXT")
  private String description;

  private boolean active = true;
}
