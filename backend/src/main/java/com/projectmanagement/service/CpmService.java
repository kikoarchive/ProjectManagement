package com.projectmanagement.service;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class CpmService {
    public record Job(long id,int days,int release,List<Long> predecessors) {}
    public record Slot(int es,int ef,int ls,int lf,int slack) {}
    public record Plan(int duration, Map<Long,Slot> slots) {}
    public static LocalDate workday(LocalDate date) {
        while(date.getDayOfWeek().getValue()>5) date=date.plusDays(1);
        return date;
    }
    public static LocalDate date(LocalDate start,int index) {
        LocalDate base=workday(start);
        int day=base.getDayOfWeek().getValue()-1;
        return base.plusDays(index+2L*Math.floorDiv(day+index,5));
    }
    public static int offset(LocalDate start,LocalDate target) {
        LocalDate a=workday(start), b=workday(target);
        long days=ChronoUnit.DAYS.between(a,b);
        long weeks=Math.floorDiv(days,7);
        int extra=0;
        for(int i=0;i<Math.floorMod(days,7);i++) if(a.plusDays(i).getDayOfWeek().getValue()<=5) extra++;
        return Math.toIntExact(weeks*5+extra);
    }
    public Plan calculate(List<Job> jobs) {
        Map<Long,Job> byId=new LinkedHashMap<>();
        Map<Long,List<Long>> successors=new HashMap<>();
        Map<Long,Integer> degree=new HashMap<>(), es=new HashMap<>(), ef=new HashMap<>();
        var queue=new ArrayDeque<Long>();
        for(Job j:jobs) {
            if(j.days()<0 || byId.put(j.id(),j)!=null) throw new IllegalArgumentException("Некоректне завдання");
            es.put(j.id(),j.release());
            degree.put(j.id(),j.predecessors().size());
            if(j.predecessors().isEmpty()) queue.add(j.id());
            for(long pred:j.predecessors()) successors.computeIfAbsent(pred,k->new ArrayList<>()).add(j.id());
        }
        var order=new ArrayList<Long>();
        int finish=0;
        while(!queue.isEmpty()) {
            long id=queue.remove(); order.add(id);
            int end=Math.addExact(es.get(id),byId.get(id).days());
            ef.put(id,end); finish=Math.max(finish,end);
            for(long next:successors.getOrDefault(id,List.of())) {
                es.merge(next,end,Math::max);
                if(degree.merge(next,-1,Integer::sum)==0) queue.add(next);
            }
        }
        if(order.size()!=jobs.size()) throw new IllegalArgumentException("Цикл або попередник з іншого проєкту");
        Map<Long,Slot> slots=new LinkedHashMap<>();
        for(long id:order.reversed()) {
            int lf=finish;
            for(long next:successors.getOrDefault(id,List.of())) lf=Math.min(lf,slots.get(next).ls());
            int ls=lf-byId.get(id).days();
            slots.put(id,new Slot(es.get(id),ef.get(id),ls,lf,ls-es.get(id)));
        }
        return new Plan(finish,slots);
    }
}
