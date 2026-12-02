package com.projectmanagement.controller;
import java.util.*;
import java.io.IOException;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.security.web.csrf.CsrfToken;
import com.projectmanagement.security.Access;
import com.projectmanagement.service.*;
import com.projectmanagement.dto.Forms.*;
@RestController @RequestMapping("/api")
public class Api {
 private final Store db;private final Management m;private final Directory d;private final Access access;private final Reports reports;
 public Api(Management m,Directory d,Access access,Reports reports,Store db){this.db=db;this.m=m;this.d=d;this.access=access;this.reports=reports;}
 @GetMapping("/csrf") Object csrf(CsrfToken token){return Map.of("token",token.getToken(),"header",token.getHeaderName());}
 @GetMapping("/me") Object me(){var a=access.actor();return Map.of("id",a.id,"name",a.employeeId==null?a.username:db.one("select full_name from employees where id=?",a.employeeId).get("full_name"),"username",a.username,"role",a.role,"employeeId",a.employeeId==null?0:a.employeeId);}
 @GetMapping("/personal-load") Object personalLoad(){return m.personalLoad();}
 @GetMapping("/employees") Object employees(){return d.employees();}
 @PostMapping("/employees") Object employee(@Valid @RequestBody Employee f){return d.employee(null,f);}
 @PutMapping("/employees/{id}") Object employee(@PathVariable long id,@Valid @RequestBody Employee f){return d.employee(id,f);}
 @GetMapping("/users") Object users(){return d.users();}
 @PostMapping("/users") Object user(@Valid @RequestBody User f){return d.user(null,f);}
 @PutMapping("/users/{id}") Object user(@PathVariable long id,@Valid @RequestBody User f){return d.user(id,f);}
 @GetMapping("/projects") Object projects(){return m.list();}
 @PostMapping("/projects") Object project(@Valid @RequestBody Project f){return m.saveProject(null,f);}
 @PutMapping("/projects/{id}") Object project(@PathVariable long id,@Valid @RequestBody Project f){return m.saveProject(id,f);}
 @GetMapping("/projects/{id}") Object detail(@PathVariable long id){return m.detail(id);}
 @PostMapping("/projects/{id}/status/{next}") void status(@PathVariable long id,@PathVariable String next){m.transition(id,next);}
 @PostMapping("/projects/{id}/tasks") Object task(@PathVariable long id,@Valid @RequestBody Task f){return m.task(id,null,f);}
 @PutMapping("/projects/{id}/tasks/{task}") Object task(@PathVariable long id,@PathVariable long task,@Valid @RequestBody Task f){return m.task(id,task,f);}
 @DeleteMapping("/projects/{id}/tasks/{task}") void delete(@PathVariable long id,@PathVariable long task){m.delete(id,task);}
 @PutMapping("/projects/{id}/tasks/{task}/progress") void progress(@PathVariable long id,@PathVariable long task,@Valid @RequestBody Update f){m.update(id,task,f);}
 @GetMapping("/projects/{id}/tasks/{task}/history") Object history(@PathVariable long id,@PathVariable long task){return m.history(id,task);}
 @GetMapping("/projects/{id}/reports/{type}") Object report(@PathVariable long id,@PathVariable String type,@RequestParam(defaultValue="") String search){return reports.report(id,type,search);}
 @GetMapping("/projects/{id}/reports/{type}/xlsx") ResponseEntity<byte[]> excel(@PathVariable long id,@PathVariable String type,@RequestParam(defaultValue="") String search)throws IOException{
    return ResponseEntity.ok().header("Content-Disposition","attachment; filename=project-"+id+"-"+type+".xlsx").contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")).body(reports.excel(reports.report(id,type,search)));
 }
}
