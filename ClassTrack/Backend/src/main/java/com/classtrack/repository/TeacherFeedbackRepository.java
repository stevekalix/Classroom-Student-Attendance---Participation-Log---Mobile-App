package com.classtrack.repository;

import com.classtrack.entity.TeacherFeedback;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface TeacherFeedbackRepository
    extends JpaRepository<TeacherFeedback, Long>, JpaSpecificationExecutor<TeacherFeedback> {
  Optional<TeacherFeedback> findByIdAndTeacherId(Long id, Long teacherId);
}
