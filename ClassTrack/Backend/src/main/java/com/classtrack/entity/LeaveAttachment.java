package com.classtrack.entity;

import jakarta.persistence.*;
import java.time.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "leave_attachments")
public class LeaveAttachment extends BaseEntity {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "leave_id")
  private LeaveRequest leave;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "uploaded_by")
  private Teacher uploadedBy;

  @Column(length = 255)
  private String originalName;

  @Column(length = 100)
  private String storageKey;

  @Column(length = 150)
  private String mimeType;

  private long fileSize;
}
