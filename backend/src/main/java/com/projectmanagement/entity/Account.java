package com.projectmanagement.entity;
import jakarta.persistence.*;
@Entity @Table(name="users")
public class Account {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 public String username;
 @Column(name="password_hash") public String passwordHash;
 public String role;
 public boolean enabled;
 @Column(name="security_version") public long securityVersion;
 @Column(name="employee_id") public Long employeeId;
}
