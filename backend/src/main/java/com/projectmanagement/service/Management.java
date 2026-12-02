package com.projectmanagement.service;
import java.util.*;
import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.projectmanagement.dto.Forms.*;
import com.projectmanagement.security.Access;
import static com.projectmanagement.service.Store.*;
import static com.projectmanagement.service.Planning.day;

@Service @Transactional
public class Management {
 private final Access access; private final Store db; private final Planning planning;
 public Management(Access access,Store db,Planning planning){this.access=access;this.db=db;this.planning=planning;}
 public static void require(boolean ok,String message){if(!ok)throw new IllegalArgumentException(message);}
 private static void editable(Map<String,Object> p){require(!Set.of("CANCELLED","COMPLETED").contains(p.get("status")),"Проєкт закрито");}
 public List<Map<String,Object>> list(){
    var a=access.actor("MANAGER","EMPLOYEE");
    String clause=a.role.equals("MANAGER")?"p.manager_id=?":"exists(select 1 from project_members m where m.project_id=p.id and m.employee_id=?)";
    return db.rows("select p.*,e.full_name manager from projects p join users u on u.id=p.manager_id join employees e on e.id=u.employee_id where "+clause+" order by p.id desc",a.role.equals("MANAGER")?a.id:a.employeeId);
 }
 public WorkloadService.Load personalLoad(){return planning.loads().get(access.actor("EMPLOYEE").employeeId);}
 public Map<String,Object> detail(long key){
    var p=access.project(key,false);var a=access.actor();var s=planning.schedule(p);
    var team=db.rows("select e.id,e.full_name,e.specialization,e.active from employees e join project_members m on m.employee_id=e.id where m.project_id=? order by e.full_name",key);
    p.put("team",team);p.put("manager",db.one("select e.full_name from employees e join users u on u.employee_id=e.id where u.id=?",p.get("manager_id")).get("full_name"));
    p.put("finish",s.finish());p.put("progress",s.progress());
    if(a.role.equals("EMPLOYEE")){
       var byId=new HashMap<Long,Map<String,Object>>();
       for(var task:s.tasks())byId.put(id(task,"id"),task);
       var own=new ArrayList<Map<String,Object>>();
       for(var task:s.tasks()){
          if(!Objects.equals(task.get("employee_id"),a.employeeId))continue;
          if(!"DONE".equals(task.get("status"))){
             var predecessors=((List<?>)task.get("predecessors")).stream().map(byId::get).toList();
             if(executionBlock(p,task,predecessors)!=null)continue;
             task.put("canUpdateExecution","IN_PROGRESS".equals(p.get("status")));
          }
          own.add(task);
       }
       p.put("tasks",own);
       for(var t:own) t.keySet().removeAll(Set.of("initialSlot","forecastSlot","initialPredecessors","predecessors","critical","slack","baseline_float","early_start","early_finish","late_start","late_finish","total_float"));
       p.remove("team");
       p.put("personalLoad",planning.loads().get(a.employeeId));
       p.put("today",planning.today());
       return p;
    }else{
       p.put("tasks",s.tasks());p.put("risk",s.risk());p.put("lateDays",s.lateDays());
       var loads=planning.loads();for(var m:team)m.put("load",loads.get(id(m,"id")));
       p.put("advice",planning.advice(p,s,team,loads));
    }
    p.put("today",planning.today());
    p.put("duration",Map.of("initial",s.original().duration(),"forecast",s.finish()==null?0:CpmService.offset(day(p,"start_date"),s.finish().plusDays(1))));
    p.put("calendar",s.tasks());return p;
 }
 private String executionBlock(Map<String,Object> project,Map<String,Object> task,List<Map<String,Object>> predecessors){
    LocalDate today=planning.today();
    if(predecessors.stream().anyMatch(p->!"DONE".equals(p.get("status"))))
       return "Спочатку завершіть попередні роботи";
    if(today.isBefore(day(project,"start_date")))return "Дата початку проєкту ще не настала";
    if("TODO".equals(task.get("status")) || day(task,"actual_start_date")==null){
       for(var predecessor:predecessors)
          if(today.isBefore(CpmService.workday(day(predecessor,"actual_finish_date").plusDays(1))))
             return "Робота може початися наступного робочого дня після завершення попередника";
    }
    return null;
 }
 private List<Map<String,Object>> predecessors(long task){
    return db.rows("select p.status,p.actual_finish_date from task_dependencies d join tasks p on p.id=d.predecessor_id where d.successor_id=?",task);
 }
 public long saveProject(Long key,Project f){
    var a=access.actor("MANAGER");require(!f.deadline().isBefore(f.startDate()),"Дедлайн передує початку");
    if(key==null)key=db.number("insert into projects(name,description,customer,manager_id,start_date,deadline,priority) values(?,?,?,?,?,?,?) returning id",f.name(),f.description(),f.customer(),a.id,f.startDate(),f.deadline(),f.priority());
    else{
       var p=access.project(key,true);editable(p);
       require(p.get("baseline_approved_at")==null || (day(p,"start_date").equals(f.startDate()) && day(p,"deadline").equals(f.deadline())),"Дати затвердженого плану зафіксовано");
       db.update("update projects set name=?,description=?,customer=?,start_date=?,deadline=?,priority=? where id=?",f.name(),f.description(),f.customer(),f.startDate(),f.deadline(),f.priority(),key);
    }
    var wanted=new HashSet<>(f.members());
    for(var row:db.rows("select employee_id from project_members where project_id=?",key)){
       long emp=id(row,"employee_id");
       if(!wanted.remove(emp)) {
       db.update("update tasks set employee_id=null where project_id=? and employee_id=? and archived",key,emp);
       require(db.number("select count(*) from tasks where project_id=? and employee_id=?",key,emp)==0,"Спочатку перепризначте пов’язані завдання"); db.update("delete from project_members where project_id=? and employee_id=?",key,emp); }
    }
    for(long emp:wanted){
       require(db.number("select count(*) from employees where active and id=?",emp)==1,"Працівник неактивний");
       db.update("insert into project_members(project_id,employee_id) values(?,?)",key,emp);
    }
    return key;
 }
 public long task(long key,Long task,Task f){
    var p=access.project(key,true);editable(p);boolean approved=p.get("baseline_approved_at")!=null;
    require(!approved || f.employeeId()!=null,"У затвердженому плані завдання повинно мати виконавця");
    if(f.employeeId()!=null) require(db.number("select count(*) from project_members m join employees e on e.id=m.employee_id where m.project_id=? and e.id=? and e.active",key,f.employeeId())==1,"Оберіть активного учасника команди");
    if(task==null){
       require(!approved,"Початковий план затверджено");
       task=db.number("insert into tasks(project_id,name,description,employee_id,priority,planned_duration,remaining_duration,planned_effort_hours,remaining_effort_hours) values(?,?,?,?,?,?,?,?,?) returning id",key,f.name(),f.description(),f.employeeId(),f.priority(),f.duration(),f.duration(),f.effort(),f.effort());
    }else{
       var t=db.one("select * from tasks where project_id=? and id=? and not archived",key,task);
       require(!approved || ("TODO".equals(t.get("status")) && f.duration()==integer(t,"planned_duration") && f.effort()==decimal(t,"planned_effort_hours")),"Планові показники зафіксовано або завдання розпочато");
       history(task,"employee_id",t.get("employee_id"),f.employeeId());
       db.update("update tasks set name=?,description=?,employee_id=?,priority=?,planned_duration=?,planned_effort_hours=?,remaining_duration=?,remaining_effort_hours=? where id=?",f.name(),f.description(),f.employeeId(),f.priority(),f.duration(),f.effort(),approved?t.get("remaining_duration"):f.duration(),approved?t.get("remaining_effort_hours"):f.effort(),task);
       db.update("update task_baselines set predecessors=array(select predecessor_id from task_dependencies where successor_id=? order by predecessor_id) where task_id=? and predecessors is null",task,task);
       db.update("delete from task_dependencies where successor_id=?",task);
    }
    for(long pred:new HashSet<>(f.predecessors())){
       require(db.number("select count(*) from tasks where id=? and project_id=? and not archived",pred,key)==1,"Попередник з іншого проєкту");
       db.update("insert into task_dependencies values(?,?)",pred,task);
    }
    planning.schedule(p);return task;
 }
 public void delete(long key,long task){
    var p=access.project(key,true);editable(p);require(p.get("baseline_approved_at")==null,"План затверджено");
    db.one("select id from tasks where project_id=? and id=? and not archived",key,task);
    db.update("delete from task_dependencies where successor_id=? or predecessor_id=?",task,task);
    db.update("update tasks set archived=true where id=?",task);
 }
 public void transition(long key,String next){
    var p=access.project(key,true);editable(p);String old=p.get("status").toString();
    if(next.equals("IN_PROGRESS") && old.equals("PLANNED")){
       var s=planning.schedule(p);
       require(!s.tasks().isEmpty() && s.tasks().stream().noneMatch(t->t.get("employee_id")==null),"Призначте виконавців усіх завдань непорожнього плану");
       for(var t:s.tasks()){
          long id=id(t,"id");var b=s.original().slots().get(id);
          db.update("insert into task_baselines values(?,?,?,?,?,?,?,?,?,array(select predecessor_id from task_dependencies where successor_id=? order by predecessor_id))",id,integer(t,"planned_duration"),t.get("planned_start_date"),t.get("planned_finish_date"),b.es(),b.ef(),b.ls(),b.lf(),b.slack(),id);
       }
       db.update("update projects set baseline_approved_at=now(),baseline_finish_date=? where id=?",CpmService.date(day(p,"start_date"),s.original().duration()-1),key);
    }else if(next.equals("COMPLETED")){
       require(old.equals("IN_PROGRESS") && db.number("select count(*) from tasks where not archived and project_id=?",key)>0 && db.number("select count(*) from tasks where not archived and project_id=? and status<>'DONE'",key)==0,"Спочатку виконайте всі завдання");
       db.update("update projects set actual_finish_date=? where id=?",planning.today(),key);
    }else require(next.equals("CANCELLED") || old.equals("PAUSED") && next.equals("IN_PROGRESS") || old.equals("IN_PROGRESS") && next.equals("PAUSED"),"Недопустимий перехід");
    db.update("update projects set status=? where id=?",next,key);
 }
 public void update(long key,long task,Update f){
    var a=access.actor("MANAGER","EMPLOYEE");access.project(key,false);
    var p=db.one("select * from projects where id=? for update",key);
    require("IN_PROGRESS".equals(p.get("status")),"Проєкт має бути у роботі");
    var t=db.one("select * from tasks where project_id=? and id=? and not archived",key,task);
    if(a.role.equals("EMPLOYEE") && !Objects.equals(t.get("employee_id"),a.employeeId))throw Access.denied();
    boolean done=f.status().equals("DONE"),todo=f.status().equals("TODO");
    if("DONE".equals(t.get("status"))){
       require(a.role.equals("MANAGER") && !done,"Відкрити виконане завдання може менеджер");
       require(db.number("select count(*) from task_dependencies d join tasks n on n.id=d.successor_id where predecessor_id=? and n.status<>'TODO'",task)==0,"Наступну роботу вже розпочато");
    }
    if(!todo || a.role.equals("EMPLOYEE")){
       var block=executionBlock(p,t,predecessors(task));
       require(block==null,block);
    }
    require(done?f.progress()==100 && f.remainingDuration()==0 && f.remainingEffort()==0:f.progress()<100 && f.remainingDuration()>0 && (!todo || f.progress()==0),"Статус суперечить прогресу або залишковим оцінкам");
    history(task,"status",t.get("status"),f.status());history(task,"progress",t.get("progress"),f.progress());
    history(task,"remaining_duration",t.get("remaining_duration"),f.remainingDuration());history(task,"remaining_effort_hours",decimal(t,"remaining_effort_hours"),f.remainingEffort());
    LocalDate start=day(t,"actual_start_date");
    db.update("update tasks set status=?,progress=?,remaining_duration=?,remaining_effort_hours=?,actual_start_date=?,actual_finish_date=? where id=?",f.status(),f.progress(),f.remainingDuration(),f.remainingEffort(),todo?null:start==null?planning.today():start,done?planning.today():null,task);
 }
 private void history(long task,String field,Object old,Object next){
    if(!Objects.equals(old,next)) db.update("insert into task_history(task_id,changed_by,field_name,old_value,new_value) values(?,?,?,?,?)",task,access.actor().id,field,Objects.toString(old,null),Objects.toString(next,null));
 }
 public List<Map<String,Object>> history(long key,long task){
    var p=access.project(key,false);var a=access.actor();var t=db.one("select * from tasks where id=? and project_id=?",task,key);
    if(a.role.equals("EMPLOYEE") && (!Objects.equals(a.employeeId,t.get("employee_id")) ||
       !"DONE".equals(t.get("status")) && executionBlock(p,t,predecessors(task))!=null))throw Access.denied();
    return db.rows("select h.*,u.username from task_history h join users u on u.id=h.changed_by where task_id=? order by h.id desc",task);
 }
}
