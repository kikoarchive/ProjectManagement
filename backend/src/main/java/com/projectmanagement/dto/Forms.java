package com.projectmanagement.dto;
import java.time.LocalDate;
import java.util.List;
import jakarta.validation.constraints.*;
public class Forms {
 public record Employee(@NotBlank @Size(max=150) String fullName,@NotBlank String position,@NotBlank String specialization,@NotBlank @Email String email,String phone,@NotNull @DecimalMin("0") @DecimalMax("24") Double dailyWorkHours,boolean active){}
 public record User(@NotBlank @Size(max=100) String username,@NotBlank @Pattern(regexp="ADMIN|MANAGER|EMPLOYEE") String role,Long employeeId,boolean enabled,@Size(max=72) String password){}
 public record Project(@NotBlank String name,@NotNull String description,@NotBlank String customer,@NotNull LocalDate startDate,@NotNull LocalDate deadline,@NotBlank @Pattern(regexp="LOW|MEDIUM|HIGH|URGENT") String priority,@NotNull List<@NotNull Long> members){}
 public record Task(@NotBlank String name,@NotNull String description,Long employeeId,@NotBlank @Pattern(regexp="LOW|MEDIUM|HIGH|URGENT") String priority,@Min(1) @Max(36500) int duration,@PositiveOrZero double effort,@NotNull List<@NotNull Long> predecessors){}
 public record Update(@NotBlank @Pattern(regexp="TODO|IN_PROGRESS|DONE") String status,@Min(0) @Max(100) int progress,@Min(0) @Max(36500) int remainingDuration,@PositiveOrZero double remainingEffort){}
}
