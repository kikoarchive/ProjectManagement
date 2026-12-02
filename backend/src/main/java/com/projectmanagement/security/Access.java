package com.projectmanagement.security;
import org.springframework.stereotype.Service;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;
import com.projectmanagement.repository.Accounts;
import com.projectmanagement.entity.Account;
import com.projectmanagement.service.Store;
import java.util.*;
@Service
public class Access {
 private final Accounts accounts; private final Store db;
 public Access(Accounts accounts,Store db){this.accounts=accounts;this.db=db;}
 public Account actor(String... roles){
    var auth=SecurityContextHolder.getContext().getAuthentication();
    if(!(auth.getPrincipal() instanceof SessionUser session)) throw denied();
    var a=accounts.findById(session.accountId).filter(u->u.enabled && u.securityVersion==session.version).orElseThrow(Access::denied);
    if(roles.length>0 && !List.of(roles).contains(a.role)) throw denied();
    return a;
 }
 public Map<String,Object> project(long id,boolean edit){
    var u=edit?actor("MANAGER"):actor("MANAGER","EMPLOYEE");
    String ownership=u.role.equals("MANAGER")?"p.manager_id=?":"exists(select 1 from project_members m where m.project_id=p.id and m.employee_id=?)";
    return db.rows("select p.* from projects p where p.id=? and "+ownership+(edit?" for update":""),id,u.role.equals("MANAGER")?u.id:u.employeeId)
      .stream().findFirst().orElseThrow(Access::denied);
 }
 public static AccessDeniedException denied(){return new AccessDeniedException("Недостатньо прав доступу");}
}
