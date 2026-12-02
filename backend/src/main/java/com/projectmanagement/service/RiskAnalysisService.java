package com.projectmanagement.service;
import org.springframework.stereotype.Service;
@Service
public class RiskAnalysisService {
    public record Risk(double d,double c,double p,double index,String level) {}
    public Risk calculate(int lateDays,int originalDuration,int lateCritical,int critical,double lag) {
        if(originalDuration<=0 || critical==0) return null;
        double d=Math.clamp((double)lateDays/originalDuration,0,1);
        double c=Math.clamp((double)lateCritical/critical,0,1), p=Math.clamp(lag/100,0,1);
        double index=100*(0.5396*d+0.2970*c+0.1634*p);
        return new Risk(d,c,p,index,index<30?"Низький":index<60?"Середній":"Високий");
    }
}
