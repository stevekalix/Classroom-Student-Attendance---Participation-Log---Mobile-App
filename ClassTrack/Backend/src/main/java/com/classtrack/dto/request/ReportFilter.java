package com.classtrack.dto.request;

import com.classtrack.service.AnalyticsService.Filter;
import com.classtrack.util.DateUtils;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

/** Shared query parameters for summaries, charts and exports. */
@Getter
@Setter
public class ReportFilter {
  private LocalDate startDate = DateUtils.today().withDayOfMonth(1), endDate = DateUtils.today();
  private Long studentId, classroomId, subjectId;
  private String status, category, department, semester;

  public Filter value() {
    return new Filter(
        startDate,
        endDate,
        studentId,
        classroomId,
        subjectId,
        status,
        category,
        department,
        semester);
  }
}
