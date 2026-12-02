package com.projectmanagement.service;
import org.springframework.stereotype.Service;
@Service
public class WorkloadService {
    public record Load(double hours,double capacity,Double percent,double excess) {}
    public double overlapHours(double effort,int start,int finish,int windowStart) {
        int overlap=Math.max(0,Math.min(finish,windowStart+5)-Math.max(start,windowStart));
        return finish<=start?0:effort*overlap/(finish-start);
    }
    public Load calculate(double hours,double dailyHours) {
        double capacity=dailyHours*5;
        return new Load(hours,capacity,capacity==0?null:hours*100/capacity,Math.max(0,hours-capacity));
    }
}
