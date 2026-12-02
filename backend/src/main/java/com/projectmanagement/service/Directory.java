package com.projectmanagement.service;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import com.projectmanagement.security.Access;
import com.projectmanagement.dto.Forms.*;
import static com.projectmanagement.service.Management.require;
@Service @Transactional
public class Directory {
 private final Store db;private final Access access;private final Planning planning;private final BCryptPasswordEncoder passwords;
 public Directory(Store db,Access access,Planning planning,BCryptPasswordEncoder passwords){this.db=db;this.access=access;this.planning=planning;this.passwords=passwords;}
 public List<Map<String,Object>> employees(){
    var a=access.actor("ADMIN","MANAGER");var rows=db.rows("select * from employees order by full_name");
    if(a.role.equals("MANAGER")){var loads=planning.loads();rows.forEach(e->e.put("load",loads.get(Store.id(e,"id"))));}
    return rows;
 }
 public long employee(Long id,Employee f){
    access.actor("ADMIN");
    if(id==null)return db.number("insert into employees(full_name,position,specialization,email,phone,daily_work_hours,active) values(?,?,?,?,?,?,?) returning id",f.fullName(),f.position(),f.specialization(),f.email(),Objects.toString(f.phone(),""),f.dailyWorkHours(),f.active());
    return db.number("update employees set full_name=?,position=?,specialization=?,email=?,phone=?,daily_work_hours=?,active=? where id=? returning id",f.fullName(),f.position(),f.specialization(),f.email(),Objects.toString(f.phone(),""),f.dailyWorkHours(),f.active(),id);
 }
 public List<Map<String,Object>> users(){access.actor("ADMIN");return db.rows("select u.id,username,role,enabled,employee_id,created_at,e.full_name from users u left join employees e on e.id=u.employee_id order by u.id");}
 public long user(Long id,User f){
    db.update("lock table users in share row exclusive mode");access.actor("ADMIN");
    require(f.role().equals("ADMIN") || f.employeeId()!=null,"Вкажіть працівника");
    String hash=null;
    if(f.password()!=null && !f.password().isEmpty()){require(f.password().length()>=8 && f.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=72,"Пароль має містити від 8 символів до 72 байтів");hash=passwords.encode(f.password());}
    if(id==null){require(hash!=null,"Потрібен пароль");return db.number("insert into users(username,password_hash,role,employee_id,enabled) values(?,?,?,?,?) returning id",f.username(),hash,f.role(),f.employeeId(),f.enabled());}
    var old=db.one("select * from users where id=?",id);
    if("ADMIN".equals(old.get("role")) && Boolean.TRUE.equals(old.get("enabled")) && (!f.enabled() || !f.role().equals("ADMIN")))require(db.number("select count(*) from users where enabled and role='ADMIN'")>1,"Останній активний адміністратор має залишатися доступним");
    if(!f.role().equals("MANAGER"))require(db.number("select count(*) from projects where manager_id=?",id)==0,"Цей менеджер відповідає за проєкти");
    return db.number("update users set security_version=security_version+1,username=?,password_hash=?,role=?,employee_id=?,enabled=? where id=? returning id",f.username(),hash==null?old.get("password_hash"):hash,f.role(),f.employeeId(),f.enabled(),id);
 }
}
