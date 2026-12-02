package com.projectmanagement.service;
import java.util.*;
import java.io.*;
import java.time.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import com.projectmanagement.security.Access;
@Service
public class Reports {
 private final Management management;private final Access access;
 public Reports(Management management,Access access){this.management=management;this.access=access;}
 public record Report(List<String> headers,List<List<Object>> rows){}
 private static List<Object> row(Object... values){return Arrays.asList(values);}
 @SuppressWarnings("unchecked")
 public Report report(long id,String type,String search){
    access.actor("MANAGER");var p=management.detail(id);var rows=new ArrayList<List<Object>>();
    List<String> headers;
    var tasks=(List<Map<String,Object>>)p.get("tasks");
    switch(type){
      case "status"->{headers=List.of("Завдання","Планове завершення","Прогноз","Прогрес","Виконавець");
        for(var t:tasks)rows.add(row(t.get("name"),t.get("planned_finish_date"),t.get("forecast_finish"),Store.integer(t,"progress")/100d,t.get("full_name")));}
      case "risk"->{headers=List.of("Об’єкт","Показник","Значення / причина");
        var risk=(RiskAnalysisService.Risk)p.get("risk");
        rows.add(row(p.get("name"),"Індекс ризику",risk==null?"Недостатньо даних або оцінювання неактивне":risk.index()));
        rows.add(row(p.get("name"),"Прогнозоване запізнення, роб. днів",p.get("lateDays")));
        for(var a:(List<RecommendationService.Advice>)p.get("advice"))rows.add(row(a.subject(),a.action(),a.reason()));}
      case "work"->{headers=List.of("Працівник","Завдання проєкту","Прогрес","Години на 5 днів за всіма проєктами","Доступно, год","Перевантаження, год");
        for(var m:(List<Map<String,Object>>)p.get("team")){
          var l=(WorkloadService.Load)m.get("load");var assigned=tasks.stream().filter(t->Objects.equals(t.get("employee_id"),m.get("id"))).toList();
          if(assigned.isEmpty())rows.add(row(m.get("full_name"),"—",null,Math.round(l.hours()),Math.round(l.capacity()),Math.round(l.excess())));
          for(var t:assigned)rows.add(row(m.get("full_name"),t.get("name"),Store.integer(t,"progress")/100d,Math.round(l.hours()),Math.round(l.capacity()),Math.round(l.excess())));
        }}
      default->throw new IllegalArgumentException("Невідомий звіт");
    }
    rows.removeIf(r->!r.toString().toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT)));
    return new Report(headers,rows);
 }
 public byte[] excel(Report r)throws IOException{
    try(var w=new XSSFWorkbook();var out=new ByteArrayOutputStream()){
      var sheet=w.createSheet("Звіт");var date=w.createCellStyle();date.setDataFormat(w.createDataFormat().getFormat("dd.mm.yyyy"));
      var percent=w.createCellStyle();percent.setDataFormat(w.createDataFormat().getFormat("0.0%"));
      var header=sheet.createRow(0);for(int i=0;i<r.headers.size();i++)header.createCell(i).setCellValue(r.headers.get(i));
      for(var values:r.rows){var line=sheet.createRow(sheet.getLastRowNum()+1);for(int i=0;i<values.size();i++){
        var c=line.createCell(i);var v=values.get(i);
        if(v instanceof Number n){c.setCellValue(n.doubleValue());if(Set.of("Прогрес","Завантаженість").contains(r.headers.get(i)))c.setCellStyle(percent);}
        else if(v instanceof LocalDate d){c.setCellValue(d);c.setCellStyle(date);}else c.setCellValue(Objects.toString(v,""));
      }}
      sheet.createFreezePane(0,1);for(int i=0;i<r.headers.size();i++){sheet.autoSizeColumn(i);sheet.setColumnWidth(i,Math.min(sheet.getColumnWidth(i)+500,16000));}
      w.write(out);return out.toByteArray();
    }
 }
}
