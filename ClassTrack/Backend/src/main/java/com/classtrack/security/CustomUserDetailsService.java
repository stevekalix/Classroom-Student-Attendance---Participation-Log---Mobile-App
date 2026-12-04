package com.classtrack.security;
import com.classtrack.repository.TeacherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;
@Service @RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {
 private final TeacherRepository teachers;
 public UserDetails loadUserByUsername(String email) { var t=teachers.findByEmail(email).orElseThrow(()->new UsernameNotFoundException("Unknown account")); return principal(t); }
 public UserDetails forSession(io.jsonwebtoken.Claims claims) {
  var teacher=teachers.findByEmail(claims.getSubject()).orElseThrow(()->new UsernameNotFoundException("Unknown account"));
  Long version=claims.get("sv", Long.class);
  if (teacher.getSessionVersion() != (version == null ? 0L : version)) throw new io.jsonwebtoken.JwtException("Session expired");
  return principal(teacher);
 }
 private UserDetails principal(com.classtrack.entity.Teacher t) { return User.withUsername(t.getEmail()).password(t.getPasswordHash()).roles(t.getRole().name()).build(); }
}
