package com.classtrack.entity;

import jakarta.persistence.*;
import java.time.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "leave_requests")
public class LeaveRequest extends BaseEntity {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  private Teacher teacher;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  private Student student;

  private LocalDate startDate;
  private LocalDate endDate;

  @Column(length = 30)
  private String leaveType;

  @Column(columnDefinition = "TEXT")
  private String reason;

  @Column(length = 20)
  private String status = "PENDING";

  @Column(columnDefinition = "TEXT")
  private String remarks;

  private Instant decisionDate;
}
