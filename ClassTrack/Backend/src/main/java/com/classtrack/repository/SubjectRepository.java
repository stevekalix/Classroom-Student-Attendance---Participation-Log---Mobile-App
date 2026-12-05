package com.classtrack.repository;

import com.classtrack.entity.Subject;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface SubjectRepository
    extends JpaRepository<Subject, Long>, JpaSpecificationExecutor<Subject> {
  Optional<Subject> findByIdAndTeacherId(Long id, Long teacherId);
}
