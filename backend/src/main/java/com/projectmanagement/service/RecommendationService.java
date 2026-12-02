package com.projectmanagement.service;
import java.util.*;
import org.springframework.stereotype.Service;
@Service
public class RecommendationService {
    public record Advice(String rule,String importance,String subject,String action,String reason) {}
    public record Task(String name,boolean done,boolean critical,boolean overdue,int slack,boolean high) {}
    public List<Advice> generate(String project,boolean active,int delay,double lag,List<Task> tasks,Map<String,WorkloadService.Load> team) {
        return forMembers(project,active,delay,lag,tasks,team.entrySet().stream().map(e->new Member(e.getKey(),e.getValue())).toList());
    }
    public record Member(String name,WorkloadService.Load load) {}
    public List<Advice> forMembers(String project,boolean active,int delay,double lag,List<Task> tasks,List<Member> team) {
        var list=new ArrayList<Advice>();
        if(!active) return list;
        if(delay>0) list.add(new Advice("R1","Висока",project,"Перегляньте календарний план","Прогнозоване запізнення у робочих днях: "+delay));
        for(var t:tasks) {
            if(t.done()) continue;
            if(t.critical() && t.overdue()) list.add(new Advice("R2","Висока",t.name(),"Перевірте критичне завдання","Початковий строк минув, поточний резерв дорівнює нулю"));
            else if(t.critical() && t.high()) list.add(new Advice("R6","Висока",t.name(),"Першочергово перевірте виконання","Високий пріоритет та нульовий резерв"));
            else if(!t.critical() && t.slack()<=1) list.add(new Advice("R3","Середня",t.name(),"Посильте контроль","Залишок резерву в днях: "+t.slack()));
        }
        if(lag>20) list.add(new Advice("R4","Висока",project,"Проаналізуйте причини відставання","Відставання: %.1f відсоткових пунктів".formatted(lag)));
        team.forEach(member->{var load=member.load();if(load.excess()>0) list.add(new Advice("R5","Висока",member.name(),"Перегляньте розподіл завдань","Надлишкове навантаження: %.0f год".formatted(load.excess())));});
        if(!tasks.isEmpty() && tasks.stream().allMatch(Task::done)) list.add(new Advice("R7","Звичайна",project,"Підтвердьте завершення проєкту","Усі завдання виконано"));
        return list;
    }
}
