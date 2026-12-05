package com.classtrack.service.impl;

import com.classtrack.dto.request.*;
import com.classtrack.dto.response.*;
import com.classtrack.entity.*;
import com.classtrack.exception.*;
import com.classtrack.mapper.NoteMapper;
import com.classtrack.repository.*;
import com.classtrack.service.*;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class NoteServiceImpl implements NoteService {
  private final NoteRepository notes;
  private final StudentService students;
  private final AuthService auth;

  public List<NoteResponse> list(Long id) {
    students.owned(id);
    return notes
        .findByStudentIdAndTeacherIdOrderByUpdatedAtDesc(id, auth.current().getId())
        .stream()
        .filter(n -> !n.isArchived())
        .map(NoteMapper::toResponse)
        .toList();
  }

  public NoteResponse create(Long id, NoteRequest r) {
    ProgressNote n = new ProgressNote();
    n.setStudent(students.owned(id));
    n.setTeacher(auth.current());
    n.setClassroom(n.getStudent().getClassroom());
    n.setTitle("Progress note");
    n.setActivityDate(com.classtrack.util.DateUtils.today());
    return apply(n, r);
  }

  public NoteResponse update(Long id, NoteRequest r) {
    return apply(owned(id), r);
  }

  private ProgressNote owned(Long id) {
    return notes
        .findByIdAndTeacherId(id, auth.current().getId())
        .orElseThrow(() -> new ResourceNotFoundException("Note not found"));
  }

  private NoteResponse apply(ProgressNote n, NoteRequest r) {
    n.setCategory(r.category());
    n.setContent(r.content().strip());
    return NoteMapper.toResponse(notes.saveAndFlush(n));
  }

  public void delete(Long id) {
    owned(id).setArchived(true);
  }
}
