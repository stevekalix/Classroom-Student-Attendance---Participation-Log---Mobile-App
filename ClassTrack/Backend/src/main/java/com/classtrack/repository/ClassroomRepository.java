package com.classtrack.repository;

import com.classtrack.entity.Classroom;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface ClassroomRepository
    extends JpaRepository<Classroom, Long>, JpaSpecificationExecutor<Classroom> {
  Optional<Classroom> findByIdAndTeacherId(Long id, Long teacherId);
}
