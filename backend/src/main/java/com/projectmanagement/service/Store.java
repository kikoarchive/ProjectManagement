package com.projectmanagement.service;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
@Repository
public class Store {
 final JdbcTemplate jdbc;
 public Store(JdbcTemplate jdbc){this.jdbc=jdbc;}
 public List<Map<String,Object>> rows(String sql,Object... args){var rows=jdbc.queryForList(sql,args);
    for (var row:rows) {
       row.replaceAll((key,value)->value instanceof java.sql.Date date ? date.toLocalDate() : value);
    }
    return rows;}
 public Map<String,Object> one(String sql,Object... args){return rows(sql,args).stream().findFirst().orElseThrow(()->new IllegalArgumentException("Запис відсутній"));}
 public long number(String sql,Object... args){return jdbc.queryForObject(sql,Long.class,args);}
 public void update(String sql,Object... args){jdbc.update(sql,args);}
 public static long id(Map<String,Object> row,String key){return ((Number)row.get(key)).longValue();}
 public static int integer(Map<String,Object> row,String key){return ((Number)row.get(key)).intValue();}
 public static double decimal(Map<String,Object> row,String key){return ((Number)row.get(key)).doubleValue();}
}
