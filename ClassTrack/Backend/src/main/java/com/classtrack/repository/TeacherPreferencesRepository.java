package com.classtrack.repository;

import com.classtrack.entity.TeacherPreferences;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface TeacherPreferencesRepository
    extends JpaRepository<TeacherPreferences, Long>, JpaSpecificationExecutor<TeacherPreferences> {
  Optional<TeacherPreferences> findByIdAndTeacherId(Long id, Long teacherId);

  Optional<TeacherPreferences> findByTeacherId(Long teacherId);
}
