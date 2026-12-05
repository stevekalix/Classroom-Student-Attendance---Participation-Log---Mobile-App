CREATE TABLE classrooms (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, teacher_id BIGINT NOT NULL,
 name VARCHAR(100) NOT NULL, department VARCHAR(100), section VARCHAR(50), academic_year VARCHAR(30), semester VARCHAR(30),
 description TEXT, active BIT NOT NULL DEFAULT 1, created_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
 CONSTRAINT fk_class_teacher FOREIGN KEY(teacher_id) REFERENCES teachers(id), INDEX ix_class_teacher(teacher_id,active)
) ENGINE=InnoDB;
CREATE TABLE subjects (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, teacher_id BIGINT NOT NULL, classroom_id BIGINT NOT NULL,
 name VARCHAR(150) NOT NULL, code VARCHAR(50) NOT NULL, description TEXT, active BIT NOT NULL DEFAULT 1,
 created_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
 FOREIGN KEY(teacher_id) REFERENCES teachers(id), FOREIGN KEY(classroom_id) REFERENCES classrooms(id),
 CONSTRAINT uq_subject_code UNIQUE(classroom_id,code), INDEX ix_subject_teacher(teacher_id)
) ENGINE=InnoDB;
ALTER TABLE students ADD classroom_id BIGINT, ADD email VARCHAR(254), ADD phone VARCHAR(30),
 ADD department VARCHAR(100), ADD section VARCHAR(50), ADD academic_year VARCHAR(30), ADD photo_key VARCHAR(100),
 ADD CONSTRAINT fk_student_class FOREIGN KEY(classroom_id) REFERENCES classrooms(id),
 ADD INDEX ix_student_class(teacher_id,classroom_id,is_active);
-- Derive classrooms from existing user data; no demonstration records are inserted.
INSERT INTO classrooms(teacher_id,name,active,created_at,updated_at)
 SELECT teacher_id,class_name,1,MIN(created_at),MAX(updated_at) FROM students GROUP BY teacher_id,class_name;
UPDATE students s JOIN classrooms c ON c.teacher_id=s.teacher_id AND c.name=s.class_name SET s.classroom_id=c.id;
CREATE TABLE classroom_memberships (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, teacher_id BIGINT NOT NULL, student_id BIGINT NOT NULL, classroom_id BIGINT NOT NULL,
 start_date DATE NOT NULL, end_date DATE, created_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
 FOREIGN KEY(teacher_id) REFERENCES teachers(id), FOREIGN KEY(student_id) REFERENCES students(id), FOREIGN KEY(classroom_id) REFERENCES classrooms(id),
 CONSTRAINT ck_membership_dates CHECK(end_date IS NULL OR end_date>=start_date),
 INDEX ix_membership_eligibility(classroom_id,start_date,end_date,student_id), INDEX ix_membership_student(student_id,start_date)
) ENGINE=InnoDB;
INSERT INTO classroom_memberships(teacher_id,student_id,classroom_id,start_date,end_date,created_at,updated_at)
 SELECT teacher_id,id,classroom_id,enrollment_date,IF(is_active,NULL,GREATEST(enrollment_date,DATE(updated_at))),created_at,updated_at FROM students;
CREATE TABLE attendance_sessions (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, teacher_id BIGINT NOT NULL, classroom_id BIGINT NOT NULL, subject_id BIGINT NOT NULL,
 session_date DATE NOT NULL, period VARCHAR(50) NOT NULL, created_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
 FOREIGN KEY(teacher_id) REFERENCES teachers(id), FOREIGN KEY(classroom_id) REFERENCES classrooms(id), FOREIGN KEY(subject_id) REFERENCES subjects(id),
 CONSTRAINT uq_class_session UNIQUE(classroom_id,session_date,period), INDEX ix_session_teacher_date(teacher_id,session_date), INDEX ix_session_subject(subject_id,session_date)
) ENGINE=InnoDB;
ALTER TABLE attendance ADD session_id BIGINT, ADD classroom_id BIGINT,
 ADD CONSTRAINT fk_attendance_session FOREIGN KEY(session_id) REFERENCES attendance_sessions(id),
 ADD CONSTRAINT fk_attendance_class FOREIGN KEY(classroom_id) REFERENCES classrooms(id),
 ADD legacy_date DATE GENERATED ALWAYS AS (CASE WHEN session_id IS NULL THEN attendance_date ELSE NULL END) STORED,
 DROP INDEX uq_attendance_day, ADD CONSTRAINT uq_attendance_legacy UNIQUE(student_id,legacy_date),
 ADD CONSTRAINT uq_attendance_session UNIQUE(student_id,session_id), ADD INDEX ix_attendance_class_date(classroom_id,attendance_date);
UPDATE attendance a JOIN students s ON s.id=a.student_id SET a.classroom_id=s.classroom_id;
ALTER TABLE progress_notes ADD classroom_id BIGINT, ADD subject_id BIGINT, ADD title VARCHAR(200), ADD activity_date DATE,
 ADD marks_obtained DECIMAL(12,2), ADD maximum_marks DECIMAL(12,2), ADD feedback TEXT, ADD archived BIT NOT NULL DEFAULT 0,
 ADD FOREIGN KEY(classroom_id) REFERENCES classrooms(id), ADD FOREIGN KEY(subject_id) REFERENCES subjects(id),
 ADD CONSTRAINT ck_note_marks CHECK((marks_obtained IS NULL AND maximum_marks IS NULL) OR (marks_obtained IS NOT NULL AND maximum_marks IS NOT NULL AND marks_obtained>=0 AND maximum_marks>0 AND marks_obtained<=maximum_marks)),
 ADD INDEX ix_participation_range(teacher_id,activity_date,student_id), ADD INDEX ix_participation_subject(subject_id,activity_date);
UPDATE progress_notes n JOIN students s ON s.id=n.student_id SET n.classroom_id=s.classroom_id,n.title='Progress note',n.activity_date=DATE(n.created_at);
CREATE TABLE teacher_feedback (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, teacher_id BIGINT NOT NULL, student_id BIGINT NOT NULL, subject_id BIGINT,
 category VARCHAR(50) NOT NULL, title VARCHAR(200) NOT NULL, description TEXT NOT NULL, rating INT, feedback_date DATE NOT NULL,
 created_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
 FOREIGN KEY(teacher_id) REFERENCES teachers(id), FOREIGN KEY(student_id) REFERENCES students(id), FOREIGN KEY(subject_id) REFERENCES subjects(id),
 CHECK(rating IS NULL OR rating BETWEEN 1 AND 5), INDEX ix_feedback_range(teacher_id,student_id,feedback_date)
) ENGINE=InnoDB;
CREATE TABLE leave_requests (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, teacher_id BIGINT NOT NULL, student_id BIGINT NOT NULL,
 start_date DATE NOT NULL,end_date DATE NOT NULL,leave_type VARCHAR(30) NOT NULL,reason TEXT NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'PENDING',remarks TEXT,decision_date DATETIME(6),
 created_at DATETIME(6) NOT NULL,updated_at DATETIME(6) NOT NULL,
 FOREIGN KEY(teacher_id) REFERENCES teachers(id), FOREIGN KEY(student_id) REFERENCES students(id), CHECK(end_date>=start_date),
 CHECK(status IN ('PENDING','APPROVED','REJECTED')), INDEX ix_leave_range(teacher_id,student_id,status,start_date,end_date)
) ENGINE=InnoDB;
CREATE TABLE teacher_preferences (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, teacher_id BIGINT NOT NULL UNIQUE,
 minimum_attendance DECIMAL(5,2) NOT NULL DEFAULT 75, attendance_weight DECIMAL(5,2) NOT NULL DEFAULT 60,
 participation_weight DECIMAL(5,2) NOT NULL DEFAULT 40, maximum_score DECIMAL(10,2) NOT NULL DEFAULT 10,
 leave_policy VARCHAR(20) NOT NULL DEFAULT 'EXCLUDE', semester_start DATE,semester_end DATE,
 created_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
 FOREIGN KEY(teacher_id) REFERENCES teachers(id), CHECK(attendance_weight+participation_weight=100),
 CHECK(minimum_attendance BETWEEN 0 AND 100),CHECK(attendance_weight BETWEEN 0 AND 100),CHECK(participation_weight BETWEEN 0 AND 100),CHECK(maximum_score>0),
 CHECK(leave_policy IN ('EXCLUDE','ABSENCE','CREDIT'))
) ENGINE=InnoDB;
CREATE TABLE participation_attachments (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, participation_id BIGINT NOT NULL, uploaded_by BIGINT NOT NULL,
 original_name VARCHAR(255) NOT NULL, storage_key VARCHAR(100) NOT NULL UNIQUE, mime_type VARCHAR(150) NOT NULL, file_size BIGINT NOT NULL,
 created_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
 FOREIGN KEY(participation_id) REFERENCES progress_notes(id), FOREIGN KEY(uploaded_by) REFERENCES teachers(id)
) ENGINE=InnoDB;
CREATE TABLE leave_attachments (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, leave_id BIGINT NOT NULL, uploaded_by BIGINT NOT NULL,
 original_name VARCHAR(255) NOT NULL, storage_key VARCHAR(100) NOT NULL UNIQUE, mime_type VARCHAR(150) NOT NULL, file_size BIGINT NOT NULL,
 created_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
 FOREIGN KEY(leave_id) REFERENCES leave_requests(id), FOREIGN KEY(uploaded_by) REFERENCES teachers(id)
) ENGINE=InnoDB;
-- Durable storage journal supports rollback/crash recovery and retryable object deletion.
CREATE TABLE storage_objects (
 object_key VARCHAR(100) PRIMARY KEY, state VARCHAR(20) NOT NULL, created_at DATETIME(6) NOT NULL,
 INDEX ix_storage_cleanup(state,created_at)
) ENGINE=InnoDB;
