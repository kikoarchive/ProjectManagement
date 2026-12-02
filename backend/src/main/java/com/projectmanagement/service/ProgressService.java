package com.projectmanagement.service;
import java.util.List;
import org.springframework.stereotype.Service;
@Service
public class ProgressService {
    public record Input(int duration,int start,int progress) {}
    public record Result(double planned,double actual,double lag) {}
    public Result calculate(List<Input> tasks,int today) {
        double total=0, planned=0, actual=0;
        for(var t:tasks) {
            total+=t.duration();
            planned+=100.0*Math.clamp(today-t.start(),0,t.duration());
            actual+=(double)t.duration()*t.progress();
        }
        if(total==0) return new Result(0,0,0);
        return new Result(planned/total,actual/total,Math.max(0,(planned-actual)/total));
    }
}
