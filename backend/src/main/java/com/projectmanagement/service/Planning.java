package com.projectmanagement.service;

import static com.projectmanagement.service.Store.*;
import static com.projectmanagement.service.CpmService.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class Planning {
 private final Store db;
 private final CpmService cpm;
 private final ProgressService progress;
 private final WorkloadService workload;
 private final RiskAnalysisService risks;
 private final RecommendationService recommendations;
 private final Clock clock;
 public Planning(Store db,CpmService cpm,ProgressService progress,WorkloadService workload,RiskAnalysisService risks,RecommendationService recommendations,Clock clock){
    this.db=db;this.cpm=cpm;this.progress=progress;this.workload=workload;this.risks=risks;this.recommendations=recommendations;this.clock=clock;
 }
 public LocalDate today(){return LocalDate.now(clock);}
 public static LocalDate day(Map<String,Object> row,String key){return row.get(key)==null?null:LocalDate.parse(row.get(key).toString());}
 public record Schedule(List<Map<String,Object>> tasks,Plan original,Plan forecast,LocalDate finish,ProgressService.Result progress,RiskAnalysisService.Risk risk,int lateDays) {}
 public Schedule schedule(Map<String,Object> project){
    long projectId=id(project,"id");
    LocalDate start=day(project,"start_date"), now=today();
    int elapsed=offset(start,now);
    var tasks=db.rows("""
       select t.*,array_to_string(b.predecessors,',') saved_edges,e.full_name, b.early_start,b.early_finish,b.late_start,b.late_finish,b.total_float,b.planned_finish_date,b.planned_start_date
       from tasks t left join employees e on e.id=t.employee_id left join task_baselines b on b.task_id=t.id where project_id=? and not t.archived order by t.id
       """,projectId);
    Map<Long,List<Long>> deps=new HashMap<>();
    for(var edge:db.rows("select d.* from task_dependencies d join tasks t on t.id=d.successor_id where t.project_id=?",projectId))
       deps.computeIfAbsent(id(edge,"successor_id"),k->new ArrayList<>()).add(id(edge,"predecessor_id"));
    var base=new ArrayList<Job>(); var current=new ArrayList<Job>();
    Map<Long,LocalDate> completed=new HashMap<>();
    for(var t:tasks) if("DONE".equals(t.get("status"))) completed.put(id(t,"id"),day(t,"actual_finish_date"));
    for(var t:tasks){
       long key=id(t,"id"); var predecessors=deps.getOrDefault(key,List.of());
       String saved=(String)t.remove("saved_edges");
       t.put("initialPredecessors",saved==null?predecessors:saved.isEmpty()?List.of():Arrays.stream(saved.split(",")).map(Long::valueOf).toList());
       base.add(new Job(key,integer(t,"planned_duration"),0,predecessors));
       t.put("predecessors",predecessors);
       if(completed.containsKey(key)) continue;
       int release=Math.max(0,elapsed);
       var pending=new ArrayList<Long>();
       for(long pred:predecessors){
          if(completed.containsKey(pred)) release=Math.max(release,offset(start,completed.get(pred).plusDays(1)));
          else pending.add(pred);
       }
       current.add(new Job(key,integer(t,"remaining_duration"),release,pending));
    }
    Plan original=cpm.calculate(base), forecast=cpm.calculate(current);
    if(project.get("baseline_approved_at")!=null && tasks.stream().allMatch(t->t.get("early_start")!=null)){
       var saved=new LinkedHashMap<Long,Slot>();
       for(var t:tasks)saved.put(id(t,"id"),new Slot(integer(t,"early_start"),integer(t,"early_finish"),integer(t,"late_start"),integer(t,"late_finish"),integer(t,"total_float")));
       original=new Plan(offset(start,day(project,"baseline_finish_date"))+1,saved);
    }
    var inputs=new ArrayList<ProgressService.Input>();
    int critical=0,lateCritical=0;
    LocalDate finish=completed.values().stream().max(LocalDate::compareTo).orElse(null);
    for(var t:tasks){
       long key=id(t,"id"); Slot initial=original.slots().get(key);
       boolean approved=t.get("early_start")!=null;
       int es=approved?integer(t,"early_start"):initial.es();
       int tf=approved?integer(t,"total_float"):initial.slack();
       LocalDate plannedEnd=approved?day(t,"planned_finish_date"):date(start,initial.ef()-1);
       t.put("planned_start_date",date(start,es));t.put("planned_finish_date",plannedEnd);t.put("baseline_float",tf);
       boolean done=completed.containsKey(key),overdue=approved && !done && plannedEnd.isBefore(now);
       if(tf==0){critical++;if(overdue)lateCritical++;}
       Slot live=forecast.slots().get(key);
       t.put("initialSlot",initial);
       t.put("forecastSlot",live);
       LocalDate end=done?completed.get(key):date(start,live.ef()-1);
       t.put("forecast_start",done?day(t,"actual_start_date"):date(start,live.es()));
       t.put("forecast_finish",end);t.put("slack",done?null:live.slack());t.put("critical",!done && live.slack()==0);t.put("overdue",overdue);
       if(finish==null || finish.isBefore(end))finish=end;
       inputs.add(new ProgressService.Input(integer(t,"planned_duration"),es,integer(t,"progress")));
    }
    var score=progress.calculate(inputs,elapsed);
    LocalDate deadline=day(project,"deadline");
    int delay=finish==null?0:Math.max(0,offset(deadline.plusDays(1),finish.plusDays(1)));
    var risk=project.get("baseline_approved_at")!=null && "IN_PROGRESS".equals(project.get("status"))?
       risks.calculate(delay,offset(start,day(project,"baseline_finish_date"))+1,lateCritical,critical,score.lag()):null;
    return new Schedule(tasks,original,forecast,finish,score,risk,delay);
 }
 public Map<Long,WorkloadService.Load> loads(){
    var hours=new HashMap<Long,Double>();
    for(var p:db.rows("select * from projects where status='IN_PROGRESS'")){
       for(var t:schedule(p).tasks()){
          if(t.get("employee_id")==null || "DONE".equals(t.get("status"))) continue;
          int begin=offset(today(),day(t,"forecast_start")), end=begin+integer(t,"remaining_duration");
          hours.merge(id(t,"employee_id"),workload.overlapHours(decimal(t,"remaining_effort_hours"),begin,end,0),Double::sum);
       }
    }
    var result=new HashMap<Long,WorkloadService.Load>();
    for(var e:db.rows("select id,daily_work_hours from employees"))
       result.put(id(e,"id"),workload.calculate(hours.getOrDefault(id(e,"id"),0d),decimal(e,"daily_work_hours")));
    return result;
 }
 public List<RecommendationService.Advice> advice(Map<String,Object> p,Schedule s,List<Map<String,Object>> team,Map<Long,WorkloadService.Load> loads){
    var scoped=new ArrayList<RecommendationService.Member>();
    for(var m:team) scoped.add(new RecommendationService.Member(m.get("full_name").toString(),loads.get(id(m,"id"))));
    var tasks=s.tasks().stream().map(t->new RecommendationService.Task(t.get("name").toString(),"DONE".equals(t.get("status")),Boolean.TRUE.equals(t.get("critical")),Boolean.TRUE.equals(t.get("overdue")),t.get("slack")==null?0:integer(t,"slack"),Set.of("HIGH","URGENT").contains(t.get("priority")))).toList();
    return recommendations.forMembers(p.get("name").toString(),"IN_PROGRESS".equals(p.get("status")),s.lateDays(),s.progress().lag(),tasks,scoped);
 }
}
